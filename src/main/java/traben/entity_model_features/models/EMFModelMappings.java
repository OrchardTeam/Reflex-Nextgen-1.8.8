package traben.entity_model_features.models;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.model.*;

public class EMFModelMappings {
    public static final class Inner {
        public final String name;
        public final String parent;
        public final float[] pose;

        Inner(String name, String parent, float... pose) {
            this.name = name;
            this.parent = parent;
            this.pose = pose.length == 6 ? pose : new float[6];
        }
    }

    public final Map<String, ModelRenderer> parts = new LinkedHashMap<>();
    public final Map<String, ModelRenderer[]> drops = new HashMap<>();
    public final List<Inner> inner = new ArrayList<>();

    private EMFModelMappings put(String name, ModelRenderer part) {
        if (part != null) {
            parts.put(name, part);
        }
        return this;
    }

    private void put(String name, ModelRenderer[] all) {
        for (int i = 0; i < all.length; i++) {
            put(name + (i + 1), all[i]);
        }
    }

    private void inside(String name, String parent, float... pose) {
        inner.add(new Inner(name, parent, pose));
    }

    public static EMFModelMappings of(String name, ModelBase on) {
        EMFModelMappings map = new EMFModelMappings();
        map.fill(name, on);
        return map;
    }

    private void fill(String name, ModelBase on) {
        if (on instanceof ModelBiped) {
            ModelBiped m = (ModelBiped) on;
            put("head", m.bipedHead).put("headwear", m.bipedHeadwear).put("body", m.bipedBody).put("left_arm", m.bipedLeftArm)
                    .put("right_arm", m.bipedRightArm).put("left_leg", m.bipedLeftLeg).put("right_leg", m.bipedRightLeg);
            if (on instanceof ModelArmorStand) {
                ModelArmorStand stand = (ModelArmorStand) on;
                put("right", stand.standRightSide).put("left", stand.standLeftSide).put("waist", stand.standWaist).put("base", stand.standBase);
            }
            if (name.startsWith("zombi")) {
                inside("left_sleeve", "left_arm");
                inside("right_sleeve", "right_arm");
                inside("left_pants", "left_leg");
                inside("right_pants", "right_leg");
                inside("jacket", "body");
                inside("left_ear", "head", 4.5f, -6, 0, 0, 0, -0.5235988f);
                inside("right_ear", "head", -4.5f, -6, 0, 0, 0, 0.5235988f);
            }
        } else if (on instanceof ModelQuadruped) {
            ModelQuadruped m = (ModelQuadruped) on;
            put("head", m.head).put("body", m.body).put("leg1", m.leg1).put("leg2", m.leg2).put("leg3", m.leg3).put("leg4", m.leg4);
        } else if (on instanceof ModelCreeper) {
            ModelCreeper m = (ModelCreeper) on;
            put("head", m.head).put("armor", m.creeperArmor).put("body", m.body).put("leg1", m.leg1).put("leg2", m.leg2).put("leg3", m.leg3)
                    .put("leg4", m.leg4);
        } else if (on instanceof ModelVillager) {
            ModelVillager m = (ModelVillager) on;
            put("head", m.villagerHead).put("body", m.villagerBody).put("arms", m.villagerArms).put("right_leg", m.rightVillagerLeg)
                    .put("left_leg", m.leftVillagerLeg).put("nose", m.villagerNose);
            if (on instanceof ModelWitch) {
                put("headwear", ((ModelWitch) on).witchHat).put("mole", ((ModelWitch) on).field_82901_h);
            } else {
                inside("headwear", "head");
            }
            inside("headwear2", "head", 0, 0, 0, -1.5707964f, 0, 0);
            inside("bodywear", "body");
        } else if (on instanceof ModelChicken) {
            ModelChicken m = (ModelChicken) on;
            put("head", m.head).put("body", m.body).put("right_leg", m.rightLeg).put("left_leg", m.leftLeg).put("right_wing", m.rightWing)
                    .put("left_wing", m.leftWing).put("bill", m.bill).put("chin", m.chin);
        } else if (on instanceof ModelWolf) {
            ModelWolf m = (ModelWolf) on;
            put("head", m.wolfHeadMain).put("body", m.wolfBody).put("leg1", m.wolfLeg1).put("leg2", m.wolfLeg2).put("leg3", m.wolfLeg3)
                    .put("leg4", m.wolfLeg4).put("tail", m.wolfTail).put("mane", m.wolfMane);
        } else if (on instanceof ModelSpider) {
            ModelSpider m = (ModelSpider) on;
            put("head", m.spiderHead).put("neck", m.spiderNeck).put("body", m.spiderBody).put("leg1", m.spiderLeg1).put("leg2", m.spiderLeg2)
                    .put("leg3", m.spiderLeg3).put("leg4", m.spiderLeg4).put("leg5", m.spiderLeg5).put("leg6", m.spiderLeg6)
                    .put("leg7", m.spiderLeg7).put("leg8", m.spiderLeg8);
        } else if (on instanceof ModelOcelot) {
            ModelOcelot m = (ModelOcelot) on;
            put("head", m.ocelotHead).put("body", m.ocelotBody).put("tail", m.ocelotTail).put("tail2", m.ocelotTail2)
                    .put("back_left_leg", m.ocelotBackLeftLeg).put("back_right_leg", m.ocelotBackRightLeg)
                    .put("front_left_leg", m.ocelotFrontLeftLeg).put("front_right_leg", m.ocelotFrontRightLeg);
        } else if (on instanceof ModelRabbit) {
            ModelRabbit m = (ModelRabbit) on;
            put("left_foot", m.rabbitLeftFoot).put("right_foot", m.rabbitRightFoot).put("left_thigh", m.rabbitLeftThigh)
                    .put("right_thigh", m.rabbitRightThigh).put("body", m.rabbitBody).put("left_arm", m.rabbitLeftArm)
                    .put("right_arm", m.rabbitRightArm).put("head", m.rabbitHead).put("right_ear", m.rabbitRightEar)
                    .put("left_ear", m.rabbitLeftEar).put("tail", m.rabbitTail).put("nose", m.rabbitNose);
        } else if (on instanceof ModelIronGolem) {
            ModelIronGolem m = (ModelIronGolem) on;
            put("head", m.ironGolemHead).put("body", m.ironGolemBody).put("right_arm", m.ironGolemRightArm).put("left_arm", m.ironGolemLeftArm)
                    .put("left_leg", m.ironGolemLeftLeg).put("right_leg", m.ironGolemRightLeg);
        } else if (on instanceof ModelSnowMan) {
            ModelSnowMan m = (ModelSnowMan) on;
            put("body", m.body).put("body_bottom", m.bottomBody).put("head", m.head).put("right_hand", m.rightHand).put("left_hand", m.leftHand);
        } else if (on instanceof ModelBat) {
            ModelBat m = (ModelBat) on;
            put("head", m.batHead).put("body", m.batBody).put("right_wing", m.batRightWing).put("left_wing", m.batLeftWing)
                    .put("outer_right_wing", m.batOuterRightWing).put("outer_left_wing", m.batOuterLeftWing);
        } else if (on instanceof ModelBlaze) {
            put("head", ((ModelBlaze) on).blazeHead);
            put("stick", ((ModelBlaze) on).blazeSticks);
        } else if (on instanceof ModelGhast) {
            put("body", ((ModelGhast) on).body);
            put("tentacle", ((ModelGhast) on).tentacles);
        } else if (on instanceof ModelSquid) {
            put("body", ((ModelSquid) on).squidBody);
            put("tentacle", ((ModelSquid) on).squidTentacles);
        } else if (on instanceof ModelGuardian) {
            ModelGuardian m = (ModelGuardian) on;
            put("body", m.guardianBody).put("eye", m.guardianEye);
            put("spine", m.guardianSpines);
            put("tail", m.guardianTail);
        } else if (on instanceof ModelSlime) {
            ModelSlime m = (ModelSlime) on;
            put("body", m.slimeBodies).put("left_eye", m.slimeLeftEye).put("right_eye", m.slimeRightEye).put("mouth", m.slimeMouth);
        } else if (on instanceof ModelMagmaCube) {
            put("core", ((ModelMagmaCube) on).core);
            put("segment", ((ModelMagmaCube) on).segments);
        } else if (on instanceof ModelSilverfish) {
            put("body", ((ModelSilverfish) on).silverfishBodyParts);
            put("wing", ((ModelSilverfish) on).silverfishWings);
        } else if (on instanceof ModelEnderMite) {
            put("body", ((ModelEnderMite) on).field_178713_d);
        } else if (on instanceof ModelWither) {
            put("body", ((ModelWither) on).field_82905_a);
            put("head", ((ModelWither) on).field_82904_b);
        } else if (on instanceof ModelHorse) {
            horse(name, (ModelHorse) on);
        } else if (on instanceof ModelEnderCrystal) {
            ModelEnderCrystal m = (ModelEnderCrystal) on;
            put("cube", m.cube).put("glass", m.glass).put("outer_glass", m.glass).put("base", m.base);
        } else if (on instanceof ModelLeashKnot) {
            put("knot", ((ModelLeashKnot) on).field_110723_a);
        } else if (on instanceof ModelSkeletonHead) {
            put("head", ((ModelSkeletonHead) on).skeletonHead);
        } else if (on instanceof ModelBoat) {
            sides(((ModelBoat) on).boatSides);
        } else if (on instanceof ModelMinecart) {
            sides(((ModelMinecart) on).sideModels);
            put("dirt", ((ModelMinecart) on).sideModels[5]);
        } else if (on instanceof ModelChest) {
            put("lid", ((ModelChest) on).chestLid).put("base", ((ModelChest) on).chestBelow).put("knob", ((ModelChest) on).chestKnob);
        } else if (on instanceof ModelSign) {
            put("board", ((ModelSign) on).signBoard).put("stick", ((ModelSign) on).signStick);
        } else if (on instanceof ModelBanner) {
            put("slate", ((ModelBanner) on).bannerSlate).put("stand", ((ModelBanner) on).bannerStand).put("top", ((ModelBanner) on).bannerTop);
        } else if (on instanceof ModelBook) {
            ModelBook m = (ModelBook) on;
            put("cover_right", m.coverRight).put("cover_left", m.coverLeft).put("pages_right", m.pagesRight).put("pages_left", m.pagesLeft)
                    .put("flipping_page_right", m.flippingPageRight).put("flipping_page_left", m.flippingPageLeft).put("book_spine", m.bookSpine);
        }
    }

    private void sides(ModelRenderer[] all) {
        put("bottom", all[0]).put("back", all[1]).put("front", all[2]).put("right", all[3]).put("left", all[4]);
    }

    private void horse(String name, ModelHorse m) {
        boolean mule = name.equals("mule") || name.equals("donkey");
        put("head", m.head).put("neck", m.neck).put("mane", m.mane).put("body", m.body);
        put("mouth", m.field_178711_b).put("upper_mouth", m.field_178711_b).put("lower_mouth", m.field_178712_c);
        put("left_ear", mule ? m.muleLeftEar : m.horseLeftEar).put("right_ear", mule ? m.muleRightEar : m.horseRightEar);
        put("horse_left_ear", m.horseLeftEar).put("horse_right_ear", m.horseRightEar).put("mule_left_ear", m.muleLeftEar)
                .put("mule_right_ear", m.muleRightEar);
        put("horse_face_ropes", m.horseFaceRopes).put("tail", m.tailBase).put("tail_base", m.tailBase).put("tail_middle", m.tailMiddle)
                .put("tail_tip", m.tailTip);
        put("back_left_leg", m.backLeftLeg).put("back_left_shin", m.backLeftShin).put("back_left_hoof", m.backLeftHoof);
        put("back_right_leg", m.backRightLeg).put("back_right_shin", m.backRightShin).put("back_right_hoof", m.backRightHoof);
        put("front_left_leg", m.frontLeftLeg).put("front_left_shin", m.frontLeftShin).put("front_left_hoof", m.frontLeftHoof);
        put("front_right_leg", m.frontRightLeg).put("front_right_shin", m.frontRightShin).put("front_right_hoof", m.frontRightHoof);
        put("left_chest", m.muleLeftChest).put("right_chest", m.muleRightChest).put("mule_left_chest", m.muleLeftChest)
                .put("mule_right_chest", m.muleRightChest);
        put("saddle", m.horseSaddleBottom).put("horse_saddle_bottom", m.horseSaddleBottom).put("horse_saddle_front", m.horseSaddleFront)
                .put("horse_saddle_back", m.horseSaddleBack).put("horse_left_saddle_rope", m.horseLeftSaddleRope)
                .put("horse_left_saddle_metal", m.horseLeftSaddleMetal).put("horse_right_saddle_rope", m.horseRightSaddleRope)
                .put("horse_right_saddle_metal", m.horseRightSaddleMetal).put("horse_left_face_metal", m.horseLeftFaceMetal)
                .put("horse_right_face_metal", m.horseRightFaceMetal).put("horse_left_rein", m.horseLeftRein)
                .put("horse_right_rein", m.horseRightRein);
        single(m);
    }

    private void single(ModelHorse m) {
        drops.put("back_left_leg", new ModelRenderer[] { m.backLeftShin, m.backLeftHoof });
        drops.put("back_right_leg", new ModelRenderer[] { m.backRightShin, m.backRightHoof });
        drops.put("front_left_leg", new ModelRenderer[] { m.frontLeftShin, m.frontLeftHoof });
        drops.put("front_right_leg", new ModelRenderer[] { m.frontRightShin, m.frontRightHoof });
        drops.put("tail", new ModelRenderer[] { m.tailMiddle, m.tailTip });
        drops.put("mouth", new ModelRenderer[] { m.field_178712_c });
    }
}
