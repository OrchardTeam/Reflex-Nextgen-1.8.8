/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.hud.impl.coords;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.util.MathHelper;
import reflex.client.feature.hud.TextHud;
import reflex.client.feature.module.Setting;

public class CoordsModule extends TextHud {
    private final Setting layout = new Setting("Layout", "Stacked", "One line");
    private final Setting names = new Setting("Letters", "X: 1", "X 1", "1");

    public CoordsModule() {
        super("Coords");
        addSetting(color);
        addSetting(layout);
        addSetting(names);
        addSetting(align);
        align.onlyWhen(layout, 0);
        addLook();
        x = 2;
        y = 34;
    }

    protected String[] lines() {
        Entity player = Minecraft.getMinecraft().thePlayer;
        String[] all = { "X", "Y", "Z" };
        for (int i = 0; i < 3; i++) {
            all[i] = names.get().replace("X", all[i]).replace("1", String.valueOf(spot(player, i)));
        }
        return layout.index == 0 || mini ? all : new String[] { all[0] + " " + all[1] + " " + all[2] };
    }

    public static int spot(Entity player, int side) {
        if (player == null) {
            return side == 1 ? 64 : 0;
        }
        return MathHelper.floor_double(side == 0 ? player.posX : side == 1 ? player.posY : player.posZ);
    }
}
