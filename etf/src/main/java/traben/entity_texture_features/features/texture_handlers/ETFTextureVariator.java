package traben.entity_texture_features.features.texture_handlers;

import java.util.HashMap;
import java.util.Map;
import net.lax1dude.eaglercraft.v1_8.EaglercraftUUID;

import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

import traben.entity_texture_features.ETF;
import traben.entity_texture_features.features.ETFManager;
import traben.entity_texture_features.features.property_reading.PropertiesRandomProvider;
import traben.entity_texture_features.features.property_reading.TrueRandomProvider;
import traben.entity_texture_features.features.property_reading.VariantSuffixProvider;
import traben.entity_texture_features.utils.ETFLruCache;
import traben.entity_texture_features.utils.ETFUtils2;

public abstract class ETFTextureVariator {

    public static ETFTextureVariator of(ResourceLocation vanillaIdentifier) {
        VariantSuffixProvider provider = PropertiesRandomProvider.of(
                ETFUtils2.replaceIdentifier(vanillaIdentifier, ".png", ".properties"), vanillaIdentifier);
        if (provider != null) {
            return new Multiple(vanillaIdentifier, provider);
        }
        TrueRandomProvider trueRandom = TrueRandomProvider.of(vanillaIdentifier);
        if (trueRandom != null) {
            return new Multiple(vanillaIdentifier, trueRandom);
        }
        return new Singleton(vanillaIdentifier);
    }

    public ETFTexture getVariantOf(Entity entity) {
        return getVariantOfInternal(entity);
    }

    protected abstract ETFTexture getVariantOfInternal(Entity entity);

    protected abstract ResourceLocation getVanillaIdentifier();

    public static class Singleton extends ETFTextureVariator {
        private final ETFTexture self;
        private final ResourceLocation vanillaIdentifier;

        Singleton(ResourceLocation singletonId) {
            vanillaIdentifier = singletonId;
            self = ETFManager.getInstance().getOrCreateETFTexture(singletonId);
            if (ETF.config().logTextureDataInitialization) {
                ETFUtils2.logMessage(" - no variants for: " + self);
            }
        }

        @Override
        protected ETFTexture getVariantOfInternal(Entity entity) {
            return self;
        }

        @Override
        protected ResourceLocation getVanillaIdentifier() {
            return vanillaIdentifier;
        }
    }

    private static class Multiple extends ETFTextureVariator {

        private final ETFLruCache.EaglercraftUUIDInteger entitySuffixMap = new ETFLruCache.EaglercraftUUIDInteger(500);
        private final VariantSuffixProvider suffixProvider;
        private final Map<Integer, ETFTexture> variantMap;
        private final ResourceLocation vanillaIdentifier;

        private final ETFLruCache.EaglercraftUUIDInteger lastEvaluatedTick = new ETFLruCache.EaglercraftUUIDInteger(500);

        Multiple(ResourceLocation vanillaIdentifier, VariantSuffixProvider provider) {
            this.vanillaIdentifier = vanillaIdentifier;
            this.suffixProvider = provider;

            ResourceLocation directorized = ETF.config().optifine_preventBaseTextureInOptifineDirectory
                    ? vanillaIdentifier
                    : ETFDirectory.getDirectoryVersionOf(vanillaIdentifier);
            if (directorized == null) {
                directorized = vanillaIdentifier;
            }
            final ETFTexture vanilla = ETFManager.getInstance().getOrCreateETFTexture(directorized);

            variantMap = new HashMap<Integer, ETFTexture>() {
                @Override
                public ETFTexture get(Object key) {
                    ETFTexture value = super.get(key);
                    return value != null ? value : vanilla;
                }
            };
            variantMap.put(1, vanilla);

            boolean logging = ETF.config().logTextureDataInitialization;
            java.util.Set<Integer> suffixes = suffixProvider.getAllSuffixes();
            suffixes.remove(0);
            suffixes.remove(1);
            for (Integer suffix : suffixes) {
                ResourceLocation variant = ETFDirectory
                        .getDirectoryVersionOf(ETFUtils2.addVariantNumberSuffix(vanillaIdentifier, suffix));
                if (logging) {
                    ETFUtils2.logMessage(" - looked for variant: " + variant);
                }

                if (variant != null) {
                    variantMap.put(suffix, ETFManager.getInstance().getOrCreateETFTexture(variant));
                }
            }
        }

        @Override
        protected ETFTexture getVariantOfInternal(Entity entity) {
            if (entity == null) {
                return variantMap.get(1);
            }
            EaglercraftUUID id = entity.getUniqueID();
            int knownSuffix = entitySuffixMap.get(id);

            if (knownSuffix != -1 && !shouldExpire(entity, id, knownSuffix)) {
                return variantMap.get(knownSuffix);
            }

            int newSuffix = determineNewSuffix(entity);
            entitySuffixMap.put(id, newSuffix);
            return variantMap.get(newSuffix);
        }

        private boolean shouldExpire(Entity entity, EaglercraftUUID id, int knownSuffix) {
            int delay = ETF.config().textureUpdateDelayTicks;
            if (delay <= 0 || !suffixProvider.entityCanUpdate(id)) {

                return false;
            }
            World world = entity.worldObj;
            if (world == null) {
                return false;
            }
            long tick = world.getTotalWorldTime();

            if (tick % delay != Math.abs(id.hashCode()) % delay) {
                return false;
            }

            int lastTick = lastEvaluatedTick.get(id);
            if (lastTick == tick) {
                return false;
            }
            lastEvaluatedTick.put(id, (int) tick);
            return true;
        }

        private int determineNewSuffix(Entity entity) {
            int suffix = suffixProvider.getSuffixForEntity(entity);
            ETFManager.getInstance().LAST_SUFFIX_OF_ENTITY.put(entity.getUniqueID(), suffix);
            if (suffixProvider instanceof PropertiesRandomProvider) {

                int rule = ((PropertiesRandomProvider) suffixProvider).lastMatchedRuleNumber;
                ETFManager.getInstance().LAST_RULE_INDEX_OF_ENTITY.put(entity.getUniqueID(), rule);
            }
            return suffix;
        }

        @Override
        protected ResourceLocation getVanillaIdentifier() {
            return vanillaIdentifier;
        }
    }
}
