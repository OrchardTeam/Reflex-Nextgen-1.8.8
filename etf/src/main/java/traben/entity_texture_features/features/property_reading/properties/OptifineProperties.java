package traben.entity_texture_features.features.property_reading.properties;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;

import traben.entity_texture_features.utils.ETFUtils2;

public final class OptifineProperties {

    private OptifineProperties() {
    }

    public static RandomProperty baby(Properties properties, int propertyNum) {
        try {
            String data = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "baby");
            final boolean expected = parseBoolean(data);
            return new RandomProperty.BooleanValue(data, false) {
                @Override
                public String[] getPropertyIds() {
                    return new String[] { "baby" };
                }

                @Override
                protected Boolean getValueFromEntity() {
                    Entity entity = RandomProperty.currentEntity;
                    if (entity instanceof EntityAgeable) {
                        return ((EntityAgeable) entity).isChild();
                    }
                    return false;
                }
            };
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    private static boolean parseBoolean(String input) throws RandomProperty.RandomPropertyException {
        String cleaned = input.trim().toLowerCase(Locale.ROOT);
        if ("true".equals(cleaned) || "yes".equals(cleaned)) {
            return true;
        }
        if ("false".equals(cleaned) || "no".equals(cleaned)) {
            return false;
        }
        throw new RandomProperty.RandomPropertyException("invalid boolean: " + input);
    }

    private static final Map<String, Set<String>> BIOME_ALIASES = new HashMap<>();

    private static void biomeAlias(String canonical, String... aliases) {
        Set<String> set = new HashSet<>();
        set.add(canonical);
        for (String alias : aliases) {
            set.add(alias);
            set.add(alias.replace(' ', '_'));
        }
        BIOME_ALIASES.put(canonical, set);
    }

    static {

        biomeAlias("ocean", "ocean");
        biomeAlias("deep_ocean", "deep ocean");
        biomeAlias("frozen_ocean", "frozenocean", "frozen ocean");
        biomeAlias("river", "river");
        biomeAlias("frozen_river", "frozenriver", "frozen river");
        biomeAlias("plains", "plains");
        biomeAlias("sunflower_plains", "sunflower plains");
        biomeAlias("desert", "desert");
        biomeAlias("desert_hills", "desert hills", "deserthills");
        biomeAlias("extreme_hills", "extreme hills", "extremehills", "windswept_hills", "windswept hills");
        biomeAlias("extreme_hills_edge", "extreme hills edge", "extremehillsedge", "meadow");
        biomeAlias("extreme_hills_with_trees", "extreme hills+", "extreme hills plus", "windswept_forest", "windswept gravelly hills");
        biomeAlias("forest", "forest");
        biomeAlias("flower_forest", "flower forest");
        biomeAlias("birch_forest", "birch forest");
        biomeAlias("birch_forest_hills", "birch forest hills");
        biomeAlias("roofed_forest", "roofed forest", "dark forest");
        biomeAlias("taiga", "taiga");
        biomeAlias("taiga_hills", "taiga hills");
        biomeAlias("cold_taiga", "cold taiga", "snowy taiga");
        biomeAlias("cold_taiga_hills", "cold taiga hills", "snowy taiga hills");
        biomeAlias("mega_taiga", "mega taiga", "old growth pine taiga");
        biomeAlias("mega_taiga_hills", "mega taiga hills", "old growth spruce taiga");
        biomeAlias("swampland", "swampland", "swamp");
        biomeAlias("ice_plains", "ice plains", "iceplains", "snowy plains", "snowy_plains");
        biomeAlias("ice_mountains", "ice mountains", "icemountains", "snowy slopes");
        biomeAlias("snowy_beach", "cold beach", "coldbeach", "snowy beach");
        biomeAlias("stone_beach", "stone beach", "stonebeach", "stony shore");
        biomeAlias("beach", "beach");
        biomeAlias("jungle", "jungle");
        biomeAlias("jungle_hills", "jungle hills");
        biomeAlias("jungle_edge", "jungle edge");
        biomeAlias("savanna", "savanna");
        biomeAlias("savanna_plateau", "savanna plateau");
        biomeAlias("mesa", "mesa", "badlands");
        biomeAlias("mesa_plateau", "mesa plateau", "badlands plateau");
        biomeAlias("mesa_plateau_forest", "mesa plateau f", "wooded badlands");
        biomeAlias("mushroom_island", "mushroom island", "mushroom fields");
        biomeAlias("mushroom_island_shore", "mushroom island shore", "mushroom field shore");

        biomeAlias("hell", "hell", "nether", "nether_wastes");
        biomeAlias("the_end", "the end", "sky");

        biomeAlias("jungle", "JungleHills", "JungleEdge");
    }

    private static Set<String> biomeCanonical(String rawName) {
        String cleaned = rawName.trim().toLowerCase(Locale.ROOT).replace("minecraft:", "");
        Set<String> out = new HashSet<>();
        for (Map.Entry<String, Set<String>> entry : BIOME_ALIASES.entrySet()) {
            for (String alias : entry.getValue()) {
                if (alias.toLowerCase(Locale.ROOT).equals(cleaned)) {
                    out.add(entry.getKey());
                    break;
                }
            }
        }
        return out;
    }

    public static RandomProperty biomes(Properties properties, int propertyNum) {
        String raw;
        try {
            raw = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "biomes", "biome");
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
        final boolean doPrint = raw.startsWith("print:");
        final String data = doPrint ? raw.substring(6) : raw;

        final boolean isRegex = data.startsWith("regex:") || data.startsWith("pattern:")
                || data.startsWith("iregex:") || data.startsWith("ipattern:");
        final RandomProperty.StringArrayOrRegex.StringMatcher regexMatcher = isRegex
                ? RandomProperty.StringArrayOrRegex.getMatcher(data)
                : null;
        final Set<String> canonicalTargets = new HashSet<>();
        if (!isRegex) {
            for (String token : data.trim().split("\\s+")) {
                canonicalTargets.addAll(biomeCanonical(token));
            }
            if (canonicalTargets.isEmpty()) {
                ETFUtils2.logWarn("biomes." + propertyNum + " matched no known biome names: " + data);
            }
        }

        return new RandomProperty(true) {
            @Override
            public String[] getPropertyIds() {
                return new String[] { "biomes", "biome" };
            }

            @Override
            protected boolean testEntityInternal() {
                Entity entity = RandomProperty.currentEntity;
                if (entity == null) {
                    return false;
                }
                World world = entity.worldObj;
                if (world == null) {
                    return false;
                }
                BiomeGenBase biome = world.getBiomeGenForCoords(entity.getPosition());
                if (biome == null) {
                    return false;
                }
                String name = biome.biomeName == null ? "" : biome.biomeName;
                if (doPrint) {
                    ETFUtils2.logMessage("[ETF print] biome value: " + name);
                }
                if (isRegex) {
                    return regexMatcher.matches(name.toLowerCase(Locale.ROOT));
                }
                Set<String> canonical = biomeCanonical(name);
                if (canonical.isEmpty()) {

                    for (String target : canonicalTargets) {
                        if (target.equalsIgnoreCase(name.replace(' ', '_'))) {
                            return true;
                        }
                    }
                    return false;
                }
                for (String entityBiome : canonical) {
                    if (canonicalTargets.contains(entityBiome)) {
                        return true;
                    }
                }
                return false;
            }
        };
    }

    public static RandomProperty blocks(Properties properties, int propertyNum) {
        String raw;
        try {
            raw = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "blocks", "block");
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
        final boolean doPrint = raw.startsWith("print:");
        final String data = (doPrint ? raw.substring(6) : raw).toLowerCase(Locale.ROOT);
        final Set<String> blockNames = new HashSet<>();
        final RandomProperty.StringArrayOrRegex.StringMatcher regexMatcher;
        if (data.startsWith("regex:") || data.startsWith("pattern:") || data.startsWith("iregex:")
                || data.startsWith("ipattern:")) {
            regexMatcher = RandomProperty.StringArrayOrRegex.getMatcher(data);
        } else {
            regexMatcher = null;
            for (String token : data.trim().split("\\s+")) {
                blockNames.add(token.replace("minecraft:", ""));
            }
        }

        return new RandomProperty(false) {
            @Override
            public String[] getPropertyIds() {
                return new String[] { "blocks", "block" };
            }

            @Override
            protected boolean testEntityInternal() {
                Entity entity = RandomProperty.currentEntity;
                if (entity == null || entity.worldObj == null) {
                    return false;
                }
                BlockPos pos = entity.getPosition();
                Block at = entity.worldObj.getBlockState(pos).getBlock();
                if (at == Blocks.air) {
                    at = entity.worldObj.getBlockState(pos.down()).getBlock();
                    if (at == Blocks.air) {

                        for (int i = 1; i < 16; i++) {
                            Block below = entity.worldObj.getBlockState(pos.down(i)).getBlock();
                            if (below != Blocks.air) {
                                at = below;
                                break;
                            }
                        }
                    }
                }
                String name = Block.blockRegistry.getNameForObject(at).getResourcePath();
                if (doPrint) {
                    ETFUtils2.logMessage("[ETF print] blocks value: " + name);
                }
                if (regexMatcher != null) {
                    return regexMatcher.matches(name);
                }
                return blockNames.contains(name);
            }
        };
    }

    public static RandomProperty colors(Properties properties, int propertyNum) {
        try {
            String data = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "colors", "collarColors");
            final boolean doPrint = data.startsWith("print:");
            final String list = (doPrint ? data.substring(6) : data).trim().toLowerCase(Locale.ROOT);
            final Set<String> colorNames = new HashSet<>();
            for (String token : list.split("\\s+")) {
                colorNames.add(token.replace("minecraft:", ""));
            }
            return new RandomProperty(false) {
                @Override
                public String[] getPropertyIds() {
                    return new String[] { "colors", "collarColors" };
                }

                @Override
                protected boolean testEntityInternal() {
                    Entity entity = RandomProperty.currentEntity;
                    String value = null;
                    if (entity instanceof EntitySheep) {
                        value = ((EntitySheep) entity).getFleeceColor().getName();
                    } else if (entity instanceof EntityWolf) {
                        value = ((EntityWolf) entity).getCollarColor().getName();
                    }
                    if (doPrint && value != null) {
                        ETFUtils2.logMessage("[ETF print] colors value: " + value);
                    }
                    return value != null && colorNames.contains(value);
                }
            };
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    public static RandomProperty health(Properties properties, int propertyNum) {
        try {
            final String data = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "health");
            final boolean isPercentage = data.contains("%");
            final String cleaned = isPercentage ? data.replace("%", "") : data;
            return new RandomProperty.NumberRange(cleaned, true) {
                @Override
                public String[] getPropertyIds() {
                    return new String[] { "health" };
                }

                @Override
                protected Float getRangeValueFromEntity() {
                    EntityLivingBase living = RandomProperty.currentLiving();
                    if (living == null) {
                        return null;
                    }
                    float health = living.getHealth();

                    return isPercentage ? MathHelper.ceiling_float_int(health / living.getMaxHealth() * 100)
                            : health;
                }
            };
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    public static RandomProperty heights(Properties properties, int propertyNum) {
        try {

            if (!properties.containsKey("heights." + propertyNum) && !properties.containsKey("height." + propertyNum)
                    && (properties.containsKey("minHeight." + propertyNum)
                            || properties.containsKey("maxHeight." + propertyNum))) {
                String min = properties.containsKey("minHeight." + propertyNum)
                        ? properties.getProperty("minHeight." + propertyNum).trim()
                        : "0";
                String max = properties.containsKey("maxHeight." + propertyNum)
                        ? properties.getProperty("maxHeight." + propertyNum).trim()
                        : "255";
                properties.setProperty("heights." + propertyNum, min + "-" + max);
            }
            final String data = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "heights", "height");
            return new RandomProperty.NumberRange(data, true) {
                @Override
                public String[] getPropertyIds() {
                    return new String[] { "heights", "height" };
                }

                @Override
                protected Float getRangeValueFromEntity() {
                    Entity entity = RandomProperty.currentEntity;
                    return entity == null ? null : (float) (int) entity.posY;
                }
            };
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    public static RandomProperty moonPhase(Properties properties, int propertyNum) {
        try {
            final String data = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "moonPhase");
            return new RandomProperty.NumberRange(data, true) {
                @Override
                public String[] getPropertyIds() {
                    return new String[] { "moonPhase" };
                }

                @Override
                protected Float getRangeValueFromEntity() {
                    Entity entity = RandomProperty.currentEntity;
                    if (entity == null || entity.worldObj == null) {
                        return null;
                    }
                    return (float) entity.worldObj.getMoonPhase();
                }
            };
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    public static RandomProperty name(Properties properties, int propertyNum) {
        String raw;
        try {
            raw = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "name", "names");
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
        final boolean doPrint = raw.startsWith("print:");
        final boolean isRegex = raw.startsWith("regex:") || raw.startsWith("pattern:")
                || raw.startsWith("iregex:") || raw.startsWith("ipattern:");
        final RandomProperty.StringArrayOrRegex.StringMatcher regexMatcher = isRegex
                ? RandomProperty.StringArrayOrRegex.getMatcher(raw)
                : null;
        final Set<String> names = new HashSet<>();
        if (!isRegex) {
            for (String name : RandomProperty.StringArrayOrRegex.splitByQuotes(raw)) {
                names.add(name.trim());
            }
        }

        return new RandomProperty(true) {
            @Override
            public String[] getPropertyIds() {
                return new String[] { "name", "names" };
            }

            @Override
            protected boolean testEntityInternal() {
                Entity entity = RandomProperty.currentEntity;
                if (entity == null) {
                    return false;
                }
                String value;
                if (entity instanceof EntityPlayer) {
                    value = entity.getName();
                } else {
                    value = entity.hasCustomName() ? entity.getCustomNameTag() : null;
                }
                if (doPrint) {
                    ETFUtils2.logMessage("[ETF print] name value: " + value);
                }
                if (value == null) {
                    return false;
                }
                if (isRegex) {
                    return regexMatcher.matches(value);
                }
                if (names.contains(value)) {
                    return true;
                }

                String plain = ETFUtils2.stripFormatting(value);
                return names.contains(plain);
            }
        };
    }

    public static RandomProperty nbt(Properties properties, int propertyNum) {
        try {
            return EtfProperties.nbtLike(properties, propertyNum, "nbt");
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    private static final String[] VILLAGER_PROFESSIONS = { "farmer", "librarian", "priest", "smith", "butcher" };

    public static RandomProperty professions(Properties properties, int propertyNum) {
        String raw;
        try {
            raw = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "professions", "profession");
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
        final boolean doPrint = raw.startsWith("print:");
        final String data = (doPrint ? raw.substring(6) : raw).toLowerCase(Locale.ROOT);
        final Set<String> professionNames = new HashSet<>();
        for (String token : data.trim().split("\\s+")) {

            String cleaned = token.replace("minecraft:", "");
            int colon = cleaned.indexOf(':');
            if (colon > 0) {
                cleaned = cleaned.substring(0, colon);
            }
            professionNames.add(cleaned);
        }

        return new RandomProperty(true) {
            @Override
            public String[] getPropertyIds() {
                return new String[] { "professions", "profession" };
            }

            @Override
            protected boolean testEntityInternal() {
                Entity entity = RandomProperty.currentEntity;
                if (!(entity instanceof EntityVillager)) {
                    return false;
                }
                int profession = ((EntityVillager) entity).getProfession();
                String name = profession >= 0 && profession < VILLAGER_PROFESSIONS.length
                        ? VILLAGER_PROFESSIONS[profession]
                        : "none";
                if (doPrint) {
                    ETFUtils2.logMessage("[ETF print] professions value: " + profession + " (" + name + ")");
                }
                if (professionNames.contains(name)) {
                    return true;
                }

                return professionNames.contains(String.valueOf(profession));
            }
        };
    }

    public static RandomProperty sizes(Properties properties, int propertyNum) {
        try {
            final Integer[] sizes = RandomProperty.readIntegerArray(properties, propertyNum, "sizes", "size");
            final Set<Integer> allowed = new HashSet<>(java.util.Arrays.asList(sizes));
            return new RandomProperty(true) {
                @Override
                public String[] getPropertyIds() {
                    return new String[] { "sizes", "size" };
                }

                @Override
                protected boolean testEntityInternal() {
                    Entity entity = RandomProperty.currentEntity;
                    if (entity instanceof EntitySlime) {
                        return allowed.contains(((EntitySlime) entity).getSlimeSize());
                    }
                    return false;
                }
            };
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    public static RandomProperty dayTime(Properties properties, int propertyNum) {
        try {
            final String data = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "dayTime");
            return new RandomProperty.NumberRange(data, true) {
                @Override
                public String[] getPropertyIds() {
                    return new String[] { "dayTime" };
                }

                @Override
                protected Float getRangeValueFromEntity() {
                    Entity entity = RandomProperty.currentEntity;
                    if (entity == null || entity.worldObj == null) {
                        return null;
                    }
                    return (float) (entity.worldObj.getWorldTime() % 24000L);
                }
            };
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    public static RandomProperty weather(Properties properties, int propertyNum) {
        try {
            final String data = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "weather");
            final Set<String> expected = new HashSet<>();
            for (String token : data.trim().toLowerCase(Locale.ROOT).split("\\s+")) {
                expected.add(token);
            }
            return new RandomProperty(true) {
                @Override
                public String[] getPropertyIds() {
                    return new String[] { "weather" };
                }

                @Override
                protected boolean testEntityInternal() {
                    Entity entity = RandomProperty.currentEntity;
                    if (entity == null || entity.worldObj == null) {
                        return false;
                    }
                    World world = entity.worldObj;
                    String value = world.isThundering() ? "thunder" : world.isRaining() ? "rain" : "clear";
                    return expected.contains(value);
                }
            };
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    static String itemName(ItemStack stack) {
        if (stack == null || stack.getItem() == null) {
            return null;
        }
        return net.minecraft.item.Item.itemRegistry.getNameForObject(stack.getItem()).getResourcePath();
    }

    static Minecraft mc() {
        return Minecraft.getMinecraft();
    }
}
