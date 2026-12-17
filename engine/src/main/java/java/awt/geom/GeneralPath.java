package java.awt.geom;

import java.awt.Shape;

public class GeneralPath extends Path2D.Float {
    public GeneralPath() {
        super(WIND_NON_ZERO);
    }

    public GeneralPath(int rule) {
        super(rule);
    }

    public GeneralPath(int rule, int initialCapacity) {
        super(rule, initialCapacity);
    }

    public GeneralPath(Shape s) {
        super(s);
    }

    public GeneralPath(Shape s, AffineTransform at) {
        super(s, at);
    }
}
