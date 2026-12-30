/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.perf.batch;

import net.caffeinemc.mods.sodium.client.model.quad.properties.ModelQuadFacing;

class VertexSpan {
    final ChunkPage page;
    final int start;
    final int count;
    final int[] ends;
    VertexSpan next;

    VertexSpan(ChunkPage page, int start, int count) {
        this.page = page;
        this.start = start;
        this.count = count;
        this.ends = new int[ModelQuadFacing.COUNT];
    }
}
