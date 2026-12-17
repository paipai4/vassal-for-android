package org.vassalengine.android;

import android.graphics.Path;
import VASSAL.android.player.GPiece;
import VASSAL.android.player.GridArea;
import VASSAL.android.player.TerrainModel;
import VASSAL.android.player.Trait;
import VASSAL.android.player.VmodModule;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Native port of the terrain.TerrainMapShader graph-search rules used by AVL.
 * Rule classes: avl.AvlMapShaderSupply / Movement / Strategic / Reinforcement / Command.
 */
final class TerrainShaderEngine {
    private TerrainShaderEngine() {
    }

    static final class GridCtx {
        VmodModule.MapDef map;
        VmodModule.BoardDef board;
        TerrainModel.GridGeom geom;
        float left;
        float top;
        long hexAt(float wx, float wy) {
            return geom.hexAt(wx - left, wy - top);
        }
        float[] centerWorld(int col, int row) {
            float[] c = geom.center(col, row);
            return new float[]{left + c[0], top + c[1]};
        }
    }

    static final class Cost {
        long from;
        boolean hasFrom;
        boolean mayContinue;
        double pointsLeft;
        boolean traceOnly;
        String flag;

        int compareTo(Cost o) {
            if (o == null) return -1;
            int r = compareBool(mayContinue, o.mayContinue);
            if (r != 0) return r;
            r = compareBool(traceOnly, o.traceOnly);
            if (r != 0) return r;
            return -Double.compare(pointsLeft, o.pointsLeft);
        }

        private static int compareBool(boolean a, boolean b) {
            if (a) return b ? 0 : -1;
            return b ? 1 : 0;
        }
    }

    static boolean supports(VmodModule.MapShaderDef s) {
        return s != null && s.terrainShader && s.rulesClass != null && !s.rulesClass.isEmpty();
    }

    static GridCtx findGrid(BoardView view, VmodModule.MapDef md) {
        if (view == null || md == null) return null;
        for (VmodModule.BoardDef bd : md.boards) {
            if (bd == null) continue;
            GridArea g = null;
            if (bd.backgroundGrid != null && bd.backgroundGrid.terrainGrid) g = bd.backgroundGrid;
            if (g == null) {
                for (GridArea z : bd.zones) {
                    if (z != null && z.terrainGrid) { g = z; break; }
                }
            }
            if (g == null) continue;
            float[] rect = view.rulesBoardRect(md, bd);
            GridCtx ctx = new GridCtx();
            ctx.map = md;
            ctx.board = bd;
            ctx.left = rect[0];
            ctx.top = rect[1];
            ctx.geom = new TerrainModel.GridGeom();
            ctx.geom.dx = g.dx;
            ctx.geom.dy = g.dy;
            ctx.geom.ox = g.ox;
            ctx.geom.oy = g.oy;
            ctx.geom.sideways = g.sideways;
            ctx.geom.boardW = rect[2];
            ctx.geom.boardH = rect[3];
            ctx.geom.boardName = bd.name;
            return ctx;
        }
        return null;
    }

    static Set<Long> computeHexes(BoardView view, VmodModule.MapDef md, VmodModule.MapShaderDef s,
                                  GPiece decoratorPiece) {
        Set<Long> out = new HashSet<>();
        if (!supports(s) || view == null || md == null) return out;
        GridCtx grid = findGrid(view, md);
        if (grid == null || view.rulesModule() == null) return out;
        VmodModule module = view.rulesModule();
        String cls = s.rulesClass;
        String params = s.rulesParams == null ? "" : s.rulesParams;
        String[] pp = params.isEmpty() ? new String[0] : params.split(";");
        int turnNumber = turnNumber(view, module);
        String boardName = grid.board.name == null ? "" : grid.board.name;

        List<GPiece> main = view.rulesPiecesForMap("Main");
        if (main == null) main = new ArrayList<>();

        Map<Long, Map<String, Cost>> selected = new HashMap<>();
        boolean isSupply = cls.endsWith(".AvlMapShaderSupply") || cls.equals("AvlMapShaderSupply");
        boolean isMovement = cls.endsWith(".AvlMapShaderMovement") || cls.equals("AvlMapShaderMovement");
        boolean isStrategic = cls.endsWith(".AvlMapShaderStrategic") || cls.equals("AvlMapShaderStrategic");
        boolean isReinf = cls.endsWith(".AvlMapShaderReinforcement") || cls.equals("AvlMapShaderReinforcement");
        boolean isCommand = cls.endsWith(".AvlMapShaderCommand") || cls.equals("AvlMapShaderCommand");
        if (!isSupply && !isMovement && !isStrategic && !isReinf && !isCommand) return out;

        Set<Long> occupiedByFriend = new HashSet<>();
        Set<Long> occupiedByEnemy = new HashSet<>();
        Set<Long> inEnemyZOC = new HashSet<>();
        long startHex = 0;
        boolean hasStart = false;
        double pool = 0;

        if (isSupply) {
            if (pp.length >= 3) {
                // Supply params: tagName;enemySide;friendlySide
                for (GPiece p : main) {
                    if (p == null) continue;
                    if (!view.rulesMatches(p, "CurrentMap=Main&&CurrentBoard=" + boardName + "&&Side=" + pp[2])) continue;
                    if (onBoard(grid, p)) occupiedByFriend.add(grid.hexAt(p.x, p.y));
                }
                for (GPiece p : main) {
                    if (p == null) continue;
                    if (!view.rulesMatches(p, "CurrentMap=Main&&CurrentBoard=" + boardName + "&&Side=" + pp[1])) continue;
                    if (onBoard(grid, p)) occupiedByEnemy.add(grid.hexAt(p.x, p.y));
                }
                buildEnemyZOC(grid, module, view, main, boardName, pp[1], inEnemyZOC);
                Set<Long> sources = module.terrain.hexesWithAttribute(boardName, pp[0], "true");
                for (long h : sources) {
                    if (supplyCanEnter(module, boardName, h, occupiedByFriend, occupiedByEnemy, inEnemyZOC)) {
                        Cost c = new Cost();
                        c.hasFrom = false;
                        c.mayContinue = true;
                        c.pointsLeft = 1.0;
                        c.traceOnly = false;
                        c.flag = null;
                        addCost(selected, h, c);
                    }
                }
            }
        } else if (isReinf) {
            if (pp.length >= 2) {
                for (GPiece p : main) {
                    if (p == null) continue;
                    if (!view.rulesMatches(p, "CurrentMap=Main&&CurrentBoard=" + boardName + "&&Side=" + pp[1])) continue;
                    if (onBoard(grid, p)) occupiedByEnemy.add(grid.hexAt(p.x, p.y));
                }
                buildEnemyZOC(grid, module, view, main, boardName, pp[1], inEnemyZOC);
                Set<Long> sources = module.terrain.hexesWithAttribute(boardName, pp[0], "true");
                for (long h : sources) {
                    if (reinfCanEnter(module, boardName, h, occupiedByEnemy, inEnemyZOC)) {
                        Cost c = new Cost();
                        c.hasFrom = false;
                        c.mayContinue = true;
                        c.pointsLeft = 1.0;
                        c.traceOnly = false;
                        c.flag = null;
                        addCost(selected, h, c);
                    }
                }
            }
        } else {
            if (decoratorPiece == null) return out;
            String side = pp.length > 0 ? pp[0] : "";
            if (!side.isEmpty()) {
                for (GPiece p : main) {
                    if (p == null) continue;
                    if (!view.rulesMatches(p, "CurrentMap=Main&&CurrentBoard=" + boardName + "&&Side=" + side)) continue;
                    if (onBoard(grid, p)) occupiedByEnemy.add(grid.hexAt(p.x, p.y));
                }
                buildEnemyZOC(grid, module, view, main, boardName, side, inEnemyZOC);
            }
            if (!onBoard(grid, decoratorPiece)) return out;
            startHex = grid.hexAt(decoratorPiece.x, decoratorPiece.y);
            hasStart = true;
            String propName = isCommand ? "Range" : "MP";
            String v = view.rulesTextProperty(decoratorPiece, propName);
            if (v == null) v = decoratorPiece.getProperty(propName);
            try {
                pool = v == null ? 0.0 : Double.parseDouble(v.trim());
            } catch (Exception e) {
                pool = 0.0;
            }
            Cost c = new Cost();
            c.hasFrom = false;
            c.mayContinue = true;
            c.pointsLeft = pool;
            c.traceOnly = false;
            c.flag = null;
            addCost(selected, startHex, c);
        }

        if (selected.isEmpty()) return out;

        Set<Long> check = new HashSet<>(selected.keySet());
        Set<Long> next = new HashSet<>();
        boolean breakSearch = false;
        int guard = 0;
        while (!check.isEmpty() && guard++ < 200000) {
            for (long hex : check) {
                Map<String, Cost> cm = selected.get(hex);
                if (cm == null) continue;
                long[] neighbors = grid.geom.neighbors(hex);
                for (Cost pc : new ArrayList<>(cm.values())) {
                    for (long nb : neighbors) {
                        if (pc.hasFrom && nb == pc.from) continue;
                        Cost nc = crossCost(cls, module, grid, turnNumber, hex, nb, pc, startHex,
                            pool, occupiedByFriend, occupiedByEnemy, inEnemyZOC);
                        if (nc == null || !nc.mayContinue || nc.pointsLeft < 0.0) continue;
                        if (!addCost(selected, nb, nc)) continue;
                        if (nc.pointsLeft > 0.0) next.add(nb);
                    }
                }
            }
            Set<Long> sw = check;
            check = next;
            next = sw;
            next.clear();
        }

        // Only the supply rule uses the decorator piece as a path destination; desktop
        // returns null destination for the other rule classes.
        if (isSupply && decoratorPiece != null && onBoard(grid, decoratorPiece)) {
            long dest = grid.hexAt(decoratorPiece.x, decoratorPiece.y);
            Map<String, Cost> dm = selected.get(dest);
            if (dm == null) return out;
            Cost best = dm.get(null);
            if (best == null) return out;
            String flag = best.flag;
            long hr = dest;
            boolean has = true;
            int loop = 0;
            while (has && loop++ < 200000) {
                Map<String, Cost> hm = selected.get(hr);
                Cost c = hm == null ? null : hm.get(flag);
                if (c != null) {
                    if (!c.traceOnly) out.add(hr);
                    if (c.hasFrom) {
                        hr = c.from;
                    } else {
                        has = false;
                    }
                } else {
                    has = false;
                }
            }
            return out;
        }
        for (Map.Entry<Long, Map<String, Cost>> en : selected.entrySet()) {
            Cost c = en.getValue().get(null);
            if (c != null && !c.traceOnly) out.add(en.getKey());
        }
        return out;
    }

    private static boolean onBoard(GridCtx grid, GPiece p) {
        if (p == null) return false;
        float lx = p.x - grid.left;
        float ly = p.y - grid.top;
        return lx >= -grid.geom.dx && ly >= -grid.geom.dy
            && lx <= grid.geom.boardW + grid.geom.dx && ly <= grid.geom.boardH + grid.geom.dy;
    }

    private static void buildEnemyZOC(GridCtx grid, VmodModule module, BoardView view,
                                      List<GPiece> main, String boardName, String side,
                                      Set<Long> inEnemyZOC) {
        String board = grid.board == null || grid.board.name == null ? "" : grid.board.name;
        for (GPiece p : main) {
            if (p == null) continue;
            if (!view.rulesMatches(p, "CurrentMap=Main&&CurrentBoard=" + board + "&&Side=" + side)) continue;
            if (!onBoard(grid, p)) continue;
            String type = view.rulesTextProperty(p, "Type");
            if (type == null || !"Unit".equals(String.valueOf(type))) continue;
            long hex = grid.hexAt(p.x, p.y);
            long[] ns = module.terrain == null ? new long[0] : grid.geom.neighbors(hex);
            for (long nb : ns) {
                if ("Impassable".equals(module.terrain.edgeTerrain(boardName, hex, nb))) continue;
                inEnemyZOC.add(nb);
            }
        }
    }

    private static boolean supplyCanEnter(VmodModule module, String board, long to,
                                           Set<Long> occupiedByFriend, Set<Long> occupiedByEnemy,
                                           Set<Long> inEnemyZOC) {
        if ("Water".equals(module.terrain.hexTerrain(board, to))) return false;
        if (occupiedByEnemy.contains(to)) return false;
        return !inEnemyZOC.contains(to) || occupiedByFriend.contains(to);
    }

    private static boolean reinfCanEnter(VmodModule module, String board, long to,
                                          Set<Long> occupiedByEnemy, Set<Long> inEnemyZOC) {
        if ("Water".equals(module.terrain.hexTerrain(board, to))) return false;
        if (occupiedByEnemy.contains(to)) return false;
        return !inEnemyZOC.contains(to);
    }

    private static boolean isAny(String s, String... vals) {
        if (s == null) return false;
        for (String v : vals) if (s.equals(v)) return true;
        return false;
    }

    private static boolean bridgeLine(String lt) {
        return isAny(lt, "Railroad", "Road", "RoadAndRail");
    }

    private static boolean railLine(String lt) {
        return isAny(lt, "Railroad", "RoadAndRail");
    }

    private static Cost makeCost(long from, boolean hasFrom, boolean mayContinue, double points,
                                  boolean traceOnly, String flag) {
        Cost c = new Cost();
        c.from = from;
        c.hasFrom = hasFrom;
        c.mayContinue = mayContinue;
        c.pointsLeft = points;
        c.traceOnly = traceOnly;
        c.flag = flag;
        return c;
    }

    private static Cost crossCost(String cls, VmodModule module, GridCtx grid, int turnNumber,
                                  long from, long to, Cost current, long startHex, double pool,
                                  Set<Long> occupiedByFriend, Set<Long> occupiedByEnemy,
                                  Set<Long> inEnemyZOC) {
        String board = grid.board == null || grid.board.name == null ? "" : grid.board.name;
        String tt = module.terrain.hexTerrain(board, to);
        String et = module.terrain.edgeTerrain(board, from, to);
        String lt = module.terrain.lineTerrain(board, from, to);
        boolean isSupply = cls.endsWith(".AvlMapShaderSupply") || cls.equals("AvlMapShaderSupply");
        boolean isMovement = cls.endsWith(".AvlMapShaderMovement") || cls.equals("AvlMapShaderMovement");
        boolean isStrategic = cls.endsWith(".AvlMapShaderStrategic") || cls.equals("AvlMapShaderStrategic");
        boolean isReinf = cls.endsWith(".AvlMapShaderReinforcement") || cls.equals("AvlMapShaderReinforcement");
        boolean isCommand = cls.endsWith(".AvlMapShaderCommand") || cls.equals("AvlMapShaderCommand");

        if (isSupply) {
            if ("Impassable".equals(et)) return makeCost(from, true, false, 0, false, null);
            if ("StalingradPocket".equals(et)) {
                if (turnNumber < 5) return makeCost(from, true, false, 0, false, null);
            } else if ("River".equals(et) && !bridgeLine(lt)) {
                return makeCost(from, true, false, 0, false, null);
            }
            if (!supplyCanEnter(module, board, to, occupiedByFriend, occupiedByEnemy, inEnemyZOC)) {
                return makeCost(from, true, false, 0, false, null);
            }
            return makeCost(from, true, true, 1.0, false, null);
        }
        if (isReinf) {
            if (!railLine(lt)) return makeCost(from, true, false, 0, false, null);
            if ("Impassable".equals(et)) return makeCost(from, true, false, 0, false, null);
            if ("StalingradPocket".equals(et) && turnNumber < 5) {
                return makeCost(from, true, false, 0, false, null);
            }
            if (!reinfCanEnter(module, board, to, occupiedByEnemy, inEnemyZOC)) {
                return makeCost(from, true, false, 0, false, null);
            }
            return makeCost(from, true, true, 1.0, false, null);
        }
        if (isMovement) {
            double cost = 1.0;
            boolean fromZOC = inEnemyZOC.contains(from);
            boolean toZOC = inEnemyZOC.contains(to);
            boolean bridge = bridgeLine(lt);
            if (fromZOC) cost += 2.0;
            if (toZOC) cost += 2.0;
            if ("Water".equals(tt)) return makeCost(from, true, false, 0, false, null);
            if (occupiedByEnemy.contains(to)) return makeCost(from, true, false, 0, false, null);
            if ("Impassable".equals(et)) return makeCost(from, true, false, 0, false, null);
            if ("StalingradPocket".equals(et)) {
                if (turnNumber < 5) return makeCost(from, true, false, 0, false, null);
            } else if ("MinorRiver".equals(et)) {
                if (!bridge) cost += 1.0;
            } else if ("River".equals(et)) {
                if (fromZOC && toZOC) return makeCost(from, true, false, 0, false, null);
                if (!bridge) {
                    if (from == startHex) {
                        cost = current.pointsLeft;
                    } else {
                        return makeCost(from, true, false, 0, false, null);
                    }
                }
            }
            return makeCost(from, true, true, current.pointsLeft - cost, false, null);
        }
        if (isStrategic) {
            if (inEnemyZOC.contains(from)) return makeCost(from, true, false, 0, false, null);
            if (!isAny(lt, "Road", "RoadAndRail")) return makeCost(from, true, false, 0, false, null);
            if ("Impassable".equals(et)) return makeCost(from, true, false, 0, false, null);
            if ("StalingradPocket".equals(et) && turnNumber < 5) {
                return makeCost(from, true, false, 0, false, null);
            }
            if ("Water".equals(tt)) return makeCost(from, true, false, 0, false, null);
            if (occupiedByEnemy.contains(to)) return makeCost(from, true, false, 0, false, null);
            if (inEnemyZOC.contains(to)) return makeCost(from, true, false, 0, false, null);
            return makeCost(from, true, true, current.pointsLeft - 0.5, false, null);
        }
        if (isCommand) {
            if ("Impassable".equals(et)) return makeCost(from, true, false, 0, false, null);
            if ("River".equals(et) && !bridgeLine(lt)) {
                return makeCost(from, true, true, 0.0, false, null);
            }
            if ("Water".equals(tt)) return makeCost(from, true, false, 0, false, null);
            return makeCost(from, true, true, current.pointsLeft - 1.0, false, null);
        }
        return null;
    }

    private static boolean addCost(Map<Long, Map<String, Cost>> selected, long hex, Cost cost) {
        Map<String, Cost> m = selected.get(hex);
        if (m == null) {
            m = new HashMap<>();
            selected.put(hex, m);
        }
        Cost old = m.get(cost.flag);
        if (old == null || cost.compareTo(old) < 0) {
            m.put(cost.flag, cost);
            return true;
        }
        return false;
    }

    /** World-space shaded polygon for the selected terrain hexes. */
    static Path buildPath(BoardView view, VmodModule.MapDef md, VmodModule.MapShaderDef s, GPiece decoratorPiece) {
        GridCtx grid = findGrid(view, md);
        if (grid == null) return null;
        Set<Long> hexes = computeHexes(view, md, s, decoratorPiece);
        if (hexes.isEmpty()) return null;
        Path p = new Path();
        for (long k : hexes) {
            int c = TerrainModel.keyCol(k), r = TerrainModel.keyRow(k);
            float[] center = grid.centerWorld(c, r);
            addPolygon(p, grid.geom, c, r, center[0], center[1]);
        }
        return p;
    }

    private static void addPolygon(Path path, TerrainModel.GridGeom g, int col, int row, float wx, float wy) {
        float[] pts = hexPolygonPoints(g, wx, wy);
        path.moveTo(pts[0], pts[1]);
        for (int i = 2; i < pts.length; i += 2) path.lineTo(pts[i], pts[i + 1]);
        path.close();
    }

    /** Exact VASSAL HexGrid.getSingleHexShape corners (relative to world center). */
    static float[] hexPolygonPoints(TerrainModel.GridGeom g, float cx, float cy) {
        float x = g.sideways ? cy : cx;
        float y = g.sideways ? cx : cy;
        float dx = (float) g.dx, dy = (float) g.dy;
        float r = 2f * dx / 3f;
        float[] p = {
            x - r, y,
            x - r / 2f, y - dy / 2f,
            x + r / 2f + 1f, y - dy / 2f,
            x + r + 1f, y,
            x + r / 2f + 1f, y + dy / 2f + 1f,
            x - r / 2f, y + dy / 2f + 1f
        };
        if (g.sideways) {
            for (int i = 0; i < p.length; i += 2) {
                float t = p[i]; p[i] = p[i + 1]; p[i + 1] = t;
            }
        }
        return p;
    }

    /** AVL turn number taken from the Turn map marker's region location (1: Dec 17th...). */
    static int turnNumber(BoardView view, VmodModule module) {
        if (view == null || module == null) return 0;
        VmodModule.MapDef turnMap = module.findMap("Turn");
        if (turnMap == null) return 0;
        List<GPiece> list = view.rulesPiecesForMap("Turn");
        if (list == null) return 0;
        GPiece marker = null;
        for (GPiece p : list) {
            if (p == null) continue;
            String img = "";
            String common = "";
            for (Trait t : p.traits) {
                if ("piece".equals(t.kind)) {
                    img = t.imageName == null ? "" : t.imageName;
                    common = t.commonName == null ? "" : t.commonName;
                }
            }
            if (img.contains("marker-gameturn") || "marker-gameturn".equals(common)) {
                marker = p;
                break;
            }
        }
        if (marker == null) return 0;
        float[] rect = view.rulesBoardRect(turnMap, turnMap.boards.isEmpty() ? null : turnMap.boards.get(0));
        float lx = marker.x - rect[0];
        float ly = marker.y - rect[1];
        VmodModule.BoardDef bd = turnMap.boards.isEmpty() ? null : turnMap.boards.get(0);
        if (bd != null) {
            int bestTurn = 0;
            double bestD = Double.MAX_VALUE;
            for (GridArea z : bd.zones) {
                if (z == null || z.gridType != GridArea.TYPE_REGION) continue;
                if (z.polygon != null && z.polygon.length >= 6 && !z.containsPoint(lx, ly)) continue;
                for (int i = 0; i < z.regions.size() && i < z.regionNames.size(); i++) {
                    float[] o = z.regions.get(i);
                    double d = Math.hypot(lx - o[0], ly - o[1]);
                    if (d < bestD) {
                        bestD = d;
                        String name = z.regionNames.get(i);
                        bestTurn = parseLeadingInt(name);
                    }
                }
            }
            if (bestTurn > 0) return bestTurn;
        }
        // Fallback: grid/region location text of the marker.
        return 0;
    }

    private static int parseLeadingInt(String s) {
        if (s == null) return 0;
        int i = 0;
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
        int start = i;
        while (i < s.length() && Character.isDigit(s.charAt(i))) i++;
        if (i <= start) return 0;
        try {
            return Integer.parseInt(s.substring(start, i));
        } catch (Exception e) {
            return 0;
        }
    }
}
