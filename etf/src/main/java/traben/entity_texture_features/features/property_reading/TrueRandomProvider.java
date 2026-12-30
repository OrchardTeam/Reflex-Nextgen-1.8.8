package traben.entity_texture_features.features.property_reading;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.lax1dude.eaglercraft.v1_8.EaglercraftUUID;

import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;

import traben.entity_texture_features.ETF;
import traben.entity_texture_features.features.texture_handlers.ETFDirectory;
import traben.entity_texture_features.utils.ETFUtils2;

public class TrueRandomProvider implements VariantSuffixProvider {

    private final int[] suffixes;

    private TrueRandomProvider(int[] suffixes) {
        this.suffixes = suffixes;
    }

    public static TrueRandomProvider of(ResourceLocation vanillaIdentifier) {
        ResourceLocation second = ETFDirectory.getDirectoryVersionOf(
                ETFUtils2.addVariantNumberSuffix(vanillaIdentifier, 2));
        if (second == null) {
            return null;
        }

        if (!ETFUtils2.isFromEqualOrHigherPack(second, vanillaIdentifier)) {
            return null;
        }

        List<Integer> found = new ArrayList<>();
        found.add(1);
        found.add(2);

        boolean notAllowSkip = !ETF.config().optifine_allowWeirdSkipsInTrueRandom;
        for (int i = 3; i < found.size() + 10; i++) {
            ResourceLocation next = ETFDirectory.getDirectoryVersionOf(
                    ETFUtils2.addVariantNumberSuffix(vanillaIdentifier, i));
            if (next != null) {
                found.add(i);
            } else if (notAllowSkip) {
                break;
            }
        }

        if (found.get(found.size() - 1) != found.size()) {
            ETFUtils2.logWarn("Random suffixes [" + found + "] are not sequential for " + vanillaIdentifier
                    + ", this is not recommended but has been enabled in the optifine compat settings.");
        }

        return new TrueRandomProvider(toIntArray(found));
    }

    private static int[] toIntArray(List<Integer> list) {
        int[] out = new int[list.size()];
        for (int i = 0; i < list.size(); i++) {
            out[i] = list.get(i);
        }
        return out;
    }

    @Override
    public boolean entityCanUpdate(EaglercraftUUID uuid) {
        return false;
    }

    @Override
    public Set<Integer> getAllSuffixes() {
        Set<Integer> all = new HashSet<>();
        for (int suffix : suffixes) {
            all.add(suffix);
        }
        return all;
    }

    @Override
    public int size() {
        return 1;
    }

    @Override
    public int getSuffixForEntity(Entity entityToBeTested) {
        if (entityToBeTested == null) {
            return 0;
        }
        return suffixes[Math.abs(RandomPropertyRule.optifineId(entityToBeTested)) % suffixes.length];
    }
}
