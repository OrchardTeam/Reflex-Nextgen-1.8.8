package traben.entity_texture_features.config;

public class ETFConfig {

    public boolean enableCustomTextures = true;

    public int textureUpdateDelayTicks = 5;

    public boolean optifine_allowWeirdSkipsInTrueRandom = true;

    public boolean optifine_preventBaseTextureInOptifineDirectory = true;

    public boolean enableEmissiveTextures = true;

    public boolean alwaysCheckVanillaEmissiveSuffix = true;

    public EmissiveRenderModes emissiveRenderMode = EmissiveRenderModes.BRIGHT;

    public enum EmissiveRenderModes {
        DULL,
        BRIGHT
    }

    public boolean enableBlinking = true;

    public int blinkFrequency = 150;

    public int blinkLength = 1;

    public boolean enableTexturePatching = true;

    public boolean logTextureDataInitialization = false;
}
