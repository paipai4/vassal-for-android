package java.awt.event;

import java.awt.AWTEvent;

public class InvocationEvent extends AWTEvent {
    public static final int INVOCATION_FIRST = 1200;
    public static final int INVOCATION_DEFAULT = 1200;
    private final Runnable runnable;

    public InvocationEvent(Object source, Runnable runnable) {
        super(source, INVOCATION_DEFAULT);
        this.runnable = runnable;
    }

    public void dispatch() {
        if (runnable != null) {
            runnable.run();
        }
    }

    public Exception getException() {
        return null;
    }

    public Throwable getThrowable() {
        return null;
    }
}
