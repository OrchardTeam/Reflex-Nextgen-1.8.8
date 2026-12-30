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
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityBlaze;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityGuardian;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.passive.EntityOcelot;
import net.minecraft.entity.passive.EntityRabbit;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;

import traben.entity_texture_features.utils.ETFUtils2;

public final class EtfProperties {

    private EtfProperties() {
    }

    public static RandomProperty angry(Properties properties, int propertyNum) {
        try {
            final String data = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "angry", "isAngry",
                    "is_angry", "aggressive", "is_aggressive");
            return new RandomProperty.BooleanValue(data, true) {
                @Override
                public String[] getPropertyIds() {
                    return new String[] { "angry", "isAngry", "is_angry", "aggressive", "is_aggressive" };
                }

                @Override
                protected Boolean getValueFromEntity() {
                    Entity entity = RandomProperty.currentEntity;
                    if (entity instanceof EntityWolf) {
                        return ((EntityWolf) entity).isAngry();
                    }
                    if (entity instanceof EntityPigZombie) {
                        return ((EntityPigZombie) entity).isAngry();
                    }
                    if (entity instanceof EntityEnderman) {
                        return ((EntityEnderman) entity).isScreaming();
                    }
                    if (entity instanceof EntityGuardian) {
                        return ((EntityGuardian) entity).hasTargetedEntity();
                    }
                    if (entity instanceof EntityBlaze) {
                        return entity.isBurning();
                    }
                    return null;
                }
            };
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    public static RandomProperty creeperCharged(Properties properties, int propertyNum) {
        try {
            final String data = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "creeperCharged",
                    "creeper_charged");
            return new RandomProperty.BooleanValue(data, true) {
                @Override
                public String[] getPropertyIds() {
                    return new String[] { "creeperCharged", "creeper_charged" };
                }

                @Override
                protected Boolean getValueFromEntity() {
                    Entity entity = RandomProperty.currentEntity;
                    return entity instanceof EntityCreeper && ((EntityCreeper) entity).getPowered();
                }
            };
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    public static RandomProperty distance(Properties properties, int propertyNum) {
        try {
            final String data = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "distance",
                    "distanceFromPlayer");
            return new RandomProperty.NumberRange(data, true) {
                @Override
                public String[] getPropertyIds() {
                    return new String[] { "distance", "distanceFromPlayer" };
                }

                @Override
                protected Float getRangeValueFromEntity() {
                    Minecraft mc = Minecraft.getMinecraft();
                    if (mc.thePlayer == null) {
                        return null;
                    }
                    Entity entity = RandomProperty.currentEntity;
                    return entity == null ? null : entity.getDistanceToEntity(mc.thePlayer);
                }
            };
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    public static RandomProperty items(Properties properties, int propertyNum) {
        String raw;
        try {
            raw = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "items", "item");
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
        final boolean doPrint = raw.startsWith("print:");
        final String data = (doPrint ? raw.substring(6) : raw).trim().toLowerCase(Locale.ROOT);
        final boolean isRegex = data.startsWith("regex:") || data.startsWith("pattern:")
                || data.startsWith("iregex:") || data.startsWith("ipattern:");
        final RandomProperty.StringArrayOrRegex.StringMatcher regexMatcher = isRegex
                ? RandomProperty.StringArrayOrRegex.getMatcher(data)
                : null;
        final Set<String> itemNames = new HashSet<>();
        if (!isRegex) {
            for (String token : data.split("\\s+")) {
                itemNames.add(token.replace("minecraft:", ""));
            }
        }

        return new RandomProperty(true) {
            @Override
            public String[] getPropertyIds() {
                return new String[] { "items", "item" };
            }

            @Override
            protected boolean testEntityInternal() {
                EntityLivingBase living = RandomProperty.currentLiving();
                if (living == null) {
                    return false;
                }
                java.util.List<ItemStack> equipped = new java.util.ArrayList<>();
                equipped.add(living.getHeldItem());
                for (int i = 1; i <= 4; i++) {
                    equipped.add(living.getEquipmentInSlot(i));
                }

                if (!isRegex && itemNames.size() == 1) {
                    String only = itemNames.iterator().next();
                    if ("none".equals(only)) {
                        for (ItemStack stack : equipped) {
                            if (stack != null) {
                                return false;
                            }
                        }
                        return true;
                    }
                    if ("any".equals(only) || "holding".equals(only) || "wearing".equals(only)) {
                        boolean found = false;
                        if ("holding".equals(only)) {
                            found = living.getHeldItem() != null;
                        } else if ("wearing".equals(only)) {
                            for (int i = 1; i <= 4; i++) {
                                if (living.getEquipmentInSlot(i) != null) {
                                    found = true;
                                    break;
                                }
                            }
                        } else {
                            for (ItemStack stack : equipped) {
                                if (stack != null) {
                                    found = true;
                                    break;
                                }
                            }
                        }
                        return found;
                    }
                }

                for (ItemStack stack : equipped) {
                    String name = OptifineProperties.itemName(stack);
                    if (name == null) {
                        continue;
                    }
                    if (doPrint) {
                        ETFUtils2.logMessage("[ETF print] items value: " + name);
                    }
                    if (isRegex ? regexMatcher.matches(name) : itemNames.contains(name)) {
                        return true;
                    }
                }
                return false;
            }
        };
    }

    public static RandomProperty jumpStrength(Properties properties, int propertyNum) {
        try {
            final String data = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "jumpStrength",
                    "jump_strength");
            return new RandomProperty.NumberRange(data, true) {
                @Override
                public String[] getPropertyIds() {
                    return new String[] { "jumpStrength", "jump_strength" };
                }

                @Override
                protected Float getRangeValueFromEntity() {
                    Entity entity = RandomProperty.currentEntity;
                    if (entity instanceof EntityHorse) {
                        return (float) ((EntityHorse) entity).getHorseJumpStrength();
                    }
                    return null;
                }
            };
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    public static RandomProperty maxHealth(Properties properties, int propertyNum) {
        try {
            final String data = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "maxHealth",
                    "max_health");
            return new RandomProperty.NumberRange(data, true) {
                @Override
                public String[] getPropertyIds() {
                    return new String[] { "maxHealth", "max_health" };
                }

                @Override
                protected Float getRangeValueFromEntity() {
                    EntityLivingBase living = RandomProperty.currentLiving();
                    return living == null ? null : living.getMaxHealth();
                }
            };
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    public static RandomProperty moving(Properties properties, int propertyNum) {
        try {
            final String data = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "moving", "is_moving");
            return new RandomProperty.BooleanValue(data, true) {
                @Override
                public String[] getPropertyIds() {
                    return new String[] { "moving", "is_moving" };
                }

                @Override
                protected Boolean getValueFromEntity() {
                    Entity entity = RandomProperty.currentEntity;
                    if (entity == null) {
                        return null;
                    }
                    return (entity.motionX * entity.motionX + entity.motionZ * entity.motionZ) != 0;
                }
            };
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    public static RandomProperty maxSpeed(Properties properties, int propertyNum) {
        try {
            final String data = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "speed", "maxSpeed",
                    "speeds");
            return new RandomProperty.NumberRange(data, true) {
                @Override
                public String[] getPropertyIds() {
                    return new String[] { "speed", "maxSpeed", "speeds" };
                }

                @Override
                protected Float getRangeValueFromEntity() {
                    EntityLivingBase living = RandomProperty.currentLiving();
                    return living == null ? null : living.getAIMoveSpeed();
                }
            };
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    public static RandomProperty playerCreated(Properties properties, int propertyNum) {
        try {
            final String data = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "playerCreated",
                    "player_created");
            return new RandomProperty.BooleanValue(data, true) {
                @Override
                public String[] getPropertyIds() {
                    return new String[] { "playerCreated", "player_created" };
                }

                @Override
                protected Boolean getValueFromEntity() {
                    Entity entity = RandomProperty.currentEntity;
                    return entity instanceof EntityIronGolem && ((EntityIronGolem) entity).isPlayerCreated();
                }
            };
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    public static RandomProperty dimension(Properties properties, int propertyNum) {
        String raw;
        try {
            raw = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "dimension", "dimensions");
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
        final boolean doPrint = raw.startsWith("print:");
        final boolean isRegex = raw.startsWith("regex:") || raw.startsWith("pattern:")
                || raw.startsWith("iregex:") || raw.startsWith("ipattern:");
        final RandomProperty.StringArrayOrRegex.StringMatcher regexMatcher = isRegex
                ? RandomProperty.StringArrayOrRegex.getMatcher(raw)
                : null;
        final Set<String> dimensionNames = new HashSet<>();
        if (!isRegex) {
            for (String token : (doPrint ? raw.substring(6) : raw).trim().toLowerCase(Locale.ROOT).split("\\s+")) {
                dimensionNames.add(token.replace("minecraft:", ""));
            }
        }

        return new RandomProperty(true) {
            @Override
            public String[] getPropertyIds() {
                return new String[] { "dimension", "dimensions" };
            }

            @Override
            protected boolean testEntityInternal() {
                Entity entity = RandomProperty.currentEntity;
                if (entity == null || entity.worldObj == null) {
                    return false;
                }
                int id = entity.worldObj.provider.getDimensionId();
                String value;
                switch (id) {
                    case 0:
                        value = "overworld";
                        break;
                    case -1:
                        value = "the_nether";
                        break;
                    case 1:
                        value = "the_end";
                        break;
                    default:
                        value = String.valueOf(id);
                }
                if (doPrint) {
                    ETFUtils2.logMessage("[ETF print] dimension value: " + value);
                }
                return isRegex ? regexMatcher.matches(value) : dimensionNames.contains(value);
            }
        };
    }

    public static RandomProperty light(Properties properties, int propertyNum) {
        try {
            final Integer[] values = RandomProperty.readIntegerArray(properties, propertyNum, "light");
            final Set<Integer> allowed = new HashSet<>(java.util.Arrays.asList(values));

            return new RandomProperty(true) {
                @Override
                public String[] getPropertyIds() {
                    return new String[] { "light" };
                }

                @Override
                protected boolean testEntityInternal() {
                    Entity entity = RandomProperty.currentEntity;
                    if (entity == null || entity.worldObj == null) {
                        return false;
                    }
                    int light = entity.worldObj.getLightFor(EnumSkyBlock.BLOCK, entity.getPosition());
                    return allowed.contains(light);
                }
            };
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    private static final String[] CAT_TYPES = { "ocelot", "black_cat", "red_tabby", "siamese" };
    private static final String[] RABBIT_TYPES = { "white", "white_spotted", "black", "brown", "gold", "salt_and_pepper" };
    private static final String[] HORSE_TYPES = { "horse", "donkey", "mule", "zombie_horse", "skeleton_horse" };

    public static RandomProperty variant(Properties properties, int propertyNum) {
        String raw;
        try {
            raw = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "variant", "variants");
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
        final boolean doPrint = raw.startsWith("print:");
        final boolean isRegex = raw.startsWith("regex:") || raw.startsWith("pattern:")
                || raw.startsWith("iregex:") || raw.startsWith("ipattern:");
        final RandomProperty.StringArrayOrRegex.StringMatcher regexMatcher = isRegex
                ? RandomProperty.StringArrayOrRegex.getMatcher(raw)
                : null;
        final Set<String> variantNames = new HashSet<>();
        if (!isRegex) {
            for (String token : (doPrint ? raw.substring(6) : raw).trim().toLowerCase(Locale.ROOT).split("\\s+")) {
                variantNames.add(token.replace("minecraft:", ""));
            }
        }

        return new RandomProperty(true) {
            @Override
            public String[] getPropertyIds() {
                return new String[] { "variant", "variants" };
            }

            @Override
            protected boolean testEntityInternal() {
                Entity entity = RandomProperty.currentEntity;
                String value = null;
                if (entity instanceof EntityOcelot) {
                    int type = ((EntityOcelot) entity).getTameSkin();
                    value = type >= 0 && type < CAT_TYPES.length ? CAT_TYPES[type] : null;
                } else if (entity instanceof EntityRabbit) {
                    int type = ((EntityRabbit) entity).getRabbitType();
                    if (type == 99) {
                        value = "the_killer_bunny";
                    } else if (type >= 0 && type < RABBIT_TYPES.length) {
                        value = RABBIT_TYPES[type];
                    }
                } else if (entity instanceof EntityHorse) {
                    int type = ((EntityHorse) entity).getHorseType();
                    value = type >= 0 && type < HORSE_TYPES.length ? HORSE_TYPES[type] : null;
                } else if (entity instanceof EntitySkeleton) {
                    value = ((EntitySkeleton) entity).getSkeletonType() == 1 ? "wither_skeleton" : "skeleton";
                } else if (entity instanceof EntityGuardian) {
                    value = ((EntityGuardian) entity).isElder() ? "elder_guardian" : "guardian";
                }
                if (doPrint && value != null) {
                    ETFUtils2.logMessage("[ETF print] variant value: " + value);
                }
                if (value == null) {
                    return false;
                }
                return isRegex ? regexMatcher.matches(value) : variantNames.contains(value);
            }
        };
    }

    public static RandomProperty teams(Properties properties, int propertyNum) {
        String raw;
        try {
            raw = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "teams", "team");
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
        final boolean isRegex = raw.startsWith("regex:") || raw.startsWith("pattern:")
                || raw.startsWith("iregex:") || raw.startsWith("ipattern:");
        final RandomProperty.StringArrayOrRegex.StringMatcher regexMatcher = isRegex
                ? RandomProperty.StringArrayOrRegex.getMatcher(raw)
                : null;
        final Set<String> teamNames = new HashSet<>();
        if (!isRegex) {
            for (String token : raw.trim().split("\\s+")) {
                teamNames.add(token);
            }
        }

        return new RandomProperty(true) {
            @Override
            public String[] getPropertyIds() {
                return new String[] { "teams", "team" };
            }

            @Override
            protected boolean testEntityInternal() {
                Entity entity = RandomProperty.currentEntity;
                if (entity == null) {
                    return false;
                }
                net.minecraft.scoreboard.Team team = entity instanceof net.minecraft.entity.EntityLivingBase
                        ? ((net.minecraft.entity.EntityLivingBase) entity).getTeam()
                        : null;
                if (team == null) {
                    return false;
                }
                String name = team.getRegisteredName();
                return isRegex ? regexMatcher.matches(name) : teamNames.contains(name);
            }
        };
    }

    public static RandomProperty isTeammate(Properties properties, int propertyNum) {
        try {
            final String data = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "isTeammate",
                    "teammate");
            return new RandomProperty.BooleanValue(data, true) {
                @Override
                public String[] getPropertyIds() {
                    return new String[] { "isTeammate", "teammate" };
                }

                @Override
                protected Boolean getValueFromEntity() {
                    Minecraft mc = Minecraft.getMinecraft();
                    EntityLivingBase living = RandomProperty.currentLiving();
                    return living != null && mc.thePlayer != null && living.isOnSameTeam(mc.thePlayer);
                }
            };
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    public static RandomProperty isClientPlayer(Properties properties, int propertyNum) {
        try {
            final String data = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "isClientPlayer",
                    "clientPlayer");
            return new RandomProperty.BooleanValue(data, true) {
                @Override
                public String[] getPropertyIds() {
                    return new String[] { "isClientPlayer", "clientPlayer" };
                }

                @Override
                protected Boolean getValueFromEntity() {
                    return RandomProperty.currentEntity instanceof EntityPlayer
                            && RandomProperty.currentEntity == Minecraft.getMinecraft().thePlayer;
                }
            };
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    private static RandomProperty blockAt(Properties properties, int propertyNum, String[] keys, boolean above,
            boolean solidOnly) {
        String raw;
        try {
            raw = RandomProperty.readPropertiesOrThrow(properties, propertyNum, keys);
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
        final boolean isRegex = raw.startsWith("regex:") || raw.startsWith("pattern:")
                || raw.startsWith("iregex:") || raw.startsWith("ipattern:");
        final RandomProperty.StringArrayOrRegex.StringMatcher regexMatcher = isRegex
                ? RandomProperty.StringArrayOrRegex.getMatcher(raw)
                : null;
        final Set<String> blockNames = new HashSet<>();
        if (!isRegex) {
            for (String token : (raw.startsWith("print:") ? raw.substring(6) : raw).trim().toLowerCase(Locale.ROOT)
                    .split("\\s+")) {
                blockNames.add(token.replace("minecraft:", ""));
            }
        }

        return new RandomProperty(true) {
            @Override
            public String[] getPropertyIds() {
                return keys;
            }

            @Override
            protected boolean testEntityInternal() {
                Entity entity = RandomProperty.currentEntity;
                if (entity == null || entity.worldObj == null) {
                    return false;
                }
                BlockPos pos = above ? entity.getPosition().up() : entity.getPosition().down();
                Block block = entity.worldObj.getBlockState(pos).getBlock();
                if (solidOnly) {
                    return block != Blocks.air && block.isOpaqueCube();
                }
                String name = Block.blockRegistry.getNameForObject(block).getResourcePath();
                return isRegex ? regexMatcher.matches(name) : blockNames.contains(name);
            }
        };
    }

    public static RandomProperty blockAbove(Properties properties, int propertyNum) {
        return blockAt(properties, propertyNum, new String[] { "blockAbove", "block_above" }, true, false);
    }

    public static RandomProperty blockAboveSolid(Properties properties, int propertyNum) {
        return blockAt(properties, propertyNum, new String[] { "blockAboveSolid", "block_above_solid" }, true, true);
    }

    public static RandomProperty blockBelow(Properties properties, int propertyNum) {
        return blockAt(properties, propertyNum, new String[] { "blockBelow", "block_below" }, false, false);
    }

    public static RandomProperty blockBelowSolid(Properties properties, int propertyNum) {
        return blockAt(properties, propertyNum, new String[] { "blockBelowSolid", "block_below_solid" }, false, true);
    }

    public static RandomProperty temperature(Properties properties, int propertyNum) {
        try {
            final String data = RandomProperty.readPropertiesOrThrow(properties, propertyNum, "temperature");
            return new RandomProperty.NumberRange(data, true) {
                @Override
                public String[] getPropertyIds() {
                    return new String[] { "temperature" };
                }

                @Override
                protected Float getRangeValueFromEntity() {
                    Entity entity = RandomProperty.currentEntity;
                    if (entity == null || entity.worldObj == null) {
                        return null;
                    }
                    BlockPos pos = entity.getPosition();
                    return entity.worldObj.getBiomeGenForCoords(pos).getFloatTemperature(pos);
                }
            };
        } catch (RandomProperty.RandomPropertyException e) {
            return null;
        }
    }

    public static RandomProperty nbtLike(Properties properties, int propertyNum, String prefix)
            throws RandomProperty.RandomPropertyException {
        return new RandomProperty.NbtLike(properties, propertyNum, prefix, true) {
            @Override
            public String[] getPropertyIds() {
                return prefix.equals("nbtClient") ? new String[] { "nbtClient" } : new String[] { "nbt" };
            }

            @Override
            protected Map<String, String> getEntityNbt() {
                return observableNbt(RandomProperty.currentEntity);
            }
        };
    }

    public static Map<String, String> observableNbt(Entity entity) {
        if (entity == null) {
            return null;
        }
        Map<String, String> nbt = new HashMap<>();
        if (entity.hasCustomName()) {
            nbt.put("CustomName", ETFUtils2.stripFormatting(entity.getCustomNameTag()));
        }
        EntityLivingBase living = entity instanceof EntityLivingBase ? (EntityLivingBase) entity : null;
        if (living != null) {
            nbt.put("Health", String.valueOf((float) living.getHealth()));
        }
        if (entity instanceof EntityOcelot) {
            EntityOcelot ocelot = (EntityOcelot) entity;
            nbt.put("CatType", String.valueOf(ocelot.getTameSkin()));
            nbt.put("Sitting", String.valueOf(ocelot.isSitting()));
            nbt.put("Tame", String.valueOf(ocelot.isTamed()));
        }
        if (entity instanceof EntityWolf) {
            EntityWolf wolf = (EntityWolf) entity;
            nbt.put("Angry", String.valueOf(wolf.isAngry()));
            nbt.put("Sitting", String.valueOf(wolf.isSitting()));
            nbt.put("Tame", String.valueOf(wolf.isTamed()));
            nbt.put("CollarColor", String.valueOf(wolf.getCollarColor().getDyeDamage()));
        }
        if (entity instanceof EntitySheep) {
            EntitySheep sheep = (EntitySheep) entity;
            nbt.put("Color", String.valueOf(sheep.getFleeceColor().getDyeDamage()));
            nbt.put("Sheared", String.valueOf(sheep.getSheared()));
        }
        if (entity instanceof net.minecraft.entity.monster.EntitySlime) {
            nbt.put("Size", String.valueOf(((net.minecraft.entity.monster.EntitySlime) entity).getSlimeSize() - 1));
        }
        if (entity instanceof EntityVillager) {
            nbt.put("Profession", String.valueOf(((EntityVillager) entity).getProfession()));
        }
        if (entity instanceof EntityHorse) {
            EntityHorse horse = (EntityHorse) entity;
            nbt.put("Type", String.valueOf(horse.getHorseType()));
            nbt.put("Variant", String.valueOf(horse.getHorseVariant()));
            nbt.put("Tame", String.valueOf(horse.isTame()));
        }
        if (entity instanceof EntityCreeper) {
            nbt.put("Powered", String.valueOf(((EntityCreeper) entity).getPowered()));
        }
        if (entity instanceof EntityGuardian) {
            nbt.put("Elder", String.valueOf(((EntityGuardian) entity).isElder()));
        }
        if (entity instanceof EntityRabbit) {
            nbt.put("RabbitType", String.valueOf(((EntityRabbit) entity).getRabbitType()));
        }
        if (entity instanceof net.minecraft.entity.passive.EntityPig) {
            nbt.put("Saddle", String.valueOf(((net.minecraft.entity.passive.EntityPig) entity).getSaddled()));
        }
        if (entity instanceof net.minecraft.entity.monster.EntityZombie) {
            nbt.put("IsVillager", String.valueOf(((net.minecraft.entity.monster.EntityZombie) entity).isVillager()));
        }
        if (entity instanceof EntityIronGolem) {
            nbt.put("PlayerCreated", String.valueOf(((EntityIronGolem) entity).isPlayerCreated()));
        }
        return nbt;
    }

    static World currentWorld() {
        Entity entity = RandomProperty.currentEntity;
        return entity == null ? null : entity.worldObj;
    }
}
