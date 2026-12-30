/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.glsl;

import java.util.HashSet;
import java.util.Set;

public class Types {
    private static final Set<String> KNOWN = new HashSet<>();

    static {
        for (String s : ("void float int uint bool double vec2 vec3 vec4 ivec2 ivec3 ivec4 uvec2 uvec3 uvec4 bvec2 bvec3 bvec4 "
                + "dvec2 dvec3 dvec4 mat2 mat3 mat4 mat2x2 mat2x3 mat2x4 mat3x2 mat3x3 mat3x4 mat4x2 mat4x3 mat4x4 "
                + "sampler1D sampler2D sampler3D samplerCube sampler1DShadow sampler2DShadow samplerCubeShadow sampler2DArray "
                + "isampler2D usampler2D isampler3D usampler3D image2D image3D uimage2D iimage2D uimage3D iimage3D").split(" ")) {
            KNOWN.add(s);
        }
    }

    public static boolean known(String name) {
        return KNOWN.contains(name);
    }

    public static String simple(String name) {
        switch (name) {
        case "double":
            return "float";
        case "dvec2":
            return "vec2";
        case "dvec3":
            return "vec3";
        case "dvec4":
            return "vec4";
        case "mat2x2":
            return "mat2";
        case "mat3x3":
            return "mat3";
        case "mat4x4":
            return "mat4";
        case "sampler1D":
            return "sampler2D";
        case "sampler1DShadow":
            return "sampler2DShadow";
        default:
            return name;
        }
    }

    public static boolean sampler(String type) {
        return type.indexOf("sampler") >= 0 || type.indexOf("image") >= 0;
    }

    public static boolean matrix(String type) {
        return type.startsWith("mat") && KNOWN.contains(type);
    }

    public static int columns(String type) {
        return type.charAt(3) - '0';
    }

    public static int rows(String type) {
        return type.charAt(type.length() - 1) - '0';
    }

    public static String matrix(int columns, int rows) {
        return columns == rows ? "mat" + columns : "mat" + columns + "x" + rows;
    }

    public static char base(String type) {
        switch (type) {
        case "float":
        case "vec2":
        case "vec3":
        case "vec4":
            return 'f';
        case "int":
        case "ivec2":
        case "ivec3":
        case "ivec4":
            return 'i';
        case "uint":
        case "uvec2":
        case "uvec3":
        case "uvec4":
            return 'u';
        case "bool":
        case "bvec2":
        case "bvec3":
        case "bvec4":
            return 'b';
        default:
            return matrix(type) ? 'm' : 'x';
        }
    }

    public static int size(String type) {
        switch (type) {
        case "float":
        case "int":
        case "uint":
        case "bool":
            return 1;
        default:
            return base(type) == 'x' || base(type) == 'm' ? 0 : type.charAt(type.length() - 1) - '0';
        }
    }

    public static String vector(char base, int size) {
        if (size == 1) {
            return base == 'f' ? "float" : base == 'i' ? "int" : base == 'u' ? "uint" : "bool";
        }
        return (base == 'f' ? "vec" : base == 'i' ? "ivec" : base == 'u' ? "uvec" : "bvec") + size;
    }

    public static boolean converts(String from, String to) {
        if (from.equals(to)) {
            return true;
        }
        char a = base(from);
        char b = base(to);
        return size(from) == size(to) && size(from) > 0 && (b == 'f' && (a == 'i' || a == 'u') || b == 'u' && a == 'i');
    }

    public static char wider(char a, char b) {
        return a == 'f' || b == 'f' ? 'f' : a == 'u' || b == 'u' ? 'u' : a;
    }

    public static String element(String type) {
        int from = type.indexOf('[');
        if (from >= 0) {
            int to = type.indexOf(']', from);
            return type.substring(0, from) + type.substring(to + 1);
        }
        if (matrix(type)) {
            return "vec" + rows(type);
        }
        return size(type) > 1 ? vector(base(type), 1) : type;
    }
}
