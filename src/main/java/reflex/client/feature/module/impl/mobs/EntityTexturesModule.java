/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */
package reflex.client.feature.module.impl.mobs;

import reflex.client.feature.module.Module;
import reflex.client.feature.module.Setting;
import reflex.client.feature.module.setting.SliderSetting;
import reflex.client.feature.module.setting.SwitchSetting;

import traben.entity_texture_features.ETF;
import traben.entity_texture_features.config.ETFConfig;
import traben.entity_texture_features.features.ETFManager;

public class EntityTexturesModule extends Module {
    private static EntityTexturesModule instance;

    private final SwitchSetting randomTextures = new SwitchSetting("random entities", true);
    private final SwitchSetting emissiveTextures = new SwitchSetting("emissive", true);
    private final Setting emissiveMode = new Setting("emissive mode", "bright", "dull");
    private final SwitchSetting blinking = new SwitchSetting("blinking", true);
    private final Setting updateSpeed = new Setting("update speed", "fast", "instant", "fast", "average", "slow",
            "never");
    private final SliderSetting blinkRate = new SliderSetting("blink frequency", 150, 10, 600, "ticks");
    private final SwitchSetting zPatch = new SwitchSetting("patch z-fighting", true);
    private final SwitchSetting logInit = new SwitchSetting("log textures", false);

    public EntityTexturesModule() {
        super("Custom Entity Textures");
        enabled = true;
        instance = this;

        addSetting(randomTextures);
        addSetting(emissiveTextures);
        addSetting(emissiveMode);
        emissiveMode.onlyWhen(emissiveTextures, 1);
        addSetting(blinking);
        addSetting(blinkRate);
        blinkRate.onlyWhen(blinking, 1);
        addSetting(updateSpeed);
        addSetting(zPatch);
        addSetting(logInit);
    }

    public static void frame() {
        if (instance == null) {
            return;
        }
        ETFManager.enabled = instance.enabled;

        ETFConfig config = ETF.config();
        config.enableCustomTextures = instance.randomTextures.isOn();
        config.enableEmissiveTextures = instance.emissiveTextures.isOn();
        config.emissiveRenderMode = instance.emissiveMode.get().equals("dull")
                ? ETFConfig.EmissiveRenderModes.DULL
                : ETFConfig.EmissiveRenderModes.BRIGHT;
        config.enableBlinking = instance.blinking.isOn();
        config.blinkFrequency = instance.blinkRate.value;
        config.enableTexturePatching = instance.zPatch.isOn();
        config.logTextureDataInitialization = instance.logInit.isOn();

        String speed = instance.updateSpeed.get();
        if (speed.equals("instant")) {
            config.textureUpdateDelayTicks = 1;
        } else if (speed.equals("fast")) {
            config.textureUpdateDelayTicks = 5;
        } else if (speed.equals("average")) {
            config.textureUpdateDelayTicks = 20;
        } else if (speed.equals("slow")) {
            config.textureUpdateDelayTicks = 80;
        } else {
            config.textureUpdateDelayTicks = -1;
        }
    }
}
