/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package net.lax1dude.eaglercraft.v1_8.opengl;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.lax1dude.eaglercraft.v1_8.EagRuntime;
import net.lax1dude.eaglercraft.v1_8.internal.IProgramGL;
import net.lax1dude.eaglercraft.v1_8.internal.IShaderGL;
import net.lax1dude.eaglercraft.v1_8.internal.ITextureGL;
import net.lax1dude.eaglercraft.v1_8.internal.IUniformGL;
import net.lax1dude.eaglercraft.v1_8.internal.buffer.FloatBuffer;
import net.lax1dude.eaglercraft.v1_8.vector.Matrix4f;

import reflex.shader.glsl.Converter;
import reflex.shader.glsl.GlslException;
import reflex.shader.pack.ProgramSource;
import reflex.shader.render.Shaders;
import reflex.shader.render.Uniforms;

import static net.lax1dude.eaglercraft.v1_8.internal.PlatformOpenGL.*;
import static net.lax1dude.eaglercraft.v1_8.opengl.RealOpenGLEnums.*;

public class PackProgram {
    private static final int COMPARE_MODE = 0x884C;
    private static final int COMPARE_REFERENCE = 0x884E;
    private static final FloatBuffer matrix = EagRuntime.allocateFloatBuffer(16);
    private static final Matrix4f scaled = new Matrix4f();

    public final ProgramSource source;

    private IShaderGL fragment;
    private final Variant[] variants = new Variant[32];

    private static final class Slot {
        final String name;
        final String type;
        final IUniformGL place;
        float[] last;

        Slot(String name, String type, IUniformGL place) {
            this.name = name;
            this.type = type;
            this.place = place;
        }
    }

    private static final class Sampler {
        final String name;
        final String type;
        final int unit;

        Sampler(String name, String type, int unit) {
            this.name = name;
            this.type = type;
            this.unit = unit;
        }
    }

    private static final class Variant {
        IProgramGL program;
        final List<Slot> slots = new ArrayList<>();
        final List<Sampler> samplers = new ArrayList<>();
        final List<Sampler> maps = new ArrayList<>();
        int base = -1;
        int version = -1;

        IUniformGL model;
        IUniformGL projection;
        IUniformGL both;
        IUniformGL textureMatrix;
        IUniformGL lightMatrix;
        IUniformGL color;
        IUniformGL texture;
        IUniformGL light;
        IUniformGL normal;
        IUniformGL alpha;
        IUniformGL[] fog;

        int modelSerial = -1;
        int projectionSerial = -1;
        int textureSerial = -1;
        int fogSerial = -1;
        boolean near;
    }

    public PackProgram(ProgramSource source) {
        this.source = source;
    }

    private static IShaderGL compile(int type, String text, String name) {
        IShaderGL shader = _wglCreateShader(type);
        _wglShaderSource(shader, text);
        _wglCompileShader(shader);
        if (_wglGetShaderi(shader, GL_COMPILE_STATUS) != GL_TRUE) {
            String log = _wglGetShaderInfoLog(shader);
            _wglDeleteShader(shader);
            throw new GlslException(name + ": " + log);
        }
        return shader;
    }

    private Variant link(int bits) {
        if (fragment == null) {
            fragment = compile(GL_FRAGMENT_SHADER, source.fragmentText(), source.name + ".fsh");
        }
        IShaderGL vertex = compile(GL_VERTEX_SHADER, source.vertexText(bits), source.name + ".vsh");
        Variant made = new Variant();
        IProgramGL program = made.program = _wglCreateProgram();
        _wglAttachShader(program, vertex);
        _wglAttachShader(program, fragment);
        int at = 0;
        _wglBindAttribLocation(program, at++, "a_position3f");
        if ((bits & ProgramSource.COLOR) != 0) {
            _wglBindAttribLocation(program, at++, "a_color4f");
        }
        if ((bits & ProgramSource.TEXTURE) != 0) {
            _wglBindAttribLocation(program, at++, "a_texture2f");
        }
        if ((bits & ProgramSource.NORMAL) != 0) {
            _wglBindAttribLocation(program, at++, "a_normal4f");
        }
        if ((bits & ProgramSource.LIGHT) != 0) {
            _wglBindAttribLocation(program, at, "a_lightmap2f");
        }
        if ((bits & ProgramSource.EXTRA) != 0) {
            _wglBindAttribLocation(program, 10, "a_entity4f");
            _wglBindAttribLocation(program, 11, "a_middle2f");
            _wglBindAttribLocation(program, 12, "a_tangent4f");
        }
        _wglLinkProgram(program);
        _wglDetachShader(program, vertex);
        _wglDetachShader(program, fragment);
        _wglDeleteShader(vertex);
        if (_wglGetProgrami(program, GL_LINK_STATUS) != GL_TRUE) {
            String log = _wglGetProgramInfoLog(program);
            _wglDeleteProgram(program);
            throw new GlslException(source.name + ": " + log);
        }
        EaglercraftGPU.bindGLShaderProgram(program);
        int unit = 2;
        for (Map.Entry<String, String> entry : source.uniforms.entrySet()) {
            String name = entry.getKey();
            String type = entry.getValue();
            if (name.equals("centerDepthSmooth")) {
                name = "x_CenterDepth";
                type = "sampler2D";
            }
            IUniformGL place = _wglGetUniformLocation(program, name.startsWith("x_") ? name : Converter.label(name));
            if (place == null) {
                continue;
            }
            if (type.indexOf("sampler") >= 0) {
                int fixed = Shaders.unit(source.name, name);
                int use = fixed >= 0 ? fixed : Math.min(unit++, 15);
                _wglUniform1i(place, use);
                if (fixed < 0) {
                    boolean map = name.equals("normals") || name.equals("specular");
                    (map ? made.maps : made.samplers).add(new Sampler(name, type, use));
                }
            } else {
                made.slots.add(new Slot(name, type, place));
            }
        }
        made.model = _wglGetUniformLocation(program, "x_ModelViewMatrix");
        made.projection = _wglGetUniformLocation(program, "x_ProjectionMatrix");
        made.both = _wglGetUniformLocation(program, "x_ModelViewProjectionMatrix");
        made.textureMatrix = _wglGetUniformLocation(program, "x_TextureMatrix[0]");
        made.lightMatrix = _wglGetUniformLocation(program, "x_TextureMatrix[1]");
        made.color = _wglGetUniformLocation(program, "x_ColorNow");
        made.texture = _wglGetUniformLocation(program, "x_TextureNow");
        made.light = _wglGetUniformLocation(program, "x_LightNow");
        made.normal = _wglGetUniformLocation(program, "x_NormalNow");
        made.alpha = _wglGetUniformLocation(program, "x_AlphaRef");
        IUniformGL color = _wglGetUniformLocation(program, "x_Fog.color");
        made.fog = new IUniformGL[] { color, _wglGetUniformLocation(program, "x_Fog.density"), _wglGetUniformLocation(program, "x_Fog.start"),
                _wglGetUniformLocation(program, "x_Fog.end"), _wglGetUniformLocation(program, "x_Fog.scale") };
        if (made.lightMatrix != null) {
            matrix.clear();
            matrix.put(new float[] { 1 / 256.0f, 0, 0, 0, 0, 1 / 256.0f, 0, 0, 0, 0, 1 / 256.0f, 0, 1 / 32.0f, 1 / 32.0f, 1 / 32.0f, 1 });
            matrix.flip();
            _wglUniformMatrix4fv(made.lightMatrix, false, matrix);
        }
        return made;
    }

    public IProgramGL use(int bits) {
        Variant variant = variants[bits];
        if (variant == null) {
            variant = variants[bits] = link(bits);
            Shaders.rebind();
        }
        EaglercraftGPU.bindGLShaderProgram(variant.program);
        boolean fresh = Shaders.binds(this, bits);
        if (fresh) {
            for (int i = 0, l = variant.samplers.size(); i < l; i++) {
                Sampler sampler = variant.samplers.get(i);
                ITextureGL texture = Shaders.texture(this, sampler.name, sampler.type);
                int target = sampler.type.contains("3D") ? GL_TEXTURE_3D : GL_TEXTURE_2D;
                _wglActiveTexture(GL_TEXTURE0 + sampler.unit);
                _wglBindTexture(target, texture);
                GlStateManager.boundTexture[sampler.unit] = -1;
                if (texture != null && Shaders.depth(sampler.name)) {
                    boolean compares = sampler.type.endsWith("Shadow");
                    int filter = compares ? GL_LINEAR : GL_NEAREST;
                    _wglTexParameteri(target, COMPARE_MODE, compares ? COMPARE_REFERENCE : 0);
                    _wglTexParameteri(target, GL_TEXTURE_MIN_FILTER, filter);
                    _wglTexParameteri(target, GL_TEXTURE_MAG_FILTER, filter);
                }
            }
            _wglActiveTexture(GL_TEXTURE0 + GlStateManager.activeTexture);
        }
        if (!variant.maps.isEmpty() && (fresh || variant.base != GlStateManager.boundTexture[0])) {
            variant.base = GlStateManager.boundTexture[0];
            for (int i = 0, l = variant.maps.size(); i < l; i++) {
                Sampler sampler = variant.maps.get(i);
                ITextureGL texture = Shaders.texture(this, sampler.name, sampler.type);
                _wglActiveTexture(GL_TEXTURE0 + sampler.unit);
                _wglBindTexture(GL_TEXTURE_2D, texture);
                GlStateManager.boundTexture[sampler.unit] = -1;
            }
            _wglActiveTexture(GL_TEXTURE0 + GlStateManager.activeTexture);
        }
        state(variant);
        Uniforms uniforms = Shaders.uniforms;
        if (variant.version != uniforms.version) {
            variant.version = uniforms.version;
            for (int i = 0, l = variant.slots.size(); i < l; i++) {
                Slot slot = variant.slots.get(i);
                float[] value = uniforms.get(slot.name);
                if (value != null && value != slot.last) {
                    slot.last = value;
                    put(slot, value);
                }
            }
        }
        return variant.program;
    }

    private static void put(Slot slot, float[] v) {
        switch (slot.type) {
        case "float":
            _wglUniform1f(slot.place, v[0]);
            break;
        case "vec2":
            _wglUniform2f(slot.place, v[0], v.length > 1 ? v[1] : 0);
            break;
        case "vec3":
            _wglUniform3f(slot.place, v[0], v.length > 1 ? v[1] : 0, v.length > 2 ? v[2] : 0);
            break;
        case "vec4":
            _wglUniform4f(slot.place, v[0], v.length > 1 ? v[1] : 0, v.length > 2 ? v[2] : 0, v.length > 3 ? v[3] : 0);
            break;
        case "int":
        case "bool":
            _wglUniform1i(slot.place, (int) v[0]);
            break;
        case "ivec2":
            _wglUniform2i(slot.place, (int) v[0], v.length > 1 ? (int) v[1] : 0);
            break;
        case "ivec3":
            _wglUniform3i(slot.place, (int) v[0], v.length > 1 ? (int) v[1] : 0, v.length > 2 ? (int) v[2] : 0);
            break;
        case "ivec4":
            _wglUniform4i(slot.place, (int) v[0], v.length > 1 ? (int) v[1] : 0, v.length > 2 ? (int) v[2] : 0, v.length > 3 ? (int) v[3] : 0);
            break;
        case "mat4":
            if (v.length == 16) {
                matrix.clear();
                matrix.put(v);
                matrix.flip();
                _wglUniformMatrix4fv(slot.place, false, matrix);
            }
            break;
        case "mat3":
            if (v.length == 16) {
                matrix.clear();
                matrix.put(new float[] { v[0], v[1], v[2], v[4], v[5], v[6], v[8], v[9], v[10] });
                matrix.flip();
                _wglUniformMatrix3fv(slot.place, false, matrix);
            }
            break;
        default:
        }
    }

    private static void put(IUniformGL place, Matrix4f value) {
        if (place != null) {
            matrix.clear();
            value.store(matrix);
            matrix.flip();
            _wglUniformMatrix4fv(place, false, matrix);
        }
    }

    private static Matrix4f projection() {
        Matrix4f plain = GlStateManager.projectionMatrixStack[GlStateManager.projectionMatrixStackPointer];
        if (!Shaders.hand()) {
            return plain;
        }
        scaled.load(plain);
        scaled.m02 *= 0.125f;
        scaled.m12 *= 0.125f;
        scaled.m22 *= 0.125f;
        scaled.m32 *= 0.125f;
        return scaled;
    }

    private static void state(Variant v) {
        int model = GlStateManager.modelMatrixStackPointer;
        int modelSerial = GlStateManager.modelMatrixStackAccessSerial[model];
        int projection = GlStateManager.projectionMatrixStackPointer;
        int projectionSerial = GlStateManager.projectionMatrixStackAccessSerial[projection];
        boolean near = Shaders.hand();
        boolean moved = v.modelSerial != modelSerial;
        boolean turned = v.projectionSerial != projectionSerial || v.near != near;
        if (moved) {
            v.modelSerial = modelSerial;
            put(v.model, GlStateManager.modelMatrixStack[model]);
        }
        if (turned) {
            v.projectionSerial = projectionSerial;
            v.near = near;
            put(v.projection, projection());
        }
        if ((moved || turned) && v.both != null) {
            put(v.both, Matrix4f.mul(projection(), GlStateManager.modelMatrixStack[model], new Matrix4f()));
        }
        if (v.textureMatrix != null) {
            int texture = GlStateManager.textureMatrixStackPointer[0];
            int serial = GlStateManager.textureMatrixStackAccessSerial[0][texture];
            if (v.textureSerial != serial) {
                v.textureSerial = serial;
                put(v.textureMatrix, GlStateManager.textureMatrixStack[0][texture]);
            }
        }
        if (v.color != null) {
            _wglUniform4f(v.color, GlStateManager.stateColorR, GlStateManager.stateColorG, GlStateManager.stateColorB, GlStateManager.stateColorA);
        }
        if (v.texture != null) {
            _wglUniform2f(v.texture, GlStateManager.textureCoordsX[0], GlStateManager.textureCoordsY[0]);
        }
        if (v.light != null) {
            _wglUniform2f(v.light, GlStateManager.textureCoordsX[1], GlStateManager.textureCoordsY[1]);
        }
        if (v.normal != null) {
            _wglUniform3f(v.normal, GlStateManager.stateNormalX, GlStateManager.stateNormalY, GlStateManager.stateNormalZ);
        }
        if (v.alpha != null) {
            _wglUniform1f(v.alpha, Shaders.alpha(GlStateManager.stateAlphaTest ? GlStateManager.stateAlphaTestRef : -1));
        }
        if (v.fogSerial != GlStateManager.stateFogSerial) {
            v.fogSerial = GlStateManager.stateFogSerial;
            if (v.fog[0] != null) {
                _wglUniform4f(v.fog[0], GlStateManager.stateFogColorR, GlStateManager.stateFogColorG, GlStateManager.stateFogColorB, 1);
            }
            float range = GlStateManager.stateFogEnd - GlStateManager.stateFogStart;
            float[] values = { 0, GlStateManager.stateFogDensity, GlStateManager.stateFogStart, GlStateManager.stateFogEnd, range == 0 ? 0 : 1 / range };
            for (int i = 1; i < 5; i++) {
                if (v.fog[i] != null) {
                    _wglUniform1f(v.fog[i], values[i]);
                }
            }
        }
    }

    public void delete() {
        for (int i = 0; i < variants.length; i++) {
            if (variants[i] != null) {
                _wglDeleteProgram(variants[i].program);
                variants[i] = null;
            }
        }
        if (fragment != null) {
            _wglDeleteShader(fragment);
            fragment = null;
        }
    }

    public static float[] model() {
        return copy(GlStateManager.modelMatrixStack[GlStateManager.modelMatrixStackPointer]);
    }

    public static float[] projected() {
        return copy(GlStateManager.projectionMatrixStack[GlStateManager.projectionMatrixStackPointer]);
    }

    private static float[] copy(Matrix4f from) {
        return new float[] { from.m00, from.m01, from.m02, from.m03, from.m10, from.m11, from.m12, from.m13, from.m20, from.m21, from.m22,
                from.m23, from.m30, from.m31, from.m32, from.m33 };
    }

    public static void load(float[] value) {
        matrix.clear();
        matrix.put(value);
        matrix.flip();
        Matrix4f made = new Matrix4f();
        made.load(matrix);
        GlStateManager.loadIdentity();
        GlStateManager.multMatrix(made);
    }

    public static float[] fogColor() {
        return new float[] { GlStateManager.stateFogColorR, GlStateManager.stateFogColorG, GlStateManager.stateFogColorB };
    }

    public static float[] fog() {
        return new float[] { GlStateManager.stateFog ? GlStateManager.stateFogEXP ? 2048 : 9729 : 0, GlStateManager.stateFogDensity,
                GlStateManager.stateFogStart, GlStateManager.stateFogEnd };
    }

    public static float[] tint() {
        if (!GlStateManager.stateEnableShaderBlendColor) {
            return null;
        }
        float amount = 1 - GlStateManager.stateShaderBlendSrcColorR;
        float red = GlStateManager.stateShaderBlendAddColorR;
        float green = GlStateManager.stateShaderBlendAddColorG;
        float blue = GlStateManager.stateShaderBlendAddColorB;
        if (amount <= 0) {
            amount = Math.max(red, Math.max(green, blue));
        }
        return amount <= 0 ? null : new float[] { Math.min(1, red / amount), Math.min(1, green / amount), Math.min(1, blue / amount), Math.min(1, amount) };
    }

    public static void blend(int[] force) {
        if (force == null) {
            if (GlStateManager.stateBlend && GlStateManager.stateGlobalBlend) {
                _wglEnable(GL_BLEND);
            } else {
                _wglDisable(GL_BLEND);
            }
            int from = GlStateManager.stateBlendSRC;
            int to = GlStateManager.stateBlendDST;
            GlStateManager.stateBlendSRC = -1;
            GlStateManager.stateBlendDST = -1;
            if (from != -1) {
                GlStateManager.tryBlendFuncSeparate(from & 0xFFFF, to & 0xFFFF, from >> 16 & 0xFFFF, to >> 16 & 0xFFFF);
            }
        } else if (force.length == 0) {
            _wglDisable(GL_BLEND);
        } else {
            _wglEnable(GL_BLEND);
            _wglBlendFuncSeparate(force[0], force[1], force[2], force[3]);
        }
    }

    public static void forget() {
        for (int i = 2; i < 16; i++) {
            GlStateManager.boundTexture[i] = -1;
        }
        EaglercraftGPU.clearCurrentBinding(EaglercraftGPU.CLEAR_BINDING_SHADER_PROGRAM);
    }
}
