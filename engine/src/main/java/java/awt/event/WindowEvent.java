package java.awt.event;

import java.awt.Window;

public class WindowEvent extends java.awt.AWTEvent {
    public static final int WINDOW_FIRST = 200;
    public static final int WINDOW_OPENED = 200;
    public static final int WINDOW_CLOSING = 201;
    public static final int WINDOW_CLOSED = 202;
    public static final int WINDOW_ICONIFIED = 203;
    public static final int WINDOW_DEICONIFIED = 204;
    public static final int WINDOW_ACTIVATED = 205;
    public static final int WINDOW_DEACTIVATED = 206;
    public static final int WINDOW_GAINED_FOCUS = 207;
    public static final int WINDOW_LOST_FOCUS = 208;
    public static final int WINDOW_STATE_CHANGED = 209;
    public static final int WINDOW_LAST = 209;
    private final Window opposite;

    public WindowEvent(Window source, int id) {
        this(source, id, null);
    }

    public WindowEvent(Window source, int id, Window opposite) {
        super(source, id);
        this.opposite = opposite;
    }

    public Window getWindow() {
        return (Window) source;
    }

    public Window getOppositeWindow() {
        return opposite;
    }
}
