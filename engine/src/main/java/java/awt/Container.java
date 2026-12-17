package java.awt;

import java.awt.event.ContainerListener;
import java.util.ArrayList;
import java.util.List;

public class Container extends Component {
    private static final long serialVersionUID = 4613797578919906344L;
    protected final List<Component> components = new ArrayList<>();
    private final List<ContainerListener> containerListeners = new ArrayList<>();
    private Insets insets;

    public Container() {
    }

    public Component[] getComponents() {
        return components.toArray(new Component[0]);
    }

    public Component getComponent(int n) {
        return components.get(n);
    }

    public int getComponentCount() {
        return components.size();
    }

    public Component add(Component comp) {
        return addImpl(comp, null, -1);
    }

    public Component add(String name, Component comp) {
        return addImpl(comp, name, -1);
    }

    public Component add(Component comp, int index) {
        return addImpl(comp, null, index);
    }

    public void add(Component comp, Object constraints) {
        addImpl(comp, constraints, -1);
    }

    public void add(Component comp, Object constraints, int index) {
        addImpl(comp, constraints, index);
    }

    protected Component addImpl(Component comp, Object constraints, int index) {
        if (comp == null) {
            return null;
        }
        if (index < 0 || index >= components.size()) {
            components.add(comp);
        } else {
            components.add(index, comp);
        }
        comp.parent = this;
        return comp;
    }

    public void remove(Component comp) {
        components.remove(comp);
        if (comp != null) {
            comp.parent = null;
        }
    }

    public void remove(int index) {
        Component c = components.remove(index);
        if (c != null) {
            c.parent = null;
        }
    }

    public void removeAll() {
        for (Component c : components) {
            c.parent = null;
        }
        components.clear();
    }

    public void setLayout(LayoutManager mgr) {
        layoutMgr = mgr;
    }

    public void doLayout() {
        if (layoutMgr != null) {
            layoutMgr.layoutContainer(this);
        }
    }

    public void validate() {
    }

    public void addContainerListener(ContainerListener l) {
        if (l != null) containerListeners.add(l);
    }

    public void removeContainerListener(ContainerListener l) {
        containerListeners.remove(l);
    }

    public Insets getInsets() {
        return insets == null ? new Insets(0, 0, 0, 0) : insets;
    }

    public void setInsets(Insets insets) {
        this.insets = insets;
    }

    public Component findComponentAt(int x, int y) {
        for (int i = components.size() - 1; i >= 0; i--) {
            Component c = components.get(i);
            if (c.visible && c.contains(x - c.x, y - c.y)) {
                if (c instanceof Container) {
                    return ((Container) c).findComponentAt(x - c.x, y - c.y);
                }
                return c;
            }
        }
        return contains(x, y) ? this : null;
    }

    public boolean isAncestorOf(Component c) {
        while (c != null) {
            if (c == this) {
                return true;
            }
            c = c.parent;
        }
        return false;
    }

    public void paintComponents(Graphics g) {
        for (Component c : components) {
            if (c.visible) {
                Graphics cg = g.create(c.x, c.y, c.width, c.height);
                c.paint(cg);
                cg.dispose();
            }
        }
    }

    public void print(Graphics g) {
        paint(g);
    }

    public void printAll(Graphics g) {
        paintAll(g);
    }
}
