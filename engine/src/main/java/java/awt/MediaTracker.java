package java.awt;

import java.awt.image.ImageObserver;

public class MediaTracker implements java.io.Serializable {
    public static final int LOADING = 1;
    public static final int ABORTED = 2;
    public static final int ERRORED = 4;
    public static final int COMPLETE = 8;
    private static final long serialVersionUID = -4832884672906287084L;
    private final Component comp;

    public MediaTracker(Component comp) {
        this.comp = comp;
    }

    public void addImage(Image image, int id) {
    }

    public void addImage(Image image, int id, int w, int h) {
    }

    public void checkAll() {
    }

    public boolean checkAll(boolean load) {
        return true;
    }

    public boolean isErrorAny() {
        return false;
    }

    public int statusAll(boolean load) {
        return COMPLETE;
    }

    public int statusID(int id, boolean load) {
        return COMPLETE;
    }

    public boolean waitForID(int id) throws InterruptedException {
        return true;
    }

    public boolean waitForID(int id, long ms) throws InterruptedException {
        return true;
    }

    public boolean waitForAll() throws InterruptedException {
        return true;
    }

    public boolean waitForAll(long ms) throws InterruptedException {
        return true;
    }

    public Object[] getErrorsAny() {
        return null;
    }

    public void removeImage(Image image) {
    }

    public void removeImage(Image image, int id) {
    }
}
