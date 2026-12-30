package com.ishland.c2me.opts.math;

public class PerlinNoiseSampler {
    private static final double[] FLAT_SIMPLEX_GRAD = new double[] {
            1, 1, 0, 0,
            -1, 1, 0, 0,
            1, -1, 0, 0,
            -1, -1, 0, 0,
            1, 0, 1, 0,
            -1, 0, 1, 0,
            1, 0, -1, 0,
            -1, 0, -1, 0,
            0, 1, 1, 0,
            0, -1, 1, 0,
            0, 1, -1, 0,
            0, -1, -1, 0,
            1, 1, 0, 0,
            0, -1, 1, 0,
            -1, 1, 0, 0,
            0, -1, -1, 0,
    };

    public static void fill(double[] buf, int[] permutations, double originX, double originY, double originZ,
                            double minX, double minY, double minZ, int sizeX, int sizeY, int sizeZ,
                            double stepX, double stepY, double stepZ, double amplitude) {
        final CachedArrays cachedArrays = CachedArrays.INSTANCE;
        final double scale = 1.0D / amplitude;

        cachedArrays.configureY(sizeY);
        final int[] yp = cachedArrays.yp;
        final double[] relY = cachedArrays.relY;
        final double[] fadeY = cachedArrays.fadeY;
        for (int offY = 0; offY < sizeY; ++offY) {
            final double y = minY + (double) offY * stepY + originY;
            final int floorY = floor(y);
            yp[offY] = floorY & 255;
            relY[offY] = y - (double) floorY;
            fadeY[offY] = perlinFade(relY[offY]);
        }

        cachedArrays.configureZ(sizeZ);
        final int[] zp = cachedArrays.zp;
        final double[] relZ = cachedArrays.relZ;
        final double[] fadeZ = cachedArrays.fadeZ;
        for (int offZ = 0; offZ < sizeZ; ++offZ) {
            final double z = minZ + (double) offZ * stepZ + originZ;
            final int floorZ = floor(z);
            zp[offZ] = floorZ & 255;
            relZ[offZ] = z - (double) floorZ;
            fadeZ[offZ] = perlinFade(relZ[offZ]);
        }

        int idx = 0;

        for (int offX = 0; offX < sizeX; ++offX) {
            final double x = minX + (double) offX * stepX + originX;
            final int floorX = floor(x);
            final double fx0 = x - (double) floorX;
            final double fx1 = fx0 - 1.0D;
            final double dx = perlinFade(fx0);
            final int px0_perm = permutations[floorX & 255];
            final int px1_perm = permutations[(floorX & 255) + 1];

            for (int offZ = 0; offZ < sizeZ; ++offZ) {
                final int pz0 = zp[offZ];
                final double fz0 = relZ[offZ];
                final double fz1 = fz0 - 1.0D;
                final double dz = fadeZ[offZ];

                int py0_prev = -1;
                double lerpx00 = 0.0D;
                double lerpx10 = 0.0D;
                double lerpx01 = 0.0D;
                double lerpx11 = 0.0D;

                for (int offY = 0; offY < sizeY; ++offY) {
                    final int py0 = yp[offY];

                    if (py0_prev != py0) {
                        final double fy0 = relY[offY];
                        final double fy1 = fy0 - 1.0D;
                        final int px0_py0_perm = permutations[px0_perm + py0] + pz0;
                        final int px0_py1_perm = permutations[px0_perm + py0 + 1] + pz0;
                        final int px1_py0_perm = permutations[px1_perm + py0] + pz0;
                        final int px1_py1_perm = permutations[px1_perm + py0 + 1] + pz0;

                        lerpx00 = lerp(dx, grad(permutations[px0_py0_perm], fx0, fy0, fz0), grad(permutations[px1_py0_perm], fx1, fy0, fz0));
                        lerpx10 = lerp(dx, grad(permutations[px0_py1_perm], fx0, fy1, fz0), grad(permutations[px1_py1_perm], fx1, fy1, fz0));
                        lerpx01 = lerp(dx, grad(permutations[px0_py0_perm + 1], fx0, fy0, fz1), grad(permutations[px1_py0_perm + 1], fx1, fy0, fz1));
                        lerpx11 = lerp(dx, grad(permutations[px0_py1_perm + 1], fx0, fy1, fz1), grad(permutations[px1_py1_perm + 1], fx1, fy1, fz1));
                        py0_prev = py0;
                    }

                    final double dy = fadeY[offY];
                    buf[idx++] += lerp(dz, lerp(dy, lerpx00, lerpx10), lerp(dy, lerpx01, lerpx11)) * scale;
                }
            }
        }
    }

    private static int floor(double value) {
        final int i = (int) value;
        return value < (double) i ? i - 1 : i;
    }

    private static double perlinFade(double value) {
        return value * value * value * (value * (value * 6.0D - 15.0D) + 10.0D);
    }

    private static double lerp(double delta, double start, double end) {
        return start + delta * (end - start);
    }

    private static double grad(int hash, double x, double y, double z) {
        final int i = (hash & 15) << 2;
        return FLAT_SIMPLEX_GRAD[i] * x + FLAT_SIMPLEX_GRAD[i + 1] * y + FLAT_SIMPLEX_GRAD[i + 2] * z;
    }
}
