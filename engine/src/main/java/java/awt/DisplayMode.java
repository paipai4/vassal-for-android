package java.awt;

public class DisplayMode {
    private final int width;
    private final int height;
    private final int bitDepth;
    private final int refreshRate;

    public DisplayMode(int width, int height, int bitDepth, int refreshRate) {
        this.width = width;
        this.height = height;
        this.bitDepth = bitDepth;
        this.refreshRate = refreshRate;
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getBitDepth() { return bitDepth; }
    public int getRefreshRate() { return refreshRate; }
    public boolean equals(GraphicsDevice device, DisplayMode dm) { return dm != null && dm.width == width && dm.height == height; }
}
