package java.awt;

import java.util.EventObject;

public abstract class AWTEvent extends EventObject {
    public static final long serialVersionUID = -1167994282307106771L;
    public static final int COMPONENT_EVENT_MASK = 1;
    public static final int CONTAINER_EVENT_MASK = 2;
    public static final int FOCUS_EVENT_MASK = 4;
    public static final int KEY_EVENT_MASK = 8;
    public static final int MOUSE_EVENT_MASK = 16;
    public static final int MOUSE_MOTION_EVENT_MASK = 32;
    public static final int WINDOW_EVENT_MASK = 64;
    public static final int ACTION_EVENT_MASK = 128;
    public static final int ITEM_EVENT_MASK = 512;
    public static final int TEXT_EVENT_MASK = 1024;
    public static final int HIERARCHY_EVENT_MASK = 2048;
    public static final int MOUSE_WHEEL_EVENT_MASK = 131072;
    public static final int RESERVED_ID_MAX = 1999;
    protected int id;
    protected boolean consumed;

    public AWTEvent(Object source, int id) {
        super(source);
        this.id = id;
    }

    public int getID() {
        return id;
    }

    public void consume() {
        consumed = true;
    }

    public boolean isConsumed() {
        return consumed;
    }

    public String toString() {
        return getClass().getName() + "[id=" + id + "]";
    }
}
