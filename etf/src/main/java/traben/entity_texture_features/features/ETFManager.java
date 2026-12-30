package traben.entity_texture_features.features;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import net.lax1dude.eaglercraft.v1_8.EaglercraftUUID;

import net.lax1dude.eaglercraft.v1_8.log4j.LogManager;
import net.lax1dude.eaglercraft.v1_8.log4j.Logger;
import net.lax1dude.eaglercraft.v1_8.opengl.ext.deferred.DeferredStateManager;

import static net.lax1dude.eaglercraft.v1_8.opengl.RealOpenGLEnums.*;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.lax1dude.eaglercraft.v1_8.opengl.GlStateManager;
import net.lax1dude.eaglercraft.v1_8.opengl.OpenGlHelper;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;

import traben.entity_texture_features.ETF;
import traben.entity_texture_features.config.ETFConfig;
import traben.entity_texture_features.features.texture_handlers.ETFDirectory;
import traben.entity_texture_features.features.texture_handlers.ETFTexture;
import traben.entity_texture_features.features.texture_handlers.ETFTextureVariator;
import traben.entity_texture_features.utils.ETFLruCache;
import traben.entity_texture_features.utils.ETFUtils2;

public class ETFManager implements IResourceManagerReloadListener {

    private static final Logger LOGGER = LogManager.getLogger("ETF");

    private static ETFManager instance;

    public static boolean enabled = true;

    public final HashMap<ResourceLocation, ETFTextureVariator> VARIATOR_MAP = new HashMap<>();

    public final HashMap<ResourceLocation, ETFTexture> ETF_TEXTURE_CACHE = new HashMap<>();

    public final HashMap<ResourceLocation, ETFDirectory> ETF_DIRECTORY_CACHE = new HashMap<>();

    public final ETFLruCache.EaglercraftUUIDInteger LAST_SUFFIX_OF_ENTITY = new ETFLruCache.EaglercraftUUIDInteger();

    public final ETFLruCache.EaglercraftUUIDInteger LAST_RULE_INDEX_OF_ENTITY = new ETFLruCache.EaglercraftUUIDInteger();

    public final Set<String> EMISSIVE_SUFFIX_LIST = new HashSet<>();

    private Entity currentEntity = null;

    private ETFTexture currentTexture = null;

    public ETFManager() {
        if (instance == null) {
            instance = this;
        }
        loadEmissiveSuffixes();
    }

    public static ETFManager getInstance() {
        if (instance == null) {
            instance = new ETFManager();
        }
        return instance;
    }

    @Override
    public void onResourceManagerReload(IResourceManager manager) {

        instance = new ETFManager();
        ETFUtils2.clearPackOrderCache();
        LOGGER.info("ETF resources reloaded");
    }

    private void loadEmissiveSuffixes() {
        try {
            String[] paths = { "optifine/emissive.properties", "textures/emissive.properties", "etf/emissive.properties" };
            for (String path : paths) {
                Properties prop = ETFUtils2.readPropertiesElseNull(ETFUtils2.res(path));
                if (prop == null) {
                    continue;
                }

                String[] keys = { "entities.suffix.emissive", "suffix.emissive" };
                for (String key : keys) {
                    String value = prop.getProperty(key);
                    if (value != null) {
                        EMISSIVE_SUFFIX_LIST.add(value.trim());
                    }
                }
            }
            if (ETF.config().alwaysCheckVanillaEmissiveSuffix) {
                EMISSIVE_SUFFIX_LIST.add("_e");
            }
            if (EMISSIVE_SUFFIX_LIST.isEmpty()) {
                EMISSIVE_SUFFIX_LIST.add("_e");
                ETFUtils2.logMessage("no emissive suffixes found: default emissive suffix '_e' used");
            } else {
                ETFUtils2.logMessage("emissive suffixes loaded: " + EMISSIVE_SUFFIX_LIST);
            }
        } catch (Exception e) {
            ETFUtils2.logError("emissive suffixes could not be read: default emissive suffix '_e' used");
            EMISSIVE_SUFFIX_LIST.add("_e");
        }
    }

    public ETFTexture getOrCreateETFTexture(ResourceLocation identifier) {
        ETFTexture texture = ETF_TEXTURE_CACHE.get(identifier);
        if (texture != null) {
            return texture;
        }
        texture = new ETFTexture(identifier);
        ETF_TEXTURE_CACHE.put(identifier, texture);
        return texture;
    }

    public static ResourceLocation redirect(ResourceLocation vanilla, Entity entity) {
        ETFManager manager = getInstance();
        manager.currentEntity = entity;
        manager.currentTexture = null;
        if (!enabled || vanilla == null || !vanilla.getResourcePath().endsWith(".png")) {
            return vanilla;
        }
        if (!ETF.config().enableCustomTextures) {
            return vanilla;
        }
        try {
            ETFTextureVariator variator = manager.VARIATOR_MAP.get(vanilla);
            if (variator == null) {
                variator = ETFTextureVariator.of(vanilla);
                manager.VARIATOR_MAP.put(vanilla, variator);
            }
            ETFTexture texture = variator.getVariantOf(entity);
            manager.currentTexture = texture;

            if (texture.isEmissive() && ETF.config().emissiveRenderMode == ETFConfig.EmissiveRenderModes.DULL) {
                texture.assertPatchedTextures();
            }
            return texture.getTextureIdentifier(entity instanceof EntityLivingBase ? (EntityLivingBase) entity : null);
        } catch (Exception e) {
            ETFUtils2.logWarn("texture redirect failed for " + vanilla + ": " + e);
            return vanilla;
        }
    }

    public static ResourceLocation redirectLayer(ResourceLocation location) {
        if (!enabled || location == null || !location.getResourcePath().endsWith(".png")) {
            return location;
        }
        if (!ETF.config().enableCustomTextures) {
            return location;
        }
        ETFManager manager = getInstance();
        Entity entity = manager.currentEntity;
        if (entity == null) {
            return location;
        }

        if (manager.ETF_TEXTURE_CACHE.containsKey(location)) {
            return location;
        }
        try {
            ETFTextureVariator variator = manager.VARIATOR_MAP.get(location);
            if (variator == null) {
                variator = ETFTextureVariator.of(location);
                manager.VARIATOR_MAP.put(location, variator);
            }
            ETFTexture texture = variator.getVariantOf(entity);
            if (texture.isEmissive() && ETF.config().emissiveRenderMode == ETFConfig.EmissiveRenderModes.DULL) {
                texture.assertPatchedTextures();
            }
            return texture.getTextureIdentifier(entity instanceof EntityLivingBase ? (EntityLivingBase) entity : null);
        } catch (Exception e) {
            ETFUtils2.logWarn("layer texture redirect failed for " + location + ": " + e);
            return location;
        }
    }

    private static final int FULL_BRIGHT = 15728880;

    public static void renderEmissive(RendererLivingEntity<?> renderer, EntityLivingBase entity, ModelBase model,
            float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch,
            float scaleFactor, boolean invisible) {
        if (!enabled || !ETF.config().enableEmissiveTextures) {
            return;
        }

        if (isDeferredRendererActive()) {
            return;
        }
        ETFManager manager = getInstance();
        ETFTexture texture = manager.currentTexture;
        if (texture == null || !texture.isEmissive()) {
            return;
        }
        ResourceLocation emissive = texture.getEmissiveIdentifierOfCurrentState();
        if (emissive == null) {
            return;
        }

        boolean bright = ETF.config().emissiveRenderMode == ETFConfig.EmissiveRenderModes.BRIGHT;

        renderer.bindTexture(emissive);

        if (invisible) {
            GlStateManager.color(1.0F, 1.0F, 1.0F, 0.15F);
            GlStateManager.depthMask(false);
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
            GlStateManager.alphaFunc(GL_GREATER, 0.003921569F);
        } else if (bright) {
            GlStateManager.enableBlend();
            GlStateManager.disableAlpha();
            GlStateManager.blendFunc(GL_ONE, GL_ONE);
        }

        GlStateManager.enablePolygonOffset();
        GlStateManager.doPolygonOffset(-0.025F, 1.0F);

        int j = FULL_BRIGHT % 65536;
        int k = FULL_BRIGHT / 65536;
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, (float) j, (float) k);
        GlStateManager.color(1.0F, 1.0F, 1.0F, invisible ? 0.15F : 1.0F);

        model.render(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scaleFactor);

        int brightness = entity.isBurning() ? FULL_BRIGHT : entity.getBrightnessForRender(0.0F);
        j = brightness % 65536;
        k = brightness / 65536;
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, (float) j, (float) k);

        GlStateManager.disablePolygonOffset();
        if (invisible) {
            GlStateManager.disableBlend();
            GlStateManager.alphaFunc(GL_GREATER, 0.1F);
            GlStateManager.depthMask(true);
        } else if (bright) {
            GlStateManager.disableBlend();
            GlStateManager.enableAlpha();
        }
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    public static boolean isDeferredRendererActive() {
        try {
            return DeferredStateManager.isDeferredRenderer();
        } catch (RuntimeException e) {
            return false;
        }
    }

    public static int getLastSuffixOfEntity(Entity entity) {
        if (entity == null) {
            return -1;
        }
        return getInstance().LAST_SUFFIX_OF_ENTITY.get(entity.getUniqueID());
    }

    public static int getLastRuleIndexOfEntity(Entity entity) {
        if (entity == null) {
            return -1;
        }
        return getInstance().LAST_RULE_INDEX_OF_ENTITY.get(entity.getUniqueID());
    }

    public static String getGeneralPrintout() {
        ETFManager manager = getInstance();
        return "ETF: " + manager.VARIATOR_MAP.size() + " base textures, " + manager.ETF_TEXTURE_CACHE.size()
                + " total textures, " + manager.EMISSIVE_SUFFIX_LIST.size() + " emissive suffix(es)";
    }

    public static EaglercraftUUID currentEntityId() {
        ETFManager manager = getInstance();
        return manager.currentEntity == null ? null : manager.currentEntity.getUniqueID();
    }
}
