package java.awt.dnd;

import java.awt.Point;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;

public class DropTargetDropEvent extends DropTargetEvent {
    private static final long serialVersionUID = -1721911170440459322L;
    private final Point location;
    private final int actions;
    private final int sourceActions;
    private final boolean local;

    public DropTargetDropEvent(DropTargetContext dtc, Point cursorLocn, int dropAction, int srcActions) {
        this(dtc, cursorLocn, dropAction, srcActions, false);
    }

    public DropTargetDropEvent(DropTargetContext dtc, Point cursorLocn, int dropAction, int srcActions, boolean isLocal) {
        super(dtc);
        this.location = cursorLocn;
        this.actions = dropAction;
        this.sourceActions = srcActions;
        this.local = isLocal;
    }

    public Point getLocation() { return location; }
    public int getDropAction() { return actions; }
    public int getSourceActions() { return sourceActions; }
    public void acceptDrop(int dropAction) { }
    public void rejectDrop() { }
    public void dropComplete(boolean success) { }
    public boolean isLocalTransfer() { return local; }
    public Transferable getTransferable() { return null; }
    public DataFlavor[] getCurrentDataFlavors() { return new DataFlavor[0]; }
    public boolean isDataFlavorSupported(DataFlavor df) { return false; }
}
