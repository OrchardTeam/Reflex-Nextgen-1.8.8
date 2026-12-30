/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.hud.impl.cps;

import reflex.client.feature.hud.TextHud;
import reflex.client.feature.module.Setting;

public class CpsModule extends TextHud {
    private final Setting count = new Setting("Count", "Left", "Both");
    private final Setting text = new Setting("Text", "CPS: 1", "1 CPS", "1", "[1 CPS]");

    public CpsModule() {
        super("CPS");
        addSetting(color);
        addSetting(count);
        addSetting(text);
        addLook();
        x = 2;
        y = 22;
    }

    protected String[] lines() {
        String both = count.index == 1 && !mini ? " | " + Clicks.right() : "";
        return new String[] { text.get().replace("1", Clicks.left() + both) };
    }
}
