/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.render;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

public class Uniforms {
    private final Map<String, float[]> values = new HashMap<>();
    private final Map<String, Expression> custom = new LinkedHashMap<>();

    public int version;

    public void set(String name, float... value) {
        values.put(name, value);
    }

    public float[] get(String name) {
        return values.get(name);
    }

    public void add(String name, Expression expression) {
        custom.put(name, expression);
    }

    public void clear() {
        values.clear();
        custom.clear();
    }

    public void next() {
        for (Map.Entry<String, Expression> entry : custom.entrySet()) {
            float[] value;
            try {
                value = entry.getValue().run(this);
            } catch (RuntimeException e) {
                value = new float[] { 0 };
            }
            values.put(entry.getKey(), value);
        }
        version++;
    }
}
