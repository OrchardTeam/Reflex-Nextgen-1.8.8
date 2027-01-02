package reflex.perf2.warp;

public final class WarpConfig {
    public boolean enabled = true;
    public float rotationLeadScale = 0.12f;
    public float maxYawWarpDeg = 5.0f;
    public float maxPitchWarpDeg = 3.5f;
    public float movementLeadScale = 0.15f;
    public float maxPosOffsetBlocks = 0.25f;
    public float deltaDecayPerFrame = 1.0f;
    public float warpFollowFactor = 0.35f;
}
