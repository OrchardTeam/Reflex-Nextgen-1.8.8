/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.blur;

import reflex.client.feature.module.Module;
import reflex.client.feature.module.Setting;
import reflex.client.feature.module.setting.SliderSetting;
import velour.base.effect.MotionBlur;

/**
 * Blurs the world when you turn
 */
public class MotionBlurModule extends Module {
    private static final int[] SAMPLES = { 12, 20, 7 };

    private static MotionBlurModule instance;

    private final SliderSetting strength = new SliderSetting("Strength", 100, 10, 200, "%");
    private final Setting quality = new Setting("Quality", "High", "MEGGA", "Low");

    public MotionBlurModule() {
        super("Motion Blur");
        addSetting(strength);
        addSetting(quality);
        instance = this;
    }

    public static void blur() {
        if (instance == null || !instance.enabled) {
            MotionBlur.reset();
            return;
        }

        MotionBlur.draw(instance.strength.value / 100.0, SAMPLES[instance.quality.index]);
    }
}