package java.awt.image;

import java.awt.Rectangle;
import java.awt.image.ColorModel;
import java.awt.image.SampleModel;
import java.awt.image.WritableRaster;
import java.util.Vector;

public interface RenderedImage {
    Vector<RenderedImage> getSources();
    Object getProperty(String name);
    String[] getPropertyNames();
    ColorModel getColorModel();
    SampleModel getSampleModel();
    int getWidth();
    int getHeight();
    int getMinX();
    int getMinY();
    WritableRaster copyData(WritableRaster raster);
    Raster getData();
    Raster getData(Rectangle rect);
    int getTileWidth();
    int getTileHeight();
    int getTileGridXOffset();
    int getTileGridYOffset();
    int getMinTileX();
    int getMinTileY();
    int getNumXTiles();
    int getNumYTiles();
    int getMaxTileX();
    int getMaxTileY();
    Raster getTile(int tileX, int tileY);
}
