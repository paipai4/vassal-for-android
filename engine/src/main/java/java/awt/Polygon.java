package java.awt;

import java.awt.geom.AffineTransform;
import java.awt.geom.PathIterator;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.Arrays;

public class Polygon implements Shape, java.io.Serializable {
    private static final long serialVersionUID = -6460061437900069969L;
    public int[] xpoints;
    public int[] ypoints;
    public int npoints;
    protected Rectangle bounds;

    public Polygon() {
        this(4);
    }

    public Polygon(int[] xpoints, int[] ypoints, int npoints) {
        this.xpoints = Arrays.copyOf(xpoints, npoints);
        this.ypoints = Arrays.copyOf(ypoints, npoints);
        this.npoints = npoints;
    }

    public Polygon(int n) {
        xpoints = new int[Math.max(n, 2)];
        ypoints = new int[Math.max(n, 2)];
        npoints = 0;
    }

    public void reset() {
        npoints = 0;
        bounds = null;
    }

    public void addPoint(int x, int y) {
        if (npoints >= xpoints.length) {
            int newLength = Math.max(npoints * 2, 16);
            xpoints = Arrays.copyOf(xpoints, newLength);
            ypoints = Arrays.copyOf(ypoints, newLength);
        }
        xpoints[npoints] = x;
        ypoints[npoints] = y;
        npoints++;
        if (bounds != null) {
            updateBounds(x, y);
        }
    }

    public Rectangle getBounds() {
        if (npoints == 0) {
            return new Rectangle();
        }
        if (bounds == null) {
            calculateBounds();
        }
        return new Rectangle(bounds);
    }

    public Rectangle2D getBounds2D() {
        if (npoints == 0) {
            return new Rectangle2D.Double();
        }
        if (bounds == null) {
            calculateBounds();
        }
        return new Rectangle2D.Double(bounds.x, bounds.y, bounds.width, bounds.height);
    }

    private void calculateBounds() {
        bounds = new Rectangle();
        for (int i = 0; i < npoints; i++) {
            updateBounds(xpoints[i], ypoints[i]);
        }
    }

    private void updateBounds(int x, int y) {
        if (bounds.width == 0 && bounds.height == 0 && bounds.x == 0 && bounds.y == 0) {
            bounds.setBounds(x, y, 0, 0);
            return;
        }
        int minX = Math.min(bounds.x, x);
        int minY = Math.min(bounds.y, y);
        int maxX = Math.max(bounds.x + bounds.width, x);
        int maxY = Math.max(bounds.y + bounds.height, y);
        bounds.setBounds(minX, minY, maxX - minX, maxY - minY);
    }

    public boolean contains(Point p) {
        return contains(p.x, p.y);
    }

    public boolean contains(int x, int y) {
        return contains((double) x, (double) y);
    }

    public boolean contains(double x, double y) {
        if (npoints <= 2) {
            return false;
        }
        boolean inside = false;
        for (int i = 0, j = npoints - 1; i < npoints; j = i++) {
            double xi = xpoints[i];
            double yi = ypoints[i];
            double xj = xpoints[j];
            double yj = ypoints[j];
            if (((yi > y) != (yj > y)) && (x < (xj - xi) * (y - yi) / (yj - yi) + xi)) {
                inside = !inside;
            }
        }
        return inside;
    }

    public boolean contains(Point2D p) {
        return contains(p.getX(), p.getY());
    }

    public boolean intersects(double x, double y, double w, double h) {
        if (npoints <= 0 || w <= 0 || h <= 0) {
            return false;
        }
        return getBounds2D().intersects(x, y, w, h);
    }

    public boolean intersects(Rectangle2D r) {
        return intersects(r.getX(), r.getY(), r.getWidth(), r.getHeight());
    }

    public boolean contains(double x, double y, double w, double h) {
        if (npoints <= 0 || w <= 0 || h <= 0) {
            return false;
        }
        return contains(x, y) && contains(x + w, y) && contains(x + w, y + h) && contains(x, y + h);
    }

    public boolean contains(Rectangle2D r) {
        return contains(r.getX(), r.getY(), r.getWidth(), r.getHeight());
    }

    public PathIterator getPathIterator(AffineTransform at) {
        return new PathIterator() {
            private int index;

            public int getWindingRule() { return WIND_EVEN_ODD; }
            public boolean isDone() { return npoints == 0 || index > npoints; }
            public void next() { index++; }

            public int currentSegment(float[] coords) {
                return fill(coords, null);
            }

            public int currentSegment(double[] coords) {
                return fill(null, coords);
            }

            private int fill(float[] f, double[] d) {
                if (index == npoints) {
                    return SEG_CLOSE;
                }
                double px = xpoints[index];
                double py = ypoints[index];
                if (at != null) {
                    double[] p = {px, py};
                    at.transform(p, 0, p, 0, 1);
                    px = p[0]; py = p[1];
                }
                if (f != null) {
                    f[0] = (float) px; f[1] = (float) py;
                } else {
                    d[0] = px; d[1] = py;
                }
                return index == 0 ? SEG_MOVETO : SEG_LINETO;
            }
        };
    }

    public PathIterator getPathIterator(AffineTransform at, double flatness) {
        return getPathIterator(at);
    }

    public void translate(int deltaX, int deltaY) {
        for (int i = 0; i < npoints; i++) {
            xpoints[i] += deltaX;
            ypoints[i] += deltaY;
        }
        if (bounds != null) {
            bounds.translate(deltaX, deltaY);
        }
    }

    public void invalidate() {
        bounds = null;
    }
}
