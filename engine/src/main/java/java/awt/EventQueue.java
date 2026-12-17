package java.awt;

import java.awt.event.InvocationEvent;

public class EventQueue {
    private static final EventQueue instance = new EventQueue();

    public EventQueue() {
    }

    public static EventQueue getInstance() {
        return instance;
    }

    public void postEvent(AWTEvent theEvent) {
        if (theEvent instanceof InvocationEvent) {
            ((InvocationEvent) theEvent).dispatch();
        }
    }

    public void invokeLater(Runnable runnable) {
        runnable.run();
    }

    public void invokeAndWait(Runnable runnable) throws InterruptedException {
        runnable.run();
    }

    public AWTEvent peekEvent() {
        return null;
    }

    public AWTEvent getNextEvent() throws InterruptedException {
        return null;
    }

    public static boolean isDispatchThread() {
        return true;
    }

}
