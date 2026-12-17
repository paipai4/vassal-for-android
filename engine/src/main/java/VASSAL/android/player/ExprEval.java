package VASSAL.android.player;

import java.util.ArrayList;
import java.util.List;

/**
 * Small expression evaluator for VASSAL PropertyExpression / simple BeanShell
 * conditions (filters, TriggerAction propertyMatch/while/until, SendTo filter).
 * Supports && || ! comparisons arithmetic parentheses string literals,
 * GetProperty("name") / bare property identifiers and a few helper functions.
 */
public final class ExprEval {
    public interface Resolver {
        String get(String key, GPiece piece);
    }

    private final String src;
    private final GPiece piece;
    private final Resolver resolver;
    private int pos;

    private ExprEval(String src, GPiece piece, Resolver resolver) {
        this.src = src;
        this.piece = piece;
        this.resolver = resolver;
    }

    public static Object eval(String expr, GPiece p, Resolver r) {
        if (expr == null) {
            return null;
        }
        String s = expr.trim();
        if (s.startsWith("{") && s.endsWith("}")) {
            s = s.substring(1, s.length() - 1).trim();
        }
        if (s.isEmpty()) {
            return null;
        }
        ExprEval e = new ExprEval(s, p, r);
        Object v;
        try {
            v = e.parseOr();
            e.skipWs();
            if (e.pos < s.length()) {
                throw new IllegalArgumentException("bad expression: " + s);
            }
            if (v == null) {
                Object bsv = BsEval.eval(s, p, r);
                if (BsEval.lastEvalSucceeded()) {
                    return bsv;
                }
            }
        } catch (Throwable simpleFail) {
            Object bsv = BsEval.eval(s, p, r);
            if (bsv != null || BsEval.lastEvalSucceeded()) {
                return bsv;
            }
            throw (simpleFail instanceof RuntimeException)
                ? (RuntimeException) simpleFail : new RuntimeException(simpleFail);
        }
        return v;
    }

    public static String asString(Object v) {
        return str(v);
    }

    public static boolean isTrue(Object v) {
        if (v == null) {
            return false;
        }
        if (v instanceof Boolean) {
            return (Boolean) v;
        }
        if (v instanceof Number) {
            return ((Number) v).doubleValue() != 0.0;
        }
        String s = String.valueOf(v).trim();
        return !s.isEmpty() && !"false".equalsIgnoreCase(s) && !"0".equals(s);
    }

    private void skipWs() {
        while (pos < src.length() && Character.isWhitespace(src.charAt(pos))) {
            pos++;
        }
    }

    private boolean match(String token) {
        skipWs();
        if (src.startsWith(token, pos)) {
            pos += token.length();
            return true;
        }
        return false;
    }

    private boolean matchWord(String word) {
        skipWs();
        int len = word.length();
        if (!src.regionMatches(true, pos, word, 0, len)) {
            return false;
        }
        int next = pos + len;
        if (next < src.length()) {
            char c = src.charAt(next);
            if (Character.isLetterOrDigit(c) || c == '_') {
                return false;
            }
        }
        pos = next;
        return true;
    }

    private Object parseOr() {
        return parseTernary();
    }

    private Object parseTernary() {
        Object cond = parseOrInternal();
        skipWs();
        if (pos < src.length() && src.charAt(pos) == '?' && !src.startsWith("?:", pos)) {
            pos++;
            Object yes = parseTernary();
            skipWs();
            if (pos < src.length() && src.charAt(pos) == ':') {
                pos++;
            }
            Object no = parseTernary();
            return isTrue(cond) ? yes : no;
        }
        return cond;
    }

    private Object parseOrInternal() {
        Object left = parseAnd();
        while (true) {
            skipWs();
            if (match("||") || matchWord("or")) {
                Object right = parseAnd();
                left = isTrue(left) || isTrue(right);
            } else {
                return left;
            }
        }
    }

    private Object parseAnd() {
        Object left = parseNot();
        while (true) {
            skipWs();
            if (match("&&") || matchWord("and")) {
                Object right = parseNot();
                left = isTrue(left) && isTrue(right);
            } else {
                return left;
            }
        }
    }

    private Object parseNot() {
        skipWs();
        if (matchWord("not")) {
            return !isTrue(parseNot());
        }
        if (pos < src.length() && src.charAt(pos) == '!'
            && !src.startsWith("!=", pos) && !src.startsWith("!~", pos)) {
            pos++;
            return !isTrue(parseNot());
        }
        return parseCompare();
    }

    private Object parseUnary() {
        skipWs();
        if (pos < src.length() && src.charAt(pos) == '-') {
            pos++;
            Object v = parseUnary();
            return -num(v);
        }
        if (pos < src.length() && src.charAt(pos) == '+') {
            pos++;
            return num(parseUnary());
        }
        return parsePrimary();
    }

    private Object parseCompare() {
        Object left = parseAdd();
        skipWs();
        String op = null;
        String[] ops = {"==", "!=", "<=", ">=", "<>", "=", "<", ">"};
        for (String o : ops) {
            if (src.startsWith(o, pos)) {
                op = o;
                pos += o.length();
                break;
            }
        }
        if (op == null) {
            return left;
        }
        Object right = parseAdd();
        if ("==".equals(op) || "=".equals(op)) {
            return equal(left, right);
        }
        if ("!=".equals(op) || "<>".equals(op)) {
            return !equal(left, right);
        }
        int cmp;
        Double nl = tryNum(left);
        Double nr = tryNum(right);
        if (nl != null && nr != null) {
            cmp = Double.compare(nl, nr);
        } else {
            cmp = str(left).compareTo(str(right));
        }
        if ("<".equals(op)) {
            return cmp < 0;
        }
        if ("<=".equals(op)) {
            return cmp <= 0;
        }
        if (">".equals(op)) {
            return cmp > 0;
        }
        return cmp >= 0;
    }

    private Object parseAdd() {
        Object left = parseMul();
        while (true) {
            skipWs();
            if (pos >= src.length()) {
                return left;
            }
            char c = src.charAt(pos);
            if (c == '+' || c == '-') {
                pos++;
                Object right = parseMul();
                Double nl = tryNum(left);
                Double nr = tryNum(right);
                if (c == '+') {
                    if (nl != null && nr != null) {
                        left = nl + nr;
                    } else {
                        left = str(left) + str(right);
                    }
                } else {
                    left = (nl == null ? 0.0 : nl) - (nr == null ? 0.0 : nr);
                }
            } else {
                return left;
            }
        }
    }

    private Object parseMul() {
        Object left = parseUnary();
        while (true) {
            skipWs();
            if (pos >= src.length()) {
                return left;
            }
            char c = src.charAt(pos);
            if (c == '*' || c == '/' || c == '%') {
                pos++;
                Object right = parseUnary();
                double a = num(left);
                double b = num(right);
                if (c == '*') {
                    left = a * b;
                } else if (b == 0.0) {
                    left = 0.0;
                } else if (c == '/') {
                    left = a / b;
                } else {
                    left = a % b;
                }
            } else {
                return left;
            }
        }
    }

    private Object parsePrimary() {
        Object v = parseAtom();
        while (true) {
            skipWs();
            if (pos >= src.length() || src.charAt(pos) != '.') {
                return v;
            }
            pos++;
            int start = pos;
            while (pos < src.length()) {
                char ch = src.charAt(pos);
                if (Character.isLetterOrDigit(ch) || ch == '_') {
                    pos++;
                } else {
                    break;
                }
            }
            String method = src.substring(start, pos);
            skipWs();
            if (pos < src.length() && src.charAt(pos) == '(') {
                pos++;
                List<Object> args = new ArrayList<>();
                skipWs();
                if (pos < src.length() && src.charAt(pos) != ')') {
                    while (true) {
                        args.add(parseOr());
                        skipWs();
                        if (pos < src.length() && src.charAt(pos) == ',') {
                            pos++;
                            continue;
                        }
                        break;
                    }
                }
                if (pos < src.length() && src.charAt(pos) == ')') {
                    pos++;
                }
                v = callMethod(v, method, args);
            }
        }
    }

    private Object parseAtom() {
        skipWs();
        if (pos >= src.length()) {
            return null;
        }
        char c = src.charAt(pos);
        if (c == '(') {
            pos++;
            Object v = parseOr();
            skipWs();
            if (pos < src.length() && src.charAt(pos) == ')') {
                pos++;
            }
            return v;
        }
        if (c == '"' || c == (char) 39) {
            return parseString(c);
        }
        if (Character.isDigit(c) || (c == '.' && pos + 1 < src.length() && Character.isDigit(src.charAt(pos + 1)))) {
            int start = pos;
            while (pos < src.length()) {
                char ch = src.charAt(pos);
                if (Character.isDigit(ch) || ch == '.' || ch == 'e' || ch == 'E'
                    || ((ch == '+' || ch == '-') && pos > start
                        && (src.charAt(pos - 1) == 'e' || src.charAt(pos - 1) == 'E'))) {
                    pos++;
                } else {
                    break;
                }
            }
            try {
                return Double.parseDouble(src.substring(start, pos));
            } catch (Exception ex) {
                return 0.0;
            }
        }
        if (Character.isLetter(c) || c == '_' || c == '$' || c == (char) 39 || c >= 128) {
            int start = pos;
            while (pos < src.length()) {
                char ch = src.charAt(pos);
                if (Character.isLetterOrDigit(ch) || ch == '_' || ch == '.' || ch == '-' || ch == '$' || ch >= 128) {
                    pos++;
                } else {
                    break;
                }
            }
            String name = src.substring(start, pos);
            skipWs();
            if (pos < src.length() && src.charAt(pos) == '(') {
                pos++;
                List<Object> args = new ArrayList<>();
                skipWs();
                if (pos < src.length() && src.charAt(pos) != ')') {
                    while (true) {
                        args.add(parseOr());
                        skipWs();
                        if (pos < src.length() && src.charAt(pos) == ',') {
                            pos++;
                            continue;
                        }
                        break;
                    }
                }
                if (pos < src.length() && src.charAt(pos) == ')') {
                    pos++;
                }
                return call(name, args);
            }
            if ("true".equalsIgnoreCase(name)) {
                return Boolean.TRUE;
            }
            if ("false".equalsIgnoreCase(name)) {
                return Boolean.FALSE;
            }
            if ("null".equalsIgnoreCase(name)) {
                return null;
            }
            return resolver == null ? null : resolver.get(name, piece);
        }
        throw new IllegalArgumentException("unexpected character in expression: " + src + " at " + pos);
    }

    private String parseString(char quote) {
        pos++;
        StringBuilder sb = new StringBuilder();
        while (pos < src.length()) {
            char ch = src.charAt(pos++);
            if (ch == quote) {
                break;
            }
            if (ch == (char) 92 && pos < src.length()) {
                char e = src.charAt(pos++);
                if (e == 'n') {
                    sb.append((char) 10);
                } else if (e == 't') {
                    sb.append((char) 9);
                } else {
                    sb.append(e);
                }
            } else {
                sb.append(ch);
            }
        }
        return sb.toString();
    }

    private Object callMethod(Object target, String method, List<Object> args) {
        String m = method.toLowerCase();
        String s = str(target);
        if ("equals".equals(m)) {
            return args.isEmpty() ? Boolean.FALSE : equal(target, args.get(0));
        }
        if ("equalsignorecase".equals(m)) {
            return args.isEmpty() ? Boolean.FALSE : s.equalsIgnoreCase(str(args.get(0)));
        }
        if ("tolowercase".equals(m)) {
            return s.toLowerCase();
        }
        if ("touppercase".equals(m)) {
            return s.toUpperCase();
        }
        if ("length".equals(m) || "size".equals(m)) {
            return (double) s.length();
        }
        if ("isempty".equals(m)) {
            return s.isEmpty();
        }
        if ("trim".equals(m)) {
            return s.trim();
        }
        if ("contains".equals(m)) {
            return !args.isEmpty() && s.contains(str(args.get(0)));
        }
        if ("startswith".equals(m)) {
            return !args.isEmpty() && s.startsWith(str(args.get(0)));
        }
        if ("endswith".equals(m)) {
            return !args.isEmpty() && s.endsWith(str(args.get(0)));
        }
        if ("indexof".equals(m)) {
            return args.isEmpty() ? -1.0 : (double) s.indexOf(str(args.get(0)));
        }
        if ("substring".equals(m)) {
            if (args.isEmpty()) {
                return s;
            }
            int a = Math.max(0, Math.min(s.length(), (int) num(args.get(0))));
            if (args.size() > 1) {
                int b = Math.max(a, Math.min(s.length(), (int) num(args.get(1))));
                return s.substring(a, b);
            }
            return s.substring(a);
        }
        if ("replace".equals(m) && args.size() >= 2) {
            return s.replace(str(args.get(0)), str(args.get(1)));
        }
        if ("matches".equals(m) && !args.isEmpty()) {
            return s.matches(str(args.get(0)));
        }
        if ("tostring".equals(m)) {
            return s;
        }
        return null;
    }

    private Object call(String name, List<Object> args) {
        String fn = name.toLowerCase();
        if (fn.endsWith("getproperty") || fn.endsWith("getstring") || fn.endsWith("getvariable")) {
            String key = args.isEmpty() ? "" : str(args.get(0));
            return resolver == null ? null : resolver.get(key, piece);
        }
        if (fn.endsWith("getint") || fn.endsWith("parseint")) {
            return args.isEmpty() ? 0.0 : num(args.get(0));
        }
        if (fn.endsWith("parsedouble") || fn.endsWith("valueof") || fn.endsWith("doublevalue")) {
            return args.isEmpty() ? 0.0 : num(args.get(0));
        }
        if (fn.endsWith("abs")) {
            return args.isEmpty() ? 0.0 : Math.abs(num(args.get(0)));
        }
        if (fn.endsWith("round")) {
            return args.isEmpty() ? 0.0 : (double) Math.round(num(args.get(0)));
        }
        if (fn.endsWith("floor")) {
            return args.isEmpty() ? 0.0 : Math.floor(num(args.get(0)));
        }
        if (fn.endsWith("ceil")) {
            return args.isEmpty() ? 0.0 : Math.ceil(num(args.get(0)));
        }
        if (fn.endsWith("min") && args.size() >= 2) {
            return Math.min(num(args.get(0)), num(args.get(1)));
        }
        if (fn.endsWith("max") && args.size() >= 2) {
            return Math.max(num(args.get(0)), num(args.get(1)));
        }
        if (fn.endsWith("sqrt")) {
            return args.isEmpty() ? 0.0 : Math.sqrt(num(args.get(0)));
        }
        if (fn.endsWith("length") || fn.endsWith("size")) {
            return args.isEmpty() ? 0.0 : (double) str(args.get(0)).length();
        }
        if (fn.endsWith("tostring")) {
            return args.isEmpty() ? "" : str(args.get(0));
        }
        if (args.size() >= 2 && fn.endsWith("equals")) {
            return equal(args.get(0), args.get(1));
        }
        return null;
    }

    private static Double tryNum(Object v) {
        if (v == null) {
            return null;
        }
        if (v instanceof Number) {
            return ((Number) v).doubleValue();
        }
        if (v instanceof Boolean) {
            return ((Boolean) v) ? 1.0 : 0.0;
        }
        String s = String.valueOf(v).trim();
        if (s.isEmpty()) {
            return null;
        }
        try {
            return Double.parseDouble(s);
        } catch (Exception e) {
            return null;
        }
    }

    private static double num(Object v) {
        Double d = tryNum(v);
        return d == null ? 0.0 : d;
    }

    private static String str(Object v) {
        if (v == null) {
            return "";
        }
        if (v instanceof Number) {
            double d = ((Number) v).doubleValue();
            if (!Double.isNaN(d) && !Double.isInfinite(d) && d == Math.rint(d)
                && Math.abs(d) < 1e15) {
                return String.valueOf((long) d);
            }
            return String.valueOf(d);
        }
        return String.valueOf(v);
    }

    private static boolean equal(Object a, Object b) {
        Double na = tryNum(a);
        Double nb = tryNum(b);
        if (na != null && nb != null) {
            return na.doubleValue() == nb.doubleValue();
        }
        String sa = str(a);
        String sb = str(b);
        return sa.equals(sb);
    }
}
