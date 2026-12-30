/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.hud;

import reflex.client.feature.module.Module;
import reflex.client.feature.module.Setting;
import reflex.client.feature.module.setting.ColorSetting;
import reflex.client.feature.module.setting.SliderSetting;
import reflex.client.feature.module.setting.SwitchSetting;
import velour.base.color.Colors;
import velour.base.draw.Rects;

public class Background {
    private final ColorSetting color;
    private final SliderSetting strength;
    private SliderSetting padding;
    private SliderSetting round;
    private SwitchSetting border;
    private ColorSetting borderColor;
    private SliderSetting borderWidth;

    public Background(Module module, int color, int percent) {
        this.color = new ColorSetting("Background color", color);
        strength = new SliderSetting("Background strength", percent, 0, 100, "%");
        module.settings.add(this.color);
        module.settings.add(strength);
    }

    public void addBox(Module module) {
        addBox(module, 2, 3);
    }

    public void addBox(Module module, int space, int corner) {
        padding = new SliderSetting("Padding", space, 0, 12, "");
        round = new SliderSetting("Rounding", corner, 0, 12, "");
        border = new SwitchSetting("Border", false);
        borderColor = new ColorSetting("Border color", 0xFFFFFFFF);
        borderWidth = new SliderSetting("Border width", 1, 1, 4, "");
        borderColor.onlyWhen(border, 1);
        borderWidth.onlyWhen(border, 1);
        module.settings.add(padding);
        module.settings.add(round);
        module.settings.add(border);
        module.settings.add(borderColor);
        module.settings.add(borderWidth);
    }

    public void onlyWhen(Setting setting, int picked) {
        color.onlyWhen(setting, picked);
        strength.onlyWhen(setting, picked);
    }

    public int padding() {
        return padding.value;
    }

    public int round() {
        return round.value;
    }

    public void box(int x, int y, int width, int height, boolean filled) {
        int pad = padding.value;
        int wide = width + pad * 2;
        int tall = height + pad * 2;
        double corner = Math.min(round.value, Math.min(wide, tall) / 2.0);
        if (filled) {
            Rects.rounded(x - pad, y - pad, wide, tall, corner, get());
        }
        if (border.isOn()) {
            Rects.outline(x - pad, y - pad, wide, tall, corner, borderWidth.value, borderColor.color());
        }
    }

    public int get() {
        return Colors.fade(color.color(), strength.value / 100.0);
    }
}
