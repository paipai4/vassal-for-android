package java.awt.geom;

import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Region;
import java.awt.Rectangle;
import java.awt.Shape;

public abstract class Path2D implements Shape, Cloneable {
    public static final int WIND_EVEN_ODD = PathIterator.WIND_EVEN_ODD;
    public static final int WIND_NON_ZERO = PathIterator.WIND_NON_ZERO;

    public static class Float extends Path2D {
        public Float() {
            super(WIND_NON_ZERO);
        }

        public Float(int rule) {
            super(rule);
        }

        public Float(int rule, int initialCapacity) {
            super(rule);
        }

        public Float(Shape s) {
            super(WIND_NON_ZERO);
            append(s, false);
        }

        public Float(Shape s, AffineTransform at) {
            super(WIND_NON_ZERO);
            if (s instanceof Path2D) {
                Path2D p2 = (Path2D) s;
                for (float[] seg : p2.segs.segs) {
                    float[] copy = seg.clone();
                    if (at != null) {
                        transformCoords(copy, at);
                    }
                    segs.segs.add(copy);
                    appendSegToAndroid(copy);
                }
                updateBoundsFromSegs();
            } else {
                PathIterator pi = s.getPathIterator(at);
                append(pi, false);
            }
        }

        public void moveTo(float x, float y) { super.moveTo(x, y); }
        public void lineTo(float x, float y) { super.lineTo(x, y); }
        public void quadTo(float x1, float y1, float x2, float y2) { super.quadTo(x1, y1, x2, y2); }
        public void curveTo(float x1, float y1, float x2, float y2, float x3, float y3) { super.curveTo(x1, y1, x2, y2, x3, y3); }
        public void closePath() { super.closePath(); }
    }

    public static class Double extends Path2D {
        public Double() {
            super(WIND_NON_ZERO);
        }

        public Double(int rule) {
            super(rule);
        }

        public Double(Shape s) {
            super(WIND_NON_ZERO);
            append(s, false);
        }

        public Double(Shape s, AffineTransform at) {
            super(WIND_NON_ZERO);
            PathIterator pi = s.getPathIterator(at);
            append(pi, false);
        }

        public void moveTo(double x, double y) { super.moveTo(x, y); }
        public void lineTo(double x, double y) { super.lineTo(x, y); }
        public void quadTo(double x1, double y1, double x2, double y2) { super.quadTo(x1, y1, x2, y2); }
        public void curveTo(double x1, double y1, double x2, double y2, double x3, double y3) { super.curveTo(x1, y1, x2, y2, x3, y3); }
        public void closePath() { super.closePath(); }
    }

    final ShapePath.PathSegments segs;
    final Path androidPath = new Path();
    double minX = java.lang.Double.POSITIVE_INFINITY;
    double minY = java.lang.Double.POSITIVE_INFINITY;
    double maxX = java.lang.Double.NEGATIVE_INFINITY;
    double maxY = java.lang.Double.NEGATIVE_INFINITY;
    float curX;
    float curY;
    boolean hasCur;

    Path2D(int rule) {
        segs = new ShapePath.PathSegments(rule);
    }

    public final int getWindingRule() {
        return segs.windingRule;
    }

    public final void setWindingRule(int rule) {
        // winding rule is fixed for storage; ignore changes that differ
    }

    public void moveTo(float x, float y) {
        segs.add(PathIterator.SEG_MOVETO, x, y);
        androidPath.moveTo(x, y);
        addBounds(x, y);
        curX = x;
        curY = y;
        hasCur = true;
    }

    public void moveTo(double x, double y) {
        moveTo((float) x, (float) y);
    }

    public void lineTo(float x, float y) {
        segs.add(PathIterator.SEG_LINETO, x, y);
        androidPath.lineTo(x, y);
        addBounds(x, y);
        curX = x;
        curY = y;
        hasCur = true;
    }

    public void lineTo(double x, double y) {
        lineTo((float) x, (float) y);
    }

    public void quadTo(float x1, float y1, float x2, float y2) {
        segs.add(PathIterator.SEG_QUADTO, x1, y1, x2, y2);
        androidPath.quadTo(x1, y1, x2, y2);
        addBounds(x1, y1);
        addBounds(x2, y2);
        curX = x2;
        curY = y2;
        hasCur = true;
    }

    public void quadTo(double x1, double y1, double x2, double y2) {
        quadTo((float) x1, (float) y1, (float) x2, (float) y2);
    }

    public void curveTo(float x1, float y1, float x2, float y2, float x3, float y3) {
        segs.add(PathIterator.SEG_CUBICTO, x1, y1, x2, y2, x3, y3);
        androidPath.cubicTo(x1, y1, x2, y2, x3, y3);
        addBounds(x1, y1);
        addBounds(x2, y2);
        addBounds(x3, y3);
        curX = x3;
        curY = y3;
        hasCur = true;
    }

    public void curveTo(double x1, double y1, double x2, double y2, double x3, double y3) {
        curveTo((float) x1, (float) y1, (float) x2, (float) y2, (float) x3, (float) y3);
    }

    public void closePath() {
        segs.add(PathIterator.SEG_CLOSE);
        androidPath.close();
    }

    public final void append(Shape s, boolean connect) {
        append(s.getPathIterator(null), connect);
    }

    public final void append(PathIterator pi, boolean connect) {
        float[] coords = new float[6];
        while (!pi.isDone()) {
            int type = pi.currentSegment(coords);
            switch (type) {
                case PathIterator.SEG_MOVETO:
                    if (connect && hasCur && (curX != coords[0] || curY != coords[1])) {
                        lineTo(coords[0], coords[1]);
                    } else {
                        moveTo(coords[0], coords[1]);
                    }
                    break;
                case PathIterator.SEG_LINETO:
                    lineTo(coords[0], coords[1]);
                    break;
                case PathIterator.SEG_QUADTO:
                    quadTo(coords[0], coords[1], coords[2], coords[3]);
                    break;
                case PathIterator.SEG_CUBICTO:
                    curveTo(coords[0], coords[1], coords[2], coords[3], coords[4], coords[5]);
                    break;
                case PathIterator.SEG_CLOSE:
                    closePath();
                    break;
            }
            pi.next();
        }
    }

    public final void reset() {
        segs.segs.clear();
        androidPath.reset();
        minX = minY = java.lang.Double.POSITIVE_INFINITY;
        maxX = maxY = java.lang.Double.NEGATIVE_INFINITY;
        hasCur = false;
    }

    public final void transform(AffineTransform at) {
        if (at == null || at.isIdentity()) {
            return;
        }
        java.util.List<float[]> old = new java.util.ArrayList<>(segs.segs);
        segs.segs.clear();
        androidPath.reset();
        minX = minY = java.lang.Double.POSITIVE_INFINITY;
        maxX = maxY = java.lang.Double.NEGATIVE_INFINITY;
        hasCur = false;
        for (float[] s : old) {
            float[] copy = s.clone();
            if ((int) copy[0] != PathIterator.SEG_CLOSE) {
                transformCoords(copy, at);
            }
            segs.segs.add(copy);
            appendSegToAndroid(copy);
        }
    }

    public Path getAndroidPath() {
        return androidPath;
    }

    public java.util.List<float[]> getSegments() {
        return segs.segs;
    }

    void transformCoords(float[] s, AffineTransform at) {
        int type = (int) s[0];
        int n = s.length - 1;
        if (type == PathIterator.SEG_CLOSE) {
            return;
        }
        double[] pts = new double[n];
        for (int i = 0; i < n; i++) {
            pts[i] = s[i + 1];
        }
        at.transform(pts, 0, pts, 0, n / 2);
        for (int i = 0; i < n; i++) {
            s[i + 1] = (float) pts[i];
        }
    }

    protected void appendSegToAndroid(float[] s) {
        int type = (int) s[0];
        switch (type) {
            case PathIterator.SEG_MOVETO:
                androidPath.moveTo(s[1], s[2]);
                curX = s[1]; curY = s[2]; hasCur = true;
                break;
            case PathIterator.SEG_LINETO:
                androidPath.lineTo(s[1], s[2]);
                curX = s[1]; curY = s[2];
                break;
            case PathIterator.SEG_QUADTO:
                androidPath.quadTo(s[1], s[2], s[3], s[4]);
                curX = s[3]; curY = s[4];
                break;
            case PathIterator.SEG_CUBICTO:
                androidPath.cubicTo(s[1], s[2], s[3], s[4], s[5], s[6]);
                curX = s[5]; curY = s[6];
                break;
            case PathIterator.SEG_CLOSE:
                androidPath.close();
                break;
        }
        if (type != PathIterator.SEG_CLOSE) {
            for (int i = 1; i + 1 < s.length; i += 2) {
                addBounds(s[i], s[i + 1]);
            }
        }
    }

    protected void updateBoundsFromSegs() {
        minX = minY = java.lang.Double.POSITIVE_INFINITY;
        maxX = maxY = java.lang.Double.NEGATIVE_INFINITY;
        for (float[] s : segs.segs) {
            if ((int) s[0] == PathIterator.SEG_CLOSE) {
                continue;
            }
            for (int i = 1; i + 1 < s.length; i += 2) {
                addBounds(s[i], s[i + 1]);
            }
        }
    }

    private void addBounds(double x, double y) {
        if (x < minX) minX = x;
        if (y < minY) minY = y;
        if (x > maxX) maxX = x;
        if (y > maxY) maxY = y;
    }

    public final Point2D getCurrentPoint() {
        return hasCur ? new Point2D.Float(curX, curY) : null;
    }

    public final Point2D getPoint(int coordindex) {
        return new Point2D.Float(0, 0);
    }

    public final void transformCoords(double[] src, int srcOff, double[] dst, int dstOff, int numPts, AffineTransform at) {
        at.transform(src, srcOff, dst, dstOff, numPts);
    }

    public Rectangle getBounds() {
        if (minX > maxX) {
            return new Rectangle();
        }
        int x = (int) Math.floor(minX);
        int y = (int) Math.floor(minY);
        int x2 = (int) Math.ceil(maxX);
        int y2 = (int) Math.ceil(maxY);
        return new Rectangle(x, y, x2 - x, y2 - y);
    }

    public Rectangle2D getBounds2D() {
        if (minX > maxX) {
            return new Rectangle2D.Double();
        }
        return new Rectangle2D.Double(minX, minY, maxX - minX, maxY - minY);
    }

    private Region toRegion() {
        RectF b = new RectF();
        androidPath.computeBounds(b, true);
        int l = (int) Math.floor(b.left) - 2;
        int t = (int) Math.floor(b.top) - 2;
        int r = (int) Math.ceil(b.right) + 2;
        int bo = (int) Math.ceil(b.bottom) + 2;
        if (r <= l) r = l + 1;
        if (bo <= t) bo = t + 1;
        Region clip = new Region(l, t, r, bo);
        Region reg = new Region();
        reg.setPath(androidPath, clip);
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
        Area a = new Area(this);
        return a.intersects(new Rectangle2D.Double(x, y, w, h));
    }

    public boolean intersects(Rectangle2D r) {
        return intersects(r.getX(), r.getY(), r.getWidth(), r.getHeight());
    }

    public boolean contains(double x, double y, double w, double h) {
        if (w <= 0 || h <= 0) {
            return false;
        }
        return new Area(this).contains(new Rectangle2D.Double(x, y, w, h));
    }

    public boolean contains(Rectangle2D r) {
        return contains(r.getX(), r.getY(), r.getWidth(), r.getHeight());
    }

    public PathIterator getPathIterator(AffineTransform at) {
        return new PathIterator() {
            private int idx;
            private final float[] coords = new float[6];

            public int getWindingRule() {
                return segs.windingRule;
            }

            public boolean isDone() {
                return idx >= segs.segs.size();
            }

            public void next() {
                idx++;
            }

            public int currentSegment(float[] out) {
                fill(out, null);
                return (int) segs.segs.get(idx)[0];
            }

            public int currentSegment(double[] out) {
                fill(null, out);
                return (int) segs.segs.get(idx)[0];
            }

            private void fill(float[] fout, double[] dout) {
                float[] s = segs.segs.get(idx);
                int type = (int) s[0];
                int n = s.length - 1;
                if (type == PathIterator.SEG_CLOSE) {
                    return;
                }
                if (at == null || at.isIdentity()) {
                    if (fout != null) {
                        System.arraycopy(s, 1, fout, 0, n);
                    } else {
                        for (int i = 0; i < n; i++) {
                            dout[i] = s[i + 1];
                        }
                    }
                } else {
                    double[] pts = new double[n];
                    for (int i = 0; i < n; i++) {
                        pts[i] = s[i + 1];
                    }
                    at.transform(pts, 0, pts, 0, n / 2);
                    if (fout != null) {
                        for (int i = 0; i < n; i++) {
                            fout[i] = (float) pts[i];
                        }
                    } else {
                        System.arraycopy(pts, 0, dout, 0, n);
                    }
                }
            }
        };
    }

    public PathIterator getPathIterator(AffineTransform at, double flatness) {
        return getPathIterator(at);
    }

    public Object clone() {
        Path2D c = (this instanceof Path2D.Float) ? new Path2D.Float(segs.windingRule) : new Path2D.Double(segs.windingRule);
        for (float[] s : segs.segs) {
            c.segs.segs.add(s.clone());
            c.appendSegToAndroid(s);
        }
        c.updateBoundsFromSegs();
        return c;
    }
}
