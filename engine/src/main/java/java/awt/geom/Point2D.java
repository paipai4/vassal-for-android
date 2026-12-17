package java.awt.geom;

public abstract class Point2D implements Cloneable {
    public static class Float extends Point2D {
        public float x;
        public float y;
        public Float() { }
        public Float(float x, float y) { this.x = x; this.y = y; }
        public double getX() { return x; }
        public double getY() { return y; }
        public void setLocation(double x, double y) { this.x = (float) x; this.y = (float) y; }
        public void setLocation(float x, float y) { this.x = x; this.y = y; }
        public String toString() { return "Point2D.Float[" + x + ", " + y + "]"; }
    }
    public static class Double extends Point2D {
        public double x;
        public double y;
        public Double() { }
        public Double(double x, double y) { this.x = x; this.y = y; }
        public double getX() { return x; }
        public double getY() { return y; }
        public void setLocation(double x, double y) { this.x = x; this.y = y; }
        public void setLocation(float x, float y) { this.x = x; this.y = y; }
        public String toString() { return "Point2D.Double[" + x + ", " + y + "]"; }
    }
    protected Point2D() { }
    public abstract double getX();
    public abstract double getY();
    public abstract void setLocation(double x, double y);
    public void setLocation(Point2D p) { setLocation(p.getX(), p.getY()); }
    public void setLocation(float x, float y) { setLocation((double) x, (double) y); }
    public static double distanceSq(double x1, double y1, double x2, double y2) {
        x1 -= x2; y1 -= y2; return x1 * x1 + y1 * y1;
    }
    public static double distance(double x1, double y1, double x2, double y2) {
        return Math.sqrt(distanceSq(x1, y1, x2, y2));
    }
    public static double distanceSq(double px, double py, double x1, double y1, double x2, double y2) {
        double a = x1 - x2, b = y1 - y2;
        double c = px - x2, d = py - y2;
        double dot = a * c + b * d;
        double len2 = a * a + b * b;
        double t = len2 == 0 ? 0 : Math.max(0, Math.min(1, dot / len2));
        double qx = x2 + t * a, qy = y2 + t * b;
        return distanceSq(px, py, qx, qy);
    }
    public static double distance(double px, double py, double x1, double y1, double x2, double y2) {
        return Math.sqrt(distanceSq(px, py, x1, y1, x2, y2));
    }
    public double distanceSq(double px, double py) { return distanceSq(getX(), getY(), px, py); }
    public double distanceSq(Point2D pt) { return distanceSq(getX(), getY(), pt.getX(), pt.getY()); }
    public double distance(double px, double py) { return Math.sqrt(distanceSq(px, py)); }
    public double distance(Point2D pt) { return Math.sqrt(distanceSq(pt)); }
    public boolean equals(Object obj) {
        if (obj instanceof Point2D) {
            Point2D p = (Point2D) obj;
            return getX() == p.getX() && getY() == p.getY();
        }
        return false;
    }
    public int hashCode() {
        long bits = java.lang.Double.doubleToLongBits(getX());
        bits ^= java.lang.Double.doubleToLongBits(getY()) * 31;
        return (int) bits ^ (int) (bits >> 32);
    }
    public Object clone() {
        try { return super.clone(); } catch (CloneNotSupportedException e) { throw new InternalError(e); }
    }
}
