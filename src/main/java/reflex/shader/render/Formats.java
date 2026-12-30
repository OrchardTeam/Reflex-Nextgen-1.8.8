/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.render;

import static net.lax1dude.eaglercraft.v1_8.opengl.RealOpenGLEnums.GL_RGBA8;

public class Formats {
    public static final int RGBA16F = 0x881A;
    public static final int RGBA32F = 0x8814;

    public static int find(String name) {
        switch (name) {
        case "R8":
            return 0x8229;
        case "RG8":
            return 0x822B;
        case "RGB8":
        case "RGBA8":
        case "RGBA":
        case "RGB5_A1":
        case "RGBA4":
        case "RGBA2":
        case "RGB565":
        case "RGB5":
        case "R3_G3_B2":
            return GL_RGBA8;
        case "RGB10_A2":
            return 0x8059;
        case "R16":
        case "R16F":
            return 0x822D;
        case "RG16":
        case "RG16F":
            return 0x822F;
        case "R32F":
            return 0x822E;
        case "RG32F":
            return 0x8230;
        case "R11F_G11F_B10F":
            return 0x8C3A;
        case "RGB32F":
        case "RGBA32F":
            return RGBA32F;
        case "R8UI":
            return 0x8232;
        case "R8I":
            return 0x8231;
        case "R16UI":
            return 0x8234;
        case "R16I":
            return 0x8233;
        case "R32UI":
            return 0x8236;
        case "R32I":
            return 0x8235;
        case "RG8UI":
            return 0x8238;
        case "RG16UI":
            return 0x823A;
        case "RG32UI":
            return 0x823C;
        case "RGB8UI":
        case "RGBA8UI":
            return 0x8D7C;
        case "RGB16UI":
        case "RGBA16UI":
            return 0x8D76;
        case "RGB32UI":
        case "RGBA32UI":
            return 0x8D70;
        default:
            return RGBA16F;
        }
    }

    public static boolean whole(int format) {
        return format >= 0x8231 && format <= 0x823C || format >= 0x8D70 && format <= 0x8D8F;
    }

    public static boolean smooth(int format) {
        return !whole(format) && format != RGBA32F && format != 0x822E && format != 0x8230;
    }
}
