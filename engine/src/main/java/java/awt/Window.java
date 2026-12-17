package java.awt;

import java.awt.event.FocusListener;
import java.awt.event.WindowFocusListener;
import java.awt.event.WindowListener;
import java.awt.event.WindowStateListener;
import java.util.ArrayList;
import java.util.List;

public class Window extends Container {
    private static final long serialVersionUID = 4497834738069338734L;
    private String title = "";
    private final List<WindowListener> windowListeners = new ArrayList<>();
    private final List<WindowFocusListener> windowFocusListeners = new ArrayList<>();
    private final List<WindowStateListener> windowStateListeners = new ArrayList<>();
    private boolean resizable = true;
    private Window owner;
    private boolean focusableWindow = true;
    private final List<Object> ownedWindows = new ArrayList<>();

    public Window(Frame owner) {
        this.owner = owner;
    }

    public Window(Window owner) {
        this.owner = owner;
    }

    public Window(Window owner, GraphicsConfiguration gc) {
        this.owner = owner;
    }

    public Window(Frame owner, GraphicsConfiguration gc) {
        this.owner = owner;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getTitle() {
        return title;
    }

    public void pack() {
    }

    public void setLocationRelativeTo(Component c) {
    }

    public void setResizable(boolean resizable) {
        this.resizable = resizable;
    }

    public boolean isResizable() {
        return resizable;
    }

    public void toFront() {
    }

    public void toBack() {
    }

    public Window getOwner() {
        return owner;
    }

    public Window[] getOwnedWindows() {
        return ownedWindows.toArray(new Window[0]);
    }

    public void addWindowListener(WindowListener l) {
        if (l != null) windowListeners.add(l);
    }

    public void removeWindowListener(WindowListener l) {
        windowListeners.remove(l);
    }

    public WindowListener[] getWindowListeners() {
        return windowListeners.toArray(new WindowListener[0]);
    }

    public void addWindowFocusListener(WindowFocusListener l) {
        if (l != null) windowFocusListeners.add(l);
    }

    public void addWindowStateListener(WindowStateListener l) {
        if (l != null) windowStateListeners.add(l);
    }

    public void addFocusListener(FocusListener l) {
        if (l != null) addWindowFocusListener(new WindowFocusListener() {
            public void windowGainedFocus(java.awt.event.WindowEvent e) {
                l.focusGained(new java.awt.event.FocusEvent(Window.this, java.awt.event.FocusEvent.FOCUS_GAINED));
            }

            public void windowLostFocus(java.awt.event.WindowEvent e) {
                l.focusLost(new java.awt.event.FocusEvent(Window.this, java.awt.event.FocusEvent.FOCUS_LOST));
            }
        });
    }

    public boolean isFocusableWindow() {
        return focusableWindow;
    }

    public void setFocusableWindow(boolean focusableWindow) {
        this.focusableWindow = focusableWindow;
    }

    public boolean isActive() {
        return true;
    }

    public boolean isFocused() {
        return false;
    }

    public void setBounds(int x, int y, int width, int height) {
        super.setBounds(x, y, width, height);
    }

    public void validate() {
    }

    public void dispose() {
    }

    public void setOpacity(float opacity) {
    }

    public void setAlwaysOnTop(boolean alwaysOnTop) {
    }
}
