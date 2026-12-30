package me.wesley1808.servercore.common.dynamic;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.server.MinecraftServer;

public class DynamicManager {
    private static final List<LinkedSetting> SETTINGS = new ArrayList<>();

    private static boolean enabled;
    private static int targetMspt = 35;

    private static double averageTickTime;
    private static int count;

    static {
        List<Setting> settings = defaultSettings();
        for (Setting setting : settings) {
            SETTINGS.add(new LinkedSetting(setting));
        }

        for (int i = 0; i < SETTINGS.size(); i++) {
            LinkedSetting linked = SETTINGS.get(i);
            linked.initialize(
                    i == 0 ? null : SETTINGS.get(i - 1),
                    i == SETTINGS.size() - 1 ? null : SETTINGS.get(i + 1)
            );
        }
    }

    private static List<Setting> defaultSettings() {
        List<Setting> settings = new ArrayList<>();
        settings.add(new Setting(DynamicSetting.CHUNK_TICK_DISTANCE, 10, 6, 1, 15));
        settings.add(new Setting(DynamicSetting.MOBCAP_PERCENTAGE, 100, 50, 10, 15));
        settings.add(new Setting(DynamicSetting.CHUNK_TICK_DISTANCE, 6, 2, 1, 15));
        settings.add(new Setting(DynamicSetting.MOBCAP_PERCENTAGE, 50, 30, 10, 15));
        return settings;
    }

    public static void configure(int target) {
        enabled = target > 0;
        targetMspt = target;
        DynamicSetting.resetAll();
    }

    public static void update(MinecraftServer server) {
        if (enabled && server.getTickCounter() % 20 == 0) {
            updateValues(server);
            runPerformanceChecks();
        }
    }

    private static void updateValues(MinecraftServer server) {
        averageTickTime = calculateAverageTickTime(server);
        count++;
    }

    private static double calculateAverageTickTime(MinecraftServer server) {
        double total = 0;
        for (long time : server.tickTimeArray) {
            total += (double) time;
        }
        return total / server.tickTimeArray.length / 1000000.0;
    }

    private static void runPerformanceChecks() {
        final boolean decrease = averageTickTime > targetMspt + 5;
        final boolean increase = averageTickTime < Math.max(targetMspt - 5, 2);

        if (decrease || increase) {
            for (int i = 0; i < SETTINGS.size(); i++) {
                LinkedSetting setting = SETTINGS.get(increase ? SETTINGS.size() - 1 - i : i);
                if (setting.shouldRun(count) && setting.modify(increase)) {
                    break;
                }
            }
        }
    }

    public static double getAverageTickTime() {
        return averageTickTime;
    }
}
