/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.profile.code;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.lax1dude.eaglercraft.v1_8.EagRuntime;
import reflex.client.feature.hud.impl.custom.Customs;
import reflex.client.feature.module.Module;
import reflex.client.feature.module.ModuleManager;
import reflex.client.feature.module.Setting;

public class ProfileManager {
    private static final String STORAGE_KEY = "reflex_profiles_json";
    private static final ProfileManager INSTANCE = new ProfileManager();

    private final List<ProfileData> profiles = new ArrayList<ProfileData>();
    private String activeProfileName = "Default";

    public static class ProfileData {
        public String name;
        public boolean active;
        public int homeSlot;
        public final Map<String, ModuleSnapshot> modules = new LinkedHashMap<String, ModuleSnapshot>();

        public ProfileData(String name, boolean active, int homeSlot) {
            this.name = name;
            this.active = active;
            this.homeSlot = homeSlot;
        }
    }

    public static class ModuleSnapshot {
        public boolean enabled;
        public boolean starred;
        public int x;
        public int y;
        public int anchor;
        public double size = 1.0;
        public final Map<String, String> settings = new LinkedHashMap<String, String>();
    }

    private ProfileManager() {
    }

    public static ProfileManager getInstance() {
        return INSTANCE;
    }

    public List<ProfileData> getProfiles() {
        return profiles;
    }

    public String getActiveProfileName() {
        return activeProfileName;
    }

    public void init(ModuleManager moduleManager) {
        loadFromDisk();
        if (profiles.isEmpty()) {
            profiles.add(captureProfile("Default", true, 0, moduleManager));
            profiles.add(captureProfile("PVP", false, 1, moduleManager));
            profiles.add(captureProfile("Perf", false, 2, moduleManager));
            activeProfileName = "Default";
            saveToDisk();
        }
        ProfileData current = findByName(activeProfileName);
        if (current != null) {
            applyProfile(current, moduleManager);
        }
    }

    public ProfileData findByName(String name) {
        if (name == null) {
            return null;
        }
        for (ProfileData p : profiles) {
            if (p.name.equalsIgnoreCase(name)) {
                return p;
            }
        }
        return null;
    }

    public ProfileData createProfile(String name, boolean makeActive, ModuleManager moduleManager) {
        String unique = uniqueName(name);
        int slot = profiles.size();
        ProfileData created = captureProfile(unique, makeActive, slot, moduleManager);
        profiles.add(created);
        if (makeActive) {
            setActiveProfile(unique, moduleManager);
        } else {
            saveToDisk();
        }
        return created;
    }

    public void setActiveProfile(String name, ModuleManager moduleManager) {
        ProfileData prevActive = findByName(activeProfileName);
        if (prevActive != null && moduleManager != null) {
            updateSnapshotFromManager(prevActive, moduleManager);
        }

        ProfileData target = findByName(name);
        if (target == null) {
            return;
        }

        for (ProfileData p : profiles) {
            p.active = (p == target);
        }
        activeProfileName = target.name;
        applyProfile(target, moduleManager);
        saveToDisk();
    }

    public void renameProfile(String oldName, String newName, ModuleManager moduleManager) {
        ProfileData target = findByName(oldName);
        if (target == null) {
            return;
        }
        String trimmed = newName == null ? "" : newName.trim();
        if (trimmed.isEmpty()) {
            return;
        }
        String finalName = trimmed.equalsIgnoreCase(target.name) ? trimmed : uniqueName(trimmed);
        boolean wasActive = target.name.equalsIgnoreCase(activeProfileName);
        target.name = finalName;
        if (wasActive) {
            activeProfileName = finalName;
        }
        if (moduleManager != null) {
            updateSnapshotFromManager(target, moduleManager);
        }
        saveToDisk();
    }

    public void deleteProfile(String name, ModuleManager moduleManager) {
        for (int i = 0; i < profiles.size(); i++) {
            if (profiles.get(i).name.equalsIgnoreCase(name)) {
                boolean wasActive = profiles.get(i).active;
                profiles.remove(i);
                if (profiles.isEmpty()) {
                    ProfileData fallback = captureProfile("Default", true, 0, moduleManager);
                    profiles.add(fallback);
                    activeProfileName = fallback.name;
                    applyProfile(fallback, moduleManager);
                } else if (wasActive) {
                    setActiveProfile(profiles.get(0).name, moduleManager);
                    return;
                }
                saveToDisk();
                return;
            }
        }
    }

    public void saveCurrentState(ModuleManager moduleManager) {
        if (moduleManager == null) {
            return;
        }
        ProfileData current = findByName(activeProfileName);
        if (current != null) {
            updateSnapshotFromManager(current, moduleManager);
        }
        saveToDisk();
    }

    public void downloadProfileAsJson(String name, ModuleManager moduleManager) {
        ProfileData target = findByName(name);
        if (target == null) {
            return;
        }
        if (target.name.equalsIgnoreCase(activeProfileName) && moduleManager != null) {
            updateSnapshotFromManager(target, moduleManager);
        }

        String json = toJson(target);
        String safeFile = target.name.replaceAll("[^a-zA-Z0-9._-]", "_") + ".json";
        EagRuntime.downloadFileWithName(safeFile, json.getBytes(StandardCharsets.UTF_8));
    }

    public ProfileData captureProfile(String name, boolean active, int homeSlot, ModuleManager moduleManager) {
        ProfileData data = new ProfileData(name, active, homeSlot);
        updateSnapshotFromManager(data, moduleManager);
        return data;
    }

    public void updateSnapshotFromManager(ProfileData target, ModuleManager moduleManager) {
        if (target == null || moduleManager == null || moduleManager.modules == null) {
            return;
        }
        target.modules.clear();
        for (Module mod : moduleManager.modules) {
            if (mod == null || mod.name == null) {
                continue;
            }
            ModuleSnapshot snap = new ModuleSnapshot();
            snap.enabled = mod.enabled;
            snap.starred = mod.starred;
            snap.x = mod.awayX;
            snap.y = mod.awayY;
            snap.anchor = mod.anchor;
            snap.size = mod.size;
            if (mod.settings != null) {
                for (Setting s : mod.settings) {
                    if (s != null && s.name != null && s.saves()) {
                        try {
                            snap.settings.put(s.name, s.get());
                        } catch (Exception ignored) {
                        }
                    }
                }
            }
            target.modules.put(mod.name, snap);
        }
    }

    public void applyProfile(ProfileData profile, ModuleManager moduleManager) {
        if (profile == null || moduleManager == null || moduleManager.modules == null) {
            return;
        }
        for (Map.Entry<String, ModuleSnapshot> entry : profile.modules.entrySet()) {
            String moduleName = entry.getKey();
            ModuleSnapshot snap = entry.getValue();
            if (moduleName == null || snap == null) {
                continue;
            }
            Module mod = moduleManager.find(moduleName);
            if (mod == null && Customs.kind(moduleName) != null) {
                mod = Customs.add(moduleManager, moduleName);
            }
            if (mod == null) {
                continue;
            }
            mod.enabled = snap.enabled;
            mod.starred = snap.starred;
            mod.awayX = snap.x;
            mod.awayY = snap.y;
            mod.anchor = snap.anchor;
            mod.size = snap.size;
            if (mod.settings != null) {
                for (Setting s : mod.settings) {
                    if (s != null && s.name != null && snap.settings.containsKey(s.name)) {
                        String val = snap.settings.get(s.name);
                        if (val != null) {
                            try {
                                s.set(val);
                            } catch (Exception ignored) {
                            }
                        }
                    }
                }
            }
        }
    }

    private String uniqueName(String base) {
        String candidate = base == null || base.trim().isEmpty() ? "Profile" : base.trim();
        if (findByName(candidate) == null) {
            return candidate;
        }
        int n = 2;
        while (findByName(candidate + " (" + n + ")") != null) {
            n++;
        }
        return candidate + " (" + n + ")";
    }

    public void saveToDisk() {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"activeProfile\": ").append(jsonString(activeProfileName)).append(",\n");
        sb.append("  \"profiles\": [\n");
        for (int i = 0; i < profiles.size(); i++) {
            sb.append("    ").append(toJson(profiles.get(i)).replace("\n", "\n    "));
            if (i < profiles.size() - 1) {
                sb.append(",");
            }
            sb.append("\n");
        }
        sb.append("  ]\n");
        sb.append("}\n");
        EagRuntime.setStorage(STORAGE_KEY, sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    public void loadFromDisk() {
        profiles.clear();
        byte[] raw = EagRuntime.getStorage(STORAGE_KEY);
        if (raw == null || raw.length == 0) {
            return;
        }
        try {
            String text = new String(raw, StandardCharsets.UTF_8);
            parseProfilesJson(text);
        } catch (Exception ignored) {
        }
    }

    private String toJson(ProfileData p) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"name\": ").append(jsonString(p.name)).append(",\n");
        sb.append("  \"active\": ").append(p.active).append(",\n");
        sb.append("  \"homeSlot\": ").append(p.homeSlot).append(",\n");
        sb.append("  \"modules\": {");
        int mIdx = 0;
        int mCount = p.modules.size();
        for (Map.Entry<String, ModuleSnapshot> entry : p.modules.entrySet()) {
            ModuleSnapshot ms = entry.getValue();
            sb.append("\n    ").append(jsonString(entry.getKey())).append(": {\n");
            sb.append("      \"enabled\": ").append(ms.enabled).append(",\n");
            sb.append("      \"starred\": ").append(ms.starred).append(",\n");
            sb.append("      \"x\": ").append(ms.x).append(",\n");
            sb.append("      \"y\": ").append(ms.y).append(",\n");
            sb.append("      \"anchor\": ").append(ms.anchor).append(",\n");
            sb.append("      \"size\": ").append(ms.size).append(",\n");
            sb.append("      \"settings\": {");
            int sIdx = 0;
            int sCount = ms.settings.size();
            for (Map.Entry<String, String> se : ms.settings.entrySet()) {
                sb.append("\n        ").append(jsonString(se.getKey())).append(": ").append(jsonString(se.getValue()));
                if (++sIdx < sCount) {
                    sb.append(",");
                }
            }
            if (sCount > 0) {
                sb.append("\n      ");
            }
            sb.append("}\n    }");
            if (++mIdx < mCount) {
                sb.append(",");
            }
        }
        if (mCount > 0) {
            sb.append("\n  ");
        }
        sb.append("}\n}");
        return sb.toString();
    }

    private static String jsonString(String s) {
        if (s == null) {
            return "null";
        }
        StringBuilder out = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\': out.append("\\\\"); break;
                case '"': out.append("\\\""); break;
                case '\n': out.append("\\n"); break;
                case '\r': out.append("\\r"); break;
                case '\t': out.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
            }
        }
        out.append("\"");
        return out.toString();
    }

    private void parseProfilesJson(String json) {
        Object rootObj = new JsonParser(json).parse();
        if (!(rootObj instanceof Map)) {
            return;
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> root = (Map<String, Object>) rootObj;
        Object activeVal = root.get("activeProfile");
        if (activeVal instanceof String) {
            activeProfileName = (String) activeVal;
        }
        Object listObj = root.get("profiles");
        if (!(listObj instanceof List)) {
            return;
        }
        List<?> list = (List<?>) listObj;
        for (int i = 0; i < list.size(); i++) {
            Object item = list.get(i);
            if (!(item instanceof Map)) {
                continue;
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> pm = (Map<String, Object>) item;
            String name = pm.get("name") instanceof String ? (String) pm.get("name") : ("Profile " + (i + 1));
            boolean active = pm.get("active") instanceof Boolean ? (Boolean) pm.get("active") : false;
            int homeSlot = pm.get("homeSlot") instanceof Number ? ((Number) pm.get("homeSlot")).intValue() : i;

            ProfileData pd = new ProfileData(name, active, homeSlot);
            Object modsObj = pm.get("modules");
            if (modsObj instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> modsMap = (Map<String, Object>) modsObj;
                for (Map.Entry<String, Object> me : modsMap.entrySet()) {
                    if (!(me.getValue() instanceof Map)) {
                        continue;
                    }
                    @SuppressWarnings("unchecked")
                    Map<String, Object> mDetail = (Map<String, Object>) me.getValue();
                    ModuleSnapshot snap = new ModuleSnapshot();
                    if (mDetail.get("enabled") instanceof Boolean) {
                        snap.enabled = (Boolean) mDetail.get("enabled");
                    }
                    if (mDetail.get("starred") instanceof Boolean) {
                        snap.starred = (Boolean) mDetail.get("starred");
                    }
                    if (mDetail.get("x") instanceof Number) {
                        snap.x = ((Number) mDetail.get("x")).intValue();
                    }
                    if (mDetail.get("y") instanceof Number) {
                        snap.y = ((Number) mDetail.get("y")).intValue();
                    }
                    if (mDetail.get("anchor") instanceof Number) {
                        snap.anchor = ((Number) mDetail.get("anchor")).intValue();
                    }
                    if (mDetail.get("size") instanceof Number) {
                        snap.size = ((Number) mDetail.get("size")).doubleValue();
                    }
                    Object settingsObj = mDetail.get("settings");
                    if (settingsObj instanceof Map) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> sMap = (Map<String, Object>) settingsObj;
                        for (Map.Entry<String, Object> se : sMap.entrySet()) {
                            if (se.getValue() != null) {
                                snap.settings.put(se.getKey(), String.valueOf(se.getValue()));
                            }
                        }
                    }
                    pd.modules.put(me.getKey(), snap);
                }
            }
            profiles.add(pd);
        }
    }

    private static final class JsonParser {
        private final String s;
        private int pos;

        JsonParser(String s) {
            this.s = s == null ? "" : s;
        }

        Object parse() {
            skipWs();
            if (pos >= s.length()) {
                return null;
            }
            char c = s.charAt(pos);
            if (c == '{') return parseObject();
            if (c == '[') return parseArray();
            if (c == '"') return parseString();
            if (c == 't') { pos += 4; return Boolean.TRUE; }
            if (c == 'f') { pos += 5; return Boolean.FALSE; }
            if (c == 'n') { pos += 4; return null; }
            return parseNumber();
        }

        private Map<String, Object> parseObject() {
            pos++;
            Map<String, Object> map = new LinkedHashMap<String, Object>();
            skipWs();
            if (pos < s.length() && s.charAt(pos) == '}') {
                pos++;
                return map;
            }
            while (pos < s.length()) {
                skipWs();
                String key = parseString();
                skipWs();
                if (pos < s.length() && s.charAt(pos) == ':') pos++;
                Object val = parse();
                map.put(key, val);
                skipWs();
                if (pos < s.length() && s.charAt(pos) == ',') {
                    pos++;
                } else if (pos < s.length() && s.charAt(pos) == '}') {
                    pos++;
                    break;
                } else {
                    break;
                }
            }
            return map;
        }

        private List<Object> parseArray() {
            pos++;
            List<Object> list = new ArrayList<Object>();
            skipWs();
            if (pos < s.length() && s.charAt(pos) == ']') {
                pos++;
                return list;
            }
            while (pos < s.length()) {
                list.add(parse());
                skipWs();
                if (pos < s.length() && s.charAt(pos) == ',') {
                    pos++;
                } else if (pos < s.length() && s.charAt(pos) == ']') {
                    pos++;
                    break;
                } else {
                    break;
                }
            }
            return list;
        }

        private String parseString() {
            pos++;
            StringBuilder sb = new StringBuilder();
            while (pos < s.length()) {
                char c = s.charAt(pos++);
                if (c == '"') {
                    break;
                }
                if (c == '\\' && pos < s.length()) {
                    char esc = s.charAt(pos++);
                    switch (esc) {
                        case '"': sb.append('"'); break;
                        case '\\': sb.append('\\'); break;
                        case 'n': sb.append('\n'); break;
                        case 'r': sb.append('\r'); break;
                        case 't': sb.append('\t'); break;
                        case 'u':
                            if (pos + 4 <= s.length()) {
                                sb.append((char) Integer.parseInt(s.substring(pos, pos + 4), 16));
                                pos += 4;
                            }
                            break;
                        default: sb.append(esc); break;
                    }
                } else {
                    sb.append(c);
                }
            }
            return sb.toString();
        }

        private Number parseNumber() {
            int start = pos;
            while (pos < s.length()) {
                char c = s.charAt(pos);
                if ((c >= '0' && c <= '9') || c == '-' || c == '+' || c == '.' || c == 'e' || c == 'E') {
                    pos++;
                } else {
                    break;
                }
            }
            String num = s.substring(start, pos);
            try {
                if (num.indexOf('.') >= 0 || num.indexOf('e') >= 0 || num.indexOf('E') >= 0) {
                    return Double.valueOf(num);
                }
                return Long.valueOf(num);
            } catch (NumberFormatException e) {
                return 0;
            }
        }

        private void skipWs() {
            while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) {
                pos++;
            }
        }
    }
}