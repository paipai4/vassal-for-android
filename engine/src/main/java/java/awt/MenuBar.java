package java.awt;

import java.util.ArrayList;
import java.util.List;

public class MenuBar extends MenuComponent implements MenuContainer {
    private static final long serialVersionUID = -8579411365615910801L;
    private final List<Menu> menus = new ArrayList<>();

    public Menu add(Menu m) {
        menus.add(m);
        return m;
    }

    public void remove(MenuComponent m) {
        menus.remove(m);
    }

    public void remove(int index) {
        menus.remove(index);
    }

    public int getMenuCount() {
        return menus.size();
    }

    public Menu getMenu(int i) {
        return menus.get(i);
    }

    public void setHelpMenu(Menu m) {
    }
}
