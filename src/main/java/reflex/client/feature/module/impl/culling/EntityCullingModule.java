/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.culling;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.boss.EntityWither;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityBanner;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.tileentity.TileEntityPiston;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import reflex.client.feature.module.Module;
import reflex.client.feature.module.setting.SliderSetting;
import reflex.client.feature.module.setting.SwitchSetting;

public class EntityCullingModule extends Module {
    private static final int BUDGET = 40000;

    private static final RayCaster rays = new RayCaster();
    private static EntityCullingModule instance;

    private static double now;
    private static double camX;
    private static double camY;
    private static double camZ;

    private static double wait = 40;

    private final SwitchSetting players = new SwitchSetting("Players", true);
    private final SwitchSetting mobs = new SwitchSetting("Mobs", true);
    private final SwitchSetting stands = new SwitchSetting("Armor stands", true);
    private final SwitchSetting items = new SwitchSetting("Items and others", true);
    private final SwitchSetting chests = new SwitchSetting("Chests and signs", true);
    private final SwitchSetting names = new SwitchSetting("Keep names", true);
    private final SliderSetting close = new SliderSetting("Always draw within", 4, 1, 16, " blocks");
    private final SliderSetting often = new SliderSetting("Check every", 40, 10, 200, "ms");
    private final SliderSetting itemRange = new SliderSetting("Item distance", 64, 8, 64, " blocks");
    private final SliderSetting chestRange = new SliderSetting("Chest distance", 64, 8, 64, " blocks");

    public EntityCullingModule() {
        super("Entity Culling");
        addSetting(players);
        addSetting(mobs);
        addSetting(stands);
        addSetting(items);
        addSetting(chests);
        addSetting(names);
        addSetting(close);
        addSetting(often);
        addSetting(itemRange);
        addSetting(chestRange);
        instance = this;
    }

    public static boolean on() {
        return instance != null && instance.enabled;
    }

    public static void frame(World world, double x, double y, double z) {
        if (!on()) {
            return;
        }

        wait = rays.steps >= BUDGET ? Math.min(400, wait * 1.3) : Math.max(instance.often.value, wait * 0.95);

        Vec3 eyes = ActiveRenderInfo.getPosition();
        now = Minecraft.getSystemTime();
        camX = x + eyes.xCoord;
        camY = y + eyes.yCoord;
        camZ = z + eyes.zCoord;
        rays.begin(world, camX, camY, camZ, now);
    }

    public static boolean hides(Entity entity, float partialTicks) {
        if (!on() || !instance.wants(entity)) {
            return false;
        }

        AxisAlignedBB box = entity.getEntityBoundingBox().addCoord(entity.lastTickPosX - entity.posX,
                entity.lastTickPosY - entity.posY, entity.lastTickPosZ - entity.posZ);
        boolean hidden = entity instanceof EntityItem && far(box, instance.itemRange) || hidden(entity.cullState, box);

        if (hidden && instance.names.isOn()) {
            Minecraft.getMinecraft().getRenderManager().renderWitherSkull(entity, partialTicks);
        }
        return hidden;
    }

    public static boolean hides(TileEntity tile) {
        if (!on() || !instance.chests.isOn() || tile instanceof TileEntityPiston) {
            return false;
        }

        BlockPos pos = tile.getPos();
        int wide = tile instanceof TileEntityChest ? 2 : 1;
        int banner = tile instanceof TileEntityBanner ? 1 : 0;
        AxisAlignedBB box = new AxisAlignedBB(pos.getX(), pos.getY() - banner, pos.getZ(), pos.getX() + wide,
                pos.getY() + 1 + banner, pos.getZ() + wide);
        return far(box, instance.chestRange) || hidden(tile.cullState, box);
    }

    private static boolean far(AxisAlignedBB box, SliderSetting range) {
        return range.value < range.max && distance(box) > range.value * range.value;
    }

    private static boolean hidden(CullState state, AxisAlignedBB box) {
        if (now - state.asked > 200) {
            state.misses = 0;
            state.next = 0;
        }
        state.asked = now;

        if (now >= state.next && rays.steps < BUDGET) {
            double close = instance.close.value;
            boolean seen = distance(box) < close * close || rays.canSee(box);
            state.misses = seen ? 0 : state.misses + 1;
            state.next = now + (seen ? 100 : wait);
        }

        return state.misses >= 2;
    }

    private static double distance(AxisAlignedBB box) {
        double x = camX - Math.max(box.minX, Math.min(box.maxX, camX));
        double y = camY - Math.max(box.minY, Math.min(box.maxY, camY));
        double z = camZ - Math.max(box.minZ, Math.min(box.maxZ, camZ));
        return x * x + y * y + z * z;
    }

    private boolean wants(Entity entity) {
        Minecraft mc = Minecraft.getMinecraft();

        if (entity == mc.getRenderViewEntity() || entity == mc.thePlayer || entity.riddenByEntity == mc.thePlayer
                || entity.ignoreFrustumCheck || entity instanceof EntityDragon || entity instanceof EntityWither) {
            return false;
        }

        if (entity instanceof EntityLiving && ((EntityLiving) entity).getLeashed()) {
            return false;
        }

        SwitchSetting setting = entity instanceof EntityPlayer ? players : entity instanceof EntityArmorStand ? stands
                : entity instanceof EntityLivingBase ? mobs : items;
        return setting.isOn();
    }
}
