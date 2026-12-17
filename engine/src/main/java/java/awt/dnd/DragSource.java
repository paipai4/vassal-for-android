package java.awt.dnd;

import java.awt.Component;
import java.awt.Image;
import java.awt.Point;
import java.awt.datatransfer.Transferable;
import java.util.ArrayList;
import java.util.List;

public class DragSource {
    public static final Cursor defaultMoveCursor = null;
    private static final DragSource defaultDragSource = new DragSource();
    private final List<DragSourceListener> listeners = new ArrayList<>();
    private final List<DragSourceMotionListener> motionListeners = new ArrayList<>();

    public static DragSource getDefaultDragSource() {
        return defaultDragSource;
    }

    public boolean isDragImageSupported() {
        return false;
    }

    public DragGestureRecognizer createDefaultDragGestureRecognizer(Component c, int actions, DragGestureListener dgl) {
        return new DragGestureRecognizer(c, actions, dgl);
    }

    public DragGestureRecognizer createDragGestureRecognizer(Class<?> recognizerAbstractClass, Component c, int actions, DragGestureListener dgl) {
        return new DragGestureRecognizer(c, actions, dgl);
    }

    public void startDrag(DragGestureEvent trigger, Object source, Transferable trans, DragSourceListener dsl, Image dragImage, Point imageOffset) {
    }

    public void startDrag(DragGestureEvent trigger, Object source, Transferable trans, DragSourceListener dsl) {
    }

    public void addDragSourceListener(DragSourceListener dsl) {
        if (dsl != null) listeners.add(dsl);
    }

    public void removeDragSourceListener(DragSourceListener dsl) {
        listeners.remove(dsl);
    }

    public void addDragSourceMotionListener(DragSourceMotionListener dsml) {
        if (dsml != null) motionListeners.add(dsml);
    }

    public void removeDragSourceMotionListener(DragSourceMotionListener dsml) {
        motionListeners.remove(dsml);
    }

    public static class Cursor {
    }
}
