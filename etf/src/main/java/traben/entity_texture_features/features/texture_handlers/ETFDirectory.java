package traben.entity_texture_features.features.texture_handlers;

import java.util.ArrayList;
import java.util.HashMap;

import net.minecraft.util.ResourceLocation;

import traben.entity_texture_features.features.ETFManager;
import traben.entity_texture_features.utils.ETFUtils2;

public enum ETFDirectory {
    DOES_NOT_EXIST(null),
    ETF(new String[] { "textures", "etf/random" }),
    OLD_OPTIFINE(new String[] { "textures/entity", "optifine/mob" }),
    OPTIFINE(new String[] { "textures", "optifine/random" }),
    VANILLA(null);

    private final String[] replaceStrings;

    ETFDirectory(String[] replaceStrings) {
        this.replaceStrings = replaceStrings;
    }

    public static HashMap<ResourceLocation, ETFDirectory> getCache() {
        return ETFManager.getInstance().ETF_DIRECTORY_CACHE;
    }

    public static ETFDirectory getDirectoryOf(ResourceLocation vanillaIdentifier) {
        HashMap<ResourceLocation, ETFDirectory> cache = getCache();
        ETFDirectory value = cache.get(vanillaIdentifier);
        if (value == null) {
            value = findDirectoryOf(vanillaIdentifier);
            cache.put(vanillaIdentifier, value);
        }
        return value;
    }

    public static ResourceLocation getDirectoryVersionOf(ResourceLocation vanillaIdentifier) {
        if (vanillaIdentifier == null) {
            return null;
        }
        ETFDirectory directory = getDirectoryOf(vanillaIdentifier);
        switch (directory) {
            case DOES_NOT_EXIST:
                return null;
            case VANILLA:
                return vanillaIdentifier;
            default:
                return getIdentifierAsDirectory(vanillaIdentifier, directory);
        }
    }

    private static ETFDirectory findDirectoryOf(ResourceLocation vanillaIdentifier) {
        String path = vanillaIdentifier.getResourcePath();

        if (path.contains("etf/random/entity") && ETFUtils2.resourceExists(vanillaIdentifier)) {
            return ETF;
        } else if (path.contains("optifine/random/entity") && ETFUtils2.resourceExists(vanillaIdentifier)) {
            return OPTIFINE;
        } else if (path.contains("optifine/mob") && ETFUtils2.resourceExists(vanillaIdentifier)) {
            return OLD_OPTIFINE;
        }

        ArrayList<ETFDirectory> foundDirectories = new ArrayList<>();
        if (ETFUtils2.resourceExists(getIdentifierAsDirectory(vanillaIdentifier, VANILLA))) {
            foundDirectories.add(VANILLA);
        }
        if (ETFUtils2.resourceExists(getIdentifierAsDirectory(vanillaIdentifier, OLD_OPTIFINE))) {
            foundDirectories.add(OLD_OPTIFINE);
        }
        if (ETFUtils2.resourceExists(getIdentifierAsDirectory(vanillaIdentifier, OPTIFINE))) {
            foundDirectories.add(OPTIFINE);
        }
        if (ETFUtils2.resourceExists(getIdentifierAsDirectory(vanillaIdentifier, ETF))) {
            foundDirectories.add(ETF);
        }

        if (foundDirectories.isEmpty()) {
            return DOES_NOT_EXIST;
        } else if (foundDirectories.size() == 1) {
            return foundDirectories.get(0);
        }

        ETFDirectory best = VANILLA;
        String bestPack = null;
        for (ETFDirectory directory : foundDirectories) {
            String pack = ETFUtils2.getTopPackNameElseNull(getIdentifierAsDirectory(vanillaIdentifier, directory));
            if (pack != null && ETFUtils2.isHigherPack(pack, bestPack)) {
                bestPack = pack;
                best = directory;
            }
        }
        return best;
    }

    public static ResourceLocation getIdentifierAsDirectory(ResourceLocation identifier, ETFDirectory directory) {
        if (directory.doesReplace()) {
            return ETFUtils2.res(identifier.getResourceDomain(),
                    identifier.getResourcePath().replace(directory.replaceStrings[0], directory.replaceStrings[1]));
        }
        return identifier;
    }

    public boolean doesReplace() {
        return this.replaceStrings != null;
    }
}
