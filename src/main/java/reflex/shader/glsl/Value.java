/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.glsl;

final class Value {
    final String code;
    final String type;
    final boolean plain;

    Value(String code, String type) {
        this(code, type, false);
    }

    Value(String code, String type, boolean plain) {
        this.code = code;
        this.type = type;
        this.plain = plain;
    }

    Value to(String wanted) {
        if (type.equals(wanted) || !Types.converts(type, wanted)) {
            return this;
        }
        if (plain) {
            return new Value(code + (wanted.equals("float") ? ".0" : "u"), wanted);
        }
        return new Value(wanted + "(" + code + ")", wanted);
    }

    Value wide(char base, int size) {
        if (Types.size(type) == 0) {
            return this;
        }
        Value value = to(Types.vector(base, Types.size(type)));
        if (size > 1 && Types.size(type) == 1) {
            String wanted = Types.vector(base, size);
            return new Value(wanted + "(" + value.code + ")", wanted);
        }
        return value;
    }
}
