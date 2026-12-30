/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.glsl;

import java.util.List;

public class Macro {
    public final List<String> params;
    public final List<Token> body;

    public Macro(List<String> params, List<Token> body) {
        this.params = params;
        this.body = body;
    }
}
