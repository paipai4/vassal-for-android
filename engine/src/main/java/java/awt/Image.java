package java.awt;

import android.graphics.Bitmap;
import java.awt.image.ImageObserver;

public abstract class Image {
    public static final Object UndefinedProperty = new Object();

    protected float accelerationPriority = 0.5f;

    public abstract int getWidth(ImageObserver observer);

    public abstract int getHeight(ImageObserver observer);

    public int getWidth() {
        return getWidth(null);
    }

    public int getHeight() {
        return getHeight(null);
    }

    public abstract Graphics getGraphics();

    public abstract java.awt.image.ImageProducer getSource();

    public Graphics2D createGraphics() {
        Graphics g = getGraphics();
        return g instanceof Graphics2D ? (Graphics2D) g : null;
    }

    public Image getScaledInstance(int width, int height, int hints) {
        return this;
    }

    public void flush() {
    }

    public float getAccelerationPriority() {
        return accelerationPriority;
    }

    public void setAccelerationPriority(float priority) {
        accelerationPriority = priority;
    }

    public Object getProperty(String name, ImageObserver observer) {
        return UndefinedProperty;
    }

    /** Bridge to the backing Android bitmap (may be null for non-bitmap images). */
    public Bitmap getBitmap() {
        return null;
    }

    public static final int SCALE_DEFAULT = 1;
    public static final int SCALE_FAST = 2;
    public static final int SCALE_SMOOTH = 4;
    public static final int SCALE_REPLICATE = 8;
    public static final int SCALE_AREA_AVERAGING = 16;
}
