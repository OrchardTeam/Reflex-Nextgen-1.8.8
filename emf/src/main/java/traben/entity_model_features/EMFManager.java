package traben.entity_model_features;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.client.resources.ResourcePackRepository;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.monster.*;
import net.minecraft.entity.passive.*;
import net.minecraft.entity.boss.EntityWither;
import net.minecraft.util.ResourceLocation;

import traben.entity_model_features.models.EMFVariants;
import traben.entity_model_features.models.animation.EMFState;
import traben.entity_model_features.models.jem_objects.EMFJemData;
import traben.entity_model_features.models.parts.EMFModelPartRoot;
import traben.entity_model_features.utils.EMFUtils;

public class EMFManager implements IResourceManagerReloadListener {
    private static final class Found {
        final List<EMFJemData> jems = new ArrayList<>();
        final List<Integer> numbers = new ArrayList<>();
        EMFVariants variants;

        EMFJemData pick(Entity on) {
            int at = numbers.indexOf(variants.pick(on));
            return jems.get(Math.max(0, at));
        }
    }

    public static final class Models {
        final int age = generation;
        final Map<EMFJemData, EMFModelPartRoot> made = new HashMap<>();
        EMFModelPartRoot now;
    }

    public static boolean enabled = true;

    private static final Map<String, Found> files = new HashMap<>();
    private static int generation;
    private static Boolean packs;
    private static ModelBase source;

    @Override
    public void onResourceManagerReload(IResourceManager manager) {
        files.clear();
        packs = null;
        source = null;
        generation++;
    }

    private static boolean on() {
        if (packs == null) {
            ResourcePackRepository all = Minecraft.getMinecraft().getResourcePackRepository();
            packs = all != null && (!all.getRepositoryEntries().isEmpty() || all.getResourcePackInstance() != null);
        }
        return enabled && packs;
    }

    private static Found load(String name) {
        for (String folder : new String[] { "optifine/cem/", "optifine/cem/" + name + "/", "emf/cem/", "emf/cem/" + name + "/" }) {
            Found made = new Found();
            int most = 1;
            for (int i = 1; i <= most + 10; i++) {
                ResourceLocation place = new ResourceLocation(folder + name + (i == 1 ? "" : i) + ".jem");
                String text = EMFUtils.read(place);
                if (text == null) {
                    if (i == 1) {
                        break;
                    }
                    continue;
                }
                try {
                    made.jems.add(new EMFJemData(place, text));
                    made.numbers.add(i);
                    most = i;
                } catch (RuntimeException e) {
                    EMFUtils.warn("Bad model " + place + ": " + e.getMessage());
                    if (i == 1) {
                        break;
                    }
                }
            }
            if (!made.jems.isEmpty()) {
                made.variants = new EMFVariants(EMFUtils.read(new ResourceLocation(folder + name + ".properties")), most);
                return made;
            }
        }
        return null;
    }

    private static Found find(String... names) {
        for (String name : names) {
            if (name.isEmpty()) {
                continue;
            }
            if (!files.containsKey(name)) {
                files.put(name, load(name));
            }
            Found found = files.get(name);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private static void clear(ModelBase model) {
        if (model.emf != null && model.emf.now != null) {
            model.emf.now.detach();
            model.emf.now = null;
        }
    }

    private static void use(ModelBase model, Entity on, boolean main, String... names) {
        if (model.emf != null && model.emf.age != generation) {
            clear(model);
            for (EMFModelPartRoot root : model.emf.made.values()) {
                root.delete();
            }
            model.emf = null;
        }
        Found found = on() ? find(names) : null;
        if (found == null) {
            clear(model);
            return;
        }
        if (model.emf == null) {
            model.emf = new Models();
        }
        EMFJemData jem = found.pick(on);
        EMFModelPartRoot root = model.emf.made.get(jem);
        if (root == null) {
            clear(model);
            root = new EMFModelPartRoot(model, names[0], jem, main);
            model.emf.made.put(jem, root);
        }
        if (model.emf.now != root) {
            clear(model);
            model.emf.now = root;
            root.attach();
        }
        root.restart();
    }

    public static void select(ModelBase model, Entity on, float partialTicks, float shadowSize, float shadowOpacity) {
        source = null;
        if (!on()) {
            clear(model);
            return;
        }
        EMFState.entity(on, partialTicks);
        EMFState.shadow(on, shadowSize, shadowOpacity);
        String[] names = names(on);
        if (names == null) {
            clear(model);
            return;
        }
        use(model, on, true, names);
        source = model;
    }

    public static void layer(ModelBase model, Entity on, String name) {
        use(model, on, false, name);
    }

    public static void object(ModelBase model, Entity on, float partialTicks, boolean cracks, String... names) {
        if (!on()) {
            clear(model);
            return;
        }
        if (on != null || !EMFState.layer) {
            EMFState.entity(on, partialTicks);
        }
        use(model, on, true, names);
        if (model.emf != null && model.emf.now != null) {
            model.emf.now.object = true;
            model.emf.now.cracks = cracks;
        }
    }

    public static void again(ModelBase model) {
        if (model.emf != null && model.emf.now != null) {
            model.emf.now.again();
        }
    }

    public static void follow(ModelBiped armor) {
        if (source == null || source == armor || !EMFState.layer || source.emf == null || source.emf.now == null || !(source instanceof ModelBiped)
                || armor.emf != null && armor.emf.now != null) {
            return;
        }
        ModelBiped from = (ModelBiped) source;
        ModelBase.copyModelAngles(from.bipedHead, armor.bipedHead);
        ModelBase.copyModelAngles(from.bipedHeadwear, armor.bipedHeadwear);
        ModelBase.copyModelAngles(from.bipedBody, armor.bipedBody);
        ModelBase.copyModelAngles(from.bipedRightArm, armor.bipedRightArm);
        ModelBase.copyModelAngles(from.bipedLeftArm, armor.bipedLeftArm);
        ModelBase.copyModelAngles(from.bipedRightLeg, armor.bipedRightLeg);
        ModelBase.copyModelAngles(from.bipedLeftLeg, armor.bipedLeftLeg);
    }

    private static String[] names(Entity on) {
        if (on instanceof EntityZombie) {
            if (on instanceof EntityPigZombie) {
                return new String[] { "zombified_piglin", "zombie_pigman" };
            }
            return new String[] { ((EntityZombie) on).isVillager() ? "zombie_villager" : "zombie" };
        }
        if (on instanceof EntitySkeleton) {
            return new String[] { ((EntitySkeleton) on).getSkeletonType() == 1 ? "wither_skeleton" : "skeleton" };
        }
        if (on instanceof EntityHorse) {
            String[] kinds = { "horse", "donkey", "mule", "zombie_horse", "skeleton_horse" };
            return new String[] { kinds[Math.max(0, Math.min(4, ((EntityHorse) on).getHorseType()))] };
        }
        if (on instanceof EntityGuardian) {
            return new String[] { ((EntityGuardian) on).isElder() ? "elder_guardian" : "guardian" };
        }
        if (on instanceof EntityOcelot) {
            return ((EntityOcelot) on).isTamed() ? new String[] { "cat", "ocelot" } : new String[] { "ocelot" };
        }
        String name = on instanceof EntityCreeper ? "creeper" : on instanceof EntityEnderman ? "enderman" : on instanceof EntityWitch ? "witch"
                : on instanceof EntityCaveSpider ? "cave_spider" : on instanceof EntitySpider ? "spider" : on instanceof EntityBlaze ? "blaze"
                : on instanceof EntityMagmaCube ? "magma_cube" : on instanceof EntitySlime ? "slime" : on instanceof EntityGhast ? "ghast"
                : on instanceof EntityGiantZombie ? "giant" : on instanceof EntitySilverfish ? "silverfish" : on instanceof EntityEndermite ? "endermite"
                : on instanceof EntityIronGolem ? "iron_golem" : on instanceof EntitySnowman ? "snow_golem" : on instanceof EntityMooshroom ? "mooshroom"
                : on instanceof EntityCow ? "cow" : on instanceof EntityPig ? "pig" : on instanceof EntitySheep ? "sheep" : on instanceof EntityChicken ? "chicken"
                : on instanceof EntityWolf ? "wolf" : on instanceof EntityRabbit ? "rabbit" : on instanceof EntityVillager ? "villager"
                : on instanceof EntityBat ? "bat" : on instanceof EntitySquid ? "squid" : on instanceof EntityWither ? "wither"
                : on instanceof EntityArmorStand ? "armor_stand" : null;
        return name == null ? null : new String[] { name };
    }
}
