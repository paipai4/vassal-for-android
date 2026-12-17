package java.awt;

import java.awt.datatransfer.Clipboard;
import java.awt.event.AWTEventListener;
import java.awt.image.ImageProducer;
import java.net.URL;

public class Toolkit {
    private static final Toolkit instance = new Toolkit();

    protected Toolkit() {
    }

    public static Toolkit getDefaultToolkit() {
        return instance;
    }

    public int getScreenResolution() {
        return 96;
    }

    public Image getImage(String filename) {
        return null;
    }

    public Image getImage(URL url) {
        return null;
    }

    public Image createImage(String filename) {
        return null;
    }

    public Image createImage(URL url) {
        return null;
    }

    public Image createImage(ImageProducer producer) {
        return null;
    }

    public Image createImage(byte[] imagedata, int imageoffset, int imagelength) {
        return null;
    }

    public Dimension getScreenSize() {
        Rectangle r = GraphicsEnvironment.getScreenSize();
        return new Dimension(r.width, r.height);
    }

    public Cursor createCustomCursor(Image cursor, Point hotSpot, String name) {
        return Cursor.getDefaultCursor();
    }

    public Dimension getBestCursorSize(int preferredWidth, int preferredHeight) {
        return new Dimension(preferredWidth, preferredHeight);
    }

    public int getMaximumCursorColors() {
        return 256;
    }

    public boolean isAlwaysOnTopSupported() {
        return false;
    }

    public void beep() {
    }

    public String getProperty(String key, String defaultValue) {
        return System.getProperty(key, defaultValue);
    }

    public Clipboard getSystemClipboard() {
        return null;
    }

    public Clipboard getSystemSelection() {
        return null;
    }

    public void addAWTEventListener(AWTEventListener listener, long eventMask) {
    }

    public void removeAWTEventListener(AWTEventListener listener) {
    }

    public EventQueue getSystemEventQueue() {
        return EventQueue.getInstance();
    }

    public boolean getLockingKeyState(int keyCode) {
        return false;
    }
}
