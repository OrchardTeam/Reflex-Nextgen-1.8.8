/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.immediatelyfast;

import net.raphimc.immediatelyfast.feature.sign_text_buffering.SignTextCache;

import reflex.client.feature.module.Module;
import reflex.client.feature.module.setting.SwitchSetting;

public class ImmediatelyFastModule extends Module {
    private static ImmediatelyFastModule instance;

    private final SwitchSetting signs = new SwitchSetting("Cache sign text", true);

    public ImmediatelyFastModule() {
        super("ImmediatelyFast");
        addSetting(signs);
        enabled = true;
        instance = this;
    }

    public static void frame() {
        SignTextCache.enabled = instance.enabled && instance.signs.isOn();
    }
}
