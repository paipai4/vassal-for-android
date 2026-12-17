package java.awt.dnd;

public class DragSourceDropEvent extends DragSourceEvent {
    private static final long serialVersionUID = -5578180935384551620L;
    private final int dropAction;
    private final boolean success;

    public DragSourceDropEvent(DragSourceContext dsc) {
        super(dsc);
        this.dropAction = DnDConstants.ACTION_NONE;
        this.success = false;
    }

    public DragSourceDropEvent(DragSourceContext dsc, int action, boolean success) {
        super(dsc);
        this.dropAction = action;
        this.success = success;
    }

    public boolean getDropSuccess() { return success; }
    public int getDropAction() { return dropAction; }
}
