package traben.entity_texture_features.features.property_reading.properties;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;

import traben.entity_texture_features.utils.ETFUtils2;

public abstract class RandomProperty {

    public static class RandomPropertyException extends Exception {
        public RandomPropertyException(String message) {
            super(message);
        }
    }

    protected static Entity currentEntity;

    public static void setCurrentEntity(Entity entity) {
        currentEntity = entity;
    }

    protected final boolean canUpdate;

    protected RandomProperty(boolean canUpdate) {
        this.canUpdate = canUpdate;
    }

    public boolean canPropertyUpdate() {
        return canUpdate;
    }

    public final boolean testEntity() {
        try {
            return testEntityInternal();
        } catch (Exception e) {
            ETFUtils2.logWarn("property " + Arrays.toString(getPropertyIds()) + " failed with exception: " + e);
            return false;
        }
    }

    protected abstract boolean testEntityInternal();

    public abstract String[] getPropertyIds();

    protected static String readPropertiesOrThrow(Properties properties, int propertyNum, String... keys)
            throws RandomPropertyException {
        for (String key : keys) {
            String data = properties.getProperty(key + "." + propertyNum);
            if (data != null) {
                return data.trim();
            }
        }
        throw new RandomPropertyException("no property found for " + Arrays.toString(keys) + "." + propertyNum);
    }

    public static abstract class StringArrayOrRegex extends RandomProperty {
        private static final Pattern GROUP_BY_QUOTATION = Pattern.compile("([^\"]\\S*|\".+?\")\\s*");

        protected final String originalInput;
        protected final Set<String> array;
        protected final StringMatcher matcher;
        protected final boolean usesRegex;
        protected final boolean doPrint;

        protected StringArrayOrRegex(String stringInput, boolean canUpdate) throws RandomPropertyException {
            super(canUpdate);
            if (stringInput == null || stringInput.trim().isEmpty()) {
                throw new RandomPropertyException(getPropertyIdString() + " property was broken");
            }
            originalInput = stringInput;
            doPrint = stringInput.startsWith("print:");
            String testString = doPrint ? stringInput.substring(6) : stringInput;

            if (testString.startsWith("regex:") || testString.startsWith("pattern:")
                    || testString.startsWith("iregex:") || testString.startsWith("ipattern:")) {
                matcher = getMatcher(testString);
                array = new HashSet<>();
                array.add(testString);
                usesRegex = true;
            } else {
                String[] split = testString.trim().split("\\s+");
                array = new HashSet<>();
                for (String str : split) {
                    array.add(shouldForceLowerCaseCheck() ? str.toLowerCase() : str);
                }

                if (split.length != 1) {
                    array.add(testString.trim());
                }
                matcher = this::testArray;
                usesRegex = false;
            }
        }

        private String getPropertyIdString() {
            String[] ids = getPropertyIds();
            return ids.length == 0 ? "property" : ids[0];
        }

        protected boolean testString(String value) {
            if (value == null) {
                return false;
            }
            String toTest = shouldForceLowerCaseCheck() ? value.toLowerCase() : value;
            if (doPrint) {
                ETFUtils2.logMessage("[ETF print] " + getPropertyIdString() + " value: " + toTest);
            }
            return matcher.matches(toTest);
        }

        private boolean testArray(String value) {
            return array.contains(value);
        }

        protected abstract boolean shouldForceLowerCaseCheck();

        protected abstract String getValueFromEntity();

        @Override
        protected boolean testEntityInternal() {
            return testString(getValueFromEntity());
        }

        public interface StringMatcher {
            boolean matches(String value);
        }

        public static StringMatcher getMatcher(String input) {
            if (input.startsWith("regex:")) {
                final Pattern pattern = Pattern.compile(input.substring(6));
                return value -> pattern.matcher(value).matches();
            }
            if (input.startsWith("iregex:")) {
                final Pattern pattern = Pattern.compile(input.substring(7), Pattern.CASE_INSENSITIVE);
                return value -> pattern.matcher(value).matches();
            }
            if (input.startsWith("pattern:")) {
                final String patternStr = input.substring(8);
                return value -> matchesPattern(value, patternStr, false);
            }
            if (input.startsWith("ipattern:")) {
                final String patternStr = input.substring(9);
                return value -> matchesPattern(value, patternStr, true);
            }

            final Set<String> list = new HashSet<>(Arrays.asList(input.trim().split("\\s+")));
            return list::contains;
        }

        public static boolean matchesPattern(String value, String pattern, boolean caseInsensitive) {
            if (caseInsensitive) {
                value = value.toLowerCase();
                pattern = pattern.toLowerCase();
            }
            return matchesPatternImpl(value, pattern);
        }

        private static boolean matchesPatternImpl(String value, String pattern) {

            int valueIndex = 0, patternIndex = 0;
            int starIndex = -1, valueMatch = 0;
            while (valueIndex < value.length()) {
                if (patternIndex < pattern.length()
                        && (pattern.charAt(patternIndex) == '?' || pattern.charAt(patternIndex) == value.charAt(valueIndex))) {
                    valueIndex++;
                    patternIndex++;
                } else if (patternIndex < pattern.length() && pattern.charAt(patternIndex) == '*') {
                    starIndex = patternIndex++;
                    valueMatch = valueIndex;
                } else if (starIndex != -1) {
                    patternIndex = starIndex + 1;
                    valueIndex = ++valueMatch;
                } else {
                    return false;
                }
            }
            while (patternIndex < pattern.length() && pattern.charAt(patternIndex) == '*') {
                patternIndex++;
            }
            return patternIndex == pattern.length();
        }

        public static List<String> splitByQuotes(String input) {
            List<String> out = new ArrayList<>();
            Matcher m = GROUP_BY_QUOTATION.matcher(input);
            while (m.find()) {
                out.add(m.group(1).replace("\"", "").trim());
            }
            return out;
        }
    }

    public static Integer[] parseIntegerArray(String input) throws RandomPropertyException {
        if (input == null || input.trim().isEmpty()) {
            throw new RandomPropertyException("integer property was broken");
        }
        List<Integer> values = new ArrayList<>();
        for (String part : input.trim().split("\\s+")) {
            int rangeIndex = part.indexOf('-');
            if (rangeIndex > 0 && part.matches("\\d+-\\d+")) {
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
                    throw new RandomPropertyException("invalid integer in property: " + part);
                }
            }
        }
        if (values.isEmpty()) {
            throw new RandomPropertyException("integer property was empty");
        }
        return values.toArray(new Integer[0]);
    }

    public static Integer[] readIntegerArray(Properties properties, int propertyNum, String... keys)
            throws RandomPropertyException {
        for (String key : keys) {
            String data = properties.getProperty(key + "." + propertyNum);
            if (data != null) {
                return parseIntegerArray(data);
            }
        }
        throw new RandomPropertyException("no integer property found for " + Arrays.toString(keys));
    }

    public static abstract class NumberRange extends RandomProperty {
        protected final String originalInput;
        private final boolean[] isRange;
        private final float[] min;
        private final float[] max;

        protected NumberRange(String input, boolean canUpdate) throws RandomPropertyException {
            super(canUpdate);
            if (input == null || input.trim().isEmpty()) {
                throw new RandomPropertyException("range property was broken");
            }
            originalInput = input;
            String[] parts = input.trim().split("\\s+");
            isRange = new boolean[parts.length];
            min = new float[parts.length];
            max = new float[parts.length];
            try {
                for (int i = 0; i < parts.length; i++) {
                    String part = parts[i];
                    int rangeIndex = part.indexOf('-', 1);
                    if (rangeIndex > 0) {
                        min[i] = Float.parseFloat(part.substring(0, rangeIndex));
                        max[i] = Float.parseFloat(part.substring(rangeIndex + 1));
                        isRange[i] = true;
                        if (max[i] < min[i]) {
                            float swap = min[i];
                            min[i] = max[i];
                            max[i] = swap;
                        }
                    } else {
                        min[i] = Float.parseFloat(part);
                        max[i] = min[i];
                        isRange[i] = false;
                    }
                }
            } catch (NumberFormatException e) {
                throw new RandomPropertyException("invalid number in range property: " + input);
            }
        }

        protected boolean testNumber(Float value) {
            if (value == null) {
                return false;
            }
            for (int i = 0; i < min.length; i++) {
                if (isRange[i] ? (value >= min[i] && value <= max[i]) : (value == min[i])) {
                    return true;
                }
            }
            return false;
        }

        protected abstract Float getRangeValueFromEntity();

        @Override
        protected boolean testEntityInternal() {
            return testNumber(getRangeValueFromEntity());
        }
    }

    public static abstract class BooleanValue extends RandomProperty {
        private final boolean expected;

        protected BooleanValue(String input, boolean canUpdate) throws RandomPropertyException {
            super(canUpdate);
            if (input == null || input.trim().isEmpty()) {
                throw new RandomPropertyException("boolean property was broken");
            }
            String cleaned = input.trim().toLowerCase();
            if ("true".equals(cleaned) || "yes".equals(cleaned)) {
                expected = true;
            } else if ("false".equals(cleaned) || "no".equals(cleaned)) {
                expected = false;
            } else {
                throw new RandomPropertyException("invalid boolean: " + input);
            }
        }

        protected abstract Boolean getValueFromEntity();

        @Override
        protected boolean testEntityInternal() {
            Boolean value = getValueFromEntity();
            return value != null && value == expected;
        }
    }

    public static abstract class NbtLike extends RandomProperty {
        private final Map<String, StringArrayOrRegex.StringMatcher> tests = new LinkedHashMap<>();
        private final boolean printAll;

        protected NbtLike(Properties properties, int propertyNum, String prefix, boolean canUpdate)
                throws RandomPropertyException {
            super(canUpdate);
            String keyPrefix = prefix + "." + propertyNum + '.';
            boolean anyPrintAll = false;
            for (Map.Entry<Object, Object> entry : properties.entrySet()) {
                String key = String.valueOf(entry.getKey());
                if (key.startsWith(keyPrefix)) {
                    String nbtName = key.substring(keyPrefix.length());
                    String instruction = String.valueOf(entry.getValue()).trim();
                    if (nbtName.isEmpty() || instruction.isEmpty()) {
                        throw new RandomPropertyException("blank nbt instruction at " + key);
                    }
                    anyPrintAll = anyPrintAll || instruction.startsWith("print_all:");
                    if (instruction.startsWith("print_all:")) {
                        instruction = instruction.substring(10);
                    }
                    if (instruction.startsWith("print:")) {
                        String printValue = instruction.substring(6);
                        tests.put(nbtName, value -> {
                            ETFUtils2.logMessage("[ETF print] nbt." + nbtName + " value: " + value);
                            return value != null && value.equals(printValue);
                        });
                    } else if (instruction.startsWith("regex:") || instruction.startsWith("pattern:")
                            || instruction.startsWith("iregex:") || instruction.startsWith("ipattern:")) {
                        tests.put(nbtName, StringArrayOrRegex.getMatcher(instruction));
                    } else {

                        if (instruction.startsWith("contains:")) {
                            final String contains = instruction.substring(9);
                            tests.put(nbtName, value -> value != null && value.contains(contains));
                        } else {
                            final String equals = instruction;
                            tests.put(nbtName, value -> value != null && value.equals(equals));
                        }
                    }
                }
            }
            printAll = anyPrintAll;
            if (tests.isEmpty()) {
                throw new RandomPropertyException("nbt testing map was empty");
            }
        }

        @Override
        protected boolean testEntityInternal() {
            Map<String, String> nbt = getEntityNbt();
            if (nbt == null) {
                return false;
            }
            if (printAll) {
                ETFUtils2.logMessage("[ETF print_all] entity nbt: " + nbt);
            }
            for (Map.Entry<String, StringArrayOrRegex.StringMatcher> test : tests.entrySet()) {
                String value = nbt.get(test.getKey());
                if (value == null || !test.getValue().matches(value)) {
                    return false;
                }
            }
            return true;
        }

        protected abstract Map<String, String> getEntityNbt();
    }

    protected static EntityLivingBase currentLiving() {
        return currentEntity instanceof EntityLivingBase ? (EntityLivingBase) currentEntity : null;
    }
}
