/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.perf.chunks;

import java.util.Arrays;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.BiomeGenBase;

class SectionView implements IBlockAccess {
    private static final int SIZE = SectionCopy.SIZE;

    private final int[] lights = new int[SIZE * SIZE * SIZE];
    private final IBlockState[] states = new IBlockState[SIZE * SIZE * SIZE];
    private final int[] colors = new int[SIZE * SIZE * 3];
    private final int[] blended = new int[SIZE * SIZE * 3];
    private final BlockPos near = new BlockPos();
    private int[] job;
    private int x;
    private int y;
    private int z;

    void open(int[] job) {
        this.job = job;
        x = job[2] - SectionCopy.EDGE;
        y = job[3] - SectionCopy.EDGE;
        z = job[4] - SectionCopy.EDGE;
        Arrays.fill(lights, -1);
        Arrays.fill(states, null);
        Arrays.fill(colors, 0);
        Arrays.fill(blended, 0);
    }

    private int index(BlockPos pos) {
        return ((pos.x - x) * SIZE + pos.z - z) * SIZE + pos.y - y;
    }

    public IBlockState getBlockState(BlockPos pos) {
        int at = index(pos);
        IBlockState state = states[at];
        if (state == null) {
            state = Block.BLOCK_STATE_IDS.getByValue(job[SectionCopy.CELLS + at] & 65535);
            if (state == null) {
                state = Blocks.air.getDefaultState();
            }
            states[at] = state;
        }
        return state;
    }

    public int getLightFor(EnumSkyBlock type, BlockPos pos) {
        return job[SectionCopy.CELLS + index(pos)] >> (type == EnumSkyBlock.SKY ? 20 : 16) & 15;
    }

    public int getCombinedLight(BlockPos pos, int least) {
        int at = index(pos);
        int light = lights[at];
        if (light == -1) {
            IBlockState state = getBlockState(pos);
            Block block = state.getBlock();
            int sky = block.alfheim$getLightFor(state, this, EnumSkyBlock.SKY, pos);
            int glow = Math.max(least, block.alfheim$getLightFor(state, this, EnumSkyBlock.BLOCK, pos));
            light = sky << 20 | glow << 4;
            lights[at] = light;
        }
        return light;
    }

    public BiomeGenBase getBiomeGenForCoords(BlockPos pos) {
        BiomeGenBase biome = BiomeGenBase.getBiome(job[SectionCopy.BIOMES + (pos.x - x) * SIZE + pos.z - z]);
        return biome == null ? BiomeGenBase.plains : biome;
    }

    public int getBiomeColorForCoords(BlockPos pos, int kind) {
        int at = ((pos.x - x) * SIZE + pos.z - z) * 3 + kind;
        if (blended[at] == 0) {
            int red = 0;
            int green = 0;
            int blue = 0;
            for (int i = 0; i < 9; i++) {
                near.x = pos.x + i / 3 - 1;
                near.y = pos.y;
                near.z = pos.z + i % 3 - 1;
                int color = color(near, kind);
                red += color >> 16 & 255;
                green += color >> 8 & 255;
                blue += color & 255;
            }
            blended[at] = 255 << 24 | red / 9 << 16 | green / 9 << 8 | blue / 9;
        }
        return blended[at];
    }

    private int color(BlockPos pos, int kind) {
        int at = ((pos.x - x) * SIZE + pos.z - z) * 3 + kind;
        if (colors[at] == 0) {
            BiomeGenBase biome = getBiomeGenForCoords(pos);
            colors[at] = kind == 0 ? biome.getGrassColorAtPos(pos)
                    : kind == 1 ? biome.getFoliageColorAtPos(pos) : biome.waterColorMultiplier;
        }
        return colors[at];
    }

    public boolean isAirBlock(BlockPos pos) {
        return getBlockState(pos).getBlock().getMaterial() == Material.air;
    }

    public TileEntity getTileEntity(BlockPos pos) {
        return null;
    }

    public boolean extendedLevelsInChunkCache() {
        return false;
    }

    public int getStrongPower(BlockPos pos, EnumFacing face) {
        IBlockState state = getBlockState(pos);
        return state.getBlock().getStrongPower(this, pos, state, face);
    }

    public WorldType getWorldType() {
        return WorldType.DEFAULT;
    }
}
