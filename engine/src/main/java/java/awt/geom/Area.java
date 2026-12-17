package java.awt.geom;

import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Region;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Shape;

public class Area implements Shape, Cloneable {
    private Path path;

    public Area() {
        path = new Path();
    }

    public Area(Shape s) {
        if (s instanceof Area) {
            path = new Path(((Area) s).path);
        } else {
            path = ShapePath.toAndroidPath(s, null);
        }
    }

    private Area(Path p) {
        path = p;
    }

    public Path getAndroidPath() {
        return path;
    }

    public void add(Area rhs) {
        path.op(rhs.path, Path.Op.UNION);
    }

    public void subtract(Area rhs) {
        path.op(rhs.path, Path.Op.DIFFERENCE);
    }

    public void intersect(Area rhs) {
        path.op(rhs.path, Path.Op.INTERSECT);
    }

    public void exclusiveOr(Area rhs) {
        path.op(rhs.path, Path.Op.XOR);
    }

    public void reset() {
        path.reset();
    }

    public boolean isPolygonal() {
        return true;
    }

    public boolean isRectangular() {
        return false;
    }

    public boolean isSingular() {
        return false;
    }

    public Rectangle2D getBounds2D() {
        RectF b = new RectF();
        path.computeBounds(b, true);
        if (b.left > b.right || b.top > b.bottom) {
            return new Rectangle2D.Double();
        }
        return new Rectangle2D.Double(b.left, b.top, b.width(), b.height());
    }

    public Rectangle getBounds() {
        if (path.isEmpty()) {
            return new Rectangle();
        }
        RectF b = new RectF();
        path.computeBounds(b, true);
        int x = (int) Math.floor(b.left);
        int y = (int) Math.floor(b.top);
        int x2 = (int) Math.ceil(b.right);
        int y2 = (int) Math.ceil(b.bottom);
        return new Rectangle(x, y, x2 - x, y2 - y);
    }

    private Region toRegion() {
        RectF b = new RectF();
        path.computeBounds(b, true);
        int l = (int) Math.floor(b.left) - 2;
        int t = (int) Math.floor(b.top) - 2;
        int r = (int) Math.ceil(b.right) + 2;
        int bo = (int) Math.ceil(b.bottom) + 2;
        if (r <= l) r = l + 1;
        if (bo <= t) bo = t + 1;
        Region clip = new Region(l, t, r, bo);
        Region reg = new Region();
        reg.setPath(path, clip);
        return reg;
    }

    public boolean contains(double x, double y) {
        return toRegion().contains((int) Math.floor(x), (int) Math.floor(y));
    }

    public boolean contains(Point2D p) {
        return contains(p.getX(), p.getY());
    }

    public boolean intersects(double x, double y, double w, double h) {
        if (w <= 0 || h <= 0) {
            return false;
        }
        if (isEmpty()) {
            return false;
        }
        Path rect = new Path();
        rect.addRect((float) x, (float) y, (float) (x + w), (float) (y + h), Path.Direction.CW);
        Path tmp = new Path(path);
        if (!tmp.op(rect, Path.Op.INTERSECT)) {
            return false;
        }
        return !tmp.isEmpty();
    }

    public boolean intersects(Rectangle2D r) {
        return intersects(r.getX(), r.getY(), r.getWidth(), r.getHeight());
    }

    public boolean contains(double x, double y, double w, double h) {
        if (w <= 0 || h <= 0) {
            return false;
        }
        Path rect = new Path();
        rect.addRect((float) x, (float) y, (float) (x + w), (float) (y + h), Path.Direction.CW);
        Path tmp = new Path(rect);
        if (!tmp.op(path, Path.Op.DIFFERENCE)) {
            return false;
        }
        return tmp.isEmpty();
    }

    public boolean contains(Rectangle2D r) {
        return contains(r.getX(), r.getY(), r.getWidth(), r.getHeight());
    }

    public boolean isEmpty() {
        if (path.isEmpty()) {
            return true;
        }
        return toRegion().isEmpty();
    }

    public void transform(AffineTransform at) {
        path.transform(at.toAndroidMatrix());
    }

    public PathIterator getPathIterator(AffineTransform at) {
        // Convert android Path to segments via PathMeasure sampling as a fallback.
        final ShapePath.PathSegments out = new ShapePath.PathSegments(PathIterator.WIND_NON_ZERO);
        final android.graphics.PathMeasure pm = new android.graphics.PathMeasure(path, false);
        final float[] pos = new float[2];
        final Path tmp = at == null ? path : new Path(path);
        if (at != null) {
            tmp.transform(at.toAndroidMatrix());
        }
        final android.graphics.PathMeasure pm2 = new android.graphics.PathMeasure(tmp, false);
        float len = pm2.getLength();
        if (len <= 0f) {
            RectF b = new RectF();
            tmp.computeBounds(b, true);
            if (tmp.isEmpty()) {
                return out.iterator();
            }
        }
        do {
            float plen = pm2.getLength();
            if (plen <= 0f) {
                continue;
            }
            int steps = Math.max(2, (int) Math.ceil(plen / 4.0));
            for (int i = 0; i <= steps; i++) {
                float d = plen * i / steps;
                pm2.getPosTan(d, pos, null);
                out.add(i == 0 ? PathIterator.SEG_MOVETO : PathIterator.SEG_LINETO, pos[0], pos[1]);
            }
            out.add(PathIterator.SEG_CLOSE);
        } while (pm2.nextContour());
        return out.iterator();
    }

    public PathIterator getPathIterator(AffineTransform at, double flatness) {
        return getPathIterator(at);
    }

    public Object clone() {
        return new Area(new Path(path));
    }

    public boolean equals(Object other) {
        if (other instanceof Area) {
            return path.equals(((Area) other).path) || toRegion().equals(((Area) other).toRegion());
        }
        return false;
    }

    public int hashCode() {
        return path.hashCode();
    }
}
