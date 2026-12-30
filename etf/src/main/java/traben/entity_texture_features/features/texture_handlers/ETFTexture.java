package traben.entity_texture_features.features.texture_handlers;

import net.lax1dude.eaglercraft.v1_8.opengl.ImageData;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;

import traben.entity_texture_features.ETF;
import traben.entity_texture_features.features.ETFManager;
import traben.entity_texture_features.utils.ETFUtils2;

public class ETFTexture {

    public enum TextureReturnState {
        NORMAL,
        NORMAL_PATCHED,
        BLINK,
        BLINK_PATCHED,
        BLINK2,
        BLINK2_PATCHED,
        APPLY_BLINK,
        APPLY_BLINK2;
    }

    public final ResourceLocation thisIdentifier;
    public TextureReturnState currentTextureState = TextureReturnState.NORMAL;
    public String eSuffix = null;

    private ResourceLocation thisIdentifierPatched = null;
    private ResourceLocation blinkIdentifier = null;
    private ResourceLocation blink2Identifier = null;
    private ResourceLocation blinkIdentifierPatched = null;
    private ResourceLocation blink2IdentifierPatched = null;
    private ResourceLocation emissiveIdentifier = null;
    private ResourceLocation emissiveBlinkIdentifier = null;
    private ResourceLocation emissiveBlink2Identifier = null;
    private Integer blinkLength = ETF.config().blinkLength;
    private Integer blinkFrequency = ETF.config().blinkFrequency;
    private Boolean resourceExists = null;
    private boolean hasPatched = false;

    public ETFTexture(ResourceLocation variantIdentifier) {
        if (variantIdentifier == null) {
            ETFUtils2.logError("ETFTexture had a null identifier this should NOT happen");
            thisIdentifier = null;
            return;
        }
        this.thisIdentifier = variantIdentifier;

        if (variantIdentifier.getResourcePath().endsWith(".png")) {
            setupBlinking();
            setupEmissives();
        }
    }

    private void setupBlinking() {
        if (!ETF.config().enableBlinking || !ETFUtils2.resourceExists(thisIdentifier)) {
            return;
        }

        ResourceLocation possibleBlink = ETFUtils2.replaceIdentifier(thisIdentifier, ".png", "_blink.png");
        if (!ETFUtils2.resourceExists(possibleBlink)) {
            return;
        }

        if (!ETFUtils2.isFromEqualOrHigherPack(possibleBlink, thisIdentifier)) {
            return;
        }
        blinkIdentifier = possibleBlink;

        ResourceLocation possibleBlink2 = ETFUtils2.replaceIdentifier(thisIdentifier, ".png", "_blink2.png");
        if (ETFUtils2.resourceExists(possibleBlink2)
                && ETFUtils2.isFromEqualOrHigherPack(possibleBlink2, thisIdentifier)) {
            blink2Identifier = possibleBlink2;
        }

        ResourceLocation propertyIdentifier = ETFUtils2.replaceIdentifier(possibleBlink, ".png", ".properties");
        java.util.Properties blinkProps = ETFUtils2.readPropertiesElseNull(propertyIdentifier);
        if (blinkProps == null) {
            return;
        }

        if (!ETFUtils2.isFromEqualOrHigherPack(propertyIdentifier, possibleBlink)) {
            return;
        }
        if (blinkProps.containsKey("blinkLength")) {
            try {
                blinkLength = Integer.parseInt(blinkProps.getProperty("blinkLength").replaceAll("\\D", ""));
            } catch (NumberFormatException ignored) {
            }
        }
        if (blinkProps.containsKey("blinkFrequency")) {
            try {
                blinkFrequency = Integer.parseInt(blinkProps.getProperty("blinkFrequency").replaceAll("\\D", ""));
            } catch (NumberFormatException ignored) {
            }
        }
    }

    private void setupEmissives() {
        if (!ETF.config().enableEmissiveTextures || !ETFUtils2.resourceExists(thisIdentifier)) {
            return;
        }
        for (String suffix : ETFManager.getInstance().EMISSIVE_SUFFIX_LIST) {
            ResourceLocation emissiveId = ETFUtils2.replaceIdentifier(thisIdentifier, ".png", suffix + ".png");
            if (!ETFUtils2.resourceExists(emissiveId)) {
                continue;
            }

            if (!ETFUtils2.isFromEqualOrHigherPack(emissiveId, thisIdentifier)) {
                continue;
            }
            emissiveIdentifier = emissiveId;
            eSuffix = suffix;

            ResourceLocation blinkId = ETFUtils2.replaceIdentifier(thisIdentifier, ".png", "_blink" + suffix + ".png");
            if (ETFUtils2.resourceExists(blinkId) && ETFUtils2.isFromEqualOrHigherPack(blinkId, emissiveId)) {
                emissiveBlinkIdentifier = blinkId;

                ResourceLocation blink2Id = ETFUtils2.replaceIdentifier(thisIdentifier, ".png",
                        "_blink2" + suffix + ".png");
                if (ETFUtils2.resourceExists(blink2Id) && ETFUtils2.isFromEqualOrHigherPack(blink2Id, emissiveId)) {
                    emissiveBlink2Identifier = blink2Id;
                }
            }
            break;
        }
    }

    public boolean exists() {
        if (resourceExists == null) {
            resourceExists = ETFUtils2.resourceExists(thisIdentifier);
        }
        return resourceExists;
    }

    public boolean doesBlink() {
        return blinkIdentifier != null;
    }

    public boolean doesBlink2() {
        return blink2Identifier != null;
    }

    public boolean isEmissive() {
        return emissiveIdentifier != null;
    }

    public boolean canPatch() {
        return thisIdentifierPatched != null;
    }

    @Override
    public String toString() {
        return "[" + thisIdentifier + ", emissive=" + isEmissive() + ", blinks=" + doesBlink() + "]";
    }

    public ResourceLocation getTextureIdentifier(EntityLivingBase entity) {
        if (canPatch()) {
            currentTextureState = TextureReturnState.NORMAL_PATCHED;
        } else {
            currentTextureState = TextureReturnState.NORMAL;
        }
        return getBlinkingIdentifier(entity);
    }

    private ResourceLocation getBlinkingIdentifier(EntityLivingBase entity) {
        if (!doesBlink() || entity == null) {
            return identifierOfCurrentState();
        }
        if (entity instanceof EntityPlayer && ((EntityPlayer) entity).isPlayerSleeping()) {

            modifyTextureState(TextureReturnState.APPLY_BLINK);
        } else {

            setBlink(entity.ticksExisted, Math.abs(entity.getUniqueID().hashCode()));
        }
        return identifierOfCurrentState();
    }

    private void setBlink(int currentTime, int hash) {
        int uuidHash = hash % (blinkFrequency * 2) + 20 + blinkFrequency;
        int timeModulated = Math.abs(currentTime % uuidHash);

        if (timeModulated <= blinkLength + blinkLength) {
            if (doesBlink2()) {
                if (timeModulated >= (blinkLength / 1.5) && timeModulated <= blinkLength + 1 + (blinkLength / 3)) {
                    modifyTextureState(TextureReturnState.APPLY_BLINK);
                } else {
                    modifyTextureState(TextureReturnState.APPLY_BLINK2);
                }
            } else {
                modifyTextureState(TextureReturnState.APPLY_BLINK);
            }
        }
    }

    private void modifyTextureState(TextureReturnState givenState) {
        switch (givenState) {
            case APPLY_BLINK:
                currentTextureState = currentTextureState == TextureReturnState.NORMAL_PATCHED
                        ? TextureReturnState.BLINK_PATCHED
                        : TextureReturnState.BLINK;
                break;
            case APPLY_BLINK2:
                switch (currentTextureState) {
                    case NORMAL_PATCHED:
                    case BLINK_PATCHED:
                        currentTextureState = TextureReturnState.BLINK2_PATCHED;
                        break;
                    default:
                        currentTextureState = TextureReturnState.BLINK2;
                }
                break;
            default:
                break;
        }
    }

    private ResourceLocation identifierOfCurrentState() {
        switch (currentTextureState) {
            case NORMAL:
                return thisIdentifier;
            case NORMAL_PATCHED:
                return thisIdentifierPatched;
            case BLINK:
                return blinkIdentifier;
            case BLINK_PATCHED:
                return blinkIdentifierPatched;
            case BLINK2:
                return blink2Identifier;
            case BLINK2_PATCHED:
                return blink2IdentifierPatched;
            default:
                return thisIdentifier;
        }
    }

    public ResourceLocation getEmissiveIdentifierOfCurrentState() {
        switch (currentTextureState) {
            case BLINK:
            case BLINK_PATCHED:
                return emissiveBlinkIdentifier != null ? emissiveBlinkIdentifier : emissiveIdentifier;
            case BLINK2:
            case BLINK2_PATCHED:
                return emissiveBlink2Identifier != null ? emissiveBlink2Identifier : emissiveIdentifier;
            default:
                return emissiveIdentifier;
        }
    }

    public void assertPatchedTextures() {
        if (!isEmissive() || hasPatched) {
            return;
        }
        hasPatched = true;

        if (!ETF.config().enableTexturePatching) {
            return;
        }

        if (ETFManager.isDeferredRendererActive()) {
            return;
        }

        ImageData baseImage = ETFUtils2.getImageElseNull(thisIdentifier);
        if (baseImage == null) {
            return;
        }
        ImageData emissiveImage = ETFUtils2.getImageElseNull(emissiveIdentifier);
        if (emissiveImage == null) {
            return;
        }

        ImageData blinkImage = doesBlink() ? ETFUtils2.getImageElseNull(blinkIdentifier) : null;
        ImageData blink2Image = doesBlink2() ? ETFUtils2.getImageElseNull(blink2Identifier) : null;

        boolean didPatch = false;
        try {
            patchTextureToRemoveZFightingWithOtherTexture(baseImage, emissiveImage);
            didPatch = true;

            if (blinkImage != null && emissiveBlinkIdentifier != null) {
                ImageData emissiveBlinkImage = ETFUtils2.getImageElseNull(emissiveBlinkIdentifier);
                if (emissiveBlinkImage != null) {
                    patchTextureToRemoveZFightingWithOtherTexture(blinkImage, emissiveBlinkImage);
                }

                if (blink2Image != null && emissiveBlink2Identifier != null) {
                    ImageData emissiveBlink2Image = ETFUtils2.getImageElseNull(emissiveBlink2Identifier);
                    if (emissiveBlink2Image != null) {
                        patchTextureToRemoveZFightingWithOtherTexture(blink2Image, emissiveBlink2Image);
                    }
                }
            }
        } catch (Exception e) {
            ETFUtils2.logWarn("patching textures failed for " + thisIdentifier + ": " + e);
        }

        if (didPatch) {
            thisIdentifierPatched = ETFUtils2.res(ETF.PATCH_NAMESPACE_PREFIX + thisIdentifier.getResourceDomain(),
                    thisIdentifier.getResourcePath());
            ETFUtils2.registerImageToIdentifier(baseImage, thisIdentifierPatched);
            ETFManager.getInstance().ETF_TEXTURE_CACHE.put(thisIdentifierPatched, this);

            if (blinkImage != null && blinkIdentifier != null) {
                blinkIdentifierPatched = ETFUtils2.res(
                        ETF.PATCH_NAMESPACE_PREFIX + blinkIdentifier.getResourceDomain(),
                        blinkIdentifier.getResourcePath());
                ETFUtils2.registerImageToIdentifier(blinkImage, blinkIdentifierPatched);
                ETFManager.getInstance().ETF_TEXTURE_CACHE.put(blinkIdentifierPatched, this);
            }
            if (blink2Image != null && blink2Identifier != null) {
                blink2IdentifierPatched = ETFUtils2.res(
                        ETF.PATCH_NAMESPACE_PREFIX + blink2Identifier.getResourceDomain(),
                        blink2Identifier.getResourcePath());
                ETFUtils2.registerImageToIdentifier(blink2Image, blink2IdentifierPatched);
                ETFManager.getInstance().ETF_TEXTURE_CACHE.put(blink2IdentifierPatched, this);
            }
        }
    }

    public static void patchTextureToRemoveZFightingWithOtherTexture(ImageData baseImage, ImageData otherImage)
            throws IndexOutOfBoundsException {
        if (otherImage.width != baseImage.width || otherImage.height != baseImage.height) {
            throw new IndexOutOfBoundsException(
                    "additional texture is not the correct size, ETF has crashed in the patching stage");
        }
        for (int x = 0; x < baseImage.width; x++) {
            for (int y = 0; y < baseImage.height; y++) {
                if ((otherImage.pixels[y * otherImage.width + x] & 0xFF000000) != 0) {
                    baseImage.pixels[y * baseImage.width + x] = 0;
                }
            }
        }
    }
}
