package java.awt.image.renderable;

import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;

public class RenderContext {
    public RenderContext(AffineTransform usr2dev) {
    }
    public RenderContext(AffineTransform usr2dev, Shape aoi) {
    }
    public RenderContext(AffineTransform usr2dev, Shape aoi, RenderingHints hints) {
    }
}
