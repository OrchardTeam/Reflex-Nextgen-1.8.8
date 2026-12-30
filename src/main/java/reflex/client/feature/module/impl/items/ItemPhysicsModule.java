/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.items;

import net.lax1dude.eaglercraft.v1_8.opengl.GlStateManager;
import net.minecraft.entity.item.EntityItem;
import reflex.client.feature.module.Module;
import reflex.client.feature.module.setting.SliderSetting;
import reflex.client.feature.module.setting.SwitchSetting;
import velour.base.motion.Clock;

public class ItemPhysicsModule extends Module {
    private static ItemPhysicsModule instance;

    private final SwitchSetting spin = new SwitchSetting("Spin in the air", true);
    private final SliderSetting speed = new SliderSetting("Spin speed", 100, 10, 400, "%");
    private final SwitchSetting flat = new SwitchSetting("Lie flat", true);
    private final SwitchSetting random = new SwitchSetting("Random direction", true);
    private final SliderSetting fall = new SliderSetting("Landing speed", 100, 20, 300, "%");
    private final SliderSetting big = new SliderSetting("Item size", 100, 25, 250, "%");
    private final SliderSetting most = new SliderSetting("Most in a stack", 5, 1, 5, "");

    public ItemPhysicsModule() {
        super("Item Physics");
        speed.onlyWhen(spin, 1);
        addSetting(spin);
        addSetting(speed);
        addSetting(flat);
        addSetting(random);
        addSetting(fall);
        addSetting(big);
        addSetting(most);
        instance = this;
    }

    public static boolean on() {
        return instance != null && instance.enabled;
    }

    public static int copies(int copies) {
        return on() ? Math.min(copies, instance.most.value) : copies;
    }

    public static void place(EntityItem item, double x, double y, double z, boolean block, float ground) {
        double turn = instance.turn(item, block);
        float size = instance.big.value / 100.0F;
        double tilt = Math.abs(Math.sin(Math.toRadians(turn)));
        double tall = (block ? 0.125 : 0.25 - 0.23 * tilt) * ground * size;
        GlStateManager.translate((float) x, (float) (y + tall), (float) z);
        if (instance.random.isOn()) {
            GlStateManager.rotate(item.hoverStart * 57.295776F, 0.0F, 1.0F, 0.0F);
        }
        GlStateManager.rotate((float) turn, 1.0F, 0.0F, 0.0F);
        GlStateManager.scale(size, size, size);
    }

    private double turn(EntityItem item, boolean block) {
        double now = Clock.now();
        double rest = flat.isOn() && !block ? -90 : 0;
        if (item.physicsTime == 0) {
            item.physicsTurn = rest;
        }
        double passed = item.physicsTime == 0 ? 0 : Math.min(100, now - item.physicsTime);
        item.physicsTime = now;

        if (!item.onGround && !item.isInWater()) {
            if (spin.isOn()) {
                item.physicsTurn -= passed * 0.5 * speed.value / 100.0;
            }
        } else {
            double target = rest + Math.round((item.physicsTurn - rest) / 360) * 360;
            item.physicsTurn += (target - item.physicsTurn) * (1 - Math.exp(-passed * fall.value / 6000.0));
        }
        return item.physicsTurn;
    }
}
