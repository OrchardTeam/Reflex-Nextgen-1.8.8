package traben.entity_texture_features.features.property_reading.properties;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.function.BiFunction;

public final class RandomProperties {

    private static final Map<String, BiFunction<Properties, Integer, RandomProperty>> REGISTERED = new LinkedHashMap<>();

    private static void register(BiFunction<Properties, Integer, RandomProperty> factory, String... ids) {
        for (String id : ids) {
            REGISTERED.put(id, factory);
        }
    }

    static {

        register(EtfProperties::angry, "angry", "isAngry", "is_angry", "aggressive", "is_aggressive");
        register(EtfProperties::creeperCharged, "creeperCharged", "creeper_charged");
        register(EtfProperties::distance, "distance", "distanceFromPlayer");
        register(EtfProperties::items, "items", "item");
        register(EtfProperties::jumpStrength, "jumpStrength", "jump_strength");
        register(EtfProperties::maxHealth, "maxHealth", "max_health");
        register(EtfProperties::maxSpeed, "speed", "maxSpeed", "speeds");
        register(EtfProperties::moving, "moving", "is_moving");
        register(EtfProperties::playerCreated, "playerCreated", "player_created");
        register(EtfProperties::dimension, "dimension", "dimensions");
        register(EtfProperties::light, "light");
        register(EtfProperties::variant, "variant", "variants");
        register(EtfProperties::teams, "teams", "team");
        register(EtfProperties::isTeammate, "isTeammate", "teammate");
        register(EtfProperties::isClientPlayer, "isClientPlayer", "clientPlayer");
        register(EtfProperties::blockAbove, "blockAbove", "block_above");
        register(EtfProperties::blockAboveSolid, "blockAboveSolid", "block_above_solid");
        register(EtfProperties::blockBelow, "blockBelow", "block_below");
        register(EtfProperties::blockBelowSolid, "blockBelowSolid", "block_below_solid");
        register(EtfProperties::temperature, "temperature");
        register((props, num) -> nbtOrNbtClient(props, num, "nbt"), "nbt");
        register((props, num) -> nbtOrNbtClient(props, num, "nbtClient"), "nbtClient");

        register(ExternalProperties::hour, "hour");
        register(ExternalProperties::minute, "minute");
        register(ExternalProperties::second, "second");
        register(ExternalProperties::monthDay, "monthDay", "month_day");
        register(ExternalProperties::month, "month");
        register(ExternalProperties::weekDay, "weekDay", "week_day");
        register(ExternalProperties::yearDay, "yearDay", "year_day");
        register(ExternalProperties::year, "year");
        register(ExternalProperties::language, "language", "lang");
        register(ExternalProperties::textureSuffix, "textureSuffix", "texture_suffix");
        register(ExternalProperties::textureRule, "textureRule", "texture_rule");
        register(ExternalProperties::minecraftVersion, "minecraftVersion", "minecraft_version");
        register(ExternalProperties::difficulty, "Difficulty", "difficulty");
        register(ExternalProperties::hardcore, "hardcore");
        register(ExternalProperties::clientGameMode, "clientGameMode", "client_game_mode");
        register(ExternalProperties::resourcePack, "resourcepack", "resourcepacks");

        register(OptifineProperties::baby, "baby");
        register(OptifineProperties::biomes, "biomes", "biome");
        register(OptifineProperties::blocks, "blocks", "block");
        register(OptifineProperties::colors, "colors", "collarColors");
        register(OptifineProperties::health, "health");

        register(OptifineProperties::heights, "heights", "height", "minHeight", "maxHeight");
        register(OptifineProperties::moonPhase, "moonPhase");
        register(OptifineProperties::name, "name", "names");
        register(OptifineProperties::professions, "professions", "profession");
        register(OptifineProperties::sizes, "sizes", "size");
        register(OptifineProperties::dayTime, "dayTime");
        register(OptifineProperties::weather, "weather");

        register((props, num) -> ExternalProperties.neverMatches("isSpawner", "is_spawner"), "isSpawner", "is_spawner");
        register((props, num) -> ExternalProperties.neverMatches("blockSpawned", "block_spawned"), "blockSpawned",
                "block_spawned");
        register((props, num) -> ExternalProperties.neverMatches("isCreative", "is_creative"), "isCreative",
                "is_creative");
        register((props, num) -> ExternalProperties.neverMatches("llamaInventory", "llama_inventory"),
                "llamaInventory", "llama_inventory");
        register((props, num) -> ExternalProperties.neverMatches("screamingGoat", "screaming_goat"), "screamingGoat",
                "screaming_goat");
        register((props, num) -> ExternalProperties.neverMatches("hiddenGene", "hidden_gene"), "hiddenGene",
                "hidden_gene");
        register((props, num) -> ExternalProperties.neverMatches("nbtVehicle", "nbt_vehicle"), "nbtVehicle",
                "nbt_vehicle");
        register((props, num) -> ExternalProperties.neverMatches("biomeTag", "biome_tag"), "biomeTag", "biome_tag");
        register((props, num) -> ExternalProperties.neverMatches("modLoaded", "mod_loaded"), "modLoaded", "mod_loaded");
    }

    private static RandomProperty nbtOrNbtClient(Properties properties, int propertyNum, String prefix) {
        try {
            return EtfProperties.nbtLike(properties, propertyNum, prefix);
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    public static RandomProperty[] getAllRegisteredRandomPropertiesOfIndex(Properties properties, int propertyNum) {
        List<RandomProperty> parsed = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (Map.Entry<String, BiFunction<Properties, Integer, RandomProperty>> entry : REGISTERED.entrySet()) {
            String key = entry.getKey();
            if (properties.containsKey(key + "." + propertyNum)) {
                RandomProperty property = entry.getValue().apply(properties, propertyNum);
                if (property != null && seen.add(property.getPropertyIds()[0])) {
                    parsed.add(property);
                }
            }
        }
        return parsed.toArray(new RandomProperty[0]);
    }

    public static Iterable<String> registeredKeys() {
        return REGISTERED.keySet();
    }

    private RandomProperties() {
    }
}
