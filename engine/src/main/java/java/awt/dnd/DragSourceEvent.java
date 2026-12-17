package java.awt.dnd;

public class DragSourceEvent extends java.util.EventObject {
    private static final long serialVersionUID = -763287114604032641L;

    public DragSourceEvent(DragSourceContext dsc) {
        super(dsc);
    }

    public DragSourceContext getDragSourceContext() {
        return (DragSourceContext) getSource();
    }
}
