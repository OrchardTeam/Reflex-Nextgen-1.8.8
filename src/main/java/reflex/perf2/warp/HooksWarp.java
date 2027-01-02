package reflex.perf2.warp;

import net.minecraft.entity.Entity;

public final class HooksWarp {
    public static final FrameWarpController CONTROLLER = new FrameWarpController();

    private HooksWarp() {}

    public static void onLookDelta(float yawDelta, float pitchDelta) {
        CONTROLLER.recordLookDelta(yawDelta, pitchDelta);
    }

    public static void onInputSample(
            long nowNs,
            float yaw,
            float pitch,
            double x,
            double y,
            double z,
            float strafe,
            float forward
    ) {
        CONTROLLER.sampleInput(nowNs, yaw, pitch, x, y, z, strafe, forward);
    }

    public static void onCameraSetupStart(Entity entity) {
        CONTROLLER.beginCameraWarp(entity);
    }

    public static void onCameraSetupEnd() {
        CONTROLLER.endCameraWarp();
    }
}
