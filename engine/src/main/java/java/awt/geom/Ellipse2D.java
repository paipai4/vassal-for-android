package java.awt.geom;

public abstract class Ellipse2D extends RectangularShape {
    public static class Float extends Ellipse2D {
        public float x;
        public float y;
        public float width;
        public float height;

        public Float() {
        }

        public Float(float x, float y, float w, float h) {
            setFrame(x, y, w, h);
        }

        public double getX() { return x; }
        public double getY() { return y; }
        public double getWidth() { return width; }
        public double getHeight() { return height; }
        public boolean isEmpty() { return width <= 0 || height <= 0; }
        public void setFrame(float x, float y, float w, float h) {
            this.x = x; this.y = y; this.width = w; this.height = h;
        }
        public void setFrame(double x, double y, double w, double h) {
            this.x = (float) x; this.y = (float) y; this.width = (float) w; this.height = (float) h;
        }
        public Rectangle2D getBounds2D() {
            return new Rectangle2D.Float(x, y, width, height);
        }
        public String toString() { return "Ellipse2D.Float[" + x + "," + y + "," + width + "," + height + "]"; }
    }

    public static class Double extends Ellipse2D {
        public double x;
        public double y;
        public double width;
        public double height;

        public Double() {
        }

        public Double(double x, double y, double w, double h) {
            setFrame(x, y, w, h);
        }

        public double getX() { return x; }
        public double getY() { return y; }
        public double getWidth() { return width; }
        public double getHeight() { return height; }
        public boolean isEmpty() { return width <= 0 || height <= 0; }
        public void setFrame(double x, double y, double w, double h) {
            this.x = x; this.y = y; this.width = w; this.height = h;
        }
        public Rectangle2D getBounds2D() {
            return new Rectangle2D.Double(x, y, width, height);
        }
        public String toString() { return "Ellipse2D.Double[" + x + "," + y + "," + width + "," + height + "]"; }
    }

    protected Ellipse2D() {
    }

    public boolean contains(double x, double y) {
        double w = getWidth();
        double h = getHeight();
        if (w <= 0 || h <= 0) {
            return false;
        }
        double cx = getX() + w / 2.0;
        double cy = getY() + h / 2.0;
        double nx = (x - cx) / (w / 2.0);
        double ny = (y - cy) / (h / 2.0);
        return nx * nx + ny * ny <= 1.0;
    }

    public boolean contains(double x, double y, double w, double h) {
        return super.contains(x, y, w, h) && contains(x, y) && contains(x + w, y)
            && contains(x, y + h) && contains(x + w, y + h);
    }

    public boolean intersects(double x, double y, double w, double h) {
        if (!super.intersects(x, y, w, h)) {
            return false;
        }
        double cx = getX() + getWidth() / 2.0;
        double cy = getY() + getHeight() / 2.0;
        double rx = getWidth() / 2.0;
        double ry = getHeight() / 2.0;
        double nx = Math.max(Math.abs(x - cx), Math.abs(x + w - cx));
        double ny = Math.max(Math.abs(y - cy), Math.abs(y + h - cy));
        // if either rect corner inside ellipse or ellipse extreme inside rect
        if ((nx / rx) * (nx / rx) + (ny / ry) * (ny / ry) <= 1.0) {
            return true;
        }
        double dx = Math.max(0, nx - rx);
        double dy = Math.max(0, ny - ry);
        return dx * dx + dy * dy <= 0;
    }

    public PathIterator getPathIterator(AffineTransform at) {
        return new EllipseIterator(this, at);
    }

    static final class EllipseIterator implements PathIterator {
        private final double x, y, w, h;
        private final AffineTransform at;
        private int index;

        EllipseIterator(Ellipse2D e, AffineTransform at) {
            this.x = e.getX();
            this.y = e.getY();
            this.w = e.getWidth();
            this.h = e.getHeight();
            this.at = at;
        }

        public int getWindingRule() { return WIND_NON_ZERO; }
        public boolean isDone() { return index > 5; }
        public void next() { index++; }

        public int currentSegment(float[] coords) {
            return fill(coords, null);
        }

        public int currentSegment(double[] coords) {
            return fill(null, coords);
        }

        private int fill(float[] f, double[] d) {
            if (index >= 6) {
                return SEG_CLOSE;
            }
            if (index == 0) {
                emitPoint(x + w / 2.0, y, f, d);
                return SEG_MOVETO;
            }
            double kappa = 0.5522847498307936;
            double cx = x + w / 2.0;
            double cy = y + h / 2.0;
            double rx = w / 2.0;
            double ry = h / 2.0;
            double sx, sy, c1x, c1y, c2x, c2y, ex, ey;
            switch (index) {
                case 1: // right-top to bottom: top -> right
                    sx = cx; sy = y;
                    c1x = cx + rx * kappa; c1y = y;
                    c2x = x + w; c2y = cy - ry * kappa;
                    ex = x + w; ey = cy;
                    break;
                case 2:
                    sx = x + w; sy = cy;
                    c1x = x + w; c1y = cy + ry * kappa;
                    c2x = cx + rx * kappa; c2y = y + h;
                    ex = cx; ey = y + h;
                    break;
                case 3:
                    sx = cx; sy = y + h;
                    c1x = cx - rx * kappa; c1y = y + h;
                    c2x = x; c2y = cy + ry * kappa;
                    ex = x; ey = cy;
                    break;
                case 4:
                    sx = x; sy = cy;
                    c1x = x; c1y = cy - ry * kappa;
                    c2x = cx - rx * kappa; c2y = y;
                    ex = cx; ey = y;
                    break;
                default:
                    return SEG_CLOSE;
            }
            emitPoint(c1x, c1y, f, d, 0);
            emitPoint(c2x, c2y, f, d, 2);
            emitPoint(ex, ey, f, d, 4);
            return SEG_CUBICTO;
        }

        private void emitPoint(double px, double py, float[] f, double[] d) {
            emitPoint(px, py, f, d, 0);
        }

        private void emitPoint(double px, double py, float[] f, double[] d, int offset) {
            if (at != null) {
                double[] p = {px, py};
                at.transform(p, 0, p, 0, 1);
                px = p[0];
                py = p[1];
            }
            if (f != null) {
                f[offset] = (float) px;
                f[offset + 1] = (float) py;
            } else {
                d[offset] = px;
                d[offset + 1] = py;
            }
        }
    }
}
