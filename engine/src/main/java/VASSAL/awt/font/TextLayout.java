package VASSAL.awt.font;

import android.graphics.Paint;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;

public class TextLayout {
    private final String text;
    private final Font font;
    private final Paint paint;
    private final Paint.FontMetrics fm;

    public TextLayout(String string, Font font, FontRenderContext frc) {
        this.text = string == null ? "" : string;
        this.font = font;
        this.paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(font.getTypeface());
        paint.setTextSize(font.getSize());
        this.fm = paint.getFontMetrics();
    }

    public float getAscent() {
        return -fm.ascent;
    }

    public float getDescent() {
        return fm.descent;
    }

    public float getLeading() {
        return fm.leading;
    }

    public float getAdvance() {
        return paint.measureText(text);
    }

    public Rectangle2D getBounds() {
        float w = getAdvance();
        return new Rectangle2D.Float(0, -getAscent(), w, getAscent() + getDescent());
    }

    public void draw(Graphics2D g, float x, float y) {
        g.drawString(text, x, y);
    }

    public Font getFont() {
        return font;
    }

    public String getText() {
        return text;
    }
}
