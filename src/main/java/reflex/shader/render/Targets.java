/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.render;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import net.lax1dude.eaglercraft.v1_8.internal.IFramebufferGL;
import net.lax1dude.eaglercraft.v1_8.internal.ITextureGL;

import static net.lax1dude.eaglercraft.v1_8.internal.PlatformOpenGL.*;
import static net.lax1dude.eaglercraft.v1_8.opengl.RealOpenGLEnums.*;

public class Targets {
    public static final int FRAMEBUFFER = 0x8D40;
    private static final int READ = 0x8CA8;
    private static final int DRAW = 0x8CA9;
    private static final int COLOR = 0x8CE0;
    private static final int DEPTH = 0x8D00;
    private static final int DEPTH_24 = 0x81A6;

    public final int width;
    public final int height;
    private final int count;

    private final ITextureGL[][] colors;
    private final int[] formats;
    private final boolean[] mips;
    private final boolean[] flipped;
    private final ITextureGL[] depths = new ITextureGL[3];
    private final IFramebufferGL[] depthOnly = new IFramebufferGL[3];
    private final Map<String, IFramebufferGL> framebuffers = new HashMap<>();

    public Targets(int width, int height, int[] formats, boolean[] mips, int depthCount) {
        this.width = width;
        this.height = height;
        this.formats = formats;
        this.mips = mips;
        this.count = formats.length;
        this.colors = new ITextureGL[count][2];
        this.flipped = new boolean[count];
        for (int i = 0; i < depthCount; i++) {
            depths[i] = _wglGenTextures();
            _wglBindTexture(GL_TEXTURE_2D, depths[i]);
            _wglTexStorage2D(GL_TEXTURE_2D, 1, DEPTH_24, width, height);
            edges(GL_NEAREST, GL_NEAREST);
            depthOnly[i] = _wglCreateFramebuffer();
            _wglBindFramebuffer(FRAMEBUFFER, depthOnly[i]);
            _wglFramebufferTexture2D(FRAMEBUFFER, DEPTH, GL_TEXTURE_2D, depths[i], 0);
        }
    }

    private static void edges(int min, int mag) {
        _wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        _wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        _wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, min);
        _wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, mag);
    }

    public ITextureGL color(int index, boolean other) {
        if (index < 0 || index >= count) {
            return null;
        }
        int side = flipped[index] != other ? 1 : 0;
        if (colors[index][side] == null) {
            ITextureGL made = _wglGenTextures();
            _wglBindTexture(GL_TEXTURE_2D, made);
            int levels = mips[index] ? 32 - Integer.numberOfLeadingZeros(Math.max(width, height)) : 1;
            _wglTexStorage2D(GL_TEXTURE_2D, levels, formats[index], width, height);
            int filter = Formats.smooth(formats[index]) ? GL_LINEAR : GL_NEAREST;
            edges(mips[index] && filter == GL_LINEAR ? GL_LINEAR_MIPMAP_LINEAR : filter, filter);
            colors[index][side] = made;
        }
        return colors[index][side];
    }

    public ITextureGL depth(int index) {
        return depths[index];
    }

    public boolean mipped(int index) {
        return index < count && mips[index];
    }

    public boolean whole(int index) {
        return Formats.whole(formats[index]);
    }

    public int count() {
        return count;
    }

    public void flip(int index) {
        flipped[index] = !flipped[index];
    }

    public void bind(int[] buffers, boolean other, boolean withDepth) {
        StringBuilder name = new StringBuilder(withDepth ? "d" : "n");
        for (int buffer : buffers) {
            if (buffer < count) {
                color(buffer, other);
                name.append(buffer).append(flipped[buffer] != other ? 'b' : 'a');
            } else {
                name.append("x-");
            }
        }
        IFramebufferGL framebuffer = framebuffers.get(name.toString());
        if (framebuffer != null) {
            _wglBindFramebuffer(FRAMEBUFFER, framebuffer);
            return;
        }
        framebuffer = _wglCreateFramebuffer();
        framebuffers.put(name.toString(), framebuffer);
        _wglBindFramebuffer(FRAMEBUFFER, framebuffer);
        int[] list = new int[Math.max(1, buffers.length)];
        for (int i = 0; i < buffers.length; i++) {
            if (buffers[i] < count) {
                _wglFramebufferTexture2D(FRAMEBUFFER, COLOR + i, GL_TEXTURE_2D, color(buffers[i], other), 0);
                list[i] = COLOR + i;
            }
        }
        if (withDepth) {
            _wglFramebufferTexture2D(FRAMEBUFFER, DEPTH, GL_TEXTURE_2D, depths[0], 0);
        }
        _wglDrawBuffers(list);
    }

    public void bindDepth() {
        _wglBindFramebuffer(FRAMEBUFFER, depthOnly[0]);
    }

    public void copyDepth(int to) {
        if (depths[to] == null) {
            return;
        }
        _wglBindFramebuffer(READ, depthOnly[0]);
        _wglBindFramebuffer(DRAW, depthOnly[to]);
        _wglBlitFramebuffer(0, 0, width, height, 0, 0, width, height, GL_DEPTH_BUFFER_BIT, GL_NEAREST);
        _wglBindFramebuffer(FRAMEBUFFER, null);
    }

    public void delete() {
        for (ITextureGL[] pair : colors) {
            for (ITextureGL texture : pair) {
                if (texture != null) {
                    _wglDeleteTextures(texture);
                }
            }
        }
        for (int i = 0; i < 3; i++) {
            if (depths[i] != null) {
                _wglDeleteTextures(depths[i]);
                _wglDeleteFramebuffer(depthOnly[i]);
            }
        }
        for (IFramebufferGL framebuffer : framebuffers.values()) {
            _wglDeleteFramebuffer(framebuffer);
        }
        Arrays.fill(depths, null);
    }
}
