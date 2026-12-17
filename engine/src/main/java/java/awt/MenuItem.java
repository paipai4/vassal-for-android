package java.awt;

public class MenuItem extends MenuComponent {
    private static final long serialVersionUID = -2179136786088749336L;
    private String label;
    private boolean enabled = true;

    public MenuItem() {
    }

    public MenuItem(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean b) {
        this.enabled = b;
    }

    public void setShortcut(MenuShortcut s) {
    }
}
