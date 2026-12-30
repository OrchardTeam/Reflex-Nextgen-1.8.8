/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.chat;

import reflex.client.feature.module.Module;
import reflex.client.feature.module.setting.SliderSetting;

/**
 * The mod for smooth chat
 */
public class SmoothChatModule extends Module {
    private static SmoothChatModule instance;

    private final SliderSetting speed = new SliderSetting("Speed", 100, 25, 300, "%");

    public SmoothChatModule() {
        super("Smooth Chat");
        addSetting(speed);
        instance = this;
    }

    public static float speed() {
        return instance.speed.value / 100.0F;
    }

    public static boolean on() {
        return instance != null && instance.enabled;
    }
}