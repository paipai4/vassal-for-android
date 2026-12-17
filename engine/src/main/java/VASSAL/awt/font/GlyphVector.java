package VASSAL.awt.font;

import java.awt.Font;

public class GlyphVector {
    private final Font font;
    private final String text;

    public GlyphVector(Font font, String text) {
        this.font = font;
        this.text = text == null ? "" : text;
    }

    public int getNumGlyphs() { return text.length(); }
    public java.awt.geom.Rectangle2D getLogicalBounds() {
        return font.getStringBounds(text, new FontRenderContext());
    }
    public java.awt.geom.Rectangle2D getVisualBounds() { return getLogicalBounds(); }
    public float getGlyphPositionX(int i) { return 0; }
    public String getText() { return text; }
}
