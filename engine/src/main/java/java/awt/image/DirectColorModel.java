package java.awt.image;

import java.awt.color.ColorSpace;

public class DirectColorModel extends ColorModel {
    private final int redMask;
    private final int greenMask;
    private final int blueMask;
    private final int alphaMask;
    private final boolean alpha;

    public DirectColorModel(int bits, int rmask, int gmask, int bmask) {
        this(bits, rmask, gmask, bmask, 0);
    }

    public DirectColorModel(int bits, int rmask, int gmask, int bmask, int amask) {
        super(bits);
        this.redMask = rmask;
        this.greenMask = gmask;
        this.blueMask = bmask;
        this.alphaMask = amask;
        this.alpha = amask != 0;
    }

    public DirectColorModel(ColorSpace space, int bits, int rmask, int gmask, int bmask, int amask, boolean isAlphaPremultiplied, int transferType) {
        this(bits, rmask, gmask, bmask, amask);
    }

    public final int getRedMask() { return redMask; }
    public final int getGreenMask() { return greenMask; }
    public final int getBlueMask() { return blueMask; }
    public final int getAlphaMask() { return alphaMask; }

    @Override
    public int getNumComponents() {
        return alpha ? 4 : 3;
    }

    @Override
    public int getNumColorComponents() {
        return 3;
    }

    @Override
    public boolean hasAlpha() {
        return alpha;
    }

    @Override
    public int getRed(int pixel) { return (pixel >> 16) & 0xFF; }

    @Override
    public int getGreen(int pixel) { return (pixel >> 8) & 0xFF; }

    @Override
    public int getBlue(int pixel) { return pixel & 0xFF; }

    @Override
    public int getAlpha(int pixel) { return alpha ? ((pixel >> 24) & 0xFF) : 255; }

    @Override
    public int getRGB(int pixel) { return getAlpha(pixel) << 24 | getRed(pixel) << 16 | getGreen(pixel) << 8 | getBlue(pixel); }

    public int[] getComponents(int pixel, int[] components, int offset) {
        if (components == null) {
            components = new int[offset + (alpha ? 4 : 3)];
        }
        components[offset] = getRed(pixel);
        components[offset + 1] = getGreen(pixel);
        components[offset + 2] = getBlue(pixel);
        if (alpha) {
            components[offset + 3] = getAlpha(pixel);
        }
        return components;
    }
}
