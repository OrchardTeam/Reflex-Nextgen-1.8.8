/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.world;

import java.util.Calendar;

import reflex.client.feature.module.Module;
import reflex.client.feature.module.Setting;
import reflex.client.feature.module.setting.SliderSetting;
import velour.base.motion.Clock;

public class TimeModule extends Module {
    private static TimeModule instance;

    private final Setting mode = new Setting("Mode", "Pick a time", "Your real time", "Fast");
    private final SliderSetting hour = new SliderSetting("Hour", 12, 0, 23, ":00");
    private final SliderSetting minute = new SliderSetting("Minute", 0, 0, 59, "");
    private final SliderSetting speed = new SliderSetting("Speed", 20, 1, 200, "x");
    private final Setting moon = new Setting("Moon", "Normal", "Full", "Three quarters", "Half", "Quarter", "New");

    public TimeModule() {
        super("Time Changer");
        hour.onlyWhen(mode, 0);
        minute.onlyWhen(mode, 0);
        speed.onlyWhen(mode, 2);
        addSetting(mode);
        addSetting(hour);
        addSetting(minute);
        addSetting(speed);
        addSetting(moon);
        instance = this;
    }

    public static boolean on() {
        return instance != null && instance.enabled;
    }

    public static float angle() {
        double time = instance.time();
        double part = time / 24000 - 0.25;
        part -= Math.floor(part);
        double curve = 1 - (Math.cos(part * Math.PI) + 1) / 2;
        return (float) (part + (curve - part) / 3);
    }

    private double time() {
        if (mode.index == 2) {
            return Clock.now() / 50 * speed.value % 24000;
        }
        double hours = hour.value + minute.value / 60.0;
        if (mode.index == 1) {
            Calendar now = Calendar.getInstance();
            hours = now.get(Calendar.HOUR_OF_DAY) + now.get(Calendar.MINUTE) / 60.0;
        }
        return (hours * 1000 + 18000) % 24000;
    }

    public static int moon(int phase) {
        return on() && instance.moon.index > 0 ? instance.moon.index - 1 : phase;
    }
}
