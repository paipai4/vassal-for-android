package java.awt.geom;

import java.awt.Rectangle;

public abstract class Rectangle2D extends RectangularShape {
    public static final int OUT_LEFT = 1;
    public static final int OUT_TOP = 2;
    public static final int OUT_RIGHT = 4;
    public static final int OUT_BOTTOM = 8;

    public static class Float extends Rectangle2D {
        public float x;
        public float y;
        public float width;
        public float height;

        public Float() {
        }

        public Float(float x, float y, float w, float h) {
            this.x = x;
            this.y = y;
            this.width = w;
            this.height = h;
        }

        public double getX() { return x; }
        public double getY() { return y; }
        public double getWidth() { return width; }
        public double getHeight() { return height; }
        public boolean isEmpty() { return width <= 0 || height <= 0; }
        public void setRect(float x, float y, float w, float h) {
            this.x = x; this.y = y; this.width = w; this.height = h;
        }
        public void setRect(double x, double y, double w, double h) {
            this.x = (float) x; this.y = (float) y; this.width = (float) w; this.height = (float) h;
        }
        public void setRect(Rectangle2D r) { setRect(r.getX(), r.getY(), r.getWidth(), r.getHeight()); }
        public void setFrame(double x, double y, double w, double h) { setRect(x, y, w, h); }
        public int outcode(double x, double y) { return Rectangle2D.outcode(this, x, y); }
        public Rectangle2D createIntersection(Rectangle2D r) { return Rectangle2D.intersect(this, r); }
        public Rectangle2D createUnion(Rectangle2D r) { return Rectangle2D.union(this, r); }
        public String toString() { return "Rectangle2D.Float[" + x + ", " + y + ", " + width + ", " + height + "]"; }
    }

    public static class Double extends Rectangle2D {
        public double x;
        public double y;
        public double width;
        public double height;

        public Double() {
        }

        public Double(double x, double y, double w, double h) {
            this.x = x;
            this.y = y;
            this.width = w;
            this.height = h;
        }

        public double getX() { return x; }
        public double getY() { return y; }
        public double getWidth() { return width; }
        public double getHeight() { return height; }
        public boolean isEmpty() { return width <= 0 || height <= 0; }
        public void setRect(double x, double y, double w, double h) {
            this.x = x; this.y = y; this.width = w; this.height = h;
        }
        public void setRect(Rectangle2D r) { setRect(r.getX(), r.getY(), r.getWidth(), r.getHeight()); }
        public void setFrame(double x, double y, double w, double h) { setRect(x, y, w, h); }
        public int outcode(double x, double y) { return Rectangle2D.outcode(this, x, y); }
        public Rectangle2D createIntersection(Rectangle2D r) { return Rectangle2D.intersect(this, r); }
        public Rectangle2D createUnion(Rectangle2D r) { return Rectangle2D.union(this, r); }
        public String toString() { return "Rectangle2D.Double[" + x + ", " + y + ", " + width + ", " + height + "]"; }
    }

    protected Rectangle2D() {
    }

    public abstract void setRect(double x, double y, double w, double h);

    public abstract int outcode(double x, double y);

    public abstract Rectangle2D createIntersection(Rectangle2D r);

    public abstract Rectangle2D createUnion(Rectangle2D r);

    public void setRect(Rectangle2D r) {
        setRect(r.getX(), r.getY(), r.getWidth(), r.getHeight());
    }

    public void setFrame(double x, double y, double w, double h) {
        setRect(x, y, w, h);
    }

    public Rectangle2D getBounds2D() {
        return (Rectangle2D) clone();
    }

    public boolean contains(double x, double y) {
        double x0 = getX();
        double y0 = getY();
        return x >= x0 && y >= y0 && x < x0 + getWidth() && y < y0 + getHeight();
    }

    public boolean intersects(double x, double y, double w, double h) {
        return intersects(getX(), getY(), getWidth(), getHeight(), x, y, w, h);
    }

    private static boolean intersects(double x1, double y1, double w1, double h1,
                                      double x2, double y2, double w2, double h2) {
        if (w1 <= 0 || h1 <= 0 || w2 <= 0 || h2 <= 0) {
            return false;
        }
        return (x1 + w1 > x2 && y1 + h1 > y2 && x1 < x2 + w2 && y1 < y2 + h2);
    }

    public boolean contains(double x, double y, double w, double h) {
        if (w <= 0 || h <= 0) {
            return false;
        }
        double x0 = getX();
        double y0 = getY();
        double x1 = x0 + getWidth();
        double y1 = y0 + getHeight();
        return x >= x0 && y >= y0 && (x + w) <= x1 && (y + h) <= y1;
    }

    public boolean contains(Rectangle2D r) {
        return contains(r.getX(), r.getY(), r.getWidth(), r.getHeight());
    }

    public boolean contains(Point2D p) {
        return contains(p.getX(), p.getY());
    }

    public boolean intersects(Rectangle2D r) {
        return intersects(r.getX(), r.getY(), r.getWidth(), r.getHeight());
    }

    public void add(double newx, double newy) {
        double x1 = Math.min(getMinX(), newx);
        double x2 = Math.max(getMaxX(), newx);
        double y1 = Math.min(getMinY(), newy);
        double y2 = Math.max(getMaxY(), newy);
        setRect(x1, y1, x2 - x1, y2 - y1);
    }

    public void add(Point2D pt) {
        add(pt.getX(), pt.getY());
    }

    public void add(Rectangle2D r) {
        if (r.isEmpty()) {
            return;
        }
        double x1 = Math.min(getMinX(), r.getMinX());
        double x2 = Math.max(getMaxX(), r.getMaxX());
        double y1 = Math.min(getMinY(), r.getMinY());
        double y2 = Math.max(getMaxY(), r.getMaxY());
        setRect(x1, y1, x2 - x1, y2 - y1);
    }

    public Rectangle2D createIntersection(Rectangle2D r, Rectangle2D dest) {
        dest.setRect(createIntersection(r));
        return dest;
    }

    public Rectangle2D createUnion(Rectangle2D r, Rectangle2D dest) {
        dest.setRect(createUnion(r));
        return dest;
    }

    public static int outcode(RectangularShape r, double x, double y) {
        int out = 0;
        double x0 = r.getX();
        double y0 = r.getY();
        double x1 = x0 + r.getWidth();
        double y1 = y0 + r.getHeight();
        if (r.getWidth() <= 0) {
            out |= OUT_LEFT | OUT_RIGHT;
        } else if (x < x0) {
            out |= OUT_LEFT;
        } else if (x > x1) {
            out |= OUT_RIGHT;
        }
        if (r.getHeight() <= 0) {
            out |= OUT_TOP | OUT_BOTTOM;
        } else if (y < y0) {
            out |= OUT_TOP;
        } else if (y > y1) {
            out |= OUT_BOTTOM;
        }
        return out;
    }

    public static Rectangle2D intersect(Rectangle2D ra, Rectangle2D rb) {
        double x1 = Math.max(ra.getX(), rb.getX());
        double y1 = Math.max(ra.getY(), rb.getY());
        double x2 = Math.min(ra.getX() + ra.getWidth(), rb.getX() + rb.getWidth());
        double y2 = Math.min(ra.getY() + ra.getHeight(), rb.getY() + rb.getHeight());
        if (x2 < x1 || y2 < y1) {
            return new Rectangle2D.Double(x1, y1, 0, 0);
        }
        return new Rectangle2D.Double(x1, y1, x2 - x1, y2 - y1);
    }

    public static Rectangle2D union(Rectangle2D ra, Rectangle2D rb) {
        if (ra.isEmpty()) {
            return new Rectangle2D.Double(rb.getX(), rb.getY(), rb.getWidth(), rb.getHeight());
        }
        if (rb.isEmpty()) {
            return new Rectangle2D.Double(ra.getX(), ra.getY(), ra.getWidth(), ra.getHeight());
        }
        double x1 = Math.min(ra.getX(), rb.getX());
        double y1 = Math.min(ra.getY(), rb.getY());
        double x2 = Math.max(ra.getX() + ra.getWidth(), rb.getX() + rb.getWidth());
        double y2 = Math.max(ra.getY() + ra.getHeight(), rb.getY() + rb.getHeight());
        return new Rectangle2D.Double(x1, y1, x2 - x1, y2 - y1);
    }

    public int outcode(double x, double y, Rectangle2D r) {
        return outcode(r, x, y);
    }

    public boolean equals(Object obj) {
        if (obj instanceof Rectangle2D) {
            Rectangle2D r = (Rectangle2D) obj;
            return getX() == r.getX() && getY() == r.getY()
                && getWidth() == r.getWidth() && getHeight() == r.getHeight();
        }
        return false;
    }

    public int hashCode() {
        long bits = java.lang.Double.doubleToLongBits(getX());
        bits = bits * 31 + java.lang.Double.doubleToLongBits(getY());
        bits = bits * 31 + java.lang.Double.doubleToLongBits(getWidth());
        bits = bits * 31 + java.lang.Double.doubleToLongBits(getHeight());
        return (int) bits ^ (int) (bits >> 32);
    }

    public int getOutcode(double x, double y) {
        return outcode(this, x, y);
    }

    public java.awt.Rectangle getBounds() {
        return super.getBounds();
    }

    public boolean intersectsLine(double x1, double y1, double x2, double y2) {
        int out1, out2;
        if ((out2 = outcode(x2, y2)) == 0) {
            return true;
        }
        while ((out1 = outcode(x1, y1)) != 0) {
            if ((out1 & out2) != 0) {
                return false;
            }
            if ((out1 & (OUT_LEFT | OUT_RIGHT)) != 0) {
                double x = getX();
                if ((out1 & OUT_RIGHT) != 0) {
                    x += getWidth();
                }
                y1 = y1 + (x - x1) * (y2 - y1) / (x2 - x1);
                x1 = x;
            } else {
                double y = getY();
                if ((out1 & OUT_BOTTOM) != 0) {
                    y += getHeight();
                }
                x1 = x1 + (y - y1) * (x2 - x1) / (y2 - y1);
                y1 = y;
            }
        }
        return true;
    }

    public boolean intersectsLine(java.awt.geom.Line2D l) {
        return intersectsLine(l.getX1(), l.getY1(), l.getX2(), l.getY2());
    }
}
