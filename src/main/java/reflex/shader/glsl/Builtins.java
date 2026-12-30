/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.glsl;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import java.util.Set;

public class Builtins {
    private static final Map<String, String> names = new HashMap<>();
    private static final Set<String> reserved = new HashSet<>();
    private static final Set<String> functions = new HashSet<>();
    private static final Set<String> texturing = new HashSet<>();
    private static final Map<String, Integer> scalars = new HashMap<>();
    private static final Map<String, String> helpers = new HashMap<>();

    static {
        String[] typed = { "gl_Vertex vec4", "gl_Normal vec3", "gl_Color vec4", "gl_SecondaryColor vec4", "gl_MultiTexCoord0 vec4",
                "gl_MultiTexCoord1 vec4", "gl_MultiTexCoord2 vec4", "gl_MultiTexCoord3 vec4", "gl_MultiTexCoord4 vec4",
                "gl_MultiTexCoord5 vec4", "gl_MultiTexCoord6 vec4", "gl_MultiTexCoord7 vec4", "gl_FogCoord float",
                "gl_ModelViewMatrix mat4", "gl_ProjectionMatrix mat4", "gl_ModelViewProjectionMatrix mat4", "gl_NormalMatrix mat3",
                "gl_ModelViewMatrixInverse mat4", "gl_ProjectionMatrixInverse mat4", "gl_ModelViewProjectionMatrixInverse mat4",
                "gl_TextureMatrix mat4[8]", "gl_FrontColor vec4", "gl_BackColor vec4", "gl_FogFragCoord float", "gl_TexCoord vec4[4]",
                "gl_Position vec4", "gl_PointSize float", "gl_VertexID int", "gl_InstanceID int", "gl_FragCoord vec4",
                "gl_FrontFacing bool", "gl_PointCoord vec2", "gl_FragDepth float", "gl_FragColor vec4", "gl_FragData vec4[8]",
                "gl_Fog FogState" };
        for (String line : typed) {
            names.put(line.substring(0, line.indexOf(' ')), line.substring(line.indexOf(' ') + 1));
        }
        for (String s : ("attribute varying buffer shared coherent volatile restrict readonly writeonly atomic_uint patch sample "
                + "subroutine common partition active asm class union enum typedef template this resource goto inline noinline "
                + "public static extern external interface long short half fixed unsigned superp input output filter image1D image2D "
                + "image3D imageCube sampler1D sampler1DShadow sampler2DRect sizeof cast namespace using sampler2DMS precise "
                + "texture textureLod textureGrad textureOffset texelFetch textureProj textureSize smooth flat centroid layout "
                + "precision highp mediump lowp invariant switch case default packed row_major column_major").split(" ")) {
            reserved.add(s);
        }
        for (String s : ("radians degrees sin cos tan asin acos atan sinh cosh tanh asinh acosh atanh pow exp log exp2 log2 sqrt "
                + "inversesqrt floor trunc round roundEven ceil fract mod step smoothstep fma reflect refract faceforward normalize "
                + "dFdx dFdy fwidth abs sign min max clamp mix dot length distance cross lessThan lessThanEqual greaterThan "
                + "greaterThanEqual equal notEqual any all not matrixCompMult outerProduct transpose determinant inverse "
                + "floatBitsToInt floatBitsToUint intBitsToFloat uintBitsToFloat packUnorm2x16 packSnorm2x16 packHalf2x16 "
                + "unpackUnorm2x16 unpackSnorm2x16 unpackHalf2x16 packUnorm4x8 unpackUnorm4x8 packSnorm4x8 unpackSnorm4x8 modf "
                + "isnan isinf bitCount bitfieldExtract bitfieldInsert bitfieldReverse findMSB findLSB ldexp ftransform "
                + "dFdxFine dFdyFine dFdxCoarse dFdyCoarse fwidthFine fwidthCoarse").split(" ")) {
            functions.add(s);
        }
        for (String s : ("texture textureLod textureGrad textureProj textureProjLod textureProjGrad textureOffset textureLodOffset "
                + "textureGradOffset texelFetch texelFetchOffset textureSize textureGather textureGatherOffset textureQueryLod "
                + "textureQueryLevels").split(" ")) {
            texturing.add(s);
        }
        scalars.put("mod", 2);
        scalars.put("min", 2);
        scalars.put("max", 2);
        scalars.put("clamp", 6);
        scalars.put("mix", 4);
        scalars.put("step", 1);
        scalars.put("smoothstep", 3);
        scalars.put("refract", 4);

        helpers.put("bitCount", "int bitCount_(uint v) { v = v - ((v >> 1) & 0x55555555u); v = (v & 0x33333333u) + ((v >> 2) & 0x33333333u); "
                + "return int(((v + (v >> 4) & 0x0F0F0F0Fu) * 0x01010101u) >> 24); }\nint bitCount_(int v) { return bitCount_(uint(v)); }\n");
        helpers.put("bitfieldExtract", "uint bitfieldExtract_(uint v, int o, int b) { return b == 32 ? v : (v >> o) & ((1u << b) - 1u); }\n"
                + "int bitfieldExtract_(int v, int o, int b) { return b == 0 ? 0 : (v << (32 - o - b)) >> (32 - b); }\n");
        helpers.put("bitfieldInsert", "uint bitfieldInsert_(uint v, uint n, int o, int b) { uint m = (b == 32 ? 0xFFFFFFFFu : (1u << b) - 1u) << o; "
                + "return (v & ~m) | ((n << o) & m); }\nint bitfieldInsert_(int v, int n, int o, int b) { return int(bitfieldInsert_(uint(v), uint(n), o, b)); }\n");
        helpers.put("bitfieldReverse", "uint bitfieldReverse_(uint v) { v = ((v >> 1) & 0x55555555u) | ((v & 0x55555555u) << 1); "
                + "v = ((v >> 2) & 0x33333333u) | ((v & 0x33333333u) << 2); v = ((v >> 4) & 0x0F0F0F0Fu) | ((v & 0x0F0F0F0Fu) << 4); "
                + "v = ((v >> 8) & 0x00FF00FFu) | ((v & 0x00FF00FFu) << 8); return (v >> 16) | (v << 16); }\n"
                + "int bitfieldReverse_(int v) { return int(bitfieldReverse_(uint(v))); }\n");
        helpers.put("findMSB", "int findMSB_(uint v) { int r = -1; for (int i = 0; i < 32 && v != 0u; i++) { v >>= 1; r = i; } return r; }\n"
                + "int findMSB_(int v) { return findMSB_(uint(v < 0 ? ~v : v)); }\n");
        helpers.put("findLSB", "int findLSB_(uint v) { for (int i = 0; i < 32; i++) { if ((v >> i & 1u) == 1u) return i; } return -1; }\n"
                + "int findLSB_(int v) { return findLSB_(uint(v)); }\n");
        helpers.put("packUnorm4x8", "uint packUnorm4x8_(vec4 v) { uvec4 u = uvec4(round(clamp(v, 0.0, 1.0) * 255.0)); "
                + "return u.x | u.y << 8 | u.z << 16 | u.w << 24; }\n");
        helpers.put("unpackUnorm4x8", "vec4 unpackUnorm4x8_(uint v) { return vec4(uvec4(v, v >> 8, v >> 16, v >> 24) & 255u) / 255.0; }\n");
        helpers.put("packSnorm4x8", "uint packSnorm4x8_(vec4 v) { ivec4 i = ivec4(round(clamp(v, -1.0, 1.0) * 127.0)) & 255; "
                + "return uint(i.x | i.y << 8 | i.z << 16 | i.w << 24); }\n");
        helpers.put("unpackSnorm4x8", "vec4 unpackSnorm4x8_(uint v) { int i = int(v); return clamp(vec4(i << 24 >> 24, i << 16 >> 24, "
                + "i << 8 >> 24, i >> 24) / 127.0, -1.0, 1.0); }\n");
        helpers.put("textureGather", "vec4 textureGather_(sampler2D s, vec2 p, int c) { vec2 z = vec2(textureSize(s, 0)); "
                + "vec2 o = (floor(p * z - 0.5) + 0.5) / z; vec2 e = 1.0 / z; return vec4(textureLod(s, o + vec2(0.0, e.y), 0.0)[c], "
                + "textureLod(s, o + e, 0.0)[c], textureLod(s, o + vec2(e.x, 0.0), 0.0)[c], textureLod(s, o, 0.0)[c]); }\n"
                + "vec4 textureGather_(sampler2D s, vec2 p) { return textureGather_(s, p, 0); }\n"
                + "vec4 textureGather_(sampler2DShadow s, vec2 p, float r) { vec2 z = vec2(textureSize(s, 0)); "
                + "vec2 o = (floor(p * z - 0.5) + 0.5) / z; vec2 e = 1.0 / z; return vec4(textureLod(s, vec3(o + vec2(0.0, e.y), r), 0.0), "
                + "textureLod(s, vec3(o + e, r), 0.0), textureLod(s, vec3(o + vec2(e.x, 0.0), r), 0.0), textureLod(s, vec3(o, r), 0.0)); }\n");
        helpers.put("textureGatherOffset", "vec4 textureGatherOffset_(sampler2D s, vec2 p, ivec2 d, int c) { vec2 z = vec2(textureSize(s, 0)); "
                + "vec2 o = (floor(p * z - 0.5) + 0.5 + vec2(d)) / z; vec2 e = 1.0 / z; return vec4(textureLod(s, o + vec2(0.0, e.y), 0.0)[c], "
                + "textureLod(s, o + e, 0.0)[c], textureLod(s, o + vec2(e.x, 0.0), 0.0)[c], textureLod(s, o, 0.0)[c]); }\n"
                + "vec4 textureGatherOffset_(sampler2D s, vec2 p, ivec2 d) { return textureGatherOffset_(s, p, d, 0); }\n");
    }

    public static String type(String name) {
        return names.get(name);
    }

    public static boolean taken(String name) {
        return reserved.contains(name) || functions.contains(name) || texturing.contains(name) || name.startsWith("gl_")
                || name.startsWith("webgl_") || name.startsWith("x_") || name.endsWith("_") || name.contains("__");
    }

    public static String helper(String name) {
        return helpers.get(name);
    }

    static boolean pure(String name) {
        return functions.contains(name) && !name.startsWith("dFd") && !name.startsWith("fwidth") && !name.equals("modf")
                && !name.equals("ftransform") && !helpers.containsKey(name);
    }

    static Value call(Converted out, String name, List<Value> args) {
        if (name.equals("ftransform")) {
            out.builtins.add("gl_ModelViewProjectionMatrix");
            out.builtins.add("gl_Vertex");
            return new Value("(x_ModelViewProjectionMatrix * x_Vertex)", "vec4");
        }
        Value texture = texture(out, name, args);
        if (texture != null) {
            return texture;
        }
        if (!functions.contains(name)) {
            throw new GlslException("unknown function " + name);
        }
        return plain(out, name, args);
    }

    private static Value plain(Converted out, String name, List<Value> args) {
        Value a = args.get(0);
        int size = 1;
        char base = 'x';
        for (Value arg : args) {
            size = Math.max(size, Types.size(arg.type));
            if (Types.size(arg.type) > 0 && Types.base(arg.type) != 'b') {
                base = base == 'x' ? Types.base(arg.type) : Types.wider(base, Types.base(arg.type));
            }
        }
        switch (name) {
        case "any":
        case "all":
            return new Value(join(name, args), "bool");
        case "not":
            return new Value(join(name, args), a.type);
        case "transpose":
            return new Value(join(name, args), Types.matrix(Types.rows(a.type), Types.columns(a.type)));
        case "inverse":
        case "matrixCompMult":
            return new Value(join(name, args), a.type);
        case "determinant":
            return new Value(join(name, args), "float");
        case "outerProduct":
            return new Value(join(name, wide(args, 'f', 1, 0)), Types.matrix(Types.size(args.get(1).type), Types.size(a.type)));
        case "lessThan":
        case "lessThanEqual":
        case "greaterThan":
        case "greaterThanEqual":
        case "equal":
        case "notEqual":
            return new Value(join(name, base == 'x' ? args : wide(args, base, size, 0)), Types.vector('b', size));
        case "isnan":
        case "isinf":
            return new Value(join(name, wide(args, 'f', 1, 0)), Types.vector('b', size));
        case "dot":
        case "length":
        case "distance":
        case "determinantf":
            return new Value(join(name, wide(args, 'f', size, 0)), "float");
        case "floatBitsToInt":
            return new Value(join(name, wide(args, 'f', 1, 0)), Types.vector('i', size));
        case "floatBitsToUint":
            return new Value(join(name, wide(args, 'f', 1, 0)), Types.vector('u', size));
        case "intBitsToFloat":
            return new Value(join(name, args), Types.vector('f', size));
        case "uintBitsToFloat":
            return new Value(join(name, wide(args, 'u', 1, 0)), Types.vector('f', size));
        case "packUnorm2x16":
        case "packSnorm2x16":
        case "packHalf2x16":
            return new Value(join(name, args), "uint");
        case "unpackUnorm2x16":
        case "unpackSnorm2x16":
        case "unpackHalf2x16":
            return new Value(join(name, wide(args, 'u', 1, 0)), "vec2");
        case "packUnorm4x8":
        case "packSnorm4x8":
            return help(out, name, args, "uint");
        case "unpackUnorm4x8":
        case "unpackSnorm4x8":
            return help(out, name, wide(args, 'u', 1, 0), "vec4");
        case "bitCount":
        case "findMSB":
        case "findLSB":
            return help(out, name, args, "int");
        case "bitfieldExtract":
        case "bitfieldInsert":
        case "bitfieldReverse":
            return help(out, name, args, a.type);
        case "modf":
            return new Value(join(name, args), a.type);
        case "ldexp":
            return new Value("(" + a.wide('f', 1).code + " * exp2(" + args.get(1).wide('f', 1).code + "))", a.type);
        case "fma": {
            List<Value> all = wide(args, 'f', size, 0);
            return new Value("(" + all.get(0).code + " * " + all.get(1).code + " + " + all.get(2).code + ")", all.get(0).type);
        }
        case "abs":
        case "sign":
        case "min":
        case "max":
        case "clamp":
            break;
        case "mix":
            if (Types.base(args.get(2).type) == 'b') {
                int count = Types.size(args.get(2).type);
                List<Value> two = wide(args.subList(0, 2), base, count, 0);
                if (base == 'f') {
                    return new Value("mix(" + two.get(0).code + ", " + two.get(1).code + ", " + args.get(2).code + ")", two.get(0).type);
                }
                String type = Types.vector(base, count);
                return new Value(type + "(mix(" + Types.vector('f', count) + "(" + two.get(0).code + "), " + Types.vector('f', count) + "("
                        + two.get(1).code + "), " + args.get(2).code + "))", type);
            }
            base = 'f';
            break;
        default:
            base = 'f';
        }
        if (name.endsWith("Fine") || name.endsWith("Coarse")) {
            name = name.replace("Fine", "").replace("Coarse", "");
        }
        int loose = scalars.containsKey(name) ? scalars.get(name) : 0;
        if (name.equals("clamp") && Types.size(args.get(1).type) != Types.size(args.get(2).type)
                || name.equals("smoothstep") && Types.size(a.type) != Types.size(args.get(1).type)) {
            loose = 0;
        }
        List<Value> ready = wide(args, base == 'x' ? 'f' : base, size, loose);
        return new Value(join(name, ready), Types.vector(base == 'x' ? 'f' : base, size));
    }

    private static List<Value> wide(List<Value> args, char base, int size, int loose) {
        List<Value> made = new ArrayList<>();
        for (int i = 0; i < args.size(); i++) {
            made.add(args.get(i).wide(base, (loose & 1 << i) != 0 ? 1 : size));
        }
        return made;
    }

    private static Value help(Converted out, String name, List<Value> args, String type) {
        out.helpers.add(name);
        return new Value(join(name + "_", args), type);
    }

    static String join(String name, List<Value> args) {
        StringBuilder text = new StringBuilder(name).append('(');
        for (int i = 0; i < args.size(); i++) {
            text.append(i > 0 ? ", " : "").append(args.get(i).code);
        }
        return text.append(')').toString();
    }

    private static Value texture(Converted out, String name, List<Value> args) {
        String old = name;
        boolean shadow = name.startsWith("shadow1D") || name.startsWith("shadow2D");
        for (String prefix : new String[] { "shadow1D", "shadow2D", "texture1D", "texture2D", "texture3D", "textureCube", "texelFetch2D",
                "texelFetch1D", "texelFetch3D", "textureSize2D", "textureSize3D" }) {
            if (name.startsWith(prefix)) {
                name = (prefix.startsWith("texelFetch") ? "texelFetch" : prefix.startsWith("textureSize") ? "textureSize" : "texture")
                        + name.substring(prefix.length());
                break;
            }
        }
        name = name.replace("ARB", "").replace("EXT", "");
        if (!texturing.contains(name) || args.isEmpty() || !Types.sampler(args.get(0).type)) {
            return null;
        }
        String sampler = args.get(0).type;
        boolean compares = sampler.endsWith("Shadow");
        boolean solid = sampler.endsWith("3D") || sampler.contains("Cube");
        String flat = solid ? "ivec3" : "ivec2";
        String color = sampler.startsWith("i") ? "ivec4" : sampler.startsWith("u") ? "uvec4" : compares ? "float" : "vec4";
        List<Value> ready = new ArrayList<>();
        ready.add(args.get(0));
        if (name.equals("textureSize")) {
            ready.add(args.size() > 1 ? args.get(1) : new Value("0", "int"));
            return new Value(join(name, ready), flat);
        }
        if (name.equals("textureQueryLod")) {
            return new Value("vec2(0.0)", "vec2");
        }
        if (name.equals("textureQueryLevels")) {
            return new Value("1", "int");
        }
        if (name.startsWith("texelFetch")) {
            Value place = args.get(1);
            ready.add(Types.size(place.type) == 1 ? new Value("ivec2(" + place.code + ", 0)", "ivec2") : place);
            ready.add(args.size() > 2 ? args.get(2) : new Value("0", "int"));
            for (int i = 3; i < args.size(); i++) {
                ready.add(args.get(i));
            }
            return new Value(join(name, ready), color);
        }
        Value place = args.get(1).wide('f', 1);
        if (Types.size(place.type) == 1 && !solid) {
            place = new Value("vec2(" + place.code + ", 0.0)", "vec2");
        }
        ready.add(place);
        for (int i = 2; i < args.size(); i++) {
            Value arg = args.get(i);
            boolean offset = name.contains("Offset") && Types.base(arg.type) == 'i' && Types.size(arg.type) > 1;
            boolean component = name.startsWith("textureGather") && !compares;
            if (out.vertex && i == 2 && name.equals("texture")) {
                break;
            }
            ready.add(offset || component ? arg : arg.wide('f', 1));
        }
        if (name.startsWith("textureGather")) {
            out.helpers.add(name);
            return new Value(join(name + "_", ready), "vec4");
        }
        Value value = new Value(join(name, ready), color);
        return shadow && compares ? new Value("vec4(" + value.code + ")", "vec4") : value;
    }
}
