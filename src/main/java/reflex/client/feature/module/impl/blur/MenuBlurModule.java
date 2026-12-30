/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.blur;

import net.minecraft.client.Minecraft;
import reflex.client.feature.module.Module;
import reflex.client.feature.module.setting.SliderSetting;
import velour.base.effect.MenuBlur;

/**
 * Blurs the game behind all menus
 */
public class MenuBlurModule extends Module {
    private static MenuBlurModule instance;

    private final SliderSetting strength = new SliderSetting("Strength", 100, 10, 200, "%");

    public MenuBlurModule() {
        super("Menu Blur");
        addSetting(strength);
        instance = this;
    }

    public static boolean on() {
        return instance != null && instance.enabled;
    }

    public static boolean blur() {
        if (!on()) {
            return false;
        }

        MenuBlur.draw(instance.strength.value / 100.0);
        return true;
    }

    public static void fadeOut() {
        if (on() && Minecraft.getMinecraft().currentScreen == null) {
            MenuBlur.fadeOut(instance.strength.value / 100.0);
        }
    }
}