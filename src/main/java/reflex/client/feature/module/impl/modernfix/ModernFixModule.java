/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.modernfix;

import org.embeddedt.modernfix.render.SimpleItemModelView;

import reflex.client.feature.module.Module;
import reflex.client.feature.module.setting.SwitchSetting;

public class ModernFixModule extends Module {
    private static ModernFixModule instance;

    private final SwitchSetting items = new SwitchSetting("Faster items in menus", true);

    public ModernFixModule() {
        super("ModernFix");
        addSetting(items);
        instance = this;
    }

    public static void frame() {
        SimpleItemModelView.enabled = instance.enabled && instance.items.isOn();
    }
}
