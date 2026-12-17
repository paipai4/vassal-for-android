package java.awt.color;

public abstract class ColorSpace implements java.io.Serializable {
    private static final long serialVersionUID = -435298581807789390L;
    public static final int TYPE_XYZ = 0;
    public static final int TYPE_Lab = 1;
    public static final int TYPE_Luv = 2;
    public static final int TYPE_YCbCr = 3;
    public static final int TYPE_Yxy = 4;
    public static final int TYPE_RGB = 5;
    public static final int TYPE_GRAY = 6;
    public static final int TYPE_HSV = 7;
    private final int type;
    private final int numComponents;

    protected ColorSpace(int type, int numcomponents) {
        this.type = type;
        this.numComponents = numcomponents;
    }

    public int getType() { return type; }
    public int getNumComponents() { return numComponents; }
    public String getName(int idx) { return "Unknown"; }
    public boolean isCS_sRGB() { return false; }
    public static ColorSpace getInstance(int colorspace) { return new ColorSpace(colorspace, 3) {}; }
    public float[] toRGB(float[] colorvalue) { return colorvalue; }
    public float[] fromRGB(float[] rgbvalue) { return rgbvalue; }
}
