package java.awt.dnd;

import java.awt.Point;
import java.awt.datatransfer.DataFlavor;

public class DropTargetDragEvent extends DropTargetEvent {
    private static final long serialVersionUID = -8422265619058955770L;
    private final Point location;
    private final int actions;
    private final int sourceActions;

    public DropTargetDragEvent(DropTargetContext dtc, Point cursorLocn, int dropAction, int srcActions) {
        super(dtc);
        this.location = cursorLocn;
        this.actions = dropAction;
        this.sourceActions = srcActions;
    }

    public Point getLocation() { return location; }
    public int getDropAction() { return actions; }
    public int getSourceActions() { return sourceActions; }
    public void acceptDrag(int dragOperation) { }
    public void rejectDrag() { }
    public DataFlavor[] getCurrentDataFlavors() { return new DataFlavor[0]; }
    public boolean isDataFlavorSupported(DataFlavor df) { return false; }
    public int getTransferableAction() { return actions; }
}
