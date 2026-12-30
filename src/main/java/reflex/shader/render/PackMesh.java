/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.render;

import net.lax1dude.eaglercraft.v1_8.EagRuntime;
import net.lax1dude.eaglercraft.v1_8.internal.buffer.IntBuffer;
import net.lax1dude.eaglercraft.v1_8.opengl.EaglercraftGPU;
import net.lax1dude.eaglercraft.v1_8.opengl.WorldRenderer;
import net.minecraft.block.Block;

public class PackMesh {
    public static final int STRIDE = 13;
    private static final int FROM = 7;

    private static IntBuffer buffer = EagRuntime.allocateIntBuffer(0x10000);
    private static int[] out = new int[0];

    public static void upload(int list, WorldRenderer from) {
        int count = from.getVertexCount();
        int[] in = from.copy();
        if (out.length < count * STRIDE) {
            out = new int[count * STRIDE * 2];
        }
        for (int i = 0; i + 3 < count; i += 4) {
            quad(in, i * FROM, i * STRIDE);
        }
        if (buffer.capacity() < count * STRIDE) {
            EagRuntime.freeIntBuffer(buffer);
            buffer = EagRuntime.allocateIntBuffer(count * STRIDE * 2);
        }
        buffer.clear();
        buffer.put(out, 0, count * STRIDE);
        buffer.flip();
        EaglercraftGPU.uploadPackList(list, buffer, count);
        from.reset();
    }

    private static float at(int[] in, int index) {
        return Float.intBitsToFloat(in[index]);
    }

    private static int small(float x, float y, float z, float w) {
        return Math.round(x * 127) & 255 | (Math.round(y * 127) & 255) << 8 | (Math.round(z * 127) & 255) << 16 | (Math.round(w * 127) & 255) << 24;
    }

    private static void quad(int[] in, int from, int to) {
        int b = from + FROM;
        int c = b + FROM;
        int d = c + FROM;
        float x1 = at(in, c) - at(in, from);
        float y1 = at(in, c + 1) - at(in, from + 1);
        float z1 = at(in, c + 2) - at(in, from + 2);
        float x2 = at(in, d) - at(in, b);
        float y2 = at(in, d + 1) - at(in, b + 1);
        float z2 = at(in, d + 2) - at(in, b + 2);
        float nx = y1 * z2 - z1 * y2;
        float ny = z1 * x2 - x1 * z2;
        float nz = x1 * y2 - y1 * x2;
        float size = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        size = size == 0 ? 1 : size;
        nx /= size;
        ny /= size;
        nz /= size;

        float ex = at(in, b) - at(in, from);
        float ey = at(in, b + 1) - at(in, from + 1);
        float ez = at(in, b + 2) - at(in, from + 2);
        float fx = at(in, c) - at(in, from);
        float fy = at(in, c + 1) - at(in, from + 1);
        float fz = at(in, c + 2) - at(in, from + 2);
        float u1 = at(in, b + 4) - at(in, from + 4);
        float v1 = at(in, b + 5) - at(in, from + 5);
        float u2 = at(in, c + 4) - at(in, from + 4);
        float v2 = at(in, c + 5) - at(in, from + 5);
        float by = u1 * v2 - u2 * v1;
        by = by == 0 ? 1 : 1 / by;
        float tx = by * (v2 * ex - v1 * fx);
        float ty = by * (v2 * ey - v1 * fy);
        float tz = by * (v2 * ez - v1 * fz);
        float bx = by * (-u2 * ex + u1 * fx);
        float bby = by * (-u2 * ey + u1 * fy);
        float bz = by * (-u2 * ez + u1 * fz);
        float long1 = (float) Math.sqrt(tx * tx + ty * ty + tz * tz);
        long1 = long1 == 0 ? 1 : long1;
        tx /= long1;
        ty /= long1;
        tz /= long1;
        float side = (ty * nz - tz * ny) * bx + (tz * nx - tx * nz) * bby + (tx * ny - ty * nx) * bz < 0 ? -1 : 1;

        int middleU = Float.floatToRawIntBits((at(in, from + 4) + at(in, b + 4) + at(in, c + 4) + at(in, d + 4)) / 4);
        int middleV = Float.floatToRawIntBits((at(in, from + 5) + at(in, b + 5) + at(in, c + 5) + at(in, d + 5)) / 4);
        int light = in[from + 6];
        int packed = light >> 8 & 255 | (light >> 24 & 15) << 8;
        Block block = Block.getBlockById(packed >> 4);
        int entity = Shaders.ids.block(packed) & 0xFFFF | block.getRenderType() << 16;
        int more = packed & 15 | block.getLightValue() << 16;
        int normal = small(nx, ny, nz, 0);
        int tangent = small(tx, ty, tz, side);
        float shade = Shaders.oldLighting ? 1 : ny > 0.99f ? 1 : ny < -0.99f ? 0.5f : Math.abs(nz) > 0.99f ? 0.8f : Math.abs(nx) > 0.99f ? 0.6f : 1;
        for (int i = 0; i < 4; i++) {
            int a = from + i * FROM;
            int o = to + i * STRIDE;
            out[o] = in[a];
            out[o + 1] = in[a + 1];
            out[o + 2] = in[a + 2];
            out[o + 3] = shade == 1 ? in[a + 3] : lighten(in[a + 3], shade);
            out[o + 4] = in[a + 4];
            out[o + 5] = in[a + 5];
            out[o + 6] = normal;
            out[o + 7] = in[a + 6] & 0x00FF00FF;
            out[o + 8] = entity;
            out[o + 9] = more;
            out[o + 10] = middleU;
            out[o + 11] = middleV;
            out[o + 12] = tangent;
        }
    }

    private static int lighten(int color, float shade) {
        int red = Math.min(255, Math.round((color & 255) / shade));
        int green = Math.min(255, Math.round((color >> 8 & 255) / shade));
        int blue = Math.min(255, Math.round((color >> 16 & 255) / shade));
        return red | green << 8 | blue << 16 | color & 0xFF000000;
    }
}
