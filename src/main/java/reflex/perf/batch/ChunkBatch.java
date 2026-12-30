/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.perf.batch;

import reflex.shader.render.Shaders;
import java.util.ArrayList;
import java.util.List;

import net.lax1dude.eaglercraft.v1_8.opengl.EaglercraftGPU;
import net.lax1dude.eaglercraft.v1_8.opengl.GlStateManager;
import net.lax1dude.eaglercraft.v1_8.opengl.VertexFormat;
import net.lax1dude.eaglercraft.v1_8.opengl.VertexPage;
import net.lax1dude.eaglercraft.v1_8.opengl.WorldRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumWorldBlockLayer;
import net.minecraft.util.MathHelper;
import net.caffeinemc.mods.sodium.client.model.quad.properties.ModelQuadFacing;
import net.caffeinemc.mods.sodium.client.render.chunk.data.ChunkMeshFaces;
import reflex.client.feature.module.impl.sodium.SodiumModule;
import reflex.client.feature.module.impl.batching.BatchedChunksModule;
import reflex.client.feature.module.impl.pacing.chunk.ChunkSlideModule;
import reflex.perf.GpuTerrain;

public class ChunkBatch {
    private static final int LAYERS = 3;
    private static final int AREA = 7;

    private static final List<ChunkPage> pages = new ArrayList<>();
    private static VertexSpan[] spans = new VertexSpan[0];
    private static boolean on;

    private static int eyeX;
    private static int eyeY;
    private static int eyeZ;
    private static boolean culls;

    private static boolean wanted() {
        GameSettings settings = Minecraft.getMinecraft().gameSettings;
        return BatchedChunksModule.on() && !Shaders.on() && !GpuTerrain.on && EaglercraftGPU.checkOpenGLESVersion() >= 300 && !settings.shaders
                && !settings.enableDynamicLights && !ChunkSlideModule.on();
    }

    public static boolean outdated() {
        return on != wanted();
    }

    public static void start(int chunks) {
        for (ChunkPage page : pages) {
            page.vertices.delete();
        }
        pages.clear();
        on = wanted();
        spans = new VertexSpan[on ? chunks * LAYERS : 0];
    }

    public static boolean has(EnumWorldBlockLayer layer) {
        return on && layer.ordinal() < LAYERS;
    }

    public static void clear(int chunk, EnumWorldBlockLayer layer) {
        if (has(layer)) {
            int at = chunk * LAYERS + layer.ordinal();
            for (VertexSpan span = spans[at]; span != null; span = span.next) {
                span.page.give(span);
                if (span.page.isEmpty()) {
                    span.page.vertices.delete();
                    pages.remove(span.page);
                }
            }
            spans[at] = null;
        }
    }

    public static void drop(int chunk) {
        for (int i = 0; i < LAYERS && on; i++) {
            clear(chunk, EnumWorldBlockLayer._VALUES[i]);
        }
    }

    public static void upload(RenderChunk chunk, EnumWorldBlockLayer layer, WorldRenderer buffer) {
        clear(chunk.index, layer);
        BlockPos place = chunk.getPosition();
        int x = place.getX() >> AREA;
        int z = place.getZ() >> AREA;
        int total = buffer.getVertexCount();
        int[] ends = buffer.sortFaces();
        buffer.shift(place.getX() - (x << AREA), place.getY(), place.getZ() - (z << AREA));
        for (int from = 0; from < total; from += VertexPage.SIZE) {
            int count = Math.min(VertexPage.SIZE, total - from);
            VertexSpan span = take(x, z, count);
            for (int i = 0; i < ends.length; i++) {
                span.ends[i] = Math.max(0, Math.min(count, ends[i] - from));
            }
            buffer.getByteBuffer().limit((from + count) * VertexFormat.BLOCK.attribStride)
                    .position(from * VertexFormat.BLOCK.attribStride);
            span.page.vertices.write(span.start, buffer.getByteBuffer());
            int at = chunk.index * LAYERS + layer.ordinal();
            span.next = spans[at];
            spans[at] = span;
        }
        buffer.reset();
    }

    private static VertexSpan take(int x, int z, int count) {
        for (ChunkPage page : pages) {
            if (page.x == x && page.z == z) {
                VertexSpan span = page.take(count);
                if (span != null) {
                    return span;
                }
            }
        }
        ChunkPage page = new ChunkPage(x, z);
        pages.add(page);
        return page.take(count);
    }

    public static void look(double x, double y, double z) {
        eyeX = MathHelper.floor_double(x);
        eyeY = MathHelper.floor_double(y);
        eyeZ = MathHelper.floor_double(z);
        culls = SodiumModule.faces();
    }

    public static void add(RenderChunk chunk, EnumWorldBlockLayer layer) {
        BlockPos place = chunk.getPosition();
        int faces = culls ? ChunkMeshFaces.getVisibleFaces(eyeX, eyeY, eyeZ, place.getX(), place.getY(), place.getZ())
                : ModelQuadFacing.ALL;
        for (VertexSpan span = spans[chunk.index * LAYERS + layer.ordinal()]; span != null; span = span.next) {
            span.page.add(span, faces);
        }
    }

    public static void draw(double x, double y, double z) {
        for (int i = 0, l = pages.size(); i < l; i++) {
            ChunkPage page = pages.get(i);
            if (page.draws > 0) {
                GlStateManager.pushMatrix();
                GlStateManager.translate((float) ((page.x << AREA) - x), (float) -y, (float) ((page.z << AREA) - z));
                page.draw();
                GlStateManager.popMatrix();
            }
        }
        GlStateManager.resetColor();
    }
}
