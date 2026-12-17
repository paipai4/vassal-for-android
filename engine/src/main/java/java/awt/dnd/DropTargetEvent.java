package java.awt.dnd;

public class DropTargetEvent extends java.util.EventObject {
    private static final long serialVersionUID = 2821229066521922993L;
    protected DropTargetContext context;

    public DropTargetEvent(DropTargetContext dtc) {
        super(dtc.getDropTarget());
        this.context = dtc;
    }

    public DropTargetContext getDropTargetContext() {
        return context;
    }
}
