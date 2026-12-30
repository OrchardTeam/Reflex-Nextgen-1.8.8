/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.render;

public class Matrix {
    public static float[] identity() {
        float[] made = new float[16];
        made[0] = made[5] = made[10] = made[15] = 1;
        return made;
    }

    public static float[] multiply(float[] a, float[] b) {
        float[] made = new float[16];
        for (int column = 0; column < 4; column++) {
            for (int row = 0; row < 4; row++) {
                float sum = 0;
                for (int i = 0; i < 4; i++) {
                    sum += a[i * 4 + row] * b[column * 4 + i];
                }
                made[column * 4 + row] = sum;
            }
        }
        return made;
    }

    public static float[] move(float[] a, float x, float y, float z) {
        float[] by = identity();
        by[12] = x;
        by[13] = y;
        by[14] = z;
        return multiply(a, by);
    }

    public static float[] turn(float[] a, float degrees, int axis) {
        float[] by = identity();
        float cos = (float) Math.cos(Math.toRadians(degrees));
        float sin = (float) Math.sin(Math.toRadians(degrees));
        int i = (axis + 1) % 3;
        int j = (axis + 2) % 3;
        by[i * 4 + i] = cos;
        by[i * 4 + j] = sin;
        by[j * 4 + i] = -sin;
        by[j * 4 + j] = cos;
        return multiply(a, by);
    }

    public static float[] box(float half, float near, float far) {
        float[] made = identity();
        made[0] = made[5] = 1 / half;
        made[10] = -2 / (far - near);
        made[14] = -(far + near) / (far - near);
        return made;
    }

    public static float[] point(float[] m, float x, float y, float z) {
        return new float[] { m[0] * x + m[4] * y + m[8] * z, m[1] * x + m[5] * y + m[9] * z, m[2] * x + m[6] * y + m[10] * z };
    }

    public static float[] invert(float[] m) {
        double[][] a = new double[4][8];
        for (int row = 0; row < 4; row++) {
            for (int column = 0; column < 4; column++) {
                a[row][column] = m[column * 4 + row];
            }
            a[row][row + 4] = 1;
        }
        for (int i = 0; i < 4; i++) {
            int best = i;
            for (int row = i + 1; row < 4; row++) {
                best = Math.abs(a[row][i]) > Math.abs(a[best][i]) ? row : best;
            }
            double[] swap = a[i];
            a[i] = a[best];
            a[best] = swap;
            double by = a[i][i];
            if (by == 0) {
                return identity();
            }
            for (int column = 0; column < 8; column++) {
                a[i][column] /= by;
            }
            for (int row = 0; row < 4; row++) {
                double times = a[row][i];
                if (row != i && times != 0) {
                    for (int column = 0; column < 8; column++) {
                        a[row][column] -= a[i][column] * times;
                    }
                }
            }
        }
        float[] made = new float[16];
        for (int row = 0; row < 4; row++) {
            for (int column = 0; column < 4; column++) {
                made[column * 4 + row] = (float) a[row][column + 4];
            }
        }
        return made;
    }
}
