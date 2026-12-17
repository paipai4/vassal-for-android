package java.awt;

import java.util.Arrays;

public class BasicStroke implements Stroke {
    public static final int JOIN_MITER = 0;
    public static final int JOIN_ROUND = 1;
    public static final int JOIN_BEVEL = 2;
    public static final int CAP_BUTT = 0;
    public static final int CAP_ROUND = 1;
    public static final int CAP_SQUARE = 2;

    private final float width;
    private final int cap;
    private final int join;
    private final float miterlimit;
    private final float[] dash;
    private final float dashPhase;

    public BasicStroke(float width, int cap, int join, float miterlimit, float[] dash, float dashPhase) {
        if (width < 0.0f) {
            throw new IllegalArgumentException("negative width");
        }
        if (cap != CAP_BUTT && cap != CAP_ROUND && cap != CAP_SQUARE) {
            throw new IllegalArgumentException("illegal end cap value");
        }
        if (join != JOIN_MITER && join != JOIN_ROUND && join != JOIN_BEVEL) {
            throw new IllegalArgumentException("illegal line join value");
        }
        if (miterlimit < 1.0f) {
            throw new IllegalArgumentException("miter limit must be >= 1");
        }
        if (dash != null) {
            if (dashPhase < 0.0f) {
                throw new IllegalArgumentException("negative dash phase");
            }
            for (float d : dash) {
                if (d < 0.0f) {
                    throw new IllegalArgumentException("negative dash length");
                }
            }
        }
        this.width = width;
        this.cap = cap;
        this.join = join;
        this.miterlimit = miterlimit;
        this.dash = dash == null ? null : Arrays.copyOf(dash, dash.length);
        this.dashPhase = dashPhase;
    }

    public BasicStroke(float width, int cap, int join, float miterlimit) {
        this(width, cap, join, miterlimit, null, 0.0f);
    }

    public BasicStroke(float width, int cap, int join) {
        this(width, cap, join, 10.0f, null, 0.0f);
    }

    public BasicStroke(float width) {
        this(width, CAP_SQUARE, JOIN_MITER, 10.0f, null, 0.0f);
    }

    public BasicStroke() {
        this(1.0f, CAP_SQUARE, JOIN_MITER, 10.0f, null, 0.0f);
    }

    public Shape createStrokedShape(Shape s) {
        return s;
    }

    public float getLineWidth() { return width; }
    public int getEndCap() { return cap; }
    public int getLineJoin() { return join; }
    public float getMiterLimit() { return miterlimit; }
    public float[] getDashArray() { return dash == null ? null : dash.clone(); }
    public float getDashPhase() { return dashPhase; }

    public boolean equals(Object obj) {
        if (obj instanceof BasicStroke) {
            BasicStroke b = (BasicStroke) obj;
            return width == b.width && cap == b.cap && join == b.join && miterlimit == b.miterlimit
                && dashPhase == b.dashPhase && Arrays.equals(dash, b.dash);
        }
        return false;
    }

    public int hashCode() {
        int h = Float.floatToIntBits(width) ^ (cap << 8) ^ (join << 12) ^ Float.floatToIntBits(miterlimit);
        if (dash != null) {
            h ^= Float.floatToIntBits(dashPhase);
            for (float d : dash) {
                h = h * 31 + Float.floatToIntBits(d);
            }
        }
        return h;
    }
}
