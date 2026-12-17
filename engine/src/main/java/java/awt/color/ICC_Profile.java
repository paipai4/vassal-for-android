package java.awt.color;

public class ICC_Profile implements java.io.Serializable {
    private static final long serialVersionUID = -3938515861990936766L;
    private final int colorSpaceType;

    private ICC_Profile(int type) {
        this.colorSpaceType = type;
    }

    public static ICC_Profile getInstance(byte[] data) {
        return new ICC_Profile(ColorSpace.TYPE_RGB);
    }

    public static ICC_Profile getInstance(java.io.InputStream s) throws java.io.IOException {
        return new ICC_Profile(ColorSpace.TYPE_RGB);
    }

    public static ICC_Profile getInstance(String fileName) throws java.io.IOException {
        return new ICC_Profile(ColorSpace.TYPE_RGB);
    }

    public int getColorSpaceType() {
        return colorSpaceType;
    }

    public int getNumComponents() {
        return 3;
    }

    public int getPCSType() {
        return ColorSpace.TYPE_RGB;
    }
}
