/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.perf.batch;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.lax1dude.eaglercraft.v1_8.opengl.VertexPage;

class ChunkPage {
    final int x;
    final int z;
    final VertexPage vertices = new VertexPage();

    int draws;
    int[] counts = new int[64];
    int[] offsets = new int[64];

    private final List<int[]> free = new ArrayList<>();

    ChunkPage(int x, int z) {
        this.x = x;
        this.z = z;
        free.add(new int[] { 0, VertexPage.SIZE });
    }

    VertexSpan take(int count) {
        for (int i = 0; i < free.size(); i++) {
            int[] gap = free.get(i);
            if (gap[1] >= count) {
                VertexSpan span = new VertexSpan(this, gap[0], count);
                gap[0] += count;
                gap[1] -= count;
                if (gap[1] == 0) {
                    free.remove(i);
                }
                return span;
            }
        }
        return null;
    }

    void give(VertexSpan span) {
        int at = 0;
        while (at < free.size() && free.get(at)[0] < span.start) {
            at++;
        }
        int[] gap = { span.start, span.count };
        free.add(at, gap);
        if (at + 1 < free.size() && gap[0] + gap[1] == free.get(at + 1)[0]) {
            gap[1] += free.remove(at + 1)[1];
        }
        if (at > 0 && free.get(at - 1)[0] + free.get(at - 1)[1] == gap[0]) {
            free.get(at - 1)[1] += gap[1];
            free.remove(at);
        }
    }

    boolean isEmpty() {
        return free.size() == 1 && free.get(0)[1] == VertexPage.SIZE;
    }

    void add(VertexSpan span, int faces) {
        int from = 0;
        for (int i = 0; i < span.ends.length; i++) {
            if ((faces & 1 << i) != 0 && span.ends[i] > from) {
                add(span.start + from, span.ends[i] - from);
            }
            from = span.ends[i];
        }
    }

    private void add(int start, int vertices) {
        int offset = (start >> 2) * 12;
        int count = (vertices >> 2) * 6;
        if (draws > 0 && offsets[draws - 1] + counts[draws - 1] * 2 == offset) {
            counts[draws - 1] += count;
            return;
        }
        if (draws == counts.length) {
            counts = Arrays.copyOf(counts, draws * 2);
            offsets = Arrays.copyOf(offsets, draws * 2);
        }
        counts[draws] = count;
        offsets[draws++] = offset;
    }

    void draw() {
        vertices.draw(counts, offsets, draws);
        draws = 0;
    }
}
