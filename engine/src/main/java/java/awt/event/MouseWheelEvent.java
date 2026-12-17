package java.awt.event;

import java.awt.Component;

public class MouseWheelEvent extends MouseEvent {
    public static final int WHEEL_UNIT_SCROLL = 0;
    public static final int WHEEL_BLOCK_SCROLL = 1;
    private final int wheelRotation;
    private final int scrollAmount;
    private final boolean blockScroll;

    public MouseWheelEvent(Component source, int id, long when, int modifiers, int x, int y, int xAbs, int yAbs,
                           int clickCount, boolean popupTrigger, int scrollType, int scrollAmount, int wheelRotation) {
        super(source, id, when, modifiers, x, y, xAbs, yAbs, clickCount, popupTrigger, NOBUTTON);
        this.wheelRotation = wheelRotation;
        this.scrollAmount = scrollAmount;
        this.blockScroll = scrollType == WHEEL_BLOCK_SCROLL;
    }

    public int getWheelRotation() {
        return wheelRotation;
    }

    public int getScrollAmount() {
        return scrollAmount;
    }

    public boolean isBlockScroll() {
        return blockScroll;
    }
}
