package java.awt.geom;

import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Shape;

public class TransformShape implements Shape {
    private final Shape shape;
    private final AffineTransform at;

    public TransformShape(Shape shape, AffineTransform at) {
        this.shape = shape;
        this.at = at;
    }

    public Rectangle getBounds() {
        return getBounds2D().getBounds();
    }

    public Rectangle2D getBounds2D() {
        return ShapePath.toAndroidPath(shape, at) == null ? new Rectangle2D.Double() : boundsOf(shape, at);
    }

    private static Rectangle2D boundsOf(Shape shape, AffineTransform at) {
        PathIterator it = shape.getPathIterator(at);
        double[] coords = new double[6];
        double minX = Double.POSITIVE_INFINITY, minY = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY;
        boolean any = false;
        while (!it.isDone()) {
            int type = it.currentSegment(coords);
            int n = type == PathIterator.SEG_MOVETO || type == PathIterator.SEG_LINETO ? 1
                : type == PathIterator.SEG_QUADTO ? 2 : type == PathIterator.SEG_CUBICTO ? 3 : 0;
            for (int i = 0; i < n; i++) {
                double x = coords[2 * i];
                double y = coords[2 * i + 1];
                if (x < minX) minX = x;
                if (y < minY) minY = y;
                if (x > maxX) maxX = x;
                if (y > maxY) maxY = y;
                any = true;
            }
            it.next();
        }
        if (!any || minX > maxX) {
            return new Rectangle2D.Double();
        }
        return new Rectangle2D.Double(minX, minY, maxX - minX, maxY - minY);
    }

    private Point2D inv(double x, double y) {
        try {
            double[] p = {x, y};
            at.createInverse().transform(p, 0, p, 0, 1);
            return new Point2D.Double(p[0], p[1]);
        } catch (NoninvertibleTransformException e) {
            return new Point2D.Double(Double.NaN, Double.NaN);
        }
    }

    public boolean contains(double x, double y) {
        Point2D p = inv(x, y);
        return shape.contains(p.getX(), p.getY());
    }

    public boolean contains(Point2D p) {
        Point2D q = inv(p.getX(), p.getY());
        return shape.contains(q);
    }

    public boolean intersects(double x, double y, double w, double h) {
        return getBounds2D().intersects(x, y, w, h);
    }

    public boolean intersects(Rectangle2D r) {
        return intersects(r.getX(), r.getY(), r.getWidth(), r.getHeight());
    }

    public boolean contains(double x, double y, double w, double h) {
        Point2D p1 = inv(x, y);
        Point2D p2 = inv(x + w, y);
        Point2D p3 = inv(x, y + h);
        Point2D p4 = inv(x + w, y + h);
        double minX = Math.min(Math.min(p1.getX(), p2.getX()), Math.min(p3.getX(), p4.getX()));
        double minY = Math.min(Math.min(p1.getY(), p2.getY()), Math.min(p3.getY(), p4.getY()));
        double maxX = Math.max(Math.max(p1.getX(), p2.getX()), Math.max(p3.getX(), p4.getX()));
        double maxY = Math.max(Math.max(p1.getY(), p2.getY()), Math.max(p3.getY(), p4.getY()));
        return shape.contains(minX, minY, maxX - minX, maxY - minY);
    }

    public boolean contains(Rectangle2D r) {
        return contains(r.getX(), r.getY(), r.getWidth(), r.getHeight());
    }

    public PathIterator getPathIterator(AffineTransform extra) {
        if (extra == null) {
            return shape.getPathIterator(at);
        }
        AffineTransform combined = new AffineTransform(extra);
        combined.concatenate(at);
        return shape.getPathIterator(combined);
    }

    public PathIterator getPathIterator(AffineTransform extra, double flatness) {
        return getPathIterator(extra);
    }
}
