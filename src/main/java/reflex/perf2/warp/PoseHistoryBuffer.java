package reflex.perf2.warp;

public final class PoseHistoryBuffer {
    private final long[] timeNs;
    private final float[] yaw;
    private final float[] pitch;
    private final double[] x;
    private final double[] y;
    private final double[] z;
    private final float[] strafe;
    private final float[] forward;

    private int head = 0;
    private int size = 0;

    public PoseHistoryBuffer(int capacity) {
        int cap = Math.max(4, capacity);
        this.timeNs = new long[cap];
        this.yaw = new float[cap];
        this.pitch = new float[cap];
        this.x = new double[cap];
        this.y = new double[cap];
        this.z = new double[cap];
        this.strafe = new float[cap];
        this.forward = new float[cap];
    }

    public void record(
            long nowNs,
            float curYaw,
            float curPitch,
            double curX,
            double curY,
            double curZ,
            float moveStrafe,
            float moveForward
    ) {
        int idx = head;
        timeNs[idx] = nowNs;
        yaw[idx] = curYaw;
        pitch[idx] = curPitch;
        x[idx] = curX;
        y[idx] = curY;
        z[idx] = curZ;
        strafe[idx] = moveStrafe;
        forward[idx] = moveForward;

        head = (head + 1) % yaw.length;
        if (size < yaw.length) {
            size++;
        }
    }

    public int size() {
        return size;
    }

    public float latestStrafe() {
        if (size == 0) return 0.0f;
        int idx = (head - 1 + strafe.length) % strafe.length;
        return strafe[idx];
    }

    public float latestForward() {
        if (size == 0) return 0.0f;
        int idx = (head - 1 + forward.length) % forward.length;
        return forward[idx];
    }
}
