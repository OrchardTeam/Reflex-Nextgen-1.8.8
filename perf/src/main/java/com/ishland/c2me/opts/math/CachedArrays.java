package com.ishland.c2me.opts.math;

class CachedArrays {
    static final CachedArrays INSTANCE = new CachedArrays();

    int[] yp = new int[0];
    double[] relY = new double[0];
    double[] fadeY = new double[0];

    int[] zp = new int[0];
    double[] relZ = new double[0];
    double[] fadeZ = new double[0];

    void configureY(int count) {
        if (this.yp.length < count) {
            this.yp = new int[count];
            this.relY = new double[count];
            this.fadeY = new double[count];
        }
    }

    void configureZ(int count) {
        if (this.zp.length < count) {
            this.zp = new int[count];
            this.relZ = new double[count];
            this.fadeZ = new double[count];
        }
    }
}
