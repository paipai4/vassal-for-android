package java.awt.image;

public interface WritableRenderedImage extends RenderedImage {
    void addTileObserver(TileObserver to);
    void removeTileObserver(TileObserver to);
    WritableRaster getWritableTile(int tileX, int tileY);
    void releaseWritableTile(int tileX, int tileY);
    boolean isTileWritable(int tileX, int tileY);
    java.awt.Point[] getWritableTileIndices();
    boolean hasTileWriters();
    void setData(Raster r);
}
