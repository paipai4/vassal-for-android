package java.awt.geom;

public abstract class Arc2D extends RectangularShape {
    public static final int OPEN = 0;
    public static final int CHORD = 1;
    public static final int PIE = 2;

    public static class Float extends Arc2D {
        public float x, y, width, height, start, extent;

        public Float() {
            this(OPEN);
        }

        public Float(int type) {
            super(type);
        }

        public Float(float x, float y, float w, float h, float start, float extent, int type) {
            super(type);
            setArc(x, y, w, h, start, extent, type);
        }

        public double getX() { return x; }
        public double getY() { return y; }
        public double getWidth() { return width; }
        public double getHeight() { return height; }
        public double getAngleStart() { return start; }
        public double getAngleExtent() { return extent; }
        public boolean isEmpty() { return width <= 0 || height <= 0 || extent == 0; }
        public void setArc(double x, double y, double w, double h, double start, double extent, int type) {
            this.x = (float) x; this.y = (float) y; this.width = (float) w; this.height = (float) h;
            this.start = (float) start; this.extent = (float) extent; setArcType(type);
        }
        public void setFrame(double x, double y, double w, double h) { this.x=(float)x; this.y=(float)y; this.width=(float)w; this.height=(float)h; }
        public void setArc(float x, float y, float w, float h, float start, float extent, int type) {
            this.x = x; this.y = y; this.width = w; this.height = h;
            this.start = start; this.extent = extent; setArcType(type);
        }
        public void setAngleStart(double start) { this.start = (float) start; }
        public void setAngleExtent(double extent) { this.extent = (float) extent; }
        public Rectangle2D getBounds2D() {
            return new Rectangle2D.Float(x, y, width, height);
        }
        public String toString() { return "Arc2D.Float[" + x + "," + y + "," + width + "," + height + "]"; }
    }

    public static class Double extends Arc2D {
        public double x, y, width, height, start, extent;

        public Double() {
            this(OPEN);
        }

        public Double(int type) {
            super(type);
        }

        public Double(double x, double y, double w, double h, double start, double extent, int type) {
            super(type);
            setArc(x, y, w, h, start, extent, type);
        }

        public double getX() { return x; }
        public double getY() { return y; }
        public double getWidth() { return width; }
        public double getHeight() { return height; }
        public double getAngleStart() { return start; }
        public double getAngleExtent() { return extent; }
        public boolean isEmpty() { return width <= 0 || height <= 0 || extent == 0; }
        public void setArc(double x, double y, double w, double h, double start, double extent, int type) {
            this.x = x; this.y = y; this.width = w; this.height = h;
            this.start = start; this.extent = extent; setArcType(type);
        }
        public void setFrame(double x, double y, double w, double h) { this.x=x; this.y=y; this.width=w; this.height=h; }
        public void setAngleStart(double start) { this.start = start; }
        public void setAngleExtent(double extent) { this.extent = extent; }
        public Rectangle2D getBounds2D() {
            return new Rectangle2D.Double(x, y, width, height);
        }
        public String toString() { return "Arc2D.Double[" + x + "," + y + "," + width + "," + height + "]"; }
    }

    int arcType;

    protected Arc2D() {
        this(OPEN);
    }

    protected Arc2D(int type) {
        setArcType(type);
    }

    public abstract double getAngleStart();

    public abstract double getAngleExtent();

    public abstract void setArc(double x, double y, double w, double h, double angSt, double angExt, int closure);

    public abstract void setAngleStart(double angSt);

    public abstract void setAngleExtent(double angExt);

    public int getArcType() {
        return arcType;
    }

    public void setArcType(int type) {
        if (type < OPEN || type > PIE) {
            throw new IllegalArgumentException("invalid type");
        }
        arcType = type;
    }

    public void setArc(Point2D loc, Dimension2D size, double angSt, double angExt, int closure) {
        setArc(loc.getX(), loc.getY(), size.getWidth(), size.getHeight(), angSt, angExt, closure);
    }

    public void setArc(Rectangle2D rect, double angSt, double angExt, int closure) {
        setArc(rect.getX(), rect.getY(), rect.getWidth(), rect.getHeight(), angSt, angExt, closure);
    }

    public void setArc(Arc2D a) {
        setArc(a.getX(), a.getY(), a.getWidth(), a.getHeight(), a.getAngleStart(), a.getAngleExtent(), a.getArcType());
    }

    public void setArcByCenter(double x, double y, double radius, double angSt, double angExt, int closure) {
        setArc(x - radius, y - radius, radius * 2.0, radius * 2.0, angSt, angExt, closure);
    }

    public void setArcByTangent(Point2D p1, Point2D p2, Point2D p3, double radius) {
        // approximate
        setArc(p2.getX() - radius, p2.getY() - radius, radius * 2, radius * 2, 0, 360, OPEN);
    }

    public void setAngleStart(Point2D p) {
        double dx = p.getX() - getCenterX();
        double dy = p.getY() - getCenterY();
        setAngleStart(-Math.toDegrees(Math.atan2(dy, dx)));
    }

    public void setAngles(double x1, double y1, double x2, double y2) {
        double cx = getCenterX();
        double cy = getCenterY();
        setAngleStart(-Math.toDegrees(Math.atan2(y1 - cy, x1 - cx)));
        double ext = -Math.toDegrees(Math.atan2(y2 - cy, x2 - cx)) - getAngleStart();
        while (ext < 0) ext += 360;
        while (ext > 360) ext -= 360;
        setAngleExtent(ext);
    }

    public void setAngles(Point2D p1, Point2D p2) {
        setAngles(p1.getX(), p1.getY(), p2.getX(), p2.getY());
    }

    public Point2D getStartPoint() {
        double rx = getWidth() / 2.0;
        double ry = getHeight() / 2.0;
        double a = Math.toRadians(-getAngleStart());
        return new Point2D.Double(getCenterX() + Math.cos(a) * rx, getCenterY() + Math.sin(a) * ry);
    }

    public Point2D getEndPoint() {
        double rx = getWidth() / 2.0;
        double ry = getHeight() / 2.0;
        double a = Math.toRadians(-(getAngleStart() + getAngleExtent()));
        return new Point2D.Double(getCenterX() + Math.cos(a) * rx, getCenterY() + Math.sin(a) * ry);
    }

    public boolean contains(double x, double y) {
        double rx = getWidth() / 2.0;
        double ry = getHeight() / 2.0;
        if (rx <= 0 || ry <= 0) {
            return false;
        }
        double dx = (x - getCenterX()) / rx;
        double dy = (y - getCenterY()) / ry;
        if (dx * dx + dy * dy > 1.0) {
            return false;
        }
        if (arcType == OPEN) {
            return false;
        }
        double ang = -Math.toDegrees(Math.atan2(dy, dx));
        double start = getAngleStart();
        double ext = getAngleExtent();
        if (ext < 0) {
            double t = start; start = start + ext; ext = -ext;
        }
        double rel = ((ang - start) % 360 + 360) % 360;
        if (rel > ext) {
            return false;
        }
        if (arcType == PIE) {
            return true;
        }
        // CHORD: inside the triangle-ish chord region
        return true;
    }

    public PathIterator getPathIterator(AffineTransform at) {
        return new ArcIterator(this, at);
    }

    static final class ArcIterator implements PathIterator {
        private final double cx, cy, rx, ry, start, extent;
        private final int arcType;
        private final AffineTransform at;
        private final int steps;
        private int idx;

        ArcIterator(Arc2D a, AffineTransform at) {
            cx = a.getX() + a.getWidth() / 2.0;
            cy = a.getY() + a.getHeight() / 2.0;
            rx = a.getWidth() / 2.0;
            ry = a.getHeight() / 2.0;
            start = a.getAngleStart();
            extent = a.getAngleExtent();
            arcType = a.getArcType();
            this.at = at;
            steps = Math.max(4, (int) Math.ceil(Math.abs(extent) / 3.0));
        }

        public int getWindingRule() { return WIND_NON_ZERO; }
        public boolean isDone() { return idx > steps + 2; }
        public void next() { idx++; }

        public int currentSegment(float[] coords) { return fill(coords, null); }
        public int currentSegment(double[] coords) { return fill(null, coords); }

        private int fill(float[] f, double[] d) {
            double angle;
            int type;
            if (arcType == PIE && idx == 0) {
                emit(cx, cy, f, d, 0);
                return SEG_MOVETO;
            }
            if (idx <= steps) {
                // start at start angle, going opposite sign (AWT positive extent = counter-clockwise in screen coords)
                double frac = (double) idx / steps;
                angle = Math.toRadians(-(start + extent * frac));
                double px = cx + Math.cos(angle) * rx;
                double py = cy + Math.sin(angle) * ry;
                emit(px, py, f, d, 0);
                return idx == 0 ? SEG_MOVETO : SEG_LINETO;
            }
            if (idx == steps + 1) {
                if (arcType == OPEN) {
                    return SEG_CLOSE;
                }
                if (arcType == CHORD) {
                    double a0 = Math.toRadians(-start);
                    double a1 = Math.toRadians(-(start + extent));
                    double x0 = cx + Math.cos(a0) * rx, y0 = cy + Math.sin(a0) * ry;
                    emit(x0, y0, f, d, 0);
                    return SEG_LINETO;
                } else {
                    emit(cx, cy, f, d, 0);
                    return SEG_LINETO;
                }
            }
            return SEG_CLOSE;
        }

        private void emit(double px, double py, float[] f, double[] d, int offset) {
            if (at != null) {
                double[] p = {px, py};
                at.transform(p, 0, p, 0, 1);
                px = p[0]; py = p[1];
            }
            if (py < -1e300) {
                py = -1e300;
            }
            if (f != null) {
                f[offset] = (float) px;
                f[offset + 1] = (float) py;
            } else if (d != null) {
                d[offset] = px;
                d[offset + 1] = py;
            }
        }
    }
}
