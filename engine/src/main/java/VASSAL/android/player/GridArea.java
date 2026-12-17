package VASSAL.android.player;

import java.util.ArrayList;
import java.util.List;

/**
 * One snap grid attached to a board: either a whole-board background grid
 * or a zone polygon carrying its own HexGrid / RegionGrid.
 */
public class GridArea {
    public static final int TYPE_NONE = 0;
    public static final int TYPE_HEX = 1;
    public static final int TYPE_REGION = 2;
    public static final int TYPE_SQUARE = 3;

    /** Zone polygon as {x0,y0,x1,y1,...}; null means the whole board. */
    public float[] polygon;
    public String name = "";
    public int gridType = TYPE_NONE;

    // HexGrid parameters (from VASSAL HexGrid).
    public double dx = 100.0;
    public double dy = 100.0;
    public double ox = 0.0;
    public double oy = 0.0;
    public boolean sideways;
    public boolean terrainGrid;
    public boolean snapTo = true;
    public boolean edgesLegal;
    public boolean cornersLegal;
    public boolean squareManhattan;

    // GridNumbering parameters (RegularGridNumbering / HexGridNumbering / SquareGridNumbering).
    public boolean hasNumbering;
    public boolean numOblique;
    public char numFirst = 'H';
    public String numSep = "";
    public char hNumType = 'N';
    public char vNumType = 'N';
    public int hLeading = 1;
    public int vLeading = 1;
    public int hOff = 0;
    public int vOff = 0;
    public boolean hDescending;
    public boolean vDescending;
    public boolean numStagger = true;
    public boolean numVisible;
    public int numFontSize = 9;
    public int numColor = 0xFF000000;
    public String locationFormat = "$gridLocation$";
    public boolean useHighlight;
    public String highlightProperty = "";

    // RegionGrid origins {x, y}.
    public final List<float[]> regions = new ArrayList<>();
    public final List<String> regionNames = new ArrayList<>();

    public boolean hasGrid() {
        if (gridType == TYPE_HEX) {
            return snapTo;
        }
        if (gridType == TYPE_REGION) {
            return snapTo && !regions.isEmpty();
        }
        if (gridType == TYPE_SQUARE) {
            return snapTo;
        }
        return false;
    }

    public boolean containsPoint(float x, float y) {
        return GridSnap.pointInPolygon(polygon, x, y);
    }
}
