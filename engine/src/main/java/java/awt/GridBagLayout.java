package java.awt;

public class GridBagLayout implements LayoutManager2, java.io.Serializable {
    private static final long serialVersionUID = 8838754796411318184L;
    public void addLayoutComponent(Component comp, Object constraints) { }
    public void addLayoutComponent(String name, Component comp) { }
    public void removeLayoutComponent(Component comp) { }
    public Dimension preferredLayoutSize(Container parent) { return parent.getSize(); }
    public Dimension minimumLayoutSize(Container parent) { return new Dimension(0, 0); }
    public Dimension maximumLayoutSize(Container target) { return new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE); }
    public float getLayoutAlignmentX(Container target) { return 0.5f; }
    public float getLayoutAlignmentY(Container target) { return 0.5f; }
    public void invalidateLayout(Container target) { }
    public void layoutContainer(Container parent) { }
}
