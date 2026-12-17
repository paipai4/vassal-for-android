package java.awt.event;

import java.awt.Component;

public class HierarchyEvent extends java.awt.AWTEvent {
    public static final int HIERARCHY_FIRST = 1400;
    public static final int HIERARCHY_CHANGED = 1400;
    public static final int ANCESTOR_MOVED = 1401;
    public static final int ANCESTOR_RESIZED = 1402;
    public static final int HIERARCHY_LAST = 1402;
    public static final int PARENT_CHANGED = 1;
    public static final int DISPLAYABILITY_CHANGED = 2;
    public static final int SHOWING_CHANGED = 4;
    private final Component changed;
    private final Component changedParent;
    private final int changeFlags;

    public HierarchyEvent(Component source, int id, Component changed, Component changedParent) {
        this(source, id, changed, changedParent, 0);
    }

    public HierarchyEvent(Component source, int id, Component changed, Component changedParent, int changeFlags) {
        super(source, id);
        this.changed = changed;
        this.changedParent = changedParent;
        this.changeFlags = changeFlags;
    }

    public Component getChanged() {
        return changed;
    }

    public Component getChangedParent() {
        return changedParent;
    }

    public int getChangeFlags() {
        return changeFlags;
    }
}
