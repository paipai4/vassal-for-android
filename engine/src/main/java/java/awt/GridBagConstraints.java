package java.awt;

public class GridBagConstraints implements Cloneable, java.io.Serializable {
    private static final long serialVersionUID = -1000070633030801713L;
    public static final int RELATIVE = -1;
    public static final int REMAINDER = 0;
    public static final int NONE = -1;
    public static final int BOTH = 1;
    public static final int HORIZONTAL = 2;
    public static final int VERTICAL = 3;
    public static final int CENTER = 10;
    public static final int NORTH = 11;
    public static final int NORTHEAST = 12;
    public static final int EAST = 13;
    public static final int SOUTHEAST = 14;
    public static final int SOUTH = 15;
    public static final int SOUTHWEST = 16;
    public static final int WEST = 17;
    public static final int NORTHWEST = 18;
    public static final int PAGE_START = 19;
    public static final int PAGE_END = 20;
    public static final int LINE_START = 21;
    public static final int LINE_END = 22;
    public static final int FIRST_LINE_START = 23;
    public static final int FIRST_LINE_END = 24;
    public static final int LAST_LINE_START = 25;
    public static final int LAST_LINE_END = 26;
    public static final int BASELINE = 0x100;
    public static final int BASELINE_LEADING = 0x200;
    public static final int BASELINE_TRAILING = 0x300;
    public static final int ABOVE_BASELINE = 0x400;
    public static final int ABOVE_BASELINE_LEADING = 0x500;
    public static final int ABOVE_BASELINE_TRAILING = 0x600;
    public static final int BELOW_BASELINE = 0x700;
    public static final int BELOW_BASELINE_LEADING = 0x800;
    public static final int BELOW_BASELINE_TRAILING = 0x900;
    public int gridx, gridy, gridwidth, gridheight, fill, anchor, ipadx, ipady;
    public Insets insets = new Insets(0, 0, 0, 0);
    public double weightx, weighty;
    public GridBagConstraints() {
        gridx = RELATIVE; gridy = RELATIVE; gridwidth = 1; gridheight = 1;
        fill = NONE; anchor = CENTER; ipadx = 0; ipady = 0; weightx = 0; weighty = 0;
    }
    public Object clone() { try { return super.clone(); } catch (CloneNotSupportedException e) { throw new InternalError(e); } }
}
