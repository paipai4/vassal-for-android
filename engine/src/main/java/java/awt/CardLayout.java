package java.awt;

import java.util.HashMap;
import java.util.Map;

public class CardLayout implements LayoutManager2, java.io.Serializable {
    private static final long serialVersionUID = 5920926903803293709L;
    private final Map<String, Component> map = new HashMap<>();
    private final Map<Component, String> rev = new HashMap<>();
    int hgap;
    int vgap;
    private Component current;

    public CardLayout() { this(0, 0); }
    public CardLayout(int hgap, int vgap) { this.hgap = hgap; this.vgap = vgap; }
    public void addLayoutComponent(Component comp, Object constraints) {
        if (constraints instanceof String) {
            addLayoutComponent((String) constraints, comp);
        }
    }
    public void addLayoutComponent(String name, Component comp) {
        if (name != null) map.put(name, comp);
        rev.put(comp, name);
    }
    public void removeLayoutComponent(Component comp) {
        String n = rev.remove(comp);
        if (n != null) map.remove(n);
    }
    public Dimension preferredLayoutSize(Container parent) { return parent.getSize(); }
    public Dimension minimumLayoutSize(Container parent) { return new Dimension(0, 0); }
    public Dimension maximumLayoutSize(Container target) { return new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE); }
    public float getLayoutAlignmentX(Container target) { return 0.5f; }
    public float getLayoutAlignmentY(Container target) { return 0.5f; }
    public void invalidateLayout(Container target) { }
    public void layoutContainer(Container parent) { }
    public void first(Container parent) { }
    public void next(Container parent) { }
    public void previous(Container parent) { }
    public void last(Container parent) { }
    public void show(Container parent, String name) { current = map.get(name); }
}
