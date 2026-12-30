/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.pack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import reflex.shader.glsl.Builtins;
import reflex.shader.glsl.Converted;
import reflex.shader.glsl.Converter;
import reflex.shader.glsl.Preprocessor;
import reflex.shader.glsl.Variable;

public class ProgramSource {
    public static final int TEXTURE = 1;
    public static final int COLOR = 2;
    public static final int NORMAL = 4;
    public static final int LIGHT = 8;
    public static final int EXTRA = 16;

    private static final String START = "#version 300 es\nprecision highp float;\nprecision highp int;\nprecision highp sampler2D;\n"
            + "precision highp sampler3D;\nprecision highp samplerCube;\nprecision highp sampler2DShadow;\nprecision highp sampler2DArray;\n"
            + "precision highp isampler2D;\nprecision highp usampler2D;\nprecision highp isampler3D;\nprecision highp usampler3D;\n";

    private static final String DEFAULT_VERTEX = "#version 120\nvarying vec2 texcoord;\nvarying vec2 lmcoord;\nvarying vec4 color;\n"
            + "void main() {\ngl_Position = ftransform();\ntexcoord = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;\n"
            + "lmcoord = (gl_TextureMatrix[1] * gl_MultiTexCoord1).xy;\ncolor = gl_Color;\n}\n";

    public final String name;
    public final Converted vertex;
    public final Converted fragment;
    public final int[] targets;
    public final Map<String, String> constants = new HashMap<>();
    public final Map<String, String> uniforms = new HashMap<>();
    public final boolean tests;

    public ProgramSource(String name, String vertexText, String fragmentText) {
        this(name, read(vertexText), read(fragmentText));
    }

    public ProgramSource(ShaderPack pack, int dimension, String name) {
        this(name, pack.source(dimension, name + ".vsh"), pack.source(dimension, name + ".fsh"));
    }

    private static Preprocessor read(String text) {
        Preprocessor made = new Preprocessor();
        made.run(text);
        return made;
    }

    private ProgramSource(String name, Preprocessor first, Preprocessor second) {
        this.name = name;
        this.tests = name.startsWith("gbuffers") || name.startsWith("shadow") && !name.startsWith("shadowcomp");
        if (first == null) {
            first = read(DEFAULT_VERTEX);
        }
        if (second == null) {
            second = read("#version 120\nvoid main() { gl_FragData[0] = vec4(0.0); }\n");
        }
        vertex = Converter.convert(first.tokens(), true);
        fragment = Converter.convert(second.tokens(), false);
        notes(first.notes());
        constants.putAll(vertex.constants);
        targets = targets(second.notes());
        notes(second.notes());
        constants.putAll(fragment.constants);
        for (Converted side : new Converted[] { vertex, fragment }) {
            for (Variable variable : side.uniforms.values()) {
                uniforms.put(variable.name, variable.type);
            }
        }
    }

    private void notes(String notes) {
        for (String line : notes.split("\u0003")) {
            int equals = line.indexOf('=');
            int from = line.indexOf("const ");
            if (from < 0 || equals < from) {
                continue;
            }
            String[] left = line.substring(from, equals).trim().split("\\s+");
            int end = line.indexOf(';', equals);
            if (left.length == 3 && end > 0) {
                constants.put(left[2], line.substring(equals + 1, end).trim());
            }
        }
    }

    private int[] targets(String notes) {
        int plain = notes.lastIndexOf("DRAWBUFFERS:");
        int listed = notes.lastIndexOf("RENDERTARGETS:");
        List<Integer> found = new ArrayList<>();
        if (listed > plain) {
            for (String part : until(notes, listed + 14).split(",")) {
                String number = part.trim();
                if (!number.isEmpty() && Character.isDigit(number.charAt(0))) {
                    found.add(Integer.parseInt(number.split("\\s")[0]));
                }
            }
        } else if (plain >= 0) {
            for (char c : until(notes, plain + 12).trim().toCharArray()) {
                if (c < '0' || c > '9') {
                    break;
                }
                found.add(c - '0');
            }
        } else if (name.startsWith("shadow")) {
            found.add(0);
            found.add(1);
        } else {
            int count = 1;
            for (Variable variable : fragment.targets) {
                count = Math.max(count, variable.location + 1);
            }
            for (int i = 0; i < Math.min(8, Math.max(count, fragment.targets.size())); i++) {
                found.add(i);
            }
        }
        int[] made = new int[Math.min(8, found.size())];
        for (int i = 0; i < made.length; i++) {
            made[i] = found.get(i);
        }
        return made;
    }

    private static String until(String text, int from) {
        int end = text.indexOf('\u0003', from);
        return end < 0 ? text.substring(from) : text.substring(from, end);
    }

    private static void shared(Converted side, StringBuilder text, StringBuilder start) {
        for (Variable variable : side.uniforms.values()) {
            String label = Converter.label(variable.name);
            if (variable.name.equals("centerDepthSmooth")) {
                text.append("uniform sampler2D x_CenterDepth;\nfloat ").append(label).append(";\n");
                start.append(label).append(" = texelFetch(x_CenterDepth, ivec2(0), 0).r;\n");
            } else {
                text.append("uniform ").append(declare(variable.type, label)).append(";\n");
            }
        }
        boolean model = side.builtins.contains("gl_NormalMatrix") || side.builtins.contains("gl_ModelViewMatrixInverse");
        for (String matrix : new String[] { "ModelViewMatrix", "ProjectionMatrix", "ModelViewProjectionMatrix" }) {
            boolean inverse = side.builtins.contains("gl_" + matrix + "Inverse");
            if (side.builtins.contains("gl_" + matrix) || inverse || model && matrix.equals("ModelViewMatrix")) {
                text.append("uniform mat4 x_").append(matrix).append(";\n");
            }
            if (inverse) {
                text.append("mat4 x_").append(matrix).append("Inverse;\n");
                start.append("x_").append(matrix).append("Inverse = inverse(x_").append(matrix).append(");\n");
            }
        }
        if (side.builtins.contains("gl_NormalMatrix")) {
            text.append("mat3 x_NormalMatrix;\n");
            start.append("x_NormalMatrix = transpose(inverse(mat3(x_ModelViewMatrix)));\n");
        }
        if (side.builtins.contains("gl_TextureMatrix")) {
            text.append("uniform mat4 x_TextureMatrix[2];\n");
        }
        if (side.builtins.contains("gl_Fog")) {
            text.append("struct FogState { vec4 color; float density; float start; float end; float scale; };\nuniform FogState x_Fog;\n");
        }
        for (String helper : side.helpers) {
            text.append(Builtins.helper(helper));
        }
    }

    private static String declare(String type, String name) {
        int from = type.indexOf('[');
        return from < 0 ? type + " " + name : type.substring(0, from) + " " + name + type.substring(from);
    }

    private static boolean whole(String type) {
        return type.startsWith("i") || type.startsWith("u");
    }

    private boolean passes(Variable take) {
        Variable give = vertex.gives.get(take.name);
        return give != null && give.type.equals(take.type);
    }

    private String varying(Variable take, String side) {
        Variable give = vertex.gives.get(take.name);
        boolean flat = take.flat || give.flat || whole(take.type);
        return (flat ? "flat " : "") + side + " " + declare(take.type, Converter.label(take.name)) + ";\n";
    }

    public String vertexText(int bits) {
        StringBuilder text = new StringBuilder(START);
        StringBuilder start = new StringBuilder();
        boolean extra = (bits & EXTRA) != 0;
        text.append("in vec3 a_position3f;\n");
        text.append("#define x_Vertex vec4(a_position3f, 1.0)\n");
        if ((bits & COLOR) != 0) {
            text.append("in vec4 a_color4f;\nuniform vec4 x_ColorNow;\n#define x_Color (a_color4f * x_ColorNow)\n");
        } else {
            text.append("uniform vec4 x_ColorNow;\n#define x_Color x_ColorNow\n");
        }
        if ((bits & TEXTURE) != 0) {
            text.append("in vec2 a_texture2f;\n#define x_MultiTexCoord0 vec4(a_texture2f, 0.0, 1.0)\n");
        } else {
            text.append("uniform vec2 x_TextureNow;\n#define x_MultiTexCoord0 vec4(x_TextureNow, 0.0, 1.0)\n");
        }
        if ((bits & NORMAL) != 0) {
            text.append("in vec4 a_normal4f;\n#define x_Normal a_normal4f.xyz\n");
        } else {
            text.append("uniform vec3 x_NormalNow;\n#define x_Normal x_NormalNow\n");
        }
        if ((bits & LIGHT) != 0) {
            text.append("in vec2 a_lightmap2f;\n#define x_MultiTexCoord1 vec4(a_lightmap2f, 0.0, 1.0)\n");
        } else {
            text.append("uniform vec2 x_LightNow;\n#define x_MultiTexCoord1 vec4(x_LightNow, 0.0, 1.0)\n");
        }
        if (extra) {
            text.append("in vec4 a_entity4f;\nin vec2 a_middle2f;\nin vec4 a_tangent4f;\n");
        }
        for (int i = 2; i < 8; i++) {
            text.append("#define x_MultiTexCoord").append(i).append(i == 2 ? " x_MultiTexCoord1\n" : " vec4(0.0, 0.0, 0.0, 1.0)\n");
        }
        text.append("#define x_SecondaryColor vec4(0.0)\n#define x_FogCoord 0.0\n");
        text.append(vertex.structs);
        shared(vertex, text, start);
        passed(text, start, "out");
        text.append("#define x_FrontColor v_Color\n#define x_BackColor v_BackColor\n#define x_TexCoord v_TexCoord\n");
        text.append("#define x_FogFragCoord v_FogFragCoord\nvec4 v_BackColor;\n");
        for (Variable variable : vertex.attributes.values()) {
            String label = Converter.label(variable.name);
            text.append(declare(variable.type, label)).append(";\n");
            start.append(label).append(" = ").append(variable.type).append('(').append(attribute(variable.name, extra)).append(");\n");
        }
        for (Variable give : vertex.gives.values()) {
            Variable take = fragment.takes.get(give.name);
            if (take != null && passes(take)) {
                text.append(varying(take, "out"));
            } else {
                text.append(declare(give.type, Converter.label(give.name))).append(";\n");
            }
        }
        text.append(vertex.body);
        text.append("void main() {\n").append(start).append(vertex.start).append("main_();\n}\n");
        return text.toString();
    }

    private void passed(StringBuilder text, StringBuilder start, String side) {
        boolean given = side.equals("out");
        boolean color = fragment.builtins.contains("gl_Color");
        boolean place = fragment.builtins.contains("gl_TexCoord");
        boolean fog = fragment.builtins.contains("gl_FogFragCoord");
        text.append(color ? side + " " : given ? "" : "//").append("vec4 v_Color;\n");
        text.append(place ? side + " " : given ? "" : "//").append("vec4 v_TexCoord[4];\n");
        text.append(fog ? side + " " : given ? "" : "//").append("float v_FogFragCoord;\n");
        if (given) {
            start.append("v_Color = vec4(1.0);\nfor (int i = 0; i < 4; i++) { v_TexCoord[i] = vec4(0.0); }\nv_FogFragCoord = 0.0;\n");
        }
    }

    private static String attribute(String name, boolean extra) {
        switch (name) {
        case "mc_Entity":
            return extra ? "a_entity4f" : "vec4(-1.0, -1.0, -1.0, 1.0)";
        case "mc_midTexCoord":
            return extra ? "vec4(a_middle2f, 0.0, 1.0)" : "x_MultiTexCoord0";
        case "at_tangent":
            return extra ? "a_tangent4f"
                    : "vec4(normalize(abs(x_Normal.y) > 0.9 ? vec3(1.0, 0.0, 0.0) : cross(vec3(0.0, 1.0, 0.0), x_Normal + vec3(0.001))), 1.0)";
        case "vaPosition":
            return "x_Vertex";
        case "vaColor":
            return "x_Color";
        case "vaNormal":
            return "vec4(x_Normal, 0.0)";
        case "vaUV0":
            return "x_MultiTexCoord0";
        case "vaUV2":
            return "x_MultiTexCoord1";
        default:
            return "vec4(0.0, 0.0, 0.0, 1.0)";
        }
    }

    public String fragmentText() {
        StringBuilder text = new StringBuilder(START);
        StringBuilder start = new StringBuilder();
        StringBuilder end = new StringBuilder();
        text.append(fragment.structs);
        shared(fragment, text, start);
        passed(text, start, "in");
        text.append("#define x_Color v_Color\n#define x_TexCoord v_TexCoord\n#define x_FogFragCoord v_FogFragCoord\n");
        for (Variable take : fragment.takes.values()) {
            if (passes(take)) {
                text.append(varying(take, "in"));
            } else {
                String label = Converter.label(take.name);
                text.append(declare(take.type, label)).append(";\n");
                if (take.type.indexOf('[') < 0) {
                    start.append(label).append(" = ").append(take.type).append("(0);\n");
                }
            }
        }
        String alpha = null;
        if (fragment.builtins.contains("gl_FragData") || fragment.builtins.contains("gl_FragColor")) {
            text.append("vec4 x_FragData[8];\n");
            start.append("for (int i = 0; i < 8; i++) { x_FragData[i] = vec4(0.0); }\n");
            for (int i = 0; i < targets.length; i++) {
                text.append("layout(location = ").append(i).append(") out vec4 o_").append(i).append(";\n");
                end.append("o_").append(i).append(" = x_FragData[").append(fragment.broadcasts ? 0 : i).append("];\n");
            }
            alpha = "x_FragData[0].a";
        }
        int next = 0;
        for (Variable target : fragment.targets) {
            int location = target.location >= 0 ? target.location : next;
            next = location + 1;
            String label = Converter.label(target.name);
            if (location < targets.length) {
                text.append("layout(location = ").append(location).append(") out ");
            }
            text.append(declare(target.type, label)).append(";\n");
            if (location == 0 && target.type.equals("vec4")) {
                alpha = label + ".a";
            }
        }
        if (tests && alpha != null) {
            text.append("uniform float x_AlphaRef;\n");
            end.insert(0, "if (!(" + alpha + " > x_AlphaRef)) discard;\n");
        }
        text.append(fragment.body);
        text.append("void main() {\n").append(start).append(fragment.start).append("main_();\n").append(end).append("}\n");
        return text.toString();
    }
}
