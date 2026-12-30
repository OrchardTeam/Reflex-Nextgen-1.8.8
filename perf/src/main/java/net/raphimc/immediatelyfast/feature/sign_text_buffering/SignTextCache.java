/*
 * This file is part of ImmediatelyFast - https://github.com/RaphiMC/ImmediatelyFast
 * Copyright (C) 2023-2026 RK_01/RaphiMC and contributors
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package net.raphimc.immediatelyfast.feature.sign_text_buffering;

import net.lax1dude.eaglercraft.v1_8.EagRuntime;
import net.lax1dude.eaglercraft.v1_8.opengl.GlStateManager;
import net.lax1dude.eaglercraft.v1_8.opengl.WorldRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiUtilRenderComponents;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.util.IChatComponent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import static net.lax1dude.eaglercraft.v1_8.opengl.RealOpenGLEnums.*;

public class SignTextCache {
    private static final int EXPIRE_AFTER_ACCESS = 5000;
    private static final int MAX_PER_FRAME = 16;
    private static final int LINE_HEIGHT = 10;

    public static boolean enabled;

    private static SignTextCache instance;

    private final SignAtlasRenderTarget signAtlasRenderTarget = new SignAtlasRenderTarget();
    private final Map<TileEntitySign, SignText> slotCache = new HashMap<>();
    private final List<SignText> waiting = new ArrayList<>();
    private long nextCleanup;

    public static boolean render(TileEntitySign sign, IChatComponent[] lines) {
        if (!enabled || sign.lineBeingEdited >= 0) {
            return false;
        }
        if (instance == null) {
            instance = new SignTextCache();
        }
        return instance.renderBufferedSignText(sign, lines);
    }

    public static void prepare() {
        if (instance != null) {
            instance.renderWaiting();
        }
    }

    public static void clearCache() {
        if (instance != null) {
            instance.slotCache.clear();
            instance.waiting.clear();
            instance.signAtlasRenderTarget.clear();
        }
    }

    private boolean renderBufferedSignText(TileEntitySign sign, IChatComponent[] lines) {
        SignText text = this.slotCache.get(sign);
        if (text == null || !text.matches(lines)) {
            if (text != null && text.slot != null) {
                text.slot.markFree();
            }
            if (text != null) {
                this.waiting.remove(text);
            }
            text = new SignText(lines);
            this.slotCache.put(sign, text);
            if (text.shouldCache) {
                this.waiting.add(text);
            }
        }
        text.lastAccess = EagRuntime.steadyTimeMillis();
        if (text.empty) {
            return true;
        }
        if (text.slot == null) {
            return false;
        }

        final SignAtlasRenderTarget.Slot slot = text.slot;
        final double u0 = ((double) slot.x) / SignAtlasRenderTarget.ATLAS_SIZE;
        final double u1 = ((double) slot.x + slot.width) / SignAtlasRenderTarget.ATLAS_SIZE;
        final double v0 = 1D - ((double) slot.y) / SignAtlasRenderTarget.ATLAS_SIZE;
        final double v1 = 1D - ((double) slot.y + slot.height) / SignAtlasRenderTarget.ATLAS_SIZE;
        final double x0 = -slot.width / 2;
        final double x1 = x0 + slot.width;
        final double y0 = -lines.length * 5;
        final double y1 = y0 + slot.height;

        GlStateManager.bindTexture(this.signAtlasRenderTarget.getTextureId());
        GlStateManager.disableLighting();
        EntityRenderer.disableLightmapStatic();
        final Tessellator tessellator = Tessellator.getInstance();
        final WorldRenderer worldRenderer = tessellator.getWorldRenderer();
        worldRenderer.begin(GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        worldRenderer.pos(x0, y1, 0D).tex(u0, v1).endVertex();
        worldRenderer.pos(x1, y1, 0D).tex(u1, v1).endVertex();
        worldRenderer.pos(x1, y0, 0D).tex(u1, v0).endVertex();
        worldRenderer.pos(x0, y0, 0D).tex(u0, v0).endVertex();
        tessellator.draw();
        EntityRenderer.enableLightmapStatic();
        GlStateManager.enableLighting();
        return true;
    }

    private void renderWaiting() {
        final long now = EagRuntime.steadyTimeMillis();
        if (now >= this.nextCleanup) {
            this.nextCleanup = now + 1000;
            final Iterator<SignText> iterator = this.slotCache.values().iterator();
            while (iterator.hasNext()) {
                final SignText text = iterator.next();
                if (now - text.lastAccess > EXPIRE_AFTER_ACCESS) {
                    if (text.slot != null) {
                        text.slot.markFree();
                    }
                    this.waiting.remove(text);
                    iterator.remove();
                }
            }
        }
        if (this.waiting.isEmpty()) {
            return;
        }

        final Minecraft mc = Minecraft.getMinecraft();
        final FontRenderer font = mc.fontRendererObj;
        this.signAtlasRenderTarget.begin();
        GlStateManager.viewport(0, 0, SignAtlasRenderTarget.ATLAS_SIZE, SignAtlasRenderTarget.ATLAS_SIZE);
        GlStateManager.matrixMode(GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.ortho(0D, SignAtlasRenderTarget.ATLAS_SIZE, SignAtlasRenderTarget.ATLAS_SIZE, 0D, -1000D, 1000D);
        GlStateManager.matrixMode(GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.disableLighting();
        GlStateManager.disableFog();
        GlStateManager.disableDepth();
        GlStateManager.disableCull();
        GlStateManager.enableTexture2D();
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(GL_GREATER, 0.1F);
        GlStateManager.color(1F, 1F, 1F, 1F);

        for (int i = 0; i < MAX_PER_FRAME && !this.waiting.isEmpty(); i++) {
            final SignText text = this.waiting.remove(this.waiting.size() - 1);
            text.slot = this.signAtlasRenderTarget.findSlot(text.width, text.lines.length * LINE_HEIGHT);
            if (text.slot == null) {
                continue;
            }
            GlStateManager.disableBlend();
            GlStateManager.disableAlpha();
            GlStateManager.disableTexture2D();
            GlStateManager.color(0F, 0F, 0F, 0F);
            final Tessellator tessellator = Tessellator.getInstance();
            final WorldRenderer worldRenderer = tessellator.getWorldRenderer();
            worldRenderer.begin(GL_QUADS, DefaultVertexFormats.POSITION);
            worldRenderer.pos(text.slot.x, text.slot.y + text.slot.height, 0D).endVertex();
            worldRenderer.pos(text.slot.x + text.slot.width, text.slot.y + text.slot.height, 0D).endVertex();
            worldRenderer.pos(text.slot.x + text.slot.width, text.slot.y, 0D).endVertex();
            worldRenderer.pos(text.slot.x, text.slot.y, 0D).endVertex();
            tessellator.draw();
            GlStateManager.enableTexture2D();
            GlStateManager.enableAlpha();
            GlStateManager.color(1F, 1F, 1F, 1F);
            for (int j = 0; j < text.lines.length; j++) {
                if (text.text[j] != null) {
                    font.drawString(text.text[j], text.slot.x + text.slot.width / 2 - font.getStringWidth(text.text[j]) / 2,
                        text.slot.y + j * LINE_HEIGHT, 0);
                }
            }
        }

        GlStateManager.color(1F, 1F, 1F, 1F);
        GlStateManager.enableCull();
        GlStateManager.enableDepth();
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL_PROJECTION);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL_MODELVIEW);
        this.signAtlasRenderTarget.end();
        GlStateManager.viewport(0, 0, mc.displayWidth, mc.displayHeight);
    }

    private static class SignText {
        private final IChatComponent[] lines;
        private final String[] text;
        private final int width;
        private final boolean shouldCache;
        private final boolean empty;
        private SignAtlasRenderTarget.Slot slot;
        private long lastAccess;

        private SignText(IChatComponent[] lines) {
            final FontRenderer font = Minecraft.getMinecraft().fontRendererObj;
            this.lines = lines.clone();
            this.text = new String[lines.length];
            int width = 0;
            boolean plain = !font.getUnicodeFlag();
            for (int i = 0; i < lines.length; i++) {
                if (lines[i] == null) {
                    continue;
                }
                final List<IChatComponent> list = GuiUtilRenderComponents.func_178908_a(lines[i], 90, font, false, true);
                this.text[i] = list != null && list.size() > 0 ? list.get(0).getFormattedText() : "";
                width = Math.max(width, font.getStringWidth(this.text[i]));
                plain &= isPlain(this.text[i]);
            }
            this.empty = width == 0;
            this.width = (width + 5) / 4 * 4;
            this.shouldCache = plain && !this.empty;
        }

        private boolean matches(IChatComponent[] other) {
            for (int i = 0; i < this.lines.length; i++) {
                if (this.lines[i] != other[i]) {
                    return false;
                }
            }
            return true;
        }

        private static boolean isPlain(String text) {
            for (int i = 0; i < text.length(); i++) {
                final char c = text.charAt(i);
                if (c == '\u00a7' ? i + 1 < text.length() && text.charAt(i + 1) == 'k' : c > 126) {
                    return false;
                }
            }
            return true;
        }
    }
}
