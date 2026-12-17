package java.awt.dnd;

public class DragSourceDragEvent extends DragSourceEvent {
    private static final long serialVersionUID = 4813469034511003814L;
    private final int targetActions;
    private final int userAction;
    private final int gestureModifiers;

    public DragSourceDragEvent(DragSourceContext dsc, int dropAction, int targetActions, int gestureModifiers) {
        super(dsc);
        this.targetActions = targetActions;
        this.userAction = dropAction;
        this.gestureModifiers = gestureModifiers;
    }

    public int getTargetActions() { return targetActions; }
    public int getUserAction() { return userAction; }
    public int getDropAction() { return userAction; }
    public int getGestureModifiers() { return gestureModifiers; }
    public int getGestureModifiersEx() { return gestureModifiers; }
}
