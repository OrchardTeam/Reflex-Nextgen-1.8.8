/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.perf;

import reflex.shader.render.Shaders;
import static net.lax1dude.eaglercraft.v1_8.internal.PlatformOpenGL._wglBufferSubData;
import static net.lax1dude.eaglercraft.v1_8.internal.PlatformOpenGL._wglDrawArrays;
import static net.lax1dude.eaglercraft.v1_8.opengl.RealOpenGLEnums.GL_RENDERER;

import java.util.ArrayList;
import java.util.List;

import net.lax1dude.eaglercraft.v1_8.EagRuntime;
import net.lax1dude.eaglercraft.v1_8.internal.buffer.ByteBuffer;
import net.lax1dude.eaglercraft.v1_8.internal.buffer.IntBuffer;
import net.lax1dude.eaglercraft.v1_8.opengl.EaglercraftGPU;
import net.lax1dude.eaglercraft.v1_8.opengl.VertexFormat;
import net.lax1dude.eaglercraft.v1_8.opengl.WorldRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ViewFrustum;
import net.minecraft.client.renderer.chunk.CompiledChunk;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.client.renderer.culling.ClippingHelper;
import net.minecraft.client.renderer.culling.ClippingHelperImpl;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumWorldBlockLayer;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import reflex.client.feature.module.impl.pacing.chunk.ChunkSlideModule;

public class GpuTerrain {
    private static final int DRAW = 0x5E00;
    private static final int CLEAR = 0x5E01;
    private static final int RESET = 0x5E02;
    private static final int SECTIONS = 0x5E03;
    private static final int FRAME = 0x5E04;

    public static boolean on;

    private static SectionWalk walk;
    private static byte[] layers;
    private static boolean[] seen;
    private static IntBuffer sections;
    private static ByteBuffer frame;
    private static long startedAt;

    private static ViewFrustum view;
    private static boolean stale;
    private static int eyeX;
    private static int eyeY;
    private static int eyeZ;
    private static boolean caves;
    private static boolean sent;
    private static double cameraX;
    private static double cameraY;
    private static double cameraZ;
    private static int filled;

    private static final List<RenderChunk> tiles = new ArrayList<>();
    private static final List<RenderChunk> water = new ArrayList<>();
    private static final List<RenderChunk> found = new ArrayList<>();

    public static void start(int distance, boolean dynamicLights) {
        String name = EaglercraftGPU.glGetString(GL_RENDERER);
        on = name != null && name.startsWith("WebGPU") && !dynamicLights && !Shaders.on();
        view = null;
        tiles.clear();
        water.clear();
        found.clear();
        if (sections != null) {
            EagRuntime.freeIntBuffer(sections);
            sections = null;
        }
        if (!on) {
            walk = null;
            return;
        }
        int size = (distance * 2 + 1) * (distance * 2 + 1) * 16;
        walk = new SectionWalk(distance);
        layers = new byte[size];
        seen = new boolean[size];
        sections = EagRuntime.allocateIntBuffer(size * 4);
        if (frame == null) {
            frame = EagRuntime.allocateByteBuffer(160);
        }
        startedAt = Minecraft.getSystemTime();
        stale = true;
        _wglDrawArrays(RESET, size, 1);
    }

    public static void upload(RenderChunk chunk, EnumWorldBlockLayer layer, WorldRenderer renderer) {
        int count = renderer.getVertexCount();
        if (count == 0 || layer.ordinal() > EnumWorldBlockLayer.TRANSLUCENT.ordinal()) {
            clear(chunk.index, layer);
            return;
        }
        ByteBuffer data = renderer.getByteBuffer();
        data.position(0).limit(count * VertexFormat.BLOCK.attribStride);
        _wglBufferSubData(DRAW, chunk.index << 3 | layer.ordinal(), data);
        layers[chunk.index] |= (byte) (1 << layer.ordinal());
        renderer.reset();
    }

    public static void clear(int index, EnumWorldBlockLayer layer) {
        int bit = 1 << layer.ordinal();
        if ((layers[index] & bit) != 0) {
            layers[index] &= (byte) ~bit;
            _wglDrawArrays(CLEAR, index << 3 | layer.ordinal(), 1);
        }
    }

    public static void drop(int index) {
        stale = true;
        if (layers[index] != 0) {
            for (int i = 0; i < 4; i++) {
                clear(index, EnumWorldBlockLayer._VALUES[i]);
            }
        }
    }

    public static void changed() {
        stale = true;
    }

    public static boolean camera(double x, double y, double z, BlockPos eye, boolean seeThrough) {
        cameraX = x;
        cameraY = y;
        cameraZ = z;
        sent = false;
        return stale || eye.getX() != eyeX || eye.getY() != eyeY || eye.getZ() != eyeZ || seeThrough == caves;
    }

    public static void look(ViewFrustum frustum, BlockPos eye, boolean closed, boolean seeThrough) {
        view = frustum;
        eyeX = eye.getX();
        eyeY = eye.getY();
        eyeZ = eye.getZ();
        caves = !seeThrough;
        stale = false;
        walk.run(view, eyeX, eyeY, eyeZ, closed, caves);

        for (int i = 0; i < seen.length; i++) {
            seen[i] = false;
            sections.put(i * 4 + 3, 0);
        }
        tiles.clear();
        water.clear();
        filled = 0;
        for (int i = 0; i < walk.count; i++) {
            RenderChunk chunk = walk.order[i];
            CompiledChunk built = chunk.getCompiledChunk();
            seen[chunk.index] = true;
            if (built.isEmpty()) {
                continue;
            }
            filled++;
            BlockPos place = chunk.getPosition();
            int at = chunk.index * 4;
            sections.put(at, place.getX());
            sections.put(at + 1, place.getY());
            sections.put(at + 2, place.getZ());
            sections.put(at + 3, (int) (chunk.builtAt - startedAt) << 1 | 1);
            if (!built.getTileEntities().isEmpty()) {
                tiles.add(chunk);
            }
            if (built.isLayerStarted(EnumWorldBlockLayer.TRANSLUCENT)) {
                water.add(chunk);
            }
        }
        sections.position(0).limit(sections.capacity());
        _wglBufferSubData(SECTIONS, 0, sections);
    }

    public static List<RenderChunk> outdated(ICamera camera) {
        found.clear();
        for (int i = 0; i < walk.count; i++) {
            RenderChunk chunk = walk.order[i];
            if (chunk.isNeedsUpdate() && camera.isBoundingBoxInFrustum(chunk.boundingBox)) {
                found.add(chunk);
            }
        }
        return found;
    }

    public static List<RenderChunk> crowded(World world, ICamera camera) {
        found.clear();
        List<Entity> entities = world.loadedEntityList;
        for (int i = 0, l = entities.size(); i < l; i++) {
            Entity entity = entities.get(i);
            if (entity.addedToChunk) {
                add(view.renderChunks[slot(entity.chunkCoordX, MathHelper.clamp_int(entity.chunkCoordY, 0, 15), entity.chunkCoordZ)], entity, camera);
            }
        }
        for (int i = 0, l = tiles.size(); i < l; i++) {
            add(tiles.get(i), null, camera);
        }
        for (int i = 0, l = found.size(); i < l; i++) {
            seen[found.get(i).index] = true;
        }
        return found;
    }

    private static void add(RenderChunk chunk, Entity entity, ICamera camera) {
        if (!seen[chunk.index]) {
            return;
        }
        BlockPos place = chunk.getPosition();
        if (entity != null && (place.getX() >> 4 != entity.chunkCoordX || place.getZ() >> 4 != entity.chunkCoordZ)) {
            return;
        }
        if (camera.isBoundingBoxInFrustum(chunk.boundingBox)) {
            seen[chunk.index] = false;
            found.add(chunk);
        }
    }

    private static int slot(int x, int y, int z) {
        int side = walk.side;
        return (Math.floorMod(z, side) * 16 + y) * side + Math.floorMod(x, side);
    }

    public static List<RenderChunk> water() {
        return water;
    }

    public static int filled() {
        return filled;
    }

    public static void draw(EnumWorldBlockLayer layer) {
        if (view == null) {
            return;
        }
        if (!sent) {
            sent = true;
            send();
        }
        EaglercraftGPU.prepare(VertexFormat.BLOCK.eaglercraftAttribBits);
        _wglDrawArrays(DRAW, layer.ordinal(), 1);
    }

    private static void send() {
        ClippingHelper helper = ClippingHelperImpl.getInstance();
        float[] m = helper.modelviewMatrix;
        int x = MathHelper.floor_double(cameraX);
        int y = MathHelper.floor_double(cameraY);
        int z = MathHelper.floor_double(cameraZ);

        frame.clear();
        for (float[] plane : helper.frustum) {
            for (float value : plane) {
                frame.putFloat(value);
            }
        }
        frame.putInt(x).putInt(y).putInt(z).putInt(0);
        frame.putFloat((float) (cameraX - x)).putFloat((float) (cameraY - y)).putFloat((float) (cameraZ - z)).putFloat(0);
        frame.putFloat(-(m[0] * m[12] + m[1] * m[13] + m[2] * m[14]));
        frame.putFloat(-(m[4] * m[12] + m[5] * m[13] + m[6] * m[14]));
        frame.putFloat(-(m[8] * m[12] + m[9] * m[13] + m[10] * m[14]));
        frame.putFloat(0);
        frame.putInt(0).putInt(0).putInt((int) (Minecraft.getSystemTime() - startedAt)).putInt(ChunkSlideModule.on() ? 1 : 0);
        frame.flip();
        _wglBufferSubData(FRAME, 0, frame);
    }
}
