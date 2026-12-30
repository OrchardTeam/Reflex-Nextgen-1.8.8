/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.servercore;

import reflex.client.feature.module.Module;
import reflex.client.feature.module.setting.SliderSetting;

public class ServerCoreModule extends Module {
    private static ServerCoreModule instance;

    private final SliderSetting target = new SliderSetting("Keep ticks under", 35, 10, 45, "ms");

    public ServerCoreModule() {
        super("ServerCore");
        addSetting(target);
        instance = this;
    }

    public static int target() {
        return instance != null && instance.enabled ? (int) instance.target.value : 0;
    }
}
