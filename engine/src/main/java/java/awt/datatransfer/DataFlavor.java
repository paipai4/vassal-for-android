package java.awt.datatransfer;

public class DataFlavor implements java.io.Externalizable, Cloneable {
    private static final long serialVersionUID = 8367026044764648243L;
    public static final DataFlavor stringFlavor = new DataFlavor("application/x-java-serialized-object;class=java.lang.String", "String");
    public static final DataFlavor javaFileListFlavor = new DataFlavor("application/x-java-file-list;class=java.util.List", "File List");
    public static final DataFlavor imageFlavor = new DataFlavor("image/x-java-image;class=java.awt.Image", "Image");
    private String mimeType;

    public DataFlavor() {
    }

    public DataFlavor(String mimeType) {
        this.mimeType = mimeType;
    }

    public DataFlavor(String mimeType, String humanPresentableName) {
        this.mimeType = mimeType;
    }

    public DataFlavor(Class<?> representationClass, String humanPresentableName) {
        this.mimeType = representationClass.getName();
    }

    public String getMimeType() {
        return mimeType;
    }

    public String getHumanPresentableName() {
        return mimeType;
    }

    public Class<?> getRepresentationClass() {
        return Object.class;
    }

    public boolean isMimeTypeEqual(DataFlavor dataFlavor) {
        return dataFlavor != null && mimeType != null && mimeType.equals(dataFlavor.mimeType);
    }

    public boolean isMimeTypeEqual(String mimeType) {
        return this.mimeType != null && this.mimeType.equals(mimeType);
    }

    public void writeExternal(java.io.ObjectOutput os) {
    }

    public void readExternal(java.io.ObjectInput is) {
    }
}
