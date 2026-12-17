package java.awt;

import java.awt.geom.Dimension2D;

public class Dimension extends Dimension2D implements java.io.Serializable {
    private static final long serialVersionUID = 4723952579491349524L;
    public int width;
    public int height;
    public Dimension() { this(0, 0); }
    public Dimension(Dimension d) { this(d.width, d.height); }
    public Dimension(int width, int height) { this.width = width; this.height = height; }
    public double getWidth() { return width; }
    public double getHeight() { return height; }
    public void setSize(double width, double height) {
        this.width = (int) Math.ceil(width);
        this.height = (int) Math.ceil(height);
    }
    public Dimension getSize() { return new Dimension(width, height); }
    public void setSize(Dimension d) { setSize(d.width, d.height); }
    public void setSize(int width, int height) { this.width = width; this.height = height; }
    public boolean equals(Object obj) {
        if (obj instanceof Dimension) { Dimension d = (Dimension) obj; return width == d.width && height == d.height; }
        return false;
    }
    public int hashCode() { return width + height * 37; }
    public String toString() { return "java.awt.Dimension[width=" + width + ",height=" + height + "]"; }
}
