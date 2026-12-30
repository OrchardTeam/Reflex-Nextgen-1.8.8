/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.perf.chunks;

import java.util.Arrays;

class IntReader {
    private final int[] data;
    private int at;

    IntReader(int[] data, int at) {
        this.data = data;
        this.at = at;
    }

    int next() {
        return data[at++];
    }

    float nextFloat() {
        return Float.intBitsToFloat(data[at++]);
    }

    int[] next(int count) {
        at += count;
        return Arrays.copyOfRange(data, at - count, at);
    }
}
