/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.particlecore;

import me.fzzyhmstrs.particle_core.PcConfig;

import reflex.client.feature.module.Module;
import reflex.client.feature.module.setting.SliderSetting;
import reflex.client.feature.module.setting.SwitchSetting;

public class ParticleCoreModule extends Module {
    private static ParticleCoreModule instance;

    private final SwitchSetting cull = new SwitchSetting("Skip off screen ones", true);
    private final SwitchSetting light = new SwitchSetting("Cache light", true);
    private final SliderSetting distance = new SliderSetting("Distance", 100, 10, 100, "%");

    public ParticleCoreModule() {
        super("Particle Core");
        addSetting(cull);
        addSetting(light);
        addSetting(distance);
        enabled = true;
        instance = this;
    }

    public static void frame() {
        PcConfig.cullParticles = instance.enabled && instance.cull.isOn();
        PcConfig.cacheLight = instance.enabled && instance.light.isOn();
        PcConfig.particleRenderDistanceMultiplier = instance.enabled ? instance.distance.value / 100.0 : 1000;
    }
}
