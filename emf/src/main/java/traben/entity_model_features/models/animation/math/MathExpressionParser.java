package traben.entity_model_features.models.animation.math;

import java.util.ArrayList;
import java.util.List;

public class MathExpressionParser {
    public interface Names {
        MathComponent find(String name);
    }

    private final String text;
    private final Names names;
    private int at;

    private MathExpressionParser(String text, Names names) {
        this.text = text;
        this.names = names;
    }

    public static MathComponent parse(String text, Names names) {
        MathExpressionParser parser = new MathExpressionParser(text.replaceAll("\\s", ""), names);
        MathComponent made = parser.binary(0);
        if (parser.at < parser.text.length()) {
            throw new IllegalArgumentException("Unexpected '" + parser.text.substring(parser.at) + "'");
        }
        return made;
    }

    private char peek(int ahead) {
        return at + ahead < text.length() ? text.charAt(at + ahead) : 0;
    }

    private boolean take(char wanted) {
        if (peek(0) == wanted) {
            at++;
            return true;
        }
        return false;
    }

    private void need(char wanted) {
        if (!take(wanted)) {
            throw new IllegalArgumentException("Missing '" + wanted + "' at " + at);
        }
    }

    private String operator() {
        char first = peek(0);
        char second = peek(1);
        switch (first) {
        case '|':
        case '&':
            return second == first ? "" + first + first : null;
        case '=':
        case '!':
            return second == '=' ? first + "=" : null;
        case '<':
        case '>':
            return second == '=' ? first + "=" : "" + first;
        case '+':
        case '-':
        case '*':
        case '/':
        case '%':
            return "" + first;
        default:
            return null;
        }
    }

    private static int rank(String operator) {
        switch (operator) {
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
        default:
            return 6;
        }
    }

    private MathComponent binary(int least) {
        MathComponent left = unary();
        while (true) {
            String operator = operator();
            if (operator == null || rank(operator) <= least) {
                return left;
            }
            at += operator.length();
            MathComponent right = binary(rank(operator));
            MathComponent made = join(operator, left, right);
            left = left instanceof MathConstant && right instanceof MathConstant ? new MathConstant(made.getResult()) : made;
        }
    }

    private static MathComponent join(String operator, MathComponent a, MathComponent b) {
        switch (operator) {
        case "||":
            return () -> a.getResult() != 0 || b.getResult() != 0 ? 1 : 0;
        case "&&":
            return () -> a.getResult() != 0 && b.getResult() != 0 ? 1 : 0;
        case "==":
            return () -> a.getResult() == b.getResult() ? 1 : 0;
        case "!=":
            return () -> a.getResult() != b.getResult() ? 1 : 0;
        case "<":
            return () -> a.getResult() < b.getResult() ? 1 : 0;
        case ">":
            return () -> a.getResult() > b.getResult() ? 1 : 0;
        case "<=":
            return () -> a.getResult() <= b.getResult() ? 1 : 0;
        case ">=":
            return () -> a.getResult() >= b.getResult() ? 1 : 0;
        case "+":
            return () -> a.getResult() + b.getResult();
        case "-":
            return () -> a.getResult() - b.getResult();
        case "*":
            return () -> a.getResult() * b.getResult();
        case "/":
            return () -> a.getResult() / b.getResult();
        default:
            return () -> a.getResult() % b.getResult();
        }
    }

    private MathComponent unary() {
        if (take('-')) {
            MathComponent part = unary();
            return part instanceof MathConstant ? new MathConstant(-part.getResult()) : () -> -part.getResult();
        }
        if (take('+')) {
            return unary();
        }
        if (take('!')) {
            MathComponent part = unary();
            return part instanceof MathConstant ? new MathConstant(part.getResult() == 0 ? 1 : 0) : () -> part.getResult() == 0 ? 1 : 0;
        }
        if (take('(')) {
            MathComponent part = binary(0);
            need(')');
            return part;
        }
        String word = word();
        if (word.isEmpty()) {
            throw new IllegalArgumentException("Expected a value at " + at);
        }
        if (take('(')) {
            List<MathComponent> args = new ArrayList<>();
            if (!take(')')) {
                do {
                    args.add(binary(0));
                } while (take(','));
                need(')');
            }
            return MethodRegistry.make(word.toLowerCase(), args);
        }
        char first = word.charAt(0);
        if (first >= '0' && first <= '9' || first == '.') {
            try {
                return new MathConstant(Float.parseFloat(word));
            } catch (NumberFormatException e) {
                return names.find(word);
            }
        }
        return names.find(word);
    }

    private String word() {
        int from = at;
        boolean number = peek(0) >= '0' && peek(0) <= '9' || peek(0) == '.';
        while (at < text.length()) {
            char c = text.charAt(at);
            boolean power = number && at > from && (c == '-' || c == '+') && (text.charAt(at - 1) == 'e' || text.charAt(at - 1) == 'E');
            if (c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_' || c == '.' || c == ':' || c == '$' || c > 127 || power) {
                at++;
            } else {
                break;
            }
        }
        return text.substring(from, at);
    }
}
