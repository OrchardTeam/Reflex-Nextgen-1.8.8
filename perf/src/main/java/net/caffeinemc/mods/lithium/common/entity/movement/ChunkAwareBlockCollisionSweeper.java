package net.caffeinemc.mods.lithium.common.entity.movement;

import java.util.List;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

public class ChunkAwareBlockCollisionSweeper {
    public static void collect(World world, Entity entity, AxisAlignedBB box, List<AxisAlignedBB> collisions,
                               int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        BlockPos pos = new BlockPos();
        Chunk cachedChunk = null;
        ExtendedBlockStorage[] sections = null;
        int chunkX = 0;
        int chunkZ = 0;
        boolean searched = false;

        int startY = Math.max(minY, 0);
        int endY = Math.min(maxY, 256);

        for (int x = minX; x < maxX; ++x) {
            for (int z = minZ; z < maxZ; ++z) {
                if (!searched || x >> 4 != chunkX || z >> 4 != chunkZ) {
                    searched = true;
                    chunkX = x >> 4;
                    chunkZ = z >> 4;
                    cachedChunk = world.isBlockLoaded(pos.func_181079_c(x, 64, z)) ? world.getChunkFromChunkCoords(chunkX, chunkZ) : null;
                    sections = cachedChunk != null ? cachedChunk.getBlockStorageArray() : null;
                }

                if (cachedChunk == null) {
                    continue;
                }

                for (int y = startY; y < endY; ++y) {
                    ExtendedBlockStorage section = sections[y >> 4];

                    if (section == null || section.isEmpty()) {
                        y |= 15;
                        continue;
                    }

                    IBlockState state = section.get(x & 15, y & 15, z & 15);

                    if (state.getBlock() != Blocks.air) {
                        state.getBlock().addCollisionBoxesToList(world, pos.func_181079_c(x, y, z), state, box, collisions, entity);
                    }
                }
            }
        }
    }
}
