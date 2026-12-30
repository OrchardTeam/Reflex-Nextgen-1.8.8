/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.perf.chunks;

import java.util.Arrays;

class IntWriter {
    private int[] data = new int[1 << 18];
    private int size;

    void put(int value) {
        if (size == data.length) {
            data = Arrays.copyOf(data, size * 2);
        }
        data[size++] = value;
    }

    void put(float value) {
        put(Float.floatToRawIntBits(value));
    }

    void put(int[] values) {
        if (size + values.length > data.length) {
            data = Arrays.copyOf(data, Math.max(data.length * 2, size + values.length));
        }
        System.arraycopy(values, 0, data, size, values.length);
        size += values.length;
    }

    int[] done() {
        return Arrays.copyOf(data, size);
    }
}
