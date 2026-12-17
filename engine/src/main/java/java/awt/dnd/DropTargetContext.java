package java.awt.dnd;

import java.awt.Component;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;

public class DropTargetContext {
    private final DropTarget target;

    DropTargetContext(DropTarget target) {
        this.target = target;
    }

    public DropTarget getDropTarget() {
        return target;
    }

    public Component getComponent() {
        return target == null ? null : target.getComponent();
    }

    public Transferable getTransferable() throws InvalidDnDOperationException {
        return null;
    }

    public void dropComplete(boolean success) {
    }

    public void acceptDrag(int dragOperation) {
    }

    public void rejectDrag() {
    }

    public void acceptDrop(int dropOperation) {
    }

    public void rejectDrop() {
    }
}
