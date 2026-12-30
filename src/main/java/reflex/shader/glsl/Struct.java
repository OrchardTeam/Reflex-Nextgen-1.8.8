/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.glsl;

import java.util.ArrayList;
import java.util.List;

public class Struct {
    public final String name;
    public final List<Variable> fields = new ArrayList<>();

    public Struct(String name) {
        this.name = name;
    }
}
