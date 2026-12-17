package java.awt.dnd;

import java.awt.Component;

public class DragGestureRecognizer {
    private final Component component;
    private final int actions;
    private final DragGestureListener listener;

    protected DragGestureRecognizer(Component c, int actions, DragGestureListener dgl) {
        this.component = c;
        this.actions = actions;
        this.listener = dgl;
    }

    public Component getComponent() {
        return component;
    }

    public int getSourceActions() {
        return actions;
    }

    public void setSourceActions(int actions) {
    }

    public void addDragGestureListener(DragGestureListener dgl) {
    }

    public void removeDragGestureListener(DragGestureListener dgl) {
    }

    public void resetRecognizer() {
    }

    public void setComponent(Component c) {
    }
}
