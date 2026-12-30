/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.world;

import reflex.client.feature.module.Module;
import reflex.client.feature.module.Setting;
import reflex.client.feature.module.setting.SliderSetting;
import reflex.client.feature.module.setting.SwitchSetting;

public class WeatherModule extends Module {
    private static WeatherModule instance;

    private final Setting weather = new Setting("Weather", "Clear", "Rain", "Snow", "Thunder");
    private final SliderSetting strength = new SliderSetting("Strength", 100, 10, 100, "%");
    private final SwitchSetting everywhere = new SwitchSetting("In deserts too", true);
    private final SwitchSetting splash = new SwitchSetting("Splashes", true);
    private final SliderSetting volume = new SliderSetting("Rain volume", 100, 0, 100, "%");

    public WeatherModule() {
        super("Weather Changer");
        addSetting(weather);
        addSetting(strength);
        addSetting(everywhere);
        addSetting(splash);
        addSetting(volume);
        instance = this;
    }

    public static boolean on() {
        return instance != null && instance.enabled;
    }

    public static float rain() {
        return instance.weather.index == 0 ? 0.0F : instance.strength.value / 100.0F;
    }

    public static float thunder() {
        return instance.weather.index == 3 ? instance.strength.value / 100.0F : 0.0F;
    }

    public static boolean snow() {
        return on() && instance.weather.index == 2;
    }

    public static boolean everywhere() {
        return on() && instance.everywhere.isOn();
    }

    public static boolean splash() {
        return !on() || instance.splash.isOn() && !snow();
    }

    public static float volume() {
        return on() ? snow() ? 0.0F : instance.volume.value / 100.0F : 1.0F;
    }
}
