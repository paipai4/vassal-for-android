package VASSAL.android.player;

import java.util.ArrayList;
import java.util.List;

/**
 * Port of VASSAL's SequenceEncoder.Decoder (decoding only), used to parse
 * piece definitions, prototype definitions and trait state strings.
 */
public final class Seq {
    private Seq() {
    }

    public static final class Decoder {
        private String val;
        private final char delim;
        private StringBuilder buf;
        private int start;
        private final int stop;

        public Decoder(String value, char delimiter) {
            val = value;
            delim = delimiter;
            start = 0;
            stop = val != null ? val.length() : 0;
        }

        public boolean hasMoreTokens() {
            return val != null;
        }

        public String getRemaining() {
            if (!hasMoreTokens()) {
                return "";
            }
            return val.substring(start, stop);
        }

        public String nextToken() {
            if (!hasMoreTokens()) {
                throw new java.util.NoSuchElementException();
            }
            if (start == stop) {
                val = null;
                return "";
            }
            if (buf != null) {
                buf.setLength(0);
            }
            String tok = null;
            int i = start;
            for (; i < stop; ++i) {
                if (val.charAt(i) == delim) {
                    if (i > 0 && val.charAt(i - 1) == '\\') {
                        if (buf == null) {
                            buf = new StringBuilder();
                        }
                        buf.append(val, start, i - 1);
                        start = i;
                    } else {
                        if (buf == null || buf.length() == 0) {
                            tok = val.substring(start, i);
                        } else {
                            buf.append(val, start, i);
                        }
                        start = i + 1;
                        break;
                    }
                }
            }
            if (start < i) {
                if (buf == null || buf.length() == 0) {
                    tok = val.substring(start);
                } else {
                    buf.append(val, start, stop);
                }
                val = null;
            }
            String out = tok != null ? tok : (buf == null ? "" : buf.toString());
            return unquote(out);
        }

        private static String unquote(String s) {
            int len = s.length();
            if (len > 1 && s.charAt(0) == '\'' && s.charAt(len - 1) == '\'') {
                return s.substring(1, len - 1);
            }
            return s;
        }

        public String nextToken(String def) {
            return val != null ? nextToken() : def;
        }

        public int nextInt(int def) {
            if (val != null) {
                try {
                    def = Integer.parseInt(nextToken());
                } catch (NumberFormatException e) {
                    // keep default
                }
            }
            return def;
        }

        public long nextLong(long def) {
            if (val != null) {
                try {
                    def = Long.parseLong(nextToken());
                } catch (NumberFormatException e) {
                    // keep default
                }
            }
            return def;
        }

        public double nextDouble(double def) {
            if (val != null) {
                try {
                    def = Double.parseDouble(nextToken());
                } catch (NumberFormatException e) {
                    // keep default
                }
            }
            return def;
        }

        public boolean nextBoolean(boolean def) {
            return val != null ? "true".equals(nextToken()) : def;
        }

        public String[] nextStringArray(int minLength) {
            String[] ret;
            if (val != null) {
                ret = Seq.split(nextToken(), ',', true);
            } else {
                ret = new String[0];
            }
            if (ret.length < minLength) {
                String[] padded = new String[minLength];
                System.arraycopy(ret, 0, padded, 0, ret.length);
                ret = padded;
            }
            return ret;
        }
    }

    /**
     * Port of VASSAL's SequenceEncoder (encoding side only). Used to write
     * VASSAL-compatible layered trait chains and command logs.
     */
    public static final class Encoder {
        private static final String UGLY = "-.0123456789EINaefilnrstuy";
        private final char delim;
        private final boolean uglyDelim;
        private final StringBuilder buffer;
        private boolean started;

        public Encoder(char delimiter) {
            delim = delimiter;
            uglyDelim = UGLY.indexOf(delim) != -1;
            buffer = new StringBuilder();
            started = false;
        }

        public Encoder(String value, char delimiter) {
            this(delimiter);
            append(value);
        }

        private void startBufferOrAddDelimiter() {
            if (!started) {
                started = true;
            } else {
                buffer.append(delim);
            }
        }

        public Encoder append(String s) {
            startBufferOrAddDelimiter();
            if (s == null || s.isEmpty()) {
                return this;
            }
            if (s.charAt(0) == '\\'
                || s.charAt(s.length() - 1) == '\\'
                || (s.charAt(0) == '\'' && s.charAt(s.length() - 1) == '\'')) {
                buffer.append('\'');
                appendEscapedString(s);
                buffer.append('\'');
            } else {
                appendEscapedString(s);
            }
            return this;
        }

        private void appendEscapedChar(char c) {
            if (c == delim) {
                buffer.append('\\');
            }
            buffer.append(c);
        }

        public Encoder append(char c) {
            startBufferOrAddDelimiter();
            if (c == '\\' || c == '\'') {
                buffer.append('\'');
                appendEscapedChar(c);
                buffer.append('\'');
            } else {
                appendEscapedChar(c);
            }
            return this;
        }

        public Encoder append(int i) {
            if (uglyDelim) {
                return append(String.valueOf(i));
            }
            startBufferOrAddDelimiter();
            buffer.append(i);
            return this;
        }

        public Encoder append(long l) {
            if (uglyDelim) {
                return append(String.valueOf(l));
            }
            startBufferOrAddDelimiter();
            buffer.append(l);
            return this;
        }

        public Encoder append(double d) {
            if (uglyDelim) {
                return append(String.valueOf(d));
            }
            startBufferOrAddDelimiter();
            buffer.append(d);
            return this;
        }

        public Encoder append(boolean b) {
            if (uglyDelim) {
                return append(String.valueOf(b));
            }
            startBufferOrAddDelimiter();
            buffer.append(b);
            return this;
        }

        public String getValue() {
            return buffer.toString();
        }

        private void appendEscapedString(String s) {
            int begin = 0;
            int end = s.indexOf(delim);
            while (begin <= end) {
                buffer.append(s, begin, end).append('\\');
                begin = end;
                end = s.indexOf(delim, end + 1);
            }
            buffer.append(s, begin, s.length());
        }
    }

    public static List<String> split(String value, char delimiter) {
        List<String> out = new ArrayList<>();
        if (value == null) {
            return out;
        }
        Decoder d = new Decoder(value, delimiter);
        while (d.hasMoreTokens()) {
            out.add(d.nextToken());
        }
        return out;
    }

    /** Split with custom empty-string handling matching StringArrayConfigurer. */
    private static String[] split(String value, char delimiter, boolean arrayMode) {
        if (arrayMode && (value == null || value.length() == 0)) {
            return new String[0];
        }
        List<String> l = split(value, delimiter);
        return l.toArray(new String[0]);
    }
}
