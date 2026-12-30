/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.overlay;

import net.lax1dude.eaglercraft.v1_8.opengl.GlStateManager;
import net.lax1dude.eaglercraft.v1_8.opengl.RealOpenGLEnums;
import net.lax1dude.eaglercraft.v1_8.opengl.WorldRenderer;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import reflex.client.feature.module.Module;
import reflex.client.feature.module.Setting;
import reflex.client.feature.module.setting.ColorSetting;
import reflex.client.feature.module.setting.SliderSetting;
import reflex.client.feature.module.setting.SwitchSetting;
import velour.base.color.Colors;
import velour.base.motion.Clock;
import velour.base.motion.Follow;

public class BlockOverlayModule extends Module {
    private static BlockOverlayModule instance;

    private final SwitchSetting outline = new SwitchSetting("Outline", true);
    private final ColorSetting lineColor = new ColorSetting("Outline color", 0xFFFFFFFF);
    private final SliderSetting lineStrength = new SliderSetting("Outline strength", 80, 5, 100, "%");
    private final SliderSetting thick = new SliderSetting("Thickness", 3, 1, 20, "");
    private final SwitchSetting fill = new SwitchSetting("Fill", true);
    private final ColorSetting fillColor = new ColorSetting("Fill color", 0xFFFFFFFF);
    private final SliderSetting fillStrength = new SliderSetting("Fill strength", 15, 1, 100, "%");
    private final Setting part = new Setting("Part", "Whole block", "Side you look at");
    private final SwitchSetting slide = new SwitchSetting("Slide between blocks", false);
    private final SwitchSetting breathe = new SwitchSetting("Pulse", false);
    private final Follow[] sides = new Follow[6];
    private final double[] camera = new double[3];
    private double lastDrawn;

    public BlockOverlayModule() {
        super("Block Overlay");
        lineColor.onlyWhen(outline, 1);
        lineStrength.onlyWhen(outline, 1);
        thick.onlyWhen(outline, 1);
        fillColor.onlyWhen(fill, 1);
        fillStrength.onlyWhen(fill, 1);
        addSetting(outline);
        addSetting(lineColor);
        addSetting(lineStrength);
        addSetting(thick);
        addSetting(fill);
        addSetting(fillColor);
        addSetting(fillStrength);
        addSetting(part);
        addSetting(slide);
        addSetting(breathe);
        for (int i = 0; i < sides.length; i++) {
            sides[i] = new Follow(35);
        }
        instance = this;
    }

    public static boolean draw(World world, EntityPlayer player, MovingObjectPosition hit, float partialTicks) {
        if (instance == null || !instance.enabled) {
            return false;
        }
        if (hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) {
            instance.show(world, player, hit, partialTicks);
        }
        return true;
    }

    private void show(World world, EntityPlayer player, MovingObjectPosition hit, float partialTicks) {
        BlockPos pos = hit.getBlockPos();
        Block block = world.getBlockState(pos).getBlock();
        if (block.getMaterial() == Material.air || !world.getWorldBorder().contains(pos)) {
            return;
        }
        block.setBlockBoundsBasedOnState(world, pos);
        AxisAlignedBB found = block.getSelectedBoundingBox(world, pos);
        double[] box = { found.minX, found.minY, found.minZ, found.maxX, found.maxY, found.maxZ };
        slide(box);
        Vec3 head = ActiveRenderInfo.getPosition();
        camera[0] = head.xCoord;
        camera[1] = head.yCoord;
        camera[2] = head.zCoord;

        double[] eyes = { player.lastTickPosX + (player.posX - player.lastTickPosX) * partialTicks,
                player.lastTickPosY + (player.posY - player.lastTickPosY) * partialTicks,
                player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * partialTicks };
        for (int i = 0; i < 3; i++) {
            box[i] -= eyes[i] + 0.002;
            box[i + 3] -= eyes[i] - 0.002;
        }

        EnumFacing side = part.index == 1 ? hit.sideHit : null;
        if (side != null) {
            int axis = side.getAxis().ordinal();
            boolean far = side.getAxisDirection() == EnumFacing.AxisDirection.POSITIVE;
            box[far ? axis : axis + 3] = box[far ? axis + 3 : axis];
        }

        double pulse = breathe.isOn() ? 0.65 + 0.35 * Math.sin(Clock.now() / 350) : 1;
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(RealOpenGLEnums.GL_SRC_ALPHA, RealOpenGLEnums.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.disableTexture2D();
        GlStateManager.disableCull();
        GlStateManager.depthMask(false);
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer out = tessellator.getWorldRenderer();
        out.begin(7, DefaultVertexFormats.POSITION_COLOR);
        if (fill.isOn()) {
            int color = Colors.fade(fillColor.color(), fillStrength.value / 100.0 * pulse);
            if (side != null) {
                face(out, box, side.getAxis().ordinal(), box[side.getAxis().ordinal()], color);
            } else {
                cube(out, box, color);
            }
        }
        if (outline.isOn()) {
            edges(out, box, side, Colors.fade(lineColor.color(), lineStrength.value / 100.0 * pulse));
        }
        tessellator.draw();
        GlStateManager.depthMask(true);
        GlStateManager.enableCull();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
    }

    private void slide(double[] box) {
        boolean jump = !slide.isOn() || Clock.now() - lastDrawn > 250;
        lastDrawn = Clock.now();
        for (int i = 0; i < 6; i++) {
            if (jump) {
                sides[i].set(box[i]);
            }
            sides[i].to(box[i]);
        }
        for (int i = 0; i < 6; i++) {
            box[i] = sides[i].get();
        }
    }

    private void edges(WorldRenderer out, double[] box, EnumFacing side, int color) {
        double t = thick.value * 0.0025;
        int flat = side == null ? -1 : side.getAxis().ordinal();
        for (int axis = 0; axis < 3; axis++) {
            if (axis == flat) {
                continue;
            }
            int a = (axis + 1) % 3;
            int b = (axis + 2) % 3;
            for (int corner = 0; corner < 4; corner++) {
                boolean farA = (corner & 1) == 1;
                boolean farB = (corner & 2) == 2;
                if (a == flat && farA || b == flat && farB) {
                    continue;
                }
                double[] bar = new double[6];
                double spotA = box[farA ? a + 3 : a];
                double spotB = box[farB ? b + 3 : b];
                bar[a] = spotA - t;
                bar[a + 3] = spotA + t;
                bar[b] = spotB - t;
                bar[b + 3] = spotB + t;
                boolean first = axis == 0 || axis == 1 && flat == 0;
                bar[axis] = box[axis] + (first ? -t : t);
                bar[axis + 3] = box[axis + 3] + (first ? t : -t);
                cube(out, bar, color);
            }
        }
    }

    private void cube(WorldRenderer out, double[] box, int color) {
        for (int axis = 0; axis < 3; axis++) {
            if (box[axis] > camera[axis]) {
                face(out, box, axis, box[axis], color);
            } else if (box[axis + 3] < camera[axis]) {
                face(out, box, axis, box[axis + 3], color);
            }
        }
    }

    private static void face(WorldRenderer out, double[] box, int axis, double at, int color) {
        int a = (axis + 1) % 3;
        int b = (axis + 2) % 3;
        double[] spot = new double[3];
        spot[axis] = at;
        for (int i = 0; i < 4; i++) {
            spot[a] = box[i == 1 || i == 2 ? a + 3 : a];
            spot[b] = box[i >= 2 ? b + 3 : b];
            out.pos(spot[0], spot[1], spot[2]).color(color >> 16 & 255, color >> 8 & 255, color & 255, color >>> 24)
                    .endVertex();
        }
    }
}
