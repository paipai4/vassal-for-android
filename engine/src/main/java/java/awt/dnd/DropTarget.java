package java.awt.dnd;

import java.awt.Component;
import java.util.ArrayList;
import java.util.List;

public class DropTarget implements java.io.Serializable {
    private static final long serialVersionUID = -6283860791671019047L;
    private Component component;
    private int defaultActions;
    private boolean active = true;
    private final List<DropTargetListener> listeners = new ArrayList<>();
    private final DropTargetContext context = new DropTargetContext(this);

    public DropTarget(Component c, int ops, DropTargetListener dtl, boolean act) {
        this.component = c;
        this.defaultActions = ops;
        this.active = act;
        if (dtl != null) listeners.add(dtl);
    }

    public DropTarget(Component c, DropTargetListener dtl) {
        this(c, DnDConstants.ACTION_COPY_OR_MOVE, dtl, true);
    }

    public DropTarget() {
    }

    public void setComponent(Component c) {
        this.component = c;
    }

    public Component getComponent() {
        return component;
    }

    public void setDefaultActions(int ops) {
        this.defaultActions = ops;
    }

    public int getDefaultActions() {
        return defaultActions;
    }

    public void setActive(boolean isActive) {
        this.active = isActive;
    }

    public boolean isActive() {
        return active;
    }

    public void addDropTargetListener(DropTargetListener dtl) {
        if (dtl != null) listeners.add(dtl);
    }

    public void removeDropTargetListener(DropTargetListener dtl) {
        listeners.remove(dtl);
    }

    public DropTargetContext getDropTargetContext() {
        return context;
    }
}
