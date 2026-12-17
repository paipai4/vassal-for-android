package VASSAL.android.player;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Native rules engine for Rsr-v408 (Red Star Rising).
 *
 * Ports the gameplay core of rsr.RsrAdvance / RsrAdvanceBase:
 * day/turn and phase part progression (Supply, Axis Reinforcement, Axis
 * Movement, Axis Combat, Soviet Combat, Soviet Reinforcement, Soviet Movement,
 * German Tank Movement, Administrative), the 10x10 combat results table,
 * step loss/elimination/retreat/advance state, German depot / Axis HQ /
 * Soviet HQ supply graphs, reinforcement and breakdown/buildup/incorporate
 * boxes, overstack limits, VP totals and the 11 RsrButton actions.
 */
public final class RsrEngine {
    public static final String[] PHASE_NAMES = {
        "Supply", "Axis Reinforcement", "Axis Movement", "Axis Combat",
        "Soviet Combat", "Soviet Reinforcement", "Soviet Movement",
        "German Tank Movement", "Administrative"
    };
    private static final int[] PHASE_PARTS = {1, 1, 4, 1, 1, 1, 5, 3, 6};
    private static final String[] PHASE_OWNER = {
        "Axis", "Axis", "Axis", "Axis", "Soviet", "Soviet", "Soviet", "Axis", "Soviet"
    };
    /** RSR combat results table: column 0..9 (1:3 .. 9:1), die row 0..9. */
    private static final String[][] COMBAT_TABLE = {
        {"AE", "AE", "A2", "A2", "A1", "NE", "AE", "AE", "2/1", "1/1"},
        {"A2", "A2", "A1", "A1", "NE", "D1", "1/1", "2/1", "1/-", "1/1"},
        {"A2", "A1", "A1", "NE", "D1", "D1", "1/1", "1/-", "1/1", "1/1"},
        {"A1", "A1", "NE", "NE", "D1", "D1", "1/1", "1/-", "1/1", "1/1"},
        {"A1", "A1", "NE", "D1", "D1", "D2", "1/1", "1/1", "1/1", "1/2"},
        {"A1", "NE", "D1", "D1", "D2", "D2", "1/1", "1/1", "1/2", "1/2"},
        {"NE", "D1", "D1", "D2", "D2", "D3", "1/1", "1/2", "1/3", "1/3"},
        {"D1", "D1", "D2", "D2", "D3", "D3", "1/2", "1/2", "1/3", "DE"},
        {"D1", "D2", "D2", "D3", "D3", "DE", "1/2", "1/3", "DE", "DE"},
        {"D2", "D3", "D3", "DE", "DE", "DE", "1/3", "DE", "DE", "DE"}
    };
    private static final String[] OFFBOARD_GERMAN_BOX = {"German Breakdown & Buildup Box", "German Breakdown & Buildup Box"};
    private static final String[] OFFBOARD_ELIM_AXIS = {"Axis Permanently Eliminated Units Box", "Axis Permanently Eliminated Units Box"};
    private static final String[] OFFBOARD_ELIM_SOVIET = {"Soviet Permanently Eliminated Units Box", "Soviet Permanently Eliminated Units Box"};

    public final VmodModule module;
    private TerrainModel.GridGeom grid;
    private String boardName = "Main Board";
    private float boardW;
    private float boardH;
    private final String[] localGlobal = new String[31];
    private int localPhaseIndex = 0;
    private int breakdownMode = 0;

    public RsrEngine(VmodModule module) {
        this.module = module;
        for (int i = 0; i < localGlobal.length; i++) localGlobal[i] = "";
        localGlobal[1] = "6";
    }

    public static boolean isRsrModule(VmodModule m) {
        if (m == null) return false;
        if (m.rsrButtons != null && !m.rsrButtons.isEmpty()) return true;
        for (VmodModule.PalettePiece pp : m.palette) {
            if (pp != null && pp.pieceDef != null && pp.pieceDef.contains("RsrTrait;")) return true;
        }
        return false;
    }

    private void configure() {
        if (grid != null || module == null) return;
        VmodModule.MapDef main = module.findMap("Main Map");
        if (main == null) main = module.getMainMap();
        if (main == null) return;
        VmodModule.BoardDef bd = null;
        for (VmodModule.BoardDef b : main.boards) {
            if (b == null) continue;
            if ("Main Board".equals(b.name)) { bd = b; break; }
            if (bd == null && b.backgroundGrid != null && b.backgroundGrid.terrainGrid) bd = b;
        }
        if (bd == null && !main.boards.isEmpty()) bd = main.boards.get(0);
        if (bd == null) return;
        boardName = bd.name == null ? "Main Board" : bd.name;
        GridArea g = bd.backgroundGrid;
        if (g == null) {
            for (GridArea z : bd.zones) if (z != null && z.terrainGrid) { g = z; break; }
        }
        if (g == null) return;
        grid = new TerrainModel.GridGeom();
        grid.dx = g.dx; grid.dy = g.dy; grid.ox = g.ox; grid.oy = g.oy;
        grid.sideways = g.sideways;
        int[] sz = module.images == null || bd.image == null ? null : module.images.size(bd.image);
        boardW = sz != null ? sz[0] : 0;
        boardH = sz != null ? sz[1] : 0;
        if (boardW <= 0 || boardH <= 0) {
            int[] bb = module.terrain == null ? null : module.terrain.boardBounds(boardName);
            int maxC = bb == null || bb.length < 2 ? 60 : bb[0];
            int maxR = bb == null || bb.length < 2 ? 96 : bb[1];
            if (g.sideways) {
                boardW = (float) ((maxC + 2) * g.dy);
                boardH = (float) ((maxR + 2) * g.dx);
            } else {
                boardW = (float) ((maxC + 2) * g.dx);
                boardH = (float) ((maxR + 2) * g.dy);
            }
        }
        grid.boardW = boardW; grid.boardH = boardH; grid.boardName = boardName;
    }

    public TerrainModel.GridGeom gridGeom() {
        configure();
        return grid;
    }

    public String terrainBoardName() {
        configure();
        return boardName;
    }

    private static String mapName(GPiece p) {
        Trait b = p == null ? null : p.basic();
        return b == null || b.mapName == null ? "" : b.mapName;
    }

    private long hexOf(GPiece p) {
        configure();
        if (grid == null || p == null) return Long.MIN_VALUE;
        return grid.hexAt(p.x, p.y);
    }

    private String prop(GPiece p, String key) {
        if (p == null || key == null) return "";
        String v = p.getProperty(key);
        return v == null ? "" : v;
    }

    private int intProp(GPiece p, String key, int def) {
        try { return Integer.parseInt(prop(p, key).trim()); } catch (Exception e) { return def; }
    }

    private double dblProp(GPiece p, String key, double def) {
        try { return Double.parseDouble(prop(p, key).trim()); } catch (Exception e) { return def; }
    }

    private Trait rsrTrait(GPiece p) {
        if (p == null) return null;
        for (Trait t : p.traits) if (t != null && t.rsrTrait) return t;
        return null;
    }

    private Trait rsrGlobal(GPiece p) {
        if (p == null) return null;
        for (Trait t : p.traits) if (t != null && t.rsrGlobal) return t;
        return null;
    }

    private Trait rsrGlobalTrait(List<GPiece> all) {
        if (all != null) {
            for (GPiece p : all) {
                if (p == null) continue;
                Trait t = rsrGlobal(p);
                if (t != null) return t;
            }
        }
        return null;
    }

    private String[] globalState(List<GPiece> all) {
        Trait t = rsrGlobalTrait(all);
        if (t != null) {
            if (t.rsrState == null) t.rsrState = new String[31];
            if (t.rsrState.length < 31) {
                String[] n = new String[31];
                for (int i = 0; i < 31; i++) n[i] = i < t.rsrState.length ? t.rsrState[i] : "";
                t.rsrState = n;
            }
            return t.rsrState;
        }
        return localGlobal;
    }

    private String gGet(List<GPiece> all, int idx, String def) {
        String[] s = globalState(all);
        if (idx < 0 || idx >= s.length) return def;
        String v = s[idx];
        return v == null || v.isEmpty() ? def : v;
    }

    private int gInt(List<GPiece> all, int idx, int def) {
        return parseInt(gGet(all, idx, String.valueOf(def)), def);
    }

    private void gSet(List<GPiece> all, int idx, String value) {
        if (idx < 0 || idx >= 31) return;
        String[] s = globalState(all);
        s[idx] = value == null ? "" : value;
        Trait t = rsrGlobalTrait(all);
        if (t != null && t.rsrState != null && idx < t.rsrState.length) {
            t.rsrState[idx] = s[idx];
        }
    }

    private void gSet(List<GPiece> all, int idx, int value) {
        gSet(all, idx, String.valueOf(value));
    }

    private static final String[] RSR_TRAIT_KEYS = {
        "Steps", "CurrentStep", "SupplyLevel", "Isolated", "StrengthID", "MovementLeft",
        "StartHex", "MoveIndex", "HlLoss", "HlAction", "HlMovement", "CombatAttacker",
        "CombatDefender", "CombatHex", "CombatLost", "CombatRetreating", "CombatAdvancing",
        "CombatAttacked", "Placed", "Moved", "DisplayStrength", "DisplayedAttack",
        "DisplayedDefence", "Reorganized", "CombatFired", "Repositioning",
        "CombatOverstackRetreating"
    };

    private static int traitKeyIndex(String key) {
        if (key == null) return -1;
        for (int i = 0; i < RSR_TRAIT_KEYS.length; i++) if (RSR_TRAIT_KEYS[i].equals(key)) return i;
        if ("DisplayedDefense".equals(key)) return 22;
        return -1;
    }

    private int tInt(GPiece p, int idx, int def) {
        Trait rt = rsrTrait(p);
        if (rt == null) return def;
        if (rt.rsrState == null || idx < 0 || idx >= rt.rsrState.length) return def;
        String v = rt.rsrState[idx];
        return v == null || v.isEmpty() ? def : parseInt(v, def);
    }

    private void tSet(GPiece p, int idx, int value) {
        Trait rt = rsrTrait(p);
        if (rt == null) return;
        if (rt.rsrState == null) rt.rsrState = new String[27];
        if (rt.rsrState.length < 27) {
            String[] n = new String[27];
            for (int i = 0; i < 27; i++) n[i] = i < rt.rsrState.length ? rt.rsrState[i] : "";
            rt.rsrState = n;
        }
        rt.rsrState[idx] = String.valueOf(value);
        // Keep mark traits (if the module also mirrors a counter property as a
        // Marker) in sync so filters see the same value.
        for (Trait t : p.traits) {
            if (t == null || !"mark".equals(t.kind)) continue;
            for (int i = 0; i < t.markerKeys.length && i < t.markerValues.length; i++) {
                if (RSR_TRAIT_KEYS[idx].equals(t.markerKeys[i])) {
                    t.markerValues[i] = String.valueOf(value);
                }
            }
        }
    }

    private void tSetStr(GPiece p, int idx, String value) {
        Trait rt = rsrTrait(p);
        if (rt == null) return;
        if (rt.rsrState == null) rt.rsrState = new String[27];
        if (rt.rsrState.length < 27) {
            String[] n = new String[27];
            for (int i = 0; i < 27; i++) n[i] = i < rt.rsrState.length ? rt.rsrState[i] : "";
            rt.rsrState = n;
        }
        rt.rsrState[idx] = value == null ? "" : value;
    }

    private void tSetProp(GPiece p, String key, int value) {
        int idx = traitKeyIndex(key);
        if (idx >= 0) {
            tSet(p, idx, value);
            return;
        }
        // Non-RsrTrait properties (SupplyMode etc.) live in Markers or DynamicProperties.
        for (Trait t : p.traits) {
            if (t == null) continue;
            if ("mark".equals(t.kind)) {
                for (int i = 0; i < t.markerKeys.length && i < t.markerValues.length; i++) {
                    if (key.equals(t.markerKeys[i])) { t.markerValues[i] = String.valueOf(value); return; }
                }
            } else if ("PROP".equals(t.kind) && key.equals(t.dynKey)) {
                t.dynValue = String.valueOf(value);
                return;
            }
        }
        // Add a marker property as a fallback (works with getProperty and filters).
        Trait mark = new Trait();
        mark.kind = "mark";
        mark.markerKeys = new String[]{key};
        mark.markerValues = new String[]{String.valueOf(value)};
        p.traits.add(mark);
    }

    private void tSetPropStr(GPiece p, String key, String value) {
        for (Trait t : p.traits) {
            if (t == null) continue;
            if ("mark".equals(t.kind)) {
                for (int i = 0; i < t.markerKeys.length && i < t.markerValues.length; i++) {
                    if (key.equals(t.markerKeys[i])) { t.markerValues[i] = value == null ? "" : value; return; }
                }
            } else if ("PROP".equals(t.kind) && key.equals(t.dynKey)) {
                t.dynValue = value == null ? "" : value;
                return;
            }
        }
        Trait mark = new Trait();
        mark.kind = "mark";
        mark.markerKeys = new String[]{key};
        mark.markerValues = new String[]{value == null ? "" : value};
        p.traits.add(mark);
    }

    private GPiece findNamed(List<GPiece> all, String map, String name) {
        if (all == null) return null;
        for (GPiece p : all) {
            if (p == null) continue;
            if (map != null && !map.equals(mapName(p))) continue;
            Trait basic = p.basic();
            if (basic != null && (name.equals(basic.commonName) || name.equals(basic.imageName))) return p;
            if (name.equals(p.getName())) return p;
        }
        return null;
    }

    // ---------------- Terrain / map helpers ----------------

    private String hexTerrain(long hex) {
        configure();
        if (module == null || module.terrain == null) return TerrainModel.NULL_TERRAIN;
        return module.terrain.hexTerrain(boardName, hex);
    }

    private String edgeTerrain(long from, long to) {
        configure();
        if (module == null || module.terrain == null) return TerrainModel.NULL_EDGE;
        return module.terrain.edgeTerrain(boardName, from, to);
    }

    private String lineTerrain(long from, long to) {
        configure();
        if (module == null || module.terrain == null) return TerrainModel.NULL_LINE;
        return module.terrain.lineTerrain(boardName, from, to);
    }

    private static boolean isAny(String s, String... vals) {
        if (s == null) return false;
        for (String v : vals) if (s.equals(v)) return true;
        return false;
    }

    private static boolean isRail(String lt) {
        return isAny(lt, "Railroad", "ChongarCauseway", "Chongar Causeway", "FrozenSurface");
    }

    private boolean isRiver(String et) {
        return et != null && et.contains("River") && !et.contains("Minor");
    }

    private boolean isMinorRiver(String et) {
        return et != null && et.contains("MinorRiver");
    }

    private boolean isMajorRiver(String et) {
        return et != null && (et.contains("MajorRiver") || (et.contains("River") && !et.contains("Minor")));
    }

    private boolean isLakeSea(String et) {
        return et != null && et.contains("LakeSea");
    }

    private boolean isImpassable(String et) {
        return et != null && et.contains("Impassable");
    }

    private boolean isMajorCity(String ht) {
        return "MajorCity".equals(ht) || "Sevastopol".equals(ht);
    }

    private boolean isWater(String ht) {
        return "Water".equals(ht);
    }

    private boolean isWinter(List<GPiece> all) {
        return turnNumber(all) >= 12 || turnNumber(all) >= 34;
    }

    private boolean isArctic(long hex) {
        if (module == null || module.terrain == null) return false;
        return "true".equals(module.terrain.attributeValue(boardName, hex, "Arctic"));
    }

    // ---------------- Supply graph ----------------

    private Set<Long> supplySources(String side, List<GPiece> allPieces) {
        configure();
        Set<Long> out = new HashSet<>();
        if (module == null || module.terrain == null || grid == null) return out;
        out.addAll(module.terrain.hexesWithAttribute(boardName, "Supply", side));
        if ("Axis".equals(side)) {
            for (String city : new String[]{"Bucharest", "Helsinki"}) {
                out.addAll(module.terrain.hexesWithAttribute(boardName, "City", city));
            }
        } else if ("Soviet".equals(side)) {
            for (String city : new String[]{"Moscow", "Baku"}) {
                out.addAll(module.terrain.hexesWithAttribute(boardName, "City", city));
            }
        }
        if (allPieces != null) {
            for (GPiece p : allPieces) {
                if (p == null || !"Main Map".equals(mapName(p))) continue;
                String tp = prop(p, "Type");
                if ("Depot".equals(tp) && "Axis".equals(prop(p, "Side"))) out.add(hexOf(p));
                else if ("Headquarters".equals(tp)) {
                    String nat = prop(p, "Nationality");
                    if ("Soviet".equals(side) && "Soviet".equals(nat)) out.add(hexOf(p));
                    else if ("Axis".equals(side) && !"Soviet".equals(nat)) out.add(hexOf(p));
                }
            }
        }
        return out;
    }

    private void buildOccupation(List<GPiece> allPieces, String side,
                                 Set<Long> friendOcc, Set<Long> enemyOcc, Set<Long> enemyZoc) {
        if (allPieces == null || grid == null) return;
        String enemy = "Axis".equals(side) ? "Soviet" : "Axis";
        for (GPiece p : allPieces) {
            if (p == null || !"Main Map".equals(mapName(p))) continue;
            if ("Marker".equals(prop(p, "Type"))) continue;
            String s = prop(p, "Side");
            long h = hexOf(p);
            if (side.equals(s)) friendOcc.add(h);
            else if (enemy.equals(s)) {
                enemyOcc.add(h);
                if ("Unit".equals(prop(p, "Type"))) {
                    for (long nb : grid.neighbors(h)) {
                        if (isImpassable(edgeTerrain(h, nb))) continue;
                        enemyZoc.add(nb);
                    }
                }
            }
        }
    }

    private boolean supplyCanEnter(long to, Set<Long> friendOcc, Set<Long> enemyOcc, Set<Long> enemyZoc) {
        if (isWater(hexTerrain(to))) return false;
        if (enemyOcc.contains(to)) return false;
        if (enemyZoc.contains(to)) return friendOcc.contains(to);
        return true;
    }

    private double supplyEnterCost(long from, long to, String side, boolean winter) {
        String tt = hexTerrain(from);
        String ttt = hexTerrain(to);
        String et = edgeTerrain(from, to);
        String lt = lineTerrain(from, to);
        boolean arctic = isArctic(from);
        boolean railroad = isAny(lt, "Railroad", "ChongarCauseway");
        boolean axis = "Axis".equals(side);
        if (isImpassable(et)) return Double.MAX_VALUE;
        if (isLakeSea(et)) {
            if (!railroad && (axis || !winter || !"FrozenSurface".equals(lt))) return Double.MAX_VALUE;
        } else if (isMajorRiver(et) && !railroad) {
            return Double.MAX_VALUE;
        }
        if ("Water".equals(tt) || "Water".equals(ttt)) return Double.MAX_VALUE;
        double cost = railroad ? 0.5 : (("Swamp".equals(tt) && !winter) || arctic ? 2.0 : 1.0);
        return cost;
    }

    private Set<Long> supplyGraph(String side, List<GPiece> allPieces, double restartPoints) {
        configure();
        Set<Long> out = new HashSet<>();
        if (grid == null || module == null || module.terrain == null) return out;
        Set<Long> friendOcc = new HashSet<>(), enemyOcc = new HashSet<>(), enemyZoc = new HashSet<>();
        buildOccupation(allPieces, side, friendOcc, enemyOcc, enemyZoc);
        boolean winter = isWinter(allPieces);
        Set<Long> sources = supplySources(side, allPieces);
        PriorityQueue<double[]> heap = new PriorityQueue<>((a, b) -> Double.compare(b[0], a[0]));
        Map<Long, Double> best = new HashMap<>();
        for (long s : sources) {
            if (!supplyCanEnter(s, friendOcc, enemyOcc, enemyZoc)) continue;
            best.put(s, restartPoints);
            heap.add(new double[]{restartPoints, s});
            out.add(s);
        }
        int guard = 0;
        while (!heap.isEmpty() && guard++ < 200000) {
            double[] cur = heap.poll();
            long h = (long) cur[1];
            double points = cur[0];
            Double known = best.get(h);
            if (known != null && points < known - 0.0001) continue;
            long[] nb = grid.neighbors(h);
            for (long to : nb) {
                if (!supplyCanEnter(to, friendOcc, enemyOcc, enemyZoc)) continue;
                double c = supplyEnterCost(h, to, side, winter);
                if (c == Double.MAX_VALUE) continue;
                double nl = points - c;
                if (nl < 0) continue;
                Double old = best.get(to);
                if (old == null || nl > old + 0.0001) {
                    best.put(to, nl);
                    out.add(to);
                    heap.add(new double[]{nl, to});
                }
            }
        }
        return out;
    }

    /** Reachable supply/LOC hexes for a supply button mode (depot/HQ/soviet). */
    public Set<Long> supplyShadeHexes(String mode, List<GPiece> allPieces) {
        configure();
        if (grid == null || module == null || module.terrain == null) return new HashSet<>();
        String m = mode == null ? "" : mode.toLowerCase(java.util.Locale.ROOT);
        String side = m.contains("soviet") ? "Soviet" : "Axis";
        return supplyGraph(side, allPieces, 4.0);
    }

    private Set<Long> supplySetForNationality(String nationality, List<GPiece> allPieces) {
        String nat = nationality == null ? "" : nationality;
        if ("Soviet".equals(nat)) return supplyGraph("Soviet", allPieces, 4.0);
        return supplyGraph("Axis", allPieces, 4.0);
    }

    /** Supply phase: computes SupplyLevel / Isolated for every unit on Main Map. */
    public List<String> recomputeSupply(List<GPiece> allPieces, boolean log) {
        List<String> logs = new ArrayList<>();
        if (allPieces == null) return logs;
        Map<String, Set<Long>> cache = new HashMap<>();
        int normal = 0, emergency = 0, isolated = 0;
        for (GPiece p : allPieces) {
            if (p == null || !"Main Map".equals(mapName(p))) continue;
            String type = prop(p, "Type");
            if ("Marker".equals(type) || "Asset".equals(type) || "AirFleet".equals(type)
                || "Partisans".equals(type)) continue;
            if (rsrTrait(p) == null) continue;
            String nat = prop(p, "Nationality");
            if (nat == null || nat.isEmpty()) nat = "Axis".equals(prop(p, "Side")) ? "German" : "Soviet";
            Set<Long> set = cache.get(nat);
            if (set == null) {
                set = supplySetForNationality(nat, allPieces);
                cache.put(nat, set);
            }
            long hex = hexOf(p);
            int level;
            int iso = 0;
            if (set.contains(hex)) {
                level = 0;
                normal++;
            } else {
                String side = prop(p, "Side");
                if ("Headquarters".equals(type) || "Leader".equals(type)) {
                    level = 3;
                    iso = 1;
                    isolated++;
                } else {
                    level = 3;
                    iso = 1;
                    isolated++;
                    if (turnNumber(allPieces) > 1) {
                        // Isolated units lose one step (attrition); protected
                        // against empty units with no strength marker.
                        if ("Unit".equals(type) && tInt(p, 1, 1) > 1) {
                            tSet(p, 1, tInt(p, 1, 2) - 1);
                        }
                    }
                }
                emergency++;
            }
            tSet(p, 2, level);
            tSet(p, 3, iso);
        }
        if (log) {
            logs.add("[Rsr] 补给检查完成：正常 " + normal + "，孤立/紧急 " + (emergency + isolated)
                + "（其中孤立 " + isolated + "）");
        }
        return logs;
    }

    // ---------------- Movement / overstack ----------------

    private void collectZoc(long hex, Set<Long> zoc) {
        long[] ns = grid.neighbors(hex);
        for (long nb : ns) {
            String et = edgeTerrain(hex, nb);
            if (isImpassable(et)) continue;
            zoc.add(nb);
        }
    }

    /** Stack-point violations per main-map hex (Axis limit 14, Soviet limit 2). */
    public Set<Long> overstackHexes(List<GPiece> allPieces) {
        configure();
        Set<Long> out = new HashSet<>();
        if (grid == null || allPieces == null) return out;
        Map<Long, List<GPiece>> groups = new HashMap<>();
        for (GPiece p : allPieces) {
            if (p == null || !"Main Map".equals(mapName(p))) continue;
            if ("Marker".equals(prop(p, "Type"))) continue;
            long h = hexOf(p);
            List<GPiece> l = groups.get(h);
            if (l == null) { l = new ArrayList<>(); groups.put(h, l); }
            l.add(p);
        }
        for (Map.Entry<Long, List<GPiece>> en : groups.entrySet()) {
            double pts = 0;
            boolean axis = false, soviet = false;
            for (GPiece p : en.getValue()) {
                String side = prop(p, "Side");
                if ("Axis".equals(side)) axis = true;
                else if ("Soviet".equals(side)) soviet = true;
                double sp = dblProp(p, "StackPoints", 0);
                if (sp < 0) sp = 0;
                pts += sp;
            }
            double limit = axis && !soviet ? 14.0 : 2.0;
            if (pts > limit) out.add(en.getKey());
        }
        return out;
    }

    /** Unit movement reachability using RsrMapShaderMovement edge costs. */
    public Set<Long> allowedMovementHexes(GPiece unit, List<GPiece> allPieces) {
        configure();
        Set<Long> out = new HashSet<>();
        if (grid == null || unit == null || !"Main Map".equals(mapName(unit))) return out;
        Trait rt = rsrTrait(unit);
        double mp = rt != null && rt.rsrState != null && rt.rsrState.length > 5
            ? parseDouble(rt.rsrState[5], 0.0) : dblProp(unit, "MP", 0);
        if (mp <= 0) mp = dblProp(unit, "Movement", 0);
        if (mp <= 0) return out;
        long start = hexOf(unit);
        String side = prop(unit, "Side");
        String type = prop(unit, "Type");
        String unitType = prop(unit, "UnitType");
        String moveType = prop(unit, "MovementType");
        int moveMode = "Motorized".equals(moveType) ? 1 : ("Rail".equals(moveType) ? 2 : 0);
        boolean mountain = unitType != null && unitType.contains("Mountain");
        boolean winter = isWinter(allPieces);
        Set<Long> enemyOcc = new HashSet<>(), enemyZoc = new HashSet<>(), friendOcc = new HashSet<>();
        buildOccupation(allPieces, side, friendOcc, enemyOcc, enemyZoc);
        Map<Long, Double> best = new HashMap<>();
        best.put(start, mp);
        PriorityQueue<double[]> heap = new PriorityQueue<>((a, b) -> Double.compare(b[0], a[0]));
        heap.add(new double[]{mp, start});
        int guard = 0;
        while (!heap.isEmpty() && guard++ < 100000) {
            double[] cur = heap.poll();
            long h = (long) cur[1];
            double left = cur[0];
            Double known = best.get(h);
            if (known != null && left < known - 0.0001) continue;
            if (left <= 0) continue;
            for (long nb : grid.neighbors(h)) {
                if (isWater(hexTerrain(nb))) continue;
                String et = edgeTerrain(h, nb);
                String lt = lineTerrain(h, nb);
                String tt = hexTerrain(nb);
                boolean toZOC = enemyZoc.contains(nb);
                if (enemyOcc.contains(nb)) {
                    if (h != start) continue;
                    if (isWater(tt) || ("Swamp".equals(tt) && !winter) || "Mountain".equals(tt) || isMajorCity(tt)) continue;
                    if (isMajorRiver(et) || (isMinorRiver(et) && turnNumber(allPieces) > 1)) continue;
                    if (isLakeSea(et)) continue;
                    if (left < 1.0) continue;
                    double ov = left - 1.0;
                    Double old = best.get(nb);
                    if (old == null || ov > old) { best.put(nb, ov); heap.add(new double[]{ov, nb}); }
                    continue;
                }
                if (isAny(type, "Airbase", "Headquarters", "Leader", "SiegeArtillery", "Depot")
                    && toZOC && !friendOcc.contains(nb)) continue;
                if (isImpassable(et)) continue;
                if (isLakeSea(et)) {
                    if ("Axis".equals(side) || !winter || !"FrozenSurface".equals(lt) || moveMode != 0) continue;
                }
                if (moveMode == 2 && !"Railroad".equals(lt)) continue;
                double cost;
                if (isAny(tt, "Woods", "Swamp", "Mountain", "Sevastopol", "MinorCity", "MajorCity")) {
                    if ("Woods".equals(tt)) cost = 2.0;
                    else if ("Swamp".equals(tt)) cost = winter ? 2.0 : 4.0;
                    else if ("Mountain".equals(tt)) cost = mountain ? 1.0 : 2.0;
                    else cost = 1.0;
                } else cost = 1.0;
                if (isMinorRiver(et) || isMajorRiver(et)) cost += 1.0;
                if (moveMode == 2) cost = 1.0;
                if (enemyZoc.contains(h)) cost += 3.0;
                if (h == start && cost > left && mp == dblProp(unit, "Movement", mp)
                    && !enemyZoc.contains(start)) cost = left;
                double nl = left - cost;
                if (nl < 0) continue;
                Double old = best.get(nb);
                if (old == null || nl > old + 0.0001) {
                    best.put(nb, nl);
                    heap.add(new double[]{nl, nb});
                }
            }
        }
        out.addAll(best.keySet());
        return out;
    }

    // ---------------- Phase / turn state ----------------

    private VmodModule.MapDef findMap(String name) {
        return module == null ? null : module.findMap(name);
    }

    public int turnNumber(List<GPiece> allPieces) {
        if (allPieces == null) return 1;
        VmodModule.MapDef turn = findMap("Turn");
        GPiece tp = findNamed(allPieces, "Turn", "Game Turn");
        if (tp != null && turn != null) {
            for (VmodModule.BoardDef bd : turn.boards) {
                if (bd == null) continue;
                for (GridArea z : bd.zones) {
                    if (z == null || z.gridType != GridArea.TYPE_REGION) continue;
                    int best = 0;
                    double bestD = Double.MAX_VALUE;
                    for (int i = 0; i < z.regions.size() && i < z.regionNames.size(); i++) {
                        float[] o = z.regions.get(i);
                        double d = Math.hypot(tp.x - o[0], tp.y - o[1]);
                        if (d < bestD) {
                            bestD = d;
                            best = parseInt(leadingNumber(z.regionNames.get(i)), 0);
                        }
                    }
                    if (best > 0) return best;
                }
            }
        }
        return 1;
    }

    private static String leadingNumber(String s) {
        if (s == null) return "";
        int i = 0;
        while (i < s.length() && !Character.isDigit(s.charAt(i))) i++;
        int st = i;
        while (i < s.length() && Character.isDigit(s.charAt(i))) i++;
        return i > st ? s.substring(st, i) : "";
    }

    private int phaseIndexFromMarker(List<GPiece> allPieces) {
        VmodModule.MapDef turn = findMap("Turn");
        GPiece pp = findNamed(allPieces, "Turn", "Turn Phase");
        if (pp != null && turn != null) {
            for (VmodModule.BoardDef bd : turn.boards) {
                if (bd == null) continue;
                for (GridArea z : bd.zones) {
                    if (z == null || z.gridType != GridArea.TYPE_REGION) continue;
                    int best = -1;
                    double bestD = Double.MAX_VALUE;
                    for (int i = 0; i < z.regions.size() && i < z.regionNames.size(); i++) {
                        float[] o = z.regions.get(i);
                        double d = Math.hypot(pp.x - o[0], pp.y - o[1]);
                        if (d < bestD) {
                            bestD = d;
                            best = phaseIndexForName(z.regionNames.get(i));
                        }
                    }
                    if (best >= 0) return best;
                }
            }
        }
        return Math.max(0, Math.min(PHASE_NAMES.length - 1, localPhaseIndex));
    }

    private static int phaseIndexForName(String name) {
        if (name == null) return -1;
        String n = name.trim();
        for (int i = 0; i < PHASE_NAMES.length; i++) {
            if (PHASE_NAMES[i].equalsIgnoreCase(n) || n.toLowerCase(java.util.Locale.ROOT).contains(PHASE_NAMES[i].toLowerCase(java.util.Locale.ROOT))) {
                return i;
            }
        }
        return -1;
    }

    public String currentPhaseName(List<GPiece> allPieces) {
        return PHASE_NAMES[phaseIndexFromMarker(allPieces)];
    }

    private void setPhaseMarker(List<GPiece> allPieces, int idx) {
        localPhaseIndex = Math.max(0, Math.min(PHASE_NAMES.length - 1, idx));
        VmodModule.MapDef turn = findMap("Turn");
        GPiece pp = findNamed(allPieces, "Turn", "Turn Phase");
        if (pp == null || turn == null) return;
        for (VmodModule.BoardDef bd : turn.boards) {
            if (bd == null) continue;
            for (GridArea z : bd.zones) {
                if (z == null || z.gridType != GridArea.TYPE_REGION) continue;
                for (int i = 0; i < z.regions.size() && i < z.regionNames.size(); i++) {
                    if (phaseIndexForName(z.regionNames.get(i)) == idx) {
                        float[] o = z.regions.get(i);
                        pp.x = o[0]; pp.y = o[1];
                        Trait b = pp.basic();
                        if (b != null) { b.basicX = Math.round(pp.x); b.basicY = Math.round(pp.y); }
                        return;
                    }
                }
            }
        }
    }

    private void incrementTurn(List<GPiece> allPieces) {
        VmodModule.MapDef turn = findMap("Turn");
        GPiece tp = findNamed(allPieces, "Turn", "Game Turn");
        if (tp == null || turn == null) return;
        int current = turnNumber(allPieces);
        for (VmodModule.BoardDef bd : turn.boards) {
            if (bd == null) continue;
            for (GridArea z : bd.zones) {
                if (z == null || z.gridType != GridArea.TYPE_REGION) continue;
                for (int i = 0; i < z.regions.size() && i < z.regionNames.size(); i++) {
                    if (parseInt(leadingNumber(z.regionNames.get(i)), 0) == current + 1) {
                        float[] o = z.regions.get(i);
                        tp.x = o[0]; tp.y = o[1];
                        return;
                    }
                }
            }
        }
    }

    private void executePhasePart(List<GPiece> all, int phase, int part, List<String> logs) {
        switch (phase) {
            case 0:
                logs.addAll(recomputeSupply(all, true));
                if (part == 1) {
                    logs.add("[Rsr] 轴心国机场/补给站补给检查");
                }
                break;
            case 1:
                if (part == 1) logs.add("[Rsr] 轴心国增援：将增援单位放到地图上");
                else {
                    for (GPiece p : all) if (p != null && "Main Map".equals(mapName(p)) && prop(p, "Placed").equals("1")) tSetProp(p, "Placed", 0);
                    logs.add("[Rsr] 轴心国增援完成");
                }
                break;
            case 2:
                if (part == 1) logs.add("[Rsr] 轴心国移动阶段（海上移动）");
                else if (part == 2) logs.add("[Rsr] 轴心国战略移动阶段");
                else if (part == 3) logs.add("[Rsr] 轴心国移动阶段（除机场外单位）");
                else if (part == 4) logs.add("[Rsr] 轴心国机场移动阶段");
                else {
                    for (GPiece p : all) if (p != null && "Main Map".equals(mapName(p))) tSetProp(p, "Moved", 0);
                    logs.add("[Rsr] 轴心国移动结束：重置移动标记，超限格 " + overstackHexes(all).size());
                }
                break;
            case 3:
                logs.add("[Rsr] 轴心国战斗阶段：选择单位进攻");
                if (part >= 1) {
                    for (GPiece p : all) if (p != null && "Main Map".equals(mapName(p))) {
                        if (prop(p, "CombatAttacked").equals("1") || prop(p, "CombatFired").equals("1")) {
                            tSetProp(p, "CombatAttacked", 0); tSetProp(p, "CombatFired", 0);
                        }
                    }
                }
                break;
            case 4:
                logs.add("[Rsr] 苏联战斗阶段：选择单位进攻");
                if (part >= 1) {
                    for (GPiece p : all) if (p != null && "Main Map".equals(mapName(p))) tSetProp(p, "CombatAttacked", 0);
                }
                break;
            case 5:
                if (part == 1) logs.add("[Rsr] 苏联增援：将增援单位放到地图上");
                else {
                    for (GPiece p : all) if (p != null && "Main Map".equals(mapName(p)) && prop(p, "Placed").equals("1")) tSetProp(p, "Placed", 0);
                    logs.add("[Rsr] 苏联增援完成");
                }
                break;
            case 6:
                if (part == 1) logs.add("[Rsr] 苏联空降军进入地图");
                else if (part == 2) logs.add("[Rsr] 苏联海上移动");
                else if (part == 3) logs.add("[Rsr] 苏联战略移动");
                else if (part == 4) logs.add("[Rsr] 苏联移动（除领袖外单位）");
                else if (part == 5) logs.add("[Rsr] 苏联领袖移动");
                else {
                    for (GPiece p : all) if (p != null && "Main Map".equals(mapName(p))) tSetProp(p, "Moved", 0);
                    logs.add("[Rsr] 苏联移动结束：重置移动标记，超限格 " + overstackHexes(all).size());
                }
                break;
            case 7:
                if (part == 1) logs.add("[Rsr] 德军装甲部队移动");
                else if (part == 2) logs.add("[Rsr] 德军装甲部队战略移动");
                else {
                    for (GPiece p : all) if (p != null && "Main Map".equals(mapName(p))) tSetProp(p, "Moved", 0);
                    logs.add("[Rsr] 德军装甲移动结束：重置移动标记，超限格 " + overstackHexes(all).size());
                }
                break;
            case 8:
                if (part == 1) {
                    if (turnNumber(all) == 34) {
                        for (GPiece p : all) if (p != null && "Main Map".equals(mapName(p))
                            && "AxisItalianArmy".equals(prop(p, "UnitType"))) {
                            tSetProp(p, "Moved", 1);
                        }
                    }
                    logs.add("[Rsr] 行政阶段：可执行 breakdown/buildup");
                } else if (part == 2) {
                    logs.add("[Rsr] 行政阶段：苏军晋升/重组");
                } else if (part == 3) {
                    logs.add("[Rsr] 行政阶段：可执行 buildup/incorporate");
                } else if (part == 4) {
                    for (GPiece p : all) if (p != null && "Main Map".equals(mapName(p))) tSetProp(p, "Reorganized", 0);
                } else if (part == 5) {
                    logs.add("[Rsr] 行政阶段：工厂撤离检查");
                } else if (part == 6) {
                    gSet(all, 18, 0);
                    logs.add("[Rsr] 行政阶段：游击队放置");
                } else {
                    for (GPiece p : all) if (p != null && "Main Map".equals(mapName(p))) tSetProp(p, "Reorganized", 0);
                }
                break;
            default:
                break;
        }
    }

    /** RsrAdvance button (empty param): advance to the next phase part. */
    public List<String> advancePhase(List<GPiece> all, List<String> logs) {
        if (all == null) all = new ArrayList<>();
        int status = gInt(all, 23, 0);
        if (status > 0) {
            logs.add("[Rsr] 游戏已结束（" + calculateVP(false, all) + "）");
            return logs;
        }
        if (gInt(all, 5, 0) > 0) {
            logs.add("[Rsr] 请先结算或取消当前战斗");
            return logs;
        }
        int phase = phaseIndexFromMarker(all);
        int parts = gInt(all, 2, 0);
        int part = gInt(all, 3, 0);
        if (parts <= 0) {
            parts = PHASE_PARTS[phase];
            part = 1;
            setPhaseMarker(all, phase);
            gSet(all, 2, parts);
            gSet(all, 20, PHASE_OWNER[phase]);
            executePhasePart(all, phase, 1, logs);
            gSet(all, 3, 2);
            logs.add("[Rsr] 进入阶段 " + PHASE_NAMES[phase] + " 第 1/" + parts + " 部分");
            return logs;
        }
        if (part > parts) {
            // Desktop RsrAdvance.commandAdvance calls executeLeavePhase() first,
            // which runs executePartPhase(phaseParts + 1) (automatic cleanup:
            // reset Placed/Moved, fix stacks, final supply/attrition pass).
            executePhasePart(all, phase, parts + 1, logs);
            int next = (phase + 1) % PHASE_NAMES.length;
            if (next == 0) incrementTurn(all);
            setPhaseMarker(all, next);
            int np = PHASE_PARTS[next];
            gSet(all, 2, np);
            gSet(all, 20, PHASE_OWNER[next]);
            executePhasePart(all, next, 1, logs);
            gSet(all, 3, 2);
            logs.add("[Rsr] 阶段变为 " + PHASE_NAMES[next] + "（" + getTurnName(all) + "）第 1/" + np + " 部分");
            return logs;
        }
        gSet(all, 20, PHASE_OWNER[phase]);
        executePhasePart(all, phase, part, logs);
        gSet(all, 3, part + 1);
        logs.add("[Rsr] " + PHASE_NAMES[phase] + " 第 " + part + "/" + parts + " 部分完成");
        return logs;
    }

    private String getTurnName(List<GPiece> all) {
        VmodModule.MapDef turn = findMap("Turn");
        GPiece tp = findNamed(all, "Turn", "Game Turn");
        if (tp != null && turn != null) {
            for (VmodModule.BoardDef bd : turn.boards) {
                if (bd == null) continue;
                for (GridArea z : bd.zones) {
                    if (z == null || z.gridType != GridArea.TYPE_REGION) continue;
                    int bestD = Integer.MAX_VALUE;
                    String name = "";
                    for (int i = 0; i < z.regions.size() && i < z.regionNames.size(); i++) {
                        float[] o = z.regions.get(i);
                        int d = (int) Math.hypot(tp.x - o[0], tp.y - o[1]);
                        if (d < bestD) { bestD = d; name = z.regionNames.get(i); }
                    }
                    if (!name.isEmpty()) return name;
                }
            }
        }
        return "Turn " + turnNumber(all);
    }

    // ---------------- Combat ----------------

    private List<GPiece> piecesWith(List<GPiece> all, String key, int min) {
        List<GPiece> out = new ArrayList<>();
        if (all == null) return out;
        for (GPiece p : all) {
            if (p == null || !"Main Map".equals(mapName(p))) continue;
            if (rsrTrait(p) == null) continue;
            if (intProp(p, key, 0) >= min) out.add(p);
        }
        return out;
    }

    private int attackStrength(GPiece gp) {
        String type = prop(gp, "Type");
        if (isAny(type, "Airbase", "AirFleet", "Depot", "SiegeArtillery", "SecurityDivision",
            "Headquarters", "Partisans", "Leader", "Asset")) return 0;
        int step = tInt(gp, 1, 1);
        int base = intProp(gp, step == 2 ? "Attack_2" : "Attack_1", 0);
        int supply = tInt(gp, 2, 0);
        if (supply == 2 || supply == 3) return (int) Math.ceil(base / 2.0);
        return base;
    }

    private int defendStrength(GPiece gp) {
        if (intProp(gp, "CombatAttacked", 0) > 0) return 0;
        String type = prop(gp, "Type");
        if (isAny(type, "AirFleet", "Partisans")) return 0;
        if (isAny(type, "Airbase", "Depot", "SiegeArtillery", "SecurityDivision",
            "Headquarters", "Leader", "Asset")) return 1;
        int step = tInt(gp, 1, 1);
        int base = intProp(gp, step == 2 ? "Defend_2" : "Defend_1", 0);
        int supply = tInt(gp, 2, 0);
        if (supply == 3) return (int) Math.ceil(base / 2.0);
        return base;
    }

    private void markCombatTarget(GPiece attacker, List<GPiece> all, List<String> logs) {
        if (attacker == null || rsrTrait(attacker) == null) return;
        long ah = hexOf(attacker);
        List<GPiece> defenders = new ArrayList<>();
        for (GPiece p : all) {
            if (p == null || p == attacker || !"Main Map".equals(mapName(p))) continue;
            if (rsrTrait(p) == null || "Marker".equals(prop(p, "Type"))) continue;
            if (!isAny(prop(p, "Type"), "Unit", "Headquarters", "Depot", "Airbase", "SiegeArtillery", "SecurityDivision")) continue;
            String side = prop(p, "Side");
            if (side == null || side.isEmpty() || side.equals(prop(attacker, "Side"))) continue;
            long ph = hexOf(p);
            boolean adj = false;
            for (long nb : grid.neighbors(ph)) if (nb == ah) { adj = true; break; }
            if (adj) defenders.add(p);
        }
        if (defenders.isEmpty()) {
            logs.add("[Rsr] 所选单位相邻格没有可攻击的敌军");
            return;
        }
        for (GPiece p : defenders) {
            tSetProp(p, "CombatDefender", 1);
            tSetPropStr(p, "CombatHex", locationName(hexOf(p)));
        }
        tSetProp(attacker, "CombatAttacker", 1);
        tSetPropStr(attacker, "CombatHex", locationName(hexOf(defenders.get(0))));
        gSet(all, 5, 1);
        gSet(all, 6, 0);
        gSet(all, 21, prop(attacker, "Side"));
        gSet(all, 22, prop(defenders.get(0), "Side"));
        gSet(all, 7, locationName(ah));
        gSet(all, 8, locationName(hexOf(defenders.get(0))));
        logs.add("[Rsr] 已建立战斗：" + attacker.getName() + " 进攻 " + defenders.size() + " 个防御单位");
    }

    private String locationName(long hex) {
        configure();
        if (grid == null) return "";
        int c = TerrainModel.keyCol(hex), r = TerrainModel.keyRow(hex);
        return c + "." + r;
    }

    private void eliminatePiece(GPiece p, List<String> logs, String reason) {
        if (p == null) return;
        String type = prop(p, "Type");
        String side = prop(p, "Side");
        String unitType = prop(p, "UnitType");
        String zone;
        if ("Unit".equals(type) && isAny(unitType, "AxisGermanTankCorps", "AxisGermanInfantryCorps",
            "AxisGermanMountainCorps", "AxisGermanTankBattlegroup", "AxisGermanInfantryBattlegroup",
            "AxisGermanMountainBattlegroup")) {
            zone = "German Breakdown & Buildup Box";
        } else if ("Soviet".equals(side) || "Soviet".equals(prop(p, "Nationality"))) {
            zone = "Soviet Permanently Eliminated Units Box";
            if ("Unit".equals(type) && isAny(unitType, "SovietInfantryCorps", "SovietMechanizedCorps",
                "SovietMarineCorps", "SovietAirborneCorps")) zone = "Force Pool Box";
            if ("Asset".equals(type)) zone = "Eliminated Economic Assets";
        } else {
            zone = "Axis Permanently Eliminated Units Box";
        }
        tSetPropStr(p, "CurrentZone", zone);
        Trait b = p.basic();
        if (b != null) { b.mapName = "Offboard"; b.basicX = 0; b.basicY = 0; }
        p.x = 0; p.y = 0;
        logs.add("[Rsr] " + p.getName() + " 被消灭并送入 " + zone + (reason == null ? "" : "（" + reason + "）"));
    }

    private void stepLoss(GPiece gp, boolean inCombat, boolean inRetreat, List<String> logs) {
        if (gp == null || rsrTrait(gp) == null) return;
        int currentStep = tInt(gp, 1, 1);
        String unitType = prop(gp, "UnitType");
        boolean germanCorps = isAny(unitType, "AxisGermanTankCorps", "AxisGermanInfantryCorps", "AxisGermanMountainCorps");
        if (currentStep <= 1 && germanCorps) {
            eliminatePiece(gp, logs, "损失最后一步");
        } else if (currentStep == 2) {
            tSet(gp, 1, 1);
            logs.add("[Rsr] " + gp.getName() + " 损失一步");
        } else {
            eliminatePiece(gp, logs, "损失");
        }
    }

    private void clearCombatMarks(List<GPiece> all) {
        if (all == null) return;
        for (GPiece p : all) {
            if (p == null || rsrTrait(p) == null) continue;
            for (int idx : new int[]{11, 12, 14, 15, 16, 17, 26}) tSet(p, idx, 0);
            tSetStr(p, 13, "");
        }
    }

    public List<String> clearCombat(List<GPiece> all, List<String> logs) {
        int stage = gInt(all, 5, 0);
        if (stage <= 0) {
            logs.add("[Rsr] 没有进行中的战斗");
            return logs;
        }
        if (stage == 1 || stage == 6) {
            clearCombatMarks(all);
            logs.add("[Rsr] " + (stage == 1 ? "战斗已取消" : "战斗已结束"));
        } else {
            logs.add("[Rsr] 战斗结果不能取消（阶段 " + stage + "）");
            return logs;
        }
        for (int idx : new int[]{5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 21, 22}) {
            if (idx == 5 || idx == 6 || idx >= 9 && idx <= 17) gSet(all, idx, 0);
            else if (idx == 7 || idx == 8 || idx == 21 || idx == 22) gSet(all, idx, "");
        }
        return logs;
    }

    public List<String> resolveCombat(List<GPiece> all, List<String> logs) {
        if (all == null) all = new ArrayList<>();
        int stage = gInt(all, 5, 0);
        if (stage <= 0) {
            logs.add("[Rsr] 没有进行中的战斗");
            return logs;
        }
        List<GPiece> attackers = piecesWith(all, "CombatAttacker", 1);
        List<GPiece> defenders = piecesWith(all, "CombatDefender", 1);
        if (stage == 1) {
            int totalA = 0, totalD = 0;
            for (GPiece p : attackers) totalA += attackStrength(p);
            for (GPiece p : defenders) totalD += defendStrength(p);
            if (totalA <= 0 || totalD <= 0) {
                logs.add("[Rsr] 攻防强度无效（攻 " + totalA + " / 守 " + totalD + "），取消战斗");
                return clearCombat(all, logs);
            }
            double ratio = (double) totalA / (double) totalD;
            int column;
            if (ratio < 0.5) { logs.add("[Rsr] 比例低于 1:3，无法进攻"); return clearCombat(all, logs); }
            else if (ratio < 1.0) column = 1;
            else if (ratio < 1.5) column = 2;
            else if (ratio < 2.0) column = 3;
            else if (ratio < 3.0) column = 4;
            else if (ratio < 4.0) column = 5;
            else if (ratio < 5.0) column = 6;
            else if (ratio < 6.0) column = 7;
            else if (ratio < 7.0) column = 8;
            else if (ratio < 8.0) column = 9;
            else column = 11;
            // Terrain shifts from defender hex.
            long defHex = defenders.isEmpty() ? 0 : hexOf(defenders.get(0));
            String tt = hexTerrain(defHex);
            if (isMajorCity(tt)) column -= 2;
            else if (isAny(tt, "Swamp", "Woods", "Mountain")) column -= (isWinter(all) ? 1 : 2);
            int die = (int) Math.abs((totalA * 7 + totalD * 11 + turnNumber(all) * 13 + gInt(all, 4, 0) * 17) % 6);
            String result = column < 0 ? "NE" : COMBAT_TABLE[Math.max(0, Math.min(9, column))][die];
            int al = 0, ar = 0, dl = 0, dr = 0;
            if ("DE".equals(result)) {
                for (GPiece p : defenders) eliminatePiece(p, logs, "DE");
            } else if ("AE".equals(result)) {
                for (GPiece p : attackers) eliminatePiece(p, logs, "AE");
            } else if ("D1".equals(result) || "D2".equals(result) || "D3".equals(result)) {
                dr = "D1".equals(result) ? 1 : ("D2".equals(result) ? 2 : 3);
            } else if ("A1".equals(result) || "A2".equals(result)) {
                ar = "A1".equals(result) ? 1 : 2;
            } else if (result.endsWith("/-")) {
                al = 1;
            } else if (result.contains("/")) {
                al = result.charAt(0) - '0';
                dl = result.charAt(2) - '0';
            }
            gSet(all, 5, 2);
            gSet(all, 9, al); gSet(all, 10, ar); gSet(all, 11, dl); gSet(all, 12, dr);
            logs.add("[Rsr] 战斗力 " + totalA + ":" + totalD + "，结果 " + result + "（损失 A" + al + "/D" + dl + "）");
            return logs;
        }
        if (stage == 2) {
            int loss = gInt(all, 11, 0);
            int retreat = gInt(all, 12, 0);
            logs.add("[Rsr] 防守方必须损失 " + loss + " 步，可选撤退 " + retreat + " 格");
            while (loss-- > 0 && !defenders.isEmpty()) {
                GPiece best = null;
                for (GPiece p : defenders) {
                    if (best == null || defendStrength(p) > defendStrength(best)) best = p;
                }
                stepLoss(best, true, false, logs);
                defenders = piecesWith(all, "CombatDefender", 1);
            }
            for (GPiece p : defenders) if (retreat > 0) tSet(p, 15, retreat);
            gSet(all, 5, 3);
            return logs;
        }
        if (stage == 3) {
            int loss = gInt(all, 9, 0);
            int retreat = gInt(all, 10, 0);
            logs.add("[Rsr] 攻击方必须损失 " + loss + " 步，可选撤退 " + retreat + " 格");
            while (loss-- > 0 && !attackers.isEmpty()) {
                GPiece best = null;
                for (GPiece p : attackers) {
                    if (best == null || attackStrength(p) > attackStrength(best)) best = p;
                }
                stepLoss(best, true, false, logs);
                attackers = piecesWith(all, "CombatAttacker", 1);
            }
            for (GPiece p : attackers) if (retreat > 0) tSet(p, 15, retreat);
            gSet(all, 5, 4);
            return logs;
        }
        if (stage == 4) {
            int defeated = 0;
            for (GPiece p : all) {
                if (p == null || rsrTrait(p) == null) continue;
                int r = tInt(p, 15, 0);
                if (r > 0) {
                    logs.add("[Rsr] " + p.getName() + " 需要撤退 " + r + " 格");
                    defeated++;
                }
                int a = tInt(p, 16, 0);
                if (a > 0) logs.add("[Rsr] " + p.getName() + " 可以推进 " + a + " 格");
            }
            if (defeated > 0) logs.add("[Rsr] 请移动标有撤退数值的单位后再次点击推进");
            gSet(all, 5, 5);
            return logs;
        }
        if (stage == 5) {
            for (GPiece p : all) {
                if (p == null || rsrTrait(p) == null) continue;
                tSet(p, 15, 0);
                tSet(p, 16, 0);
                tSet(p, 26, 0);
            }
            gSet(all, 5, 6);
            logs.add("[Rsr] 战斗推进/结算完成");
            return logs;
        }
        if (stage >= 6) {
            clearCombatMarks(all);
            gSet(all, 5, 0);
            gSet(all, 6, 0);
            logs.add("[Rsr] 清除战斗标记");
            return logs;
        }
        return logs;
    }

    // ---------------- Breakdown / buildup / incorporate ----------------

    private GPiece findOffboardUnit(List<GPiece> all, String box, String... unitTypes) {
        if (all == null) return null;
        GPiece fallback = null;
        for (GPiece p : all) {
            if (p == null || rsrTrait(p) == null) continue;
            String ut = prop(p, "UnitType");
            boolean match = false;
            for (String t : unitTypes) if (t.equals(ut)) { match = true; break; }
            if (!match) continue;
            String map = mapName(p);
            if ("Offboard".equals(map) || "null".equals(map) || map.isEmpty()) {
                String zone = prop(p, "CurrentZone");
                if (box == null || box.isEmpty() || zone.contains(box) || zone.equals(box)) {
                    if (box != null && zone.contains(box)) return p;
                    if (fallback == null) fallback = p;
                }
            }
        }
        return fallback;
    }

    private void transferToMap(GPiece p, GPiece target, List<String> logs) {
        if (p == null || target == null) return;
        p.x = target.x;
        p.y = target.y;
        Trait b = p.basic();
        if (b != null) {
            b.mapName = mapName(target);
            b.basicX = Math.round(target.x);
            b.basicY = Math.round(target.y);
        }
        tSetPropStr(p, "CurrentZone", "");
    }

    private void sendOffboard(GPiece p, String zone, List<String> logs) {
        if (p == null) return;
        tSetPropStr(p, "CurrentZone", zone);
        Trait b = p.basic();
        if (b != null) { b.mapName = "Offboard"; b.basicX = 0; b.basicY = 0; }
        p.x = 0; p.y = 0;
        logs.add("[Rsr] " + p.getName() + " 送往 " + zone);
    }

    private void breakdown(GPiece gp, boolean alternate, List<GPiece> all, List<String> logs) {
        if (alternate) {
            breakdownMode = (breakdownMode + 1) % 3;
            logs.add("[Rsr] 苏联分解方式切换为：" + breakdownMode);
            return;
        }
        if (gp == null || rsrTrait(gp) == null) { logs.add("[Rsr] 请选择一个要分解的单位"); return; }
        if (tInt(gp, 23, 0) > 0) { logs.add("[Rsr] 该单位已重组，不能分解"); return; }
        if (tInt(gp, 2, 0) != 0) { logs.add("[Rsr] 不在补给状态，不能分解"); return; }
        String ut = prop(gp, "UnitType");
        int step = tInt(gp, 1, 1);
        String box = "German Breakdown & Buildup Box";
        String[] subs;
        int req = 1;
        if ("AxisGermanTankCorps".equals(ut)) { req = 2; subs = new String[]{"AxisGermanTankBattlegroup"}; }
        else if ("AxisGermanInfantryCorps".equals(ut)) { req = 2; subs = new String[]{"AxisGermanInfantryBattlegroup"}; }
        else if ("AxisGermanMountainCorps".equals(ut)) { req = 2; subs = new String[]{"AxisGermanMountainBattlegroup"}; }
        else if ("AxisGermanTankBattlegroup".equals(ut) && step == 2) { subs = new String[]{"AxisGermanTankBattlegroup"}; }
        else if ("AxisGermanInfantryBattlegroup".equals(ut) && step == 2) { subs = new String[]{"AxisGermanInfantryBattlegroup"}; }
        else if ("AxisGermanMountainBattlegroup".equals(ut) && step == 2) { subs = new String[]{"AxisGermanMountainBattlegroup"}; }
        else if ("SovietInfantryArmy".equals(ut)) {
            req = 2; box = "Force Pool Box";
            subs = breakdownMode == 1 ? new String[]{"SovietInfantryCorps", "SovietMarineCorps", "SovietMechanizedCorps"}
                : (breakdownMode == 2 ? new String[]{"SovietMechanizedCorps"}
                : new String[]{"SovietInfantryCorps", "SovietMarineCorps"});
        } else { logs.add("[Rsr] 该单位类型不能分解"); return; }
        List<GPiece> picks = new ArrayList<>();
        for (int i = 0; i < req; i++) {
            GPiece sub = findOffboardUnit(all, box, subs);
            if (sub != null && !picks.contains(sub)) picks.add(sub);
        }
        if (picks.size() < req) { logs.add("[Rsr] 后备盒中没有足够的替代单位"); return; }
        float ox = gp.x, oy = gp.y;
        for (GPiece sub : picks) {
            sub.x = ox; sub.y = oy;
            tSetProp(sub, "Reorganized", 1);
            tSet(sub, 1, step);
            Trait b = sub.basic();
            if (b != null) { b.mapName = "Main Map"; b.basicX = Math.round(ox); b.basicY = Math.round(oy); }
            tSetPropStr(sub, "CurrentZone", "");
            tSetProp(sub, "Placed", 1);
        }
        sendOffboard(gp, box, logs);
        logs.add("[Rsr] " + gp.getName() + " 分解为 " + req + " 个单位");
    }

    private GPiece nearbyCandidate(GPiece gp, List<GPiece> all, String... unitTypes) {
        if (gp == null || all == null) return null;
        long gh = hexOf(gp);
        GPiece best = null;
        double bestD = 1.5;
        for (GPiece q : all) {
            if (q == null || q == gp || rsrTrait(q) == null) continue;
            if (!"Main Map".equals(mapName(q))) continue;
            String ut = prop(q, "UnitType");
            boolean ok = false;
            for (String t : unitTypes) if (t.equals(ut)) { ok = true; break; }
            if (!ok) continue;
            double d = Math.hypot(q.x - gp.x, q.y - gp.y);
            long qh = hexOf(q);
            boolean adj = false;
            for (long nb : grid.neighbors(qh)) if (nb == gh) { adj = true; break; }
            if (d < bestD || adj) {
                best = q;
                bestD = Math.min(bestD, adj ? 0.0 : d);
            }
        }
        return best;
    }

    private void buildup(GPiece gp, List<GPiece> all, List<String> logs) {
        if (gp == null || rsrTrait(gp) == null) { logs.add("[Rsr] 请选择要重建的单位"); return; }
        String ut = prop(gp, "UnitType");
        if (tInt(gp, 2, 0) != 0) { logs.add("[Rsr] 不在补给状态，不能重建"); return; }
        String[] partners;
        if ("AxisGermanTankCorps".equals(ut)) partners = new String[]{"AxisGermanTankBattlegroup"};
        else if ("AxisGermanInfantryCorps".equals(ut)) partners = new String[]{"AxisGermanInfantryBattlegroup"};
        else if ("AxisGermanMountainCorps".equals(ut)) partners = new String[]{"AxisGermanMountainBattlegroup"};
        else if (isAny(ut, "AxisGermanTankBattlegroup", "AxisGermanInfantryBattlegroup", "AxisGermanMountainBattlegroup"))
            partners = new String[]{ut};
        else if (isAny(ut, "SovietInfantryCorps", "SovietMechanizedCorps", "SovietMarineCorps"))
            partners = new String[]{ut, "SovietInfantryCorps", "SovietMechanizedCorps", "SovietMarineCorps"};
        else { logs.add("[Rsr] 该单位不能重建"); return; }
        GPiece partner = nearbyCandidate(gp, all, partners);
        if (partner == null || hexOf(partner) != hexOf(gp)) { logs.add("[Rsr] 需要同一格内两个可合并单位"); return; }
        if (tInt(partner, 2, 0) != 0) { logs.add("[Rsr] 同伴不在补给状态，不能重建"); return; }
        tSet(gp, 1, 2);
        tSet(gp, 23, 1);
        sendOffboard(partner, "German Breakdown & Buildup Box", logs);
        logs.add("[Rsr] " + gp.getName() + " 重建为满编单位");
    }

    private void incorporate(GPiece gp, List<GPiece> all, List<String> logs) {
        if (gp == null || rsrTrait(gp) == null) { logs.add("[Rsr] 请选择要合并的单位"); return; }
        String ut = prop(gp, "UnitType");
        String[] partners;
        if ("SovietTankArmy".equals(ut)) partners = new String[]{"SovietMechanizedCorps"};
        else if (isAny(ut, "SovietGuardsArmy", "SovietShockArmy", "SovietInfantryArmy"))
            partners = new String[]{"SovietMechanizedCorps", "SovietInfantryCorps", "SovietMarineCorps"};
        else { logs.add("[Rsr] 该单位不能合并"); return; }
        GPiece partner = nearbyCandidate(gp, all, partners);
        if (partner == null) { logs.add("[Rsr] 相邻格没有可合并的军级单位"); return; }
        if (tInt(gp, 2, 0) != 0 || tInt(partner, 2, 0) != 0) { logs.add("[Rsr] 不在补给状态，不能合并"); return; }
        tSet(gp, 1, 2);
        tSet(gp, 23, 1);
        sendOffboard(partner, "Force Pool Box", logs);
        logs.add("[Rsr] " + gp.getName() + " 合并 " + partner.getName() + " 完成");
    }

    // ---------------- VP / buttons ----------------

    public String calculateVP(boolean log, List<GPiece> allPieces) {
        if (allPieces == null) return "0";
        int vpc = 0, vpu = 0, vpa = 0;
        int scenario = gInt(allPieces, 1, 6);
        for (GPiece p : allPieces) {
            if (p == null) continue;
            String map = mapName(p);
            if ("Main Map".equals(map)) {
                String mt = prop(p, "MarkerType");
                if ("Control".equals(mt) && "Axis".equals(prop(p, "Control"))) {
                    int vp = intProp(p, "VP", 0);
                    if (vp > 0) vpc += vp;
                }
                if ("Axis".equals(prop(p, "Side"))) {
                    int supply = tInt(p, 2, 0);
                    if (supply == 0) {
                        String ut = prop(p, "UnitType");
                        String tp = prop(p, "Type");
                        int step = tInt(p, 1, 1);
                        if ("AxisGermanTankCorps".equals(ut)) vpu += step >= 2 ? 8 : 6;
                        else if ("AxisGermanInfantryCorps".equals(ut)) vpu += step >= 2 ? 4 : 3;
                        else if ("AxisGermanMountainCorps".equals(ut)) vpu += step >= 2 ? 3 : 2;
                        else if ("AxisGermanTankBattlegroup".equals(ut)) vpu += step >= 2 ? 4 : 2;
                        else if ("AxisGermanTankDivision".equals(ut)) vpu += step >= 2 ? 4 : 2;
                        else if ("AxisGermanInfantryBattlegroup".equals(ut)
                            || "AxisGermanMountainBattlegroup".equals(ut)
                            || "AxisItalianArmy".equals(ut) || "AxisHungarianArmy".equals(ut)
                            || "AxisFinnishInfantryCorps".equals(ut)
                            || "AxisRomanianInfantryCorps".equals(ut)
                            || "AxisRomanianMountainCorps".equals(ut)) vpu += step;
                        else if ("Depot".equals(tp)) vpu += 2;
                        else if ("SecurityDivision".equals(ut)) vpu += 1;
                        else if ("Headquarters".equals(tp) || "Headquarters".equals(ut)) vpu += 1;
                        else if ("Airbase".equals(tp)) vpu += 4;
                    }
                }
            } else if (scenario == 3 && ("Offboard".equals(map) || "null".equals(map) || map.isEmpty())) {
                if ("Asset".equals(prop(p, "Type")) && "Eliminated Economic Assets".equals(prop(p, "CurrentZone"))) {
                    String at = prop(p, "AssetType");
                    vpa += "Oil".equals(at) ? 10 : ("Oil Pipeline".equals(at) ? 8 : 5);
                }
            }
        }
        int vpt = vpc + vpu + vpa;
        String level;
        if (scenario == 1) level = vpt <= 50 ? "Soviet Win" : vpt <= 57 ? "Nobody Wins" : "German Win";
        else if (scenario == 2) level = vpt <= 289 ? "Really Big Soviet Win" : vpt <= 309 ? "Big Soviet Win"
            : vpt <= 324 ? "Little Soviet Win" : vpt <= 335 ? "Little German Win" : vpt <= 350 ? "Big German Win" : "Really Big German Win";
        else if (scenario == 3) level = vpt <= 220 ? "Really Big Soviet Win" : vpt <= 240 ? "Big Soviet Win"
            : vpt <= 260 ? "Little Soviet Win" : vpt <= 280 ? "Nobody Wins" : vpt <= 300 ? "Little German Win"
            : vpt <= 320 ? "Big German Win" : "Really Big German Win";
        else level = vpt <= 450 ? "Really Big Soviet Win" : vpt <= 480 ? "Big Soviet Win"
            : vpt <= 510 ? "Little Soviet Win" : vpt <= 530 ? "Nobody Wins" : vpt <= 560 ? "Little German Win"
            : vpt <= 590 ? "Big German Win" : "Really Big German Win";
        return "Total VP: " + vpt + " (control: " + vpc + ", units: " + vpu + ", assets: " + vpa + ") - " + level;
    }

    /** Execute toolbar RsrButton actions. Returns log lines. */
    public List<String> performButton(String param, boolean alternate, List<GPiece> allPieces, Set<Long> shadeOut) {
        return performButton(param, alternate, allPieces, shadeOut, null);
    }

    public List<String> performButton(String param, boolean alternate, List<GPiece> allPieces,
                                      Set<Long> shadeOut, GPiece selected) {
        List<String> logs = new ArrayList<>();
        if (allPieces == null) allPieces = new ArrayList<>();
        String p = param == null ? "" : param;
        if ("vp".equals(p)) {
            logs.add("[Rsr] " + calculateVP(true, allPieces));
            return logs;
        }
        if (p.endsWith("Supply")) {
            Set<Long> set = supplyShadeHexes(p, allPieces);
            if (shadeOut != null) { shadeOut.clear(); shadeOut.addAll(set); }
            logs.add("[Rsr] 补给高亮 " + p + "：" + set.size() + " 个六角格");
            return logs;
        }
        if ("clear".equals(p)) {
            if (gInt(allPieces, 5, 0) <= 0) {
                logs.add("[Rsr] 没有进行中的战斗");
            } else {
                clearCombat(allPieces, logs);
            }
            return logs;
        }
        if ("advance".equals(p)) {
            if (gInt(allPieces, 5, 0) <= 0) {
                markCombatTarget(selected, allPieces, logs);
                if (gInt(allPieces, 5, 0) <= 0) return logs;
            }
            return resolveCombat(allPieces, logs);
        }
        if ("breakdown".equals(p)) {
            breakdown(selected, alternate, allPieces, logs);
            return logs;
        }
        if ("buildup".equals(p)) {
            buildup(selected, allPieces, logs);
            return logs;
        }
        if ("incorporate".equals(p)) {
            incorporate(selected, allPieces, logs);
            return logs;
        }
        return advancePhase(allPieces, logs);
    }

    private static int parseInt(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return def; }
    }

    private static double parseDouble(String s, double def) {
        try { return Double.parseDouble(s.trim()); } catch (Exception e) { return def; }
    }
}
