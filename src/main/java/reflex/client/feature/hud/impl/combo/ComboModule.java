/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.hud.impl.combo;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import reflex.client.feature.gui.hudeditor.HudEditor;
import reflex.client.feature.hud.TextHud;
import reflex.client.feature.module.Setting;
import reflex.client.feature.module.setting.SliderSetting;
import reflex.client.feature.module.setting.SwitchSetting;
import velour.base.motion.Clock;

public class ComboModule extends TextHud {
    private static ComboModule instance;

    private final Setting text = new Setting("Text", "3 Combo", "Combo: 3", "3 Hits", "3x", "3");
    private final SwitchSetting zero = new SwitchSetting("Show at 0", false);
    private final SliderSetting from = new SliderSetting("Show from", 1, 1, 10, "");
    private final SliderSetting reset = new SliderSetting("Reset after", 3, 1, 15, "s");
    private final SwitchSetting hurt = new SwitchSetting("Reset when you get hit", true);
    private final SwitchSetting players = new SwitchSetting("Only players", false);

    private Entity target;
    private double attacked = -10000;
    private double landed = -10000;
    private int combo;

    public ComboModule() {
        super("Combo Counter");
        from.onlyWhen(zero, 0);
        addSetting(color);
        addSetting(text);
        addSetting(zero);
        addSetting(from);
        addSetting(reset);
        addSetting(hurt);
        addSetting(players);
        addLook();
        anchor = 4;
        y = 24;
        instance = this;
    }

    public static void attack(Entity entity) {
        if (instance == null || instance.players.isOn() && !(entity instanceof EntityPlayer)) {
            return;
        }
        if (entity != instance.target) {
            instance.combo = 0;
        }
        instance.target = entity;
        instance.attacked = Clock.now();
    }

    public static void hurt(Entity entity) {
        if (instance == null) {
            return;
        }
        if (entity == Minecraft.getMinecraft().thePlayer) {
            if (instance.hurt.isOn()) {
                instance.combo = 0;
            }
        } else if (entity == instance.target && Clock.now() - instance.attacked < 1000) {
            instance.combo = instance.count() + 1;
            instance.landed = Clock.now();
            instance.attacked = -10000;
        }
    }

    private int count() {
        return Clock.now() - landed > reset.value * 1000 ? 0 : combo;
    }

    protected String[] lines() {
        int count = count();
        if (count < (zero.isOn() ? 0 : from.value)) {
            if (!mini && !(Minecraft.getMinecraft().currentScreen instanceof HudEditor)) {
                return new String[0];
            }
            count = 3;
        }
        return new String[] { text.get().replace("3", String.valueOf(count)) };
    }
}
