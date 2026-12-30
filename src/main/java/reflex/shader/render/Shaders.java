/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.render;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import net.lax1dude.eaglercraft.v1_8.EagRuntime;
import net.lax1dude.eaglercraft.v1_8.internal.IFramebufferGL;
import net.lax1dude.eaglercraft.v1_8.internal.IProgramGL;
import net.lax1dude.eaglercraft.v1_8.internal.ITextureGL;
import net.lax1dude.eaglercraft.v1_8.opengl.EaglercraftGPU;
import net.lax1dude.eaglercraft.v1_8.opengl.GlStateManager;
import net.lax1dude.eaglercraft.v1_8.opengl.PackProgram;
import net.lax1dude.eaglercraft.v1_8.opengl.WorldRenderer;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumWorldBlockLayer;
import net.minecraft.util.Vec3;
import net.minecraft.world.biome.BiomeGenBase;

import reflex.perf.ScaledWorld;
import reflex.shader.pack.ProgramSource;
import reflex.shader.pack.ShaderPack;

import static net.lax1dude.eaglercraft.v1_8.internal.PlatformOpenGL.*;
import static net.lax1dude.eaglercraft.v1_8.opengl.RealOpenGLEnums.*;

public class Shaders {
    public static final Uniforms uniforms = new Uniforms();
    public static Ids ids;
    public static boolean oldLighting = true;

    private static ShaderPack pack;
    private static PackRun run;
    private static Targets targets;
    private static Targets shadow;

    private static boolean drawing;
    private static boolean shadowing;
    private static Phase phase = Phase.NONE;
    private static PackProgram screen;
    private static boolean pastWater;
    private static boolean other;

    private static PackProgram bound;
    private static int boundBits;
    private static boolean fresh;
    private static boolean renews;
    private static Boolean textured;

    private static ITextureGL[] centers;
    private static IFramebufferGL[] centerTargets;
    private static int centerSide;

    private static long lastFrame;
    private static float time;
    private static int frame;
    private static float wet;
    private static float[] bright = { 0, 0 };
    private static float[] lastModel;
    private static float[] lastProjection;
    private static float[] lastCamera;

    public static Map<String, String> macros() {
        Map<String, String> made = new LinkedHashMap<>();
        made.put("MC_VERSION", "10808");
        made.put("MC_GL_VERSION", "320");
        made.put("MC_GLSL_VERSION", "330");
        made.put("MC_OS_WINDOWS", "");
        made.put("MC_GL_VENDOR_NVIDIA", "");
        made.put("MC_GL_RENDERER_GEFORCE", "");
        made.put("MC_SHADOW_QUALITY", "1.0");
        made.put("MC_RENDER_QUALITY", "1.0");
        made.put("MC_HAND_DEPTH", "0.125");
        made.put("MC_OLD_HAND_LIGHT", "");
        String[] stages = { "NONE", "SKY", "SUNSET", "CUSTOM_SKY", "SUN", "MOON", "STARS", "VOID", "TERRAIN_SOLID", "TERRAIN_CUTOUT_MIPPED",
                "TERRAIN_CUTOUT", "ENTITIES", "BLOCK_ENTITIES", "DESTROY", "OUTLINE", "DEBUG", "HAND_SOLID", "TERRAIN_TRANSLUCENT", "TRIPWIRE",
                "PARTICLES", "CLOUDS", "RAIN_SNOW", "WORLD_BORDER", "HAND_TRANSLUCENT" };
        for (int i = 0; i < stages.length; i++) {
            made.put("MC_RENDER_STAGE_" + stages[i], String.valueOf(i));
        }
        Pbr.macros(made);
        return made;
    }

    public static boolean on() {
        return pack != null && !Minecraft.getMinecraft().gameSettings.shaders;
    }

    public static boolean drawing() {
        return drawing;
    }

    public static boolean shadowing() {
        return shadowing;
    }

    public static boolean hand() {
        return drawing && phase == Phase.HAND;
    }

    public static ShaderPack pack() {
        return pack;
    }

    public static PackRun running() {
        return run;
    }

    public static float sunTilt() {
        return drawing ? run.sunTilt : 0;
    }

    public static boolean flag(String name, boolean normal) {
        return run == null || !on() ? normal : run.flag(name, normal);
    }

    public static String clouds() {
        return run == null || !on() ? null : run.pack.property("clouds");
    }

    public static boolean shadows() {
        return on() && run != null && run.shadows;
    }

    public static void renew() {
        renews = true;
    }

    public static void use(ShaderPack next) {
        clear();
        if (next == null) {
            Pbr.stop();
        }
        pack = next;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.renderGlobal != null && mc.theWorld != null) {
            mc.renderGlobal.loadRenderers();
        }
    }

    public static void reload() {
        ShaderPack now = pack;
        if (now != null) {
            now.apply();
            use(now);
        }
    }

    private static void clear() {
        if (run != null) {
            run.delete();
            run = null;
        }
        if (targets != null) {
            targets.delete();
            targets = null;
        }
        if (shadow != null) {
            shadow.delete();
            shadow = null;
        }
        if (centers != null) {
            for (int i = 0; i < 2; i++) {
                _wglDeleteTextures(centers[i]);
                _wglDeleteFramebuffer(centerTargets[i]);
            }
            centers = null;
        }
        drawing = false;
        shadowing = false;
        ids = null;
        lastModel = null;
        PackProgram.forget();
    }

    public static int color(String name) {
        switch (name) {
        case "gcolor":
            return 0;
        case "gdepth":
            return 1;
        case "gnormal":
            return 2;
        case "composite":
            return 3;
        case "gaux1":
            return 4;
        case "gaux2":
            return 5;
        case "gaux3":
            return 6;
        case "gaux4":
            return 7;
        default:
            if (name.startsWith("colortex") && name.length() > 8 && Character.isDigit(name.charAt(name.length() - 1))) {
                return Integer.parseInt(name.substring(8));
            }
            return -1;
        }
    }

    public static boolean depth(String name) {
        return name.startsWith("depthtex") || name.startsWith("shadowtex") || name.equals("gdepthtex") || name.equals("shadow")
                || name.equals("watershadow");
    }

    private static boolean world(String program) {
        return program.startsWith("gbuffers") || program.startsWith("shadow");
    }

    public static int unit(String program, String name) {
        if (world(program)) {
            if (name.equals("texture") || name.equals("tex") || name.equals("gtexture")) {
                return 0;
            }
            if (name.equals("lightmap")) {
                return 1;
            }
        }
        return -1;
    }

    public static ITextureGL texture(PackProgram program, String name, String type) {
        if (world(program.source.name) && (name.equals("normals") || name.equals("specular"))) {
            ITextureGL map = Pbr.find(name, GlStateManager.boundTexture[0]);
            if (map != null) {
                return map;
            }
        }
        ITextureGL image = run.image(program.source.name, name);
        if (image != null) {
            return image;
        }
        boolean world = world(program.source.name);
        int color = name.equals("texture") ? 0 : color(name);
        if (color >= 0) {
            boolean busy = false;
            if (world && !shadowing) {
                for (int target : program.source.targets) {
                    busy |= target == color;
                }
            }
            return targets.color(color, busy);
        }
        switch (name) {
        case "gdepthtex":
        case "depthtex0":
            return targets.depth(world ? 1 : 0);
        case "depthtex1":
            return targets.depth(1);
        case "depthtex2":
            return targets.depth(2);
        case "x_CenterDepth":
            return centers == null ? null : centers[centerSide];
        case "x_Last":
            return centers[1 - centerSide];
        default:
        }
        if (shadow == null) {
            return null;
        }
        boolean water = program.source.uniforms.containsKey("watershadow");
        switch (name) {
        case "watershadow":
        case "shadowtex0":
        case "shadowtex0HW":
            return shadow.depth(shadowing ? 1 : 0);
        case "shadow":
            return shadow.depth(water || shadowing ? 1 : 0);
        case "shadowtex1":
        case "shadowtex1HW":
            return shadow.depth(1);
        case "shadowcolor":
        case "shadowcolor0":
            return shadow.color(0, shadowing);
        case "shadowcolor1":
            return shadow.color(1, shadowing);
        default:
            return null;
        }
    }

    public static float alpha(float now) {
        Float forced = run.alpha(name());
        return forced != null && now >= 0 ? forced : now;
    }

    private static String name() {
        if (screen != null) {
            return screen.source.name;
        }
        if (textured != null && !textured && !shadowing) {
            return phase == Phase.SKY ? "gbuffers_skybasic" : "gbuffers_basic";
        }
        return phase.program;
    }

    public static void rebind() {
        fresh = true;
    }

    public static boolean binds(PackProgram program, int bits) {
        return fresh;
    }

    public static IProgramGL program(int bits, boolean texture) {
        return Bridge.use(bits, texture);
    }

    static PackProgram pick(int bits, boolean texture) {
        textured = texture;
        PackProgram program = screen != null ? screen : run.program(name());
        if (program != bound || bits != boundBits) {
            fresh = true;
            if (screen == null && program != bound) {
                bindTarget(program);
                PackProgram.blend(run.blend(program.source.name));
            }
            bound = program;
            boundBits = bits;
        } else {
            fresh = false;
        }
        return program;
    }

    static void failed(PackProgram program, String text) {
        run.broken(program, text);
        bound = null;
        tell(text);
    }

    private static void tell(String text) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.ingameGUI != null) {
            mc.ingameGUI.getChatGUI().printChatMessage(new ChatComponentText("\u00a7cShader problem: \u00a7f" + (text.length() > 160 ? text.substring(0, 160) : text)));
        }
    }

    private static void bindTarget(PackProgram program) {
        if (shadowing) {
            shadow.bind(program.source.targets, false, true);
        } else {
            targets.bind(program.source.targets, false, true);
        }
    }

    public static void phase(Phase next) {
        if (!drawing || shadowing && next != Phase.SHADOW && next != Phase.SHADOW_SOLID && next != Phase.SHADOW_CUTOUT) {
            return;
        }
        if (phase != next) {
            phase = next;
            uniforms.set("renderStage", next.stage);
            uniforms.version++;
        }
    }

    public static Phase phase() {
        return phase;
    }

    public static void entity(Entity entity) {
        if (!drawing) {
            return;
        }
        int id = 0;
        if (entity != null) {
            boolean player = entity instanceof EntityPlayer;
            id = ids.entity(player ? "player" : EntityList.getEntityString(entity), player ? 0 : EntityList.getEntityID(entity));
        }
        uniforms.set("entityId", id);
        uniforms.version++;
    }

    public static void tile(TileEntity tile) {
        if (!drawing) {
            return;
        }
        int id = 0;
        if (tile != null && tile.getBlockType() != null) {
            int packed = Block.getIdFromBlock(tile.getBlockType()) << 4 | tile.getBlockMetadata() & 15;
            id = packed < 4096 ? ids.block(packed) & 0xFFFF : 0;
        }
        uniforms.set("blockEntityId", id);
        uniforms.version++;
    }

    static void tint() {
        float[] tint = PackProgram.tint();
        float[] last = uniforms.get("entityColor");
        if (tint == null) {
            if (last == null || last[3] != 0) {
                uniforms.set("entityColor", 0, 0, 0, 0);
                uniforms.version++;
            }
        } else if (last == null || !Arrays.equals(tint, last)) {
            uniforms.set("entityColor", tint);
            uniforms.version++;
        }
    }

    public static void mark(WorldRenderer to, int from, int id, int meta) {
        if (pack != null && id < 256) {
            to.mark(from, id << 4 | meta & 15);
        }
    }

    public static boolean begin(float partialTicks, double x, double y, double z) {
        Minecraft mc = Minecraft.getMinecraft();
        int dimension = mc.theWorld.provider.getDimensionId();
        if (renews) {
            renews = false;
            reload();
        }
        Pbr.frame();
        if (run == null || run.dimension != dimension) {
            ShaderPack now = pack;
            clear();
            pack = now;
            run = new PackRun(pack, dimension);
            ids = run.ids;
            boolean old = run.flag("oldLighting", true);
            oldLighting = old;
            for (int i = 0; i < Math.min(3, run.problems.size()); i++) {
                tell(run.problems.get(i));
            }
            mc.renderGlobal.loadRenderers();
        }
        if (targets == null || targets.width != mc.displayWidth || targets.height != mc.displayHeight) {
            if (targets != null) {
                targets.delete();
            }
            targets = run.targets(mc.displayWidth, mc.displayHeight);
            lastModel = null;
        }
        if (run.shadows && shadow == null) {
            shadow = run.shadowTargets();
        }
        update(mc, partialTicks, x, y, z);
        drawing = true;
        pastWater = false;
        bound = null;
        phase = Phase.NONE;
        if (run.shadows) {
            shadowPass(mc, partialTicks, x, y, z);
        }
        clearTargets();
        passes(run.begin);
        passes(run.prepare);
        phase = Phase.NONE;
        bound = null;
        targets.bind(new int[] { 0 }, false, true);
        return true;
    }

    private static void clearTargets() {
        targets.bindDepth();
        GlStateManager.depthMask(true);
        GlStateManager.clearDepth(1);
        GlStateManager.clear(GL_DEPTH_BUFFER_BIT);
        GlStateManager.colorMask(true, true, true, true);
        float[] fog = uniforms.get("fogColor");
        for (int i = 0; i < targets.count(); i++) {
            if (run.keeps(i) || targets.whole(i)) {
                continue;
            }
            float[] color = run.clear(i);
            targets.bind(new int[] { i }, false, false);
            if (color != null) {
                GlStateManager.clearColor(color[0], color[1], color[2], color[3]);
            } else if (i == 0) {
                GlStateManager.clearColor(fog[0], fog[1], fog[2], 1);
            } else {
                float fill = i == 1 ? 1 : 0;
                GlStateManager.clearColor(fill, fill, fill, fill);
            }
            GlStateManager.clear(GL_COLOR_BUFFER_BIT);
        }
    }

    private static void update(Minecraft mc, float partialTicks, double x, double y, double z) {
        Uniforms u = uniforms;
        WorldClient world = mc.theWorld;
        Entity view = mc.getRenderViewEntity();
        long now = EagRuntime.steadyTimeMillis();
        float passed = lastFrame == 0 ? 0 : Math.min(1, (now - lastFrame) / 1000f);
        lastFrame = now;
        time = (time + passed) % 3600;
        frame = (frame + 1) % 720720;

        u.set("frameTime", passed);
        u.set("frameTimeCounter", time);
        u.set("frameCounter", frame);
        u.set("viewWidth", mc.displayWidth);
        u.set("viewHeight", mc.displayHeight);
        u.set("aspectRatio", (float) mc.displayWidth / mc.displayHeight);
        u.set("near", 0.05f);
        u.set("far", mc.gameSettings.renderDistanceChunks * 16);
        u.set("worldTime", world.getWorldTime() % 24000);
        u.set("worldDay", (int) (world.getWorldTime() / 24000));
        u.set("moonPhase", world.getMoonPhase());
        u.set("hideGUI", mc.gameSettings.hideGUI ? 1 : 0);
        u.set("screenBrightness", mc.gameSettings.gammaSetting);
        u.set("eyeAltitude", (float) y + view.getEyeHeight());
        u.set("instanceId", 0);
        u.set("firstPersonCamera", mc.gameSettings.thirdPersonView == 0 ? 1 : 0);
        u.set("isSpectator", mc.thePlayer.isSpectator() ? 1 : 0);

        float rain = world.getRainStrength(partialTicks);
        float half = run.number(rain > wet ? "wetnessHalflife" : "drynessHalflife", rain > wet ? 600 : 200) / 20;
        wet += (rain - wet) * (1 - (float) Math.pow(0.5, passed / Math.max(0.01f, half)));
        u.set("rainStrength", rain);
        u.set("wetness", wet);
        u.set("thunderStrength", world.getThunderStrength(partialTicks));

        int light = view.getBrightnessForRender(partialTicks);
        float blend = 1 - (float) Math.pow(0.5, passed * 20 / Math.max(0.01f, run.number("eyeBrightnessHalflife", 10)));
        bright[0] += ((light & 0xFFFF) - bright[0]) * blend;
        bright[1] += ((light >> 16) - bright[1]) * blend;
        u.set("eyeBrightness", light & 0xFFFF, light >> 16);
        u.set("eyeBrightnessSmooth", bright[0], bright[1]);

        Block inside = ActiveRenderInfo.getBlockAtEntityViewpoint(world, view, partialTicks);
        u.set("isEyeInWater", inside.getMaterial() == Material.water ? 1 : inside.getMaterial() == Material.lava ? 2 : 0);
        float night = 0;
        float blind = 0;
        if (view instanceof EntityLivingBase) {
            EntityLivingBase living = (EntityLivingBase) view;
            if (living.isPotionActive(Potion.nightVision)) {
                int left = living.getActivePotionEffect(Potion.nightVision).getDuration();
                night = left > 200 ? 1 : 0.7f + (float) Math.sin((left - partialTicks) * Math.PI * 0.2) * 0.3f;
            }
            if (living.isPotionActive(Potion.blindness)) {
                blind = Math.min(1, living.getActivePotionEffect(Potion.blindness).getDuration() / 20f);
            }
        }
        u.set("nightVision", night);
        u.set("blindness", blind);

        ItemStack held = mc.thePlayer.getHeldItem();
        int item = held == null ? -1 : Item.getIdFromItem(held.getItem());
        Block block = held != null && held.getItem() instanceof ItemBlock ? ((ItemBlock) held.getItem()).getBlock() : null;
        u.set("heldItemId", item < 0 ? -1 : ids.item(item));
        u.set("heldItemId2", -1);
        u.set("heldBlockLightValue", block == null ? 0 : block.getLightValue());
        u.set("heldBlockLightValue2", 0);

        float[] fogColor = PackProgram.fogColor();
        u.set("fogColor", fogColor);
        Vec3 sky = world.getSkyColor(view, partialTicks);
        u.set("skyColor", (float) sky.xCoord, (float) sky.yCoord, (float) sky.zCoord);
        float[] fog = PackProgram.fog();
        u.set("fogMode", fog[0]);
        u.set("fogDensity", fog[1]);
        u.set("fogStart", fog[2]);
        u.set("fogEnd", fog[3]);

        BlockPos place = new BlockPos(x, y, z);
        BiomeGenBase biome = world.getBiomeGenForCoords(place);
        u.set("biome", biome.biomeID);
        u.set("temperature", biome.temperature);
        u.set("rainfall", biome.rainfall);
        u.set("biome_precipitation", biome.getEnableSnow() ? 2 : biome.canSpawnLightningBolt() ? 1 : 0);

        int atlas = mc.getTextureMapBlocks().getWidth();
        u.set("atlasSize", atlas, mc.getTextureMapBlocks().getHeight());
        u.set("terrainTextureSize", atlas, mc.getTextureMapBlocks().getHeight());
        u.set("terrainIconSize", 16);
        u.set("entityColor", 0, 0, 0, 0);
        u.set("entityId", 0);
        u.set("blockEntityId", 0);
        u.set("renderStage", 0);

        float[] model = PackProgram.model();
        float[] projection = PackProgram.projected();
        float[] camera = { (float) x, (float) y, (float) z };
        boolean first = lastModel == null;
        u.set("gbufferModelView", model);
        u.set("gbufferModelViewInverse", Matrix.invert(model));
        u.set("gbufferProjection", projection);
        u.set("gbufferProjectionInverse", Matrix.invert(projection));
        u.set("gbufferPreviousModelView", first ? model : lastModel);
        u.set("gbufferPreviousProjection", first ? projection : lastProjection);
        u.set("cameraPosition", camera);
        u.set("previousCameraPosition", first ? camera : lastCamera);
        u.set("cameraPositionInt", (float) Math.floor(x), (float) Math.floor(y), (float) Math.floor(z));
        u.set("cameraPositionFract", (float) (x - Math.floor(x)), (float) (y - Math.floor(y)), (float) (z - Math.floor(z)));
        Vec3 eyes = view.getPositionEyes(partialTicks);
        u.set("eyePosition", (float) eyes.xCoord, (float) eyes.yCoord, (float) eyes.zCoord);
        u.set("relativeEyePosition", 0, 0, 0);
        lastModel = model;
        lastProjection = projection;
        lastCamera = camera;

        float angle = world.getCelestialAngle(partialTicks);
        float sun = angle < 0.75f ? angle + 0.25f : angle - 0.75f;
        boolean day = sun <= 0.5f;
        float[] path = Matrix.turn(Matrix.turn(Matrix.turn(model, -90, 1), run.sunTilt, 2), angle * 360, 0);
        float[] sunAt = Matrix.point(path, 0, 100, 0);
        float[] moonAt = Matrix.point(path, 0, -100, 0);
        u.set("sunAngle", sun);
        u.set("shadowAngle", day ? sun : sun - 0.5f);
        u.set("sunPosition", sunAt);
        u.set("moonPosition", moonAt);
        u.set("shadowLightPosition", day ? sunAt : moonAt);
        u.set("upPosition", Matrix.point(model, 0, 100, 0));

        float[] light1 = Matrix.move(Matrix.identity(), 0, 0, -100);
        light1 = Matrix.turn(light1, 90, 0);
        light1 = Matrix.turn(light1, day ? angle * -360 : angle * -360 + 180, 2);
        light1 = Matrix.turn(light1, run.sunTilt, 0);
        float step = run.shadowStep;
        light1 = Matrix.move(light1, (float) (x % step) - step / 2, (float) (y % step) - step / 2, (float) (z % step) - step / 2);
        float[] box = Matrix.box(run.shadowDistance, 0.05f, 256);
        u.set("shadowModelView", light1);
        u.set("shadowModelViewInverse", Matrix.invert(light1));
        u.set("shadowProjection", box);
        u.set("shadowProjectionInverse", Matrix.invert(box));

        float center = 1 - (float) Math.pow(0.5, passed * 20 / Math.max(0.01f, run.number("centerDepthHalflife", 1)));
        u.set("centerBlend", first ? 1 : center);
        u.next();
    }

    private static void shadowPass(Minecraft mc, float partialTicks, double x, double y, double z) {
        shadowing = true;
        GlStateManager.colorMask(true, true, true, true);
        GlStateManager.depthMask(true);
        shadow.bind(new int[] { 0, 1 }, false, true);
        GlStateManager.viewport(0, 0, run.shadowSize, run.shadowSize);
        GlStateManager.clearColor(1, 1, 1, 1);
        GlStateManager.clearDepth(1);
        GlStateManager.clear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
        GlStateManager.matrixMode(GL_PROJECTION);
        GlStateManager.pushMatrix();
        PackProgram.load(uniforms.get("shadowProjection"));
        GlStateManager.matrixMode(GL_MODELVIEW);
        GlStateManager.pushMatrix();
        float[] model = uniforms.get("shadowModelView");
        PackProgram.load(model);

        GlStateManager.enableDepth();
        GlStateManager.depthFunc(GL_LEQUAL);
        GlStateManager.disableBlend();
        GlStateManager.disableFog();
        GlStateManager.enableTexture2D();
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableCull();
        mc.getTextureManager().bindTexture(net.minecraft.client.renderer.texture.TextureMap.locationBlocksTexture);
        float reach = run.shadowReach > 0 ? run.shadowDistance * run.shadowReach : run.shadowDistance;
        mc.renderGlobal.prepareShadow(x, y, z, model, reach + 14);

        bound = null;
        phase(Phase.SHADOW_SOLID);
        GlStateManager.disableAlpha();
        mc.renderGlobal.renderShadow(EnumWorldBlockLayer.SOLID);
        phase(Phase.SHADOW_CUTOUT);
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(GL_GREATER, 0.1f);
        mc.renderGlobal.renderShadow(EnumWorldBlockLayer.CUTOUT_MIPPED);
        mc.renderGlobal.renderShadow(EnumWorldBlockLayer.CUTOUT);
        phase(Phase.SHADOW);
        if (run.flag("shadowEntities", true)) {
            mc.renderGlobal.renderShadowEntities(partialTicks);
        }
        shadow.copyDepth(1);
        bound = null;
        phase(Phase.SHADOW_CUTOUT);
        if (run.flag("shadowTranslucent", true)) {
            GlStateManager.disableLighting();
            GlStateManager.enableTexture2D();
            GlStateManager.color(1, 1, 1, 1);
            mc.getTextureManager().bindTexture(net.minecraft.client.renderer.texture.TextureMap.locationBlocksTexture);
            mc.renderGlobal.renderShadow(EnumWorldBlockLayer.TRANSLUCENT);
        }

        GlStateManager.matrixMode(GL_PROJECTION);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL_MODELVIEW);
        GlStateManager.popMatrix();
        shadowing = false;
        for (int i = 0; i < 2; i++) {
            if (shadow.mipped(i)) {
                mips(shadow.color(i, false));
            }
        }
        GlStateManager.viewport(0, 0, mc.displayWidth, mc.displayHeight);
        phase = Phase.NONE;
        bound = null;
        entity(null);
        GlStateManager.enableFog();
    }

    private static void mips(ITextureGL texture) {
        GlStateManager.setActiveTexture(GL_TEXTURE0 + 15);
        _wglBindTexture(GL_TEXTURE_2D, texture);
        _wglGenerateMipmap(GL_TEXTURE_2D);
        GlStateManager.setActiveTexture(GL_TEXTURE0);
        PackProgram.forget();
    }

    public static void beforeHand() {
        if (drawing) {
            targets.copyDepth(2);
            bound = null;
            phase(Phase.HAND);
        }
    }

    public static void beforeWater() {
        if (!drawing) {
            return;
        }
        targets.copyDepth(1);
        passes(run.deferred);
        bound = null;
        pastWater = true;
    }

    private static void passes(java.util.List<PackProgram> list) {
        if (list.isEmpty()) {
            return;
        }
        start();
        for (PackProgram program : list.toArray(new PackProgram[0])) {
            pass(program);
        }
        stop();
    }

    private static void start() {
        GlStateManager.matrixMode(GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.ortho(0, 1, 0, 1, 0, 1);
        GlStateManager.matrixMode(GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.disableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        GlStateManager.disableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.colorMask(true, true, true, true);
        GlStateManager.color(1, 1, 1, 1);
        PackProgram.blend(null);
    }

    private static void stop() {
        screen = null;
        bound = null;
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.enableAlpha();
        GlStateManager.enableCull();
        GlStateManager.matrixMode(GL_PROJECTION);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL_MODELVIEW);
        GlStateManager.popMatrix();
        GlStateManager.viewport(0, 0, targets.width, targets.height);
    }

    private static void quad(PackProgram program) {
        screen = program;
        bound = null;
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer to = tessellator.getWorldRenderer();
        to.begin(7, DefaultVertexFormats.POSITION_TEX);
        to.pos(0, 0, 0).tex(0, 0).endVertex();
        to.pos(1, 0, 0).tex(1, 0).endVertex();
        to.pos(1, 1, 0).tex(1, 1).endVertex();
        to.pos(0, 1, 0).tex(0, 1).endVertex();
        tessellator.draw();
        screen = null;
    }

    private static void levels(PackProgram program) {
        for (String uniform : program.source.uniforms.keySet()) {
            int index = color(uniform);
            if (index >= 0 && targets.mipped(index) && "true".equals(program.source.constants.get("colortex" + index + "MipmapEnabled"))) {
                mips(targets.color(index, false));
            } else if (index >= 0 && targets.mipped(index) && "true".equals(program.source.constants.get(uniform + "MipmapEnabled"))) {
                mips(targets.color(index, false));
            }
        }
    }

    private static void pass(PackProgram program) {
        levels(program);
        String name = program.source.name;
        float scale = 1;
        String scaled = run.pack.property("scale." + name);
        if (scaled != null) {
            try {
                scale = Float.parseFloat(scaled.split("\\s+")[0]);
            } catch (NumberFormatException e) {
                scale = 1;
            }
        }
        targets.bind(program.source.targets, true, false);
        GlStateManager.viewport(0, 0, Math.max(1, (int) (targets.width * scale)), Math.max(1, (int) (targets.height * scale)));
        quad(program);
        for (int target : program.source.targets) {
            String flip = run.pack.property("flip." + name + ".colortex" + target);
            if (target < targets.count() && !"false".equals(flip)) {
                targets.flip(target);
            }
        }
    }

    private static void center() {
        if (centers == null) {
            centers = new ITextureGL[2];
            centerTargets = new IFramebufferGL[2];
            for (int i = 0; i < 2; i++) {
                centers[i] = _wglGenTextures();
                GlStateManager.setActiveTexture(GL_TEXTURE0 + 15);
                _wglBindTexture(GL_TEXTURE_2D, centers[i]);
                _wglTexStorage2D(GL_TEXTURE_2D, 1, Formats.RGBA32F, 1, 1);
                _wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
                _wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
                centerTargets[i] = _wglCreateFramebuffer();
                _wglBindFramebuffer(Targets.FRAMEBUFFER, centerTargets[i]);
                _wglFramebufferTexture2D(Targets.FRAMEBUFFER, 0x8CE0, GL_TEXTURE_2D, centers[i], 0);
                GlStateManager.setActiveTexture(GL_TEXTURE0);
            }
            PackProgram.forget();
        }
        centerSide = 1 - centerSide;
        _wglBindFramebuffer(Targets.FRAMEBUFFER, centerTargets[centerSide]);
        GlStateManager.viewport(0, 0, 1, 1);
        quad(run.center);
    }

    public static void end() {
        if (!drawing) {
            return;
        }
        if (!pastWater) {
            beforeWater();
        }
        start();
        if (run.centers) {
            center();
        }
        for (PackProgram program : run.composite.toArray(new PackProgram[0])) {
            pass(program);
        }
        levels(run.last);
        _wglBindFramebuffer(Targets.FRAMEBUFFER, ScaledWorld.target());
        GlStateManager.viewport(0, 0, targets.width, targets.height);
        quad(run.last);
        stop();
        finish();
    }

    private static void finish() {
        drawing = false;
        shadowing = false;
        screen = null;
        phase = Phase.NONE;
        PackProgram.blend(null);
        PackProgram.forget();
        _wglBindFramebuffer(Targets.FRAMEBUFFER, ScaledWorld.target());
    }

    public static void crash(Throwable error) {
        String text = error.toString();
        finish();
        use(null);
        tell("turned the pack off. " + text);
        EagRuntime.debugPrintStackTrace(error);
    }

    public static boolean extra(int bits) {
        return (bits & ProgramSource.EXTRA) != 0;
    }
}
