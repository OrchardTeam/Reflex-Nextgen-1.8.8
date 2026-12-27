/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.perf;

import java.util.Arrays;

import net.minecraft.client.renderer.ViewFrustum;
import net.minecraft.client.renderer.chunk.CompiledChunk;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.util.EnumFacing;

class SectionWalk {
    private static final int ALL = 63;
    private static final int ANY = 64;

    final RenderChunk[] order;
    int count;

    private final int distance;
    final int side;
    private final byte[] entered;
    private final byte[] walked;
    private final boolean[] queued;
    private final int[] queue;
    private int head;
    private int tail;

    SectionWalk(int distance) {
        this.distance = distance;
        side = distance * 2 + 1;
        int size = side * side * 16;
        order = new RenderChunk[size];
        entered = new byte[size];
        walked = new byte[size];
        queued = new boolean[size];
        queue = new int[size + 1];
    }

    void run(ViewFrustum view, int blockX, int blockY, int blockZ, boolean closed, boolean caves) {
        Arrays.fill(entered, (byte) 0);
        Arrays.fill(walked, (byte) 0);
        Arrays.fill(order, 0, count, null);
        count = 0;
        head = tail = 0;

        int chunkX = (blockX >> 4) - distance;
        int chunkZ = (blockZ >> 4) - distance;
        int eyeY = blockY >> 4;

        if (eyeY >= 0 && eyeY < 16) {
            enter((distance * 16 + eyeY) * side + distance, ANY);
        } else {
            int y = eyeY < 0 ? 0 : 15;
            for (int ring = 0; ring <= distance; ring++) {
                for (int z = -ring; z <= ring; z++) {
                    int step = Math.abs(z) == ring ? 1 : Math.max(1, ring * 2);
                    for (int x = -ring; x <= ring; x += step) {
                        enter(((z + distance) * 16 + y) * side + x + distance, ANY);
                    }
                }
            }
            closed = false;
        }

        while (head != tail) {
            int at = queue[head];
            head = head + 1 == queue.length ? 0 : head + 1;
            queued[at] = false;

            int x = at % side;
            int y = at / side & 15;
            int z = at / side >> 4;
            RenderChunk chunk = view.renderChunks[(Math.floorMod(chunkZ + z, side) * 16 + y) * side + Math.floorMod(chunkX + x, side)];
            if (walked[at] == 0) {
                order[count++] = chunk;
            }
            int fresh = entered[at] & ~walked[at];
            walked[at] = entered[at];
            if (closed) {
                return;
            }

            int out = caves && (fresh & ANY) == 0 ? exits(chunk.getCompiledChunk(), fresh) : ALL;
            if (y > 0 && y <= eyeY && (out & 1) != 0) {
                enter(at - side, 2);
            }
            if (y < 15 && y >= eyeY && (out & 2) != 0) {
                enter(at + side, 1);
            }
            if (z > 0 && z <= distance && (out & 4) != 0) {
                enter(at - side * 16, 8);
            }
            if (z < side - 1 && z >= distance && (out & 8) != 0) {
                enter(at + side * 16, 4);
            }
            if (x > 0 && x <= distance && (out & 16) != 0) {
                enter(at - 1, 32);
            }
            if (x < side - 1 && x >= distance && (out & 32) != 0) {
                enter(at + 1, 16);
            }
        }
    }

    private void enter(int at, int face) {
        if ((entered[at] & face) != 0) {
            return;
        }
        entered[at] |= (byte) face;
        if (!queued[at]) {
            queued[at] = true;
            queue[tail] = at;
            tail = tail + 1 == queue.length ? 0 : tail + 1;
        }
    }

    private static int exits(CompiledChunk chunk, int faces) {
        if (chunk == CompiledChunk.DUMMY) {
            return ALL;
        }
        EnumFacing[] all = EnumFacing._VALUES;
        int out = 0;
        for (int i = 0; i < 6; i++) {
            if ((faces & 1 << i) != 0) {
                for (int j = 0; j < 6; j++) {
                    if ((out & 1 << j) == 0 && chunk.isVisible(all[i], all[j])) {
                        out |= 1 << j;
                    }
                }
            }
        }
        return out;
    }
}
