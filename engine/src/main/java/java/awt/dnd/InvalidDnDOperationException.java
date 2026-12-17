package java.awt.dnd;

public class InvalidDnDOperationException extends IllegalStateException {
    private static final long serialVersionUID = -6062568741193956678L;

    public InvalidDnDOperationException() {
    }

    public InvalidDnDOperationException(String msg) {
        super(msg);
    }
}
