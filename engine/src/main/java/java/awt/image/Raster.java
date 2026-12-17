package java.awt.image;

import java.awt.Rectangle;

public class Raster {
    protected int width;
    protected int height;
    protected int minX;
    protected int minY;
    protected int sampleModelTranslateX;
    protected int sampleModelTranslateY;
    protected DataBuffer dataBuffer;
    protected SampleModel sampleModel;

    protected Raster(SampleModel sampleModel, DataBuffer dataBuffer, int width, int height, int minX, int minY) {
        this.sampleModel = sampleModel;
        this.dataBuffer = dataBuffer;
        this.width = width;
        this.height = height;
        this.minX = minX;
        this.minY = minY;
    }

    public Raster() {
        this(new SampleModel(1, 1), new DataBufferInt(1), 1, 1, 0, 0);
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getMinX() { return minX; }
    public int getMinY() { return minY; }
    public Rectangle getBounds() { return new Rectangle(minX, minY, width, height); }
    public DataBuffer getDataBuffer() { return dataBuffer; }
    public SampleModel getSampleModel() { return sampleModel; }
    public int getNumBands() { return sampleModel == null ? 4 : sampleModel.getNumBands(); }
    public int getNumDataElements() { return sampleModel == null ? 4 : sampleModel.getNumDataElements(); }
    public Object getDataElements(int x, int y, Object outData) { return outData; }
    public int[] getPixel(int x, int y, int[] iArray) { return iArray == null ? new int[4] : iArray; }
    public int[] getPixels(int x, int y, int w, int h, int[] iArray) { return iArray == null ? new int[w * h * 4] : iArray; }
    public void setPixel(int x, int y, int[] iArray) { }
    public void setPixels(int x, int y, int w, int h, int[] iArray) { }
}
