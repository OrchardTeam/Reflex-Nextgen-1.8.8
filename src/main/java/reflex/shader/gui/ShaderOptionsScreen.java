/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.gui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

import reflex.shader.pack.Option;
import reflex.shader.pack.PackStore;
import reflex.shader.pack.ShaderPack;
import reflex.shader.render.Shaders;

public class ShaderOptionsScreen extends GuiScreen {
    private final GuiScreen parent;
    private final String name;
    private final ShaderPack pack = Shaders.pack();
    private final Map<GuiButton, String> entries = new LinkedHashMap<>();
    private int page;
    private boolean back;

    public ShaderOptionsScreen(GuiScreen parent, String name) {
        this.parent = parent;
        this.name = name;
    }

    private String word(String key, String other) {
        String word = pack.words.get(key);
        return word == null ? other : word;
    }

    private List<String> items() {
        String layout = pack.property(name.isEmpty() ? "screen" : "screen." + name);
        List<String> items = new ArrayList<>();
        if (layout == null) {
            items.addAll(pack.options.keySet());
            return items;
        }
        for (String item : layout.split("\\s+")) {
            if (item.equals("*")) {
                String all = String.join(" ", pack.properties.values());
                List<String> placed = Arrays.asList(all.split("\\s+"));
                for (String option : pack.options.keySet()) {
                    if (!placed.contains(option)) {
                        items.add(option);
                    }
                }
            } else if (!item.isEmpty() && (item.startsWith("<") || item.startsWith("[") || pack.options.containsKey(item))) {
                items.add(item);
            }
        }
        return items;
    }

    @Override
    public void initGui() {
        buttonList.clear();
        entries.clear();
        List<String> items = items();
        int columns = width > 480 ? 3 : 2;
        int rows = Math.max(1, (height - 80) / 22);
        int wide = Math.min(170, (width - 60) / columns - 4);
        int left = width / 2 - columns * (wide + 4) / 2;
        int each = rows * columns;
        for (int i = page * each; i < Math.min(items.size(), (page + 1) * each); i++) {
            String item = items.get(i);
            if (item.equals("<empty>")) {
                continue;
            }
            int at = i - page * each;
            String text = text(item);
            while (text.length() > 4 && fontRendererObj.getStringWidth(text) > wide - 8) {
                text = text.substring(0, text.length() - 4) + "...";
                if (text.length() < 8) {
                    break;
                }
            }
            GuiButton button = new GuiButton(100 + i, left + at % columns * (wide + 4), 32 + at / columns * 22, wide, 20, text);
            entries.put(button, item);
            buttonList.add(button);
        }
        if (page > 0) {
            buttonList.add(new GuiButton(2, 4, height - 26, 20, 20, "<"));
        }
        if ((page + 1) * each < items.size()) {
            buttonList.add(new GuiButton(3, width - 24, height - 26, 20, 20, ">"));
        }
        buttonList.add(new GuiButton(4, width / 2 - 155, height - 26, 150, 20, "Reset"));
        buttonList.add(new GuiButton(1, width / 2 + 5, height - 26, 150, 20, "Done"));
    }

    private String text(String item) {
        if (item.equals("<profile>")) {
            return "Profile: " + profile();
        }
        if (item.startsWith("[")) {
            String screen = item.substring(1, item.length() - 1);
            return word("screen." + screen, screen) + "...";
        }
        Option option = pack.options.get(item);
        if (option == null) {
            return item;
        }
        String value = option.toggle ? option.on() ? "ON" : "OFF" : word("value." + item + "." + option.value, option.value);
        return word("option." + item, item) + ": " + word("prefix." + item, "") + value + word("suffix." + item, "");
    }

    private List<String> profiles() {
        List<String> names = new ArrayList<>();
        for (String key : pack.properties.keySet()) {
            if (key.startsWith("profile.")) {
                names.add(key.substring(8));
            }
        }
        return names;
    }

    private Map<String, String> values(String profile, int deep) {
        Map<String, String> values = new LinkedHashMap<>();
        String text = pack.property("profile." + profile);
        if (text == null || deep > 8) {
            return values;
        }
        for (String part : text.split("\\s+")) {
            int split = Math.max(part.indexOf('='), part.indexOf(':'));
            if (part.startsWith("profile.")) {
                values.putAll(values(part.substring(8), deep + 1));
            } else if (part.startsWith("!program.") || part.startsWith("program.")) {
                continue;
            } else if (part.startsWith("!")) {
                values.put(part.substring(1), "false");
            } else if (split > 0) {
                values.put(part.substring(0, split), part.substring(split + 1));
            } else if (!part.isEmpty()) {
                values.put(part, "true");
            }
        }
        return values;
    }

    private String profile() {
        for (String profile : profiles()) {
            boolean same = true;
            for (Map.Entry<String, String> entry : values(profile, 0).entrySet()) {
                Option option = pack.options.get(entry.getKey());
                same &= option == null || option.value.equals(entry.getValue());
            }
            if (same) {
                return word("profile." + profile, profile);
            }
        }
        return "Custom";
    }

    private void nextProfile(int by) {
        List<String> names = profiles();
        if (names.isEmpty()) {
            return;
        }
        int at = -1;
        String now = profile();
        for (int i = 0; i < names.size(); i++) {
            if (word("profile." + names.get(i), names.get(i)).equals(now)) {
                at = i;
            }
        }
        at = ((at + by) % names.size() + names.size()) % names.size();
        for (Map.Entry<String, String> entry : values(names.get(at), 0).entrySet()) {
            Option option = pack.options.get(entry.getKey());
            if (option != null && option.values.contains(entry.getValue())) {
                option.value = entry.getValue();
            }
        }
    }

    private static boolean changed;

    @Override
    protected void mouseClicked(int x, int y, int button) {
        back = button == 1;
        super.mouseClicked(x, y, 0);
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == 1) {
            leave();
            return;
        }
        if (button.id == 2 || button.id == 3) {
            page += button.id == 2 ? -1 : 1;
        } else if (button.id == 4) {
            for (Option option : pack.options.values()) {
                option.value = option.first;
            }
            changed = true;
        } else {
            String item = entries.get(button);
            if (item == null) {
                return;
            }
            if (item.startsWith("[")) {
                mc.displayGuiScreen(new ShaderOptionsScreen(this, item.substring(1, item.length() - 1)));
                return;
            }
            if (item.equals("<profile>")) {
                nextProfile(back ? -1 : 1);
            } else if (pack.options.containsKey(item)) {
                pack.options.get(item).next(back ? -1 : 1);
            }
            changed = true;
        }
        initGui();
    }

    private void leave() {
        if (name.isEmpty() && changed) {
            changed = false;
            PackStore.save(pack);
            Shaders.reload();
        }
        mc.displayGuiScreen(parent);
    }

    @Override
    public void drawScreen(int x, int y, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(fontRendererObj, name.isEmpty() ? pack.name : word("screen." + name, name), width / 2, 12, 0xFFFFFF);
        super.drawScreen(x, y, partialTicks);
    }

    @Override
    protected void keyTyped(char letter, int key) {
        if (key == 1) {
            leave();
        }
    }
}
