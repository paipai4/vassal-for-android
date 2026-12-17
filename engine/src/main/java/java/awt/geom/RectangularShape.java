package java.awt.geom;

import java.awt.Rectangle;
import java.awt.Shape;

public abstract class RectangularShape implements Shape, Cloneable {
    protected RectangularShape() {
    }

    public abstract double getX();

    public abstract double getY();

    public abstract double getWidth();

    public abstract double getHeight();

    public abstract boolean isEmpty();

    public abstract void setFrame(double x, double y, double w, double h);

    public double getMinX() {
        return getX();
    }

    public double getMinY() {
        return getY();
    }

    public double getMaxX() {
        return getX() + getWidth();
    }

    public double getMaxY() {
        return getY() + getHeight();
    }

    public double getCenterX() {
        return getX() + getWidth() / 2.0;
    }

    public double getCenterY() {
        return getY() + getHeight() / 2.0;
    }

    public Rectangle2D getFrame() {
        return new Rectangle2D.Double(getX(), getY(), getWidth(), getHeight());
    }

    public void setFrame(Point2D loc, Dimension2D size) {
        setFrame(loc.getX(), loc.getY(), size.getWidth(), size.getHeight());
    }

    public void setFrame(Rectangle2D r) {
        setFrame(r.getX(), r.getY(), r.getWidth(), r.getHeight());
    }

    public void setFrameFromDiagonal(double x1, double y1, double x2, double y2) {
        if (x2 < x1) {
            double t = x1;
            x1 = x2;
            x2 = t;
        }
        if (y2 < y1) {
            double t = y1;
            y1 = y2;
            y2 = t;
        }
        setFrame(x1, y1, x2 - x1, y2 - y1);
    }

    public void setFrameFromDiagonal(Point2D p1, Point2D p2) {
        setFrameFromDiagonal(p1.getX(), p1.getY(), p2.getX(), p2.getY());
    }

    public void setFrameFromCenter(double centerX, double centerY, double cornerX, double cornerY) {
        double w = Math.abs(cornerX - centerX) * 2.0;
        double h = Math.abs(cornerY - centerY) * 2.0;
        setFrame(centerX - w / 2.0, centerY - h / 2.0, w, h);
    }

    public void setFrameFromCenter(Point2D center, Point2D corner) {
        setFrameFromCenter(center.getX(), center.getY(), corner.getX(), corner.getY());
    }

    public boolean contains(Point2D p) {
        return contains(p.getX(), p.getY());
    }

    public boolean intersects(double x, double y, double w, double h) {
        if (isEmpty() || w <= 0 || h <= 0 || Double.isNaN(x) || Double.isNaN(y) || Double.isNaN(w) || Double.isNaN(h)) {
            return false;
        }
        return (x + w > getX() && y + h > getY() && x < getX() + getWidth() && y < getY() + getHeight());
    }

    public boolean intersects(Rectangle2D r) {
        return intersects(r.getX(), r.getY(), r.getWidth(), r.getHeight());
    }

    public boolean contains(double x, double y, double w, double h) {
        if (isEmpty() || w <= 0 || h <= 0) {
            return false;
        }
        double x1 = getX();
        double y1 = getY();
        double x2 = x1 + getWidth();
        double y2 = y1 + getHeight();
        return x >= x1 && y >= y1 && x + w <= x2 && y + h <= y2;
    }

    public boolean contains(Rectangle2D r) {
        return contains(r.getX(), r.getY(), r.getWidth(), r.getHeight());
    }

    public Rectangle getBounds() {
        double x = getX();
        double y = getY();
        double x2 = x + getWidth();
        double y2 = y + getHeight();
        int ix1 = (int) Math.floor(x);
        int iy1 = (int) Math.floor(y);
        int ix2 = (int) Math.ceil(x2);
        int iy2 = (int) Math.ceil(y2);
        return new Rectangle(ix1, iy1, Math.max(0, ix2 - ix1), Math.max(0, iy2 - iy1));
    }

    public PathIterator getPathIterator(AffineTransform at) {
        return new RectIterator(this, at);
    }

    public PathIterator getPathIterator(AffineTransform at, double flatness) {
        return getPathIterator(at);
    }

    public Object clone() {
        try {
            return super.clone();
        } catch (CloneNotSupportedException e) {
            throw new InternalError(e);
        }
    }

    static final class RectIterator implements PathIterator {
        private final double x;
        private final double y;
        private final double w;
        private final double h;
        private final AffineTransform at;
        private int index;

        RectIterator(RectangularShape r, AffineTransform at) {
            this.x = r.getX();
            this.y = r.getY();
            this.w = r.getWidth();
            this.h = r.getHeight();
            this.at = at;
        }

        public int getWindingRule() {
            return WIND_NON_ZERO;
        }

        public boolean isDone() {
            return index > 4;
        }

        public void next() {
            if (index < 4) {
                index++;
            } else {
                index = 5;
            }
        }

        public int currentSegment(float[] coords) {
            return fill(coords, null);
        }

        public int currentSegment(double[] coords) {
            return fill(null, coords);
        }

        private int fill(float[] fcoords, double[] dcoords) {
            if (index > 4) {
                return SEG_CLOSE;
            }
            double px;
            double py;
            switch (index) {
                case 0:
                    px = x;
                    py = y;
                    break;
                case 1:
                    px = x + w;
                    py = y;
                    break;
                case 2:
                    px = x + w;
                    py = y + h;
                    break;
                case 3:
                    px = x;
                    py = y + h;
                    break;
                default:
                    return SEG_CLOSE;
            }
            if (at != null) {
                double[] pt = {px, py};
                at.transform(pt, 0, pt, 0, 1);
                px = pt[0];
                py = pt[1];
            }
            if (fcoords != null) {
                fcoords[0] = (float) px;
                fcoords[1] = (float) py;
            } else {
                dcoords[0] = px;
                dcoords[1] = py;
            }
            return index == 0 ? SEG_MOVETO : SEG_LINETO;
        }
    }
}
