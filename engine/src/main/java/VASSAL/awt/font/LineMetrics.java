package VASSAL.awt.font;

import java.awt.Font;
import java.awt.FontMetrics;

public class LineMetrics {
    private final FontMetrics fm;

    public LineMetrics(Font font) {
        this.fm = font.getFontMetrics();
    }

    public int getNumChars() { return 0; }
    public float getAscent() { return fm.getAscent(); }
    public float getDescent() { return fm.getDescent(); }
    public float getLeading() { return fm.getLeading(); }
    public float getHeight() { return fm.getHeight(); }
    public float getBaseline() { return getAscent(); }
    public float getBaselineIndex() { return 0; }
    public float[] getBaselineOffsets() { return new float[]{getAscent()}; }
    public float getStrikethroughOffset() { return -getAscent() / 3f; }
    public float getStrikethroughThickness() { return 1f; }
    public float getUnderlineOffset() { return getAscent() / 2f; }
    public float getUnderlineThickness() { return 1f; }
}
