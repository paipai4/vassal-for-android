package java.awt.image;

import android.graphics.Bitmap;

public class WritableRaster extends Raster {
    private final Bitmap bitmap;
    private final int offsetX;
    private final int offsetY;

    public WritableRaster(int w, int h) {
        super(new SampleModel(w, h), new DataBufferInt(w * h), w, h, 0, 0);
        this.bitmap = null;
        this.offsetX = 0;
        this.offsetY = 0;
    }

    public WritableRaster(Bitmap bitmap, int offsetX, int offsetY) {
        super(new SampleModel(bitmap.getWidth() - offsetX, bitmap.getHeight() - offsetY), new DataBufferInt(1), bitmap.getWidth() - offsetX, bitmap.getHeight() - offsetY, offsetX, offsetY);
        this.bitmap = bitmap;
        this.offsetX = offsetX;
        this.offsetY = offsetY;
    }

    public int[] getPixels(int x, int y, int w, int h, int[] iArray) {
        if (iArray == null) {
            iArray = new int[w * h * 4];
        }
        if (bitmap != null) {
            int[] rgba = new int[w * h];
            bitmap.getPixels(rgba, 0, w, offsetX + x, offsetY + y, w, h);
            for (int i = 0; i < rgba.length; i++) {
                int p = rgba[i];
                iArray[i * 4] = (p >> 16) & 0xFF;
                iArray[i * 4 + 1] = (p >> 8) & 0xFF;
                iArray[i * 4 + 2] = p & 0xFF;
                iArray[i * 4 + 3] = (p >>> 24) & 0xFF;
            }
        }
        return iArray;
    }

    public void setPixels(int x, int y, int w, int h, int[] iArray) {
        if (bitmap == null) {
            return;
        }
        int[] rgba = new int[w * h];
        for (int i = 0; i < rgba.length; i++) {
            int r = iArray[i * 4] & 0xFF;
            int g = iArray[i * 4 + 1] & 0xFF;
            int b = iArray[i * 4 + 2] & 0xFF;
            int a = iArray[i * 4 + 3] & 0xFF;
            rgba[i] = (a << 24) | (r << 16) | (g << 8) | b;
        }
        bitmap.setPixels(rgba, 0, w, offsetX + x, offsetY + y, w, h);
    }
}
