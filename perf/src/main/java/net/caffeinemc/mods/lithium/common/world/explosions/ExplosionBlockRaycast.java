package net.caffeinemc.mods.lithium.common.world.explosions;

import java.util.Arrays;
import java.util.List;

import com.carrotsearch.hppc.IntHashSet;
import com.carrotsearch.hppc.cursors.IntCursor;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import net.minecraft.world.Explosion;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

public class ExplosionBlockRaycast {
    public static final float MAX_SIZE = 200.0F;

    private static final int DIRECT_CACHE_BITS = 9;
    private static final int DIRECT_CACHE_SIZE = 1 << DIRECT_CACHE_BITS;
    private static final int DIRECT_CACHE_MASK = (1 << DIRECT_CACHE_BITS) - 1;

    private static final int[] directMappedTags = new int[DIRECT_CACHE_SIZE];
    private static final IBlockState[] directMappedStates = new IBlockState[DIRECT_CACHE_SIZE];
    private static final float[] directMappedResistances = new float[DIRECT_CACHE_SIZE];

    private final Explosion explosion;
    private final World world;
    private final Entity exploder;
    private final float radius;
    private final double centerX, centerY, centerZ;
    private final int originX, originY, originZ;

    private final IntHashSet touched = new IntHashSet();

    private int prevChunkX = Integer.MIN_VALUE;
    private int prevChunkZ = Integer.MIN_VALUE;
    private Chunk prevChunk;

    public ExplosionBlockRaycast(Explosion explosion, World world, Entity exploder, float radius, double x, double y, double z) {
        this.explosion = explosion;
        this.world = world;
        this.exploder = exploder;
        this.radius = radius;
        this.centerX = x;
        this.centerY = y;
        this.centerZ = z;
        this.originX = MathHelper.floor_double(x) - 512;
        this.originY = MathHelper.floor_double(y) - 512;
        this.originZ = MathHelper.floor_double(z) - 512;
    }

    public void collectBlocks(List<BlockPos> affectedBlocks) {
        Arrays.fill(directMappedTags, -1);

        for (int rayX = 0; rayX < 16; ++rayX) {
            boolean xPlane = rayX == 0 || rayX == 15;
            double vecX = (((float) rayX / 15.0F) * 2.0F) - 1.0F;

            for (int rayY = 0; rayY < 16; ++rayY) {
                boolean yPlane = rayY == 0 || rayY == 15;
                double vecY = (((float) rayY / 15.0F) * 2.0F) - 1.0F;

                final int zIncrement = xPlane || yPlane ? 1 : 15;
                for (int rayZ = 0; rayZ < 16; rayZ += zIncrement) {
                    double vecZ = (((float) rayZ / 15.0F) * 2.0F) - 1.0F;

                    this.performRayCast(vecX, vecY, vecZ);
                }
            }
        }

        for (IntCursor cursor : this.touched) {
            affectedBlocks.add(new BlockPos((cursor.value >> 20) + this.originX, (cursor.value >> 10 & 1023) + this.originY,
                    (cursor.value & 1023) + this.originZ));
        }

        Arrays.fill(directMappedStates, null);
    }

    private void performRayCast(double vecX, double vecY, double vecZ) {
        double dist = Math.sqrt((vecX * vecX) + (vecY * vecY) + (vecZ * vecZ));

        double normX = (vecX / dist) * 0.30000001192092896D;
        double normY = (vecY / dist) * 0.30000001192092896D;
        double normZ = (vecZ / dist) * 0.30000001192092896D;

        float strength = this.radius * (0.7F + (this.world.rand.nextFloat() * 0.6F));

        double stepX = this.centerX;
        double stepY = this.centerY;
        double stepZ = this.centerZ;

        while (strength > 0.0F) {
            strength -= this.traverseBlock(strength, MathHelper.floor_double(stepX), MathHelper.floor_double(stepY),
                    MathHelper.floor_double(stepZ));

            strength -= 0.22500001F;

            stepX += normX;
            stepY += normY;
            stepZ += normZ;
        }
    }

    private float traverseBlock(float strength, int blockX, int blockY, int blockZ) {
        int tag = blockX - this.originX << 20 | blockY - this.originY << 10 | blockZ - this.originZ;
        int index = (tag * 0x9E3779B9 >>> 16) & DIRECT_CACHE_MASK;

        if (directMappedTags[index] != tag) {
            IBlockState blockState = this.getBlockState(blockX, blockY, blockZ);
            float totalResistance = 0.0F;

            if (blockState.getBlock().getMaterial() != Material.air) {
                float blastResistance = this.exploder != null
                        ? this.exploder.getExplosionResistance(this.explosion, this.world, new BlockPos(blockX, blockY, blockZ), blockState)
                        : blockState.getBlock().getExplosionResistance((Entity) null);
                totalResistance = (blastResistance + 0.3F) * 0.3F;
            }

            directMappedTags[index] = tag;
            directMappedStates[index] = blockState;
            directMappedResistances[index] = totalResistance;
        }

        float totalResistance = directMappedResistances[index];
        float reducedStrength = strength - totalResistance;

        if (reducedStrength > 0.0F && !this.touched.contains(tag) && (this.exploder == null || this.exploder.verifyExplosion(
                this.explosion, this.world, new BlockPos(blockX, blockY, blockZ), directMappedStates[index], reducedStrength))) {
            this.touched.add(tag);
        }

        return totalResistance;
    }

    private IBlockState getBlockState(int blockX, int blockY, int blockZ) {
        if (blockY < 0 || blockY >= 256) {
            return Blocks.air.getDefaultState();
        }

        int chunkX = blockX >> 4;
        int chunkZ = blockZ >> 4;

        if (this.prevChunkX != chunkX || this.prevChunkZ != chunkZ) {
            this.prevChunk = this.world.getChunkFromChunkCoords(chunkX, chunkZ);

            this.prevChunkX = chunkX;
            this.prevChunkZ = chunkZ;
        }

        ExtendedBlockStorage section = this.prevChunk.getBlockStorageArray()[blockY >> 4];
        return section != null && !section.isEmpty() ? section.get(blockX & 15, blockY & 15, blockZ & 15) : Blocks.air.getDefaultState();
    }
}
