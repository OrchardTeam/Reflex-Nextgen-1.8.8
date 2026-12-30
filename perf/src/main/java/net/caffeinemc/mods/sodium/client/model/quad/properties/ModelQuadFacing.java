package net.caffeinemc.mods.sodium.client.model.quad.properties;

public class ModelQuadFacing {
    public static final int POS_X      = 0;
    public static final int POS_Y      = 1;
    public static final int POS_Z      = 2;
    public static final int NEG_X      = 3;
    public static final int NEG_Y      = 4;
    public static final int NEG_Z      = 5;
    public static final int UNASSIGNED = 6;

    public static final int COUNT = 7;

    public static final int ALL = (1 << COUNT) - 1;

    public static int fromNormal(float x, float y, float z) {
        float length = (float) Math.sqrt(x * x + y * y + z * z);

        if (!(length > 0.0F)) {
            return UNASSIGNED;
        }

        if (equal(x / length, 1.0F)) {
            return POS_X;
        } else if (equal(x / length, -1.0F)) {
            return NEG_X;
        } else if (equal(y / length, 1.0F)) {
            return POS_Y;
        } else if (equal(y / length, -1.0F)) {
            return NEG_Y;
        } else if (equal(z / length, 1.0F)) {
            return POS_Z;
        } else if (equal(z / length, -1.0F)) {
            return NEG_Z;
        }

        return UNASSIGNED;
    }

    private static boolean equal(float a, float b) {
        return Math.abs(b - a) < 1.0E-5F;
    }
}
