/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.culling;

import java.util.Arrays;

import com.logisticscraft.occlusionculling.DataProvider;
import com.logisticscraft.occlusionculling.OcclusionCullingInstance;
import com.logisticscraft.occlusionculling.util.Vec3d;

import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

public class RayCaster implements DataProvider {
    private static final int REACH = 60;

    private final byte[] blocks = new byte[128 * 128 * 128];
    private byte round = 1;
    private int rounds = 0;
    private double nextRound = 0;

    private World world;
    private final OcclusionCullingInstance culling = new OcclusionCullingInstance(REACH + 4, this);
    private final Vec3d cam = new Vec3d(0, 0, 0);
    private final Vec3d min = new Vec3d(0, 0, 0);
    private final Vec3d max = new Vec3d(0, 0, 0);

    public int steps = 0;

    public void begin(World world, double x, double y, double z, double now) {
        boolean jumped = Math.abs(x - cam.x) + Math.abs(y - cam.y) + Math.abs(z - cam.z) > 1;

        if (world != this.world || now >= nextRound || jumped) {
            nextRound = now + 50;
            rounds++;
            round = (byte) (rounds % 127 + 1);

            int piece = rounds % 64 * 32768;
            Arrays.fill(blocks, piece, piece + 32768, (byte) 0);
        }

        this.world = world;
        cam.set(x, y, z);
        steps = 0;
        culling.resetCache();
    }

    public boolean canSee(AxisAlignedBB box) {
        if (cam.x - box.minX > REACH || cam.y - box.minY > REACH || cam.z - box.minZ > REACH
                || box.maxX - cam.x > REACH || box.maxY - cam.y > REACH || box.maxZ - cam.z > REACH) {
            return true;
        }
        min.set(box.minX, box.minY, box.minZ);
        max.set(box.maxX, box.maxY, box.maxZ);
        return culling.isAABBVisible(min, max, cam);
    }

    @Override
    public boolean prepareChunk(int x, int z) {
        return true;
    }

    @Override
    public boolean isOpaqueFullCube(int x, int y, int z) {
        steps++;
        int at = (x & 127) << 14 | (y & 127) << 7 | z & 127;
        if (Math.abs(blocks[at]) != round) {
            blocks[at] = isSolid(x, y, z) ? (byte) -round : round;
        }
        return blocks[at] < 0;
    }

    protected boolean isSolid(int x, int y, int z) {
        if (y < 0 || y > 255) {
            return false;
        }
        ExtendedBlockStorage part = world.getChunkFromChunkCoords(x >> 4, z >> 4).getBlockStorageArray()[y >> 4];
        return part != null && part.getBlockByExtId(x & 15, y & 15, z & 15).isOpaqueCube();
    }
}
