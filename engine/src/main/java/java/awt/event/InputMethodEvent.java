package java.awt.event;

import java.awt.AWTEvent;
import java.awt.Component;

public class InputMethodEvent extends AWTEvent {
    public static final int INPUT_METHOD_FIRST = 1100;
    public static final int INPUT_METHOD_TEXT_CHANGED = 1100;
    public static final int CARET_POSITION_CHANGED = 1101;
    public static final int INPUT_METHOD_LAST = 1101;

    public InputMethodEvent(Component source, int id) {
        super(source, id);
    }
}
