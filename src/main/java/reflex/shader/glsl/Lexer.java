/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.glsl;

import java.util.ArrayList;
import java.util.List;

public class Lexer {
    private static final String[] SIGNS = { "<<=", ">>=", "##", "<<", ">>", "<=", ">=", "==", "!=", "&&", "||", "^^", "++",
            "--", "+=", "-=", "*=", "/=", "%=", "&=", "|=", "^=" };

    public static List<Token> read(String text) {
        List<Token> tokens = new ArrayList<>();
        int at = 0;
        int end = text.length();
        while (at < end) {
            char c = text.charAt(at);
            if (c <= ' ') {
                at++;
            } else if (word(c)) {
                int from = at;
                while (at < end && (word(text.charAt(at)) || digit(text.charAt(at)))) {
                    at++;
                }
                tokens.add(new Token(Token.WORD, text.substring(from, at)));
            } else if (digit(c) || c == '.' && at + 1 < end && digit(text.charAt(at + 1))) {
                int from = at;
                at = number(text, at, end);
                tokens.add(new Token(Token.NUMBER, text.substring(from, at)));
            } else {
                String sign = null;
                for (String s : SIGNS) {
                    if (text.startsWith(s, at)) {
                        sign = s;
                        break;
                    }
                }
                if (sign == null) {
                    sign = String.valueOf(c);
                }
                at += sign.length();
                tokens.add(new Token(Token.SIGN, sign));
            }
        }
        return tokens;
    }

    private static int number(String text, int at, int end) {
        boolean hex = text.startsWith("0x", at) || text.startsWith("0X", at);
        if (hex) {
            at += 2;
            while (at < end && (digit(text.charAt(at)) || word(text.charAt(at)))) {
                at++;
            }
            return at;
        }
        while (at < end) {
            char c = text.charAt(at);
            if ((c == 'e' || c == 'E') && at + 1 < end) {
                char next = text.charAt(at + 1);
                if (next == '-' || next == '+') {
                    at += 2;
                    continue;
                }
            }
            if (!digit(c) && c != '.' && !word(c)) {
                break;
            }
            at++;
        }
        return at;
    }

    static boolean word(char c) {
        return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c == '_';
    }

    static boolean digit(char c) {
        return c >= '0' && c <= '9';
    }
}
