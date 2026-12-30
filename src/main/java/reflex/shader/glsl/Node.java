/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.glsl;

import java.util.ArrayList;
import java.util.List;

public class Node {
    public enum Kind {
        NUMBER, NAME, BINARY, UNARY, POSTFIX, ASSIGN, CHOOSE, CALL, INDEX, FIELD, COMMA, LIST,
        BLOCK, DECLARE, EXPRESSION, IF, FOR, WHILE, DO, RETURN, JUMP, SWITCH, CASE, NOTHING
    }

    public final Kind kind;
    public String text;
    public final List<Node> kids = new ArrayList<>();
    public List<Variable> variables;

    public Node(Kind kind, String text, Node... kids) {
        this.kind = kind;
        this.text = text;
        for (Node kid : kids) {
            this.kids.add(kid);
        }
    }

    public Node kid(int index) {
        return kids.get(index);
    }
}
