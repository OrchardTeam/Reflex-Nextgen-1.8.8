/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.network;

import net.lax1dude.eaglercraft.v1_8.internal.PlatformWispcraft;
import reflex.client.feature.module.Module;
import reflex.client.feature.module.setting.ButtonSetting;
import reflex.client.feature.module.setting.SwitchSetting;
import reflex.client.feature.module.setting.TextSetting;

public class WispcraftModule extends Module {
    private static final String SURE = "Click again";

    private static WispcraftModule instance;

    private final TextSetting proxy = new TextSetting("Proxy", PlatformWispcraft.getProxy()) {
        public boolean saves() {
            return false;
        }
    };
    private final SwitchSetting inList = new SwitchSetting("Show in server list", true);
    private String lastProxy = proxy.text;

    public WispcraftModule() {
        super("Wispcraft");
        enabled = true;
        addSetting(proxy);
        addSetting(new ButtonSetting("Use the default proxy", SURE, () -> proxy.text = ""));
        addSetting(new ButtonSetting("Microsoft accounts", SURE, PlatformWispcraft::open));
        addSetting(inList);
        instance = this;
    }

    public static boolean blocks(String address) {
        return instance != null && !instance.enabled && address.contains("java://");
    }

    public static boolean hides(String address) {
        return instance != null && address.equals("settings://")
                && (!instance.enabled || !instance.inList.isOn());
    }

    public static void send() {
        if (instance == null) {
            return;
        }
        PlatformWispcraft.enable(instance.enabled);
        if (!instance.proxy.text.equals(instance.lastProxy)) {
            PlatformWispcraft.setProxy(instance.proxy.text);
        }
        instance.lastProxy = PlatformWispcraft.getProxy();
        instance.proxy.text = instance.lastProxy;
    }
}
