/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.sodium;

import reflex.client.feature.module.Module;
import reflex.client.feature.module.setting.SwitchSetting;

public class SodiumModule extends Module {
    private static SodiumModule instance;

    private final SwitchSetting search = new SwitchSetting("Fast chunk search", true);
    private final SwitchSetting fog = new SwitchSetting("Skip chunks in fog", true);
    private final SwitchSetting faces = new SwitchSetting("Skip faces turned away", true);

    public SodiumModule() {
        super("Sodium");
        addSetting(search);
        addSetting(fog);
        addSetting(faces);
        enabled = true;
        instance = this;
    }

    public static boolean search() {
        return instance != null && instance.enabled && instance.search.isOn();
    }

    public static boolean fog() {
        return instance.fog.isOn();
    }

    public static boolean faces() {
        return instance != null && instance.enabled && instance.faces.isOn();
    }
}
