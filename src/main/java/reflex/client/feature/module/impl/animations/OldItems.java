/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.animations;

import net.lax1dude.eaglercraft.v1_8.opengl.GlStateManager;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;

public class OldItems {
    public static void apply(ItemStack stack, EntityLivingBase holder, TransformType type) {
        GlStateManager.scale(0.5F, 0.5F, 0.5F);
        if (type == TransformType.THIRD_PERSON) {
            third(stack, holder);
        } else if (stack.getItem().shouldRotateAroundWhenRendering()) {
            GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
        }
        sprite();
    }

    private static void sprite() {
        GlStateManager.translate(0.0F, -0.3F, 0.0F);
        GlStateManager.scale(1.5F, 1.5F, 1.5F);
        GlStateManager.rotate(50.0F, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(335.0F, 0.0F, 0.0F, 1.0F);
        GlStateManager.translate(-0.9375F, -0.0625F, 0.0F);

        GlStateManager.translate(1.0F, 0.0F, 0.46875F);
        GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
        GlStateManager.translate(0.5F, 0.5F, 0.5F);
        GlStateManager.scale(2.0F, 2.0F, 2.0F);
    }

    private static void third(ItemStack stack, EntityLivingBase holder) {
        Item item = stack.getItem();
        if (item == Items.bow) {
            GlStateManager.translate(0.0F, 0.125F, 0.3125F);
            GlStateManager.rotate(-20.0F, 0.0F, 1.0F, 0.0F);
            GlStateManager.scale(0.625F, -0.625F, 0.625F);
            GlStateManager.rotate(-100.0F, 1.0F, 0.0F, 0.0F);
            GlStateManager.rotate(45.0F, 0.0F, 1.0F, 0.0F);
        } else if (item.isFull3D()) {
            if (item.shouldRotateAroundWhenRendering()) {
                GlStateManager.rotate(180.0F, 0.0F, 0.0F, 1.0F);
                GlStateManager.translate(0.0F, -0.125F, 0.0F);
            }
            if (holder instanceof EntityPlayer && ((EntityPlayer) holder).getItemInUseCount() > 0
                    && stack.getItemUseAction() == EnumAction.BLOCK) {
                GlStateManager.translate(0.05F, 0.0F, -0.1F);
                GlStateManager.rotate(-50.0F, 0.0F, 1.0F, 0.0F);
                GlStateManager.rotate(-10.0F, 1.0F, 0.0F, 0.0F);
                GlStateManager.rotate(-60.0F, 0.0F, 0.0F, 1.0F);
            }
            GlStateManager.translate(0.0F, 0.1875F, 0.0F);
            GlStateManager.scale(0.625F, -0.625F, 0.625F);
            GlStateManager.rotate(-100.0F, 1.0F, 0.0F, 0.0F);
            GlStateManager.rotate(45.0F, 0.0F, 1.0F, 0.0F);
        } else {
            GlStateManager.translate(0.25F, 0.1875F, -0.1875F);
            GlStateManager.scale(0.375F, 0.375F, 0.375F);
            GlStateManager.rotate(60.0F, 0.0F, 0.0F, 1.0F);
            GlStateManager.rotate(-90.0F, 1.0F, 0.0F, 0.0F);
            GlStateManager.rotate(20.0F, 0.0F, 0.0F, 1.0F);
        }
    }

    public static boolean flips(ItemStack stack, TransformType type) {
        return type == TransformType.THIRD_PERSON && (stack.getItem() == Items.bow || stack.getItem().isFull3D());
    }

    public static void bow(ItemStack stack, int left, float partialTicks) {
        GlStateManager.rotate(-18.0F, 0.0F, 0.0F, 1.0F);
        GlStateManager.rotate(-12.0F, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(-8.0F, 1.0F, 0.0F, 0.0F);
        GlStateManager.translate(-0.9F, 0.2F, 0.0F);

        float used = stack.getMaxItemUseDuration() - (left - partialTicks + 1.0F);
        float pull = used / 20.0F;
        pull = Math.min(1.0F, (pull * pull + pull * 2.0F) / 3.0F);
        if (pull > 0.1F) {
            GlStateManager.translate(0.0F, MathHelper.sin((used - 0.1F) * 1.3F) * 0.01F * (pull - 0.1F), 0.0F);
        }

        GlStateManager.translate(0.0F, 0.0F, pull * 0.1F);
        GlStateManager.rotate(-335.0F, 0.0F, 0.0F, 1.0F);
        GlStateManager.rotate(-50.0F, 0.0F, 1.0F, 0.0F);
        GlStateManager.translate(0.0F, 0.5F, 0.0F);
        GlStateManager.scale(1.0F, 1.0F, 1.0F + pull * 0.2F);
        GlStateManager.translate(0.0F, -0.5F, 0.0F);
        GlStateManager.rotate(50.0F, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(335.0F, 0.0F, 0.0F, 1.0F);
    }
}
