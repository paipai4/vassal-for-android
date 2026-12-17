package java.awt;

public class FlowLayout implements LayoutManager, java.io.Serializable {
    private static final long serialVersionUID = -7262534875583282631L;
    public static final int LEFT = 0;
    public static final int CENTER = 1;
    public static final int RIGHT = 2;
    public static final int LEADING = 3;
    public static final int TRAILING = 4;
    int align;
    int hgap;
    int vgap;

    public FlowLayout() { this(CENTER, 5, 5); }
    public FlowLayout(int align) { this(align, 5, 5); }
    public FlowLayout(int align, int hgap, int vgap) {
        this.align = align; this.hgap = hgap; this.vgap = vgap;
    }
    public int getAlignment() { return align; }
    public int getHgap() { return hgap; }
    public int getVgap() { return vgap; }
    public void setAlignment(int align) { this.align = align; }
    public void setHgap(int hgap) { this.hgap = hgap; }
    public void setVgap(int vgap) { this.vgap = vgap; }
    public void addLayoutComponent(String name, Component comp) { }
    public void removeLayoutComponent(Component comp) { }
    public Dimension preferredLayoutSize(Container target) { return target.getSize(); }
    public Dimension minimumLayoutSize(Container target) { return new Dimension(0, 0); }
    public void layoutContainer(Container target) { }
}
