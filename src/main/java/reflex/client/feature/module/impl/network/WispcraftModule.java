/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.network;

import net.lax1dude.eaglercraft.v1_8.internal.PlatformWispcraft;
import reflex.client.feature.module.Module;
import reflex.client.feature.module.setting.ButtonSetting;

public class WispcraftModule extends Module {
    private static WispcraftModule instance;

    public WispcraftModule() {
        super("Wispcraft");
        enabled = true;
        addSetting(new ButtonSetting("Accounts and proxy", "Click again to open", PlatformWispcraft::open));
        instance = this;
    }

    public static boolean blocks(String address) {
        return instance != null && !instance.enabled && address.contains("java://");
    }
}
