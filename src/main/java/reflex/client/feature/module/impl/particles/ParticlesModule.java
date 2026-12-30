/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.particles;

import net.minecraft.client.particle.EntityFX;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.client.Minecraft;
import net.minecraft.util.EnumParticleTypes;
import reflex.client.feature.module.Module;
import reflex.client.feature.module.setting.SliderSetting;
import reflex.client.feature.module.setting.SwitchSetting;

public class ParticlesModule extends Module {
    private static ParticlesModule instance;

    private final SliderSetting crits = new SliderSetting("Crit amount", 2, 0, 10, "x");
    private final SliderSetting sharpness = new SliderSetting("Sharpness amount", 2, 0, 10, "x");
    private final SwitchSetting alwaysCrit = new SwitchSetting("Crits on every hit", false);
    private final SwitchSetting alwaysSharp = new SwitchSetting("Sharpness on every hit", false);
    private final SliderSetting amount = new SliderSetting("Other particles", 100, 0, 100, "%");
    private final SliderSetting big = new SliderSetting("Particle size", 100, 25, 300, "%");
    private final SwitchSetting blocks = new SwitchSetting("Block breaking", true);
    private final SwitchSetting potions = new SwitchSetting("Potions", true);
    private final SwitchSetting explosions = new SwitchSetting("Explosions", true);
    private final SwitchSetting smoke = new SwitchSetting("Smoke", true);
    private final SwitchSetting fire = new SwitchSetting("Fire and lava", true);
    private final SwitchSetting water = new SwitchSetting("Water and rain", true);
    private final SwitchSetting portals = new SwitchSetting("Portals and enchanting", true);
    private final SwitchSetting redstone = new SwitchSetting("Redstone", true);

    public ParticlesModule() {
        super("Particles");
        addSetting(crits);
        addSetting(sharpness);
        addSetting(alwaysCrit);
        addSetting(alwaysSharp);
        addSetting(amount);
        addSetting(big);
        addSetting(blocks);
        addSetting(potions);
        addSetting(explosions);
        addSetting(smoke);
        addSetting(fire);
        addSetting(water);
        addSetting(portals);
        addSetting(redstone);
        instance = this;
    }

    private static boolean on() {
        return instance != null && instance.enabled;
    }

    public static int times(EnumParticleTypes type) {
        if (!on()) {
            return 1;
        }
        return type == EnumParticleTypes.CRIT ? instance.crits.value
                : type == EnumParticleTypes.CRIT_MAGIC ? instance.sharpness.value : 1;
    }

    public static void attack(Entity entity) {
        if (!on() || !(entity instanceof EntityLivingBase)) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (instance.alwaysCrit.isOn()) {
            mc.effectRenderer.emitParticleAtEntity(entity, EnumParticleTypes.CRIT);
        }
        if (instance.alwaysSharp.isOn()) {
            mc.effectRenderer.emitParticleAtEntity(entity, EnumParticleTypes.CRIT_MAGIC);
        }
    }

    public static boolean blocks() {
        return !on() || instance.blocks.isOn() && instance.lucky();
    }

    private boolean lucky() {
        return amount.value >= 100 || Math.random() * 100 < amount.value;
    }

    public static boolean shows(int id) {
        if (!on()) {
            return true;
        }
        EnumParticleTypes type = EnumParticleTypes.getParticleFromId(id);
        if (type == null || type == EnumParticleTypes.CRIT || type == EnumParticleTypes.CRIT_MAGIC) {
            return true;
        }
        SwitchSetting setting = instance.setting(type);
        return (setting == null || setting.isOn()) && instance.lucky();
    }

    private SwitchSetting setting(EnumParticleTypes type) {
        switch (type) {
        case BLOCK_CRACK:
        case BLOCK_DUST:
            return blocks;
        case SPELL:
        case SPELL_INSTANT:
        case SPELL_MOB:
        case SPELL_MOB_AMBIENT:
        case SPELL_WITCH:
            return potions;
        case EXPLOSION_NORMAL:
        case EXPLOSION_LARGE:
        case EXPLOSION_HUGE:
            return explosions;
        case SMOKE_NORMAL:
        case SMOKE_LARGE:
        case CLOUD:
            return smoke;
        case FLAME:
        case LAVA:
        case DRIP_LAVA:
            return fire;
        case WATER_BUBBLE:
        case WATER_SPLASH:
        case WATER_WAKE:
        case WATER_DROP:
        case DRIP_WATER:
        case SUSPENDED:
            return water;
        case PORTAL:
        case ENCHANTMENT_TABLE:
            return portals;
        case REDSTONE:
            return redstone;
        default:
            return null;
        }
    }

    public static void size(EntityFX effect) {
        if (on() && instance.big.value != 100) {
            effect.multipleParticleScaleBy(instance.big.value / 100.0F);
        }
    }
}
