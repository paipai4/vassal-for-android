package java.awt;

public abstract class MenuComponent implements java.io.Serializable {
    private static final long serialVersionUID = -4536902356223894379L;
    String name;
    MenuContainer parent;
    Font font;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public MenuContainer getParent() {
        return parent;
    }

    public Font getFont() {
        return font;
    }

    public void setFont(Font font) {
        this.font = font;
    }

    public void removeNotify() {
    }
}
