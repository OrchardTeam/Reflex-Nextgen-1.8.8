/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.tab;

import reflex.client.feature.module.Module;
import reflex.client.feature.module.setting.SliderSetting;

/**
 * The Module for the tab slide
 */
public class TabSlideModule extends Module {
    private static TabSlideModule instance;

    private final SliderSetting speed = new SliderSetting("Speed", 100, 25, 300, "%");

    public TabSlideModule() {
        super("Tab Slide");
        addSetting(speed);
        enabled = true;
        instance = this;
    }

    public static float speed() {
        return instance.speed.value / 100.0F;
    }

    public static boolean on() {
        return instance != null && instance.enabled;
    }
}