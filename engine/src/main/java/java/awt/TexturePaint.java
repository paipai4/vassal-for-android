package java.awt;

import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.ColorModel;

public class TexturePaint implements Paint {
    private final Image img;
    private final Rectangle2D anchor;

    public TexturePaint(Image img, Rectangle2D anchor) {
        this.img = img;
        this.anchor = anchor;
    }

    public Image getImage() {
        return img;
    }

    public Rectangle2D getAnchorRect() {
        return new Rectangle2D.Double(anchor.getX(), anchor.getY(), anchor.getWidth(), anchor.getHeight());
    }

    public PaintContext createContext(ColorModel cm, Rectangle deviceBounds, Rectangle2D userBounds,
                                      AffineTransform xform, RenderingHints hints) {
        return null;
    }

    public int getTransparency() {
        return Transparency.TRANSLUCENT;
    }
}
