/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package net.lax1dude.eaglercraft.v1_8.opengl;

import static net.lax1dude.eaglercraft.v1_8.internal.PlatformOpenGL.*;
import static net.lax1dude.eaglercraft.v1_8.opengl.RealOpenGLEnums.*;

import net.lax1dude.eaglercraft.v1_8.internal.buffer.ByteBuffer;

public class VertexPage {
    public static final int SIZE = 65532;

    private final DisplayList list = new DisplayList();

    public VertexPage() {
        list.vertexArray = EaglercraftGPU.createGLVertexArray();
        list.vertexBuffer = EaglercraftGPU.createGLArrayBuffer();
        list.attribs = VertexFormat.BLOCK.eaglercraftAttribBits;
        EaglercraftGPU.bindVAOGLArrayBufferNow(list.vertexBuffer);
        _wglBufferData(GL_ARRAY_BUFFER, SIZE * VertexFormat.BLOCK.attribStride, GL_STATIC_DRAW);
        FixedFunctionPipeline.setupDisplayList(list);
        EaglercraftGPU.attachQuad16EmulationBuffer(true);
    }

    public void write(int start, ByteBuffer data) {
        EaglercraftGPU.bindVAOGLArrayBufferNow(list.vertexBuffer);
        _wglBufferSubData(GL_ARRAY_BUFFER, start * VertexFormat.BLOCK.attribStride, data);
    }

    public void draw(int[] counts, int[] offsets, int draws) {
        FixedFunctionPipeline pipeline = FixedFunctionPipeline.setupRenderDisplayList(list.attribs).update();
        EaglercraftGPU.bindGLVertexArray(list.vertexArray);
        pipeline.multiDrawElements(GL_TRIANGLES, counts, GL_UNSIGNED_SHORT, offsets, draws);
    }

    public void delete() {
        EaglercraftGPU.destroyGLVertexArray(list.vertexArray);
        EaglercraftGPU.destroyGLArrayBuffer(list.vertexBuffer);
    }
}
