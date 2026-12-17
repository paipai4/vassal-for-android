package java.awt.datatransfer;

public class StringSelection implements Transferable, java.io.Serializable {
    private final String data;

    public StringSelection(String data) {
        this.data = data;
    }

    public DataFlavor[] getTransferDataFlavors() {
        return new DataFlavor[]{DataFlavor.stringFlavor};
    }

    public boolean isDataFlavorSupported(DataFlavor flavor) {
        return flavor != null && flavor.isMimeTypeEqual(DataFlavor.stringFlavor);
    }

    public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
        if (isDataFlavorSupported(flavor)) {
            return data;
        }
        throw new UnsupportedFlavorException(flavor);
    }
}
