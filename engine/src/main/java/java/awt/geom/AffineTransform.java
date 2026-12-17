package java.awt.geom;

import java.awt.Shape;
import android.graphics.Matrix;

public class AffineTransform implements Cloneable, java.io.Serializable {
    private static final long serialVersionUID = 1330973210523860834L;

    public static final int TYPE_IDENTITY = 0;
    public static final int TYPE_TRANSLATION = 1;
    public static final int TYPE_UNIFORM_SCALE = 2;
    public static final int TYPE_GENERAL_SCALE = 4;
    public static final int TYPE_MASK_SCALE = 6;
    public static final int TYPE_FLIP = 64;
    public static final int TYPE_QUADRANT_ROTATION = 8;
    public static final int TYPE_GENERAL_ROTATION = 16;
    public static final int TYPE_MASK_ROTATION = 24;
    public static final int TYPE_GENERAL_TRANSFORM = 32;

    double m00;
    double m10;
    double m01;
    double m11;
    double m02;
    double m12;

    public AffineTransform() {
        m00 = m11 = 1.0;
    }

    public AffineTransform(AffineTransform Tx) {
        m00 = Tx.m00;
        m10 = Tx.m10;
        m01 = Tx.m01;
        m11 = Tx.m11;
        m02 = Tx.m02;
        m12 = Tx.m12;
    }

    public AffineTransform(float m00, float m10, float m01, float m11, float m02, float m12) {
        this.m00 = m00;
        this.m10 = m10;
        this.m01 = m01;
        this.m11 = m11;
        this.m02 = m02;
        this.m12 = m12;
    }

    public AffineTransform(double m00, double m10, double m01, double m11, double m02, double m12) {
        this.m00 = m00;
        this.m10 = m10;
        this.m01 = m01;
        this.m11 = m11;
        this.m02 = m02;
        this.m12 = m12;
    }

    public AffineTransform(float[] matrix) {
        this(matrix[0], matrix[1], matrix[2], matrix[3], matrix[4], matrix[5]);
    }

    public AffineTransform(double[] matrix) {
        this(matrix[0], matrix[1], matrix[2], matrix[3], matrix[4], matrix[5]);
    }

    public static AffineTransform getTranslateInstance(double tx, double ty) {
        AffineTransform t = new AffineTransform();
        t.setToTranslation(tx, ty);
        return t;
    }

    public static AffineTransform getRotateInstance(double theta) {
        AffineTransform t = new AffineTransform();
        t.setToRotation(theta);
        return t;
    }

    public static AffineTransform getRotateInstance(double theta, double x, double y) {
        AffineTransform t = new AffineTransform();
        t.setToRotation(theta, x, y);
        return t;
    }

    public static AffineTransform getScaleInstance(double sx, double sy) {
        AffineTransform t = new AffineTransform();
        t.setToScale(sx, sy);
        return t;
    }

    public static AffineTransform getShearInstance(double shx, double shy) {
        AffineTransform t = new AffineTransform();
        t.setToShear(shx, shy);
        return t;
    }

    public int getType() {
        if (m00 == 1.0 && m11 == 1.0 && m01 == 0.0 && m10 == 0.0) {
            return (m02 == 0.0 && m12 == 0.0) ? TYPE_IDENTITY : TYPE_TRANSLATION;
        }
        boolean sgn0 = m00 >= 0.0;
        boolean sgn1 = m11 >= 0.0;
        if (sgn0 == sgn1) {
            if (m01 != 0.0 || m10 != 0.0) {
                return TYPE_GENERAL_ROTATION;
            }
            if (m00 == 1.0 && m11 == 1.0) {
                return TYPE_TRANSLATION;
            }
            if (m00 == m11 && Math.abs(m00) != 1.0) {
                return TYPE_UNIFORM_SCALE;
            }
            return TYPE_GENERAL_SCALE;
        }
        if (m01 != 0.0 || m10 != 0.0) {
            return TYPE_GENERAL_TRANSFORM;
        }
        return TYPE_FLIP | (m00 == 1.0 || m11 == 1.0 ? TYPE_TRANSLATION : TYPE_GENERAL_SCALE);
    }

    public double getDeterminant() {
        return m00 * m11 - m01 * m10;
    }

    public void getMatrix(double[] flatmatrix) {
        flatmatrix[0] = m00;
        flatmatrix[1] = m10;
        flatmatrix[2] = m01;
        flatmatrix[3] = m11;
        flatmatrix[4] = m02;
        flatmatrix[5] = m12;
    }

    public double getScaleX() { return m00; }
    public double getScaleY() { return m11; }
    public double getShearX() { return m01; }
    public double getShearY() { return m10; }
    public double getTranslateX() { return m02; }
    public double getTranslateY() { return m12; }

    public boolean isIdentity() {
        return m00 == 1.0 && m11 == 1.0 && m01 == 0.0 && m10 == 0.0 && m02 == 0.0 && m12 == 0.0;
    }

    public void setToIdentity() {
        m00 = m11 = 1.0;
        m01 = m10 = m02 = m12 = 0.0;
    }

    public void setToTranslation(double tx, double ty) {
        m00 = 1.0; m10 = 0.0; m01 = 0.0; m11 = 1.0; m02 = tx; m12 = ty;
    }

    public void setToRotation(double theta) {
        double sin = Math.sin(theta);
        double cos = Math.cos(theta);
        if (sin == 1.0) {
            setToRotation(0.0, 1.0, cos, sin);
        } else if (sin == -1.0) {
            setToRotation(0.0, -1.0, cos, sin);
        } else if (cos == -1.0) {
            setToRotation(-1.0, 0.0, cos, sin);
        } else {
            setToRotation(cos, sin, cos, sin);
        }
    }

    public void setToRotation(double theta, double x, double y) {
        double sin = Math.sin(theta);
        double cos = Math.cos(theta);
        double oneMinusCos = 1.0 - cos;
        m00 = cos;
        m01 = -sin;
        m02 = x * oneMinusCos + y * sin;
        m10 = sin;
        m11 = cos;
        m12 = y * oneMinusCos - x * sin;
    }

    private void setToRotation(double a, double b, double c, double d) {
        m00 = a; m01 = -b; m02 = 0.0; m10 = b; m11 = a; m12 = 0.0;
    }

    public void setToScale(double sx, double sy) {
        m00 = sx; m10 = 0.0; m01 = 0.0; m11 = sy; m02 = 0.0; m12 = 0.0;
    }

    public void setToShear(double shx, double shy) {
        m00 = 1.0; m01 = shx; m10 = shy; m11 = 1.0; m02 = 0.0; m12 = 0.0;
    }

    public void setTransform(AffineTransform Tx) {
        m00 = Tx.m00; m10 = Tx.m10; m01 = Tx.m01; m11 = Tx.m11; m02 = Tx.m02; m12 = Tx.m12;
    }

    public void setTransform(double m00, double m10, double m01, double m11, double m02, double m12) {
        this.m00 = m00; this.m10 = m10; this.m01 = m01; this.m11 = m11; this.m02 = m02; this.m12 = m12;
    }

    public void concatenate(AffineTransform Tx) {
        double a00 = m00 * Tx.m00 + m01 * Tx.m10;
        double a01 = m00 * Tx.m01 + m01 * Tx.m11;
        double a02 = m00 * Tx.m02 + m01 * Tx.m12 + m02;
        double a10 = m10 * Tx.m00 + m11 * Tx.m10;
        double a11 = m10 * Tx.m01 + m11 * Tx.m11;
        double a12 = m10 * Tx.m02 + m11 * Tx.m12 + m12;
        m00 = a00; m01 = a01; m02 = a02; m10 = a10; m11 = a11; m12 = a12;
    }

    public void preConcatenate(AffineTransform Tx) {
        double a00 = Tx.m00 * m00 + Tx.m01 * m10;
        double a01 = Tx.m00 * m01 + Tx.m01 * m11;
        double a02 = Tx.m00 * m02 + Tx.m01 * m12 + Tx.m02;
        double a10 = Tx.m10 * m00 + Tx.m11 * m10;
        double a11 = Tx.m10 * m01 + Tx.m11 * m11;
        double a12 = Tx.m10 * m02 + Tx.m11 * m12 + Tx.m12;
        m00 = a00; m01 = a01; m02 = a02; m10 = a10; m11 = a11; m12 = a12;
    }

    public AffineTransform createInverse() throws NoninvertibleTransformException {
        double det = getDeterminant();
        if (Double.isNaN(det) || Double.isInfinite(det) || det == 0.0) {
            throw new NoninvertibleTransformException("Determinant is " + det);
        }
        AffineTransform inv = new AffineTransform();
        inv.m00 = m11 / det;
        inv.m10 = -m10 / det;
        inv.m01 = -m01 / det;
        inv.m11 = m00 / det;
        inv.m02 = (m01 * m12 - m11 * m02) / det;
        inv.m12 = (m10 * m02 - m00 * m12) / det;
        return inv;
    }

    public void translate(double tx, double ty) {
        if (tx == 0.0 && ty == 0.0) {
            return;
        }
        m02 = tx * m00 + ty * m01 + m02;
        m12 = tx * m10 + ty * m11 + m12;
    }

    public void rotate(double theta) {
        rotate(theta, 0.0, 0.0);
    }

    public void rotate(double theta, double x, double y) {
        double sin = Math.sin(theta);
        double cos = Math.cos(theta);
        double a00 = cos;
        double a01 = -sin;
        double a10 = sin;
        double a11 = cos;
        double a02 = x - x * cos + y * sin;
        double a12 = y - x * sin - y * cos;
        double b00 = m00 * a00 + m01 * a10;
        double b01 = m00 * a01 + m01 * a11;
        double b02 = m00 * a02 + m01 * a12 + m02;
        double b10 = m10 * a00 + m11 * a10;
        double b11 = m10 * a01 + m11 * a11;
        double b12 = m10 * a02 + m11 * a12 + m12;
        m00 = b00; m01 = b01; m02 = b02; m10 = b10; m11 = b11; m12 = b12;
    }

    public void scale(double sx, double sy) {
        m00 *= sx;
        m01 *= sy;
        m10 *= sx;
        m11 *= sy;
    }

    public void shear(double shx, double shy) {
        double a00 = m00 + shx * m01;
        double a01 = m00 * shy + m01;
        double a02 = m00 * 0.0 + m01 * 0.0 + m02;
        double a10 = m10 + shx * m11;
        double a11 = m10 * shy + m11;
        double a12 = m12;
        m00 = a00; m01 = a01; m02 = a02; m10 = a10; m11 = a11; m12 = a12;
    }

    public void transform(Point2D[] ptSrc, int srcOff, Point2D[] ptDst, int dstOff, int numPts) {
        for (int i = 0; i < numPts; i++) {
            Point2D src = ptSrc[srcOff + i];
            double x = src.getX();
            double y = src.getY();
            Point2D dst = (ptDst == ptSrc && dstOff == srcOff) ? src : ptDst[dstOff + i];
            if (ptDst == ptSrc && dstOff == srcOff) {
                dst = src;
            }
            double nx = m00 * x + m01 * y + m02;
            double ny = m10 * x + m11 * y + m12;
            if (dst == null) {
                dst = new Point2D.Double(nx, ny);
                ptDst[dstOff + i] = dst;
            } else {
                dst.setLocation(nx, ny);
            }
        }
    }

    public Point2D transform(Point2D src, Point2D dst) {
        double x = src.getX();
        double y = src.getY();
        double nx = m00 * x + m01 * y + m02;
        double ny = m10 * x + m11 * y + m12;
        if (dst == null) {
            if (src instanceof Point2D.Float) {
                dst = new Point2D.Float();
            } else {
                dst = new Point2D.Double();
            }
        }
        dst.setLocation(nx, ny);
        return dst;
    }

    public void transform(double[] srcPts, int srcOff, double[] dstPts, int dstOff, int numPts) {
        if (srcPts == dstPts && srcOff < dstOff) {
            for (int i = numPts - 1; i >= 0; i--) {
                double x = srcPts[srcOff + 2 * i];
                double y = srcPts[srcOff + 2 * i + 1];
                dstPts[dstOff + 2 * i] = m00 * x + m01 * y + m02;
                dstPts[dstOff + 2 * i + 1] = m10 * x + m11 * y + m12;
            }
        } else {
            for (int i = 0; i < numPts; i++) {
                double x = srcPts[srcOff + 2 * i];
                double y = srcPts[srcOff + 2 * i + 1];
                dstPts[dstOff + 2 * i] = m00 * x + m01 * y + m02;
                dstPts[dstOff + 2 * i + 1] = m10 * x + m11 * y + m12;
            }
        }
    }

    public void transform(float[] srcPts, int srcOff, double[] dstPts, int dstOff, int numPts) {
        for (int i = 0; i < numPts; i++) {
            double x = srcPts[srcOff + 2 * i];
            double y = srcPts[srcOff + 2 * i + 1];
            dstPts[dstOff + 2 * i] = m00 * x + m01 * y + m02;
            dstPts[dstOff + 2 * i + 1] = m10 * x + m11 * y + m12;
        }
    }

    public void transform(double[] srcPts, int srcOff, float[] dstPts, int dstOff, int numPts) {
        for (int i = 0; i < numPts; i++) {
            double x = srcPts[srcOff + 2 * i];
            double y = srcPts[srcOff + 2 * i + 1];
            dstPts[dstOff + 2 * i] = (float) (m00 * x + m01 * y + m02);
            dstPts[dstOff + 2 * i + 1] = (float) (m10 * x + m11 * y + m12);
        }
    }

    public void transform(float[] srcPts, int srcOff, float[] dstPts, int dstOff, int numPts) {
        if (srcPts == dstPts && srcOff < dstOff) {
            for (int i = numPts - 1; i >= 0; i--) {
                float x = srcPts[srcOff + 2 * i];
                float y = srcPts[srcOff + 2 * i + 1];
                dstPts[dstOff + 2 * i] = (float) (m00 * x + m01 * y + m02);
                dstPts[dstOff + 2 * i + 1] = (float) (m10 * x + m11 * y + m12);
            }
        } else {
            for (int i = 0; i < numPts; i++) {
                float x = srcPts[srcOff + 2 * i];
                float y = srcPts[srcOff + 2 * i + 1];
                dstPts[dstOff + 2 * i] = (float) (m00 * x + m01 * y + m02);
                dstPts[dstOff + 2 * i + 1] = (float) (m10 * x + m11 * y + m12);
            }
        }
    }

    public void deltaTransform(double[] srcPts, int srcOff, double[] dstPts, int dstOff, int numPts) {
        for (int i = 0; i < numPts; i++) {
            double x = srcPts[srcOff + 2 * i];
            double y = srcPts[srcOff + 2 * i + 1];
            dstPts[dstOff + 2 * i] = m00 * x + m01 * y;
            dstPts[dstOff + 2 * i + 1] = m10 * x + m11 * y;
        }
    }

    public Point2D deltaTransform(Point2D src, Point2D dst) {
        double x = src.getX();
        double y = src.getY();
        double nx = m00 * x + m01 * y;
        double ny = m10 * x + m11 * y;
        if (dst == null) {
            dst = src instanceof Point2D.Float ? new Point2D.Float() : new Point2D.Double();
        }
        dst.setLocation(nx, ny);
        return dst;
    }

    public Point2D inverseTransform(Point2D src, Point2D dst) throws NoninvertibleTransformException {
        return createInverse().transform(src, dst);
    }

    public Shape createTransformedShape(Shape pSrc) {
        if (pSrc == null) {
            return null;
        }
        return new TransformShape(pSrc, new AffineTransform(this));
    }

    public Matrix toAndroidMatrix() {
        Matrix m = new Matrix();
        m.setValues(new float[]{(float) m00, (float) m01, (float) m02, (float) m10, (float) m11, (float) m12, 0f, 0f, 1f});
        return m;
    }

    public float[] toAndroidValues() {
        // Android Matrix order: scaleX, skewX, translateX, skewY, scaleY, translateY, persp0, persp1, persp2
        return new float[]{(float) m00, (float) m01, (float) m02, (float) m10, (float) m11, (float) m12, 0f, 0f, 1f};
    }

    public Object clone() {
        return new AffineTransform(this);
    }

    public boolean equals(Object obj) {
        if (!(obj instanceof AffineTransform)) {
            return false;
        }
        AffineTransform a = (AffineTransform) obj;
        return m00 == a.m00 && m10 == a.m10 && m01 == a.m01 && m11 == a.m11 && m02 == a.m02 && m12 == a.m12;
    }

    public int hashCode() {
        long bits = 0;
        bits = bits * 31 + Double.doubleToLongBits(m00);
        bits = bits * 31 + Double.doubleToLongBits(m10);
        bits = bits * 31 + Double.doubleToLongBits(m01);
        bits = bits * 31 + Double.doubleToLongBits(m11);
        bits = bits * 31 + Double.doubleToLongBits(m02);
        bits = bits * 31 + Double.doubleToLongBits(m12);
        return (int) (bits ^ (bits >>> 32));
    }

    public String toString() {
        return "AffineTransform[[" + m00 + ", " + m01 + ", " + m02 + "], [" + m10 + ", " + m11 + ", " + m12 + "]]";
    }
}
