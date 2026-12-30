package traben.entity_model_features.models.animation;

import java.util.HashMap;
import java.util.Map;

import net.lax1dude.eaglercraft.v1_8.EagRuntime;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;

public class EMFState {
    public static final int SHADOW_SIZE = 0;
    public static final int SHADOW_OPACITY = 1;
    public static final int SHADOW_X = 2;
    public static final int SHADOW_Z = 3;
    public static final int LEASH_X = 4;
    public static final int LEASH_Y = 5;
    public static final int LEASH_Z = 6;

    public static final float[] render = new float[7];
    public static Entity entity;
    public static EntityLivingBase living;
    public static boolean layer;
    public static float limbSwing;
    public static float limbSpeed;
    public static float headYaw;
    public static float headPitch;
    public static float partial;
    public static float frameTime;
    public static int rule;
    public static int frame;

    private static final Map<String, Integer> slots = new HashMap<>();
    private static float[] globals = new float[16];
    private static float[] spare = new float[64];
    private static Entity drawn;
    private static float passed;
    private static long last;

    public static void frame() {
        long now = EagRuntime.nanoTime();
        passed = last == 0 || Minecraft.getMinecraft().isGamePaused() ? 0 : Math.min(1, (now - last) / 1.0E9f);
        last = now;
        frame = (frame + 1) % 27720;
    }

    public static void entity(Entity next, float partialTicks) {
        entity = next;
        living = next instanceof EntityLivingBase ? (EntityLivingBase) next : null;
        partial = partialTicks;
        limbSwing = 0;
        limbSpeed = 0;
        headYaw = 0;
        headPitch = 0;
        rule = 0;
        layer = false;
        frameTime = passed;
        if (next != null) {
            if (next.emfFrame == frame) {
                frameTime = 0;
            }
            next.emfFrame = frame;
        }
    }

    public static void shadow(Entity on, float size, float opacity) {
        drawn = on;
        render[SHADOW_SIZE] = size;
        render[SHADOW_OPACITY] = opacity;
        for (int i = SHADOW_X; i < render.length; i++) {
            render[i] = 0;
        }
    }

    public static float shadow(Entity on, int slot, float normal) {
        return drawn == on ? render[slot] : normal;
    }

    public static void limbs(float swing, float speed, float yaw, float pitch) {
        limbSwing = swing;
        limbSpeed = speed;
        headYaw = yaw;
        headPitch = pitch;
    }

    public static int slot(String name) {
        Integer slot = slots.get(name);
        if (slot == null) {
            slot = slots.size();
            slots.put(name, slot);
        }
        return slot;
    }

    public static int render(String name) {
        switch (name) {
        case "shadow_size":
            return SHADOW_SIZE;
        case "shadow_opacity":
            return SHADOW_OPACITY;
        case "shadow_offset_x":
            return SHADOW_X;
        case "shadow_offset_z":
            return SHADOW_Z;
        case "leash_offset_x":
            return LEASH_X;
        case "leash_offset_y":
            return LEASH_Y;
        case "leash_offset_z":
            return LEASH_Z;
        default:
            return -1;
        }
    }

    public static float get(int slot) {
        float[] from = entity == null ? spare : entity.emfVars;
        return from == null || slot >= from.length ? 0 : from[slot];
    }

    public static void set(int slot, float value) {
        float[] to = entity == null ? spare : entity.emfVars;
        if (to == null || slot >= to.length) {
            float[] more = new float[Math.max(slot + 1, slots.size())];
            if (to != null) {
                System.arraycopy(to, 0, more, 0, to.length);
            }
            to = more;
            if (entity == null) {
                spare = to;
            } else {
                entity.emfVars = to;
            }
        }
        to[slot] = value;
    }

    public static float global(int slot) {
        return slot < globals.length ? globals[slot] : 0;
    }

    public static void global(int slot, float value) {
        if (slot >= globals.length) {
            float[] more = new float[Math.max(slot + 1, slots.size())];
            System.arraycopy(globals, 0, more, 0, globals.length);
            globals = more;
        }
        globals[slot] = value;
    }

}
