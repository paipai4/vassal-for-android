package java.awt.image;

public class SampleModel {
    private final int width;
    private final int height;

    public SampleModel(int width, int height) {
        this.width = width;
        this.height = height;
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getNumBands() { return 4; }
    public int getNumDataElements() { return 4; }
    public int getDataType() { return DataBuffer.TYPE_INT; }
    public int getTransferType() { return DataBuffer.TYPE_INT; }
}
