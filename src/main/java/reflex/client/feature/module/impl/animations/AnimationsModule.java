/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.animations;

import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityWitch;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumAction;
import net.minecraft.util.MovingObjectPosition;
import net.lax1dude.eaglercraft.v1_8.opengl.GlStateManager;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import reflex.client.feature.module.Module;
import reflex.client.feature.module.Setting;
import reflex.client.feature.module.setting.SliderSetting;
import reflex.client.feature.module.setting.SwitchSetting;

public class AnimationsModule extends Module {
    private static AnimationsModule instance;

    private final SwitchSetting items = new SwitchSetting("1.7 item position", true);
    private final SwitchSetting others = new SwitchSetting("1.7 third person items", true);
    private final SwitchSetting block = new SwitchSetting("Block hitting", true);
    private final SwitchSetting eat = new SwitchSetting("Swing while eating", true);
    private final SwitchSetting bow = new SwitchSetting("Swing while using a bow", true);
    private final SwitchSetting punch = new SwitchSetting("Punch blocks while using", true);
    private final SwitchSetting arm = new SwitchSetting("1.7 blocking arm", true);
    private final SwitchSetting rod = new SwitchSetting("1.7 fishing line", true);
    private final SwitchSetting equip = new SwitchSetting("1.7 item switching", true);
    private final Setting hearts = new Setting("Hearts", "1.7", "1.8", "No flash");
    private final SliderSetting right = new SliderSetting("Item left and right", 0, -50, 50, "");
    private final SliderSetting up = new SliderSetting("Item up and down", 0, -50, 50, "");
    private final SliderSetting forward = new SliderSetting("Item closer or farther", 0, -50, 50, "");
    private final SliderSetting big = new SliderSetting("Item size", 100, 50, 150, "%");

    public AnimationsModule() {
        super("Animations");
        addSetting(items);
        addSetting(others);
        addSetting(block);
        addSetting(eat);
        addSetting(bow);
        addSetting(punch);
        addSetting(arm);
        addSetting(rod);
        addSetting(equip);
        addSetting(hearts);
        addSetting(right);
        addSetting(up);
        addSetting(forward);
        addSetting(big);
        instance = this;
    }

    private static boolean on(SwitchSetting setting) {
        return instance.enabled && setting.isOn();
    }

    public static float swing(EnumAction action, float swing) {
        if (instance == null) {
            return 0.0F;
        }
        SwitchSetting setting = action == EnumAction.BLOCK ? instance.block
                : action == EnumAction.BOW ? instance.bow : instance.eat;
        return on(setting) ? swing : 0.0F;
    }

    public static boolean items() {
        return instance != null && on(instance.items);
    }

    public static boolean wants(IBakedModel model, EntityLivingBase holder, TransformType type) {
        if (instance == null || holder == null || model.isGui3d() || model.isBuiltInRenderer()) {
            return false;
        }
        if (type == TransformType.FIRST_PERSON) {
            return on(instance.items);
        }
        return type == TransformType.THIRD_PERSON && on(instance.others) && !(holder instanceof EntityWitch);
    }

    public static boolean stick() {
        return instance != null && on(instance.others);
    }

    public static boolean arm() {
        return instance != null && on(instance.arm);
    }

    public static boolean rod() {
        return instance != null && on(instance.rod);
    }

    public static boolean equip() {
        return instance != null && on(instance.equip);
    }

    public static int hearts() {
        return instance == null || !instance.enabled ? 1 : instance.hearts.index;
    }

    public static void move() {
        if (instance != null && instance.enabled) {
            GlStateManager.translate(instance.right.value / 100.0F, instance.up.value / 100.0F,
                    -instance.forward.value / 100.0F);
        }
    }

    public static void size() {
        if (instance != null && instance.enabled && instance.big.value != 100) {
            float size = instance.big.value / 100.0F;
            GlStateManager.scale(size, size, size);
        }
    }

    public static void punch(EntityPlayer player, MovingObjectPosition hit, boolean attacking) {
        if (instance == null || !on(instance.punch) || !attacking || hit == null
                || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
            return;
        }
        if (!player.isSwingInProgress || player.swingProgressInt >= 3 || player.swingProgressInt < 0) {
            player.swingProgressInt = -1;
            player.isSwingInProgress = true;
        }
    }
}
