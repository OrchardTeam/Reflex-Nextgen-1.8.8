/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.glsl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class Preprocessor {
    private final Map<String, Macro> macros = new HashMap<>();
    private final List<Token> out = new ArrayList<>();
    private final StringBuilder notes = new StringBuilder();
    private final StringBuilder pending = new StringBuilder();
    private final Set<String> busy = new HashSet<>();

    private int version = 110;
    private List<String> lines;

    public void define(String name, String value) {
        macros.put(name, new Macro(null, Lexer.read(value)));
    }

    public List<Token> tokens() {
        return out;
    }

    public List<String> lines(String source) {
        lines = new ArrayList<>();
        run(source);
        return lines;
    }

    public String notes() {
        return notes.toString();
    }

    public int version() {
        return version;
    }

    public void run(String source) {
        String text = lines != null ? source.replace("\\\r\n", " ").replace("\\\n", " ").replace("\r", "") : strip(source);
        List<int[]> stack = new ArrayList<>();
        boolean live = true;
        int at = 0;
        int end = text.length();
        while (at < end) {
            int stop = text.indexOf('\n', at);
            if (stop < 0) {
                stop = end;
            }
            String line = text.substring(at, stop);
            at = stop + 1;
            int first = 0;
            while (first < line.length() && (line.charAt(first) == ' ' || line.charAt(first) == '\t')) {
                first++;
            }
            if (first == line.length() || line.charAt(first) != '#') {
                if (live) {
                    text(line);
                }
                continue;
            }
            String rest = line.substring(first + 1).trim();
            int split = 0;
            while (split < rest.length() && Lexer.word(rest.charAt(split))) {
                split++;
            }
            String name = rest.substring(0, split);
            rest = clean(rest.substring(split)).trim();
            if (name.equals("if") || name.equals("ifdef") || name.equals("ifndef")) {
                flush();
                boolean yes = live && (name.equals("if") ? test(rest) : macros.containsKey(word(rest)) == name.equals("ifdef"));
                stack.add(new int[] { live ? 1 : 0, yes ? 1 : 0 });
                live = yes;
            } else if (name.equals("elif") && !stack.isEmpty()) {
                flush();
                int[] top = stack.get(stack.size() - 1);
                live = top[0] == 1 && top[1] == 0 && test(rest);
                top[1] |= live ? 1 : 0;
            } else if (name.equals("else") && !stack.isEmpty()) {
                flush();
                int[] top = stack.get(stack.size() - 1);
                live = top[0] == 1 && top[1] == 0;
                top[1] = 1;
            } else if (name.equals("endif") && !stack.isEmpty()) {
                flush();
                live = stack.remove(stack.size() - 1)[0] == 1;
            } else if (live && name.equals("define")) {
                flush();
                define(rest);
            } else if (live && name.equals("undef")) {
                flush();
                macros.remove(word(rest));
            } else if (live && name.equals("version")) {
                List<Token> parts = Lexer.read(rest);
                if (!parts.isEmpty() && parts.get(0).kind == Token.NUMBER) {
                    version = Integer.parseInt(parts.get(0).text);
                }
            }
        }
        flush();
    }

    private static String strip(String source) {
        StringBuilder text = new StringBuilder(source.length());
        int end = source.length();
        for (int i = 0; i < end; i++) {
            char c = source.charAt(i);
            if (c == '\r') {
                continue;
            }
            if (c == '\\') {
                int next = i + 1;
                while (next < end && (source.charAt(next) == ' ' || source.charAt(next) == '\r')) {
                    next++;
                }
                if (next < end && source.charAt(next) == '\n') {
                    text.append(' ');
                    i = next;
                    continue;
                }
            }
            if (c == '/' && i + 1 < end && source.charAt(i + 1) == '/') {
                int stop = source.indexOf('\n', i);
                stop = stop < 0 ? end : stop;
                text.append('\u0001').append(source, i + 2, stop).append('\u0002');
                i = stop - 1;
                continue;
            }
            if (c == '/' && i + 1 < end && source.charAt(i + 1) == '*') {
                int stop = source.indexOf("*/", i + 2);
                stop = stop < 0 ? end : stop;
                text.append('\u0001').append(source.substring(i + 2, stop).replace('\n', '\u0003').replace('\r', ' ')).append('\u0002');
                i = stop + 1;
                continue;
            }
            text.append(c);
        }
        return text.toString();
    }

    private static String clean(String line) {
        int from = line.indexOf('\u0001');
        while (from >= 0) {
            int to = line.indexOf('\u0002', from);
            line = line.substring(0, from) + " " + (to < 0 ? "" : line.substring(to + 1));
            from = line.indexOf('\u0001');
        }
        return line;
    }

    private void text(String line) {
        if (lines != null) {
            lines.add(line);
            return;
        }
        int from = line.indexOf('\u0001');
        while (from >= 0) {
            int to = line.indexOf('\u0002', from);
            if (to < 0) {
                to = line.length() - 1;
            }
            notes.append(line, from + 1, to).append('\u0003');
            line = line.substring(0, from) + " " + line.substring(to + 1);
            from = line.indexOf('\u0001');
        }
        pending.append(line).append('\n');
    }

    private void flush() {
        if (pending.length() > 0) {
            expand(Lexer.read(pending.toString()), out);
            pending.setLength(0);
        }
    }

    private static String word(String text) {
        int end = 0;
        while (end < text.length() && (Lexer.word(text.charAt(end)) || Lexer.digit(text.charAt(end)))) {
            end++;
        }
        return text.substring(0, end);
    }

    private void define(String rest) {
        String name = word(rest);
        if (name.isEmpty()) {
            return;
        }
        List<String> params = null;
        String body = rest.substring(name.length());
        if (body.startsWith("(")) {
            int close = body.indexOf(')');
            params = new ArrayList<>();
            for (Token token : Lexer.read(body.substring(1, close))) {
                if (token.kind == Token.WORD) {
                    params.add(token.text);
                }
            }
            body = body.substring(close + 1);
        }
        macros.put(name, new Macro(params, Lexer.read(body)));
    }

    private void expand(List<Token> in, List<Token> to) {
        for (int i = 0; i < in.size(); i++) {
            Token token = in.get(i);
            Macro macro = token.kind == Token.WORD ? macros.get(token.text) : null;
            if (macro == null || busy.contains(token.text)) {
                to.add(token);
                continue;
            }
            List<Token> body = macro.body;
            if (macro.params != null) {
                if (i + 1 >= in.size() || !in.get(i + 1).is("(")) {
                    to.add(token);
                    continue;
                }
                List<List<Token>> args = new ArrayList<>();
                i = args(in, i + 2, args);
                body = fill(macro, args);
            }
            busy.add(token.text);
            List<Token> done = new ArrayList<>();
            expand(body, done);
            busy.remove(token.text);
            if (!done.isEmpty() && i + 1 < in.size() && in.get(i + 1).is("(")) {
                Token last = done.get(done.size() - 1);
                Macro more = last.kind == Token.WORD ? macros.get(last.text) : null;
                if (more != null && more.params != null && !busy.contains(last.text)) {
                    done.remove(done.size() - 1);
                    to.addAll(done);
                    List<Token> tail = new ArrayList<>(in.subList(i + 1, in.size()));
                    tail.add(0, last);
                    expand(tail, to);
                    return;
                }
            }
            to.addAll(done);
        }
    }

    private static int args(List<Token> in, int at, List<List<Token>> args) {
        int deep = 0;
        List<Token> arg = new ArrayList<>();
        for (; at < in.size(); at++) {
            Token token = in.get(at);
            if (token.is("(") || token.is("[")) {
                deep++;
            } else if (token.is(")") && deep == 0) {
                break;
            } else if (token.is(")") || token.is("]")) {
                deep--;
            } else if (token.is(",") && deep == 0) {
                args.add(arg);
                arg = new ArrayList<>();
                continue;
            }
            arg.add(token);
        }
        args.add(arg);
        return at;
    }

    private List<Token> fill(Macro macro, List<List<Token>> args) {
        List<Token> body = new ArrayList<>();
        for (int i = 0; i < macro.body.size(); i++) {
            Token token = macro.body.get(i);
            if (token.is("##") && !body.isEmpty() && i + 1 < macro.body.size()) {
                Token next = macro.body.get(++i);
                int index = macro.params.indexOf(next.text);
                List<Token> right = index >= 0 && index < args.size() ? args.get(index) : List.of(next);
                Token left = body.remove(body.size() - 1);
                String joined = left.text + (right.isEmpty() ? "" : right.get(0).text);
                body.addAll(Lexer.read(joined));
                for (int j = 1; j < right.size(); j++) {
                    body.add(right.get(j));
                }
                continue;
            }
            int index = token.kind == Token.WORD ? macro.params.indexOf(token.text) : -1;
            if (index < 0) {
                body.add(token);
            } else if (index < args.size()) {
                if (i + 1 < macro.body.size() && macro.body.get(i + 1).is("##")) {
                    body.addAll(args.get(index));
                } else {
                    expand(args.get(index), body);
                }
            }
        }
        return body;
    }

    private boolean test(String text) {
        List<Token> in = Lexer.read(text);
        List<Token> ready = new ArrayList<>();
        for (int i = 0; i < in.size(); i++) {
            Token token = in.get(i);
            if (token.is("defined")) {
                boolean open = i + 1 < in.size() && in.get(i + 1).is("(");
                int at = open ? i + 2 : i + 1;
                boolean has = at < in.size() && macros.containsKey(in.get(at).text);
                ready.add(new Token(Token.NUMBER, has ? "1" : "0"));
                i = open ? at + 1 : at;
            } else {
                ready.add(token);
            }
        }
        List<Token> done = new ArrayList<>();
        expand(ready, done);
        return new Test(done).run() != 0;
    }

    private static class Test {
        private final List<Token> in;
        private int at;

        Test(List<Token> in) {
            this.in = in;
        }

        double run() {
            return in.isEmpty() ? 0 : binary(0);
        }

        private String peek() {
            return at < in.size() ? in.get(at).text : "";
        }

        private static int rank(String sign) {
            switch (sign) {
            case "||":
                return 1;
            case "&&":
                return 2;
            case "|":
                return 3;
            case "^":
                return 4;
            case "&":
                return 5;
            case "==":
            case "!=":
                return 6;
            case "<":
            case ">":
            case "<=":
            case ">=":
                return 7;
            case "<<":
            case ">>":
                return 8;
            case "+":
            case "-":
                return 9;
            case "*":
            case "/":
            case "%":
                return 10;
            default:
                return 0;
            }
        }

        private double binary(int least) {
            double left = unary();
            while (true) {
                String sign = peek();
                int rank = rank(sign);
                if (rank == 0 || rank <= least) {
                    return left;
                }
                at++;
                double right = binary(rank);
                left = apply(sign, left, right);
            }
        }

        private static double apply(String sign, double a, double b) {
            switch (sign) {
            case "||":
                return a != 0 || b != 0 ? 1 : 0;
            case "&&":
                return a != 0 && b != 0 ? 1 : 0;
            case "|":
                return (int) a | (int) b;
            case "^":
                return (int) a ^ (int) b;
            case "&":
                return (int) a & (int) b;
            case "==":
                return a == b ? 1 : 0;
            case "!=":
                return a != b ? 1 : 0;
            case "<":
                return a < b ? 1 : 0;
            case ">":
                return a > b ? 1 : 0;
            case "<=":
                return a <= b ? 1 : 0;
            case ">=":
                return a >= b ? 1 : 0;
            case "<<":
                return (int) a << (int) b;
            case ">>":
                return (int) a >> (int) b;
            case "+":
                return a + b;
            case "-":
                return a - b;
            case "*":
                return a * b;
            case "/":
                return b == 0 ? 0 : a == Math.floor(a) && b == Math.floor(b) ? (int) (a / b) : a / b;
            default:
                return b == 0 ? 0 : a % b;
            }
        }

        private double unary() {
            if (at >= in.size()) {
                return 0;
            }
            Token token = in.get(at++);
            if (token.is("!")) {
                return unary() == 0 ? 1 : 0;
            } else if (token.is("-")) {
                return -unary();
            } else if (token.is("+")) {
                return unary();
            } else if (token.is("~")) {
                return ~(int) unary();
            } else if (token.is("(")) {
                double value = binary(0);
                at++;
                return value;
            } else if (token.kind == Token.NUMBER) {
                return value(token.text);
            }
            if (token.is("true")) {
                return 1;
            }
            if (at < in.size() && in.get(at).is("(")) {
                int deep = 0;
                do {
                    deep += in.get(at).is("(") ? 1 : in.get(at).is(")") ? -1 : 0;
                    at++;
                } while (at < in.size() && deep > 0);
            }
            return 0;
        }
    }

    static double value(String text) {
        try {
            String number = text.toLowerCase();
            if (number.startsWith("0x")) {
                return Long.parseLong(number.substring(2).replace("u", ""), 16);
            }
            while (number.endsWith("f") || number.endsWith("l") || number.endsWith("u")) {
                number = number.substring(0, number.length() - 1);
            }
            return Double.parseDouble(number);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
