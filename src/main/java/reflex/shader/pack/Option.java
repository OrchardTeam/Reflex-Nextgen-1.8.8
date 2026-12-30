/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.pack;

import java.util.List;

public class Option {
    public final String name;
    public final String first;
    public final List<String> values;
    public final boolean toggle;
    public final String note;

    public String value;

    public Option(String name, String first, List<String> values, boolean toggle, String note) {
        this.name = name;
        this.first = first;
        this.values = values;
        this.toggle = toggle;
        this.note = note;
        this.value = first;
    }

    public void next(int by) {
        int at = values.indexOf(value) + by;
        value = values.get((at % values.size() + values.size()) % values.size());
    }

    public boolean on() {
        return value.equals("true");
    }
}
