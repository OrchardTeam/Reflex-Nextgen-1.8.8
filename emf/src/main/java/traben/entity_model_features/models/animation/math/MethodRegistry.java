package traben.entity_model_features.models.animation.math;

import java.util.List;

public class MethodRegistry {
    private interface One {
        double run(float a);
    }

    private interface Two {
        double run(float a, float b);
    }

    private interface Three {
        double run(float a, float b, float c);
    }

    private static MathComponent one(List<MathComponent> args, One math) {
        count(args, 1);
        MathComponent a = args.get(0);
        return () -> (float) math.run(a.getResult());
    }

    private static MathComponent two(List<MathComponent> args, Two math) {
        count(args, 2);
        MathComponent a = args.get(0);
        MathComponent b = args.get(1);
        return () -> (float) math.run(a.getResult(), b.getResult());
    }

    private static MathComponent three(List<MathComponent> args, Three math) {
        count(args, 3);
        MathComponent a = args.get(0);
        MathComponent b = args.get(1);
        MathComponent c = args.get(2);
        return () -> (float) math.run(a.getResult(), b.getResult(), c.getResult());
    }

    private static void count(List<MathComponent> args, int least) {
        if (args.size() < least) {
            throw new IllegalArgumentException("Not enough values, needs " + least);
        }
    }

    public static MathComponent make(String name, List<MathComponent> args) {
        MathComponent made = find(name, args);
        if (args.isEmpty() || name.startsWith("random") || name.startsWith("print")) {
            return made;
        }
        for (MathComponent arg : args) {
            if (!(arg instanceof MathConstant)) {
                return made;
            }
        }
        return new MathConstant(made.getResult());
    }

    private static MathComponent find(String name, List<MathComponent> args) {
        switch (name) {
        case "sin":
            return one(args, a -> Math.sin(a));
        case "cos":
            return one(args, a -> Math.cos(a));
        case "tan":
            return one(args, a -> Math.tan(a));
        case "asin":
            return one(args, a -> Math.asin(a));
        case "acos":
            return one(args, a -> Math.acos(a));
        case "atan":
            return one(args, a -> Math.atan(a));
        case "atan2":
            return two(args, (a, b) -> Math.atan2(a, b));
        case "torad":
            return one(args, a -> Math.toRadians(a));
        case "todeg":
            return one(args, a -> Math.toDegrees(a));
        case "abs":
            return one(args, a -> Math.abs(a));
        case "floor":
            return one(args, a -> Math.floor(a));
        case "ceil":
            return one(args, a -> Math.ceil(a));
        case "round":
            return one(args, a -> Math.floor(a + 0.5f));
        case "exp":
            return one(args, a -> Math.exp(a));
        case "frac":
            return one(args, a -> a - Math.floor(a));
        case "log":
            return one(args, a -> a < 0 ? 0 : Math.log(a));
        case "sqrt":
            return one(args, a -> Math.sqrt(a));
        case "signum":
            return one(args, a -> Math.signum(a));
        case "pow":
            return two(args, (a, b) -> Math.pow(a, b));
        case "fmod":
            return two(args, (a, b) -> a - b * Math.floor(a / b));
        case "clamp":
            return three(args, (a, b, c) -> a < b ? b : a > c ? c : a);
        case "lerp":
            return three(args, (k, a, b) -> a + (b - a) * k);
        case "between":
            return three(args, (a, b, c) -> a >= b && a <= c ? 1 : 0);
        case "equals":
            return three(args, (a, b, c) -> Math.abs(a - b) <= c ? 1 : 0);
        case "wrapdeg":
            return one(args, MethodRegistry::wrap);
        case "wraprad":
            return one(args, a -> Math.toRadians(wrap((float) Math.toDegrees(a))));
        case "degdiff":
            return two(args, (a, b) -> Math.abs(wrap(b - a)));
        case "raddiff":
            return two(args, (a, b) -> Math.toRadians(Math.abs(wrap((float) Math.toDegrees(b - a)))));
        case "min":
        case "max":
            return best(name.equals("min"), args);
        case "if":
        case "ifb":
            return choose(args);
        case "in":
            return in(args);
        case "random":
            return args.isEmpty() ? () -> (float) Math.random() : one(args, MethodRegistry::random);
        case "randomb":
            return args.isEmpty() ? () -> Math.random() < 0.5 ? 1 : 0 : one(args, a -> random(a) < 0.5f ? 1 : 0);
        case "print":
        case "printb":
            return args.get(args.size() - 1);
        case "keyframe":
            return keyframe(args, false);
        case "keyframeloop":
            return keyframe(args, true);
        case "catch":
            return () -> {
                float value = args.get(0).getResult();
                return Float.isNaN(value) || Float.isInfinite(value) ? args.get(1).getResult() : value;
            };
        case "catmullrom":
            count(args, 5);
            return () -> catmull(args.get(0).getResult(), args.get(1).getResult(), args.get(2).getResult(), args.get(3).getResult(), args.get(4).getResult());
        case "quadbezier":
            count(args, 4);
            return () -> Easing.quadraticBezier(args.get(0).getResult(), args.get(1).getResult(), args.get(2).getResult(), args.get(3).getResult());
        case "cubicbezier":
            count(args, 5);
            return () -> Easing.cubicBezier(args.get(0).getResult(), args.get(1).getResult(), args.get(2).getResult(), args.get(3).getResult(),
                    args.get(4).getResult());
        case "hermite":
            count(args, 5);
            return () -> Easing.hermiteInterpolation(args.get(0).getResult(), args.get(1).getResult(), args.get(2).getResult(), args.get(3).getResult(),
                    args.get(4).getResult());
        default:
            Three ease = ease(name);
            if (ease == null) {
                throw new IllegalArgumentException("Unknown function " + name);
            }
            return three(args, ease);
        }
    }

    private static Three ease(String name) {
        switch (name) {
        case "easeinquad":
            return Easing::easeInQuad;
        case "easeoutquad":
            return Easing::easeOutQuad;
        case "easeinoutquad":
            return Easing::easeInOutQuad;
        case "easeincubic":
        case "cubiceasein":
            return Easing::easeInCubic;
        case "easeoutcubic":
        case "cubiceaseout":
            return Easing::easeOutCubic;
        case "easeinoutcubic":
        case "cubiceaseinout":
            return Easing::easeInOutCubic;
        case "easeinquart":
            return Easing::easeInQuart;
        case "easeoutquart":
            return Easing::easeOutQuart;
        case "easeinoutquart":
            return Easing::easeInOutQuart;
        case "easeinquint":
            return Easing::easeInQuint;
        case "easeoutquint":
            return Easing::easeOutQuint;
        case "easeinoutquint":
            return Easing::easeInOutQuint;
        case "easeinsine":
        case "easein":
            return Easing::easeInSine;
        case "easeoutsine":
        case "easeout":
            return Easing::easeOutSine;
        case "easeinoutsine":
        case "easeinout":
            return Easing::easeInOutSine;
        case "easeinexpo":
            return Easing::easeInExpo;
        case "easeoutexpo":
            return Easing::easeOutExpo;
        case "easeinoutexpo":
            return Easing::easeInOutExpo;
        case "easeincirc":
            return Easing::easeInCirc;
        case "easeoutcirc":
            return Easing::easeOutCirc;
        case "easeinoutcirc":
            return Easing::easeInOutCirc;
        case "easeinelastic":
            return Easing::easeInElastic;
        case "easeoutelastic":
            return Easing::easeOutElastic;
        case "easeinoutelastic":
            return Easing::easeInOutElastic;
        case "easeinbounce":
            return Easing::easeInBounce;
        case "easeoutbounce":
            return Easing::easeOutBounce;
        case "easeinoutbounce":
            return Easing::easeInOutBounce;
        case "easeinback":
            return Easing::easeInBack;
        case "easeoutback":
            return Easing::easeOutBack;
        case "easeinoutback":
            return Easing::easeInOutBack;
        default:
            return null;
        }
    }

    private static MathComponent best(boolean least, List<MathComponent> args) {
        count(args, 1);
        MathComponent[] all = args.toArray(new MathComponent[0]);
        return () -> {
            float best = all[0].getResult();
            for (int i = 1; i < all.length; i++) {
                float next = all[i].getResult();
                best = least ? Math.min(best, next) : Math.max(best, next);
            }
            return best;
        };
    }

    private static MathComponent choose(List<MathComponent> args) {
        count(args, 3);
        MathComponent[] all = args.toArray(new MathComponent[0]);
        return () -> {
            for (int i = 0; i + 1 < all.length; i += 2) {
                if (all[i].getResult() != 0) {
                    return all[i + 1].getResult();
                }
            }
            return (all.length & 1) == 0 ? 0 : all[all.length - 1].getResult();
        };
    }

    private static MathComponent in(List<MathComponent> args) {
        count(args, 2);
        MathComponent[] all = args.toArray(new MathComponent[0]);
        return () -> {
            float value = all[0].getResult();
            for (int i = 1; i < all.length; i++) {
                if (all[i].getResult() == value) {
                    return 1;
                }
            }
            return 0;
        };
    }

    private static MathComponent keyframe(List<MathComponent> args, boolean loop) {
        count(args, 3);
        MathComponent delta = args.get(0);
        MathComponent[] frames = args.subList(1, args.size()).toArray(new MathComponent[0]);
        int end = frames.length - 1;
        return () -> {
            float raw = delta.getResult();
            int floor = (int) Math.floor(raw);
            if (!loop && floor >= end) {
                return frames[end].getResult();
            }
            if (!loop && floor <= 0 && raw <= 0) {
                return frames[0].getResult();
            }
            return catmull(raw - floor, frames[index(floor - 1, end, loop)].getResult(), frames[index(floor, end, loop)].getResult(),
                    frames[index(floor + 1, end, loop)].getResult(), frames[index(floor + 2, end, loop)].getResult());
        };
    }

    private static int index(int at, int end, boolean loop) {
        return loop ? Math.floorMod(at, end + 1) : Math.max(0, Math.min(end, at));
    }

    private static float catmull(float t, float a, float b, float c, float d) {
        return 0.5f * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t);
    }

    private static float wrap(float value) {
        float turned = value % 360;
        return turned >= 180 ? turned - 360 : turned < -180 ? turned + 360 : turned;
    }

    public static float random(float seed) {
        return Math.abs(optifineIntHash(Float.floatToIntBits(seed))) / 2.14748365E9F;
    }

    public static int optifineIntHash(int x) {
        x = x ^ 61 ^ x >> 16;
        x += x << 3;
        x ^= x >> 4;
        x *= 668265261;
        return x ^ x >> 15;
    }
}
