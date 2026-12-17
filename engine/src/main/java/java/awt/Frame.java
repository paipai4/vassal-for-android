package java.awt;

public class Frame extends Window {
    private static final long serialVersionUID = 2673458971256075116L;
    public static final int NORMAL = 0;
    public static final int ICONIFIED = 1;
    public static final int MAXIMIZED_BOTH = 6;
    private int state = NORMAL;
    private MenuBar menuBar;
    private String title = "";
    private int extendedState = NORMAL;

    public Frame() {
        super((Frame) null);
    }

    public Frame(String title) {
        super((Frame) null);
        this.title = title;
    }

    public Frame(GraphicsConfiguration gc) {
        super((Frame) null);
    }

    public Frame(String title, GraphicsConfiguration gc) {
        super((Frame) null);
        this.title = title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getTitle() {
        return title;
    }

    public void setMenuBar(MenuBar mb) {
        this.menuBar = mb;
    }

    public MenuBar getMenuBar() {
        return menuBar;
    }

    public int getState() {
        return state;
    }

    public void setState(int state) {
        this.state = state;
    }

    public int getExtendedState() {
        return extendedState;
    }

    public void setExtendedState(int state) {
        this.extendedState = state;
    }

    public void setUndecorated(boolean undecorated) {
    }

    public boolean isUndecorated() {
        return false;
    }
}
