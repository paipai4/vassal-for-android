package java.awt;

import android.graphics.Paint;
import android.graphics.Typeface;
import java.util.Map;

public class Font implements java.io.Serializable {
    private static final long serialVersionUID = -4206021311591459213L;

    public static final int PLAIN = 0;
    public static final int BOLD = 1;
    public static final int ITALIC = 2;
    public static final String DIALOG = "Dialog";
    public static final String DIALOG_INPUT = "DialogInput";
    public static final String MONOSPACED = "Monospaced";
    public static final String SERIF = "Serif";
    public static final String SANS_SERIF = "SansSerif";

    protected String name;
    protected int style;
    protected int size;
    private transient Typeface typeface;

    public Font(String name, int style, int size) {
        this.name = name != null ? name : DIALOG;
        this.style = style & (BOLD | ITALIC);
        this.size = Math.max(1, size);
    }

    public String getFamily() {
        return name;
    }

    public String getFontName() {
        return name;
    }

    public String getName() {
        return name;
    }

    public int getStyle() {
        return style;
    }

    public int getSize() {
        return size;
    }

    public float getSize2D() {
        return (float) size;
    }

    public boolean isPlain() {
        return style == PLAIN;
    }

    public boolean isBold() {
        return (style & BOLD) != 0;
    }

    public boolean isItalic() {
        return (style & ITALIC) != 0;
    }

    public Font deriveFont(int style) {
        return new Font(name, style, size);
    }

    public Font deriveFont(float size) {
        Font f = new Font(name, style, 1);
        f.size = Math.max(1, (int) Math.round(size));
        return f;
    }

    public Font deriveFont(int style, float size) {
        Font f = new Font(name, style, 1);
        f.size = Math.max(1, (int) Math.round(size));
        return f;
    }

    public Font deriveFont(int style, int size) {
        return new Font(name, style, size);
    }

    public Font deriveFont(java.awt.geom.AffineTransform trans) {
        return this;
    }

    public Font deriveFont(Map<? extends VASSAL.awt.font.TextAttribute, ?> attributes) {
        return this;
    }

    public boolean canDisplay(char c) {
        return true;
    }

    public int canDisplayUpTo(String str) {
        return -1;
    }

    public Typeface getTypeface() {
        if (typeface == null) {
            try {
                typeface = Typeface.create(name, style);
            } catch (Throwable t) {
                typeface = Typeface.DEFAULT;
            }
            if (typeface == null) {
                typeface = Typeface.DEFAULT;
            }
        }
        return typeface;
    }

    public FontMetrics getFontMetrics() {
        return new FontMetrics(this);
    }

    public VASSAL.awt.font.LineMetrics getLineMetrics(String str, VASSAL.awt.font.FontRenderContext frc) {
        return new VASSAL.awt.font.LineMetrics(this);
    }

    public java.awt.geom.Rectangle2D getStringBounds(String str, VASSAL.awt.font.FontRenderContext frc) {
        Paint p = new Paint();
        p.setTypeface(getTypeface());
        p.setTextSize(size);
        Paint.FontMetrics fm = p.getFontMetrics();
        float w = p.measureText(str);
        return new java.awt.geom.Rectangle2D.Float(0, fm.ascent, w, fm.descent - fm.ascent);
    }

    public VASSAL.awt.font.GlyphVector createGlyphVector(VASSAL.awt.font.FontRenderContext frc, String str) {
        return new VASSAL.awt.font.GlyphVector(this, str);
    }

    public String toString() {
        return "java.awt.Font[family=" + name + ",name=" + name + ",style=" + styleName() + ",size=" + size + "]";
    }

    private String styleName() {
        switch (style) {
            case PLAIN: return "plain";
            case BOLD: return "bold";
            case ITALIC: return "italic";
            case BOLD | ITALIC: return "bolditalic";
            default: return "plain";
        }
    }

    public boolean equals(Object obj) {
        if (obj instanceof Font) {
            Font f = (Font) obj;
            return name.equals(f.name) && style == f.style && size == f.size;
        }
        return false;
    }

    public int hashCode() {
        return name.hashCode() ^ style ^ (size << 16);
    }

    public static Font decode(String str) {
        if (str == null) {
            return new Font(DIALOG, PLAIN, 12);
        }
        String fname = str;
        int fstyle = PLAIN;
        int fsize = 12;
        String[] parts = str.split("-");
        // Try to parse trailing numeric size
        int lastDash = str.lastIndexOf('-');
        if (lastDash > 0) {
            try {
                fsize = Integer.parseInt(str.substring(lastDash + 1).trim());
                String rest = str.substring(0, lastDash);
                int prevDash = rest.lastIndexOf('-');
                if (prevDash > 0) {
                    String styleStr = rest.substring(prevDash + 1).toLowerCase();
                    if (styleStr.equals("bold") || styleStr.equals("plain") || styleStr.equals("italic") || styleStr.equals("bolditalic")) {
                        if (styleStr.contains("bold")) fstyle |= BOLD;
                        if (styleStr.contains("italic")) fstyle |= ITALIC;
                        fname = rest.substring(0, prevDash);
                    } else {
                        fname = rest;
                    }
                } else {
                    fname = rest;
                }
            } catch (NumberFormatException e) {
                // keep defaults
            }
        }
        return new Font(fname, fstyle, fsize);
    }
}
