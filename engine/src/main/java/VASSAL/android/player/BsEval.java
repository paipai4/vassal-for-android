package VASSAL.android.player;

import bsh.EvalError;
import bsh.Interpreter;
import bsh.NameSpace;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * BeanShell integration using the bundled VASSAL BeanShell interpreter.
 * Exposes VASSAL script helpers (GetProperty, SumStack, attachment helpers...)
 * plus every expression variable as a dynamically bound piece/global property.
 */
public final class BsEval {
    private BsEval() {
    }

    private static NameSpace rootNs;
    private static Interpreter rootInterp;
    private static boolean initFailed;
    // Reusing the Interpreter and compiling module scripts once makes nested
    // expression/BeanShell evaluations orders of magnitude faster (important
    // for large modules with many TriggerAction / CalculatedProperty traits).
    private static final ThreadLocal<Interpreter> EVAL_INTERP =
        ThreadLocal.withInitial(Interpreter::new);
    private static final java.util.WeakHashMap<VmodModule, NameSpace> MODULE_NS =
        new java.util.WeakHashMap<>();
    private static final ThreadLocal<Boolean> LAST_OK = new ThreadLocal<Boolean>() {
        @Override protected Boolean initialValue() { return Boolean.FALSE; }
    };

    public static boolean lastEvalSucceeded() {
        return Boolean.TRUE.equals(LAST_OK.get());
    }


    private static final String SETUP_SCRIPT =
        "GetProperty(String n) { return this.caller.namespace.getVariable(\"_ctx\").getProperty(n); }\n" +
        "GetModuleProperty(String n) { return this.caller.namespace.getVariable(\"_ctx\").getGlobal(n); }\n" +
        "SetModuleProperty(String n, Object v) { this.caller.namespace.getVariable(\"_ctx\").setGlobal(n, String.valueOf(v)); }\n" +
        "Alert(Object o) { this.caller.namespace.getVariable(\"_ctx\").alert(String.valueOf(o)); return \"\"; }\n" +
        "GetString(Object o) { return String.valueOf(o); }\n" +
        "unwrap(Object v) { return v; }\n" +
        "booleanValue(Object v) { return (v instanceof Boolean) ? ((Boolean)v).booleanValue() : \"true\".equals(String.valueOf(v)); }\n" +
        "If(boolean b, Object a, Object c) { return b ? a : c; }\n" +
        "SumStack(Object p) { return this.caller.namespace.getVariable(\"_ctx\").sumStack(String.valueOf(p), \"\"); }\n" +
        "SumStack(Object p, Object e) { return this.caller.namespace.getVariable(\"_ctx\").sumStack(String.valueOf(p), String.valueOf(e)); }\n" +
        "CountStack() { return this.caller.namespace.getVariable(\"_ctx\").countStack(\"\", \"\"); }\n" +
        "CountStack(Object p) { return this.caller.namespace.getVariable(\"_ctx\").countStack(String.valueOf(p), \"\"); }\n" +
        "CountStack(Object p, Object e) { return this.caller.namespace.getVariable(\"_ctx\").countStack(String.valueOf(p), String.valueOf(e)); }\n" +
        "SumAttach(Object a, Object p) { return this.caller.namespace.getVariable(\"_ctx\").sumAttach(String.valueOf(a), String.valueOf(p), \"\"); }\n" +
        "SumAttach(Object a, Object p, Object e) { return this.caller.namespace.getVariable(\"_ctx\").sumAttach(String.valueOf(a), String.valueOf(p), String.valueOf(e)); }\n" +
        "CountAttach(Object a, Object p) { return this.caller.namespace.getVariable(\"_ctx\").countAttach(String.valueOf(a), String.valueOf(p), \"\"); }\n" +
        "CountAttach(Object a, Object p, Object e) { return this.caller.namespace.getVariable(\"_ctx\").countAttach(String.valueOf(a), String.valueOf(p), String.valueOf(e)); }\n" +
        "MaxAttach(Object a, Object p) { return this.caller.namespace.getVariable(\"_ctx\").attachExtreme(String.valueOf(a), String.valueOf(p), true); }\n" +
        "MinAttach(Object a, Object p) { return this.caller.namespace.getVariable(\"_ctx\").attachExtreme(String.valueOf(a), String.valueOf(p), false); }\n" +
        "GetAttachProperty(Object a, Object p, Object i) { return this.caller.namespace.getVariable(\"_ctx\").getAttachProperty(String.valueOf(a), String.valueOf(p), String.valueOf(i)); }\n" +
        "GetAttachProperty(Object a, Object p) { return this.caller.namespace.getVariable(\"_ctx\").getAttachProperty(String.valueOf(a), String.valueOf(p), \"1\"); }\n" +
        "GetMapProperty(Object p, Object m) { return this.caller.namespace.getVariable(\"_ctx\").getMapProperty(String.valueOf(p), String.valueOf(m)); }\n" +
        "GetZoneProperty(Object p, Object z, Object m) { return this.caller.namespace.getVariable(\"_ctx\").getZoneProperty(String.valueOf(p), String.valueOf(z), String.valueOf(m)); }\n" +
        "GetZoneProperty(Object p, Object z) { return this.caller.namespace.getVariable(\"_ctx\").getZoneProperty(String.valueOf(p), String.valueOf(z), \"\"); }\n" +
        "Sum(Object p, Object s) { return this.caller.namespace.getVariable(\"_ctx\").sumSelection(String.valueOf(p), String.valueOf(s), \"\"); }\n" +
        "Sum(Object p, Object s, Object m) { return this.caller.namespace.getVariable(\"_ctx\").sumSelection(String.valueOf(p), String.valueOf(s), String.valueOf(m)); }\n" +
        "Count(Object s) { return this.caller.namespace.getVariable(\"_ctx\").countSelection(String.valueOf(s), \"\"); }\n" +
        "Count(Object s, Object m) { return this.caller.namespace.getVariable(\"_ctx\").countSelection(String.valueOf(s), String.valueOf(m)); }\n" +
        "SumLocation(Object p) { return this.caller.namespace.getVariable(\"_ctx\").sumLocation(String.valueOf(p), \"\", \"\", \"\"); }\n" +
        "SumLocation(Object p, Object e) { return this.caller.namespace.getVariable(\"_ctx\").sumLocation(String.valueOf(p), \"\", \"\", String.valueOf(e)); }\n" +
        "SumLocation(Object p, Object l, Object m) { return this.caller.namespace.getVariable(\"_ctx\").sumLocation(String.valueOf(p), String.valueOf(l), String.valueOf(m), \"\"); }\n" +
        "SumLocation(Object p, Object l, Object m, Object e) { return this.caller.namespace.getVariable(\"_ctx\").sumLocation(String.valueOf(p), String.valueOf(l), String.valueOf(m), String.valueOf(e)); }\n" +
        "CountLocation() { return this.caller.namespace.getVariable(\"_ctx\").countLocation(\"\", \"\", \"\"); }\n" +
        "CountLocation(Object a) { return this.caller.namespace.getVariable(\"_ctx\").countLocation(String.valueOf(a), \"\", \"\"); }\n" +
        "CountLocation(Object a, Object b) { return this.caller.namespace.getVariable(\"_ctx\").countLocation(String.valueOf(a), \"\", String.valueOf(b)); }\n" +
        "CountLocation(Object l, Object m, Object p) { return this.caller.namespace.getVariable(\"_ctx\").countLocation(String.valueOf(p), String.valueOf(l), String.valueOf(m)); }\n" +
        "CountLocation(Object l, Object m, Object p, Object e) { return this.caller.namespace.getVariable(\"_ctx\").countLocation(String.valueOf(p), String.valueOf(l), String.valueOf(m)); }\n" +
        "SumMap(Object p) { return this.caller.namespace.getVariable(\"_ctx\").sumMap(String.valueOf(p), \"\", \"\"); }\n" +
        "SumMap(Object p, Object me) { return this.caller.namespace.getVariable(\"_ctx\").sumMap(String.valueOf(p), String.valueOf(me), \"\"); }\n" +
        "SumMap(Object p, Object m, Object e) { return this.caller.namespace.getVariable(\"_ctx\").sumMap(String.valueOf(p), String.valueOf(m), String.valueOf(e)); }\n" +
        "CountMap() { return this.caller.namespace.getVariable(\"_ctx\").countMap(\"\", \"\"); }\n" +
        "CountMap(Object me) { return this.caller.namespace.getVariable(\"_ctx\").countMap(String.valueOf(me), \"\"); }\n" +
        "CountMap(Object m, Object p) { return this.caller.namespace.getVariable(\"_ctx\").countMap(String.valueOf(m), String.valueOf(p)); }\n" +
        "CountMap(Object m, Object p, Object e) { return this.caller.namespace.getVariable(\"_ctx\").countMap(String.valueOf(m), String.valueOf(p)); }\n" +
        "SumZone(Object p) { return this.caller.namespace.getVariable(\"_ctx\").sumZone(String.valueOf(p), \"\", \"\", \"\"); }\n" +
        "SumZone(Object p, Object e) { return this.caller.namespace.getVariable(\"_ctx\").sumZone(String.valueOf(p), \"\", \"\", String.valueOf(e)); }\n" +
        "SumZone(Object p, Object z, Object m) { return this.caller.namespace.getVariable(\"_ctx\").sumZone(String.valueOf(p), String.valueOf(z), String.valueOf(m), \"\"); }\n" +
        "SumZone(Object p, Object z, Object m, Object e) { return this.caller.namespace.getVariable(\"_ctx\").sumZone(String.valueOf(p), String.valueOf(z), String.valueOf(m), String.valueOf(e)); }\n" +
        "CountZone() { return this.caller.namespace.getVariable(\"_ctx\").countZone(\"\", \"\", \"\"); }\n" +
        "CountZone(Object a) { return this.caller.namespace.getVariable(\"_ctx\").countZone(String.valueOf(a), \"\", \"\"); }\n" +
        "CountZone(Object a, Object b) { return this.caller.namespace.getVariable(\"_ctx\").countZone(String.valueOf(a), \"\", String.valueOf(b)); }\n" +
        "CountZone(Object z, Object m, Object p) { return this.caller.namespace.getVariable(\"_ctx\").countZone(String.valueOf(p), String.valueOf(z), String.valueOf(m)); }\n" +
        "CountZone(Object z, Object m, Object p, Object e) { return this.caller.namespace.getVariable(\"_ctx\").countZone(String.valueOf(p), String.valueOf(z), String.valueOf(m)); }\n" +
        "Random(Object max) { return this.caller.namespace.getVariable(\"_ctx\").random(\"1\", String.valueOf(max)); }\n" +
        "Random(Object min, Object max) { return this.caller.namespace.getVariable(\"_ctx\").random(String.valueOf(min), String.valueOf(max)); }\n" +
        "IsRandom() { return this.caller.namespace.getVariable(\"_ctx\").isRandom(\"50\"); }\n" +
        "IsRandom(Object p) { return this.caller.namespace.getVariable(\"_ctx\").isRandom(String.valueOf(p)); }\n" +
        "Sleep(Object ms) { return this.caller.namespace.getVariable(\"_ctx\").sleep(String.valueOf(ms)); }\n" +
        "Alert(Object t, Object d) { this.caller.namespace.getVariable(\"_ctx\").alert(String.valueOf(t)); return \"\"; }\n" +
        "Range(Object a) { return this.caller.namespace.getVariable(\"_ctx\").rangeAttach(String.valueOf(a), \"\", false); }\n" +
        "Range(Object a, Object b) { return this.caller.namespace.getVariable(\"_ctx\").range2(String.valueOf(a), String.valueOf(b), false); }\n" +
        "Range(Object a, Object b, Object c, Object d) { return this.caller.namespace.getVariable(\"_ctx\").rangeRect(String.valueOf(a), String.valueOf(b), String.valueOf(c), String.valueOf(d), \"\", false); }\n" +
        "Range(Object a, Object b, Object c, Object d, Object e) { return this.caller.namespace.getVariable(\"_ctx\").rangeRect(String.valueOf(a), String.valueOf(b), String.valueOf(c), String.valueOf(d), String.valueOf(e), false); }\n" +
        "RangePx(Object a) { return this.caller.namespace.getVariable(\"_ctx\").rangeAttach(String.valueOf(a), \"\", true); }\n" +
        "RangePx(Object a, Object b) { return this.caller.namespace.getVariable(\"_ctx\").range2(String.valueOf(a), String.valueOf(b), true); }\n" +
        "RangePx(Object a, Object b, Object c, Object d) { return this.caller.namespace.getVariable(\"_ctx\").rangeRect(String.valueOf(a), String.valueOf(b), String.valueOf(c), String.valueOf(d), \"\", true); }\n" +
        "RangePx(Object a, Object b, Object c, Object d, Object e) { return this.caller.namespace.getVariable(\"_ctx\").rangeRect(String.valueOf(a), String.valueOf(b), String.valueOf(c), String.valueOf(d), String.valueOf(e), true); }\n" +
        "SumMat(Object p) { return this.caller.namespace.getVariable(\"_ctx\").matSumOrCount(String.valueOf(p), \"\", true); }\n" +
        "SumMat(Object p, Object e) { return this.caller.namespace.getVariable(\"_ctx\").matSumOrCount(String.valueOf(p), String.valueOf(e), true); }\n" +
        "CountMat() { return this.caller.namespace.getVariable(\"_ctx\").matSumOrCount(\"\", \"\", false); }\n" +
        "CountMat(Object p) { return this.caller.namespace.getVariable(\"_ctx\").matSumOrCount(String.valueOf(p), \"\", false); }\n" +
        "CountMat(Object p, Object e) { return this.caller.namespace.getVariable(\"_ctx\").matSumOrCount(String.valueOf(p), String.valueOf(e), false); }\n" +
        "SumRange(Object mn, Object mx, Object p) { return this.caller.namespace.getVariable(\"_ctx\").rangeSumOrCount(String.valueOf(p), \"\", String.valueOf(mn), String.valueOf(mx), false, true); }\n" +
        "SumRange(Object mn, Object mx, Object p, Object e) { return this.caller.namespace.getVariable(\"_ctx\").rangeSumOrCount(String.valueOf(p), String.valueOf(e), String.valueOf(mn), String.valueOf(mx), false, true); }\n" +
        "SumRangePx(Object mn, Object mx, Object p) { return this.caller.namespace.getVariable(\"_ctx\").rangeSumOrCount(String.valueOf(p), \"\", String.valueOf(mn), String.valueOf(mx), true, true); }\n" +
        "SumRangePx(Object mn, Object mx, Object p, Object e) { return this.caller.namespace.getVariable(\"_ctx\").rangeSumOrCount(String.valueOf(p), String.valueOf(e), String.valueOf(mn), String.valueOf(mx), true, true); }\n" +
        "CountRange(Object mn, Object mx) { return this.caller.namespace.getVariable(\"_ctx\").rangeSumOrCount(\"\", \"\", String.valueOf(mn), String.valueOf(mx), false, false); }\n" +
        "CountRange(Object mn, Object mx, Object p) { return this.caller.namespace.getVariable(\"_ctx\").rangeSumOrCount(String.valueOf(p), \"\", String.valueOf(mn), String.valueOf(mx), false, false); }\n" +
        "CountRange(Object mn, Object mx, Object p, Object e) { return this.caller.namespace.getVariable(\"_ctx\").rangeSumOrCount(String.valueOf(p), String.valueOf(e), String.valueOf(mn), String.valueOf(mx), false, false); }\n" +
        "CountRangePx(Object mn, Object mx) { return this.caller.namespace.getVariable(\"_ctx\").rangeSumOrCount(\"\", \"\", String.valueOf(mn), String.valueOf(mx), true, false); }\n" +
        "CountRangePx(Object mn, Object mx, Object p) { return this.caller.namespace.getVariable(\"_ctx\").rangeSumOrCount(String.valueOf(p), \"\", String.valueOf(mn), String.valueOf(mx), true, false); }\n" +
        "CountRangePx(Object mn, Object mx, Object p, Object e) { return this.caller.namespace.getVariable(\"_ctx\").rangeSumOrCount(String.valueOf(p), String.valueOf(e), String.valueOf(mn), String.valueOf(mx), true, false); }\n" +
        "Audit(Object m) { this.caller.namespace.getVariable(\"_ctx\").audit(String.valueOf(m)); return \"\"; }\n" +
        "Audit(Object m, Object c) { this.caller.namespace.getVariable(\"_ctx\").audit(String.valueOf(m)); return \"\"; }\n" +
        "Audit(Object m, Object c, Object o) { this.caller.namespace.getVariable(\"_ctx\").audit(String.valueOf(m)); return \"\"; }\n";

    private static synchronized boolean init() {
        if (rootNs != null) return true;
        if (initFailed) return false;
        try {
            rootInterp = new Interpreter();
            rootInterp.eval(SETUP_SCRIPT);
            rootNs = rootInterp.getNameSpace();
            return rootNs != null;
        } catch (Throwable t) {
            initFailed = true;
            return false;
        }
    }

    public static Object eval(String expr, GPiece piece, ExprEval.Resolver resolver) {
        LAST_OK.set(Boolean.FALSE);
        if (expr == null) return null;
        String s = expr.trim();
        if (s.startsWith("{") && s.endsWith("}")) {
            s = s.substring(1, s.length() - 1).trim();
        }
        if (s.isEmpty()) {
            LAST_OK.set(Boolean.TRUE);
            return null;
        }
        if (!init()) {
            return null;
        }
        try {
            Context ctx = new Context(piece, resolver);
            Interpreter interp = EVAL_INTERP.get();
            NameSpace parentNs = rootNs;
            if (ctx.module != null) parentNs = moduleNamespace(ctx.module);
            NameSpace ns = new NameSpace(parentNs, "expr");
            interp.setNameSpace(ns);
            interp.set("_ctx", ctx);
            Set<String> names = findIdentifiers(s);
            for (String name : names) {
                String val = ctx.getProperty(name);
                if (val == null) val = "";
                setTyped(interp, name, val);
            }
            Object result = interp.eval(s);
            LAST_OK.set(Boolean.TRUE);
            return result;
        } catch (Throwable t) {
            LAST_OK.set(Boolean.FALSE);
            return null;
        }
    }

    /**
     * Compile module-level ActionScript/GeneralScript methods once per module
     * into a child namespace inherited by every evaluation namespace.
     */
    private static NameSpace moduleNamespace(VmodModule module) {
        synchronized (MODULE_NS) {
            NameSpace ns = MODULE_NS.get(module);
            if (ns != null) return ns;
            ns = new NameSpace(rootNs, "module");
            try {
                Interpreter ci = new Interpreter();
                ci.setNameSpace(ns);
                for (java.util.Map.Entry<String, String> en : module.generalScripts.entrySet()) {
                    String name = en.getKey();
                    String body = en.getValue();
                    if (name != null && !name.isEmpty() && body != null) {
                        try {
                            ci.eval("void " + name + "() {\n" + body + "\n}");
                        } catch (Throwable ignored) {
                        }
                    }
                }
                for (java.util.Map.Entry<String, String> en : module.actionScripts.entrySet()) {
                    String name = en.getKey();
                    String body = en.getValue();
                    if (name != null && !name.isEmpty() && body != null) {
                        try {
                            ci.eval("void " + name + "() {\n" + body + "\n}");
                        } catch (Throwable ignored) {
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
            MODULE_NS.put(module, ns);
            return ns;
        }
    }

    private static void setTyped(Interpreter interp, String name, String value) {
        try {
            if (value == null) {
                interp.set(name, "");
            } else if ("true".equals(value)) {
                interp.set(name, true);
            } else if ("false".equals(value)) {
                interp.set(name, false);
            } else {
                try {
                    interp.set(name, Integer.parseInt(value));
                } catch (NumberFormatException ex) {
                    try {
                        interp.set(name, Double.parseDouble(value));
                    } catch (NumberFormatException ex2) {
                        interp.set(name, value);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static final Set<String> KEYWORDS = new HashSet<String>();
    static {
        String[] kw = {"if", "else", "for", "while", "do", "switch", "case", "default",
            "return", "break", "continue", "new", "instanceof", "true", "false", "null",
            "try", "catch", "finally", "throw", "throws", "void", "int", "long", "double",
            "float", "boolean", "char", "byte", "short", "this", "super", "import",
            "package", "class", "interface", "enum", "static", "final", "public", "private",
            "protected", "synchronized", "volatile", "transient", "extends", "implements"};
        for (String k : kw) KEYWORDS.add(k);
        String[] classes = {"Math", "String", "Integer", "Long", "Double", "Float", "Boolean",
            "Character", "Byte", "Short", "Object", "System", "Arrays", "Collections", "List",
            "Map", "Set", "ArrayList", "HashMap", "HashSet", "StringBuilder", "StringBuffer",
            "Exception", "RuntimeException", "Runtime", "Thread", "Number", "BigInteger",
            "BigDecimal", "Class", "KeyStroke", "Color"};
        for (String k : classes) KEYWORDS.add(k);
    }

    private static Set<String> findIdentifiers(String s) {
        Set<String> out = new HashSet<String>();
        int n = s.length();
        int i = 0;
        char quote = 0;
        while (i < n) {
            char c = s.charAt(i);
            if (quote != 0) {
                if (c == '\\') {
                    i += 2;
                    continue;
                }
                if (c == quote) quote = 0;
                i++;
                continue;
            }
            if (c == '"' || c == '\'') {
                quote = c;
                i++;
                continue;
            }
            if (Character.isLetter(c) || c == '_' || c == '$') {
                int start = i;
                while (i < n) {
                    char ch = s.charAt(i);
                    if (Character.isLetterOrDigit(ch) || ch == '_' || ch == '$') i++;
                    else break;
                }
                String id = s.substring(start, i);
                int j = i;
                while (j < n && Character.isWhitespace(s.charAt(j))) j++;
                int b = start - 1;
                while (b >= 0 && Character.isWhitespace(s.charAt(b))) b--;
                boolean precededByDot = b >= 0 && s.charAt(b) == '.';
                boolean followedByParen = j < n && s.charAt(j) == '(';
                if (!precededByDot && !followedByParen && !KEYWORDS.contains(id)
                    && !id.startsWith("_")) {
                    out.add(id);
                }
                continue;
            }
            i++;
        }
        return out;
    }

    private static boolean truth(Object v) {
        if (v == null) return false;
        if (v instanceof Boolean) return (Boolean) v;
        if (v instanceof Number) return ((Number) v).doubleValue() != 0.0;
        String s = String.valueOf(v).trim();
        return !s.isEmpty() && !"false".equalsIgnoreCase(s) && !"0".equals(s);
    }

    private static double asDouble(Object v) {
        if (v instanceof Number) return ((Number) v).doubleValue();
        try {
            return Double.parseDouble(String.valueOf(v).trim());
        } catch (Exception e) {
            return 0.0;
        }
    }

    private static Object numResult(double d) {
        if (d == Math.rint(d) && Math.abs(d) < 2147483647.0) return (int) Math.round(d);
        return d;
    }

    public static class Context {
        final GPiece piece;
        final ExprEval.Resolver resolver;
        final VmodModule module;

        Context(GPiece piece, ExprEval.Resolver resolver) {
            this.piece = piece;
            this.resolver = resolver;
            this.module = piece == null ? null : piece.module;
        }

        public String getProperty(String name) {
            if (name == null) return "";
            String v = null;
            if (piece != null) {
                v = piece.getProperty(name);
                if (v == null) {
                    if ("BasicName".equals(name) || "PieceName".equals(name) || "Name".equals(name)) {
                        v = piece.getName();
                    } else if ("Side".equals(name) || "PlayerSide".equals(name)) {
                        v = module == null ? "" : module.activePlayerSide;
                    } else if ("PlayerName".equals(name) || "realName".equals(name)) {
                        v = module == null ? "" : module.activePlayerName;
                    }
                }
            }
            if (v == null && resolver != null) {
                try {
                    v = resolver.get(name, piece);
                } catch (Throwable ignored) {
                }
            }
            if (v == null && module != null && module.scriptEnv != null) {
                v = module.scriptEnv.getGlobal(name);
            }
            return v == null ? "" : v;
        }

        public String getGlobal(String name) {
            if (module != null && module.scriptEnv != null) {
                String v = module.scriptEnv.getGlobal(name != null ? name : "");
                return v == null ? "" : v;
            }
            return "";
        }

        public void setGlobal(String name, String value) {
            if (module != null && module.scriptEnv != null) {
                module.scriptEnv.setGlobal(name == null ? "" : name, value == null ? "" : value);
            }
        }

        public void alert(String message) {
            if (module != null && module.scriptEnv != null) {
                module.scriptEnv.alert(message);
            }
        }

        private List<GPiece> stack() {
            if (module == null || module.scriptEnv == null || piece == null) return new ArrayList<>();
            List<GPiece> l = module.scriptEnv.sameStack(piece);
            return l == null ? new ArrayList<GPiece>() : l;
        }

        private List<GPiece> attached(String name) {
            if (module == null || module.scriptEnv == null || piece == null) return new ArrayList<>();
            List<GPiece> l = module.scriptEnv.attached(piece, name);
            return l == null ? new ArrayList<GPiece>() : l;
        }

        private boolean matches(GPiece q, String filter) {
            if (filter == null || filter.trim().isEmpty() || "true".equalsIgnoreCase(filter.trim())) {
                return true;
            }
            try {
                Object v = ExprEval.eval(filter, q, new ExprEval.Resolver() {
                    @Override public String get(String key, GPiece pp) {
                        if (pp == null) return "";
                        String r = pp.getProperty(key);
                        return r == null ? "" : r;
                    }
                });
                return ExprEval.isTrue(v);
            } catch (Throwable t) {
                return false;
            }
        }

        public Object sumStack(String prop, String filter) {
            double sum = 0;
            for (GPiece q : stack()) {
                if (!matches(q, filter)) continue;
                sum += asDouble(q.getProperty(prop));
            }
            return numResult(sum);
        }

        public Object countStack(String propOrExpr, String filter) {
            int count = 0;
            boolean expr = propOrExpr != null && propOrExpr.trim().startsWith("{");
            for (GPiece q : stack()) {
                if (!matches(q, filter)) continue;
                String p = propOrExpr == null ? "" : propOrExpr.trim();
                if (p.startsWith("{") && p.endsWith("}")) {
                    if (matches(q, p)) count++;
                } else if (p.isEmpty() || !p.isEmpty()) {
                    if (p.isEmpty()) count++;
                    else {
                        String v = q.getProperty(p);
                        if (v != null && !v.isEmpty() && !"0".equals(v) && !"false".equalsIgnoreCase(v)) count++;
                    }
                }
            }
            return count;
        }

        public Object sumAttach(String attach, String prop, String filter) {
            double sum = 0;
            for (GPiece q : attached(attach)) {
                if (!matches(q, filter)) continue;
                sum += asDouble(q.getProperty(prop));
            }
            return numResult(sum);
        }

        public Object countAttach(String attach, String propOrExpr, String filter) {
            int count = 0;
            String p = propOrExpr == null ? "" : propOrExpr.trim();
            for (GPiece q : attached(attach)) {
                if (!matches(q, filter)) continue;
                if (p.startsWith("{") && p.endsWith("}")) {
                    if (matches(q, p)) count++;
                } else if (p.isEmpty()) {
                    count++;
                } else {
                    String v = q.getProperty(p);
                    if (v != null && !v.isEmpty() && !"0".equals(v) && !"false".equalsIgnoreCase(v)) count++;
                }
            }
            return count;
        }

        private List<GPiece> all() {
            if (module == null || module.scriptEnv == null) return new ArrayList<>();
            List<GPiece> l = module.scriptEnv.allPiecesScript();
            return l == null ? new ArrayList<>() : l;
        }

        private List<GPiece> piecesOnMap(String mapName) {
            if (module == null || module.scriptEnv == null) return new ArrayList<>();
            List<GPiece> l = module.scriptEnv.piecesForMapScript(mapName == null ? "" : mapName);
            return l == null ? new ArrayList<>() : l;
        }

        private String locationOf(GPiece q) {
            if (q == null || module == null || module.scriptEnv == null) return "";
            String s = module.scriptEnv.locationNameScript(q);
            return s == null ? "" : s;
        }

        private String mapOf(GPiece q) {
            if (q == null || module == null || module.scriptEnv == null) return "";
            String s = module.scriptEnv.mapNameScript(q);
            return s == null ? "" : s;
        }

        private String zoneOf(GPiece q) {
            if (q == null || module == null || module.scriptEnv == null) return "";
            String s = module.scriptEnv.zoneNameScript(q);
            return s == null ? "" : s;
        }

        public String getAttachProperty(String attach, String prop, String indexText) {
            List<GPiece> l = attached(attach);
            int idx = 1;
            try {
                idx = Integer.parseInt(indexText == null ? "1" : indexText.trim());
            } catch (Exception ignored) {
            }
            if (l.isEmpty()) return "";
            int i = Math.max(0, Math.min(l.size() - 1, idx - 1));
            GPiece q = l.get(i);
            String v = q == null ? null : q.getProperty(prop);
            return v == null ? "" : v;
        }

        public String getMapProperty(String prop, String mapName) {
            return getGlobal(prop);
        }

        public String getZoneProperty(String prop, String zoneName, String mapName) {
            return getGlobal(prop);
        }

        public Object sumSelection(String prop, String selection, String mapName) {
            List<GPiece> base = mapName == null || mapName.trim().isEmpty() ? all() : piecesOnMap(mapName.trim());
            double sum = 0;
            for (GPiece q : base) {
                if (!matches(q, selection)) continue;
                sum += asDouble(q.getProperty(prop));
            }
            return numResult(sum);
        }

        public Object countSelection(String selection, String mapName) {
            List<GPiece> base = mapName == null || mapName.trim().isEmpty() ? all() : piecesOnMap(mapName.trim());
            int count = 0;
            for (GPiece q : base) {
                if (matches(q, selection)) count++;
            }
            return count;
        }

        public Object sumLocation(String prop, String location, String mapName, String filter) {
            String targetMap = mapName == null || mapName.trim().isEmpty() ? mapOf(piece) : mapName.trim();
            String targetLoc = location == null || location.trim().isEmpty() ? locationOf(piece) : location.trim();
            double sum = 0;
            for (GPiece q : piecesOnMap(targetMap)) {
                if (!targetLoc.equals(locationOf(q))) continue;
                if (!matches(q, filter)) continue;
                sum += asDouble(q.getProperty(prop));
            }
            return numResult(sum);
        }

        public Object countLocation(String propOrExpr, String location, String mapName) {
            String targetMap = mapName == null || mapName.trim().isEmpty() ? mapOf(piece) : mapName.trim();
            String targetLoc = location == null || location.trim().isEmpty() ? locationOf(piece) : location.trim();
            String sel = propOrExpr == null ? "" : propOrExpr.trim();
            boolean expr = sel.startsWith("{");
            int count = 0;
            for (GPiece q : piecesOnMap(targetMap)) {
                if (!targetLoc.equals(locationOf(q))) continue;
                if (expr) {
                    if (matches(q, sel)) count++;
                } else if (sel.isEmpty()) {
                    count++;
                } else {
                    String v = q.getProperty(sel);
                    if (v != null && !v.isEmpty() && !"0".equals(v) && !"false".equalsIgnoreCase(v)) count++;
                }
            }
            return count;
        }

        private static boolean looksLikeFilter(String s) {
            if (s == null) return false;
            String t = s.trim();
            return t.startsWith("{") || t.contains("==") || t.contains("!=") || t.contains(">") || t.contains("<");
        }

        public Object sumMap(String prop, String mapOrFilter, String filter) {
            String mapName;
            String flt;
            if (filter != null && !filter.trim().isEmpty()) {
                mapName = mapOrFilter == null ? "" : mapOrFilter.trim();
                flt = filter;
            } else if (looksLikeFilter(mapOrFilter)) {
                mapName = mapOf(piece);
                flt = mapOrFilter;
            } else {
                mapName = mapOrFilter == null ? "" : mapOrFilter.trim();
                flt = "";
            }
            double sum = 0;
            for (GPiece q : piecesOnMap(mapName)) {
                if (!matches(q, flt)) continue;
                sum += asDouble(q.getProperty(prop));
            }
            return numResult(sum);
        }

        public Object countMap(String mapOrFilter, String filter) {
            String mapName;
            String flt;
            if (filter != null && !filter.trim().isEmpty()) {
                mapName = mapOrFilter == null ? "" : mapOrFilter.trim();
                flt = filter;
            } else if (looksLikeFilter(mapOrFilter)) {
                mapName = mapOf(piece);
                flt = mapOrFilter;
            } else {
                mapName = mapOrFilter == null ? "" : mapOrFilter.trim();
                flt = "";
            }
            int count = 0;
            for (GPiece q : piecesOnMap(mapName)) {
                if (matches(q, flt)) count++;
            }
            return count;
        }

        public Object sumZone(String prop, String zone, String mapName, String filter) {
            String targetMap = mapName == null || mapName.trim().isEmpty() ? mapOf(piece) : mapName.trim();
            String targetZone = zone == null || zone.trim().isEmpty() ? zoneOf(piece) : zone.trim();
            double sum = 0;
            for (GPiece q : piecesOnMap(targetMap)) {
                if (!targetZone.equals(zoneOf(q))) continue;
                if (!matches(q, filter)) continue;
                sum += asDouble(q.getProperty(prop));
            }
            return numResult(sum);
        }

        public Object countZone(String propOrExpr, String zone, String mapName) {
            String targetMap = mapName == null || mapName.trim().isEmpty() ? mapOf(piece) : mapName.trim();
            String targetZone = zone == null || zone.trim().isEmpty() ? zoneOf(piece) : zone.trim();
            String sel = propOrExpr == null ? "" : propOrExpr.trim();
            boolean expr = sel.startsWith("{");
            int count = 0;
            for (GPiece q : piecesOnMap(targetMap)) {
                if (!targetZone.equals(zoneOf(q))) continue;
                if (expr) {
                    if (matches(q, sel)) count++;
                } else if (sel.isEmpty()) {
                    count++;
                } else {
                    String v = q.getProperty(sel);
                    if (v != null && !v.isEmpty() && !"0".equals(v) && !"false".equalsIgnoreCase(v)) count++;
                }
            }
            return count;
        }

        public Object random(String minText, String maxText) {
            int min = (int) Math.round(asDouble(minText));
            int max = (int) Math.round(asDouble(maxText));
            if (max < min) {
                int t = min;
                min = max;
                max = t;
            }
            return min + (int) (Math.random() * (max - min + 1));
        }

        public Object isRandom(String percentText) {
            double p = asDouble(percentText);
            return Math.random() * 100.0 < p;
        }

        public Object sleep(String msText) {
            try {
                long ms = (long) asDouble(msText);
                if (ms > 0) Thread.sleep(Math.min(10000L, ms));
            } catch (InterruptedException ignored) {
            } catch (Throwable ignored) {
            }
            return "";
        }

        public void audit(String message) {
            if (message != null && !message.isEmpty()) alert(message);
        }

        public Object attachExtreme(String attach, String prop, boolean max) {
            double best = 0;
            boolean any = false;
            for (GPiece q : attached(attach)) {
                double v = asDouble(q.getProperty(prop));
                if (!any || (max ? v > best : v < best)) {
                    best = v;
                    any = true;
                }
            }
            return any ? numResult(best) : 0;
        }

        private int scriptRange(GPiece src, float x1, float y1, float x2, float y2,
                                String mapName, boolean px) {
            if (module != null && module.scriptEnv != null) {
                return module.scriptEnv.rangeScript(src, x1, y1, x2, y2, mapName, px);
            }
            return (int) Math.round(Math.hypot(x2 - x1, y2 - y1));
        }

        private boolean isNumericText(String s) {
            if (s == null) return false;
            try {
                Double.parseDouble(s.trim());
                return true;
            } catch (Exception e) {
                return false;
            }
        }

        public Object range2(String a, String b, boolean px) {
            if (isNumericText(a) && isNumericText(b)) {
                if (piece == null) return 0;
                float x = (float) Math.round(asDouble(a));
                float y = (float) Math.round(asDouble(b));
                return scriptRange(piece, piece.x, piece.y, x, y, mapOf(piece), px);
            }
            return rangeAttach(a, b, px);
        }

        public Object rangeRect(String x1, String y1, String x2, String y2,
                                String mapName, boolean px) {
            float fx1 = (float) Math.round(asDouble(x1));
            float fy1 = (float) Math.round(asDouble(y1));
            float fx2 = (float) Math.round(asDouble(x2));
            float fy2 = (float) Math.round(asDouble(y2));
            String mp = mapName == null || mapName.trim().isEmpty()
                ? mapOf(piece) : mapName.trim();
            return scriptRange(piece, fx1, fy1, fx2, fy2, mp, px);
        }

        public Object rangeAttach(String attach, String expression, boolean px) {
            if (piece == null) return 0;
            String mp = mapOf(piece);
            for (GPiece q : attached(attach)) {
                if (q == null || q == piece) continue;
                if (!matches(q, expression)) continue;
                if (!mp.equals(mapOf(q))) continue;
                return scriptRange(piece, piece.x, piece.y, q.x, q.y, mp, px);
            }
            return 0;
        }

        private boolean hasPropValue(GPiece q, String prop) {
            if (q == null) return false;
            if (prop == null || prop.isEmpty()) return true;
            String v = q.getProperty(prop);
            return v != null && !v.isEmpty();
        }

        public Object matSumOrCount(String propOrExpr, String expression, boolean doSum) {
            String prop = propOrExpr == null ? "" : propOrExpr.trim();
            String filter = expression == null ? "" : expression.trim();
            if (prop.startsWith("{")) {
                filter = prop;
                prop = "";
            }
            if (piece == null) return 0;
            GPiece mat = null;
            if (piece.hasKind("mat")) {
                mat = piece;
            } else {
                Trait mc = piece.findTrait("matPiece");
                if (mc != null && mc.mcMatId != null && !mc.mcMatId.isEmpty() && module != null) {
                    mat = module.lookupPiece(mc.mcMatId);
                }
            }
            List<GPiece> list = new ArrayList<>();
            if (mat != null) {
                list.add(mat);
                Trait mt = mat.findTrait("mat");
                if (mt != null && mt.matContents != null && module != null) {
                    for (String id : mt.matContents) {
                        GPiece q = module.lookupPiece(id);
                        if (q != null) list.add(q);
                    }
                }
            } else {
                list.add(piece);
            }
            double total = 0;
            int count = 0;
            for (GPiece q : list) {
                if (q == null) continue;
                if (!matches(q, filter)) continue;
                if (doSum) {
                    if (!prop.isEmpty()) total += asDouble(q.getProperty(prop));
                } else if (hasPropValue(q, prop)) {
                    count++;
                }
            }
            return doSum ? numResult(total) : count;
        }

        public Object rangeSumOrCount(String propOrExpr, String expression,
                                      String minText, String maxText, boolean px, boolean doSum) {
            String prop = propOrExpr == null ? "" : propOrExpr.trim();
            String filter = expression == null ? "" : expression.trim();
            if (prop.startsWith("{")) {
                filter = prop;
                prop = "";
            }
            if (piece == null || module == null || module.scriptEnv == null) return 0;
            String mapName = mapOf(piece);
            if (mapName.isEmpty()) return 0;
            int min = (int) Math.round(asDouble(minText));
            if (min < 0) min = 0;
            int max = (int) Math.round(asDouble(maxText));
            if (max < min) max = min;
            double total = 0;
            int count = 0;
            for (GPiece q : piecesOnMap(mapName)) {
                if (q == null) continue;
                int r = scriptRange(piece, piece.x, piece.y, q.x, q.y, mapName, px);
                if (r < min || r > max) continue;
                if (!matches(q, filter)) continue;
                if (doSum) {
                    if (!prop.isEmpty()) total += asDouble(q.getProperty(prop));
                } else if (hasPropValue(q, prop)) {
                    count++;
                }
            }
            return doSum ? numResult(total) : count;
        }
    }
}
