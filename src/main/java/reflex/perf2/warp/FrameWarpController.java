package reflex.perf2.warp;

import net.minecraft.entity.Entity;

public final class FrameWarpController {
    public final WarpConfig config = new WarpConfig();
    private final PoseHistoryBuffer history = new PoseHistoryBuffer(16);

    private float pendingYawDelta = 0.0f;
    private float pendingPitchDelta = 0.0f;
    private float currentYawWarp = 0.0f;
    private float currentPitchWarp = 0.0f;

    private boolean activeWarp = false;
    private Entity targetEntity;
    private float savedYaw;
    private float savedPrevYaw;
    private float savedPitch;
    private float savedPrevPitch;
    private double savedPosX;
    private double savedPrevPosX;
    private double savedPosZ;
    private double savedPrevPosZ;

    private static float clamp(float val, float min, float max) {
        return val < min ? min : (val > max ? max : val);
    }

    public void recordLookDelta(float yawDelta, float pitchDelta) {
        this.pendingYawDelta += yawDelta;
        this.pendingPitchDelta += pitchDelta;
    }

    public void sampleInput(
            long nowNs,
            float curYaw,
            float curPitch,
            double curX,
            double curY,
            double curZ,
            float strafe,
            float forward
    ) {
        history.record(nowNs, curYaw, curPitch, curX, curY, curZ, strafe, forward);
    }

    public void beginCameraWarp(Entity entity) {
        if (!config.enabled || entity == null || activeWarp) return;

        activeWarp = true;
        targetEntity = entity;

        savedYaw = entity.rotationYaw;
        savedPrevYaw = entity.prevRotationYaw;
        savedPitch = entity.rotationPitch;
        savedPrevPitch = entity.prevRotationPitch;
        savedPosX = entity.posX;
        savedPrevPosX = entity.prevPosX;
        savedPosZ = entity.posZ;
        savedPrevPosZ = entity.prevPosZ;

        float yawTarget = clamp(
                pendingYawDelta * config.rotationLeadScale,
                -config.maxYawWarpDeg,
                config.maxYawWarpDeg
        );
        float pitchTarget = clamp(
                pendingPitchDelta * config.rotationLeadScale,
                -config.maxPitchWarpDeg,
                config.maxPitchWarpDeg
        );

        pendingYawDelta = 0.0f;
        pendingPitchDelta = 0.0f;

        float follow = clamp(config.warpFollowFactor, 0.05f, 1.0f);
        currentYawWarp += (yawTarget - currentYawWarp) * follow;
        currentPitchWarp += (pitchTarget - currentPitchWarp) * follow;

        if (Math.abs(currentYawWarp) < 0.01f) currentYawWarp = 0.0f;
        if (Math.abs(currentPitchWarp) < 0.01f) currentPitchWarp = 0.0f;

        entity.rotationYaw = savedYaw + currentYawWarp;
        entity.rotationPitch = clamp(savedPitch + currentPitchWarp, -90.0f, 90.0f);
    }

    public void endCameraWarp() {
        if (!activeWarp || targetEntity == null) return;

        targetEntity.rotationYaw = savedYaw;
        targetEntity.prevRotationYaw = savedPrevYaw;
        targetEntity.rotationPitch = savedPitch;
        targetEntity.prevRotationPitch = savedPrevPitch;
        targetEntity.posX = savedPosX;
        targetEntity.prevPosX = savedPrevPosX;
        targetEntity.posZ = savedPosZ;
        targetEntity.prevPosZ = savedPrevPosZ;

        targetEntity = null;
        activeWarp = false;
    }
}
