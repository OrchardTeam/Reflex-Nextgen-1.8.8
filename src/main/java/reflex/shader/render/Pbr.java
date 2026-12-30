/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.render;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.lax1dude.eaglercraft.v1_8.EagRuntime;
import net.lax1dude.eaglercraft.v1_8.IOUtils;
import net.lax1dude.eaglercraft.v1_8.internal.ITextureGL;
import net.lax1dude.eaglercraft.v1_8.internal.buffer.ByteBuffer;
import net.lax1dude.eaglercraft.v1_8.log4j.LogManager;
import net.lax1dude.eaglercraft.v1_8.log4j.Logger;
import net.lax1dude.eaglercraft.v1_8.minecraft.EaglerTextureAtlasSprite;
import net.lax1dude.eaglercraft.v1_8.opengl.GlStateManager;
import net.lax1dude.eaglercraft.v1_8.opengl.ImageData;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.client.resources.ResourcePackRepository;
import net.minecraft.util.ResourceLocation;

import static net.lax1dude.eaglercraft.v1_8.internal.PlatformOpenGL.*;
import static net.lax1dude.eaglercraft.v1_8.opengl.RealOpenGLEnums.*;

public class Pbr {
    private static final Logger logger = LogManager.getLogger("Shaders");
    private static final int UNIT = 15;
    private static final int[] FLAT = { 0xFFFF7F7F, 0 };
    private static final String[] ENDS = { "_n", "_s" };

    private static final class Moving {
        EaglerTextureAtlasSprite sprite;
        int kind;
        int last;
        int[][][] frames;
    }

    private static final Map<Integer, ResourceLocation> places = new HashMap<>();
    private static final Map<Integer, ITextureGL[]> made = new HashMap<>();
    private static final List<Moving> moving = new ArrayList<>();
    private static final ITextureGL[] atlas = new ITextureGL[2];
    private static TextureMap map;
    private static boolean stale;
    private static boolean normals;
    private static boolean specular;
    private static String format;

    public static void name(int texture, ResourceLocation place) {
        drop(made.remove(texture));
        if (place == null) {
            places.remove(texture);
        } else {
            places.put(texture, place);
        }
    }

    private static void drop(ITextureGL[] pair) {
        if (pair != null) {
            for (ITextureGL each : pair) {
                if (each != null) {
                    _wglDeleteTextures(each);
                }
            }
        }
    }

    public static void stitched(TextureMap next) {
        map = next;
        stale = true;
        boolean hadNormals = normals;
        boolean hadSpecular = specular;
        String old = format;
        normals = false;
        specular = false;
        List<IResourcePack> packs = packs();
        if (!packs.isEmpty()) {
            for (EaglerTextureAtlasSprite sprite : next.sprites()) {
                ResourceLocation place = next.place(sprite);
                normals = normals || find(packs, place, 0) != null;
                specular = specular || find(packs, place, 1) != null;
                if (normals && specular) {
                    break;
                }
            }
        }
        format = normals || specular ? format(packs) : null;
        if (hadNormals != normals || hadSpecular != specular || (old == null ? format != null : !old.equals(format))) {
            Shaders.renew();
        }
    }

    private static String format(List<IResourcePack> packs) {
        ResourceLocation place = new ResourceLocation("optifine/texture.properties");
        for (IResourcePack pack : packs) {
            if (!pack.resourceExists(place)) {
                continue;
            }
            try (InputStream in = pack.getInputStream(place)) {
                for (String line : IOUtils.inputStreamToString(in, StandardCharsets.UTF_8).split("\n")) {
                    if (line.trim().startsWith("format")) {
                        return line.substring(line.indexOf('=') + 1).trim();
                    }
                }
            } catch (IOException | RuntimeException e) {
                logger.warn("Bad texture.properties");
            }
        }
        return null;
    }

    public static void macros(Map<String, String> to) {
        if (normals) {
            to.put("MC_NORMAL_MAP", "");
        }
        if (specular) {
            to.put("MC_SPECULAR_MAP", "");
        }
        if (format != null && !format.isEmpty()) {
            String[] parts = format.toUpperCase().replace('-', '_').replace('.', '_').split("/");
            to.put("MC_TEXTURE_FORMAT_" + parts[0], "");
            if (parts.length > 1) {
                to.put("MC_TEXTURE_FORMAT_" + parts[0] + "_" + parts[1], "");
            }
        }
    }

    private static List<IResourcePack> packs() {
        List<IResourcePack> all = new ArrayList<>();
        ResourcePackRepository from = Minecraft.getMinecraft().getResourcePackRepository();
        if (from == null) {
            return all;
        }
        if (from.getResourcePackInstance() != null) {
            all.add(from.getResourcePackInstance());
        }
        List<ResourcePackRepository.Entry> entries = from.getRepositoryEntries();
        for (int i = entries.size() - 1; i >= 0; i--) {
            all.add(entries.get(i).getResourcePack());
        }
        return all;
    }

    private static IResourcePack find(List<IResourcePack> packs, ResourceLocation base, int kind) {
        ResourceLocation place = beside(base, kind);
        for (IResourcePack pack : packs) {
            if (pack.resourceExists(place)) {
                return pack;
            }
            if (pack.resourceExists(base)) {
                return null;
            }
        }
        return null;
    }

    private static ResourceLocation beside(ResourceLocation base, int kind) {
        String path = base.getResourcePath();
        int dot = path.lastIndexOf('.');
        return new ResourceLocation(base.getResourceDomain(), path.substring(0, dot < 0 ? path.length() : dot) + ENDS[kind] + ".png");
    }

    private static ImageData read(List<IResourcePack> packs, ResourceLocation base, int kind) {
        IResourcePack pack = find(packs, base, kind);
        if (pack == null) {
            return null;
        }
        try {
            return TextureUtil.readBufferedImage(pack.getInputStream(beside(base, kind)));
        } catch (IOException | RuntimeException e) {
            logger.warn("Couldn't read {}", beside(base, kind));
            return null;
        }
    }

    public static ITextureGL find(String name, int base) {
        int kind = name.equals("normals") ? 0 : 1;
        if (map != null && base == map.getGlTextureId()) {
            if (kind == 0 ? !normals : !specular) {
                return null;
            }
            build();
            return atlas[kind];
        }
        ITextureGL[] pair = made.get(base);
        if (pair == null) {
            pair = new ITextureGL[2];
            made.put(base, pair);
            ResourceLocation place = places.get(base);
            if (place != null) {
                List<IResourcePack> packs = packs();
                for (int i = 0; i < 2; i++) {
                    ImageData image = read(packs, place, i);
                    if (image != null) {
                        pair[i] = begin();
                        put(0, image.width, image.height, image.pixels, true, 0, 0);
                        end(0, GL_REPEAT);
                    }
                }
            }
        }
        return pair[kind];
    }

    private static ITextureGL begin() {
        ITextureGL texture = _wglGenTextures();
        bind(texture);
        return texture;
    }

    private static void bind(ITextureGL texture) {
        _wglActiveTexture(GL_TEXTURE0 + UNIT);
        _wglBindTexture(GL_TEXTURE_2D, texture);
        GlStateManager.boundTexture[UNIT] = -1;
    }

    private static void put(int level, int width, int height, int[] pixels, boolean whole, int x, int y) {
        ByteBuffer data = EagRuntime.allocateByteBuffer(width * height * 4);
        for (int i = 0, l = width * height; i < l; i++) {
            data.putInt(pixels[pixels.length == 1 ? 0 : i]);
        }
        data.flip();
        if (whole) {
            _wglTexImage2D(GL_TEXTURE_2D, level, GL_RGBA8, width, height, 0, GL_RGBA, GL_UNSIGNED_BYTE, data);
        } else {
            _wglTexSubImage2D(GL_TEXTURE_2D, level, x, y, width, height, GL_RGBA, GL_UNSIGNED_BYTE, data);
        }
        EagRuntime.freeByteBuffer(data);
    }

    private static void end(int levels, int wrap) {
        _wglTexParameteri(GL_TEXTURE_2D, 0x813D, levels);
        _wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, levels > 0 ? GL_NEAREST_MIPMAP_LINEAR : GL_NEAREST);
        _wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
        _wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, wrap);
        _wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, wrap);
    }

    private static void clear() {
        for (int i = 0; i < 2; i++) {
            if (atlas[i] != null) {
                _wglDeleteTextures(atlas[i]);
                atlas[i] = null;
            }
        }
        moving.clear();
    }

    private static void build() {
        if (!stale) {
            return;
        }
        stale = false;
        clear();
        List<IResourcePack> packs = packs();
        int levels = map.levels();
        for (int kind = 0; kind < 2; kind++) {
            if (kind == 0 ? !normals : !specular) {
                continue;
            }
            atlas[kind] = begin();
            for (int level = 0; level <= levels; level++) {
                put(level, Math.max(1, map.getWidth() >> level), Math.max(1, map.getHeight() >> level), new int[] { FLAT[kind] }, true, 0, 0);
            }
            end(levels, GL_CLAMP_TO_EDGE);
            for (EaglerTextureAtlasSprite sprite : map.sprites()) {
                ImageData image = read(packs, map.place(sprite), kind);
                if (image == null || image.width == 0) {
                    continue;
                }
                int count = Math.max(1, image.height / image.width);
                boolean moves = count > 1 && sprite.hasAnimationMetadata();
                int[][][] frames = new int[moves ? count : 1][][];
                for (int i = 0; i < frames.length; i++) {
                    frames[i] = levels(image, i, count, sprite.getIconWidth(), sprite.getIconHeight(), levels);
                }
                int first = moves ? sprite.frame() % frames.length : 0;
                draw(sprite, frames[first]);
                if (moves) {
                    Moving next = new Moving();
                    next.sprite = sprite;
                    next.kind = kind;
                    next.last = first;
                    next.frames = frames;
                    moving.add(next);
                }
            }
        }
        _wglActiveTexture(GL_TEXTURE0 + GlStateManager.activeTexture);
    }

    private static void draw(EaglerTextureAtlasSprite sprite, int[][] levels) {
        for (int i = 0; i < levels.length; i++) {
            put(i, sprite.getIconWidth() >> i, sprite.getIconHeight() >> i, levels[i], false, sprite.getOriginX() >> i, sprite.getOriginY() >> i);
        }
    }

    private static int[][] levels(ImageData image, int frame, int count, int width, int height, int most) {
        while (most > 0 && (width >> most == 0 || height >> most == 0)) {
            most--;
        }
        int[][] all = new int[most + 1][];
        int tall = image.height / count;
        all[0] = new int[width * height];
        for (int y = 0; y < height; y++) {
            int from = (frame * tall + y * tall / height) * image.width;
            for (int x = 0; x < width; x++) {
                all[0][y * width + x] = image.pixels[from + x * image.width / width];
            }
        }
        for (int i = 1; i <= most; i++) {
            int wide = width >> i;
            int high = height >> i;
            int row = width >> i - 1;
            int[] last = all[i - 1];
            int[] next = all[i] = new int[wide * high];
            for (int y = 0; y < high; y++) {
                for (int x = 0; x < wide; x++) {
                    int at = y * 2 * row + x * 2;
                    next[y * wide + x] = mix(last[at], last[at + 1], last[at + row], last[at + row + 1]);
                }
            }
        }
        return all;
    }

    private static int mix(int a, int b, int c, int d) {
        int low = (a & 0xFF00FF) + (b & 0xFF00FF) + (c & 0xFF00FF) + (d & 0xFF00FF) + 0x20002;
        int high = (a >>> 8 & 0xFF00FF) + (b >>> 8 & 0xFF00FF) + (c >>> 8 & 0xFF00FF) + (d >>> 8 & 0xFF00FF) + 0x20002;
        return low >>> 2 & 0xFF00FF | (high >>> 2 & 0xFF00FF) << 8;
    }

    static void frame() {
        if (stale || moving.isEmpty()) {
            return;
        }
        boolean moved = false;
        for (Moving each : moving) {
            int now = each.sprite.frame() % each.frames.length;
            if (now != each.last) {
                each.last = now;
                bind(atlas[each.kind]);
                draw(each.sprite, each.frames[now]);
                moved = true;
            }
        }
        if (moved) {
            _wglActiveTexture(GL_TEXTURE0 + GlStateManager.activeTexture);
        }
    }

    public static void stop() {
        clear();
        stale = true;
        for (ITextureGL[] pair : made.values()) {
            drop(pair);
        }
        made.clear();
    }
}
