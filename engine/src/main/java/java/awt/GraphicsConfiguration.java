package java.awt;

import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.ColorModel;

public abstract class GraphicsConfiguration {
    protected GraphicsConfiguration() {
    }

    public abstract GraphicsDevice getDevice();

    public abstract ColorModel getColorModel();

    public abstract Rectangle getBounds();

    public AffineTransform getDefaultTransform() {
        return new AffineTransform();
    }

    public AffineTransform getNormalizingTransform() {
        return new AffineTransform();
    }

    public BufferedImage createCompatibleImage(int width, int height) {
        return new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
    }

    public BufferedImage createCompatibleImage(int width, int height, int transparency) {
        return new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
    }
}
