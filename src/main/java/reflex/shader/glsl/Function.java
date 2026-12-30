/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.glsl;

import java.util.ArrayList;
import java.util.List;

public class Function {
    public final String type;
    public final String name;
    public final List<Variable> params = new ArrayList<>();
    public List<Node> sizes = new ArrayList<>();
    public Node body;
    public String label;

    public Function(String type, String name) {
        this.type = type;
        this.name = name;
        this.label = name;
    }
}
