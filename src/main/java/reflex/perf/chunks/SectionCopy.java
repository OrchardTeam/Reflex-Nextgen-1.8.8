/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.perf.chunks;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.EmptyChunk;
import net.minecraft.world.chunk.NibbleArray;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

class SectionCopy {
    static final int BUILD = 1;
    static final int SIZE = 20;
    static final int EDGE = 2;
    static final int CELLS = 8;
    static final int BIOMES = CELLS + SIZE * SIZE * SIZE;

    static final int HERE_ONLY = 1;
    static final int TILE = 2;

    static byte[] kinds;

    private static final BlockPos spot = new BlockPos();

    static void learn() {
        kinds = new byte[65536];
        for (Block block : Block.blockRegistry) {
            int kind = (block == Blocks.flower_pot || Special.is(block) ? HERE_ONLY : 0) | (block.hasTileEntity() ? TILE : 0);
            for (IBlockState state : block.getBlockState().getValidStates()) {
                int id = Block.BLOCK_STATE_IDS.get(state);
                if (id >= 0) {
                    kinds[id] = (byte) kind;
                }
            }
        }
    }

    static int[] take(World world, BlockPos place, List<BlockPos> tiles) {
        if (world.getWorldType() == WorldType.DEBUG_WORLD) {
            return null;
        }
        int x = place.getX() - EDGE;
        int y = place.getY() - EDGE;
        int z = place.getZ() - EDGE;
        Chunk[] chunks = new Chunk[9];
        boolean empty = true;
        for (int i = 0; i < 9; i++) {
            chunks[i] = world.getChunkFromChunkCoords((place.getX() >> 4) + i / 3 - 1, (place.getZ() >> 4) + i % 3 - 1);
            empty &= chunks[i].getAreLevelsEmpty(y + 1, y + SIZE - 2);
        }
        if (empty) {
            return null;
        }
        spot.x = place.getX();
        spot.y = place.getY();
        spot.z = place.getZ();
        chunks[4].getLightFor(EnumSkyBlock.SKY, spot);
        chunks[4].getLightFor(EnumSkyBlock.BLOCK, spot);

        int[] job = new int[BIOMES + SIZE * SIZE];
        int biome = BIOMES;
        for (int i = 0; i < SIZE; i++) {
            for (int k = 0; k < SIZE; k++) {
                Chunk chunk = chunks[(i + 16 - EDGE >> 4) * 3 + (k + 16 - EDGE >> 4)];
                boolean inside = i >= EDGE && i < SIZE - EDGE && k >= EDGE && k < SIZE - EDGE;
                if (!column(chunk, x + i, y, z + k, job, CELLS + (i * SIZE + k) * SIZE, inside, tiles)) {
                    return null;
                }
                spot.x = x + i;
                spot.y = place.getY();
                spot.z = z + k;
                BiomeGenBase found = chunk.getBiome(spot, world.getWorldChunkManager());
                job[biome++] = found.biomeID;
            }
        }
        job[0] = BUILD;
        job[2] = place.getX();
        job[3] = place.getY();
        job[4] = place.getZ();
        return job;
    }

    private static boolean column(Chunk chunk, int x, int y, int z, int[] job, int at, boolean inside, List<BlockPos> tiles) {
        int column = (z & 15) << 4 | x & 15;
        int sky = chunk instanceof EmptyChunk ? 0 : chunk.getHeightValue(x & 15, z & 15);
        ExtendedBlockStorage[] sections = chunk.getBlockStorageArray();
        for (int j = 0; j < SIZE; j++, y++, at++) {
            ExtendedBlockStorage section = y < 0 || y > 255 ? null : sections[y >> 4];
            if (section == null) {
                job[at] = y < 0 || y > 255 || y >= sky ? 15 << 20 : 0;
                continue;
            }
            int cell = (y & 15) << 8 | column;
            int id = section.getData()[cell];
            NibbleArray light = section.getSkylightArray();
            job[at] = id | section.getBlocklightArray().getFromIndex(cell) << 16
                    | (light == null ? 0 : light.getFromIndex(cell) << 20);
            if (inside && kinds[id] != 0 && j >= EDGE && j < SIZE - EDGE) {
                if ((kinds[id] & HERE_ONLY) != 0) {
                    return false;
                }
                tiles.add(new BlockPos(x, y, z));
            }
        }
        return true;
    }
}
