package java.awt.image;

import java.awt.Transparency;
import java.awt.color.ColorSpace;

public abstract class ColorModel implements Transparency {
    protected int pixel_bits;
    protected int[] maskArray;
    protected ColorSpace colorSpace;

    public ColorModel(int bits) {
        this.pixel_bits = bits;
        this.colorSpace = ColorSpace.getInstance(ColorSpace.TYPE_RGB);
    }

    public int getPixelSize() {
        return pixel_bits;
    }

    public int getNumComponents() {
        return getNumColorComponents() + (hasAlpha() ? 1 : 0);
    }

    public int getNumColorComponents() {
        return 3;
    }

    public boolean hasAlpha() {
        return false;
    }

    public boolean isAlphaPremultiplied() {
        return false;
    }

    public int getRed(int pixel) {
        return 0;
    }

    public int getGreen(int pixel) {
        return 0;
    }

    public int getBlue(int pixel) {
        return 0;
    }

    public int getAlpha(int pixel) {
        return 255;
    }

    public int getRGB(int pixel) {
        return (getAlpha(pixel) << 24) | (getRed(pixel) << 16) | (getGreen(pixel) << 8) | getBlue(pixel);
    }

    public int[] getComponents(int pixel, int[] components, int offset) {
        if (components == null) {
            components = new int[getNumComponents() + offset];
        }
        components[offset] = getRed(pixel);
        components[offset + 1] = getGreen(pixel);
        components[offset + 2] = getBlue(pixel);
        if (hasAlpha()) {
            components[offset + 3] = getAlpha(pixel);
        }
        return components;
    }

    public int[] getComponents(Object pixel, int[] components, int offset) {
        int p = (pixel instanceof Integer) ? (Integer) pixel : 0;
        return getComponents(p, components, offset);
    }

    public ColorSpace getColorSpace() {
        return colorSpace;
    }

    public int getTransparency() {
        return hasAlpha() ? Transparency.TRANSLUCENT : Transparency.OPAQUE;
    }

    public WritableRaster createCompatibleWritableRaster(int w, int h) {
        return new WritableRaster(w, h);
    }

    public boolean equals(Object obj) {
        return obj instanceof ColorModel && ((ColorModel) obj).pixel_bits == pixel_bits;
    }

    public int hashCode() {
        return pixel_bits;
    }
}
