/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.glsl;

public final class Token {
    public static final int WORD = 0;
    public static final int NUMBER = 1;
    public static final int SIGN = 2;
    public static final int END = 3;

    public final int kind;
    public final String text;

    public Token(int kind, String text) {
        this.kind = kind;
        this.text = text;
    }

    public boolean is(String other) {
        return kind != NUMBER && text.equals(other);
    }

    @Override
    public String toString() {
        return text;
    }
}
