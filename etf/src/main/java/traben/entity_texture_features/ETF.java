package traben.entity_texture_features;

import traben.entity_texture_features.config.ETFConfig;

public final class ETF {

    public static final String MOD_ID = "entity_texture_features";
    public static final String MOD_NAME = "Entity Texture Features";
    public static final String VERSION = "1.8.8-reflex-port";

    public static final String PATCH_NAMESPACE_PREFIX = "etf_patched_";

    private static final ETFConfig CONFIG = new ETFConfig();

    public static ETFConfig config() {
        return CONFIG;
    }

    private ETF() {
    }
}
