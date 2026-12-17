package java.awt;

public class Dialog extends Window {
    private static final long serialVersionUID = 5920926903803293709L;
    public static final int DEFAULT_MODALITY_TYPE = 1;
    private String title = "";
    private boolean modal;
    private boolean resizable = true;
    private boolean undecorated;

    public Dialog(Frame owner) {
        this(owner, "", false);
    }

    public Dialog(Frame owner, boolean modal) {
        this(owner, "", modal);
    }

    public Dialog(Frame owner, String title) {
        this(owner, title, false);
    }

    public Dialog(Frame owner, String title, boolean modal) {
        super(owner);
        this.title = title == null ? "" : title;
        this.modal = modal;
    }

    public Dialog(Dialog owner) {
        this(owner, "", false);
    }

    public Dialog(Dialog owner, String title) {
        this(owner, title, false);
    }

    public Dialog(Dialog owner, String title, boolean modal) {
        super(owner);
        this.title = title == null ? "" : title;
        this.modal = modal;
    }

    public void setTitle(String title) {
        this.title = title == null ? "" : title;
    }

    public String getTitle() {
        return title;
    }

    public void setModal(boolean modal) {
        this.modal = modal;
    }

    public boolean isModal() {
        return modal;
    }

    public void setResizable(boolean resizable) {
        this.resizable = resizable;
    }

    public boolean isResizable() {
        return resizable;
    }

    public void setUndecorated(boolean undecorated) {
        this.undecorated = undecorated;
    }

    public boolean isUndecorated() {
        return undecorated;
    }

    public void setModalityType(Object type) {
    }

    public boolean isVisible() {
        return false;
    }
}
