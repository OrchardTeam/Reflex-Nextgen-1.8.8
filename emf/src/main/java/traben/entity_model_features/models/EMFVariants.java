package traben.entity_model_features.models;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;

import traben.entity_model_features.models.animation.EMFState;
import traben.entity_model_features.models.animation.math.MethodRegistry;
import traben.entity_model_features.utils.EMFUtils;

public class EMFVariants {
    private static final class Rule {
        final int number;
        final Map<String, String> tests = new TreeMap<>();
        int[] models = { 1 };
        int[] weights;

        Rule(int number) {
            this.number = number;
        }
    }

    private final List<Rule> rules = new ArrayList<>();
    private final int count;

    public EMFVariants(String text, int count) {
        this.count = count;
        if (text == null) {
            return;
        }
        Map<Integer, Rule> made = new TreeMap<>();
        for (String line : text.split("\n")) {
            line = line.trim();
            int split = line.indexOf('=');
            int dot = line.indexOf('.');
            if (line.startsWith("#") || split < 0 || dot < 0 || dot > split) {
                continue;
            }
            try {
                String[] key = line.substring(0, split).trim().split("\\.");
                String value = line.substring(split + 1).trim();
                Rule rule = made.computeIfAbsent(Integer.parseInt(key[1]), Rule::new);
                switch (key[0]) {
                case "models":
                case "skins":
                case "textures":
                    rule.models = list(value);
                    break;
                case "weights":
                    rule.weights = list(value);
                    break;
                default:
                    rule.tests.put(key[0], value);
                }
            } catch (RuntimeException e) {
                EMFUtils.warn("Bad line " + line);
            }
        }
        rules.addAll(made.values());
    }

    private static int[] list(String text) {
        List<Integer> made = new ArrayList<>();
        for (String part : text.trim().split("[\\s,]+")) {
            int dash = part.indexOf('-', 1);
            int from = Integer.parseInt(dash < 0 ? part : part.substring(0, dash));
            int to = dash < 0 ? from : Integer.parseInt(part.substring(dash + 1));
            for (int i = from; i <= to; i++) {
                made.add(i);
            }
        }
        int[] all = new int[made.size()];
        for (int i = 0; i < all.length; i++) {
            all[i] = made.get(i);
        }
        return all;
    }

    public int pick(Entity on) {
        if (on == null) {
            return 1;
        }
        int seed = MethodRegistry.optifineIntHash(on.getUniqueID().hashCode()) & 0x7FFFFFFF;
        if (rules.isEmpty()) {
            return count > 1 ? seed % count + 1 : 1;
        }
        for (Rule rule : rules) {
            if (matches(rule, on)) {
                EMFState.rule = rule.number;
                return choose(rule, seed);
            }
        }
        return 1;
    }

    private static int choose(Rule rule, int seed) {
        if (rule.models.length == 0) {
            return 1;
        }
        int total = 0;
        for (int i = 0; i < rule.models.length; i++) {
            total += weight(rule, i);
        }
        int left = total == 0 ? 0 : seed % total;
        for (int i = 0; i < rule.models.length; i++) {
            left -= weight(rule, i);
            if (left < 0) {
                return rule.models[i];
            }
        }
        return rule.models[0];
    }

    private static int weight(Rule rule, int index) {
        return rule.weights == null || rule.weights.length == 0 ? 1 : rule.weights[Math.min(index, rule.weights.length - 1)];
    }

    private static boolean matches(Rule rule, Entity on) {
        for (Map.Entry<String, String> test : rule.tests.entrySet()) {
            try {
                if (!test(test.getKey(), test.getValue(), on)) {
                    return false;
                }
            } catch (RuntimeException e) {
                return false;
            }
        }
        return true;
    }

    private static boolean test(String key, String value, Entity on) {
        World world = Minecraft.getMinecraft().theWorld;
        EntityLivingBase living = on instanceof EntityLivingBase ? (EntityLivingBase) on : null;
        switch (key) {
        case "name":
            return on.hasCustomName() && named(value, on.getCustomNameTag());
        case "baby":
            return living != null && living.isChild() == value.equals("true");
        case "health":
            boolean percent = value.contains("%");
            return living != null && inside(value.replace("%", ""), percent ? living.getHealth() * 100 / living.getMaxHealth() : living.getHealth());
        case "heights":
            return inside(value, (float) on.posY);
        case "minHeight":
            return on.posY >= Float.parseFloat(value);
        case "maxHeight":
            return on.posY <= Float.parseFloat(value);
        case "biomes":
            return world != null && biome(value, world.getBiomeGenForCoords(new BlockPos(on.posX, on.posY, on.posZ)).biomeName);
        case "moonPhase":
            return world != null && inside(value, world.getMoonPhase());
        case "dayTime":
            return world != null && inside(value, world.getWorldTime() % 24000);
        case "weather":
            return world != null && has(value, world.isThundering() ? "thunder" : world.isRaining() ? "rain" : "clear");
        case "sizes":
            return on instanceof EntitySlime && inside(value, ((EntitySlime) on).getSlimeSize() - 1);
        case "professions":
            String[] jobs = { "farmer", "librarian", "cleric", "armorer", "butcher", "nitwit" };
            int job = on instanceof EntityVillager ? ((EntityVillager) on).getProfession() : -1;
            return job >= 0 && (has(value, String.valueOf(job)) || has(value, jobs[Math.min(job, 5)]));
        case "colors":
        case "collarColors":
            String color = on instanceof EntitySheep ? ((EntitySheep) on).getFleeceColor().getName()
                    : on instanceof EntityWolf ? ((EntityWolf) on).getCollarColor().getName() : "";
            return has(value, color);
        default:
            return false;
        }
    }

    private static boolean has(String list, String wanted) {
        for (String part : list.toLowerCase().split("[\\s,]+")) {
            if (part.equals(wanted.toLowerCase())) {
                return true;
            }
        }
        return false;
    }

    private static boolean biome(String list, String name) {
        boolean not = list.startsWith("!");
        String wanted = name.toLowerCase().replace(" ", "").replace("_", "");
        for (String part : (not ? list.substring(1) : list).toLowerCase().split("[\\s,]+")) {
            if (part.replace("minecraft:", "").replace("_", "").equals(wanted)) {
                return !not;
            }
        }
        return not;
    }

    private static boolean inside(String list, float value) {
        for (String part : list.trim().split("[\\s,]+")) {
            part = part.replace("(", "").replace(")", "");
            int dash = part.indexOf('-', 1);
            float from = Float.parseFloat(dash < 0 ? part : part.substring(0, dash));
            String end = dash < 0 ? part : part.substring(dash + 1);
            float to = end.isEmpty() ? Float.MAX_VALUE : Float.parseFloat(end);
            if (value >= from && value < to + 1) {
                return true;
            }
        }
        return false;
    }

    private static boolean named(String wanted, String name) {
        int split = wanted.indexOf(':');
        String kind = split < 0 ? "" : wanted.substring(0, split);
        String rest = wanted.substring(split + 1);
        switch (kind) {
        case "regex":
            return name.matches(rest);
        case "iregex":
            return name.toLowerCase().matches(rest.toLowerCase());
        case "pattern":
            return like(rest, 0, name, 0);
        case "ipattern":
            return like(rest.toLowerCase(), 0, name.toLowerCase(), 0);
        default:
            return wanted.equals(name);
        }
    }

    private static boolean like(String pattern, int p, String text, int t) {
        if (p == pattern.length()) {
            return t == text.length();
        }
        char c = pattern.charAt(p);
        if (c == '*') {
            for (int i = t; i <= text.length(); i++) {
                if (like(pattern, p + 1, text, i)) {
                    return true;
                }
            }
            return false;
        }
        return t < text.length() && (c == '?' || c == text.charAt(t)) && like(pattern, p + 1, text, t + 1);
    }
}
