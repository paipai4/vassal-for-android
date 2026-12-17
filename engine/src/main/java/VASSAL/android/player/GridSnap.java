package VASSAL.android.player;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Snapping math ported/adapted from VASSAL's HexGrid, RegionGrid, SquareGrid and ZonedGrid.
 */
public final class GridSnap {
    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String ALPHABETIC_MATCH = "-?(?:A+|B+|C+|D+|E+|F+|G+|H+|I+|J+|K+|L+|M+|N+|O+|P+|Q+|R+|S+|T+|U+|V+|W+|X+|Y+|Z+)";

    private GridSnap() {
    }

    /** Even-odd point-in-polygon test; null/empty polygon contains everything. */
    public static boolean pointInPolygon(float[] poly, float x, float y) {
        if (poly == null || poly.length < 6) {
            return true;
        }
        boolean inside = false;
        int n = poly.length / 2;
        for (int i = 0, j = n - 1; i < n; j = i++) {
            float xi = poly[i * 2];
            float yi = poly[i * 2 + 1];
            float xj = poly[j * 2];
            float yj = poly[j * 2 + 1];
            if (((yi > y) != (yj > y)) && (x < (xj - xi) * (y - yi) / (yj - yi) + xi)) {
                inside = !inside;
            }
        }
        return inside;
    }

    /**
     * Nearest hex centre, matching HexGrid.hexPoint():
     * columns at ox + nx*dx; even columns at oy + ny*dy, odd columns shifted by +dy/2.
     * When sideways=true the input and output coordinate axes are swapped.
     */
    public static float[] snapHex(GridArea g, float x, float y) {
        if (g == null || !g.snapTo) {
            return new float[]{x, y};
        }
        double dx = g.dx > 0 ? g.dx : 100.0;
        double dy = g.dy > 0 ? g.dy : 100.0;
        double px = g.sideways ? y : x;
        double py = g.sideways ? x : y;
        double ox = g.ox;
        double oy = g.oy;
        int nx0 = (int) Math.round((px - ox) / dx);
        double best = Double.MAX_VALUE;
        int bx = (int) px;
        int by = (int) py;
        for (int nx = nx0 - 2; nx <= nx0 + 2; nx++) {
            boolean odd = (nx % 2 != 0);
            int half = odd ? (int) (dy / 2.0) : 0;
            double baseY = oy + half;
            int ny0 = (int) Math.round((py - baseY) / dy);
            for (int ny = ny0 - 1; ny <= ny0 + 1; ny++) {
                int cx = (int) (dx * nx + ox);
                int cy = (int) (dy * ny + baseY);
                double ddx = px - cx;
                double ddy = py - cy;
                double d = ddx * ddx + ddy * ddy;
                if (d < best) {
                    best = d;
                    bx = cx;
                    by = cy;
                }
            }
        }
        if (g.sideways) {
            return new float[]{by, bx};
        }
        return new float[]{bx, by};
    }

    /** Nearest region origin point (VASSAL RegionGrid.doSnap). */
    public static float[] snapRegion(GridArea g, float x, float y) {
        if (g == null || !g.snapTo || g.regions.isEmpty()) {
            return new float[]{x, y};
        }
        double best = Double.MAX_VALUE;
        float bx = x;
        float by = y;
        for (float[] r : g.regions) {
            double dx = x - r[0];
            double dy = y - r[1];
            double d = dx * dx + dy * dy;
            if (d < best) {
                best = d;
                bx = r[0];
                by = r[1];
            }
        }
        return new float[]{bx, by};
    }

    /** Nearest square-grid point, ported from VASSAL SquareGrid.snapTo(). */
    public static float[] snapSquare(GridArea g, float x, float y) {
        if (g == null || !g.snapTo) {
            return new float[]{x, y};
        }
        double dx = g.dx > 0 ? g.dx : 48.0;
        double dy = g.dy > 0 ? g.dy : 48.0;
        double ox = g.ox;
        double oy = g.oy;
        double offsetX = x - ox;
        double offsetY = y - oy;
        int nx = (int) Math.round(offsetX / (0.5 * dx));
        int ny = (int) Math.round(offsetY / (0.5 * dy));
        if (!g.cornersLegal || !g.edgesLegal) {
            if (g.cornersLegal) {
                if (ny % 2 == 0) {
                    nx = 2 * (int) Math.round(offsetX / dx);
                } else {
                    nx = 1 + 2 * (int) Math.round(offsetX / dx - 0.5);
                }
            } else if (g.edgesLegal) {
                if (ny % 2 == 0) {
                    if (nx % 2 == 0) {
                        nx = 2 * (int) Math.round(offsetX / dx);
                    }
                } else {
                    nx = 2 * (int) Math.round(offsetX / dx);
                }
            } else {
                nx = 2 * (int) Math.round(offsetX / dx);
                ny = 2 * (int) Math.round(offsetY / dy);
            }
        }
        float sx = (float) (ox + Math.round(nx * dx / 2.0));
        float sy = (float) (oy + Math.round(ny * dy / 2.0));
        return new float[]{sx, sy};
    }

    private static String matchingPattern(char type, int leading) {
        if (type == 'A') {
            return ALPHABETIC_MATCH;
        }
        return "-?[0-9]{" + (leading + 1) + ",}";
    }

    private static int parseGridName(String name, char type) {
        if (name == null) return 0;
        if (type == 'A') {
            int value = 0;
            int index = 0;
            boolean negative = false;
            if (name.startsWith("-")) {
                negative = true;
                index++;
            }
            while (index < name.length() && Character.isUpperCase(name.charAt(index))) {
                if (index < name.length() - 1) {
                    value += 26;
                } else {
                    value += ALPHABET.indexOf(name.charAt(index));
                }
                index++;
            }
            return negative ? -value : value;
        }
        try {
            return Integer.parseInt(name.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String gridName(int value, char type, int leading) {
        String sign = value < 0 ? "-" : "";
        int v = Math.abs(value);
        if (type == 'A') {
            String out = sign;
            int rem = v;
            do {
                out += ALPHABET.charAt(rem % 26);
                rem -= 26;
            } while (rem >= 0);
            return out;
        }
        StringBuilder sb = new StringBuilder(sign);
        int lead = leading;
        while (lead > 0 && v < Math.pow(10.0, lead--)) {
            sb.append('0');
        }
        sb.append(v);
        return sb.toString();
    }

    /**
     * Resolve a grid location such as "A1" / "0101" using the VASSAL
     * RegularGridNumbering / HexGridNumbering / SquareGridNumbering rules.
     */
    public static float[] gridLocation(GridArea g, String location, float boardW, float boardH) {
        if (g == null || !g.hasNumbering || location == null) return null;
        String fmt = g.locationFormat == null || g.locationFormat.isEmpty() ? "$gridLocation$" : g.locationFormat;
        StringBuilder regex = new StringBuilder();
        int colGroup = 0, rowGroup = 0, groupCount = 0;
        int i = 0;
        while (i < fmt.length()) {
            int d = fmt.indexOf('$', i);
            if (d < 0) {
                if (i < fmt.length()) regex.append(Pattern.quote(fmt.substring(i)));
                break;
            }
            if (d > i) regex.append(Pattern.quote(fmt.substring(i, d)));
            int d2 = fmt.indexOf('$', d + 1);
            if (d2 < 0) {
                regex.append(Pattern.quote(fmt.substring(d)));
                break;
            }
            String prop = fmt.substring(d + 1, d2);
            if ("gridLocation".equals(prop)) {
                if (g.numFirst == 'H') {
                    regex.append('(').append(matchingPattern(g.hNumType, g.hLeading)).append(')');
                    colGroup = ++groupCount;
                    if (g.numSep != null && !g.numSep.isEmpty()) regex.append(Pattern.quote(g.numSep));
                    regex.append('(').append(matchingPattern(g.vNumType, g.vLeading)).append(')');
                    rowGroup = ++groupCount;
                } else {
                    regex.append('(').append(matchingPattern(g.vNumType, g.vLeading)).append(')');
                    rowGroup = ++groupCount;
                    if (g.numSep != null && !g.numSep.isEmpty()) regex.append(Pattern.quote(g.numSep));
                    regex.append('(').append(matchingPattern(g.hNumType, g.hLeading)).append(')');
                    colGroup = ++groupCount;
                }
            } else if ("row".equals(prop)) {
                regex.append('(').append(matchingPattern(g.vNumType, g.vLeading)).append(')');
                rowGroup = ++groupCount;
            } else if ("column".equals(prop)) {
                regex.append('(').append(matchingPattern(g.hNumType, g.hLeading)).append(')');
                colGroup = ++groupCount;
            }
            i = d2 + 1;
        }
        if (regex.length() == 0 || colGroup == 0 || rowGroup == 0) return null;
        try {
            Matcher m = Pattern.compile(regex.toString()).matcher(location.trim());
            if (!m.matches()) return null;
            String rowName = m.group(rowGroup);
            String colName = m.group(colGroup);
            int row = parseGridName(rowName, g.vNumType);
            int col = parseGridName(colName, g.hNumType);
            int baseCol = col - g.hOff;
            int baseRow = row - g.vOff;
            if (g.numOblique && g.sideways) {
                baseRow -= (baseCol - 1) / 2;
            }
            return gridCenter(g, baseCol, baseRow, boardW, boardH);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /**
     * Resolve a VASSAL location string on a Board (ZonedGrid zones + parent/Regional grids,
     * matching ZonedGrid.getLocation / Zone.getLocation). Returns local board coordinates
     * or null when not found.
     */
    public static float[] resolveBoardLocation(VmodModule.BoardDef bd, String location, float bw, float bh) {
        if (bd == null || location == null) return null;
        String loc = location.trim();
        if (loc.isEmpty()) return null;
        if (bd.zoneInfos != null) {
            for (VmodModule.ZoneInfo zi : bd.zoneInfos) {
                if (zi == null) continue;
                GridArea g = null;
                if (bd.zones != null && zi.name != null) {
                    for (GridArea a : bd.zones) {
                        if (a != null && zi.name.equals(a.name)) {
                            g = a;
                            break;
                        }
                    }
                }
                if (g == null) g = bd.backgroundGrid;
                float[] p = resolveZoneLocation(zi, g, loc, bw, bh);
                if (p != null && (zi.path == null || zi.path.length < 6 || pointInPolygon(zi.path, p[0], p[1]))) {
                    return p;
                }
            }
        }
        return resolveGridLocation(bd.backgroundGrid, loc, bw, bh);
    }

    private static float[] resolveZoneLocation(VmodModule.ZoneInfo zi, GridArea grid,
                                               String loc, float bw, float bh) {
        String fmt = zi.locationFormat == null || zi.locationFormat.isEmpty() ? "$name$" : zi.locationFormat;
        if ("$name$".equals(fmt)) {
            if (!loc.equals(zi.name)) return null;
            if (zi.path != null && zi.path.length >= 6) {
                return new float[]{zi.cx, zi.cy};
            }
            return new float[]{0f, 0f};
        }
        if ("$gridLocation$".equals(fmt)) {
            return resolveGridLocation(grid, loc, bw, bh);
        }
        StringBuilder regex = new StringBuilder();
        int groupCount = 0;
        int gridGroup = 0;
        int i = 0;
        while (i < fmt.length()) {
            int d = fmt.indexOf('$', i);
            if (d < 0) {
                regex.append(Pattern.quote(fmt.substring(i)));
                break;
            }
            if (d > i) regex.append(Pattern.quote(fmt.substring(i, d)));
            int d2 = fmt.indexOf('$', d + 1);
            if (d2 < 0) {
                regex.append(Pattern.quote(fmt.substring(d)));
                break;
            }
            String prop = fmt.substring(d + 1, d2);
            if ("name".equals(prop)) {
                regex.append(Pattern.quote(zi.name == null ? "" : zi.name));
            } else if ("gridLocation".equals(prop)) {
                regex.append("(.+)");
                gridGroup = ++groupCount;
            } else {
                regex.append(Pattern.quote(fmt.substring(d, d2 + 1)));
            }
            i = d2 + 1;
        }
        try {
            Matcher m = Pattern.compile(regex.toString()).matcher(loc);
            if (!m.matches()) return null;
            if (gridGroup > 0) {
                return resolveGridLocation(grid, m.group(gridGroup), bw, bh);
            }
            if (zi.path != null && zi.path.length >= 6) {
                return new float[]{zi.cx, zi.cy};
            }
            return new float[]{0f, 0f};
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private static float[] resolveGridLocation(GridArea g, String loc, float bw, float bh) {
        if (g == null || loc == null || loc.isEmpty()) return null;
        if (g.gridType == GridArea.TYPE_REGION) {
            if (g.regionNames != null && g.regions != null) {
                for (int i = 0; i < g.regionNames.size() && i < g.regions.size(); i++) {
                    if (loc.equals(g.regionNames.get(i))) {
                        float[] r = g.regions.get(i);
                        return r == null ? null : new float[]{r[0], r[1]};
                    }
                }
            }
            return null;
        }
        if (g.hasNumbering) {
            return gridLocation(g, loc, bw, bh);
        }
        return null;
    }

    public static String gridLocationName(GridArea g, float x, float y, float boardW, float boardH) {
        if (g == null || !g.hasNumbering) return null;
        int[] cr = gridCoord(g, x, y, boardW, boardH);
        if (cr == null) return null;
        int col = cr[0];
        int row = cr[1];
        String gridLoc;
        if (g.numFirst == 'H') {
            gridLoc = gridName(col + g.hOff, g.hNumType, g.hLeading) + g.numSep
                + gridName(row + g.vOff, g.vNumType, g.vLeading);
        } else {
            gridLoc = gridName(row + g.vOff, g.vNumType, g.vLeading) + g.numSep
                + gridName(col + g.hOff, g.hNumType, g.hLeading);
        }
        String fmt = g.locationFormat == null || g.locationFormat.isEmpty() ? "$gridLocation$" : g.locationFormat;
        return fmt.replace("$gridLocation$", gridLoc);
    }

    private static float[] gridCenter(GridArea g, int col, int row, float boardW, float boardH) {
        if (g.gridType == GridArea.TYPE_SQUARE) {
            int maxRows = (int) Math.floor(boardH / Math.max(1.0, g.dy) + 0.5);
            int maxCols = (int) Math.floor(boardW / Math.max(1.0, g.dx) + 0.5);
            if (g.vDescending) row = maxRows - row;
            if (g.hDescending) col = maxCols - col;
            return new float[]{(float) (col * g.dx + g.ox), (float) (row * g.dy + g.oy)};
        }
        if (g.gridType == GridArea.TYPE_HEX) {
            if (g.numStagger) {
                if (g.sideways) {
                    if (col % 2 != 0) {
                        if (g.hDescending) row++;
                        else row--;
                    }
                } else if (col % 2 != 0) {
                    if (g.vDescending) row++;
                    else row--;
                }
            }
            int maxRows = (int) Math.floor(boardH / Math.max(1.0, g.dx) + 0.5);
            int maxCols = (int) Math.floor(boardW / Math.max(1.0, g.dy) + 0.5);
            if (g.sideways) {
                if (g.vDescending) col = maxRows - col;
                if (g.hDescending) row = maxCols - row;
            } else {
                if (g.hDescending) col = maxCols - col;
                if (g.vDescending) row = maxRows - row;
            }
            double px = col * g.dx + g.ox;
            double py = (int) (col % 2 == 0 ? row * g.dy : row * g.dy + g.dy / 2.0) + g.oy;
            if (g.sideways) {
                return new float[]{(float) py, (float) px};
            }
            return new float[]{(float) px, (float) py};
        }
        return null;
    }

    private static int[] gridCoord(GridArea g, float x, float y, float boardW, float boardH) {
        if (g.gridType == GridArea.TYPE_SQUARE) {
            int col = (int) Math.floor((x - g.ox) / Math.max(1e-6, g.dx) + 0.5);
            int row = (int) ((y - g.oy) / Math.max(1e-6, g.dy) + 0.5);
            int maxRows = (int) Math.floor(boardH / Math.max(1.0, g.dy) + 0.5);
            int maxCols = (int) Math.floor(boardW / Math.max(1.0, g.dx) + 0.5);
            if (g.hDescending) col = maxCols - col;
            if (g.vDescending) row = maxRows - row;
            return new int[]{col, row};
        }
        if (g.gridType == GridArea.TYPE_HEX) {
            double px = g.sideways ? y : x;
            double py = g.sideways ? x : y;
            int rawCol = (int) Math.floor((px - g.ox) / Math.max(1e-6, g.dx) + 0.5);
            int rawRow;
            if (rawCol % 2 == 0) {
                rawRow = (int) Math.round((py - g.oy) / Math.max(1e-6, g.dy));
            } else {
                rawRow = (int) Math.round((py - g.oy - g.dy / 2.0) / Math.max(1e-6, g.dy));
            }
            int col = rawCol;
            int row = rawRow;
            int maxRows = (int) Math.floor(boardH / Math.max(1.0, g.dx) + 0.5);
            int maxCols = (int) Math.floor(boardW / Math.max(1.0, g.dy) + 0.5);
            if (g.sideways) {
                if (g.vDescending) col = maxRows - col;
                if (g.hDescending) row = maxCols - row;
            } else {
                if (g.hDescending) col = maxCols - col;
                if (g.vDescending) row = maxRows - row;
            }
            if (g.numStagger) {
                if (g.sideways) {
                    if (rawCol % 2 != 0) {
                        if (g.hDescending) row--;
                        else row++;
                    }
                } else if (rawCol % 2 != 0) {
                    if (g.vDescending) row--;
                    else row++;
                }
            }
            if (g.numOblique && g.sideways) {
                // afk.ObliqueHexGridNumbering: super.getRow + (super.getColumn - 1) / 2
                row += (col - 1) / 2;
            }
            return new int[]{col, row};
        }
        return null;
    }

    /** Grid range between two local board points (HexGrid / SquareGrid). */
    public static int rangeArea(GridArea g, float x1, float y1, float x2, float y2) {
        if (g == null) return 0;
        if (g.gridType == GridArea.TYPE_SQUARE) {
            double dx = g.dx > 0 ? g.dx : 48.0;
            double dy = g.dy > 0 ? g.dy : 48.0;
            int ddx = (int) Math.floor((x2 - x1) / dx + 0.5);
            int ddy = (int) Math.floor((y2 - y1) / dy + 0.5);
            if (g.squareManhattan) return Math.abs(ddx) + Math.abs(ddy);
            return Math.max(Math.abs(ddx), Math.abs(ddy));
        }
        if (g.gridType == GridArea.TYPE_HEX) {
            double dx = g.dx > 0 ? g.dx : 100.0;
            double dy = g.dy > 0 ? g.dy : 100.0;
            double ax = g.sideways ? y1 : x1;
            double ay = g.sideways ? x1 : y1;
            double bx = g.sideways ? y2 : x2;
            double by = g.sideways ? y2 : y2;
            bx = g.sideways ? y2 : x2;
            by = g.sideways ? x2 : y2;
            int[] a = hexOffset(g, ax, ay, dx, dy);
            int[] b = hexOffset(g, bx, by, dx, dy);
            int ac = a[0], ar = a[1], bc = b[0], br = b[1];
            int az = ar - (ac - (ac & 1)) / 2;
            int bz = br - (bc - (bc & 1)) / 2;
            int axq = ac, bxq = bc;
            int ayq = -axq - az, byq = -bxq - bz;
            return Math.max(Math.abs(axq - bxq),
                Math.max(Math.abs(ayq - byq), Math.abs(az - bz)));
        }
        return 0;
    }

    private static int[] hexOffset(GridArea g, double px, double py, double dx, double dy) {
        int col = (int) Math.floor((px - g.ox) / dx + 0.5);
        double off = (col % 2 == 0) ? 0 : dy / 2.0;
        int row = (int) Math.round((py - g.oy - off) / dy);
        return new int[]{col, row};
    }

    public static float[] snapArea(GridArea g, float x, float y) {
        if (g == null) {
            return null;
        }
        if (g.gridType == GridArea.TYPE_HEX) {
            return snapHex(g, x, y);
        }
        if (g.gridType == GridArea.TYPE_REGION) {
            return snapRegion(g, x, y);
        }
        if (g.gridType == GridArea.TYPE_SQUARE) {
            return snapSquare(g, x, y);
        }
        return null;
    }
}
