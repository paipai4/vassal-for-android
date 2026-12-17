package java.awt;

public class MenuShortcut implements java.io.Serializable {
    private static final long serialVersionUID = 143448358473180225L;
    int key;
    boolean usesShift;

    public MenuShortcut(int key) {
        this(key, false);
    }

    public MenuShortcut(int key, boolean usesShift) {
        this.key = key;
        this.usesShift = usesShift;
    }

    public int getKey() {
        return key;
    }

    public boolean usesShiftModifier() {
        return usesShift;
    }
}
