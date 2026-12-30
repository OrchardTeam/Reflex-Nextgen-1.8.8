package me.fzzyhmstrs.particle_core;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;

public class PcConfig {
    public static boolean cullParticles;
    public static boolean cacheLight;
    public static double particleRenderDistanceMultiplier = 1.0;

    private static double renderDistance = 65536.0;
    private static ICamera cachedFrustum;
    private static double cameraX, cameraY, cameraZ;

    private static final Map<BlockPos, Integer> cachedLightMap = new HashMap<>();

    public static void setFrustum(ICamera frustum) {
        cachedFrustum = frustum;
    }

    public static void setupParticleViewDistance(double x, double y, double z) {
        double distance = Minecraft.getMinecraft().gameSettings.renderDistanceChunks * 16 * particleRenderDistanceMultiplier;
        renderDistance = distance * distance;
        cameraX = x;
        cameraY = y;
        cameraZ = z;
    }

    public static boolean shouldRenderParticle(EntityFX particle) {
        double x = particle.posX - cameraX;
        double y = particle.posY - cameraY;
        double z = particle.posZ - cameraZ;
        return x * x + y * y + z * z <= renderDistance && keepParticle(particle);
    }

    private static boolean keepParticle(EntityFX particle) {
        if (!cullParticles || cachedFrustum == null) {
            return true;
        }
        double size = 0.5;
        return cachedFrustum.isBoundingBoxInFrustum(particle.getEntityBoundingBox()
                .addCoord(particle.prevPosX - particle.posX, particle.prevPosY - particle.posY, particle.prevPosZ - particle.posZ)
                .expand(size, size, size));
    }

    public static void clearLight() {
        cachedLightMap.clear();
    }

    public static int getLight(World world, Entity particle) {
        BlockPos pos = new BlockPos(particle.posX, particle.posY + (double) particle.getEyeHeight(), particle.posZ);
        Integer light = cachedLightMap.get(pos);
        if (light == null) {
            light = Integer.valueOf(world.isBlockLoaded(pos) ? world.getCombinedLight(pos, 0) : 0);
            cachedLightMap.put(pos, light);
        }
        return light.intValue();
    }
}
