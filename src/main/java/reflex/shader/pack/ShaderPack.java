/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.pack;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import reflex.shader.glsl.Lexer;
import reflex.shader.glsl.Preprocessor;
import reflex.shader.glsl.Token;

public class ShaderPack {
    private static final Set<String> CONSTANTS = new HashSet<>(Arrays.asList("shadowMapResolution", "shadowDistance", "shadowMapFov",
            "shadowDistanceRenderMul", "shadowIntervalSize", "sunPathRotation", "ambientOcclusionLevel", "eyeBrightnessHalflife",
            "wetnessHalflife", "drynessHalflife", "centerDepthHalflife", "noiseTextureResolution", "superSamplingLevel",
            "generateShadowMipmap", "generateShadowColorMipmap", "shadowHardwareFiltering", "shadowHardwareFiltering0",
            "shadowHardwareFiltering1", "shadowtex0Mipmap", "shadowtexMipmap", "shadowtex1Mipmap", "shadowcolor0Mipmap",
            "shadowColor0Mipmap", "shadowcolor1Mipmap", "shadowColor1Mipmap", "shadowtex0Nearest", "shadowtexNearest",
            "shadow0MinMagNearest", "shadowtex1Nearest", "shadow1MinMagNearest", "shadowcolor0Nearest", "shadowColor0Nearest",
            "shadowColor0MinMagNearest", "shadowcolor1Nearest", "shadowColor1Nearest", "shadowColor1MinMagNearest"));

    public final String name;
    public final Map<String, Option> options = new LinkedHashMap<>();
    public final Map<String, String> properties = new LinkedHashMap<>();
    public final Map<String, String> words = new HashMap<>();

    private final Map<String, byte[]> files;
    private final Map<String, String> texts = new HashMap<>();
    private final Map<String, String[]> lines = new HashMap<>();
    private final Map<String, String> macros = new LinkedHashMap<>();

    public ShaderPack(String name, Map<String, byte[]> files, Map<String, String> macros) {
        this.name = name;
        this.files = new TreeMap<>(files);
        this.macros.putAll(macros);
        scan();
        apply();
        words();
    }

    public byte[] file(String path) {
        return files.get(clean(path, ""));
    }

    private String text(String path) {
        String text = texts.get(path);
        if (text == null) {
            byte[] data = files.get(path);
            if (data == null) {
                return null;
            }
            text = new String(data, StandardCharsets.UTF_8).replace("\r", "");
            texts.put(path, text);
        }
        return text;
    }

    private static boolean shader(String path) {
        int dot = path.lastIndexOf('.');
        String end = dot < 0 ? "" : path.substring(dot + 1);
        return end.equals("glsl") || end.equals("fsh") || end.equals("vsh") || end.equals("inc") || end.equals("settings") || end.equals("txt")
                || end.equals("h") || end.equals("frag") || end.equals("vert");
    }

    private void scan() {
        Set<String> tested = new HashSet<>();
        Map<String, Option> found = new LinkedHashMap<>();
        for (String path : files.keySet()) {
            if (!shader(path)) {
                continue;
            }
            for (String line : text(path).split("\n")) {
                String bare = line.trim();
                if (bare.startsWith("#if") || bare.startsWith("#elif")) {
                    for (Token token : Lexer.read(bare)) {
                        tested.add(token.text);
                    }
                    continue;
                }
                Option option = option(bare);
                if (option != null && !found.containsKey(option.name)) {
                    found.put(option.name, option);
                }
            }
        }
        for (Option option : found.values()) {
            if (!option.toggle || option.first.equals("true") && CONSTANTS.contains(option.name) || tested.contains(option.name)
                    || CONSTANTS.contains(option.name)) {
                options.put(option.name, option);
            }
        }
    }

    private static Option option(String bare) {
        boolean off = false;
        String line = bare;
        while (line.startsWith("/") || off && line.startsWith(" ")) {
            off = true;
            line = line.substring(1);
        }
        int note = line.indexOf("//");
        String about = note < 0 ? "" : line.substring(note + 2).trim();
        String code = (note < 0 ? line : line.substring(0, note)).trim();
        List<String> values = values(about);
        if (code.startsWith("#define ")) {
            String rest = code.substring(8).trim();
            int split = 0;
            while (split < rest.length() && rest.charAt(split) != ' ' && rest.charAt(split) != '\t') {
                split++;
            }
            String name = rest.substring(0, split);
            String value = rest.substring(split).trim();
            if (name.indexOf('(') >= 0) {
                return null;
            }
            if (value.isEmpty()) {
                return new Option(name, off ? "false" : "true", Arrays.asList("true", "false"), true, note(about));
            }
            if (off || values == null) {
                return null;
            }
            if (!values.contains(value)) {
                values.add(0, value);
            }
            return new Option(name, value, values, false, note(about));
        }
        if (!off && code.startsWith("const ") && code.indexOf('=') > 0) {
            String[] left = code.substring(0, code.indexOf('=')).trim().split("\\s+");
            String name = left[left.length - 1];
            String value = code.substring(code.indexOf('=') + 1).replace(";", "").trim();
            if (left.length == 3 && CONSTANTS.contains(name)) {
                if (left[1].equals("bool")) {
                    return new Option(name, value, Arrays.asList("true", "false"), true, note(about));
                }
                if (values != null) {
                    if (!values.contains(value)) {
                        values.add(0, value);
                    }
                    return new Option(name, value, values, false, note(about));
                }
            }
        }
        return null;
    }

    private static List<String> values(String about) {
        int from = about.indexOf('[');
        int to = about.indexOf(']', from + 1);
        if (from < 0 || to < 0) {
            return null;
        }
        List<String> values = new ArrayList<>();
        for (String value : about.substring(from + 1, to).trim().split("\\s+")) {
            if (!value.isEmpty()) {
                values.add(value);
            }
        }
        return values.isEmpty() ? null : values;
    }

    private static String note(String about) {
        int from = about.indexOf('[');
        int to = about.indexOf(']', from + 1);
        return (from >= 0 && to >= 0 ? about.substring(0, from) + about.substring(to + 1) : about).trim();
    }

    public void apply() {
        lines.clear();
        properties.clear();
        String text = text("shaders.properties");
        if (text == null) {
            return;
        }
        Preprocessor live = new Preprocessor();
        define(live);
        for (Option option : options.values()) {
            if (!option.toggle) {
                live.define(option.name, option.value);
            } else if (option.on()) {
                live.define(option.name, "");
            }
        }
        for (String line : live.lines(text)) {
            int split = line.indexOf('=');
            if (split > 0) {
                properties.put(line.substring(0, split).trim(), line.substring(split + 1).trim());
            }
        }
    }

    private void words() {
        String text = text("lang/en_US.lang");
        if (text == null) {
            text = text("lang/en_us.lang");
        }
        if (text != null) {
            for (String line : text.split("\n")) {
                int split = line.indexOf('=');
                if (split > 0) {
                    words.put(line.substring(0, split).trim(), line.substring(split + 1).trim());
                }
            }
        }
    }

    public List<String> lines(String file) {
        String text = text(file);
        if (text == null) {
            return new ArrayList<>();
        }
        Preprocessor live = new Preprocessor();
        define(live);
        for (Option option : options.values()) {
            if (!option.toggle || option.on()) {
                live.define(option.name, option.toggle ? "" : option.value);
            }
        }
        return live.lines(text);
    }

    public String property(String key) {
        return properties.get(key);
    }

    private void define(Preprocessor to) {
        for (Map.Entry<String, String> macro : macros.entrySet()) {
            to.define(macro.getKey(), macro.getValue());
        }
    }

    public boolean hasWorld(int dimension) {
        String prefix = "world" + dimension + "/";
        for (String path : files.keySet()) {
            if (path.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    public boolean has(int dimension, String program) {
        return path(dimension, program + ".fsh") != null || path(dimension, program + ".vsh") != null;
    }

    private String path(int dimension, String file) {
        String path = hasWorld(dimension) ? "world" + dimension + "/" + file : file;
        return files.containsKey(path) ? path : null;
    }

    public Preprocessor source(int dimension, String file) {
        String path = path(dimension, file);
        if (path == null) {
            return null;
        }
        StringBuilder text = new StringBuilder();
        include(path, text, 0);
        Preprocessor ready = new Preprocessor();
        define(ready);
        ready.run(text.toString());
        return ready;
    }

    private String[] code(String path) {
        String[] made = lines.get(path);
        if (made == null) {
            String text = text(path);
            if (text == null) {
                return null;
            }
            made = text.split("\n");
            for (int i = 0; i < made.length; i++) {
                made[i] = change(made[i]);
            }
            lines.put(path, made);
        }
        return made;
    }

    private String change(String line) {
        int at = line.indexOf("#define ");
        boolean constant = at < 0 && line.contains("const ");
        if (at < 0 && !constant) {
            return line;
        }
        Option found = option(line.trim());
        Option option = found == null ? null : options.get(found.name);
        if (option == null || option.value.equals(option.first) && option.value.equals(found.first)) {
            return line;
        }
        if (constant) {
            return line.substring(0, line.indexOf('=') + 1) + " " + option.value + ";";
        }
        if (option.toggle) {
            return option.on() ? "#define " + option.name : "";
        }
        return "#define " + option.name + " " + option.value;
    }

    private void include(String path, StringBuilder to, int deep) {
        String[] all = code(path);
        if (all == null || deep > 32) {
            return;
        }
        String folder = path.indexOf('/') < 0 ? "" : path.substring(0, path.lastIndexOf('/') + 1);
        for (String line : all) {
            String bare = line.trim();
            if (bare.startsWith("#include")) {
                int from = bare.indexOf('"');
                int end = bare.indexOf('"', from + 1);
                if (from > 0 && end > 0) {
                    include(clean(bare.substring(from + 1, end), folder), to, deep + 1);
                    continue;
                }
            }
            to.append(line).append('\n');
        }
    }

    private static String clean(String path, String folder) {
        String full = path.startsWith("/") ? path.substring(1) : folder + path;
        if (full.startsWith("shaders/")) {
            full = full.substring(8);
        }
        List<String> parts = new ArrayList<>();
        for (String part : full.split("/")) {
            if (part.equals("..")) {
                if (!parts.isEmpty()) {
                    parts.remove(parts.size() - 1);
                }
            } else if (!part.equals(".") && !part.isEmpty()) {
                parts.add(part);
            }
        }
        return String.join("/", parts);
    }
}
