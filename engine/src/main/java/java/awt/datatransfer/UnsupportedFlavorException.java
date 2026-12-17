package java.awt.datatransfer;

public class UnsupportedFlavorException extends Exception {
    private static final long serialVersionUID = 5383814944257583489L;

    public UnsupportedFlavorException(DataFlavor flavor) {
        super(flavor == null ? "" : flavor.getMimeType());
    }
}
