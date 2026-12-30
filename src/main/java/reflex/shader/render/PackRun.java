/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.render;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import net.lax1dude.eaglercraft.v1_8.EagRuntime;
import net.lax1dude.eaglercraft.v1_8.internal.ITextureGL;
import net.lax1dude.eaglercraft.v1_8.internal.buffer.ByteBuffer;
import net.lax1dude.eaglercraft.v1_8.log4j.LogManager;
import net.lax1dude.eaglercraft.v1_8.log4j.Logger;
import net.lax1dude.eaglercraft.v1_8.opengl.ImageData;
import net.lax1dude.eaglercraft.v1_8.opengl.PackProgram;

import reflex.shader.pack.Option;
import reflex.shader.pack.ProgramSource;
import reflex.shader.pack.ShaderPack;

import static net.lax1dude.eaglercraft.v1_8.internal.PlatformOpenGL.*;
import static net.lax1dude.eaglercraft.v1_8.opengl.RealOpenGLEnums.*;

public class PackRun {
    private static final Logger logger = LogManager.getLogger("Shaders");
    private static final int COLORS = 16;

    private static final String VERTEX = "#version 120\nvarying vec2 uv;\nvarying vec2 lm;\nvarying vec4 tint;\nvoid main() {\n"
            + "gl_Position = ftransform();\nuv = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;\nlm = (gl_TextureMatrix[1] * gl_MultiTexCoord1).xy;\n"
            + "tint = gl_Color;\ngl_FogFragCoord = length((gl_ModelViewMatrix * gl_Vertex).xyz);\n}\n";
    private static final String BASIC = "#version 120\nvarying vec4 tint;\nvoid main() {\n/* DRAWBUFFERS:0 */\ngl_FragData[0] = tint;\n}\n";
    private static final String TEXTURED = "#version 120\nuniform sampler2D texture;\nvarying vec2 uv;\nvarying vec4 tint;\nvoid main() {\n"
            + "/* DRAWBUFFERS:0 */\ngl_FragData[0] = texture2D(texture, uv) * tint;\n}\n";
    private static final String LIT = "#version 120\nuniform sampler2D texture;\nuniform sampler2D lightmap;\nuniform vec4 entityColor;\n"
            + "varying vec2 uv;\nvarying vec2 lm;\nvarying vec4 tint;\nvoid main() {\n/* DRAWBUFFERS:0 */\n"
            + "vec4 color = texture2D(texture, uv) * tint;\ncolor.rgb = mix(color.rgb, entityColor.rgb, entityColor.a) * texture2D(lightmap, lm).rgb;\n"
            + "color.rgb = mix(color.rgb, gl_Fog.color.rgb, clamp((gl_FogFragCoord - gl_Fog.start) * gl_Fog.scale, 0.0, 1.0));\n"
            + "gl_FragData[0] = color;\n}\n";
    private static final String SHADOW = "#version 120\nuniform sampler2D texture;\nvarying vec2 uv;\nvarying vec4 tint;\nvoid main() {\n"
            + "gl_FragData[0] = texture2D(texture, uv) * tint;\n}\n";
    private static final String CENTER = "#version 120\nuniform sampler2D depthtex0;\nuniform sampler2D x_Last;\nuniform float centerBlend;\n"
            + "uniform float centerScale;\nvoid main() {\n/* DRAWBUFFERS:0 */\nfloat now = texture2D(depthtex0, vec2(0.5)).r;\n"
            + "float last = texture2D(x_Last, vec2(0.5)).r;\ngl_FragData[0] = vec4(mix(last, now, centerBlend));\n}\n";
    private static final String FINAL = "#version 120\nuniform sampler2D colortex0;\nvarying vec2 uv;\nvoid main() {\n"
            + "/* DRAWBUFFERS:0 */\ngl_FragData[0] = vec4(texture2D(colortex0, uv).rgb, 1.0);\n}\n";

    public final ShaderPack pack;
    public final int dimension;
    public final List<String> problems = new ArrayList<>();
    public final Ids ids = new Ids();

    private final Map<String, PackProgram> programs = new HashMap<>();
    private final Map<String, PackProgram> chosen = new HashMap<>();
    private final Map<String, String> constants = new HashMap<>();
    private final Map<String, ITextureGL> textures = new HashMap<>();
    private final Map<String, Float> alphas = new HashMap<>();
    private final Map<String, int[]> blends = new HashMap<>();

    public final List<PackProgram> deferred = new ArrayList<>();
    public final List<PackProgram> composite = new ArrayList<>();
    public final List<PackProgram> prepare = new ArrayList<>();
    public final List<PackProgram> begin = new ArrayList<>();
    public final PackProgram last;
    public final PackProgram center;
    public final boolean shadows;
    public final boolean centers;

    public final int shadowSize;
    public final float shadowDistance;
    public final float shadowStep;
    public final float shadowReach;
    public final float sunTilt;

    private final int[] formats = new int[COLORS];
    private final boolean[] mips = new boolean[COLORS];
    private final boolean[] keeps = new boolean[COLORS];
    private final float[][] clears = new float[COLORS][];
    private int used = 1;

    public PackRun(ShaderPack pack, int dimension) {
        this.pack = pack;
        this.dimension = dimension;

        for (Phase phase : Phase.values()) {
            for (String name = phase.program; name != null; name = Phase.parent(name)) {
                read(name);
            }
        }
        read("gbuffers_skybasic");
        read("gbuffers_hand_water");
        read("gbuffers_block_translucent");
        read("gbuffers_entities_translucent");
        read("gbuffers_entities_glowing");
        chain("begin", begin);
        chain("prepare", prepare);
        chain("deferred", deferred);
        chain("composite", composite);
        PackProgram end = read("final");
        last = end != null ? end : new PackProgram(new ProgramSource("final", VERTEX, FINAL));
        center = new PackProgram(new ProgramSource("center", VERTEX, CENTER));

        boolean smooth = false;
        for (PackProgram program : all()) {
            constants.putAll(program.source.constants);
            smooth |= program.source.uniforms.containsKey("centerDepthSmooth");
        }
        centers = smooth;
        shadows = programs.get("shadow") != null || programs.get("shadow_solid") != null;
        shadowSize = Math.min(4096, Math.max(128, (int) number("shadowMapResolution", 1024)));
        shadowDistance = number("shadowDistance", 160);
        shadowStep = Math.max(0.1f, number("shadowIntervalSize", 2));
        shadowReach = number("shadowDistanceRenderMul", -1);
        sunTilt = number("sunPathRotation", 0);

        String[] old = { "gcolor", "gdepth", "gnormal", "composite", "gaux1", "gaux2", "gaux3", "gaux4" };
        for (int i = 0; i < COLORS; i++) {
            String name = "colortex" + i;
            String other = i < 8 ? old[i] : name;
            String format = constants.containsKey(name + "Format") ? constants.get(name + "Format") : constants.get(other + "Format");
            formats[i] = format == null ? GL_RGBA8 : Formats.find(format);
            keeps[i] = "false".equals(constants.get(name + "Clear")) || "false".equals(constants.get(other + "Clear"));
            clears[i] = color(constants.containsKey(name + "ClearColor") ? constants.get(name + "ClearColor") : constants.get(other + "ClearColor"));
            mips[i] = Formats.smooth(formats[i]) && ("true".equals(constants.get(name + "MipmapEnabled")) || "true".equals(constants.get(other + "MipmapEnabled")));
        }
        for (PackProgram program : all()) {
            if (!program.source.name.startsWith("shadow")) {
                for (int target : program.source.targets) {
                    used = Math.max(used, target + 1);
                }
                for (String uniform : program.source.uniforms.keySet()) {
                    used = Math.max(used, Shaders.color(uniform) + 1);
                    if (uniform.equals("gdepth") && !constants.containsKey("gdepthFormat") && !constants.containsKey("colortex1Format")) {
                        formats[1] = Formats.RGBA16F;
                    }
                }
            }
        }
        used = Math.min(used, COLORS);
        settings();
    }

    private static float[] color(String text) {
        if (text == null || text.indexOf('(') < 0) {
            return null;
        }
        String[] parts = text.substring(text.indexOf('(') + 1, text.lastIndexOf(')')).split(",");
        float[] made = new float[4];
        for (int i = 0; i < 4; i++) {
            try {
                made[i] = Float.parseFloat(parts[Math.min(i, parts.length - 1)].trim().replace("f", ""));
            } catch (NumberFormatException e) {
                made[i] = 0;
            }
        }
        return made;
    }

    public float number(String name, float other) {
        String value = constants.get(name);
        for (int i = 0; i < 4 && value != null; i++) {
            Option option = pack.options.get(value);
            String next = option != null ? option.value : constants.get(value);
            if (next == null) {
                break;
            }
            value = next;
        }
        try {
            return value == null ? other : Float.parseFloat(value.replace("f", "").replace("F", ""));
        } catch (NumberFormatException e) {
            return other;
        }
    }

    public boolean flag(String name, boolean other) {
        String value = pack.property(name);
        return value == null ? other : value.equals("true") || value.equals("on");
    }

    private List<PackProgram> all() {
        List<PackProgram> all = new ArrayList<>();
        for (PackProgram program : programs.values()) {
            if (program != null) {
                all.add(program);
            }
        }
        return all;
    }

    private boolean enabled(String name) {
        for (String prefix : new String[] { "world" + dimension + "/", "" }) {
            String value = pack.property("program." + prefix + name + ".enabled");
            if (value != null) {
                return truth(value);
            }
        }
        return true;
    }

    private boolean truth(String text) {
        for (String either : text.split("\\|\\|")) {
            boolean all = true;
            for (String part : either.split("&&")) {
                String name = part.replace("(", "").replace(")", "").trim();
                boolean not = name.startsWith("!");
                name = not ? name.substring(1).trim() : name;
                Option option = pack.options.get(name);
                boolean on = option != null ? option.on() || !option.toggle && !option.value.equals("0") : name.equals("true");
                all &= on != not;
            }
            if (all) {
                return true;
            }
        }
        return false;
    }

    private PackProgram read(String name) {
        if (programs.containsKey(name)) {
            return programs.get(name);
        }
        PackProgram program = null;
        if (pack.has(dimension, name) && enabled(name)) {
            try {
                program = new PackProgram(new ProgramSource(pack, dimension, name));
            } catch (RuntimeException e) {
                problem(name + ": " + e.getMessage());
            }
        }
        programs.put(name, program);
        return program;
    }

    public void problem(String text) {
        logger.error(text);
        problems.add(text.length() > 200 ? text.substring(0, 200) : text);
    }

    private void chain(String name, List<PackProgram> to) {
        for (int i = 0; i < 100; i++) {
            PackProgram program = read(i == 0 ? name : name + i);
            if (program != null) {
                to.add(program);
            }
        }
    }

    public PackProgram program(String name) {
        PackProgram program = chosen.get(name);
        if (program != null) {
            return program;
        }
        for (String next = name; next != null; next = Phase.parent(next)) {
            program = programs.get(next);
            if (program != null) {
                break;
            }
        }
        if (program == null) {
            String key = name.startsWith("shadow") ? SHADOW : name.equals("gbuffers_basic") || name.equals("gbuffers_skybasic") ? BASIC
                    : name.equals("gbuffers_textured") || name.contains("sky") || name.contains("glint") || name.contains("eyes")
                            || name.contains("beam") || name.contains("clouds") ? TEXTURED : LIT;
            program = programs.get(key);
            if (program == null) {
                program = new PackProgram(new ProgramSource(name.startsWith("shadow") ? "shadow_plain" : "gbuffers_plain", VERTEX, key));
                programs.put(key, program);
            }
        }
        chosen.put(name, program);
        return program;
    }

    public void broken(PackProgram program, String text) {
        problem(text);
        String name = program.source.name;
        programs.put(name, null);
        chosen.clear();
        deferred.remove(program);
        composite.remove(program);
        prepare.remove(program);
        begin.remove(program);
    }

    public Targets targets(int width, int height) {
        int[] kinds = new int[used];
        boolean[] levels = new boolean[used];
        System.arraycopy(formats, 0, kinds, 0, used);
        System.arraycopy(mips, 0, levels, 0, used);
        return new Targets(width, height, kinds, levels, 3);
    }

    public Targets shadowTargets() {
        int[] kinds = new int[2];
        boolean[] levels = new boolean[2];
        for (int i = 0; i < 2; i++) {
            String format = constants.get("shadowcolor" + i + "Format");
            kinds[i] = format == null ? GL_RGBA8 : Formats.find(format);
            levels[i] = "true".equals(constants.get("shadowcolor" + i + "Mipmap")) || "true".equals(constants.get("generateShadowColorMipmap"));
        }
        return new Targets(shadowSize, shadowSize, kinds, levels, 2);
    }

    public boolean keeps(int index) {
        return keeps[index];
    }

    public float[] clear(int index) {
        return clears[index];
    }

    public Float alpha(String program) {
        return alphas.get(program);
    }

    public int[] blend(String program) {
        return blends.get(program);
    }

    private static int factor(String name) {
        switch (name) {
        case "ZERO":
            return 0;
        case "ONE":
            return 1;
        case "SRC_COLOR":
            return 0x300;
        case "ONE_MINUS_SRC_COLOR":
            return 0x301;
        case "SRC_ALPHA":
            return 0x302;
        case "ONE_MINUS_SRC_ALPHA":
            return 0x303;
        case "DST_ALPHA":
            return 0x304;
        case "ONE_MINUS_DST_ALPHA":
            return 0x305;
        case "DST_COLOR":
            return 0x306;
        case "ONE_MINUS_DST_COLOR":
            return 0x307;
        default:
            return 1;
        }
    }

    private void settings() {
        Shaders.uniforms.clear();
        Expression.reset();
        for (Map.Entry<String, String> entry : pack.properties.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue();
            try {
                if (key.startsWith("alphaTest.")) {
                    String[] parts = value.split("\\s+");
                    alphas.put(key.substring(10), parts[0].equalsIgnoreCase("off") || parts.length < 2 ? -1f : Float.parseFloat(parts[1]));
                } else if (key.startsWith("blend.") && key.indexOf('.', 6) < 0) {
                    String[] parts = value.split("\\s+");
                    if (parts[0].equalsIgnoreCase("off")) {
                        blends.put(key.substring(6), new int[0]);
                    } else if (parts.length >= 2) {
                        blends.put(key.substring(6), new int[] { factor(parts[0]), factor(parts[1]), factor(parts[parts.length > 2 ? 2 : 0]),
                                factor(parts[parts.length > 3 ? 3 : 1]) });
                    }
                } else if (key.startsWith("uniform.") || key.startsWith("variable.")) {
                    String name = key.substring(key.lastIndexOf('.') + 1);
                    Shaders.uniforms.add(name, new Expression(value));
                } else if (key.startsWith("texture.") && !key.equals("texture.noise")) {
                    load(key.substring(8), value);
                } else if (key.startsWith("customTexture.")) {
                    load(key.substring(14), value);
                }
            } catch (RuntimeException e) {
                logger.error("Bad setting {}: {}", key, value);
            }
        }
        map("block.properties", "block.");
        map("item.properties", "item.");
        map("entity.properties", "entity.");
        noise();
    }

    private void map(String file, String prefix) {
        for (String line : pack.lines(file)) {
            int split = line.indexOf('=');
            String key = split < 0 ? "" : line.substring(0, split).trim();
            if (!key.startsWith(prefix)) {
                continue;
            }
            try {
                int id = Integer.parseInt(key.substring(prefix.length()));
                String names = line.substring(split + 1).trim();
                if (prefix.equals("block.")) {
                    ids.blocks(id, names);
                } else if (prefix.equals("item.")) {
                    ids.items(id, names);
                } else {
                    ids.entities(id, names);
                }
            } catch (RuntimeException e) {
                continue;
            }
        }
    }

    private void load(String key, String value) {
        String[] parts = value.split("\\s+");
        byte[] data = pack.file(parts[0]);
        if (data == null) {
            return;
        }
        if (parts.length == 1) {
            ImageData image = ImageData.loadImageFile(data);
            if (image != null) {
                textures.put(key, upload(image, GL_LINEAR));
            }
            return;
        }
        raw(key, parts, data);
    }

    private void raw(String key, String[] parts, byte[] data) {
        boolean solid = parts[1].equals("TEXTURE_3D");
        int format = Formats.find(parts[2]);
        int at = 3;
        int width = Integer.parseInt(parts[at++]);
        int height = parts[1].equals("TEXTURE_1D") ? 1 : Integer.parseInt(parts[at++]);
        int depth = solid ? Integer.parseInt(parts[at++]) : 1;
        int layout = parts[at].equals("RED") ? 0x1903 : parts[at].equals("RG") ? 0x8227 : parts[at].equals("RGB") ? 0x1907 : GL_RGBA;
        String type = parts[at + 1];
        int count = layout == 0x1903 ? 1 : layout == 0x8227 ? 2 : layout == 0x1907 ? 3 : 4;
        int size = width * height * depth;
        ByteBuffer pixels;
        int target = solid ? GL_TEXTURE_3D : GL_TEXTURE_2D;
        int kind;
        if (type.equals("UNSIGNED_BYTE")) {
            pixels = EagRuntime.allocateByteBuffer(size * 4);
            for (int i = 0; i < size; i++) {
                for (int j = 0; j < 4; j++) {
                    pixels.put(j < count ? data[i * count + j] : j == 3 ? (byte) -1 : 0);
                }
            }
            format = GL_RGBA8;
            kind = GL_UNSIGNED_BYTE;
        } else if (type.equals("HALF_FLOAT") || type.equals("FLOAT")) {
            int bytes = type.equals("FLOAT") ? 4 : 2;
            pixels = EagRuntime.allocateByteBuffer(size * 4 * bytes);
            for (int i = 0; i < size; i++) {
                for (int j = 0; j < 4; j++) {
                    for (int b = 0; b < bytes; b++) {
                        int from = (i * count + j) * bytes + b;
                        pixels.put(j < count && from < data.length ? data[from] : 0);
                    }
                }
            }
            format = bytes == 4 ? Formats.RGBA32F : Formats.RGBA16F;
            kind = bytes == 4 ? GL_FLOAT : 0x140B;
        } else {
            return;
        }
        pixels.flip();
        ITextureGL made = _wglGenTextures();
        _wglBindTexture(target, made);
        if (solid) {
            _wglTexImage3D(target, 0, format, width, height, depth, 0, GL_RGBA, kind, pixels);
            _wglTexParameteri(target, 0x8072, GL_REPEAT);
        } else {
            _wglTexImage2D(target, 0, format, width, height, 0, GL_RGBA, kind, pixels);
        }
        int filter = Formats.smooth(format) ? GL_LINEAR : GL_NEAREST;
        _wglTexParameteri(target, GL_TEXTURE_MIN_FILTER, filter);
        _wglTexParameteri(target, GL_TEXTURE_MAG_FILTER, filter);
        _wglTexParameteri(target, GL_TEXTURE_WRAP_S, GL_REPEAT);
        _wglTexParameteri(target, GL_TEXTURE_WRAP_T, GL_REPEAT);
        EagRuntime.freeByteBuffer(pixels);
        textures.put(key, made);
    }

    private static ITextureGL upload(ImageData image, int filter) {
        ByteBuffer pixels = EagRuntime.allocateByteBuffer(image.width * image.height * 4);
        for (int pixel : image.pixels) {
            pixels.put((byte) pixel).put((byte) (pixel >> 8)).put((byte) (pixel >> 16)).put((byte) (pixel >> 24));
        }
        pixels.flip();
        ITextureGL made = _wglGenTextures();
        _wglBindTexture(GL_TEXTURE_2D, made);
        _wglTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, image.width, image.height, 0, GL_RGBA, GL_UNSIGNED_BYTE, pixels);
        _wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, filter);
        _wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, filter);
        _wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_REPEAT);
        _wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_REPEAT);
        EagRuntime.freeByteBuffer(pixels);
        return made;
    }

    private static ImageData flat(int size, int color) {
        ImageData image = new ImageData(size, size, true);
        for (int i = 0; i < image.pixels.length; i++) {
            image.pixels[i] = color;
        }
        return image;
    }

    private void noise() {
        textures.put("normals", upload(flat(1, 0xFFFF7F7F), GL_NEAREST));
        textures.put("specular", upload(flat(1, 0), GL_NEAREST));
        String path = pack.property("texture.noise");
        byte[] data = path == null ? null : pack.file(path);
        ImageData image = data == null ? null : ImageData.loadImageFile(data);
        if (image == null) {
            int size = Math.max(1, Math.min(2048, (int) number("noiseTextureResolution", 256)));
            image = new ImageData(size, size, true);
            Random random = new Random(0);
            for (int i = 0; i < image.pixels.length; i++) {
                image.pixels[i] = random.nextInt() | 0xFF000000;
            }
        }
        textures.put("noisetex", upload(image, GL_LINEAR));
    }

    public ITextureGL image(String program, String name) {
        String stage = program.startsWith("composite") || program.startsWith("final") ? "composite" : program.startsWith("deferred") ? "deferred"
                : program.startsWith("prepare") ? "prepare" : program.startsWith("begin") ? "begin" : program.startsWith("shadow") ? "shadow" : "gbuffers";
        ITextureGL found = textures.get(stage + "." + name);
        return found != null ? found : textures.get(name);
    }

    public void delete() {
        for (PackProgram program : all()) {
            program.delete();
        }
        last.delete();
        center.delete();
        for (ITextureGL texture : textures.values()) {
            _wglDeleteTextures(texture);
        }
        textures.clear();
        programs.clear();
    }
}
