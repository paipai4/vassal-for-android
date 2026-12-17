package java.awt;

import android.graphics.Paint;

public class FontMetrics implements java.io.Serializable {
    private static final long serialVersionUID = 1681126225205050147L;
    protected Font font;
    private transient Paint paint;
    private transient android.graphics.Paint.FontMetrics fm;

    public FontMetrics(Font font) {
        this.font = font;
    }

    public Font getFont() {
        return font;
    }

    private Paint paint() {
        if (paint == null) {
            paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            paint.setTypeface(font.getTypeface());
            paint.setTextSize(font.getSize());
        }
        return paint;
    }

    private android.graphics.Paint.FontMetrics fm() {
        if (fm == null) {
            fm = paint().getFontMetrics();
        }
        return fm;
    }

    public int getLeading() {
        return Math.round(fm().leading);
    }

    public int getAscent() {
        return Math.round(-fm().ascent);
    }

    public int getDescent() {
        return Math.round(fm().descent);
    }

    public int getHeight() {
        return getAscent() + getDescent() + getLeading();
    }

    public int getMaxAdvance() {
        return -1;
    }

    public int getMaxAscent() {
        return getAscent();
    }

    @Deprecated
    public int getMaxDecent() {
        return getMaxDescent();
    }

    public int getMaxDescent() {
        return getDescent();
    }

    public int[] getWidths() {
        return new int[256];
    }

    public int charWidth(int codePoint) {
        if (codePoint < 256) {
            return charWidth((char) codePoint);
        }
        return Math.round(paint().measureText(new String(Character.toChars(codePoint))));
    }

    public int charWidth(char c) {
        return Math.round(paint().measureText(String.valueOf(c)));
    }

    public int stringWidth(String str) {
        return (int) Math.ceil(paint().measureText(str));
    }

    public int charsWidth(char[] data, int off, int len) {
        return stringWidth(new String(data, off, len));
    }

    public int bytesWidth(byte[] data, int off, int len) {
        return stringWidth(new String(data, off, len));
    }

    public java.awt.geom.Rectangle2D getStringBounds(String str, Graphics context) {
        return new java.awt.geom.Rectangle2D.Double(0, -getAscent(), stringWidth(str), getHeight());
    }

    public java.awt.geom.Rectangle2D getStringBounds(char[] data, int off, int len, Graphics context) {
        return getStringBounds(new String(data, off, len), context);
    }
}
