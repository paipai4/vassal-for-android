package VASSAL.android.player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Native model for the third-party terrain.* VASSAL extension used by AVL and Rsr.
 * Parses terrain definitions from buildFile XML and terrainMaps/<board>.txt files
 * (lines: h,<col>,<row>,<name> / e,<c1>,<r1>,<c2>,<r2>,<name> /
 *  l,<c1>,<r1>,<c2>,<r2>,<name> / a,<col>,<row>,<name>,<value>).
 */
public final class TerrainModel {
    public static final String NO_TERRAIN = "No Terrain";
    public static final String NULL_TERRAIN = "NULL_TERRAIN";
    public static final String NULL_EDGE = "NULL_EDGE";
    public static final String NULL_LINE = "NULL_LINE";
    public static final String NULL_ATTRIBUTE = "NULL_ATTRIBUTE";

    public static final class LineDef {
        public String name = "";
        public int color = 0xFF000000;
        public String style = "Plain";
        public int width = 6;
    }

    public static final class AttrDef {
        public String name = "";
        public int color = 0xFF000000;
        public String type = "true or false";
        public final List<String> values = new ArrayList<>();
        public String defaultValue = "";
    }

    public static final class BoardData {
        public final Map<Long, String> hex = new HashMap<>();
        /** Canonical unordered edge pair -> terrain name. */
        public final Map<String, String> edge = new HashMap<>();
        /** Canonical unordered line pair -> terrain name. */
        public final Map<String, String> line = new HashMap<>();
        /** "col,row,name" -> value. */
        public final Map<String, String> attr = new HashMap<>();
    }

    public final Map<String, Integer> hexColors = new HashMap<>();
    public final Map<String, Integer> edgeColors = new HashMap<>();
    public final Map<String, LineDef> lineDefs = new HashMap<>();
    public final Map<String, AttrDef> attrDefs = new HashMap<>();
    private final Map<String, BoardData> boards = new HashMap<>();
    private final Map<String, int[]> bounds = new HashMap<>();

    public int[] boardBounds(String boardName) {
        int[] b = bounds.get(boardName == null ? "" : boardName);
        return b == null ? new int[]{0, 0} : b;
    }

    private void expandBounds(String boardName, int c, int r) {
        int[] b = bounds.get(boardName);
        if (b == null) { b = new int[]{0, 0}; bounds.put(boardName, b); }
        if (c > b[0]) b[0] = c;
        if (r > b[1]) b[1] = r;
    }

    private static String local(Element e) {
        if (e == null) return "";
        String t = e.getTagName();
        int i = t.lastIndexOf('.');
        return i >= 0 ? t.substring(i + 1) : t;
    }

    private static int parseColor(String v, int def) {
        if (v == null || v.trim().isEmpty()) return def;
        String s = v.trim();
        if (s.indexOf(',') < 0) {
            try {
                String hex = s.startsWith("#") ? s.substring(1) : s;
                if (hex.length() == 6) return 0xFF000000 | Integer.parseInt(hex, 16);
                if (hex.length() == 8) return (int) Long.parseLong(hex, 16);
            } catch (Exception ignored) {
            }
            return def;
        }
        String[] p = s.split(",");
        if (p.length < 3) return def;
        try {
            int r = Integer.parseInt(p[0].trim());
            int g = Integer.parseInt(p[1].trim());
            int b = Integer.parseInt(p[2].trim());
            return 0xFF000000 | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
        } catch (Exception e) {
            return def;
        }
    }

    /** Reads terrain definition elements anywhere in the module buildFile. */
    public void parseDefinitions(Element root) {
        if (root == null) return;
        String tag = local(root);
        if ("HexTerrain".equals(tag)) {
            String name = root.getAttribute("name");
            if (!name.isEmpty()) hexColors.put(name, parseColor(root.getAttribute("color"), 0xFF888888));
        } else if ("EdgeTerrain".equals(tag)) {
            String name = root.getAttribute("name");
            if (!name.isEmpty()) edgeColors.put(name, parseColor(root.getAttribute("color"), 0xFF888888));
        } else if ("LineTerrain".equals(tag)) {
            String name = root.getAttribute("name");
            if (!name.isEmpty()) {
                LineDef d = new LineDef();
                d.name = name;
                d.color = parseColor(root.getAttribute("color"), 0xFF000000);
                String st = root.getAttribute("style");
                if (st != null && !st.isEmpty()) d.style = st;
                try {
                    String w = root.getAttribute("width");
                    if (w != null && !w.trim().isEmpty()) d.width = Integer.parseInt(w.trim());
                } catch (Exception ignored) {
                }
                lineDefs.put(name, d);
            }
        } else if ("AttributeTerrain".equals(tag) || "HexAttributeTerrain".equals(tag)) {
            String name = root.getAttribute("name");
            if (!name.isEmpty()) {
                AttrDef d = new AttrDef();
                d.name = name;
                d.color = parseColor(root.getAttribute("color"), 0xFF888888);
                String ty = root.getAttribute("type");
                if (ty != null && !ty.isEmpty()) d.type = ty;
                d.defaultValue = root.getAttribute("default");
                String list = root.getAttribute("list");
                if (list != null && !list.isEmpty()) {
                    for (String s : Seq.split(list, ',')) {
                        if (s != null && !s.isEmpty()) d.values.add(s);
                    }
                }
                attrDefs.put(name, d);
            }
        }
        NodeList kids = root.getChildNodes();
        for (int i = 0; i < kids.getLength(); i++) {
            Node n = kids.item(i);
            if (n instanceof Element) parseDefinitions((Element) n);
        }
    }

    public BoardData board(String boardName) {
        String k = boardName == null ? "" : boardName;
        BoardData d = boards.get(k);
        if (d == null) {
            d = new BoardData();
            boards.put(k, d);
        }
        return d;
    }

    public void loadTerrainText(String boardName, String text) {
        if (boardName == null || boardName.isEmpty() || text == null || text.isEmpty()) return;
        BoardData bd = board(boardName);
        String[] lines = text.split("\\r?\\n");
        for (String raw : lines) {
            if (raw == null) continue;
            String line = raw.trim();
            if (line.isEmpty()) continue;
            Seq.Decoder d = new Seq.Decoder(line, ',');
            if (!d.hasMoreTokens()) continue;
            String kind = d.nextToken("");
            if ("h".equals(kind)) {
                int c = d.nextInt(0), r = d.nextInt(0);
                String name = d.nextToken(NO_TERRAIN);
                if (hexColors.containsKey(name)) { bd.hex.put(hexKey(c, r), name); expandBounds(boardName, c, r); }
            } else if ("e".equals(kind)) {
                int c1 = d.nextInt(0), r1 = d.nextInt(0), c2 = d.nextInt(0), r2 = d.nextInt(0);
                String name = d.nextToken(NO_TERRAIN);
                if (edgeColors.containsKey(name)) {
                    bd.edge.put(pairKey(c1, r1, c2, r2), name);
                    expandBounds(boardName, c1, r1); expandBounds(boardName, c2, r2);
                }
            } else if ("l".equals(kind)) {
                int c1 = d.nextInt(0), r1 = d.nextInt(0), c2 = d.nextInt(0), r2 = d.nextInt(0);
                String name = d.nextToken(NO_TERRAIN);
                if (lineDefs.containsKey(name)) {
                    bd.line.put(pairKey(c1, r1, c2, r2), name);
                    expandBounds(boardName, c1, r1); expandBounds(boardName, c2, r2);
                }
            } else if ("a".equals(kind)) {
                int c = d.nextInt(0), r = d.nextInt(0);
                String name = d.nextToken("");
                String val = d.nextToken("");
                if (attrDefs.containsKey(name) && !val.isEmpty()) {
                    bd.attr.put(attrKey(c, r, name), val);
                    expandBounds(boardName, c, r);
                }
            }
        }
    }

    public boolean hasAnyData() {
        for (BoardData d : boards.values()) {
            if (!d.hex.isEmpty() || !d.edge.isEmpty() || !d.line.isEmpty() || !d.attr.isEmpty()) return true;
        }
        return false;
    }

    public static long hexKey(int c, int r) {
        return (((long) c) << 32) | (r & 0xffffffffL);
    }

    public static int keyCol(long k) {
        return (int) (k >> 32);
    }

    public static int keyRow(long k) {
        return (int) k;
    }

    public static String pairKey(int c1, int r1, int c2, int r2) {
        if (c1 > c2 || (c1 == c2 && r1 > r2)) {
            int tc = c1, tr = r1;
            c1 = c2;
            r1 = r2;
            c2 = tc;
            r2 = tr;
        }
        return c1 + "," + r1 + "," + c2 + "," + r2;
    }

    public static String attrKey(int c, int r, String name) {
        return c + "," + r + "," + (name == null ? "" : name);
    }

    public String hexTerrain(String boardName, long key) {
        BoardData bd = boards.get(boardName == null ? "" : boardName);
        String s = bd == null ? null : bd.hex.get(key);
        return s == null ? NULL_TERRAIN : s;
    }

    public String edgeTerrain(String boardName, long from, long to) {
        BoardData bd = boards.get(boardName == null ? "" : boardName);
        if (bd == null) return NULL_EDGE;
        String s = bd.edge.get(pairKey(keyCol(from), keyRow(from), keyCol(to), keyRow(to)));
        return s == null ? NULL_EDGE : s;
    }

    public String lineTerrain(String boardName, long from, long to) {
        BoardData bd = boards.get(boardName == null ? "" : boardName);
        if (bd == null) return NULL_LINE;
        String s = bd.line.get(pairKey(keyCol(from), keyRow(from), keyCol(to), keyRow(to)));
        return s == null ? NULL_LINE : s;
    }

    public String attributeValue(String boardName, long hex, String name) {
        BoardData bd = boards.get(boardName == null ? "" : boardName);
        if (bd == null) return NULL_ATTRIBUTE;
        String s = bd.attr.get(attrKey(keyCol(hex), keyRow(hex), name));
        if (s != null) return s;
        AttrDef d = attrDefs.get(name);
        return d == null ? NULL_ATTRIBUTE : d.defaultValue;
    }

    /** All hexes in board terrain map that carry attribute name==value. */
    public Set<Long> hexesWithAttribute(String boardName, String name, String value) {
        Set<Long> out = new HashSet<>();
        BoardData bd = boards.get(boardName == null ? "" : boardName);
        if (bd == null || name == null) return out;
        String suffix = "," + name;
        for (Map.Entry<String, String> en : bd.attr.entrySet()) {
            String k = en.getKey();
            if (k == null || !k.endsWith(suffix)) continue;
            if (value != null && !value.equals(en.getValue())) continue;
            String[] p = k.split(",");
            if (p.length < 3) continue;
            try {
                out.add(hexKey(Integer.parseInt(p[0]), Integer.parseInt(p[1])));
            } catch (Exception ignored) {
            }
        }
        return out;
    }

    /** Geometry matching terrain.TerrainHexGrid (including its sideways coordinate rules). */
    public static final class GridGeom {
        public double dx = 54.15;
        public double dy = 61.8;
        public double ox = 0;
        public double oy = 0;
        public boolean sideways;
        public float boardW = 0;
        public float boardH = 0;
        public String boardName = "";

        public long hexAt(float localX, float localY) {
            double px = sideways ? localY : localX;
            double py = sideways ? localX : localY;
            int rawCol = (int) Math.floor((px - ox) / Math.max(1e-6, dx) + 0.5);
            int rawRow;
            if (Math.floorMod(rawCol, 2) == 0) {
                rawRow = (int) Math.round((py - oy) / Math.max(1e-6, dy));
            } else {
                rawRow = (int) Math.round((py - oy - dy / 2.0) / Math.max(1e-6, dy));
            }
            int col = sideways ? rawRow : rawCol;
            int row = sideways ? rawCol : rawRow;
            return hexKey(col, row);
        }

        /** Center in local board coordinates; mirrors terrain.TerrainHexGrid.getHexCenter. */
        public float[] center(int column, int row) {
            if (sideways) {
                float x = (float) (oy + dy * column + (Math.floorMod(row, 2) == 0 ? 0 : dy / 2.0));
                float y = (float) (ox + dx * row);
                return new float[]{x, y};
            }
            float x = (float) (ox + dx * column);
            float y = (float) (oy + dy * row + (Math.floorMod(column, 2) == 0 ? 0 : dy / 2.0));
            return new float[]{x, y};
        }

        public int maxRows() {
            float span = sideways ? boardH : boardW;
            return (int) Math.floor(span / Math.max(1e-6, dx) + 0.5);
        }

        public int maxColumns() {
            float span = sideways ? boardW : boardH;
            return (int) Math.floor(span / Math.max(1e-6, dy) + 0.5);
        }

        /** Six neighbours in TerrainHexGrid order, filtered like addHexWithNulls/addHex. */
        public long[] neighbors(long key) {
            int c = keyCol(key), r = keyRow(key);
            int maxC = maxColumns() + 1;
            int maxR = maxRows() + 1;
            int[][] offs;
            if (sideways) {
                if (Math.floorMod(r, 2) == 0) {
                    offs = new int[][]{{-1, -1}, {0, -1}, {-1, 0}, {1, 0}, {-1, 1}, {0, 1}};
                } else {
                    offs = new int[][]{{0, -1}, {1, -1}, {-1, 0}, {1, 0}, {0, 1}, {1, 1}};
                }
            } else if (Math.floorMod(c, 2) == 0) {
                offs = new int[][]{{-1, -1}, {0, -1}, {1, -1}, {-1, 0}, {0, 1}, {1, 0}};
            } else {
                offs = new int[][]{{-1, 0}, {0, -1}, {1, 0}, {-1, 1}, {0, 1}, {1, 1}};
            }
            long[] out = new long[6];
            int n = 0;
            for (int[] o : offs) {
                int nc = c + o[0], nr = r + o[1];
                if (nc >= -1 && nc <= maxC && nr >= -1 && nr <= maxR) {
                    out[n++] = hexKey(nc, nr);
                }
            }
            if (n == 0) return new long[0];
            long[] trimmed = n == 6 ? out : new long[n];
            if (n != 6) System.arraycopy(out, 0, trimmed, 0, n);
            return trimmed;
        }

        /** Hex polygon in local board coordinates used for shading selected hexes. */
        public void addHexPolygon(android.graphics.Path path, int column, int row) {
            float[] c = center(column, row);
            float x = sideways ? c[1] : c[0];
            float y = sideways ? c[0] : c[1];
            float r = (float) (2.0 * dx / 3.0);
            float h2 = (float) (dy / 2.0);
            float[] p = {
                x - r, y,
                x - r / 2f, y - h2,
                x + r / 2f + 1f, y - h2,
                x + r + 1f, y,
                x + r / 2f + 1f, y + h2 + 1f,
                x - r / 2f, y + h2 + 1f
            };
            if (sideways) {
                for (int i = 0; i < p.length; i += 2) {
                    float t = p[i]; p[i] = p[i + 1]; p[i + 1] = t;
                }
            }
            path.moveTo(p[0], p[1]);
            for (int i = 2; i < p.length; i += 2) path.lineTo(p[i], p[i + 1]);
            path.close();
        }

        private float hdWidth() {
            return (float) (dx / 2.0);
        }
    }
}
