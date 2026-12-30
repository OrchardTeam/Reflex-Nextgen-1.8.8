package net.caffeinemc.mods.sodium.client.render.chunk.data;

import net.caffeinemc.mods.sodium.client.model.quad.properties.ModelQuadFacing;

public class ChunkMeshFaces {
    private static byte[] facings = new byte[0];

    public static int[] sort(int[] from, int[] to, int vertices, int stride) {
        int quads = vertices >> 2;
        int[] ends = new int[ModelQuadFacing.COUNT];

        if (facings.length < quads) {
            facings = new byte[quads * 2];
        }

        for (int i = 0; i < quads; i++) {
            int facing = facing(from, i * 4 * stride, stride);
            facings[i] = (byte) facing;
            ends[facing] += 4;
        }

        int start = 0;
        int[] next = new int[ModelQuadFacing.COUNT];

        for (int i = 0; i < ModelQuadFacing.COUNT; i++) {
            next[i] = start;
            start += ends[i];
            ends[i] = start;
        }

        for (int i = 0; i < quads; i++) {
            System.arraycopy(from, i * 4 * stride, to, next[facings[i]] * stride, 4 * stride);
            next[facings[i]] += 4;
        }

        return ends;
    }

    private static int facing(int[] mesh, int a, int stride) {
        int b = a + stride;
        int c = b + stride;
        int d = c + stride;

        float dx0 = Float.intBitsToFloat(mesh[c]) - Float.intBitsToFloat(mesh[a]);
        float dy0 = Float.intBitsToFloat(mesh[c + 1]) - Float.intBitsToFloat(mesh[a + 1]);
        float dz0 = Float.intBitsToFloat(mesh[c + 2]) - Float.intBitsToFloat(mesh[a + 2]);
        float dx1 = Float.intBitsToFloat(mesh[d]) - Float.intBitsToFloat(mesh[b]);
        float dy1 = Float.intBitsToFloat(mesh[d + 1]) - Float.intBitsToFloat(mesh[b + 1]);
        float dz1 = Float.intBitsToFloat(mesh[d + 2]) - Float.intBitsToFloat(mesh[b + 2]);

        return ModelQuadFacing.fromNormal(dy0 * dz1 - dz0 * dy1, dz0 * dx1 - dx0 * dz1, dx0 * dy1 - dy0 * dx1);
    }

    public static int getVisibleFaces(int originX, int originY, int originZ, int boundsMinX, int boundsMinY, int boundsMinZ) {
        int boundsMaxX = boundsMinX + 16;
        int boundsMaxY = boundsMinY + 16;
        int boundsMaxZ = boundsMinZ + 16;

        int planes = (1 << ModelQuadFacing.UNASSIGNED);

        planes |= greaterThan(originX, (boundsMinX - 3)) << ModelQuadFacing.POS_X;
        planes |= greaterThan(originY, (boundsMinY - 3)) << ModelQuadFacing.POS_Y;
        planes |= greaterThan(originZ, (boundsMinZ - 3)) << ModelQuadFacing.POS_Z;

        planes |=    lessThan(originX, (boundsMaxX + 3)) << ModelQuadFacing.NEG_X;
        planes |=    lessThan(originY, (boundsMaxY + 3)) << ModelQuadFacing.NEG_Y;
        planes |=    lessThan(originZ, (boundsMaxZ + 3)) << ModelQuadFacing.NEG_Z;

        return planes;
    }

    private static int greaterThan(int a, int b) {
        return (b - a) >>> 31;
    }

    private static int lessThan(int a, int b) {
        return (a - b) >>> 31;
    }
}
