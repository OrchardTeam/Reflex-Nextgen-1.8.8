/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.debug;

import java.util.List;
import java.util.function.Supplier;

import net.minecraft.client.Minecraft;

import reflex.client.feature.module.Module;
import reflex.client.feature.module.setting.SliderSetting;

public class DebugCacheModule extends Module {
    private static DebugCacheModule instance;

    private final SliderSetting often = new SliderSetting("Refresh every", 100, 50, 1000, "ms");

    private List<String> left;
    private List<String> right;
    private long leftAt;
    private long rightAt;

    public DebugCacheModule() {
        super("F3 Cache");
        addSetting(often);
        enabled = true;
        instance = this;
    }

    public static List<String> left(Supplier<List<String>> lines) {
        if (instance == null || !instance.enabled) {
            return lines.get();
        }
        long now = Minecraft.getSystemTime();
        if (instance.left == null || now - instance.leftAt >= instance.often.value) {
            instance.left = lines.get();
            instance.leftAt = now;
        }
        return instance.left;
    }

    public static List<String> right(Supplier<List<String>> lines) {
        if (instance == null || !instance.enabled) {
            return lines.get();
        }
        long now = Minecraft.getSystemTime();
        if (instance.right == null || now - instance.rightAt >= instance.often.value) {
            instance.right = lines.get();
            instance.rightAt = now;
        }
        return instance.right;
    }
}
