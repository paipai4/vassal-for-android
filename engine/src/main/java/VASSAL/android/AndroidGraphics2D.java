package VASSAL.android;

import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.TexturePaint;
import VASSAL.awt.font.FontRenderContext;
import VASSAL.awt.font.GlyphVector;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.awt.geom.ShapePath;
import java.awt.image.BufferedImage;
import java.awt.image.BufferedImageOp;
import java.awt.image.ImageObserver;
import java.awt.image.RenderedImage;
import java.awt.image.renderable.RenderableImage;
import java.text.AttributedCharacterIterator;
import java.util.Map;

public class AndroidGraphics2D extends Graphics2D {
    private final Canvas canvas;
    private AffineTransform transform = new AffineTransform();
    private Color color = Color.black;
    private java.awt.Paint userPaint;
    private Font font = new Font(Font.DIALOG, Font.PLAIN, 12);
    private Stroke stroke = new BasicStroke(1.0f);
    private Composite composite = AlphaComposite.SrcOver;
    private Shape clip;
    private RenderingHints hints = new RenderingHints((Map) null);
    private Color background = Color.white;
    private double offsetX;
    private double offsetY;
    private boolean disposed;

    public AndroidGraphics2D(Canvas canvas) {
        this.canvas = canvas;
    }

    private AndroidGraphics2D(AndroidGraphics2D src) {
        this.canvas = src.canvas;
        this.transform = new AffineTransform(src.transform);
        this.color = src.color;
        this.userPaint = src.userPaint;
        this.font = src.font;
        this.stroke = src.stroke;
        this.composite = src.composite;
        this.clip = src.clip;
        this.hints = (RenderingHints) src.hints.clone();
        this.background = src.background;
        this.offsetX = src.offsetX;
        this.offsetY = src.offsetY;
    }

    private void begin() {
        canvas.save();
        if (offsetX != 0 || offsetY != 0) {
            canvas.translate((float) offsetX, (float) offsetY);
        }
        if (!transform.isIdentity()) {
            canvas.concat(transform.toAndroidMatrix());
        }
        if (clip != null) {
            canvas.clipPath(toPath(clip));
        }
    }

    private void end() {
        canvas.restore();
    }

    private static Path toPath(Shape s) {
        if (s instanceof Area) {
            return ((Area) s).getAndroidPath();
        }
        if (s instanceof java.awt.geom.Path2D) {
            return ((java.awt.geom.Path2D) s).getAndroidPath();
        }
        return ShapePath.toAndroidPath(s, null);
    }

    private Paint newPaint(boolean strokeStyle, boolean text) {
        Paint p = new Paint();
        boolean aa = true;
        Object v = hints.get(RenderingHints.KEY_ANTIALIASING);
        if (v == RenderingHints.VALUE_ANTIALIAS_OFF) {
            aa = false;
        }
        p.setAntiAlias(aa);
        p.setFilterBitmap(true);
        p.setDither(true);

        float compAlpha = 1.0f;
        PorterDuff.Mode mode = null;
        if (composite instanceof AlphaComposite) {
            AlphaComposite ac = (AlphaComposite) composite;
            compAlpha = ac.getAlpha();
            switch (ac.getRule()) {
                case AlphaComposite.CLEAR: mode = PorterDuff.Mode.CLEAR; break;
                case AlphaComposite.SRC: mode = PorterDuff.Mode.SRC; break;
                case AlphaComposite.SRC_OVER: mode = PorterDuff.Mode.SRC_OVER; break;
                case AlphaComposite.DST_OVER: mode = PorterDuff.Mode.DST_OVER; break;
                case AlphaComposite.SRC_IN: mode = PorterDuff.Mode.SRC_IN; break;
                case AlphaComposite.DST_IN: mode = PorterDuff.Mode.DST_IN; break;
                case AlphaComposite.SRC_OUT: mode = PorterDuff.Mode.SRC_OUT; break;
                case AlphaComposite.DST_OUT: mode = PorterDuff.Mode.DST_OUT; break;
                case AlphaComposite.SRC_ATOP: mode = PorterDuff.Mode.SRC_ATOP; break;
                case AlphaComposite.DST_ATOP: mode = PorterDuff.Mode.DST_ATOP; break;
                case AlphaComposite.XOR: mode = PorterDuff.Mode.XOR; break;
                default: break;
            }
        }

        if (userPaint instanceof TexturePaint) {
            TexturePaint tp = (TexturePaint) userPaint;
            Image img = tp.getImage();
            android.graphics.Bitmap bmp = img == null ? null : img.getBitmap();
            if (bmp != null) {
                BitmapShader shader = new BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
                Rectangle2D anchor = tp.getAnchorRect();
                android.graphics.Matrix m = new android.graphics.Matrix();
                m.postScale((float) (anchor.getWidth() / Math.max(1, bmp.getWidth())),
                    (float) (anchor.getHeight() / Math.max(1, bmp.getHeight())));
                m.postTranslate((float) anchor.getX(), (float) anchor.getY());
                // The shader matrix should compensate the current transform so patterns stay fixed in user space.
                android.graphics.Matrix inv = new android.graphics.Matrix();
                new AffineTransform(transform).toAndroidMatrix().invert(inv);
                m.preConcat(inv);
                shader.setLocalMatrix(m);
                p.setShader(shader);
                p.setAlpha((int) (255 * compAlpha));
            } else {
                p.setColor(android.graphics.Color.argb((int) (color.getAlpha() * compAlpha), color.getRed(), color.getGreen(), color.getBlue()));
            }
        } else {
            int a = (int) (color.getAlpha() * compAlpha + 0.5f);
            p.setColor(android.graphics.Color.argb(a, color.getRed(), color.getGreen(), color.getBlue()));
        }

        if (mode != null) {
            p.setXfermode(new PorterDuffXfermode(mode));
        }

        if (strokeStyle) {
            p.setStyle(Paint.Style.STROKE);
            if (stroke instanceof BasicStroke) {
                BasicStroke bs = (BasicStroke) stroke;
                p.setStrokeWidth(bs.getLineWidth());
                switch (bs.getEndCap()) {
                    case BasicStroke.CAP_ROUND: p.setStrokeCap(Paint.Cap.ROUND); break;
                    case BasicStroke.CAP_SQUARE: p.setStrokeCap(Paint.Cap.SQUARE); break;
                    default: p.setStrokeCap(Paint.Cap.BUTT); break;
                }
                switch (bs.getLineJoin()) {
                    case BasicStroke.JOIN_ROUND: p.setStrokeJoin(Paint.Join.ROUND); break;
                    case BasicStroke.JOIN_BEVEL: p.setStrokeJoin(Paint.Join.BEVEL); break;
                    default: p.setStrokeJoin(Paint.Join.MITER); break;
                }
                p.setStrokeMiter(bs.getMiterLimit());
                float[] dash = bs.getDashArray();
                if (dash != null && dash.length > 0) {
                    p.setPathEffect(new DashPathEffect(dash, bs.getDashPhase()));
                }
            }
        } else {
            p.setStyle(Paint.Style.FILL);
        }

        if (text) {
            p.setTypeface(font.getTypeface());
            p.setTextSize(font.getSize());
            p.setStyle(Paint.Style.FILL);
        }
        return p;
    }

    private static android.graphics.Bitmap bitmapOf(Image img) {
        if (img == null) {
            return null;
        }
        return img.getBitmap();
    }

    @Override
    public Graphics create() {
        return new AndroidGraphics2D(this);
    }

    @Override
    public Graphics create(int x, int y, int width, int height) {
        AndroidGraphics2D g = new AndroidGraphics2D(this);
        g.offsetX = x;
        g.offsetY = y;
        Shape oldClip = g.clip;
        g.clip = new java.awt.Rectangle(0, 0, width, height);
        return g;
    }

    @Override
    public void translate(int x, int y) {
        transform.translate(x, y);
    }

    @Override
    public void translate(double tx, double ty) {
        transform.translate(tx, ty);
    }

    @Override
    public void rotate(double theta) {
        transform.rotate(theta);
    }

    @Override
    public void rotate(double theta, double x, double y) {
        transform.rotate(theta, x, y);
    }

    @Override
    public void scale(double sx, double sy) {
        transform.scale(sx, sy);
    }

    @Override
    public void shear(double shx, double shy) {
        transform.shear(shx, shy);
    }

    @Override
    public void transform(AffineTransform Tx) {
        transform.concatenate(Tx);
    }

    @Override
    public void setTransform(AffineTransform Tx) {
        transform = Tx == null ? new AffineTransform() : new AffineTransform(Tx);
    }

    @Override
    public AffineTransform getTransform() {
        return new AffineTransform(transform);
    }

    @Override
    public Color getColor() {
        return color;
    }

    @Override
    public void setColor(Color c) {
        if (c != null) {
            color = c;
            userPaint = null;
        }
    }

    @Override
    public java.awt.Paint getPaint() {
        return userPaint != null ? userPaint : color;
    }

    @Override
    public void setPaint(java.awt.Paint paint) {
        if (paint == null) {
            return;
        }
        if (paint instanceof Color) {
            setColor((Color) paint);
        } else {
            userPaint = paint;
        }
    }

    @Override
    public void setPaintMode() {
    }

    @Override
    public void setXORMode(Color c1) {
    }

    @Override
    public Font getFont() {
        return font;
    }

    @Override
    public void setFont(Font font) {
        if (font != null) {
            this.font = font;
        }
    }

    @Override
    public FontMetrics getFontMetrics(Font f) {
        return new FontMetrics(f == null ? font : f);
    }

    @Override
    public FontMetrics getFontMetrics() {
        return new FontMetrics(font);
    }

    @Override
    public Composite getComposite() {
        return composite;
    }

    @Override
    public void setComposite(Composite comp) {
        if (comp != null) {
            composite = comp;
        }
    }

    @Override
    public Stroke getStroke() {
        return stroke;
    }

    @Override
    public void setStroke(Stroke s) {
        if (s != null) {
            stroke = s;
        }
    }

    @Override
    public void setBackground(Color color) {
        if (color != null) {
            background = color;
        }
    }

    @Override
    public Color getBackground() {
        return background;
    }

    @Override
    public void setRenderingHint(RenderingHints.Key hintKey, Object hintValue) {
        hints.put(hintKey, hintValue);
    }

    @Override
    public Object getRenderingHint(RenderingHints.Key hintKey) {
        return hints.get(hintKey);
    }

    @Override
    public void setRenderingHints(Map<?, ?> hints) {
        this.hints.clear();
        if (hints != null) {
            this.hints.putAll(hints);
        }
    }

    @Override
    public void addRenderingHints(Map<?, ?> hints) {
        if (hints != null) {
            this.hints.putAll(hints);
        }
    }

    @Override
    public RenderingHints getRenderingHints() {
        return (RenderingHints) hints.clone();
    }

    @Override
    public FontRenderContext getFontRenderContext() {
        return new FontRenderContext(transform, true, false);
    }

    @Override
    public GraphicsConfiguration getDeviceConfiguration() {
        return java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration();
    }

    @Override
    public Shape getClip() {
        return clip;
    }

    @Override
    public Rectangle getClipBounds() {
        if (clip == null) {
            return null;
        }
        return clip.getBounds();
    }

    @Override
    public void setClip(Shape clip) {
        this.clip = clip;
    }

    @Override
    public void setClip(int x, int y, int width, int height) {
        this.clip = new java.awt.Rectangle(x, y, width, height);
    }

    @Override
    public void clipRect(int x, int y, int width, int height) {
        clip(new java.awt.Rectangle(x, y, width, height));
    }

    @Override
    public void clip(Shape s) {
        if (s == null) {
            return;
        }
        if (clip == null) {
            clip = s;
        } else {
            Area a = new Area(clip);
            a.intersect(new Area(s));
            clip = a;
        }
    }

    @Override
    public void draw(Shape s) {
        begin();
        canvas.drawPath(toPath(s), newPaint(true, false));
        end();
    }

    @Override
    public void fill(Shape s) {
        begin();
        canvas.drawPath(toPath(s), newPaint(false, false));
        end();
    }

    @Override
    public boolean hit(Rectangle rect, Shape s, boolean onStroke) {
        return s != null && s.intersects(rect);
    }

    @Override
    public void copyArea(int x, int y, int width, int height, int dx, int dy) {
    }

    @Override
    public void drawLine(int x1, int y1, int x2, int y2) {
        begin();
        canvas.drawLine(x1, y1, x2, y2, newPaint(true, false));
        end();
    }

    @Override
    public void fillRect(int x, int y, int width, int height) {
        begin();
        canvas.drawRect(x, y, x + width, y + height, newPaint(false, false));
        end();
    }

    @Override
    public void clearRect(int x, int y, int width, int height) {
        Color old = color;
        java.awt.Paint oldPaint = userPaint;
        color = background;
        userPaint = null;
        begin();
        canvas.drawRect(x, y, x + width, y + height, newPaint(false, false));
        end();
        color = old;
        userPaint = oldPaint;
    }

    @Override
    public void drawRoundRect(int x, int y, int width, int height, int arcWidth, int arcHeight) {
        draw(new java.awt.geom.RoundRectangle2D.Double(x, y, width, height, arcWidth, arcHeight));
    }

    @Override
    public void fillRoundRect(int x, int y, int width, int height, int arcWidth, int arcHeight) {
        fill(new java.awt.geom.RoundRectangle2D.Double(x, y, width, height, arcWidth, arcHeight));
    }

    @Override
    public void drawOval(int x, int y, int width, int height) {
        draw(new java.awt.geom.Ellipse2D.Double(x, y, width, height));
    }

    @Override
    public void fillOval(int x, int y, int width, int height) {
        fill(new java.awt.geom.Ellipse2D.Double(x, y, width, height));
    }

    @Override
    public void drawArc(int x, int y, int width, int height, int startAngle, int arcAngle) {
        draw(new java.awt.geom.Arc2D.Double(x, y, width, height, startAngle, arcAngle, java.awt.geom.Arc2D.OPEN));
    }

    @Override
    public void fillArc(int x, int y, int width, int height, int startAngle, int arcAngle) {
        fill(new java.awt.geom.Arc2D.Double(x, y, width, height, startAngle, arcAngle, java.awt.geom.Arc2D.PIE));
    }

    @Override
    public void drawPolyline(int[] xPoints, int[] yPoints, int nPoints) {
        if (nPoints <= 1) {
            return;
        }
        Path p = new Path();
        p.moveTo(xPoints[0], yPoints[0]);
        for (int i = 1; i < nPoints; i++) {
            p.lineTo(xPoints[i], yPoints[i]);
        }
        begin();
        canvas.drawPath(p, newPaint(true, false));
        end();
    }

    @Override
    public void fillPolygon(int[] xPoints, int[] yPoints, int nPoints) {
        if (nPoints <= 2) {
            return;
        }
        Path p = new Path();
        p.moveTo(xPoints[0], yPoints[0]);
        for (int i = 1; i < nPoints; i++) {
            p.lineTo(xPoints[i], yPoints[i]);
        }
        p.close();
        begin();
        canvas.drawPath(p, newPaint(false, false));
        end();
    }

    @Override
    public void drawString(String str, int x, int y) {
        drawString(str, (float) x, (float) y);
    }

    @Override
    public void drawString(String str, float x, float y) {
        if (str == null || str.isEmpty()) {
            return;
        }
        begin();
        canvas.drawText(str, x, y, newPaint(false, true));
        end();
    }

    @Override
    public void drawString(AttributedCharacterIterator iterator, int x, int y) {
        drawString(iterator, (float) x, (float) y);
    }

    @Override
    public void drawString(AttributedCharacterIterator iterator, float x, float y) {
        if (iterator == null) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (char c = iterator.first(); c != AttributedCharacterIterator.DONE; c = iterator.next()) {
            sb.append(c);
        }
        drawString(sb.toString(), x, y);
    }

    @Override
    public void drawGlyphVector(GlyphVector g, float x, float y) {
        if (g != null) {
            drawString(g.getText(), x, y);
        }
    }

    private boolean drawBitmapAt(android.graphics.Bitmap bmp, RectF dst, int sx, int sy, int sw, int sh, Color bg, boolean useSrc) {
        begin();
        if (bg != null) {
            Color old = color;
            java.awt.Paint oldPaint = userPaint;
            color = bg;
            userPaint = null;
            canvas.drawRect(dst, newPaint(false, false));
            color = old;
            userPaint = oldPaint;
        }
        Paint p = newPaint(false, false);
        if (useSrc) {
            canvas.drawBitmap(bmp, new Rect(sx, sy, sx + sw, sy + sh), dst, p);
        } else {
            canvas.drawBitmap(bmp, null, dst, p);
        }
        end();
        return true;
    }

    private static void fixRect(RectF r) {
        if (r.right < r.left) {
            float t = r.left; r.left = r.right; r.right = t;
        }
        if (r.bottom < r.top) {
            float t = r.top; r.top = r.bottom; r.bottom = t;
        }
    }

    @Override
    public boolean drawImage(Image img, int x, int y, ImageObserver observer) {
        android.graphics.Bitmap bmp = bitmapOf(img);
        if (bmp == null) {
            return false;
        }
        return drawBitmapAt(bmp, new RectF(x, y, x + bmp.getWidth(), y + bmp.getHeight()), 0, 0, 0, 0, null, false);
    }

    @Override
    public boolean drawImage(Image img, int x, int y, int width, int height, ImageObserver observer) {
        android.graphics.Bitmap bmp = bitmapOf(img);
        if (bmp == null) {
            return false;
        }
        return drawBitmapAt(bmp, new RectF(x, y, x + width, y + height), 0, 0, 0, 0, null, false);
    }

    @Override
    public boolean drawImage(Image img, int x, int y, Color bgcolor, ImageObserver observer) {
        android.graphics.Bitmap bmp = bitmapOf(img);
        if (bmp == null) {
            return false;
        }
        return drawBitmapAt(bmp, new RectF(x, y, x + bmp.getWidth(), y + bmp.getHeight()), 0, 0, 0, 0, bgcolor, false);
    }

    @Override
    public boolean drawImage(Image img, int x, int y, int width, int height, Color bgcolor, ImageObserver observer) {
        android.graphics.Bitmap bmp = bitmapOf(img);
        if (bmp == null) {
            return false;
        }
        return drawBitmapAt(bmp, new RectF(x, y, x + width, y + height), 0, 0, 0, 0, bgcolor, false);
    }

    @Override
    public boolean drawImage(Image img, int dx1, int dy1, int dx2, int dy2, int sx1, int sy1, int sx2, int sy2, ImageObserver observer) {
        android.graphics.Bitmap bmp = bitmapOf(img);
        if (bmp == null) {
            return false;
        }
        RectF dst = new RectF(dx1, dy1, dx2, dy2);
        fixRect(dst);
        // Handle flipped source rects
        float sxl = Math.min(sx1, sx2);
        float syl = Math.min(sy1, sy2);
        float sw = Math.abs(sx2 - sx1);
        float sh = Math.abs(sy2 - sy1);
        begin();
        canvas.drawBitmap(bmp, new Rect((int) sxl, (int) syl, (int) (sxl + sw), (int) (syl + sh)), dst, newPaint(false, false));
        end();
        return true;
    }

    @Override
    public boolean drawImage(Image img, int dx1, int dy1, int dx2, int dy2, int sx1, int sy1, int sx2, int sy2, Color bgcolor, ImageObserver observer) {
        android.graphics.Bitmap bmp = bitmapOf(img);
        if (bmp == null) {
            return false;
        }
        if (bgcolor != null) {
            RectF dst = new RectF(dx1, dy1, dx2, dy2);
            fixRect(dst);
            begin();
            Color old = color;
            java.awt.Paint oldPaint = userPaint;
            color = bgcolor;
            userPaint = null;
            canvas.drawRect(dst, newPaint(false, false));
            color = old;
            userPaint = oldPaint;
            end();
        }
        return drawImage(img, dx1, dy1, dx2, dy2, sx1, sy1, sx2, sy2, observer);
    }

    @Override
    public boolean drawImage(Image img, AffineTransform xform, ImageObserver obs) {
        android.graphics.Bitmap bmp = bitmapOf(img);
        if (bmp == null) {
            return false;
        }
        begin();
        if (xform != null) {
            canvas.concat(xform.toAndroidMatrix());
        }
        canvas.drawBitmap(bmp, 0, 0, newPaint(false, false));
        end();
        return true;
    }

    @Override
    public void drawImage(BufferedImage img, BufferedImageOp op, int x, int y) {
        if (img == null) {
            return;
        }
        if (op != null) {
            BufferedImage filtered = op.filter(img, null);
            if (filtered != null) {
                img = filtered;
            }
        }
        drawImage((Image) img, x, y, (ImageObserver) null);
    }

    @Override
    public void drawRenderedImage(RenderedImage img, AffineTransform xform) {
        if (img instanceof Image) {
            drawImage((Image) img, xform, (ImageObserver) null);
        }
    }

    @Override
    public void drawRenderableImage(RenderableImage img, AffineTransform xform) {
        if (img instanceof Image) {
            drawImage((Image) img, xform, (ImageObserver) null);
        } else if (img != null) {
            RenderedImage ri = (xform == null)
                ? img.createDefaultRendering()
                : img.createRendering(new java.awt.image.renderable.RenderContext(xform));
            if (ri != null) {
                drawRenderedImage(ri, xform);
            }
        }
    }

    @Override
    public void dispose() {
        disposed = true;
    }

    public Canvas getCanvas() {
        return canvas;
    }
}
