/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.render;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import reflex.shader.glsl.Lexer;
import reflex.shader.glsl.Token;

public class Expression {
    private static final Map<String, float[]> smooth = new HashMap<>();
    private static int ids;

    private interface Part {
        float[] run(Uniforms uniforms);
    }

    private final List<Token> in;
    private int at;
    private final Part root;

    public Expression(String text) {
        in = Lexer.read(text);
        root = binary(0);
    }

    public float[] run(Uniforms uniforms) {
        return root.run(uniforms);
    }

    public static void reset() {
        smooth.clear();
    }

    private boolean take(String text) {
        if (at < in.size() && in.get(at).is(text)) {
            at++;
            return true;
        }
        return false;
    }

    private static int rank(Token token) {
        switch (token.kind == Token.SIGN ? token.text : "") {
        case "||":
            return 1;
        case "&&":
            return 2;
        case "==":
        case "!=":
            return 3;
        case "<":
        case ">":
        case "<=":
        case ">=":
            return 4;
        case "+":
        case "-":
            return 5;
        case "*":
        case "/":
        case "%":
            return 6;
        default:
            return 0;
        }
    }

    private Part binary(int least) {
        Part left = unary();
        while (at < in.size()) {
            int rank = rank(in.get(at));
            if (rank == 0 || rank <= least) {
                break;
            }
            String sign = in.get(at++).text;
            Part a = left;
            Part b = binary(rank);
            left = u -> new float[] { apply(sign, a.run(u)[0], b.run(u)[0]) };
        }
        return left;
    }

    private static float apply(String sign, float a, float b) {
        switch (sign) {
        case "||":
            return a != 0 || b != 0 ? 1 : 0;
        case "&&":
            return a != 0 && b != 0 ? 1 : 0;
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
        case "+":
            return a + b;
        case "-":
            return a - b;
        case "*":
            return a * b;
        case "/":
            return a / b;
        default:
            return a % b;
        }
    }

    private Part unary() {
        if (take("-")) {
            Part part = unary();
            return u -> new float[] { -part.run(u)[0] };
        }
        if (take("+")) {
            return unary();
        }
        if (take("!")) {
            Part part = unary();
            return u -> new float[] { part.run(u)[0] == 0 ? 1 : 0 };
        }
        if (take("(")) {
            Part part = binary(0);
            take(")");
            return part;
        }
        Token token = in.get(at++);
        if (token.kind == Token.NUMBER) {
            float[] value = { Float.parseFloat(token.text) };
            return u -> value;
        }
        if (take("(")) {
            List<Part> args = new ArrayList<>();
            while (!take(")")) {
                args.add(binary(0));
                take(",");
            }
            return call(token.text, args);
        }
        StringBuilder path = new StringBuilder(token.text);
        while (at + 1 < in.size() && in.get(at).is(".")) {
            path.append('.').append(in.get(at + 1).text);
            at += 2;
        }
        return name(path.toString());
    }

    private static Part name(String name) {
        if (name.equals("true") || name.equals("false") || name.equals("pi")) {
            float[] value = { name.equals("pi") ? (float) Math.PI : name.equals("true") ? 1 : 0 };
            return u -> value;
        }
        int dot = name.indexOf('.');
        String base = dot < 0 ? name : name.substring(0, dot);
        String rest = dot < 0 ? "" : name.substring(dot + 1);
        return u -> {
            float[] value = u.get(base);
            if (value == null) {
                return new float[] { 0 };
            }
            if (rest.isEmpty()) {
                return value;
            }
            int index = 0;
            for (String part : rest.split("\\.")) {
                int found = "xyzw".indexOf(part);
                found = found < 0 ? "rgba".indexOf(part) : found;
                index = index * 4 + (found < 0 ? Integer.parseInt(part) : found);
            }
            return new float[] { index < value.length ? value[index] : 0 };
        };
    }

    private static Part call(String name, List<Part> args) {
        if (name.equals("if")) {
            return u -> {
                for (int i = 0; i + 1 < args.size(); i += 2) {
                    if (args.get(i).run(u)[0] != 0) {
                        return args.get(i + 1).run(u);
                    }
                }
                return args.get(args.size() - 1).run(u);
            };
        }
        if (name.equals("smooth")) {
            String id = "s" + ids++;
            return u -> smooth(id, args, u);
        }
        if (name.startsWith("vec")) {
            return u -> {
                float[] made = new float[args.size()];
                for (int i = 0; i < made.length; i++) {
                    made[i] = args.get(i).run(u)[0];
                }
                return made;
            };
        }
        return u -> {
            double[] v = new double[Math.max(4, args.size())];
            for (int i = 0; i < args.size(); i++) {
                v[i] = args.get(i).run(u)[0];
            }
            return new float[] { (float) math(name, v, args.size()) };
        };
    }

    private static float[] smooth(String id, List<Part> args, Uniforms uniforms) {
        int from = args.size() == 4 || args.size() == 2 && false ? 1 : 0;
        float target = args.get(from).run(uniforms)[0];
        float up = args.size() > from + 1 ? args.get(from + 1).run(uniforms)[0] : 1;
        float down = args.size() > from + 2 ? args.get(from + 2).run(uniforms)[0] : up;
        float[] last = smooth.get(id);
        if (last == null) {
            smooth.put(id, new float[] { target });
            return new float[] { target };
        }
        float[] time = uniforms.get("frameTime");
        float speed = target > last[0] ? up : down;
        float step = speed <= 0 ? 1 : 1 - (float) Math.exp(-(time == null ? 0 : time[0]) * 2.3 / speed);
        last[0] += (target - last[0]) * step;
        return new float[] { last[0] };
    }

    private static double math(String name, double[] v, int count) {
        switch (name) {
        case "sin":
            return Math.sin(v[0]);
        case "cos":
            return Math.cos(v[0]);
        case "tan":
            return Math.tan(v[0]);
        case "asin":
            return Math.asin(v[0]);
        case "acos":
            return Math.acos(v[0]);
        case "atan":
            return Math.atan(v[0]);
        case "atan2":
            return Math.atan2(v[0], v[1]);
        case "torad":
            return Math.toRadians(v[0]);
        case "todeg":
            return Math.toDegrees(v[0]);
        case "min":
        case "max": {
            double best = v[0];
            for (int i = 1; i < count; i++) {
                best = name.equals("min") ? Math.min(best, v[i]) : Math.max(best, v[i]);
            }
            return best;
        }
        case "clamp":
            return Math.max(v[1], Math.min(v[2], v[0]));
        case "abs":
            return Math.abs(v[0]);
        case "floor":
            return Math.floor(v[0]);
        case "ceil":
            return Math.ceil(v[0]);
        case "exp":
            return Math.exp(v[0]);
        case "exp2":
            return Math.pow(2, v[0]);
        case "exp10":
            return Math.pow(10, v[0]);
        case "log":
            return count > 1 ? Math.log(v[1]) / Math.log(v[0]) : Math.log(v[0]);
        case "log2":
            return Math.log(v[0]) / Math.log(2);
        case "log10":
            return Math.log(v[0]) / Math.log(10);
        case "frac":
        case "fract":
            return v[0] - Math.floor(v[0]);
        case "pow":
            return Math.pow(v[0], v[1]);
        case "random":
            return Math.random();
        case "round":
            return Math.floor(v[0] + 0.5);
        case "signum":
        case "sign":
            return Math.signum(v[0]);
        case "sqrt":
            return Math.sqrt(v[0]);
        case "fmod":
            return v[0] - v[1] * Math.floor(v[0] / v[1]);
        case "mix":
            return v[0] + (v[1] - v[0]) * v[2];
        case "between":
            return v[0] >= v[1] && v[0] <= v[2] ? 1 : 0;
        case "equals":
            return Math.abs(v[0] - v[1]) <= v[2] ? 1 : 0;
        case "in":
            for (int i = 1; i < count; i++) {
                if (v[i] == v[0]) {
                    return 1;
                }
            }
            return 0;
        default:
            return 0;
        }
    }
}
