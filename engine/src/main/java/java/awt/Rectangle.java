package java.awt;

import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

public class Rectangle extends Rectangle2D implements java.io.Serializable {
    private static final long serialVersionUID = -4345857070255674764L;
    public int x;
    public int y;
    public int width;
    public int height;

    public Rectangle() {
        this(0, 0, 0, 0);
    }

    public Rectangle(Rectangle r) {
        this(r.x, r.y, r.width, r.height);
    }

    public Rectangle(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    public Rectangle(int width, int height) {
        this(0, 0, width, height);
    }

    public Rectangle(Point p, Dimension d) {
        this(p.x, p.y, d.width, d.height);
    }

    public Rectangle(Point p) {
        this(p.x, p.y, 0, 0);
    }

    public Rectangle(Dimension d) {
        this(0, 0, d.width, d.height);
    }

    public double getX() { return x; }
    public double getY() { return y; }
    public double getWidth() { return width; }
    public double getHeight() { return height; }
    public boolean isEmpty() { return width <= 0 || height <= 0; }

    public void setRect(double x, double y, double w, double h) {
        int ix = (int) Math.floor(x);
        int iy = (int) Math.floor(y);
        int ix2 = (int) Math.ceil(x + w);
        int iy2 = (int) Math.ceil(y + h);
        this.x = ix;
        this.y = iy;
        this.width = ix2 - ix;
        this.height = iy2 - iy;
    }

    public void setRect(Rectangle2D r) {
        setRect(r.getX(), r.getY(), r.getWidth(), r.getHeight());
    }

    public void setBounds(int x, int y, int width, int height) {
        reshape(x, y, width, height);
    }

    public void setBounds(Rectangle r) {
        setBounds(r.x, r.y, r.width, r.height);
    }

    public void reshape(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    public Point getLocation() {
        return new Point(x, y);
    }

    public void setLocation(Point p) {
        setLocation(p.x, p.y);
    }

    public void setLocation(int x, int y) {
        move(x, y);
    }

    public void move(int x, int y) {
        this.x = x;
        this.y = y;
    }

    public void translate(int dx, int dy) {
        this.x += dx;
        this.y += dy;
    }

    public Dimension getSize() {
        return new Dimension(width, height);
    }

    public void setSize(Dimension d) {
        setSize(d.width, d.height);
    }

    public void setSize(int width, int height) {
        resize(width, height);
    }

    public void resize(int width, int height) {
        this.width = width;
        this.height = height;
    }

    public boolean contains(Point p) {
        return contains(p.x, p.y);
    }

    public boolean contains(int x, int y) {
        return inside(x, y);
    }

    public boolean contains(double x, double y) {
        return inside((int) Math.floor(x), (int) Math.floor(y));
    }

    public boolean inside(int x, int y) {
        int w = this.width;
        int h = this.height;
        if (w <= 0 || h <= 0) {
            return false;
        }
        return x >= this.x && y >= this.y && x < this.x + w && y < this.y + h;
    }

    public boolean contains(Rectangle r) {
        return contains(r.x, r.y, r.width, r.height);
    }

    public boolean contains(int x, int y, int width, int height) {
        return contains((double) x, (double) y, (double) width, (double) height);
    }

    public boolean contains(double x, double y, double w, double h) {
        if (w <= 0 || h <= 0 || isEmpty()) {
            return false;
        }
        return x >= this.x && y >= this.y && (x + w) <= this.x + this.width && (y + h) <= this.y + this.height;
    }

    public boolean intersects(Rectangle r) {
        return intersects(r.x, r.y, r.width, r.height);
    }

    public boolean intersects(double x, double y, double w, double h) {
        if (w <= 0 || h <= 0 || isEmpty()) {
            return false;
        }
        return x < this.x + this.width && y < this.y + this.height && x + w > this.x && y + h > this.y;
    }

    public Rectangle intersection(Rectangle r) {
        int x1 = Math.max(this.x, r.x);
        int y1 = Math.max(this.y, r.y);
        int x2 = Math.min(this.x + this.width, r.x + r.width);
        int y2 = Math.min(this.y + this.height, r.y + r.height);
        if (x2 < x1 || y2 < y1) {
            return new Rectangle(x1, y1, 0, 0);
        }
        return new Rectangle(x1, y1, x2 - x1, y2 - y1);
    }

    public Rectangle union(Rectangle r) {
        int x1 = Math.min(this.x, r.x);
        int y1 = Math.min(this.y, r.y);
        int x2 = Math.max(this.x + this.width, r.x + r.width);
        int y2 = Math.max(this.y + this.height, r.y + r.height);
        return new Rectangle(x1, y1, x2 - x1, y2 - y1);
    }

    public void add(int newx, int newy) {
        int x1 = Math.min(x, newx);
        int x2 = Math.max(x + width, newx);
        int y1 = Math.min(y, newy);
        int y2 = Math.max(y + height, newy);
        setBounds(x1, y1, x2 - x1, y2 - y1);
    }

    public void add(Point pt) {
        add(pt.x, pt.y);
    }

    public void add(Rectangle r) {
        int x1 = Math.min(x, r.x);
        int x2 = Math.max(x + width, r.x + r.width);
        int y1 = Math.min(y, r.y);
        int y2 = Math.max(y + height, r.y + r.height);
        setBounds(x1, y1, x2 - x1, y2 - y1);
    }

    public void grow(int h, int v) {
        int x1 = x;
        int y1 = y;
        int x2 = x + width;
        int y2 = y + height;
        x1 -= h;
        y1 -= v;
        x2 += h;
        y2 += v;
        setBounds(x1, y1, x2 - x1, y2 - y1);
    }

    public int outcode(double x, double y) {
        return Rectangle2D.outcode(this, x, y);
    }

    public Rectangle2D createIntersection(Rectangle2D r) {
        if (r instanceof Rectangle) {
            return intersection((Rectangle) r);
        }
        return Rectangle2D.intersect(this, r);
    }

    public Rectangle2D createUnion(Rectangle2D r) {
        if (r instanceof Rectangle) {
            return union((Rectangle) r);
        }
        return Rectangle2D.union(this, r);
    }

    public boolean equals(Object obj) {
        if (obj instanceof Rectangle) {
            Rectangle r = (Rectangle) obj;
            return x == r.x && y == r.y && width == r.width && height == r.height;
        }
        return super.equals(obj);
    }

    public int hashCode() {
        return x * 31 + y * 17 + width * 7 + height * 3;
    }

    public String toString() {
        return "java.awt.Rectangle[x=" + x + ",y=" + y + ",width=" + width + ",height=" + height + "]";
    }
}
