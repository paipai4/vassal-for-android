package java.awt;

import java.util.ArrayList;
import java.util.List;

public class Menu extends MenuItem implements MenuContainer {
    private static final long serialVersionUID = -8809584163345499784L;
    private final List<MenuItem> items = new ArrayList<>();

    public Menu() {
    }

    public Menu(String label) {
        super(label);
    }

    public MenuItem add(MenuItem mi) {
        items.add(mi);
        return mi;
    }

    public void add(String label) {
        items.add(new MenuItem(label));
    }

    public void addSeparator() {
    }

    public int getItemCount() {
        return items.size();
    }

    public MenuItem getItem(int index) {
        return items.get(index);
    }

    public void remove(int index) {
        items.remove(index);
    }

    public void remove(MenuComponent item) {
        items.remove(item);
    }

    public void removeAll() {
        items.clear();
    }
}
