package java.awt.image;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Transparency;
import java.awt.color.ColorSpace;
import java.util.Hashtable;
import java.util.Vector;
import VASSAL.android.AndroidGraphics2D;

public class BufferedImage extends java.awt.Image implements WritableRenderedImage, Transparency {
    public static final int TYPE_CUSTOM = 0;
    public static final int TYPE_INT_RGB = 1;
    public static final int TYPE_INT_ARGB = 2;
    public static final int TYPE_INT_ARGB_PRE = 3;
    public static final int TYPE_INT_BGR = 4;
    public static final int TYPE_3BYTE_BGR = 5;
    public static final int TYPE_4BYTE_ABGR = 6;
    public static final int TYPE_4BYTE_ABGR_PRE = 7;
    public static final int TYPE_USHORT_565_RGB = 8;
    public static final int TYPE_USHORT_555_RGB = 9;
    public static final int TYPE_BYTE_GRAY = 10;
    public static final int TYPE_USHORT_GRAY = 11;
    public static final int TYPE_BYTE_BINARY = 12;
    public static final int TYPE_BYTE_INDEXED = 13;

    private final Bitmap bitmap;
    private final int type;
    private ColorModel colorModel;

    public BufferedImage(int width, int height, int imageType) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Width (" + width + ") and height (" + height + ") must be > 0");
        }
        this.bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        this.type = imageType;
        if (imageType == TYPE_INT_RGB) {
            this.bitmap.eraseColor(0xFF000000);
            this.colorModel = new DirectColorModel(24, 0x00FF0000, 0x0000FF00, 0x000000FF);
        } else {
            this.bitmap.eraseColor(0);
            this.colorModel = new DirectColorModel(32, 0x00FF0000, 0x0000FF00, 0x000000FF, 0xFF000000);
        }
    }

    public BufferedImage(int width, int height, int imageType, IndexColorModel cm) {
        this(width, height, imageType);
        if (cm != null) {
            this.colorModel = cm;
        }
    }

    public BufferedImage(ColorModel cm, WritableRaster raster, boolean isRasterPremultiplied, Hashtable<?, ?> properties) {
        this(raster == null ? 1 : raster.getWidth(), raster == null ? 1 : raster.getHeight(), TYPE_INT_ARGB);
        if (cm != null) {
            this.colorModel = cm;
        }
        if (raster != null) {
            int[] pixels = raster.getPixels(0, 0, bitmap.getWidth(), bitmap.getHeight(), (int[]) null);
            bitmap.setPixels(pixels, 0, bitmap.getWidth(), 0, 0, bitmap.getWidth(), bitmap.getHeight());
        }
    }

    /** Wraps an existing Android bitmap. */
    public BufferedImage(Bitmap bmp, int imageType) {
        this.bitmap = bmp;
        this.type = imageType;
        this.colorModel = new DirectColorModel(32, 0x00FF0000, 0x0000FF00, 0x000000FF, 0xFF000000);
    }

    public static BufferedImage wrap(Bitmap bmp) {
        return new BufferedImage(bmp, TYPE_INT_ARGB);
    }

    @Override
    public Bitmap getBitmap() {
        return bitmap;
    }

    public int getType() {
        return type;
    }

    public int getWidth() {
        return bitmap.getWidth();
    }

    public int getHeight() {
        return bitmap.getHeight();
    }

    @Override
    public int getWidth(ImageObserver observer) {
        return bitmap.getWidth();
    }

    @Override
    public int getHeight(ImageObserver observer) {
        return bitmap.getHeight();
    }

    @Override
    public Graphics2D createGraphics() {
        return new AndroidGraphics2D(new Canvas(bitmap));
    }

    @Override
    public Graphics getGraphics() {
        return createGraphics();
    }

    @Override
    public ImageProducer getSource() {
        return null;
    }

    public ColorModel getColorModel() {
        return colorModel;
    }

    public WritableRaster getRaster() {
        return new WritableRaster(bitmap, 0, 0);
    }

    public WritableRaster getAlphaRaster() {
        return null;
    }

    public SampleModel getSampleModel() {
        return new SampleModel(bitmap.getWidth(), bitmap.getHeight());
    }

    public WritableRaster copyData(WritableRaster raster) {
        return getRaster();
    }

    public Raster getData() {
        return getRaster();
    }

    public Raster getData(Rectangle rect) {
        return new WritableRaster(bitmap, rect.x, rect.y);
    }

    public void setData(Raster r) {
        int w = Math.min(getWidth(), r.getWidth());
        int h = Math.min(getHeight(), r.getHeight());
        int[] pixels = r.getPixels(0, 0, w, h, (int[]) null);
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h);
    }

    public int getMinX() { return 0; }
    public int getMinY() { return 0; }
    public int getTileWidth() { return getWidth(); }
    public int getTileHeight() { return getHeight(); }
    public int getTileGridXOffset() { return 0; }
    public int getTileGridYOffset() { return 0; }
    public int getMinTileX() { return 0; }
    public int getMinTileY() { return 0; }
    public int getNumXTiles() { return 1; }
    public int getNumYTiles() { return 1; }
    public int getMaxTileX() { return 0; }
    public int getMaxTileY() { return 0; }
    public Raster getTile(int tileX, int tileY) { return getRaster(); }
    public Vector<RenderedImage> getSources() { return new Vector<>(); }
    public Object getProperty(String name) { return null; }
    public String[] getPropertyNames() { return null; }

    public void addTileObserver(TileObserver to) {
    }

    public void removeTileObserver(TileObserver to) {
    }

    public WritableRaster getWritableTile(int tileX, int tileY) {
        return getRaster();
    }

    public void releaseWritableTile(int tileX, int tileY) {
    }

    public boolean isTileWritable(int tileX, int tileY) {
        return true;
    }

    public Point[] getWritableTileIndices() {
        return new Point[]{new Point(0, 0)};
    }

    public boolean hasTileWriters() {
        return true;
    }

    public int getTransparency() {
        return type == TYPE_INT_RGB ? Transparency.OPAQUE : Transparency.TRANSLUCENT;
    }

    public int getRGB(int x, int y) {
        if (x < 0 || y < 0 || x >= getWidth() || y >= getHeight()) {
            return 0;
        }
        return bitmap.getPixel(x, y);
    }

    public int[] getRGB(int startX, int startY, int w, int h, int[] rgbArray, int offset, int scansize) {
        if (rgbArray == null) {
            rgbArray = new int[offset + h * scansize];
        }
        int[] row = new int[w * h];
        bitmap.getPixels(row, 0, w, startX, startY, w, h);
        for (int y = 0; y < h; y++) {
            System.arraycopy(row, y * w, rgbArray, offset + y * scansize, w);
        }
        return rgbArray;
    }

    public void setRGB(int x, int y, int rgb) {
        if (x < 0 || y < 0 || x >= getWidth() || y >= getHeight()) {
            return;
        }
        bitmap.setPixel(x, y, rgb);
    }

    public void setRGB(int startX, int startY, int w, int h, int[] rgbArray, int offset, int scansize) {
        int[] row = new int[w * h];
        for (int y = 0; y < h; y++) {
            System.arraycopy(rgbArray, offset + y * scansize, row, y * w, w);
        }
        bitmap.setPixels(row, 0, w, startX, startY, w, h);
    }

    public BufferedImage getSubimage(int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) {
            throw new IllegalArgumentException("Width (" + w + ") and height (" + h + ") must be > 0");
        }
        Bitmap sub = Bitmap.createBitmap(bitmap, x, y, w, h);
        return new BufferedImage(sub, type);
    }

    @Override
    public java.awt.Image getScaledInstance(int width, int height, int hints) {
        if (width <= 0 || height <= 0) {
            return this;
        }
        BufferedImage scaled = new BufferedImage(width, height, TYPE_INT_ARGB);
        Canvas c = new Canvas(scaled.bitmap);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        c.drawBitmap(bitmap, new Rect(0, 0, getWidth(), getHeight()), new Rect(0, 0, width, height), p);
        return scaled;
    }

    public Graphics2D getGraphics2D() {
        return createGraphics();
    }

    public void flush() {
    }
}
