/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.network;

import net.lax1dude.eaglercraft.v1_8.internal.PlatformWispcraft;
import reflex.client.feature.module.Module;
import reflex.client.feature.module.setting.GridSetting;

public class ProtocolModule extends Module {
    private static final int AUTO = -1;
    private static final int NORMAL = 47;

    private static final String[] NAMES = {
            "Auto", "26.4.1", "26.4", "26.3", "26.2", "26.1", "1.21.11", "1.21.9-10", "1.21.7-8", "1.21.6", "1.21.5", "1.21.4",
            "1.21.2-3", "1.21-1.21.1", "1.20.5-6", "1.20.3-4", "1.20.2", "1.20-1.20.1", "1.19.4", "1.19.3",
            "1.19.1-2", "1.19", "1.18.2", "1.18-1.18.1", "1.17.1", "1.17", "1.16.4-5", "1.16.3", "1.16.2",
            "1.16.1", "1.16", "1.15.2", "1.15.1", "1.15", "1.14.4", "1.14.3", "1.14.2", "1.14.1", "1.14",
            "1.13.2", "1.13.1", "1.13", "1.12.2", "1.12.1", "1.12", "1.11.1-2", "1.11", "1.10", "1.9.3-4",
            "1.9.2", "1.9.1", "1.9", "1.8"
    };
    private static final int[] NUMBERS = {
            AUTO, 779, 778, 777, 776, 775, 774, 773, 772, 771, 770, 769, 768, 767, 766, 765, 764, 763, 762, 761, 760,
            759, 758, 757, 756, 755, 754, 753, 751, 736, 735, 578, 575, 573, 498, 490, 485, 480, 477, 404,
            401, 393, 340, 338, 335, 316, 315, 210, 110, 109, 108, 107, NORMAL
    };

    private static ProtocolModule instance;

    private final GridSetting version = new GridSetting("Version", NAMES);

    public ProtocolModule() {
        super("Protocol");
        enabled = true;
        addSetting(version);
        instance = this;
    }

    public static void send() {
        if (instance != null) {
            PlatformWispcraft.protocol(instance.enabled ? NUMBERS[instance.version.index] : NORMAL);
        }
    }
}
