package java.awt;

import android.content.Context;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import java.awt.image.ColorModel;

public class GraphicsEnvironment {
    private static GraphicsEnvironment instance;
    private static Context appContext;
    private final GraphicsDevice defaultDevice;

    private GraphicsEnvironment() {
        defaultDevice = new GraphicsDevice() {
            public DisplayMode getDisplayMode() {
                return new DisplayMode(800, 600, 24, 60);
            }

            public GraphicsConfiguration getDefaultConfiguration() {
                return defaultConfiguration();
            }

            public GraphicsConfiguration[] getConfigurations() {
                return new GraphicsConfiguration[]{defaultConfiguration()};
            }

            public String getIDstring() {
                return "Android";
            }

            public int getType() {
                return GraphicsDevice.TYPE_RASTER_SCREEN;
            }
        };
    }

    public static void init(Context context) {
        appContext = context.getApplicationContext();
    }

    public static GraphicsEnvironment getLocalGraphicsEnvironment() {
        if (instance == null) {
            instance = new GraphicsEnvironment();
        }
        return instance;
    }

    public static Rectangle getScreenSize() {
        if (appContext != null) {
            DisplayMetrics dm = appContext.getResources().getDisplayMetrics();
            return new Rectangle(0, 0, dm.widthPixels, dm.heightPixels);
        }
        return new Rectangle(0, 0, 1280, 720);
    }

    public GraphicsDevice getDefaultScreenDevice() {
        return defaultDevice;
    }

    public GraphicsDevice[] getScreenDevices() {
        return new GraphicsDevice[]{defaultDevice};
    }

    public boolean isHeadless() {
        return false;
    }

    private static GraphicsConfiguration defaultConfiguration() {
        return new GraphicsConfiguration() {
            public GraphicsDevice getDevice() {
                return getLocalGraphicsEnvironment().getDefaultScreenDevice();
            }

            public ColorModel getColorModel() {
                return new java.awt.image.DirectColorModel(32, 0x00FF0000, 0x0000FF00, 0x000000FF, 0xFF000000);
            }

            public Rectangle getBounds() {
                return getScreenSize();
            }
        };
    }
}
