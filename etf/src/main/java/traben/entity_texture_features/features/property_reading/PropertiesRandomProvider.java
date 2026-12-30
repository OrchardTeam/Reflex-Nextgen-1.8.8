package traben.entity_texture_features.features.property_reading;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;

import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;

import traben.entity_texture_features.features.property_reading.properties.RandomProperties;
import traben.entity_texture_features.features.property_reading.properties.RandomProperty;
import traben.entity_texture_features.features.texture_handlers.ETFDirectory;
import traben.entity_texture_features.utils.ETFLruCache;
import traben.entity_texture_features.utils.ETFUtils2;

public class PropertiesRandomProvider implements VariantSuffixProvider {

    protected final List<RandomPropertyRule> propertyRules;

    protected final ETFLruCache.EaglercraftUUIDBoolean entityCanUpdate = new ETFLruCache.EaglercraftUUIDBoolean(500);

    public int lastMatchedRuleNumber = 0;

    private PropertiesRandomProvider(List<RandomPropertyRule> propertyRules) {
        this.propertyRules = propertyRules;
    }

    public static final String[] SUFFIX_KEYS = { "skins", "textures" };

    public static PropertiesRandomProvider of(ResourceLocation propertiesFileIdentifier,
            ResourceLocation vanillaIdentifier) {
        ResourceLocation directorized = ETFDirectory.getDirectoryVersionOf(propertiesFileIdentifier);
        if (directorized == null) {
            return null;
        }
        try {
            Properties props = ETFUtils2.readPropertiesElseNull(directorized);
            if (props == null) {
                return null;
            }

            List<RandomPropertyRule> propertyRules = getAllValidPropertyObjects(props, directorized);
            if (propertyRules.isEmpty()) {
                ETFUtils2.logWarn("Ignoring properties file that failed to load any cases @ " + directorized);
                return null;
            }

            if (!propertyRules.get(propertyRules.size() - 1).isAlwaysMet()) {
                propertyRules.add(RandomPropertyRule.DEFAULT_RETURN);
            }

            if (ETFUtils2.isFromEqualOrHigherPack(directorized, vanillaIdentifier)) {
                return new PropertiesRandomProvider(propertyRules);
            }
        } catch (Exception e) {
            ETFUtils2.logWarn("Ignoring properties file that caused unexpected exception: " + directorized + "\n" + e);
        }
        return null;
    }

    public static List<RandomPropertyRule> getAllValidPropertyObjects(Properties properties,
            ResourceLocation propertiesFilePath) {
        List<Integer> numbersList = getCaseNumbers(properties.stringPropertyNames());
        validateRuleNumbers(propertiesFilePath, numbersList);

        List<RandomPropertyRule> allRulesOfProperty = new ArrayList<>();
        for (Integer ruleNumber : numbersList) {
            Integer[] suffixesOfRule = getSuffixes(properties, ruleNumber);
            if (suffixesOfRule != null && suffixesOfRule.length != 0) {
                allRulesOfProperty.add(new RandomPropertyRule(
                        propertiesFilePath.toString(),
                        ruleNumber,
                        suffixesOfRule,
                        getWeights(properties, ruleNumber),
                        getSeedOffset(properties, ruleNumber),
                        properties.getProperty("seedSource." + ruleNumber),
                        RandomProperties.getAllRegisteredRandomPropertiesOfIndex(properties, ruleNumber)));
            } else {
                ETFUtils2.logWarn("property number \"" + ruleNumber + ". in file \"" + propertiesFilePath
                        + ". failed to read.");
            }
        }
        return allRulesOfProperty;
    }

    private static int getSeedOffset(Properties props, int num) {
        String seedOffsetStr = props.getProperty("seedOffset." + num);
        if (seedOffsetStr != null) {
            try {
                return Integer.parseInt(seedOffsetStr.trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return 0;
    }

    private static void validateRuleNumbers(final ResourceLocation propertiesFilePath, final List<Integer> numbersList) {
        if (numbersList.isEmpty()) {
            throw new IllegalArgumentException(
                    "Properties file [" + propertiesFilePath + "] contains no rules, this is invalid.");
        }
        if (numbersList.get(0) < 1) {
            throw new IllegalArgumentException("Properties file [" + propertiesFilePath
                    + "] contains rule numbers less than 1, this is invalid.");
        }
    }

    @SuppressWarnings("unchecked")
    private static List<Integer> getCaseNumbers(final Set<String> propIds) {
        Set<Integer> foundRuleNumbers = new TreeSet<>();
        for (String str : propIds) {
            String[] split = str.split("\\.");
            if (split.length >= 2 && !split[1].trim().isEmpty()) {
                String possibleRuleNumber = split[1].replaceAll("\\D", "");
                if (!possibleRuleNumber.isEmpty()) {
                    try {
                        foundRuleNumbers.add(Integer.parseInt(possibleRuleNumber));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        return new ArrayList<>(foundRuleNumbers);
    }

    private static Integer[] getSuffixes(Properties props, int num) {
        Integer[] suffixes;
        try {
            suffixes = readIntegerList(props, num, SUFFIX_KEYS);
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
        if (suffixes != null) {
            for (Integer suffix : suffixes) {
                if (suffix < 1) {
                    ETFUtils2.logWarn("Invalid suffix: [" + suffix + "] in " + java.util.Arrays.toString(suffixes));
                    return null;
                }
            }
        }
        return suffixes;
    }

    private static Integer[] readIntegerList(Properties props, int num, String... keys)
            throws RandomProperty.RandomPropertyException {
        for (String key : keys) {
            String data = props.getProperty(key + "." + num);
            if (data != null) {
                return parseIntegerListWithRanges(data);
            }
        }
        return null;
    }

    static Integer[] parseIntegerListWithRanges(String input) throws RandomProperty.RandomPropertyException {
        if (input == null || input.trim().isEmpty()) {
            return null;
        }
        List<Integer> values = new ArrayList<>();
        for (String part : input.trim().split("\\s+")) {
            int rangeIndex = part.indexOf('-', 1);
            if (rangeIndex > 0 && part.matches("-?\\d+-\\d+")) {
                int from = Integer.parseInt(part.substring(0, rangeIndex));
                int to = Integer.parseInt(part.substring(rangeIndex + 1));
                if (to < from) {
                    int swap = from;
                    from = to;
                    to = swap;
                }
                for (int i = from; i <= to; i++) {
                    values.add(i);
                }
            } else {
                try {
                    values.add(Integer.parseInt(part));
                } catch (NumberFormatException e) {
                    throw new RandomProperty.RandomPropertyException("invalid integer in list: " + part);
                }
            }
        }
        return values.isEmpty() ? null : values.toArray(new Integer[0]);
    }

    private static Integer[] getWeights(Properties props, int num) {
        try {
            return readIntegerList(props, num, "weights");
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    @Override
    public boolean entityCanUpdate(net.lax1dude.eaglercraft.v1_8.EaglercraftUUID uuid) {
        return entityCanUpdate.get(uuid);
    }

    @Override
    public Set<Integer> getAllSuffixes() {
        HashSet<Integer> allSuffixes = new HashSet<>();
        for (RandomPropertyRule rule : propertyRules) {
            allSuffixes.addAll(rule.getSuffixSet());
        }
        return allSuffixes;
    }

    @Override
    public int size() {
        return propertyRules.size();
    }

    @Override
    public int getSuffixForEntity(Entity entityToBeTested) {
        if (entityToBeTested == null) {
            return 0;
        }
        net.lax1dude.eaglercraft.v1_8.EaglercraftUUID id = entityToBeTested.getUniqueID();
        boolean entityHasBeenTestedBefore = entityCanUpdate.containsKey(id);

        int result = testEntityAgainstRules(entityToBeTested, entityHasBeenTestedBefore);

        if (result > 0) {
            return result;
        }
        return 0;
    }

    private int testEntityAgainstRules(final Entity entityToBeTested, boolean isUpdate) {
        for (RandomPropertyRule rule : propertyRules) {
            if (rule.doesEntityMeetConditionsOfThisCase(entityToBeTested, isUpdate, entityCanUpdate)) {
                lastMatchedRuleNumber = rule.ruleNumber;
                return rule.getVariantSuffixFromThisCase(entityToBeTested);
            }
        }
        lastMatchedRuleNumber = 0;
        return 0;
    }
}
