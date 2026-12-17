package java.awt.dnd;

import java.awt.Component;
import java.awt.Image;
import java.awt.Point;
import java.awt.datatransfer.Transferable;

public class DragGestureEvent extends java.util.EventObject {
    private static final long serialVersionUID = 9080172649166731306L;
    private final DragGestureRecognizer recognizer;
    private final Component component;
    private final Point origin;
    private final int action;

    public DragGestureEvent(DragGestureRecognizer dgr, int act, Point or, java.util.List<?> evs) {
        super(dgr);
        this.recognizer = dgr;
        this.component = dgr.getComponent();
        this.origin = or;
        this.action = act;
    }

    public DragGestureRecognizer getSourceAsDragGestureRecognizer() {
        return recognizer;
    }

    public Component getComponent() {
        return component;
    }

    public Point getDragOrigin() {
        return origin;
    }

    public int getSourceActions() {
        return action;
    }

    public void startDrag(Transferable trans, DragSourceListener dsl) {
    }

    public void startDrag(Transferable trans, DragSourceListener dsl, Image dragImage, Point dragOffset) {
    }
}
