/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.perf;

import static net.lax1dude.eaglercraft.v1_8.internal.PlatformOpenGL.*;
import static net.lax1dude.eaglercraft.v1_8.opengl.RealOpenGLEnums.*;

import com.replaymod.render.hooks.EntityRendererHandler;

import net.lax1dude.eaglercraft.v1_8.internal.IFramebufferGL;
import net.lax1dude.eaglercraft.v1_8.internal.IRenderbufferGL;
import net.lax1dude.eaglercraft.v1_8.internal.buffer.ByteBuffer;
import net.lax1dude.eaglercraft.v1_8.opengl.EaglercraftGPU;
import net.lax1dude.eaglercraft.v1_8.opengl.GlStateManager;
import net.lax1dude.eaglercraft.v1_8.opengl.WorldRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import reflex.client.feature.module.impl.scale.RenderScaleModule;

public class ScaledWorld {
    private static final int FRAMEBUFFER = 0x8D40;
    private static final int RENDERBUFFER = 0x8D41;
    private static final int COLOR = 0x8CE0;
    private static final int DEPTH = 0x8D00;
    private static final int DEPTH_STENCIL = 0x821A;
    private static final int DEPTH_32F = 0x8CAC;
    private static final int DEPTH_24_STENCIL_8 = 0x84F9;

    private static IFramebufferGL framebuffer;
    private static IRenderbufferGL depth;
    private static int texture;
    private static int width;
    private static int height;

    private static boolean active;
    private static int fullWidth;
    private static int fullHeight;

    public static IFramebufferGL target() {
        return active ? framebuffer : null;
    }

    public static void begin() {
        Minecraft mc = Minecraft.getMinecraft();
        double scale = RenderScaleModule.scale();
        if (scale == 1 || mc.gameSettings.shaders || EntityRendererHandler.isExporting()) {
            return;
        }
        fullWidth = mc.displayWidth;
        fullHeight = mc.displayHeight;
        resize(Math.max(1, (int) Math.round(fullWidth * scale)), Math.max(1, (int) Math.round(fullHeight * scale)));
        mc.displayWidth = width;
        mc.displayHeight = height;
        active = true;
        _wglBindFramebuffer(FRAMEBUFFER, framebuffer);
    }

    public static void end() {
        if (!active) {
            return;
        }
        active = false;
        Minecraft mc = Minecraft.getMinecraft();
        mc.displayWidth = fullWidth;
        mc.displayHeight = fullHeight;
        _wglBindFramebuffer(FRAMEBUFFER, null);
        GlStateManager.viewport(0, 0, fullWidth, fullHeight);
        draw();
    }

    private static void resize(int newWidth, int newHeight) {
        if (framebuffer == null) {
            framebuffer = _wglCreateFramebuffer();
            depth = _wglCreateRenderbuffer();
            texture = GlStateManager.generateTexture();
        }
        if (width == newWidth && height == newHeight) {
            return;
        }
        boolean old = EaglercraftGPU.checkOpenGLESVersion() == 200;
        boolean first = width == 0;
        width = newWidth;
        height = newHeight;
        GlStateManager.bindTexture(texture);
        EaglercraftGPU.glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, width, height, 0, GL_RGBA, GL_UNSIGNED_BYTE, (ByteBuffer) null);
        _wglBindRenderbuffer(RENDERBUFFER, depth);
        _wglRenderbufferStorage(RENDERBUFFER, old ? DEPTH_24_STENCIL_8 : DEPTH_32F, width, height);
        if (first) {
            _wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
            _wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
            _wglBindFramebuffer(FRAMEBUFFER, framebuffer);
            _wglFramebufferTexture2D(FRAMEBUFFER, COLOR, GL_TEXTURE_2D, EaglercraftGPU.getNativeTexture(texture), 0);
            _wglFramebufferRenderbuffer(FRAMEBUFFER, old ? DEPTH_STENCIL : DEPTH, RENDERBUFFER, depth);
        }
    }

    private static void draw() {
        GlStateManager.matrixMode(GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.matrixMode(GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.disableLighting();
        GlStateManager.disableFog();
        GlStateManager.disableDepth();
        GlStateManager.disableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        GlStateManager.depthMask(false);
        GlStateManager.colorMask(true, true, true, true);
        GlStateManager.enableTexture2D();
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.bindTexture(texture);
        int filter = RenderScaleModule.sharp() ? GL_NEAREST : GL_LINEAR;
        _wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, filter);
        _wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, filter);

        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer quad = tessellator.getWorldRenderer();
        quad.begin(7, DefaultVertexFormats.POSITION_TEX);
        quad.pos(-1, -1, 0).tex(0, 0).endVertex();
        quad.pos(1, -1, 0).tex(1, 0).endVertex();
        quad.pos(1, 1, 0).tex(1, 1).endVertex();
        quad.pos(-1, 1, 0).tex(0, 1).endVertex();
        tessellator.draw();

        GlStateManager.depthMask(true);
        GlStateManager.enableCull();
        GlStateManager.enableAlpha();
        GlStateManager.enableDepth();
        GlStateManager.matrixMode(GL_PROJECTION);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL_MODELVIEW);
        GlStateManager.popMatrix();
    }
}
