/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.glsl;

import java.util.ArrayList;
import java.util.List;

public class Variable {
    public String name;
    public String type;
    public List<Node> sizes = new ArrayList<>();
    public Node init;

    public String storage = "";
    public boolean constant;
    public boolean flat;
    public int location = -1;

    public String label;
    public boolean steady;

    public Variable(String type, String name) {
        this.type = type;
        this.name = name;
        this.label = name;
    }
}
