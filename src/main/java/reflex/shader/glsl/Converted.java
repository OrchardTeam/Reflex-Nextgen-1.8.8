/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.glsl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class Converted {
    public final boolean vertex;
    public final Map<String, Variable> uniforms = new LinkedHashMap<>();
    public final Map<String, Variable> attributes = new LinkedHashMap<>();
    public final Map<String, Variable> takes = new LinkedHashMap<>();
    public final Map<String, Variable> gives = new LinkedHashMap<>();
    public final List<Variable> targets = new ArrayList<>();
    public final Set<String> builtins = new HashSet<>();
    public final Set<String> helpers = new HashSet<>();
    public final Map<String, String> constants = new LinkedHashMap<>();

    public String structs = "";
    public String body = "";
    public String start = "";
    public boolean broadcasts;

    public Converted(boolean vertex) {
        this.vertex = vertex;
    }
}
