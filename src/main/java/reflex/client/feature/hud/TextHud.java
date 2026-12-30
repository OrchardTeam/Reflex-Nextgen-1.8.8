/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import reflex.client.feature.module.Module;
import reflex.client.feature.module.Setting;
import reflex.client.feature.module.setting.ColorSetting;
import reflex.client.feature.module.setting.SwitchSetting;

public abstract class TextHud extends Module {
    protected final ColorSetting color = new ColorSetting("Color", 0xFFFFFFFF);
    protected final SwitchSetting shadow = new SwitchSetting("Shadow", true);
    protected final Setting align = new Setting("Align", "Left", "Middle", "Right");
    protected final SwitchSetting background = new SwitchSetting("Background", false);
    private Background back;

    public TextHud(String name) {
        super(name);
    }

    protected void addLook() {
        addSetting(shadow);
        addSetting(background);
        back = new Background(this, 0xFF000000, 45);
        back.onlyWhen(background, 1);
        back.addBox(this);
    }

    protected abstract String[] lines();

    public void draw() {
        String[] lines = lines();
        if (lines.length == 0) {
            return;
        }
        int width = getWidth();
        if (!mini) {
            back.box(x, y, width, getHeight(), background.isOn());
        }
        FontRenderer font = Minecraft.getMinecraft().fontRendererObj;
        for (int i = 0; i < lines.length; i++) {
            int left = x + (width - font.getStringWidth(lines[i])) * align.index / 2;
            font.drawString(lines[i], (float) left, (float) (y + i * 10), color.color(), shadow.isOn());
        }
    }

    public int getWidth() {
        int widest = 0;
        for (String line : lines()) {
            widest = Math.max(widest, Minecraft.getMinecraft().fontRendererObj.getStringWidth(line));
        }
        return widest;
    }

    public int getHeight() {
        return Math.max(0, lines().length * 10 - 1);
    }
}
