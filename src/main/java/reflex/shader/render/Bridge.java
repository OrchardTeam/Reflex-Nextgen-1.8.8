/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.render;

import net.lax1dude.eaglercraft.v1_8.internal.IProgramGL;
import net.lax1dude.eaglercraft.v1_8.opengl.PackProgram;

import reflex.shader.glsl.GlslException;

final class Bridge {
    static IProgramGL use(int bits, boolean texture) {
        Shaders.tint();
        for (int i = 0; i < 8; i++) {
            PackProgram program = Shaders.pick(bits, texture);
            try {
                return program.use(bits);
            } catch (GlslException e) {
                Shaders.failed(program, e.getMessage());
            }
        }
        throw new IllegalStateException("no working program");
    }
}
