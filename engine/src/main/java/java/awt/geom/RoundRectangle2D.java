package java.awt.geom;

public abstract class RoundRectangle2D extends RectangularShape {
    public static class Float extends RoundRectangle2D {
        public float x, y, width, height, arcwidth, archeight;

        public Float() {
        }

        public Float(float x, float y, float w, float h, float arcw, float arch) {
            setRoundRect(x, y, w, h, arcw, arch);
        }

        public double getX() { return x; }
        public double getY() { return y; }
        public double getWidth() { return width; }
        public double getHeight() { return height; }
        public double getArcWidth() { return arcwidth; }
        public double getArcHeight() { return archeight; }
        public boolean isEmpty() { return width <= 0 || height <= 0; }
        public void setRoundRect(float x, float y, float w, float h, float arcw, float arch) {
            this.x = x; this.y = y; this.width = w; this.height = h;
            this.arcwidth = arcw; this.archeight = arch;
        }
        public void setRoundRect(double x, double y, double w, double h, double arcw, double arch) {
            setRoundRect((float) x, (float) y, (float) w, (float) h, (float) arcw, (float) arch);
        }
        public void setFrame(double x, double y, double w, double h) {
            setRoundRect(x, y, w, h, getArcWidth(), getArcHeight());
        }
        public Rectangle2D getBounds2D() {
            return new Rectangle2D.Float(x, y, width, height);
        }
        public String toString() { return "RoundRectangle2D.Float[" + x + "," + y + "," + width + "," + height + "]"; }
    }

    public static class Double extends RoundRectangle2D {
        public double x, y, width, height, arcwidth, archeight;

        public Double() {
        }

        public Double(double x, double y, double w, double h, double arcw, double arch) {
            setRoundRect(x, y, w, h, arcw, arch);
        }

        public double getX() { return x; }
        public double getY() { return y; }
        public double getWidth() { return width; }
        public double getHeight() { return height; }
        public double getArcWidth() { return arcwidth; }
        public double getArcHeight() { return archeight; }
        public boolean isEmpty() { return width <= 0 || height <= 0; }
        public void setRoundRect(double x, double y, double w, double h, double arcw, double arch) {
            this.x = x; this.y = y; this.width = w; this.height = h;
            this.arcwidth = arcw; this.archeight = arch;
        }
        public void setFrame(double x, double y, double w, double h) {
            setRoundRect(x, y, w, h, getArcWidth(), getArcHeight());
        }
        public Rectangle2D getBounds2D() {
            return new Rectangle2D.Double(x, y, width, height);
        }
        public String toString() { return "RoundRectangle2D.Double[" + x + "," + y + "," + width + "," + height + "]"; }
    }

    protected RoundRectangle2D() {
    }

    public abstract double getArcWidth();

    public abstract double getArcHeight();

    public abstract void setRoundRect(double x, double y, double w, double h, double arcWidth, double arcHeight);

    public void setRoundRect(RoundRectangle2D rr) {
        setRoundRect(rr.getX(), rr.getY(), rr.getWidth(), rr.getHeight(), rr.getArcWidth(), rr.getArcHeight());
    }

    public boolean contains(double x, double y) {
        if (x < getX() || y < getY() || x >= getX() + getWidth() || y >= getY() + getHeight()) {
            return false;
        }
        double w = getWidth();
        double h = getHeight();
        double aw = Math.min(getArcWidth(), w);
        double ah = Math.min(getArcHeight(), h);
        if (aw <= 0 || ah <= 0) {
            return true;
        }
        double rw = aw / 2.0;
        double rh = ah / 2.0;
        double cx = getX();
        double cy = getY();
        double dx = 0;
        double dy = 0;
        if (x < cx + rw) {
            dx = cx + rw - x;
        } else if (x > cx + w - rw) {
            dx = x - (cx + w - rw);
        }
        if (y < cy + rh) {
            dy = cy + rh - y;
        } else if (y > cy + h - rh) {
            dy = y - (cy + h - rh);
        }
        if (dx == 0 || dy == 0) {
            return true;
        }
        return (dx * dx) / (rw * rw) + (dy * dy) / (rh * rh) <= 1.0;
    }

    public PathIterator getPathIterator(AffineTransform at) {
        return new RoundRectIterator(this, at);
    }

    static final class RoundRectIterator implements PathIterator {
        private final double x, y, w, h, aw, ah;
        private final AffineTransform at;
        private int index;

        RoundRectIterator(RoundRectangle2D r, AffineTransform at) {
            x = r.getX(); y = r.getY(); w = r.getWidth(); h = r.getHeight();
            aw = Math.min(r.getArcWidth(), w);
            ah = Math.min(r.getArcHeight(), h);
            this.at = at;
        }

        public int getWindingRule() { return WIND_NON_ZERO; }
        public boolean isDone() { return index > 9; }
        public void next() { index++; }

        public int currentSegment(float[] coords) { return fill(coords, null); }
        public int currentSegment(double[] coords) { return fill(null, coords); }

        private int fill(float[] f, double[] d) {
            double rw = aw / 2.0;
            double rh = ah / 2.0;
            double k = 0.5522847498307936;
            double px, py, cx1 = 0, cy1 = 0, cx2 = 0, cy2 = 0;
            int type;
            switch (index) {
                case 0:
                    px = x + rw; py = y; type = SEG_MOVETO;
                    break;
                case 1:
                    px = x + w - rw; py = y; type = SEG_LINETO;
                    break;
                case 2:
                    px = x + w; py = y + rh; type = SEG_CUBICTO;
                    cx1 = x + w - rw + rw * k; cy1 = y;
                    cx2 = x + w; cy2 = y + rh - rh * k;
                    break;
                case 3:
                    px = x + w; py = y + h - rh; type = SEG_LINETO;
                    break;
                case 4:
                    px = x + w - rw; py = y + h; type = SEG_CUBICTO;
                    cx1 = x + w; cy1 = y + h - rh + rh * k;
                    cx2 = x + w - rw + rw * k; cy2 = y + h;
                    break;
                case 5:
                    px = x + rw; py = y + h; type = SEG_LINETO;
                    break;
                case 6:
                    px = x; py = y + h - rh; type = SEG_CUBICTO;
                    cx1 = x + rw - rw * k; cy1 = y + h;
                    cx2 = x; cy2 = y + h - rh + rh * k;
                    break;
                case 7:
                    px = x; py = y + rh; type = SEG_LINETO;
                    break;
                case 8:
                    px = x + rw; py = y; type = SEG_CUBICTO;
                    cx1 = x; cy1 = y + rh - rh * k;
                    cx2 = x + rw - rw * k; cy2 = y;
                    break;
                default:
                    return SEG_CLOSE;
            }
            if (at != null) {
                double[] p = {px, py};
                at.transform(p, 0, p, 0, 1);
                px = p[0]; py = p[1];
                if (type == SEG_CUBICTO) {
                    double[] q = {cx1, cy1};
                    at.transform(q, 0, q, 0, 1);
                    cx1 = q[0]; cy1 = q[1];
                    double[] r = {cx2, cy2};
                    at.transform(r, 0, r, 0, 1);
                    cx2 = r[0]; cy2 = r[1];
                }
            }
            if (f != null) {
                f[0] = (float) (type == SEG_CUBICTO ? cx1 : px);
                f[1] = (float) (type == SEG_CUBICTO ? cy1 : py);
                if (type == SEG_CUBICTO) {
                    f[2] = (float) cx2; f[3] = (float) cy2;
                    f[4] = (float) px; f[5] = (float) py;
                }
            } else {
                d[0] = type == SEG_CUBICTO ? cx1 : px;
                d[1] = type == SEG_CUBICTO ? cy1 : py;
                if (type == SEG_CUBICTO) {
                    d[2] = cx2; d[3] = cy2;
                    d[4] = px; d[5] = py;
                }
            }
            return type;
        }
    }
}
