package traben.entity_model_features.utils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class EMFJson {
    private final String text;
    private int at;

    private EMFJson(String text) {
        this.text = text;
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> read(String text) {
        Object made = new EMFJson(text).value();
        if (!(made instanceof Map)) {
            throw new IllegalArgumentException("Not a json object");
        }
        return (Map<String, Object>) made;
    }

    private char next() {
        while (at < text.length()) {
            char c = text.charAt(at);
            if (c == '/' && at + 1 < text.length() && (text.charAt(at + 1) == '/' || text.charAt(at + 1) == '*')) {
                boolean line = text.charAt(at + 1) == '/';
                int end = text.indexOf(line ? "\n" : "*/", at + 2);
                at = end < 0 ? text.length() : end + (line ? 1 : 2);
            } else if (c <= ' ' || c == 0xFEFF) {
                at++;
            } else {
                return c;
            }
        }
        return 0;
    }

    private Object value() {
        char c = next();
        if (c == '{') {
            at++;
            Map<String, Object> made = new LinkedHashMap<>();
            while (true) {
                c = next();
                if (c == '}' || c == 0) {
                    at++;
                    return made;
                }
                if (c == ',') {
                    at++;
                    continue;
                }
                String key = c == '"' ? quoted() : bare();
                if (next() != ':') {
                    throw new IllegalArgumentException("Missing : after " + key);
                }
                at++;
                made.put(key, value());
            }
        }
        if (c == '[') {
            at++;
            List<Object> made = new ArrayList<>();
            while (true) {
                c = next();
                if (c == ']' || c == 0) {
                    at++;
                    return made;
                }
                if (c == ',') {
                    at++;
                    continue;
                }
                made.add(value());
            }
        }
        if (c == '"') {
            return quoted();
        }
        String word = bare();
        if (word.isEmpty()) {
            throw new IllegalArgumentException("Bad json at " + at);
        }
        return word.equals("null") ? null : word;
    }

    private String bare() {
        int from = at;
        while (at < text.length() && ",:]} \t\r\n".indexOf(text.charAt(at)) < 0) {
            at++;
        }
        return text.substring(from, at);
    }

    private String quoted() {
        StringBuilder made = new StringBuilder();
        at++;
        while (at < text.length()) {
            char c = text.charAt(at++);
            if (c == '"') {
                break;
            }
            if (c != '\\' || at >= text.length()) {
                made.append(c);
                continue;
            }
            c = text.charAt(at++);
            if (c == 'u' && at + 4 <= text.length()) {
                made.append((char) Integer.parseInt(text.substring(at, at + 4), 16));
                at += 4;
            } else {
                made.append(c == 'n' ? '\n' : c == 't' ? '\t' : c == 'r' ? '\r' : c);
            }
        }
        return made.toString();
    }

    public static String text(Map<String, Object> from, String key, String other) {
        Object value = from.get(key);
        return value == null ? other : value.toString();
    }

    public static float number(Map<String, Object> from, String key, float other) {
        Object value = from.get(key);
        return value == null ? other : Float.parseFloat(value.toString());
    }

    public static float[] numbers(Map<String, Object> from, String key) {
        Object value = from.get(key);
        if (!(value instanceof List)) {
            return null;
        }
        List<?> list = (List<?>) value;
        float[] made = new float[list.size()];
        for (int i = 0; i < made.length; i++) {
            made[i] = Float.parseFloat(String.valueOf(list.get(i)));
        }
        return made;
    }

    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> objects(Map<String, Object> from, String key) {
        List<Map<String, Object>> made = new ArrayList<>();
        Object value = from.get(key);
        if (value instanceof Map) {
            made.add((Map<String, Object>) value);
        } else if (value instanceof List) {
            for (Object item : (List<?>) value) {
                if (item instanceof Map) {
                    made.add((Map<String, Object>) item);
                }
            }
        }
        return made;
    }
}
