package traben.entity_texture_features.features.property_reading.properties;

import java.util.Calendar;
import java.util.HashSet;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.world.World;

import traben.entity_texture_features.utils.ETFUtils2;

public final class ExternalProperties {

    private ExternalProperties() {
    }

    public static RandomProperty hour(Properties properties, int propertyNum) {
        return simpleCalendar(properties, propertyNum, new String[] { "hour" }, "hour", Calendar.HOUR_OF_DAY);
    }

    public static RandomProperty minute(Properties properties, int propertyNum) {
        return simpleCalendar(properties, propertyNum, new String[] { "minute" }, "minute", Calendar.MINUTE);
    }

    public static RandomProperty second(Properties properties, int propertyNum) {
        return simpleCalendar(properties, propertyNum, new String[] { "second" }, "second", Calendar.SECOND);
    }

    public static RandomProperty monthDay(Properties properties, int propertyNum) {
        return simpleCalendar(properties, propertyNum, new String[] { "monthDay", "month_day" }, "monthDay",
                Calendar.DAY_OF_MONTH);
    }

    public static RandomProperty month(Properties properties, int propertyNum) {
        return simpleCalendar(properties, propertyNum, new String[] { "month" }, "month", Calendar.MONTH, 1);
    }

    public static RandomProperty weekDay(Properties properties, int propertyNum) {
        return simpleCalendar(properties, propertyNum, new String[] { "weekDay", "week_day" }, "weekDay",
                Calendar.DAY_OF_WEEK);
    }

    public static RandomProperty yearDay(Properties properties, int propertyNum) {
        return simpleCalendar(properties, propertyNum, new String[] { "yearDay", "year_day" }, "yearDay",
                Calendar.DAY_OF_YEAR);
    }

    public static RandomProperty year(Properties properties, int propertyNum) {
        return simpleCalendar(properties, propertyNum, new String[] { "year" }, "year", Calendar.YEAR);
    }

    private static RandomProperty simpleCalendar(Properties properties, int propertyNum, String[] ids, String key,
            final int calendarField) {
        return simpleCalendar(properties, propertyNum, ids, key, calendarField, 0);
    }

    private static RandomProperty simpleCalendar(Properties properties, int propertyNum, String[] ids, String key,
            final int calendarField, final int offset) {
        try {
            String data = RandomProperty.readPropertiesOrThrow(properties, propertyNum, key);
            final Set<Integer> allowed = new HashSet<>(java.util.Arrays.asList(RandomProperty.parseIntegerArray(data)));
            return new RandomProperty(true) {
                @Override
                public String[] getPropertyIds() {
                    return ids;
                }

                @Override
                protected boolean testEntityInternal() {
                    return allowed.contains(Calendar.getInstance().get(calendarField) + offset);
                }
            };
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    public static RandomProperty language(Properties properties, int propertyNum) {
        try {
            String data = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "language", "lang");
            final Set<String> expected = new HashSet<>();
            for (String token : data.trim().toLowerCase(Locale.ROOT).split("\\s+")) {
                expected.add(token);
            }
            return new RandomProperty(true) {
                @Override
                public String[] getPropertyIds() {
                    return new String[] { "language", "lang" };
                }

                @Override
                protected boolean testEntityInternal() {
                    String lang = Minecraft.getMinecraft().gameSettings.language;
                    if (lang == null) {
                        return false;
                    }

                    return expected.contains(lang.toLowerCase(Locale.ROOT));
                }
            };
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    public static RandomProperty minecraftVersion(Properties properties, int propertyNum) {
        try {
            String data = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "minecraftVersion",
                    "minecraft_version");
            return stringEqualsProperty(new String[] { "minecraftVersion", "minecraft_version" }, data, "1.8.8");
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    private static RandomProperty stringEqualsProperty(final String[] ids, String data, final String constant) {
        final boolean isRegex = data.startsWith("regex:") || data.startsWith("pattern:")
                || data.startsWith("iregex:") || data.startsWith("ipattern:");
        final RandomProperty.StringArrayOrRegex.StringMatcher regexMatcher = isRegex
                ? RandomProperty.StringArrayOrRegex.getMatcher(data)
                : null;
        final Set<String> expected = new HashSet<>();
        if (!isRegex) {
            for (String token : data.trim().split("\\s+")) {
                expected.add(token);
            }
        }
        return new RandomProperty(true) {
            @Override
            public String[] getPropertyIds() {
                return ids;
            }

            @Override
            protected boolean testEntityInternal() {
                return isRegex ? regexMatcher.matches(constant) : expected.contains(constant);
            }
        };
    }

    public static RandomProperty difficulty(Properties properties, int propertyNum) {
        try {
            String data = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "Difficulty", "difficulty");
            final Set<String> expected = new HashSet<>();
            for (String token : data.trim().toLowerCase(Locale.ROOT).split("\\s+")) {
                expected.add(token);
            }
            return new RandomProperty(true) {
                @Override
                public String[] getPropertyIds() {
                    return new String[] { "Difficulty", "difficulty" };
                }

                @Override
                protected boolean testEntityInternal() {
                    World world = EtfProperties.currentWorld();
                    if (world == null) {
                        return false;
                    }
                    return expected.contains(world.getDifficulty().name().toLowerCase(Locale.ROOT));
                }
            };
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    public static RandomProperty hardcore(Properties properties, int propertyNum) {
        try {
            String data = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "hardcore");
            return new RandomProperty.BooleanValue(data, true) {
                @Override
                public String[] getPropertyIds() {
                    return new String[] { "hardcore" };
                }

                @Override
                protected Boolean getValueFromEntity() {
                    World world = EtfProperties.currentWorld();
                    return world != null && world.getWorldInfo().isHardcoreModeEnabled();
                }
            };
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    public static RandomProperty clientGameMode(Properties properties, int propertyNum) {
        try {
            String data = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "clientGameMode",
                    "client_game_mode");
            final Set<String> expected = new HashSet<>();
            for (String token : data.trim().toLowerCase(Locale.ROOT).split("\\s+")) {
                expected.add(token);
            }
            return new RandomProperty(true) {
                @Override
                public String[] getPropertyIds() {
                    return new String[] { "clientGameMode", "client_game_mode" };
                }

                @Override
                protected boolean testEntityInternal() {
                    Minecraft mc = Minecraft.getMinecraft();
                    if (mc.thePlayer == null) {
                        return false;
                    }

                    String mode = mc.thePlayer.capabilities.isCreativeMode ? "creative" : "survival";
                    return expected.contains(mode);
                }
            };
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    public static RandomProperty resourcePack(Properties properties, int propertyNum) {
        try {
            String data = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "resourcepack",
                    "resourcepacks");
            final boolean isRegex = data.startsWith("regex:") || data.startsWith("pattern:")
                    || data.startsWith("iregex:") || data.startsWith("ipattern:");
            final RandomProperty.StringArrayOrRegex.StringMatcher regexMatcher = isRegex
                    ? RandomProperty.StringArrayOrRegex.getMatcher(data)
                    : null;
            final Set<String> expected = new HashSet<>();
            if (!isRegex) {
                for (String token : data.trim().split("\\s+")) {
                    expected.add(token);
                }
            }
            return new RandomProperty(true) {
                @Override
                public String[] getPropertyIds() {
                    return new String[] { "resourcepack", "resourcepacks" };
                }

                @Override
                protected boolean testEntityInternal() {
                    for (String pack : ETFUtils2.getPackOrder()) {
                        if (isRegex ? regexMatcher.matches(pack) : expected.contains(pack)) {
                            return true;
                        }
                    }
                    return false;
                }
            };
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    public static RandomProperty textureSuffix(Properties properties, int propertyNum) {
        try {
            String data = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "textureSuffix",
                    "texture_suffix");
            final Set<Integer> expected = new HashSet<>(java.util.Arrays.asList(RandomProperty.parseIntegerArray(data)));
            return new RandomProperty(false) {
                @Override
                public String[] getPropertyIds() {
                    return new String[] { "textureSuffix", "texture_suffix" };
                }

                @Override
                protected boolean testEntityInternal() {
                    int suffix = traben.entity_texture_features.features.ETFManager
                            .getLastSuffixOfEntity(RandomProperty.currentEntity);
                    return suffix > 0 && expected.contains(suffix);
                }
            };
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    public static RandomProperty textureRule(Properties properties, int propertyNum) {
        try {
            String data = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "textureRule",
                    "texture_rule");
            final Set<Integer> expected = new HashSet<>(java.util.Arrays.asList(RandomProperty.parseIntegerArray(data)));
            return new RandomProperty(false) {
                @Override
                public String[] getPropertyIds() {
                    return new String[] { "textureRule", "texture_rule" };
                }

                @Override
                protected boolean testEntityInternal() {
                    int rule = traben.entity_texture_features.features.ETFManager
                            .getLastRuleIndexOfEntity(RandomProperty.currentEntity);
                    return rule > 0 && expected.contains(rule);
                }
            };
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    public static RandomProperty neverMatches(final String... ids) {
        return new RandomProperty(false) {
            @Override
            public String[] getPropertyIds() {
                return ids;
            }

            @Override
            protected boolean testEntityInternal() {
                return false;
            }
        };
    }
}
