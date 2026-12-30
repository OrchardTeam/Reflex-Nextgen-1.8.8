package traben.entity_model_features.models.animation.math;

import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityGhast;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;

import traben.entity_model_features.models.animation.EMFState;
import traben.entity_model_features.utils.EMFUtils;

public class VariableRegistry {
    private interface Check {
        boolean test(Entity entity);
    }

    private interface Life {
        float get(EntityLivingBase entity);
    }

    private static MathComponent is(Check check) {
        return () -> EMFState.entity != null && check.test(EMFState.entity) ? 1 : 0;
    }

    private static MathComponent life(Life life) {
        return () -> EMFState.living == null ? 0 : life.get(EMFState.living);
    }

    private static float between(double from, double to) {
        return (float) (from + (to - from) * EMFState.partial);
    }

    private static float turn(float from, float to) {
        float by = (to - from) % 360;
        by = by >= 180 ? by - 360 : by < -180 ? by + 360 : by;
        return (float) Math.toRadians(from + by * EMFState.partial);
    }

    private static World world() {
        return Minecraft.getMinecraft().theWorld;
    }

    private static boolean menu() {
        return EMFState.partial == 1 && Minecraft.getMinecraft().currentScreen != null;
    }

    private static float moving(boolean forward) {
        Entity entity = EMFState.entity;
        if (entity == null) {
            return 0;
        }
        double x = entity.posX - entity.prevPosX;
        double z = entity.posZ - entity.prevPosZ;
        double size = Math.sqrt(x * x + z * z);
        if (size < 0.003) {
            return 0;
        }
        double yaw = Math.toRadians(entity.rotationYaw);
        return (float) ((forward ? -Math.sin(yaw) * x + Math.cos(yaw) * z : -Math.cos(yaw) * x - Math.sin(yaw) * z) / size);
    }

    private static float above() {
        Entity entity = EMFState.entity;
        World world = world();
        if (entity == null || world == null || entity.onGround) {
            return 0;
        }
        BlockPos pos = new BlockPos(entity.posX, entity.posY, entity.posZ);
        int end = Math.max(0, pos.getY() - 32);
        while (pos.getY() > end && !world.getBlockState(pos).getBlock().getMaterial().blocksMovement()) {
            pos = pos.down();
        }
        return Math.max(0, between(entity.lastTickPosY, entity.posY) - pos.getY() - 1);
    }

    private static float fluid(boolean down, boolean up) {
        Entity entity = EMFState.entity;
        World world = world();
        if (entity == null || world == null) {
            return 0;
        }
        BlockPos start = new BlockPos(entity.posX, entity.posY, entity.posZ);
        if (!world.getBlockState(start).getBlock().getMaterial().isLiquid()) {
            return 0;
        }
        BlockPos low = start;
        BlockPos high = start;
        while (down && start.getY() - low.getY() < 32 && world.getBlockState(low.down()).getBlock().getMaterial().isLiquid()) {
            low = low.down();
        }
        while (up && high.getY() - start.getY() < 32 && world.getBlockState(high.up()).getBlock().getMaterial().isLiquid()) {
            high = high.up();
        }
        float y = between(entity.lastTickPosY, entity.posY);
        return Math.max(0, (up ? high.getY() + 1 : y) - (down ? low.getY() : y));
    }

    private static boolean angry(Entity entity) {
        return entity instanceof EntityWolf && ((EntityWolf) entity).isAngry() || entity instanceof EntityEnderman && ((EntityEnderman) entity).isScreaming()
                || entity instanceof EntityGhast && ((EntityGhast) entity).isAttacking()
                || entity instanceof EntityPigZombie && ((EntityPigZombie) entity).isAngry()
                || entity instanceof EntityLiving && ((EntityLiving) entity).getAttackTarget() != null;
    }

    public static MathComponent find(String name) {
        switch (name) {
        case "pi":
            return new MathConstant((float) Math.PI);
        case "e":
            return new MathConstant((float) Math.E);
        case "true":
            return new MathConstant(1);
        case "false":
        case "is_glowing":
        case "is_gliding":
        case "is_crawling":
        case "is_on_shoulder":
        case "is_on_head":
        case "is_in_hand":
        case "is_first_person_hand":
        case "is_in_item_frame":
        case "is_in_ground":
        case "is_swinging_left_arm":
        case "is_holding_item_left":
            return new MathConstant(0);
        case "nan":
            return new MathConstant(Float.NaN);
        case "limb_swing":
            return () -> EMFState.limbSwing;
        case "limb_speed":
            return () -> EMFState.limbSpeed;
        case "head_yaw":
            return () -> EMFState.headYaw;
        case "head_pitch":
            return () -> EMFState.headPitch;
        case "age":
            return () -> EMFState.entity == null ? 0 : EMFState.entity.ticksExisted + EMFState.partial;
        case "frame_time":
            return () -> EMFState.frameTime;
        case "frame_counter":
            return () -> EMFState.frame;
        case "rule_index":
            return () -> EMFState.rule;
        case "time":
            return () -> world() == null ? 0 : world().getTotalWorldTime() % 27720 + EMFState.partial;
        case "day_time":
            return () -> world() == null ? 0 : world().getWorldTime() % 24000 + EMFState.partial;
        case "day_count":
            return () -> world() == null ? 0 : world().getWorldTime() / 24000;
        case "dimension":
            return () -> world() == null ? 0 : world().provider.getDimensionId();
        case "swing_progress":
        case "swing_progress_right":
            return life(e -> e.getSwingProgress(EMFState.partial));
        case "swing_progress_left":
            return new MathConstant(0);
        case "hurt_time":
            return life(e -> e.hurtTime > 0 ? e.hurtTime - EMFState.partial : 0);
        case "death_time":
            return life(e -> e.deathTime > 0 ? e.deathTime + EMFState.partial : 0);
        case "health":
            return life(e -> e.getHealth());
        case "max_health":
            return life(e -> e.getMaxHealth());
        case "anger_time":
        case "anger_time_start":
            return () -> EMFState.entity != null && angry(EMFState.entity) ? 400 : 0;
        case "id":
            return () -> EMFState.entity == null ? 0 : (EMFState.entity.getUniqueID().hashCode() & 0x7FFFFFFF) % 27720;
        case "player_pos_x":
            return () -> player() == null ? 0 : between(player().lastTickPosX, player().posX);
        case "player_pos_y":
            return () -> player() == null ? 0 : between(player().lastTickPosY, player().posY);
        case "player_pos_z":
            return () -> player() == null ? 0 : between(player().lastTickPosZ, player().posZ);
        case "player_rot_x":
            return () -> player() == null ? 0 : turn(player().prevRotationPitch, player().rotationPitch);
        case "player_rot_y":
            return () -> player() == null ? 0 : turn(player().prevRotationYaw, player().rotationYaw);
        case "pos_x":
            return () -> EMFState.entity == null ? 0 : between(EMFState.entity.lastTickPosX, EMFState.entity.posX);
        case "pos_y":
            return () -> EMFState.entity == null ? 0 : between(EMFState.entity.lastTickPosY, EMFState.entity.posY);
        case "pos_z":
            return () -> EMFState.entity == null ? 0 : between(EMFState.entity.lastTickPosZ, EMFState.entity.posZ);
        case "rot_x":
            return () -> EMFState.entity == null ? 0 : turn(EMFState.entity.prevRotationPitch, EMFState.entity.rotationPitch);
        case "rot_y":
            return () -> EMFState.living != null ? turn(EMFState.living.prevRenderYawOffset, EMFState.living.renderYawOffset)
                    : EMFState.entity == null ? 0 : turn(EMFState.entity.prevRotationYaw, EMFState.entity.rotationYaw);
        case "move_forward":
            return () -> moving(true);
        case "move_strafing":
            return () -> moving(false);
        case "height_above_ground":
            return VariableRegistry::above;
        case "fluid_depth":
            return () -> fluid(true, true);
        case "fluid_depth_down":
            return () -> fluid(true, false);
        case "fluid_depth_up":
            return () -> fluid(false, true);
        case "distance":
            return () -> EMFState.entity == null || player() == null ? 0 : EMFState.entity.getDistanceToEntity(player());
        case "is_child":
            return life(e -> e.isChild() ? 1 : 0);
        case "is_in_water":
            return is(Entity::isInWater);
        case "is_wet":
            return is(Entity::isWet);
        case "is_in_lava":
            return is(e -> e.isInsideOfMaterial(Material.lava) || e.isInLava());
        case "is_swimming":
            return is(e -> e.isInWater() && e.isSprinting());
        case "is_burning":
            return is(Entity::isBurning);
        case "is_riding":
            return is(Entity::isRiding);
        case "is_ridden":
            return is(e -> e.riddenByEntity != null);
        case "is_on_ground":
            return is(e -> e.onGround);
        case "is_jumping":
            return is(e -> !e.onGround && !e.isInWater() && e.posY > e.prevPosY);
        case "is_alive":
            return is(Entity::isEntityAlive);
        case "is_hurt":
            return life(e -> e.hurtTime > 0 ? 1 : 0);
        case "is_invisible":
            return is(Entity::isInvisible);
        case "is_sneaking":
            return is(Entity::isSneaking);
        case "is_sprinting":
            return is(Entity::isSprinting);
        case "is_climbing":
            return life(e -> e.isOnLadder() ? 1 : 0);
        case "is_aggressive":
            return is(VariableRegistry::angry);
        case "is_tamed":
            return is(e -> e instanceof EntityTameable && ((EntityTameable) e).isTamed());
        case "is_sitting":
            return is(e -> e instanceof EntityTameable && ((EntityTameable) e).isSitting());
        case "is_in_gui":
            return () -> menu() ? 1 : 0;
        case "is_holding_item_right":
            return life(e -> e.getHeldItem() != null ? 1 : 0);
        case "is_swinging_right_arm":
            return life(e -> e.getSwingProgress(EMFState.partial) != 0 ? 1 : 0);
        case "is_using_item":
            return is(e -> e instanceof EntityPlayer && ((EntityPlayer) e).isUsingItem());
        case "is_blocking":
            return is(e -> e instanceof EntityPlayer && ((EntityPlayer) e).isBlocking());
        case "is_right_handed":
            return life(e -> 1);
        case "is_hovered":
            return is(e -> Minecraft.getMinecraft().pointedEntity == e);
        case "is_paused":
            return () -> Minecraft.getMinecraft().isGamePaused() ? 1 : 0;
        case "is_player_first_person":
            return () -> Minecraft.getMinecraft().gameSettings.thirdPersonView == 0 ? 1 : 0;
        case "is_player_third_person":
            return () -> Minecraft.getMinecraft().gameSettings.thirdPersonView == 1 ? 1 : 0;
        case "is_player_third_person_reversed":
            return () -> Minecraft.getMinecraft().gameSettings.thirdPersonView == 2 ? 1 : 0;
        default:
            EMFUtils.warn("Unknown variable " + name);
            return new MathConstant(0);
        }
    }

    private static Entity player() {
        return Minecraft.getMinecraft().thePlayer;
    }
}
