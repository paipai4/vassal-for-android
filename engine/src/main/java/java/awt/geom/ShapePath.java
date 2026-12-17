package java.awt.geom;

import java.util.ArrayList;
import java.util.List;
import android.graphics.Path;
import java.awt.Shape;

/**
 * Geometry helpers bridging AWT shapes and android.graphics.Path.
 */
public final class ShapePath {
    private ShapePath() {
    }

    /** Build an android Path from a Shape, optionally applying a transform. */
    public static Path toAndroidPath(Shape shape, AffineTransform at) {
        Path path = new Path();
        appendToPath(shape, at, path);
        return path;
    }

    public static void appendToPath(Shape shape, AffineTransform at, Path path) {
        if (shape == null) {
            return;
        }
        if (shape instanceof Area) {
            Path p = new Path(((Area) shape).getAndroidPath());
            if (at != null) {
                p.transform(at.toAndroidMatrix());
            }
            path.addPath(p);
            return;
        }
        final PathIterator it = shape.getPathIterator(at);
        final float[] coords = new float[6];
        while (!it.isDone()) {
            final int type = it.currentSegment(coords);
            switch (type) {
                case PathIterator.SEG_MOVETO:
                    path.moveTo(coords[0], coords[1]);
                    break;
                case PathIterator.SEG_LINETO:
                    path.lineTo(coords[0], coords[1]);
                    break;
                case PathIterator.SEG_QUADTO:
                    path.quadTo(coords[0], coords[1], coords[2], coords[3]);
                    break;
                case PathIterator.SEG_CUBICTO:
                    path.cubicTo(coords[0], coords[1], coords[2], coords[3], coords[4], coords[5]);
                    break;
                case PathIterator.SEG_CLOSE:
                    path.close();
                    break;
            }
            it.next();
        }
    }

    /** A Shape defined by a segment list, used for transformed shapes and Area iteration. */
    public static final class PathSegments {
        public final List<float[]> segs = new ArrayList<>();
        public final int windingRule;

        public PathSegments(int windingRule) {
            this.windingRule = windingRule;
        }

        public void add(int type, float... coords) {
            float[] s = new float[coords.length + 1];
            s[0] = type;
            System.arraycopy(coords, 0, s, 1, coords.length);
            segs.add(s);
        }

        public PathIterator iterator() {
            return new PathIterator() {
                private int idx;

                public int getWindingRule() {
                    return windingRule;
                }

                public boolean isDone() {
                    return idx >= segs.size();
                }

                public void next() {
                    idx++;
                }

                public int currentSegment(float[] coords) {
                    float[] s = segs.get(idx);
                    int n = s.length - 1;
                    for (int i = 0; i < n; i++) {
                        coords[i] = s[i + 1];
                    }
                    return (int) s[0];
                }

                public int currentSegment(double[] coords) {
                    float[] s = segs.get(idx);
                    int n = s.length - 1;
                    for (int i = 0; i < n; i++) {
                        coords[i] = s[i + 1];
                    }
                    return (int) s[0];
                }
            };
        }
    }
}
