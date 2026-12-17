package java.awt;

public abstract class GraphicsDevice {
    public static final int TYPE_RASTER_SCREEN = 0;
    public static final int TYPE_PRINTER = 1;
    public static final int TYPE_IMAGE_BUFFER = 2;

    protected GraphicsDevice() {
    }

    public abstract DisplayMode getDisplayMode();

    public abstract GraphicsConfiguration getDefaultConfiguration();

    public abstract GraphicsConfiguration[] getConfigurations();

    public abstract String getIDstring();

    public abstract int getType();
}
