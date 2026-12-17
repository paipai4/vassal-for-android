package java.awt.datatransfer;

public class Clipboard {
    private Transferable contents;

    public Clipboard(String name) {
    }

    public Transferable getContents(Object requestor) {
        return contents;
    }

    public void setContents(Transferable contents, Object owner) {
        this.contents = contents;
    }

    public String getName() {
        return "Clipboard";
    }
}
