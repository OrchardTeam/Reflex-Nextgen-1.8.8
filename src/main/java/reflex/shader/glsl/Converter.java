/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.glsl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import reflex.shader.glsl.Node.Kind;

public class Converter {
    private final Parser parser;
    private final Converted out;
    private final Map<String, List<Function>> functions = new HashMap<>();
    private final Map<String, Variable> globals = new LinkedHashMap<>();
    private final Set<String> used = new HashSet<>();
    private final Set<String> changed = new HashSet<>();
    private final List<Map<String, Variable>> scopes = new ArrayList<>();

    private String returns;

    private Converter(List<Token> tokens, boolean vertex) {
        parser = new Parser(tokens);
        out = new Converted(vertex);
    }

    public static Converted convert(List<Token> tokens, boolean vertex) {
        return new Converter(tokens, vertex).run();
    }

    private Converted run() {
        for (Object item : parser.items) {
            if (item instanceof Function) {
                Function function = (Function) item;
                functions.computeIfAbsent(function.name, k -> new ArrayList<>()).add(function);
                function.label = function.name.equals("main") ? "main_" : Builtins.taken(function.name) ? "r_" + function.name.replace("__", "_")
                        : function.name;
            } else if (item instanceof Variable) {
                Variable variable = (Variable) item;
                if (!globals.containsKey(variable.name) || variable.init != null) {
                    globals.put(variable.name, variable);
                }
                variable.label = label(variable.name);
            }
        }
        if (!functions.containsKey("main")) {
            throw new GlslException("no main function");
        }
        reach("main");

        scopes.add(new HashMap<>());
        scopes.get(0).putAll(globals);

        StringBuilder body = new StringBuilder();
        StringBuilder start = new StringBuilder();
        StringBuilder structs = new StringBuilder();
        for (Object item : parser.items) {
            if (item instanceof Struct) {
                struct((Struct) item, structs);
            } else if (item instanceof Variable) {
                Variable variable = (Variable) item;
                if (used.contains(variable.name) && globals.get(variable.name) == variable) {
                    global(variable, body, start);
                }
            } else {
                Function function = (Function) item;
                if (used.contains(function.name) && function.body != null) {
                    function(function, body);
                }
            }
        }
        for (Variable variable : globals.values()) {
            if (variable.constant && variable.init != null && variable.sizes.isEmpty()) {
                constant(variable);
            }
        }
        out.structs = structs.toString();
        out.body = body.toString();
        out.start = start.toString();
        return out;
    }

    private void constant(Variable variable) {
        Node init = variable.init;
        String sign = "";
        if (init.kind == Kind.UNARY) {
            sign = init.text;
            init = init.kid(0);
        }
        if (init.kind == Kind.NUMBER || init.kind == Kind.NAME) {
            out.constants.put(variable.name, sign + init.text);
        }
    }

    public static String label(String name) {
        return Builtins.taken(name) ? "r_" + name.replace("__", "_u") + (name.endsWith("_") ? "e" : "") : name;
    }

    private void reach(String name) {
        if (!used.add(name)) {
            return;
        }
        List<Function> all = functions.get(name);
        if (all != null) {
            for (Function function : all) {
                for (Variable param : function.params) {
                    reachSizes(param);
                }
                if (function.body != null) {
                    walk(function.body);
                }
            }
        }
        Variable variable = globals.get(name);
        if (variable != null) {
            reachSizes(variable);
            if (variable.init != null) {
                walk(variable.init);
            }
        }
    }

    private void reachSizes(Variable variable) {
        for (Node size : variable.sizes) {
            if (size != null) {
                walk(size);
            }
        }
    }

    private void walk(Node node) {
        if (node.kind == Kind.NAME || node.kind == Kind.CALL) {
            reach(node.text);
        }
        if (node.kind == Kind.ASSIGN || (node.kind == Kind.UNARY || node.kind == Kind.POSTFIX) && node.text.length() == 2) {
            change(node.kid(0));
        }
        if (node.kind == Kind.CALL && functions.containsKey(node.text)) {
            for (Function function : functions.get(node.text)) {
                for (int i = 0; i < node.kids.size() && i < function.params.size(); i++) {
                    if (function.params.get(i).storage.endsWith("out")) {
                        change(node.kid(i));
                    }
                }
            }
        }
        if (node.variables != null) {
            for (Variable variable : node.variables) {
                reachSizes(variable);
                if (variable.init != null) {
                    walk(variable.init);
                }
            }
        }
        for (Node kid : node.kids) {
            walk(kid);
        }
    }

    private void change(Node node) {
        while (node.kind == Kind.INDEX || node.kind == Kind.FIELD) {
            node = node.kid(0);
        }
        changed.add(node.text);
    }

    private void struct(Struct struct, StringBuilder body) {
        body.append("struct ").append(struct.name).append(" {\n");
        for (Variable field : struct.fields) {
            field.label = label(field.name);
            field.type = type(field, null);
            body.append(declare(field.type, field.label)).append(";\n");
        }
        body.append("};\n");
    }

    private String type(Variable variable, Node init) {
        StringBuilder type = new StringBuilder(variable.type);
        for (int i = 0; i < variable.sizes.size(); i++) {
            Node size = variable.sizes.get(i);
            if (size != null) {
                Integer count = count(size);
                type.append('[').append(count != null ? String.valueOf(count) : emit(size).code).append(']');
            } else if (init != null && init.kind == Kind.LIST) {
                type.append('[').append(init.kids.size()).append(']');
            } else if (init != null) {
                String made = emit(init).type;
                int from = made.indexOf('[');
                type.append(from < 0 ? "[1]" : made.substring(from));
                break;
            } else {
                type.append("[]");
            }
        }
        return type.toString();
    }

    private Integer count(Node node) {
        if (node.kind == Kind.NUMBER) {
            return (int) Preprocessor.value(node.text);
        }
        if (node.kind == Kind.NAME) {
            Variable variable = find(node.text);
            return variable != null && variable.constant && variable.init != null && !changed.contains(node.text) ? count(variable.init) : null;
        }
        if (node.kind == Kind.CALL && node.kids.size() == 1 && (node.text.equals("int") || node.text.equals("uint"))) {
            return count(node.kid(0));
        }
        if (node.kind == Kind.BINARY) {
            Integer a = count(node.kid(0));
            Integer b = count(node.kid(1));
            if (a != null && b != null) {
                switch (node.text) {
                case "+":
                    return a + b;
                case "-":
                    return a - b;
                case "*":
                    return a * b;
                case "/":
                    return b == 0 ? null : (Integer) (a / b);
                default:
                }
            }
        }
        return null;
    }

    private static String declare(String type, String name) {
        int from = type.indexOf('[');
        return from < 0 ? type + " " + name : type.substring(0, from) + " " + name + type.substring(from);
    }

    private void global(Variable variable, StringBuilder body, StringBuilder start) {
        String storage = variable.storage;
        if (storage.equals("uniform")) {
            variable.type = type(variable, null);
            variable.sizes.clear();
            if (variable.type.contains("image2D") || variable.type.contains("image3D")) {
                throw new GlslException("images are not supported");
            }
            out.uniforms.put(variable.name, variable);
            if (changed.contains(variable.name) && !Types.sampler(variable.type)) {
                copy(variable, body, start);
            }
            return;
        }
        boolean takes = storage.equals("in") || storage.equals("attribute") || storage.equals("varying") && !out.vertex;
        if (takes || storage.equals("out") || storage.equals("varying")) {
            variable.type = type(variable, null);
            variable.sizes.clear();
            if (takes && out.vertex) {
                out.attributes.put(variable.name, variable);
            } else if (takes) {
                out.takes.put(variable.name, variable);
                if (changed.contains(variable.name)) {
                    copy(variable, body, start);
                }
            } else if (out.vertex) {
                out.gives.put(variable.name, variable);
            } else {
                out.targets.add(variable);
            }
            return;
        }
        String type = type(variable, variable.init);
        variable.sizes.clear();
        variable.type = type;
        if (variable.init == null) {
            body.append(declare(type, variable.label)).append(";\n");
            return;
        }
        boolean steady = !changed.contains(variable.name) && steady(variable.init);
        Value init = initial(variable.init, type);
        if (steady) {
            variable.steady = variable.constant;
            body.append(variable.constant ? "const " : "").append(declare(type, variable.label)).append(" = ").append(init.code).append(";\n");
        } else {
            variable.constant = false;
            body.append(declare(type, variable.label)).append(";\n");
            start.append(variable.label).append(" = ").append(init.code).append(";\n");
        }
    }

    private void copy(Variable variable, StringBuilder body, StringBuilder start) {
        String from = variable.label;
        variable.label = "c_" + from;
        body.append(declare(variable.type, variable.label)).append(";\n");
        start.append(variable.label).append(" = ").append(from).append(";\n");
    }

    private boolean steady(Node node) {
        switch (node.kind) {
        case NUMBER:
            return true;
        case NAME: {
            if (node.text.equals("true") || node.text.equals("false")) {
                return true;
            }
            Variable variable = find(node.text);
            return variable != null && variable.steady;
        }
        case CALL:
            if (functions.containsKey(node.text) || !type(node.text) && !Builtins.pure(node.text)) {
                return false;
            }
            break;
        case ASSIGN:
        case POSTFIX:
        case COMMA:
            return false;
        default:
        }
        for (Node kid : node.kids) {
            if (!steady(kid)) {
                return false;
            }
        }
        return true;
    }

    private boolean type(String name) {
        return Types.known(name) || parser.structs.containsKey(name);
    }

    private void function(Function function, StringBuilder body) {
        scopes.add(new HashMap<>());
        body.append(result(function)).append(' ').append(function.label).append('(');
        for (int i = 0; i < function.params.size(); i++) {
            Variable param = function.params.get(i);
            param.type = type(param, null);
            param.sizes.clear();
            param.label = label(param.name);
            put(param);
            String storage = param.storage.equals("out") || param.storage.equals("inout") ? param.storage + " " : "";
            body.append(i > 0 ? ", " : "").append(storage).append(declare(param.type, param.label));
        }
        body.append(") ");
        returns = result(function);
        block(function.body, body, false);
        scopes.remove(scopes.size() - 1);
    }

    private String result(Function function) {
        if (function.sizes.isEmpty()) {
            return function.type;
        }
        Variable made = new Variable(function.type, "");
        made.sizes = function.sizes;
        return type(made, null);
    }

    private void put(Variable variable) {
        scopes.get(scopes.size() - 1).put(variable.name, variable);
    }

    private Variable find(String name) {
        for (int i = scopes.size() - 1; i >= 0; i--) {
            Variable variable = scopes.get(i).get(name);
            if (variable != null) {
                return variable;
            }
        }
        return null;
    }

    private void block(Node block, StringBuilder body, boolean scope) {
        if (scope) {
            scopes.add(new HashMap<>());
        }
        body.append("{\n");
        for (Node kid : block.kids) {
            statement(kid, body);
        }
        body.append("}\n");
        if (scope) {
            scopes.remove(scopes.size() - 1);
        }
    }

    private void inner(Node node, StringBuilder body) {
        if (node.kind == Kind.BLOCK) {
            block(node, body, true);
        } else {
            scopes.add(new HashMap<>());
            body.append("{\n");
            statement(node, body);
            body.append("}\n");
            scopes.remove(scopes.size() - 1);
        }
    }

    private String truth(Node node) {
        Value value = emit(node);
        return value.type.equals("bool") ? value.code : "bool(" + value.code + ")";
    }

    private void statement(Node node, StringBuilder body) {
        switch (node.kind) {
        case BLOCK:
            block(node, body, true);
            break;
        case DECLARE:
            for (Variable variable : node.variables) {
                local(variable, body);
            }
            break;
        case EXPRESSION:
            body.append(emit(node.kid(0)).code).append(";\n");
            break;
        case IF:
            body.append("if (").append(truth(node.kid(0))).append(") ");
            inner(node.kid(1), body);
            if (node.kids.size() > 2) {
                body.append("else ");
                inner(node.kid(2), body);
            }
            break;
        case FOR: {
            scopes.add(new HashMap<>());
            Node first = node.kid(0);
            StringBuilder start = new StringBuilder();
            boolean apart = first.kind == Kind.DECLARE && first.variables.size() > 1;
            statement(first, apart ? body.append("{\n") : start);
            String init = start.toString().trim();
            body.append("for (").append(init.isEmpty() ? ";" : init).append(' ');
            body.append(node.kid(1).kind == Kind.NOTHING ? "" : truth(node.kid(1))).append("; ");
            body.append(node.kid(2).kind == Kind.NOTHING ? "" : emit(node.kid(2)).code).append(") ");
            inner(node.kid(3), body);
            body.append(apart ? "}\n" : "");
            scopes.remove(scopes.size() - 1);
            break;
        }
        case WHILE:
            body.append("while (").append(truth(node.kid(0))).append(") ");
            inner(node.kid(1), body);
            break;
        case DO:
            body.append("do ");
            inner(node.kid(0), body);
            body.append("while (").append(truth(node.kid(1))).append(");\n");
            break;
        case RETURN:
            body.append("return");
            if (!node.kids.isEmpty()) {
                body.append(' ').append(emit(node.kid(0)).to(returns).code);
            }
            body.append(";\n");
            break;
        case JUMP:
            body.append(node.text).append(";\n");
            break;
        case SWITCH:
            Value test = emit(node.kid(0));
            body.append(test.type.equals("int") ? "switch (" : "switch (int").append(test.type.equals("int") ? "" : "(").append(test.code)
                    .append(test.type.equals("int") ? ") " : ")) ");
            block(node.kid(1), body, true);
            break;
        case CASE:
            body.append(node.text).append(node.kids.isEmpty() ? "" : " " + emit(node.kid(0)).code).append(":\n");
            break;
        default:
        }
    }

    private void local(Variable variable, StringBuilder body) {
        String type = type(variable, variable.init);
        Value init = variable.init != null ? initial(variable.init, type) : null;
        boolean steady = variable.constant && init != null && steady(variable.init);
        Variable made = new Variable(type, variable.name);
        made.init = variable.init;
        made.constant = variable.constant;
        made.steady = steady;
        made.label = label(variable.name);
        put(made);
        body.append(steady ? "const " : "").append(declare(type, made.label));
        if (init != null) {
            body.append(" = ").append(init.code);
        }
        body.append(";\n");
    }

    private Value initial(Node node, String type) {
        if (node.kind != Kind.LIST) {
            return emit(node).to(type);
        }
        List<Value> parts = new ArrayList<>();
        Struct struct = parser.structs.get(type);
        String element = Types.element(type);
        for (int i = 0; i < node.kids.size(); i++) {
            parts.add(initial(node.kid(i), struct != null ? struct.fields.get(i).type : element));
        }
        return new Value(Builtins.join(type, parts), type);
    }

    private Value emit(Node node) {
        switch (node.kind) {
        case NUMBER:
            return number(node.text);
        case NAME:
            return name(node.text);
        case BINARY:
            return binary(node.text, emit(node.kid(0)), emit(node.kid(1)));
        case UNARY: {
            Value value = emit(node.kid(0));
            if (node.text.equals("-") && value.plain) {
                return new Value("(-" + value.code + ")", value.type);
            }
            return new Value("(" + node.text + value.code + ")", value.type);
        }
        case POSTFIX: {
            Value value = emit(node.kid(0));
            return new Value("(" + value.code + node.text + ")", value.type);
        }
        case ASSIGN:
            return assign(node.text, emit(node.kid(0)), emit(node.kid(1)));
        case CHOOSE: {
            Value yes = emit(node.kid(1));
            Value no = emit(node.kid(2));
            if (!yes.type.equals(no.type)) {
                if (Types.size(yes.type) > 0 && Types.size(no.type) > 0) {
                    char base = Types.wider(Types.base(yes.type), Types.base(no.type));
                    int size = Math.max(Types.size(yes.type), Types.size(no.type));
                    yes = yes.wide(base, size);
                    no = no.wide(base, size);
                }
            }
            return new Value("(" + truth(node.kid(0)) + " ? " + yes.code + " : " + no.code + ")", yes.type);
        }
        case COMMA: {
            Value first = emit(node.kid(0));
            Value last = emit(node.kid(1));
            return new Value(first.code + ", " + last.code, last.type);
        }
        case INDEX: {
            Value array = emit(node.kid(0));
            Value index = emit(node.kid(1));
            String code = index.code;
            if (Types.base(index.type) == 'f') {
                code = "int(" + code + ")";
            }
            return new Value(array.code + "[" + code + "]", Types.element(array.type));
        }
        case FIELD:
            return field(node.text, emit(node.kid(0)));
        case CALL:
            return call(node);
        default:
            throw new GlslException("unexpected " + node.kind);
        }
    }

    private static Value number(String text) {
        String number = text.toLowerCase();
        if (number.startsWith("0x")) {
            return new Value(number, number.endsWith("u") ? "uint" : "int");
        }
        if (number.endsWith("u")) {
            return new Value(number, "uint");
        }
        boolean real = number.indexOf('.') >= 0 || number.indexOf('e') >= 0 || number.endsWith("f");
        while (number.endsWith("f") || number.endsWith("l")) {
            number = number.substring(0, number.length() - 1);
        }
        if (!real) {
            return new Value(number, "int", number.length() == 1 || number.charAt(0) != '0');
        }
        return new Value(number.indexOf('.') < 0 && number.indexOf('e') < 0 ? number + ".0" : number, "float");
    }

    private Value name(String text) {
        if (text.equals("true") || text.equals("false")) {
            return new Value(text, "bool");
        }
        Variable variable = find(text);
        if (variable != null) {
            return new Value(variable.label, variable.type);
        }
        String type = Builtins.type(text);
        if (type == null) {
            throw new GlslException("unknown name " + text);
        }
        out.builtins.add(text);
        boolean kept = text.equals("gl_Position") || text.equals("gl_PointSize") || text.equals("gl_VertexID") || text.equals("gl_InstanceID")
                || text.equals("gl_FragCoord") || text.equals("gl_FrontFacing") || text.equals("gl_PointCoord") || text.equals("gl_FragDepth");
        if (text.equals("gl_FragColor")) {
            out.broadcasts = true;
            return new Value("x_FragData[0]", type);
        }
        return new Value(kept ? text : "x_" + text.substring(3), type);
    }

    private Value field(String field, Value value) {
        if (field.equals("length()")) {
            return new Value(value.code + ".length()", "int");
        }
        if (value.type.equals("FogState")) {
            return new Value(value.code + "." + field, field.equals("color") ? "vec4" : "float");
        }
        Struct struct = parser.structs.get(value.type);
        if (struct != null) {
            for (Variable variable : struct.fields) {
                if (variable.name.equals(field)) {
                    return new Value(value.code + "." + variable.label, variable.type);
                }
            }
            throw new GlslException("no field " + field + " in " + value.type);
        }
        if (Types.size(value.type) == 0) {
            throw new GlslException("no field " + field + " in " + value.type);
        }
        if (Types.size(value.type) == 1) {
            return field.length() == 1 ? value : new Value(Types.vector(Types.base(value.type), field.length()) + "(" + value.code + ")",
                    Types.vector(Types.base(value.type), field.length()));
        }
        return new Value(value.code + "." + field, Types.vector(Types.base(value.type), field.length()));
    }

    private static Value binary(String sign, Value a, Value b) {
        String type;
        switch (sign) {
        case "&&":
        case "||":
        case "^^":
            type = "bool";
            break;
        case "<<":
        case ">>":
            type = a.type;
            break;
        case "==":
        case "!=":
        case "<":
        case ">":
        case "<=":
        case ">=": {
            type = "bool";
            if (Types.size(a.type) > 0 && Types.size(b.type) > 0 && Types.base(a.type) != 'b') {
                char base = Types.wider(Types.base(a.type), Types.base(b.type));
                a = a.wide(base, 1);
                b = b.wide(base, 1);
            }
            break;
        }
        default: {
            boolean left = Types.matrix(a.type);
            boolean right = Types.matrix(b.type);
            if (left || right) {
                a = a.wide('f', 1);
                b = b.wide('f', 1);
                type = left ? a.type : b.type;
                if (sign.equals("*")) {
                    if (left && right) {
                        type = Types.matrix(Types.columns(b.type), Types.rows(a.type));
                    } else if (left && Types.size(b.type) > 1) {
                        type = "vec" + Types.rows(a.type);
                    } else if (right && Types.size(a.type) > 1) {
                        type = "vec" + Types.columns(b.type);
                    }
                }
                break;
            }
            char base = Types.wider(Types.base(a.type), Types.base(b.type));
            a = a.wide(base, 1);
            b = b.wide(base, 1);
            type = Types.vector(base, Math.max(Types.size(a.type), Types.size(b.type)));
            if (sign.equals("%") && base == 'f') {
                return new Value("mod(" + a.code + ", " + b.code + ")", type);
            }
        }
        }
        return new Value("(" + a.code + " " + sign + " " + b.code + ")", type);
    }

    private static Value assign(String sign, Value to, Value from) {
        if (sign.equals("=")) {
            from = from.to(to.type);
        } else if (!sign.equals("<<=") && !sign.equals(">>=") && Types.size(from.type) > 0) {
            char base = Types.matrix(to.type) ? 'f' : Types.base(to.type);
            if (base == 'i' && Types.base(from.type) == 'f') {
                Value sum = binary(sign.substring(0, sign.length() - 1), to, from);
                return new Value("(" + to.code + " = " + to.type + "(" + sum.code + "))", to.type);
            }
            from = from.wide(base, 1);
        }
        return new Value("(" + to.code + " " + sign + " " + from.code + ")", to.type);
    }

    private Value call(Node node) {
        List<Value> args = new ArrayList<>();
        String name = Types.simple(node.text);
        if (type(name)) {
            String type = name;
            if (node.variables != null) {
                Variable array = node.variables.get(0);
                StringBuilder sized = new StringBuilder(name);
                for (int i = 0; i < array.sizes.size(); i++) {
                    Node size = array.sizes.get(i);
                    Integer count = size == null ? Integer.valueOf(node.kids.size()) : count(size);
                    sized.append('[').append(count != null ? String.valueOf(count) : emit(size).code).append(']');
                }
                type = sized.toString();
            }
            Struct struct = parser.structs.get(type);
            boolean array = type.indexOf('[') >= 0;
            for (int i = 0; i < node.kids.size(); i++) {
                String wanted = struct != null ? struct.fields.get(i).type : array ? Types.element(type) : null;
                args.add(wanted != null ? initial(node.kid(i), wanted) : emit(node.kid(i)));
            }
            return new Value(Builtins.join(type, args), type);
        }
        for (Node kid : node.kids) {
            args.add(emit(kid));
        }
        List<Function> all = functions.get(node.text);
        if (all != null) {
            Function best = null;
            int least = Integer.MAX_VALUE;
            for (Function function : all) {
                int cost = cost(function, args);
                if (cost >= 0 && cost < least) {
                    least = cost;
                    best = function;
                }
            }
            if (best != null) {
                List<Value> ready = new ArrayList<>();
                for (int i = 0; i < args.size(); i++) {
                    Variable param = best.params.get(i);
                    ready.add(param.storage.endsWith("out") ? args.get(i) : args.get(i).to(wanted(param)));
                }
                return new Value(Builtins.join(best.label, ready), result(best));
            }
            if (!Builtins.taken(node.text)) {
                StringBuilder types = new StringBuilder();
                for (Value arg : args) {
                    types.append(' ').append(arg.type);
                }
                throw new GlslException("no " + node.text + " that takes" + types);
            }
        }
        return Builtins.call(out, node.text, args);
    }

    private String wanted(Variable param) {
        return param.sizes.isEmpty() ? param.type : type(param, null);
    }

    private int cost(Function function, List<Value> args) {
        if (function.params.size() != args.size()) {
            return -1;
        }
        int cost = 0;
        for (int i = 0; i < args.size(); i++) {
            String wanted = wanted(function.params.get(i));
            String given = args.get(i).type;
            if (wanted.equals(given)) {
                continue;
            }
            if (Types.converts(given, wanted)) {
                cost += Types.base(wanted) == 'f' ? 2 : 1;
            } else if (wanted.indexOf('[') < 0 || given.indexOf('[') < 0) {
                return -1;
            }
        }
        return cost;
    }
}
