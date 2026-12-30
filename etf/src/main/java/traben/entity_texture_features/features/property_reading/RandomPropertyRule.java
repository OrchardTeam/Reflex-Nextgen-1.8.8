package traben.entity_texture_features.features.property_reading;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import net.lax1dude.eaglercraft.v1_8.EaglercraftUUID;
import net.minecraft.entity.Entity;

import traben.entity_texture_features.features.property_reading.properties.RandomProperty;
import traben.entity_texture_features.utils.ETFUtils2;
import traben.entity_texture_features.utils.ETFLruCache;

public class RandomPropertyRule {

    public final int ruleNumber;
    public final String propertyFile;
    private final Integer[] suffixNumbers;
    private final Integer[] cumulativeWeights;
    private final int weightTotal;
    private final int seedOffset;
    private final SeedSource seedSource;
    private final RandomProperty[] propertiesToTest;
    private final boolean ruleAlwaysApproved;
    private boolean updates;

    static final RandomPropertyRule DEFAULT_RETURN = new RandomPropertyRule();

    private RandomPropertyRule() {
        ruleNumber = 0;
        propertyFile = "default setter";
        suffixNumbers = new Integer[] { 1 };
        propertiesToTest = new RandomProperty[] {};
        ruleAlwaysApproved = true;
        updates = false;
        cumulativeWeights = null;
        weightTotal = 0;
        seedOffset = 0;
        seedSource = SeedSource.entity;
    }

    public RandomPropertyRule(String propertiesFile, int ruleNumber, Integer[] suffixes, Integer[] weights,
            int seedOffset, String seedSource, RandomProperty... properties) {
        this.propertyFile = propertiesFile;
        this.ruleNumber = ruleNumber;
        this.propertiesToTest = properties;
        this.ruleAlwaysApproved = properties.length == 0;
        this.seedOffset = seedOffset;
        if (seedSource == null || seedSource.trim().isEmpty()) {
            this.seedSource = SeedSource.entity;
        } else {
            SeedSource source = SeedSource.entity;
            try {
                source = SeedSource.valueOf(seedSource.trim());
            } catch (IllegalArgumentException e) {
                ETFUtils2.logWarn("Random Property file [" + propertyFile + "] rule # [" + ruleNumber
                        + "] has invalid seed source [" + seedSource + "], ignoring'");
            }
            this.seedSource = source;
        }

        suffixNumbers = suffixes;

        if (weights == null || weights.length == 0) {
            cumulativeWeights = null;
            weightTotal = 0;
        } else {

            if (weights.length != suffixes.length) {
                Integer[] fixed = new Integer[suffixes.length];
                int smaller = Math.min(weights.length, suffixes.length);
                System.arraycopy(weights, 0, fixed, 0, smaller);
                if (weights.length >= suffixes.length) {
                    ETFUtils2.logWarn("Random Property file [" + propertyFile + "] rule # [" + ruleNumber
                            + "] has more weights than suffixes, trimming to match");
                } else {
                    ETFUtils2.logWarn("Random Property file [" + propertyFile + "] rule # [" + ruleNumber
                            + "] has more suffixes than weights, expanding to match");
                    int avgWeight = 0;
                    for (int weight : weights) {
                        avgWeight += weight;
                    }
                    avgWeight /= weights.length;
                    for (int i = weights.length; i < fixed.length; i++) {
                        fixed[i] = avgWeight;
                    }
                }
                weights = fixed;
            }

            int total = 0;
            cumulativeWeights = new Integer[weights.length];
            for (int i = 0; i < weights.length; i++) {
                Integer weight = weights[i];
                if (weight < 0) {
                    total = 0;
                    break;
                }
                total += weight;
                cumulativeWeights[i] = total;
            }
            weightTotal = total;
        }
        updates = false;
        for (RandomProperty property : propertiesToTest) {
            if (property.canPropertyUpdate()) {
                updates = true;
                break;
            }
        }
    }

    public boolean isAlwaysMet() {
        return ruleAlwaysApproved;
    }

    public Set<Integer> getSuffixSet() {
        return new HashSet<>(Arrays.asList(suffixNumbers));
    }

    public boolean doesEntityMeetConditionsOfThisCase(Entity entity, boolean isUpdate,
            ETFLruCache.EaglercraftUUIDBoolean entityCanUpdate) {
        if (ruleAlwaysApproved) {
            return true;
        }
        if (entity == null) {
            return false;
        }
        if (updates) {
            entityCanUpdate.put(entity.getUniqueID(), true);
        }
        try {
            RandomProperty.setCurrentEntity(entity);
            for (RandomProperty property : propertiesToTest) {
                if (!property.testEntity()) {
                    return false;
                }
            }
            return true;
        } catch (Exception e) {
            ETFUtils2.logWarn("Random Property file [" + propertyFile + "] rule # [" + ruleNumber
                    + "] failed with Exception:\n" + e);
            return false;
        }
    }

    public int getVariantSuffixFromThisCase(Entity entity) {
        int seed = getSeedFrom(entity);
        if (weightTotal == 0) {
            return suffixNumbers[Math.abs(seed) % suffixNumbers.length];
        }
        int seedValue = Math.abs(seed) % weightTotal;
        for (int i = 0; i < cumulativeWeights.length; i++) {
            if (seedValue < cumulativeWeights[i]) {
                return suffixNumbers[i];
            }
        }
        return 0;
    }

    private int getSeedFrom(Entity entity) {
        if (entity == null) {
            return 0;
        }
        int seed = seedSource == SeedSource.entity ? optifineId(entity) : optifineVehicleId(entity);
        if (seedOffset != 0) {
            seed ^= ETFUtils2.optifineHashing(seedOffset);
        }
        if (seed == Integer.MIN_VALUE) {
            seed = 0;
        }
        return seed;
    }

    static int optifineId(Entity entity) {
        return (int) (entity.getUniqueID().getLeastSignificantBits() & 0x7FFFFFFFL);
    }

    static int optifineVehicleId(Entity entity) {
        if (entity == null) {
            return 0;
        }
        return entity.ridingEntity == null ? optifineId(entity) : optifineId(entity.ridingEntity);
    }

    private enum SeedSource {
        entity,
        vehicle
    }
}
