package java.awt.event;

import java.awt.AWTEvent;
import java.awt.Component;

public abstract class InputEvent extends AWTEvent {
    public static final int SHIFT_MASK = 1 << 0;
    public static final int CTRL_MASK = 1 << 1;
    public static final int META_MASK = 1 << 2;
    public static final int ALT_MASK = 1 << 3;
    public static final int ALT_GRAPH_MASK = 1 << 5;
    public static final int BUTTON1_MASK = 1 << 4;
    public static final int BUTTON2_MASK = ALT_MASK;
    public static final int BUTTON3_MASK = META_MASK;
    public static final int SHIFT_DOWN_MASK = 1 << 6;
    public static final int CTRL_DOWN_MASK = 1 << 7;
    public static final int META_DOWN_MASK = 1 << 8;
    public static final int ALT_DOWN_MASK = 1 << 9;
    public static final int BUTTON1_DOWN_MASK = 1 << 10;
    public static final int BUTTON2_DOWN_MASK = 1 << 11;
    public static final int BUTTON3_DOWN_MASK = 1 << 12;
    public static final int ALT_GRAPH_DOWN_MASK = 1 << 13;
    public static final int BUTTON4_DOWN_MASK = 1 << 14;
    public static final int BUTTON5_DOWN_MASK = 1 << 15;
    long when;
    int modifiers;

    public InputEvent(Component source, int id, long when, int modifiers) {
        super(source, id);
        this.when = when;
        this.modifiers = modifiers;
    }

    public int getModifiers() {
        return modifiers;
    }

    public int getModifiersEx() {
        return modifiers & 0xFFFF;
    }

    public long getWhen() {
        return when;
    }

    public static String getModifiersExText(int modifiers) {
        return "";
    }

    public static int getMaskForButton(int button) {
        return button == 1 ? BUTTON1_DOWN_MASK : button == 2 ? BUTTON2_DOWN_MASK : BUTTON3_DOWN_MASK;
    }
}
