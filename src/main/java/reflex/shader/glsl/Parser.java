/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.glsl;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

import reflex.shader.glsl.Node.Kind;

public class Parser {
    public final List<Object> items = new ArrayList<>();
    public final Map<String, Struct> structs = new HashMap<>();

    private final List<Token> in;
    private int at;

    public Parser(List<Token> in) {
        this.in = in;
        while (at < in.size()) {
            top();
        }
    }

    private Token peek(int ahead) {
        return at + ahead < in.size() ? in.get(at + ahead) : new Token(Token.END, "");
    }

    private boolean is(String text) {
        return peek(0).is(text);
    }

    private boolean take(String text) {
        if (is(text)) {
            at++;
            return true;
        }
        return false;
    }

    private void need(String text) {
        if (!take(text)) {
            StringBuilder near = new StringBuilder();
            for (int i = Math.max(0, at - 12); i < Math.min(in.size(), at + 8); i++) {
                near.append(i == at ? " >>> " : " ").append(in.get(i).text);
            }
            throw new GlslException("expected " + text + " near" + near);
        }
    }

    private String word() {
        Token token = peek(0);
        if (token.kind != Token.WORD) {
            need("a name");
        }
        at++;
        return token.text;
    }

    private void top() {
        if (take(";")) {
            return;
        }
        Variable base = new Variable("", "");
        qualifiers(base);
        if (is("struct")) {
            base.type = struct();
            if (take(";")) {
                return;
            }
        } else if (is(";")) {
            at++;
            return;
        } else if (peek(1).is("{")) {
            block(base);
            return;
        } else {
            type(base);
        }
        if (take(";")) {
            return;
        }
        if (peek(1).is("(")) {
            function(base);
            return;
        }
        for (Variable variable : declare(base)) {
            items.add(variable);
        }
        need(";");
    }

    private void block(Variable base) {
        word();
        need("{");
        while (!take("}")) {
            Variable inner = new Variable("", "");
            inner.storage = base.storage;
            qualifiers(inner);
            type(inner);
            for (Variable variable : declare(inner)) {
                items.add(variable);
            }
            need(";");
        }
        if (!is(";")) {
            throw new GlslException("named interface blocks are not supported");
        }
        need(";");
    }

    private void qualifiers(Variable to) {
        while (true) {
            String text = peek(0).text;
            switch (text) {
            case "layout":
                at++;
                need("(");
                while (!take(")")) {
                    if (is("location")) {
                        at++;
                        need("=");
                        to.location = (int) Preprocessor.value(peek(0).text);
                    }
                    at++;
                }
                continue;
            case "const":
                to.constant = true;
                break;
            case "flat":
                to.flat = true;
                break;
            case "attribute":
            case "varying":
            case "uniform":
            case "in":
            case "out":
            case "inout":
            case "buffer":
            case "shared":
                if (text.equals("buffer") && peek(1).kind != Token.WORD) {
                    return;
                }
                to.storage = text;
                break;
            case "highp":
            case "mediump":
            case "lowp":
            case "smooth":
            case "noperspective":
            case "centroid":
            case "invariant":
            case "precise":
            case "readonly":
            case "writeonly":
            case "coherent":
            case "restrict":
            case "volatile":
                if (peek(1).kind != Token.WORD) {
                    return;
                }
                break;
            case "precision":
                while (!is(";")) {
                    at++;
                }
                return;
            default:
                return;
            }
            at++;
        }
    }

    private void type(Variable to) {
        if (is("struct")) {
            to.type = struct();
        } else {
            to.type = Types.simple(word());
        }
        sizes(to);
    }

    private void sizes(Variable to) {
        while (take("[")) {
            to.sizes.add(is("]") ? null : expression());
            need("]");
        }
    }

    private String struct() {
        need("struct");
        String name = peek(0).kind == Token.WORD ? word() : "Struct" + structs.size();
        Struct struct = new Struct(name);
        need("{");
        while (!take("}")) {
            Variable base = new Variable("", "");
            qualifiers(base);
            type(base);
            struct.fields.addAll(declare(base));
            need(";");
        }
        structs.put(name, struct);
        items.add(struct);
        return name;
    }

    private List<Variable> declare(Variable base) {
        List<Variable> made = new ArrayList<>();
        do {
            Variable variable = new Variable(base.type, word());
            variable.storage = base.storage;
            variable.constant = base.constant;
            variable.flat = base.flat;
            variable.location = base.location;
            sizes(variable);
            variable.sizes.addAll(base.sizes);
            if (take("=")) {
                variable.init = initial();
            }
            made.add(variable);
        } while (take(","));
        return made;
    }

    private Node initial() {
        if (!take("{")) {
            return assignment();
        }
        Node list = new Node(Kind.LIST, "");
        while (!take("}")) {
            list.kids.add(initial());
            take(",");
        }
        return list;
    }

    private void function(Variable base) {
        Function function = new Function(base.type, word());
        function.sizes = base.sizes;
        need("(");
        while (!take(")")) {
            Variable param = new Variable("", "");
            qualifiers(param);
            type(param);
            if (param.type.equals("void")) {
                continue;
            }
            if (peek(0).kind == Token.WORD) {
                param.name = word();
            } else {
                param.name = "unused" + function.params.size();
            }
            param.label = param.name;
            sizes(param);
            function.params.add(param);
            take(",");
        }
        if (!take(";")) {
            function.body = block();
        }
        items.add(function);
    }

    private Node block() {
        need("{");
        Node block = new Node(Kind.BLOCK, "");
        while (!take("}")) {
            if (at >= in.size()) {
                need("}");
            }
            block.kids.add(statement());
        }
        return block;
    }

    private boolean declares() {
        Token token = peek(0);
        if (token.kind != Token.WORD) {
            return false;
        }
        switch (token.text) {
        case "const":
        case "struct":
        case "highp":
        case "mediump":
        case "lowp":
        case "precise":
            return true;
        default:
        }
        if (!Types.known(token.text) && !structs.containsKey(token.text)) {
            return false;
        }
        int ahead = 1;
        while (peek(ahead).is("[")) {
            int deep = 0;
            do {
                deep += peek(ahead).is("[") ? 1 : peek(ahead).is("]") ? -1 : 0;
                ahead++;
            } while (deep > 0 && at + ahead < in.size());
        }
        return peek(ahead).kind == Token.WORD;
    }

    private Node declaration() {
        Variable base = new Variable("", "");
        qualifiers(base);
        type(base);
        Node node = new Node(Kind.DECLARE, "");
        node.variables = is(";") ? new ArrayList<>() : declare(base);
        return node;
    }

    private Node statement() {
        Token token = peek(0);
        if (take(";")) {
            return new Node(Kind.NOTHING, "");
        }
        if (is("{")) {
            return block();
        }
        if (token.kind == Token.WORD) {
            switch (token.text) {
            case "if": {
                at++;
                need("(");
                Node test = expression();
                need(")");
                Node node = new Node(Kind.IF, "", test, statement());
                if (take("else")) {
                    node.kids.add(statement());
                }
                return node;
            }
            case "for": {
                at++;
                need("(");
                Node first = is(";") ? new Node(Kind.NOTHING, "") : declares() ? declaration() : new Node(Kind.EXPRESSION, "", expression());
                need(";");
                Node test = is(";") ? new Node(Kind.NOTHING, "") : expression();
                need(";");
                Node step = is(")") ? new Node(Kind.NOTHING, "") : expression();
                need(")");
                return new Node(Kind.FOR, "", first, test, step, statement());
            }
            case "while": {
                at++;
                need("(");
                Node test = expression();
                need(")");
                return new Node(Kind.WHILE, "", test, statement());
            }
            case "do": {
                at++;
                Node body = statement();
                need("while");
                need("(");
                Node test = expression();
                need(")");
                need(";");
                return new Node(Kind.DO, "", body, test);
            }
            case "return": {
                at++;
                Node node = new Node(Kind.RETURN, "");
                if (!is(";")) {
                    node.kids.add(expression());
                }
                need(";");
                return node;
            }
            case "break":
            case "continue":
            case "discard":
                at++;
                need(";");
                return new Node(Kind.JUMP, token.text);
            case "switch": {
                at++;
                need("(");
                Node test = expression();
                need(")");
                return new Node(Kind.SWITCH, "", test, block());
            }
            case "case": {
                at++;
                Node node = new Node(Kind.CASE, "case", expression());
                need(":");
                return node;
            }
            case "default":
                at++;
                need(":");
                return new Node(Kind.CASE, "default");
            default:
            }
            if (declares()) {
                Node node = declaration();
                need(";");
                return node;
            }
        }
        Node node = new Node(Kind.EXPRESSION, "", expression());
        need(";");
        return node;
    }

    private Node expression() {
        Node node = assignment();
        while (take(",")) {
            node = new Node(Kind.COMMA, ",", node, assignment());
        }
        return node;
    }

    private Node assignment() {
        Node left = choose();
        String sign = peek(0).kind == Token.SIGN ? peek(0).text : "";
        switch (sign) {
        case "=":
        case "+=":
        case "-=":
        case "*=":
        case "/=":
        case "%=":
        case "&=":
        case "|=":
        case "^=":
        case "<<=":
        case ">>=":
            at++;
            return new Node(Kind.ASSIGN, sign, left, assignment());
        default:
            return left;
        }
    }

    private Node choose() {
        Node test = binary(0);
        if (!take("?")) {
            return test;
        }
        Node yes = expression();
        need(":");
        return new Node(Kind.CHOOSE, "?", test, yes, assignment());
    }

    private static int rank(Token token) {
        if (token.kind != Token.SIGN) {
            return 0;
        }
        switch (token.text) {
        case "||":
            return 1;
        case "^^":
            return 2;
        case "&&":
            return 3;
        case "|":
            return 4;
        case "^":
            return 5;
        case "&":
            return 6;
        case "==":
        case "!=":
            return 7;
        case "<":
        case ">":
        case "<=":
        case ">=":
            return 8;
        case "<<":
        case ">>":
            return 9;
        case "+":
        case "-":
            return 10;
        case "*":
        case "/":
        case "%":
            return 11;
        default:
            return 0;
        }
    }

    private Node binary(int least) {
        Node left = unary();
        while (true) {
            int rank = rank(peek(0));
            if (rank == 0 || rank <= least) {
                return left;
            }
            String sign = in.get(at++).text;
            left = new Node(Kind.BINARY, sign, left, binary(rank));
        }
    }

    private Node unary() {
        Token token = peek(0);
        if (token.kind == Token.SIGN) {
            switch (token.text) {
            case "+":
            case "-":
            case "!":
            case "~":
            case "++":
            case "--":
                at++;
                return new Node(Kind.UNARY, token.text, unary());
            default:
            }
        }
        return postfix();
    }

    private Node postfix() {
        Node node;
        Token token = peek(0);
        if (take("(")) {
            node = expression();
            need(")");
        } else if (token.kind == Token.NUMBER) {
            at++;
            node = new Node(Kind.NUMBER, token.text);
        } else {
            node = new Node(Kind.NAME, word());
            if (is("[") && (Types.known(node.text) || structs.containsKey(node.text))) {
                Variable array = new Variable(Types.simple(node.text), "");
                sizes(array);
                node.variables = List.of(array);
            }
        }
        while (true) {
            if (is("(") && node.kind == Kind.NAME) {
                at++;
                Node call = new Node(Kind.CALL, node.text);
                call.variables = node.variables;
                while (!take(")")) {
                    if (is("void") && peek(1).is(")")) {
                        at++;
                        continue;
                    }
                    call.kids.add(is("{") ? initial() : assignment());
                    if (!is(")")) {
                        need(",");
                    }
                }
                node = call;
            } else if (take("[")) {
                node = new Node(Kind.INDEX, "", node, expression());
                need("]");
            } else if (take(".")) {
                String field = word();
                if (field.equals("length") && take("(")) {
                    need(")");
                    field = "length()";
                }
                node = new Node(Kind.FIELD, field, node);
            } else if (is("++") || is("--")) {
                node = new Node(Kind.POSTFIX, in.get(at++).text, node);
            } else {
                return node;
            }
        }
    }
}
