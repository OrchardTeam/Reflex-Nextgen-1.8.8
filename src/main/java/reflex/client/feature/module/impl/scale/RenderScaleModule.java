/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.scale;

import reflex.client.feature.module.Module;
import reflex.client.feature.module.Setting;
import reflex.client.feature.module.setting.SliderSetting;

public class RenderScaleModule extends Module {
    private static RenderScaleModule instance;

    private final SliderSetting scale = new SliderSetting("Scale", 75, 25, 100, "%");
    private final Setting look = new Setting("Look", "Smooth", "Sharp");

    public RenderScaleModule() {
        super("Render Scale");
        addSetting(scale);
        addSetting(look);
        instance = this;
    }

    public static double scale() {
        return instance != null && instance.enabled ? instance.scale.value / 100.0 : 1;
    }

    public static boolean sharp() {
        return instance.look.index == 1;
    }
}
