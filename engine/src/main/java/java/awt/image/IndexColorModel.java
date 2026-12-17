package java.awt.image;

public class IndexColorModel extends ColorModel {
    private final int mapSize;
    private final byte[] r;
    private final byte[] g;
    private final byte[] b;
    private final byte[] a;

    public IndexColorModel(int bits, int size, byte[] r, byte[] g, byte[] b) {
        super(bits);
        this.mapSize = size;
        this.r = r;
        this.g = g;
        this.b = b;
        this.a = null;
    }

    public IndexColorModel(int bits, int size, byte[] r, byte[] g, byte[] b, byte[] a) {
        super(bits);
        this.mapSize = size;
        this.r = r;
        this.g = g;
        this.b = b;
        this.a = a;
    }

    public IndexColorModel(int bits, int size, byte[] r, byte[] g, byte[] b, int trans) {
        this(bits, size, r, g, b);
    }

    public int getMapSize() {
        return mapSize;
    }

    public int getRed(int pixel) {
        return pixel >= 0 && pixel < mapSize && r != null ? r[pixel] & 0xFF : 0;
    }

    public int getGreen(int pixel) {
        return pixel >= 0 && pixel < mapSize && g != null ? g[pixel] & 0xFF : 0;
    }

    public int getBlue(int pixel) {
        return pixel >= 0 && pixel < mapSize && b != null ? b[pixel] & 0xFF : 0;
    }

    public int getAlpha(int pixel) {
        if (a != null && pixel >= 0 && pixel < mapSize) {
            return a[pixel] & 0xFF;
        }
        return 255;
    }

    public boolean hasAlpha() {
        return a != null;
    }

    public int getNumComponents() {
        return 1;
    }

    public int getNumColorComponents() {
        return 1;
    }
}
