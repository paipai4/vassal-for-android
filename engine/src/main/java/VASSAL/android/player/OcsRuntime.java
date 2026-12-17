package VASSAL.android.player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Native port of net.cantab.hayward.george.OCS.Statics / StackOverride /
 * OcsCounter visibility rules (1914: Serbien and other OCS modules).
 */
public final class OcsRuntime {
    public static final int OCS_HIDDEN = 0;
    public static final int OCS_CONCEALED = 1;
    public static final int OCS_VISIBLE = 2;
    public static final int OCS_CHANGE = 3;

    public static final class Commander {
        public String name = "";
        public String password = "";
        public final boolean[] sidesCommanded = new boolean[2];
        public final boolean[] sidesRequested = new boolean[2];
        public final boolean[] sidesRejected = new boolean[2];
        public final boolean[] sidesAccepted = new boolean[2];

        public boolean isActive() {
            for (int i = 0; i < 2; i++) {
                if (sidesCommanded[i] || sidesRequested[i] || sidesRejected[i] || sidesAccepted[i]) {
                    return true;
                }
            }
            return false;
        }
    }

    public final VmodModule module;
    public boolean present;
    public boolean customEncoder;
    public boolean dragHandlerReplace;
    public String side0 = "Axis";
    public String side1 = "Soviet";
    public int moduleId = 1;
    public boolean hiddenMovementOff;
    public boolean rangeInUse;
    public boolean useFormations;
    public boolean hexRanges;
    public boolean useNearest;
    public int zoneSecurity = 2; // Visible=2, Masked=1, Invisible=0
    public int hexRangeAirHidden = 40;
    public int hexRangeHidden = 20;
    public int hexRangeConcealed = 10;
    public int hexRangeFlattened = 5;
    public double rangeAirHiddenPx = 0;
    public double rangeHiddenPx = 0;
    public double rangeConcealedPx = 0;
    public double rangeFlattenedPx = 0;
    public double hexSize = 100.0;
    public String mainMapName = "";
    public final boolean[] showPZs = new boolean[2];
    public final boolean[] showZOCs = new boolean[2];
    public final boolean[] showHQs = new boolean[2];
    public final boolean[] controlled = new boolean[2];
    public final List<Commander> commanders = new ArrayList<>();
    public Commander curCommander;
    public String[] scenarioInstructions;
    public int check = 1;
    private final Map<String, Integer> computedCheck = new HashMap<>();
    private static final ThreadLocal<Boolean> LEGACY_GUARD = ThreadLocal.withInitial(() -> Boolean.FALSE);

    public OcsRuntime(VmodModule module) {
        this.module = module;
    }

    /**
     * OCS BasicCommandEncoderOverride.convertOldPiece: saved games/vlogs written
     * by older OCS module versions contain plain BasicPiece/Embellishment chains
     * without the custom OCS counter decorator. Match the piece image/name
     * against the current palette and graft the OCS counter trait onto it.
     */
    public void convertLegacyPiece(List<Trait> traits) {
        if (module == null || traits == null || traits.isEmpty()) return;
        for (Trait t : traits) if (t != null && t.isOcs()) return;
        if (Boolean.TRUE.equals(LEGACY_GUARD.get())) return;
        Trait basic = null;
        for (Trait t : traits) if (t != null && "piece".equals(t.kind)) { basic = t; break; }
        if (basic == null) return;
        String name = basic.commonName == null ? "" : basic.commonName;
        String image = basic.imageName == null ? "" : basic.imageName;
        if (name.isEmpty() && image.isEmpty()) return;
        LEGACY_GUARD.set(Boolean.TRUE);
        try {
            Trait both = null;
            Trait singleImage = null;
            int imageMatches = 0;
            for (VmodModule.PalettePiece pp : module.palette) {
                if (pp == null || pp.pieceDef == null) continue;
                List<Trait> candidate = PieceDecoder.decode(module, pp.pieceDef);
                Trait cbasic = null, cocs = null;
                for (Trait ct : candidate) {
                    if (ct == null) continue;
                    if ("piece".equals(ct.kind) && cbasic == null) cbasic = ct;
                    if (ct.isOcs() && cocs == null) cocs = ct;
                }
                if (cocs == null || cbasic == null) continue;
                String ci = cbasic.imageName == null ? "" : cbasic.imageName;
                String cn = cbasic.commonName == null ? "" : cbasic.commonName;
                if (!image.isEmpty() && image.equals(ci)) {
                    imageMatches++;
                    singleImage = cocs;
                    if (name.equals(cn)) {
                        both = cocs;
                        break;
                    }
                }
            }
            Trait source = both != null ? both : (imageMatches == 1 ? singleImage : null);
            if (source != null) {
                Trait converted = new Trait();
                converted.kind = source.kind;
                converted.typeToken = source.typeToken;
                converted.stateToken = source.stateToken;
                converted.ocsSide = source.ocsSide;
                converted.ocsFactors = source.ocsFactors;
                converted.ocsDivision = source.ocsDivision;
                converted.ocsCategory = source.ocsCategory;
                converted.ocsLand = source.ocsLand;
                converted.ocsAttackCapable = source.ocsAttackCapable;
                converted.ocsDefensive = source.ocsDefensive;
                converted.ocsArtillery = source.ocsArtillery;
                converted.ocsHq = source.ocsHq;
                converted.ocsDivisionMarker = source.ocsDivisionMarker;
                converted.ocsTransport = source.ocsTransport;
                converted.ocsReserve = source.ocsReserve;
                converted.ocsLeader = source.ocsLeader;
                converted.ocsShip = source.ocsShip;
                converted.ocsAircraft = source.ocsAircraft;
                converted.ocsFighter = source.ocsFighter;
                converted.ocsAirbase = source.ocsAirbase;
                converted.ocsHedgehog = source.ocsHedgehog;
                converted.ocsSupply = source.ocsSupply;
                converted.ocsReplacement = source.ocsReplacement;
                converted.ocsGameMarker = source.ocsGameMarker;
                converted.ocsAttackMarker = source.ocsAttackMarker;
                converted.ocsReplaceCard = source.ocsReplaceCard;
                converted.ocsOver = source.ocsOver;
                converted.ocsUnder = source.ocsUnder;
                traits.add(converted);
            }
        } catch (Throwable ignored) {
        } finally {
            LEGACY_GUARD.set(Boolean.FALSE);
        }
    }

    public void configureFromModule() {
        if (module == null) return;
        if (!mainMapName.isEmpty()) return;
        for (VmodModule.MapDef md : module.maps) {
            if (md == null) continue;
            if (mainMapName.isEmpty()) mainMapName = md.name == null ? "" : md.name;
            for (VmodModule.BoardDef bd : md.boards) {
                if (mainMapName.isEmpty()) break;
                GridArea g = bd.backgroundGrid;
                if (g == null) {
                    for (GridArea z : bd.zones) {
                        if (z != null && z.terrainGrid) { g = z; break; }
                    }
                }
                if (g != null && g.gridType == GridArea.TYPE_HEX && g.dy > 0) {
                    hexSize = g.dy;
                    break;
                }
            }
            if (hexSize > 0) break;
        }
        if (hexSize <= 0) hexSize = 100.0;
        updateRangePixels();
        bumpCheck();
    }

    public void updateRangePixels() {
        rangeAirHiddenPx = convHexToPx(hexRangeAirHidden);
        rangeHiddenPx = convHexToPx(hexRangeHidden);
        rangeConcealedPx = convHexToPx(hexRangeConcealed);
        rangeFlattenedPx = convHexToPx(hexRangeFlattened);
    }

    public double convHexToPx(int n) {
        return n * hexSize + hexSize * 0.5;
    }

    public int convPxToHex(double n) {
        return (int) (n / Math.max(1.0, hexSize));
    }

    // ---------------- Flight / air range / map ranges (DragHandlerReplace) ----------------

    public static final class FlightEntry {
        public float x;
        public float y;
        public int distance;
    }

    public static final class FlightInfo {
        public final List<FlightEntry> entries = new ArrayList<>();
        public String zoneName = "";
        public String side = "";
    }

    private GridArea primaryHexGrid() {
        if (module == null) return null;
        if (mainMapName.isEmpty()) configureFromModule();
        VmodModule.MapDef md = module.findMap(mainMapName);
        if (md == null) md = module.getMainMap();
        if (md == null) return null;
        for (VmodModule.BoardDef bd : md.boards) {
            if (bd == null) continue;
            if (bd.backgroundGrid != null && bd.backgroundGrid.gridType == GridArea.TYPE_HEX) {
                return bd.backgroundGrid;
            }
            for (GridArea z : bd.zones) {
                if (z != null && z.gridType == GridArea.TYPE_HEX) return z;
            }
        }
        return null;
    }

    /** MapGrid.range equivalent, used by StackOverride.hasRangeEffect and flight drag. */
    public int mapRange(float x1, float y1, float x2, float y2) {
        if (hexRanges) {
            GridArea g = primaryHexGrid();
            if (g != null) return GridSnap.rangeArea(g, x1, y1, x2, y2);
        }
        return (int) Math.hypot(x2 - x1, y2 - y1);
    }

    /** Same as mapRange but always hex distance (for OCS Range Options). */
    public int hexRange(float x1, float y1, float x2, float y2) {
        GridArea g = primaryHexGrid();
        if (g != null) return GridSnap.rangeArea(g, x1, y1, x2, y2);
        return (int) (Math.hypot(x2 - x1, y2 - y1) / Math.max(1.0, hexSize));
    }

    /**
     * OCS MarkerReader.resolveMapHex approximation for OcsAirZone entrypoints.
     * OCS hex labels look like A12.34 / Z12.34; the grid coordinates are converted
     * to world pixels with the module HexGrid geometry.
     */
    public float[] resolveOcsHexCoordinate(String label) {
        if (label == null) return null;
        String s = label.trim();
        if (s.isEmpty()) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern
            .compile("([A-Za-z]*)(\\d+)\\.(\\d+)").matcher(s);
        if (!m.find()) return null;
        int row = 1, col = 1;
        try {
            row = Integer.parseInt(m.group(2));
            col = Integer.parseInt(m.group(3));
        } catch (Exception e) {
            return null;
        }
        GridArea g = primaryHexGrid();
        if (g == null) {
            return new float[]{col * (float) hexSize, row * (float) hexSize};
        }
        double dx = g.dx > 0 ? g.dx : hexSize;
        double dy = g.dy > 0 ? g.dy : hexSize;
        double off = (col % 2 != 0) ? dy / 2.0 : 0.0;
        float lx = (float) (g.ox + col * dx);
        float ly = (float) (g.oy + row * dy + off);
        if (g.sideways) {
            float t = lx; lx = ly; ly = t;
        }
        float[] snapped = GridSnap.snapArea(g, lx, ly);
        return snapped != null ? snapped : new float[]{lx, ly};
    }

    /** DragHandlerReplace.myDragHandler setup: all dragged pieces must be aircraft. */
    public FlightInfo beginFlight(GPiece p, List<GPiece> group, List<GPiece> allPieces) {
        if (p == null || group == null || group.isEmpty() || !present) return null;
        Trait pt = ocsTrait(p);
        if (pt == null || !pt.ocsAircraft) return null;
        long px = 0, py = 0;
        for (GPiece q : group) {
            if (q == null) continue;
            Trait t = ocsTrait(q);
            if (t == null || !t.ocsAircraft) return null;
            long qx = Math.round(q.x), qy = Math.round(q.y);
            if (px == 0 && py == 0) { px = qx; py = qy; }
            else if (Math.abs(px - qx) > 2 || Math.abs(py - qy) > 2) return null;
        }
        if (mainMapName.isEmpty()) configureFromModule();
        VmodModule.MapDef md = module == null ? null : module.findMap(mainMapName);
        if (md == null && module != null) md = module.getMainMap();
        if (md == null) return null;
        FlightInfo info = new FlightInfo();
        VmodModule.ZoneInfo zone = findOcsZone(md, p);
        if (zone != null && (zone.ocsZoneKind == 3 || zone.ocsZoneKind == 4)) {
            info.zoneName = zone.name;
            for (String entry : zone.ocsEntryPoints) {
                if (entry == null || entry.trim().isEmpty()) continue;
                String s = entry.trim();
                int dist = 0;
                int eq = s.lastIndexOf('=');
                if (eq > 0) {
                    try { dist = Integer.parseInt(s.substring(eq + 1).trim()); } catch (Exception ignored) {}
                    s = s.substring(0, eq).trim();
                }
                if (zone.ocsZoneKind == 4) {
                    // OcsAirZoneKorea names pieces on the map as entry points.
                    if (allPieces != null) {
                        for (GPiece q : allPieces) {
                            if (q != null && s.equals(q.getName())) {
                                FlightEntry e = new FlightEntry();
                                e.x = q.x; e.y = q.y; e.distance = 0;
                                info.entries.add(e);
                                break;
                            }
                        }
                    }
                } else {
                    float[] ep = resolveOcsHexCoordinate(s);
                    if (ep != null) {
                        FlightEntry e = new FlightEntry();
                        e.x = ep[0]; e.y = ep[1]; e.distance = dist;
                        info.entries.add(e);
                    }
                }
            }
            if (!info.entries.isEmpty()) return info;
            info.entries.clear();
        }
        FlightEntry here = new FlightEntry();
        here.x = p.x; here.y = p.y; here.distance = 0;
        info.entries.add(here);
        return info;
    }

    /**
     * DragHandlerReplace.updateRange: nearest entrypoint distance to the cursor,
     * honoring the "use nearest AEP" option. Returns the remaining range number.
     */
    public int flightRange(FlightInfo info, float tx, float ty) {
        if (info == null || info.entries.isEmpty()) return 0;
        int n = 100000;
        if (mainMapName.isEmpty()) configureFromModule();
        VmodModule.MapDef md = module == null ? null : module.findMap(mainMapName);
        VmodModule.ZoneInfo zone = md == null ? null : findOcsZoneAt(md, tx, ty);
        if (zone != null && (zone.ocsZoneKind == 3 || zone.ocsZoneKind == 4)) {
            List<FlightEntry> targets = new ArrayList<>();
            for (String entry : zone.ocsEntryPoints) {
                if (entry == null || entry.trim().isEmpty()) continue;
                String s = entry.trim();
                int dist = 0;
                int eq = s.lastIndexOf('=');
                if (eq > 0) {
                    try { dist = Integer.parseInt(s.substring(eq + 1).trim()); } catch (Exception ignored) {}
                    s = s.substring(0, eq).trim();
                }
                float[] pt;
                if (zone.ocsZoneKind == 4) {
                    pt = null; // Korea entry points are piece names; cannot resolve off-hand without list
                } else {
                    pt = resolveOcsHexCoordinate(s);
                }
                if (pt != null) {
                    FlightEntry e = new FlightEntry();
                    e.x = pt[0]; e.y = pt[1]; e.distance = dist;
                    targets.add(e);
                }
            }
            if (!targets.isEmpty()) {
                for (FlightEntry from : info.entries) {
                    for (FlightEntry to : targets) {
                        int d;
                        if (Math.abs(from.x - to.x) < 0.01f && Math.abs(from.y - to.y) < 0.01f) {
                            d = Math.abs(from.distance - to.distance);
                        } else {
                            d = from.distance + to.distance + hexRange(from.x, from.y, to.x, to.y);
                        }
                        if (d < n) n = d;
                    }
                }
                return n;
            }
        }
        int best = 1000000;
        for (FlightEntry e : info.entries) {
            int d = hexRange(e.x, e.y, tx, ty) + (useNearest ? 0 : e.distance);
            if (d < best) {
                best = d;
                n = d + (useNearest ? e.distance : 0);
            }
        }
        return n;
    }

    private VmodModule.ZoneInfo findOcsZoneAt(VmodModule.MapDef md, float x, float y) {
        if (md == null) return null;
        for (VmodModule.BoardDef bd : md.boards) {
            if (bd == null) continue;
            for (VmodModule.ZoneInfo zi : bd.zoneInfos) {
                if (zi == null || zi.path == null || zi.ocsZoneKind == 0) continue;
                if (GridSnap.pointInPolygon(zi.path, x, y)) return zi;
            }
        }
        return null;
    }

    // ---------------- OCS views (MapOverride) encoding helpers ----------------

    /** Append one MapOverride.aRestrict in VASSAL SequenceEncoder field order. */
    public static void appendOcsView(Seq.Encoder enc, VmodModule.MapDef.OcsView v) {
        if (enc == null || v == null) return;
        enc.append(v.name == null ? "" : v.name);
        if (v.owner != null) { enc.append(true); enc.append(v.owner); } else enc.append(false);
        if (v.hasHere) {
            enc.append(true);
            enc.append(v.x); enc.append(v.y); enc.append(v.w); enc.append(v.h);
        } else enc.append(false);
        enc.append(v.lastZoom);
        if (v.hasLast) { enc.append(true); enc.append(v.lastX); enc.append(v.lastY); } else enc.append(false);
        enc.append(v.startZoom);
        if (v.hasInitial) { enc.append(true); enc.append(v.initX); enc.append(v.initY); } else enc.append(false);
    }

    /** Encode OCS-new-view / OCS-moved-view / OCS-views commands. */
    public static String encodeOcsViewCommand(VmodModule.MapDef md, String kind, VmodModule.MapDef.OcsView v) {
        if (md == null || kind == null) return "";
        Seq.Encoder enc = new Seq.Encoder('\t');
        enc.append(kind);
        enc.append(md.fileName != null && !md.fileName.isEmpty() ? md.fileName
            : (md.name == null ? "" : md.name));
        if ("OCS-views".equals(kind)) {
            enc.append(md.ocsViews.size());
            for (VmodModule.MapDef.OcsView ov : md.ocsViews) appendOcsView(enc, ov);
            enc.append(md.ocsDefaultZoom);
        } else if (v != null) {
            appendOcsView(enc, v);
        }
        return enc.getValue();
    }

    public static int moduleIdFromName(String s) {
        if (s == null) return 1;
        String v = s.trim();
        if ("Baltic Gap".equalsIgnoreCase(v)) return 1;
        if ("Case Blue".equalsIgnoreCase(v)) return 2;
        if ("DAK".equalsIgnoreCase(v)) return 3;
        if ("Korea".equalsIgnoreCase(v)) return 4;
        if ("Tunisia".equalsIgnoreCase(v)) return 5;
        if ("Hube's Pocket".equalsIgnoreCase(v)) return 6;
        if ("Sicily".equalsIgnoreCase(v)) return 7;
        if ("Burma".equalsIgnoreCase(v)) return 8;
        if ("The Blitzkrieg Legend".equalsIgnoreCase(v)) return 9;
        if ("Hungarian Rhapsody".equalsIgnoreCase(v)) return 10;
        if ("Reluctant Enemies".equalsIgnoreCase(v)) return 11;
        if ("Beyond The Rhine".equalsIgnoreCase(v)) return 12;
        if ("Italy".equalsIgnoreCase(v)) return 13;
        return 1;
    }

    public String sideName(int side) {
        return side == 0 ? side0 : side == 1 ? side1 : "Neutral";
    }

    public void bumpCheck() {
        check++;
        computedCheck.clear();
    }

    public static Trait ocsTrait(GPiece p) {
        if (p == null) return null;
        for (Trait t : p.traits) {
            if (t != null && t.isOcs()) return t;
        }
        return null;
    }

    public static boolean isOcsPiece(GPiece p) {
        return ocsTrait(p) != null;
    }

    public static int pieceSide(GPiece p) {
        Trait t = ocsTrait(p);
        return t == null ? -1 : t.ocsSide;
    }

    public static String pieceCategory(GPiece p) {
        Trait t = ocsTrait(p);
        return t == null ? "" : t.ocsCategory;
    }

    public boolean isMapNull(GPiece p) {
        if (p == null) return true;
        Trait b = p.basic();
        String m = b == null ? "" : (b.mapName == null ? "" : b.mapName);
        return m.isEmpty() || "null".equals(m);
    }

    public boolean userCanSee(GPiece p) {
        if (p == null) return false;
        if (isMapNull(p)) return true;
        return p.getOcsSecurity() != OCS_HIDDEN;
    }

    public boolean userCanChange(GPiece p) {
        if (hiddenMovementOff) return true;
        if (p == null) return false;
        if (isMapNull(p)) {
            int side = pieceSide(p);
            if (side < 0) return controlled[0] || controlled[1];
            return side < 2 && controlled[side];
        }
        return p.getOcsSecurity() == OCS_CHANGE;
    }

    public boolean isMasked(GPiece p) {
        return p != null && present && isOcsPiece(p) && !hiddenMovementOff
            && p.getOcsSecurity() == OCS_CONCEALED;
    }

    // ---------------- Commanders / Statics ----------------

    public Commander findCommander(String name, String password) {
        if (name == null) name = "";
        if (password == null) password = "";
        for (Commander c : commanders) {
            if (c != null && name.equals(c.name) && password.equals(c.password)) return c;
        }
        return null;
    }

    public Commander findOrCreateCommander(String name, String password) {
        Commander c = findCommander(name, password);
        if (c == null) {
            c = new Commander();
            c.name = name == null ? "" : name;
            c.password = password == null ? "" : password;
            commanders.add(c);
        }
        return c;
    }

    public void userIdChanged(String name, String password) {
        curCommander = null;
        controlled[0] = false;
        controlled[1] = false;
        Commander c = findCommander(name, password);
        if (c == null) {
            c = new Commander();
            c.name = name == null ? "" : name;
            c.password = password == null ? "" : password;
            commanders.add(c);
        }
        curCommander = c;
        for (int i = 0; i < 2; i++) controlled[i] = c.sidesCommanded[i];
        bumpCheck();
    }

    public void doCommand(Commander c, int command, int side, boolean state) {
        if (c == null || side < 0 || side > 1) return;
        if (command == 0) {
            c.sidesCommanded[side] = state;
            if (state) {
                c.sidesRequested[side] = false;
                c.sidesRejected[side] = false;
                c.sidesAccepted[side] = false;
            } else {
                c.sidesRequested[side] = false;
                c.sidesRejected[side] = false;
                c.sidesAccepted[side] = false;
            }
            if (c == curCommander) controlled[side] = state;
        } else if (command == 1) {
            c.sidesRequested[side] = state;
            if (state) {
                c.sidesRejected[side] = false;
                c.sidesAccepted[side] = false;
            } else {
                c.sidesRejected[side] = true;
                c.sidesAccepted[side] = false;
            }
        }
        bumpCheck();
    }

    public String encodeCommanderCommand(Commander c, int command, int side, boolean state) {
        if (c == null) return "";
        return "OCS-cmd\t" + c.name + "\t" + c.password + "\t" + command + "\t" + side + "\t" + state;
    }

    public void applyCommanderCommand(String name, String password, int command, int side, boolean state) {
        Commander c = findOrCreateCommander(name, password);
        doCommand(c, command, side, state);
    }

    /** Parse OCS-cmd payload (name, password, command, side, state). */
    public void applyOnlineCmdTokens(List<String> tok) {
        if (tok == null || tok.size() < 5) return;
        try {
            String name = tok.get(0), pw = tok.get(1);
            int cmd = Integer.parseInt(tok.get(2).trim());
            int side = Integer.parseInt(tok.get(3).trim());
            boolean state = "true".equalsIgnoreCase(tok.get(4).trim());
            applyCommanderCommand(name, pw, cmd, side, state);
        } catch (Exception ignored) {
        }
    }

    /** Apply OCS-* restore/state stream commands (OCS-board / OCS-res / OCS-scen / views). */
    public boolean applyRestoreStreamCommand(VmodModule mod, String cmd) {
        if (mod == null || cmd == null) return false;
        List<String> tok = Seq.split(cmd, '\t');
        if (tok.isEmpty()) return false;
        String kind = tok.get(0);
        if ("OCS-board".equals(kind)) {
            if (tok.size() < 4) return true;
            String mapName = tok.get(1), boardName = tok.get(2);
            int n;
            try { n = Integer.parseInt(tok.get(3).trim()); } catch (Exception e) { n = 0; }
            VmodModule.MapDef md = mod.findMap(mapName);
            if (md == null) return true;
            VmodModule.BoardDef bd = null;
            for (VmodModule.BoardDef b : md.boards) {
                if (b != null && boardName.equals(b.name)) { bd = b; break; }
            }
            if (bd == null) return true;
            bd.setupLines.clear();
            int p = 4;
            for (int i = 0; i < n && p + 4 < tok.size(); i++) {
                VmodModule.BoardDef.SetupLine l = new VmodModule.BoardDef.SetupLine();
                l.text = tok.get(p++);
                try { l.font = Integer.parseInt(tok.get(p++).trim()); } catch (Exception e) { l.font = 0; }
                try { l.height = Integer.parseInt(tok.get(p++).trim()); } catch (Exception e) { l.height = 32; }
                try { l.y = Integer.parseInt(tok.get(p++).trim()); } catch (Exception e) { l.y = 24; }
                try { l.width = Integer.parseInt(tok.get(p++).trim()); } catch (Exception e) { l.width = 500; }
                bd.setupLines.add(l);
            }
            return true;
        }
        if ("OCS-scen".equals(kind)) {
            if (tok.size() < 2) return true;
            int n;
            try { n = Integer.parseInt(tok.get(1).trim()); } catch (Exception e) { n = 0; }
            String[] arr = new String[Math.max(0, n)];
            for (int i = 0; i < n && 2 + i < tok.size(); i++) arr[i] = tok.get(2 + i);
            scenarioInstructions = arr;
            return true;
        }
        if ("OCS-res".equals(kind)) {
            int p = 1;
            try {
                if (p < tok.size()) hiddenMovementOff = parseBool(tok.get(p++), false);
                if (p < tok.size()) rangeInUse = parseBool(tok.get(p++), false);
                if (p < tok.size()) zoneSecurity = parseInt(tok.get(p++), 2);
                if (p < tok.size()) hexRangeAirHidden = parseInt(tok.get(p++), 40);
                if (p < tok.size()) hexRangeHidden = parseInt(tok.get(p++), 20);
                if (p < tok.size()) hexRangeConcealed = parseInt(tok.get(p++), 10);
                if (p < tok.size()) hexRangeFlattened = parseInt(tok.get(p++), 5);
                updateRangePixels();
                int nCmd = p < tok.size() ? parseInt(tok.get(p++), 0) : 0;
                commanders.clear();
                for (int i = 0; i < nCmd && p < tok.size(); i++) {
                    Commander c = new Commander();
                    c.name = tok.get(p++);
                    if (p < tok.size()) c.password = tok.get(p++);
                    for (int j = 0; j < 2 && p < tok.size(); j++) c.sidesCommanded[j] = parseBool(tok.get(p++), false);
                    for (int j = 0; j < 2 && p < tok.size(); j++) c.sidesRequested[j] = parseBool(tok.get(p++), false);
                    for (int j = 0; j < 2 && p < tok.size(); j++) c.sidesRejected[j] = parseBool(tok.get(p++), false);
                    for (int j = 0; j < 2 && p < tok.size(); j++) c.sidesAccepted[j] = parseBool(tok.get(p++), false);
                    commanders.add(c);
                }
                int nScen = p < tok.size() ? parseInt(tok.get(p++), 0) : 0;
                String[] arr = new String[Math.max(0, nScen)];
                for (int i = 0; i < nScen && p < tok.size(); i++) arr[i] = tok.get(p++);
                scenarioInstructions = arr;
                if (p < tok.size()) useFormations = parseBool(tok.get(p++), false);
                if (p < tok.size()) hexRanges = parseBool(tok.get(p++), false);
                if (curCommander != null) {
                    Commander found = findCommander(curCommander.name, curCommander.password);
                    curCommander = found;
                    if (curCommander != null) {
                        controlled[0] = curCommander.sidesCommanded[0];
                        controlled[1] = curCommander.sidesCommanded[1];
                    }
                }
                bumpCheck();
            } catch (Exception ignored) {
            }
            return true;
        }
        if ("OCS-views".equals(kind) || "OCS-new-view".equals(kind) || "OCS-moved-view".equals(kind)) {
            if (tok.size() < 3) return true;
            String mapId = tok.get(1);
            VmodModule.MapDef md = mod.findMap(mapId);
            if (md == null) return true;
            int p = 2;
            try {
                if ("OCS-views".equals(kind)) {
                    int n = parseInt(tok.get(p++), 0);
                    md.ocsViews.clear();
                    for (int i = 0; i < n && p < tok.size(); i++) {
                        VmodModule.MapDef.OcsView v = parseOcsView(tok, p);
                        if (v == null) break;
                        p = viewNext;
                        md.ocsViews.add(v);
                    }
                    if (p < tok.size()) md.ocsDefaultZoom = parseDouble(tok.get(p++), 1.0);
                    md.ocsActiveView = 0;
                } else if ("OCS-new-view".equals(kind)) {
                    VmodModule.MapDef.OcsView v = parseOcsView(tok, p);
                    if (v != null) {
                        if (v.owner == null) v.owner = "";
                        md.ocsViews.add(v);
                    }
                } else {
                    VmodModule.MapDef.OcsView nv = parseOcsView(tok, p);
                    if (nv != null) {
                        for (VmodModule.MapDef.OcsView v : md.ocsViews) {
                            boolean sameOwner = (v.owner == null && nv.owner == null)
                                || (v.owner != null && v.owner.equals(nv.owner));
                            boolean sameHere = v.hasHere == nv.hasHere && (!v.hasHere
                                || (v.x == nv.x && v.y == nv.y && v.w == nv.w && v.h == nv.h));
                            if (nv.name.equals(v.name) && sameOwner && sameHere) {
                                v.lastZoom = nv.lastZoom;
                                v.hasLast = nv.hasLast;
                                v.lastX = nv.lastX;
                                v.lastY = nv.lastY;
                            }
                        }
                    }
                }
                bumpCheck();
            } catch (Exception ignored) {
            }
            return true;
        }
        if ("PLAYER".equals(kind)) return true;
        return false;
    }

    private static boolean parseBool(String s, boolean def) {
        if (s == null) return def;
        String v = s.trim();
        if ("true".equalsIgnoreCase(v)) return true;
        if ("false".equalsIgnoreCase(v)) return false;
        return def;
    }

    private static double parseDouble(String s, double def) {
        try { return Double.parseDouble(s.trim()); } catch (Exception e) { return def; }
    }

    private static int[] viewParsePos = new int[1];
    private static int viewNext;

    private static VmodModule.MapDef.OcsView parseOcsView(List<String> tok, int start) {
        int p = start;
        if (p >= tok.size()) return null;
        try {
            VmodModule.MapDef.OcsView v = new VmodModule.MapDef.OcsView();
            v.name = tok.get(p++);
            if (p < tok.size() && parseBool(tok.get(p++), false)) {
                if (p < tok.size()) v.owner = tok.get(p++);
            }
            if (p < tok.size() && parseBool(tok.get(p++), false)) {
                v.hasHere = true;
                v.x = parseInt(tok.get(p++), 0);
                v.y = parseInt(tok.get(p++), 0);
                v.w = parseInt(tok.get(p++), 0);
                v.h = parseInt(tok.get(p++), 0);
            }
            if (p < tok.size()) v.lastZoom = parseDouble(tok.get(p++), 1.0);
            if (p < tok.size() && parseBool(tok.get(p++), false)) {
                v.hasLast = true;
                v.lastX = parseInt(tok.get(p++), 0);
                v.lastY = parseInt(tok.get(p++), 0);
            }
            if (p < tok.size()) v.startZoom = parseDouble(tok.get(p++), 1.0);
            if (p < tok.size() && parseBool(tok.get(p++), false)) {
                v.hasInitial = true;
                v.initX = parseInt(tok.get(p++), 0);
                v.initY = parseInt(tok.get(p++), 0);
            }
            viewNext = p;
            return v;
        } catch (Exception e) {
            return null;
        }
    }

    private static int parseInt(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return def; }
    }

    // ---------------- Visibility (StackOverride) ----------------

    public void applyVisibility(VmodModule.MapDef md, List<GPiece> list, boolean mainMap) {
        if (!present || md == null || list == null || list.isEmpty()) return;
        configureFromModule();
        String key = md.name == null ? "" : md.name;
        Integer done = computedCheck.get(key);
        if (done != null && done == check) return;
        computedCheck.put(key, check);
        if (hiddenMovementOff) {
            for (GPiece p : list) {
                if (p != null && isOcsPiece(p)) p.setOcsSecurity(OCS_CHANGE);
            }
            return;
        }
        // Group into stacks in list order (bottom -> top).
        boolean[] used = new boolean[list.size()];
        for (int i = 0; i < list.size(); i++) {
            if (used[i]) continue;
            GPiece seed = list.get(i);
            if (seed == null) { used[i] = true; continue; }
            List<GPiece> stack = new ArrayList<>();
            for (int j = i; j < list.size(); j++) {
                if (used[j]) continue;
                GPiece q = list.get(j);
                if (q != null && Math.abs(q.x - seed.x) <= 2.5f && Math.abs(q.y - seed.y) <= 2.5f) {
                    used[j] = true;
                    stack.add(q);
                }
            }
            int n = mainMap ? 1 : zoneSecurity;
            VmodModule.ZoneInfo zone = findOcsZone(md, seed);
            changeControl(stack);
            // StackOverride.calculateVisibility: an AttackMarker makes the whole
            // stack accessible (security 3) before any fog calculation.
            if (hasAttackMarker(stack)) {
                setStackSec(stack, OCS_CHANGE);
                continue;
            }
            if (zone != null && zone.ocsZoneKind == 1) {
                // StackOverride.calculateVisibilityHexZone combines every stack in
                // the same OcsHexZone (sorted by y then x) into one virtual stack.
                List<GPiece> combined = new ArrayList<>();
                List<List<GPiece>> stacks = new ArrayList<>();
                for (int j = 0; j < list.size(); j++) {
                    GPiece q = list.get(j);
                    if (q == null || used[j]) continue;
                    if (findOcsZone(md, q) != zone) continue;
                    List<GPiece> st = new ArrayList<>();
                    for (int k = 0; k < list.size(); k++) {
                        GPiece r = list.get(k);
                        if (r == null || used[k]) continue;
                        if (Math.abs(r.x - q.x) <= 2.5f && Math.abs(r.y - q.y) <= 2.5f) {
                            used[k] = true;
                            st.add(r);
                        }
                    }
                    if (!st.isEmpty()) stacks.add(st);
                }
                stacks.sort((a, b) -> {
                    GPiece pa = a.get(0), pb = b.get(0);
                    int c = Float.compare(pa.y, pb.y);
                    return c != 0 ? c : Float.compare(pa.x, pb.x);
                });
                for (List<GPiece> st : stacks) combined.addAll(st);
                if (!combined.isEmpty()) {
                    changeControl(combined);
                    if (hasAttackMarker(combined)) setStackSec(combined, OCS_CHANGE);
                    else stackVisibility(combined, zoneSecurity);
                }
                continue;
            }
            if (zone != null && zone.ocsZoneKind == 2) {
                int zs = zone.ocsSideName != null && zone.ocsSideName.equals(side0) ? 0
                    : (zone.ocsSideName != null && zone.ocsSideName.equals(side1) ? 1 : -1);
                if (zs < 0 || (zs < 2 && controlled[zs])) {
                    for (GPiece p : stack) if (p != null && isOcsPiece(p)) p.setOcsSecurity(OCS_CHANGE);
                } else {
                    applySideZone(stack, zoneSecurity);
                }
                continue;
            }
            if (mainMap && zone == null && rangeInUse) {
                int hr = hasRangeEffect(list, stack);
                if (hr >= 0) n = hr;
            }
            stackVisibility(stack, n);
        }
    }

    private VmodModule.ZoneInfo findOcsZone(VmodModule.MapDef md, GPiece p) {
        if (md == null || p == null) return null;
        for (VmodModule.BoardDef bd : md.boards) {
            if (bd == null) continue;
            for (VmodModule.ZoneInfo zi : bd.zoneInfos) {
                if (zi == null || zi.path == null || zi.ocsZoneKind == 0) continue;
                if (GridSnap.pointInPolygon(zi.path, p.x, p.y)) return zi;
            }
        }
        return null;
    }

    private void applySideZone(List<GPiece> stack, int n) {
        for (GPiece p : stack) {
            Trait t = ocsTrait(p);
            if (t == null) continue;
            if (t.ocsAircraft || "Land".equals(t.ocsCategory) || t.ocsShip
                || "Unit".equals(t.ocsCategory)) {
                p.setOcsSecurity(n);
            } else if (t.ocsGameMarker) {
                p.setOcsSecurity(OCS_CHANGE);
            } else {
                p.setOcsSecurity(OCS_HIDDEN);
            }
        }
    }

    private void changeControl(List<GPiece> stack) {
        int commonLand = -1;
        boolean landMixed = false;
        for (GPiece p : stack) {
            Trait t = ocsTrait(p);
            if (t == null || !"Land".equals(t.ocsCategory) || t.ocsSide < 0) continue;
            if (commonLand < 0) commonLand = t.ocsSide;
            else if (commonLand != t.ocsSide) landMixed = true;
        }
        if (!landMixed && commonLand >= 0) {
            for (GPiece p : stack) {
                Trait t = ocsTrait(p);
                if (t != null && "Controlled".equals(t.ocsCategory)) t.ocsSide = commonLand;
            }
            return;
        }
        boolean hasLand = false;
        for (GPiece p : stack) {
            Trait t = ocsTrait(p);
            if (t != null && "Land".equals(t.ocsCategory)) { hasLand = true; break; }
        }
        if (hasLand) return;
        int commonTrans = -1;
        boolean mixed = false;
        for (GPiece p : stack) {
            Trait t = ocsTrait(p);
            if (t == null || (!t.ocsTransport && !t.ocsReplacement) || t.ocsSide < 0) continue;
            if (commonTrans < 0) commonTrans = t.ocsSide;
            else if (commonTrans != t.ocsSide) mixed = true;
        }
        if (commonTrans >= 0 && !mixed) {
            for (GPiece p : stack) {
                Trait t = ocsTrait(p);
                if (t != null && t.ocsSupply) t.ocsSide = commonTrans;
            }
        }
    }

    private int sideInHex(List<GPiece> stack) {
        int side = -1;
        for (GPiece p : stack) {
            Trait t = ocsTrait(p);
            if (t == null || t.ocsSide < 0) continue;
            if (side < 0) side = t.ocsSide;
            else if (side != t.ocsSide) return -2;
        }
        return side;
    }

    private boolean isFriendlyTo(List<GPiece> stack, int side) {
        for (GPiece p : stack) {
            Trait t = ocsTrait(p);
            if (t == null || t.ocsSide != side) continue;
            if (t.ocsAircraft || t.ocsShip || t.ocsReserve || t.ocsDivisionMarker || t.ocsLeader) continue;
            return true;
        }
        return false;
    }

    private boolean hasAttackMarker(List<GPiece> stack) {
        for (GPiece p : stack) {
            Trait t = ocsTrait(p);
            if (t != null && t.ocsAttackMarker) return true;
        }
        return false;
    }

    private void setStackSec(List<GPiece> stack, int sec) {
        for (GPiece p : stack) {
            if (p != null) p.setOcsSecurity(sec);
        }
    }

    private void applyAirHidden(List<GPiece> stack) {
        for (GPiece p : stack) {
            Trait t = ocsTrait(p);
            if (t == null) continue;
            boolean accessible = false;
            if ("Controlled".equals(t.ocsCategory) || "Unit".equals(t.ocsCategory) || "Land".equals(t.ocsCategory)) {
                accessible = t.ocsSide == -1 || (t.ocsSide >= 0 && t.ocsSide < 2 && controlled[t.ocsSide]);
            }
            p.setOcsSecurity(accessible ? OCS_CHANGE : OCS_HIDDEN);
        }
    }

    private void applyHidden(List<GPiece> stack) {
        boolean airbaseSeen = false;
        for (int i = stack.size() - 1; i >= 0; i--) {
            GPiece p = stack.get(i);
            Trait t = ocsTrait(p);
            if (t == null) continue;
            boolean accessible = blFor(stack, i);
            if (accessible) { p.setOcsSecurity(OCS_CHANGE); continue; }
            if (t.ocsAirbase) { airbaseSeen = true; p.setOcsSecurity(OCS_VISIBLE); }
            else if (t.ocsShip) p.setOcsSecurity(OCS_VISIBLE);
            else if (t.ocsAircraft && !airbaseSeen) p.setOcsSecurity(OCS_VISIBLE);
            else p.setOcsSecurity(OCS_HIDDEN);
        }
    }

    private void applyConcealedLevel(List<GPiece> stack, boolean bl) {
        boolean airbaseSeen = false;
        boolean firstLand = false;
        for (int i = stack.size() - 1; i >= 0; i--) {
            GPiece p = stack.get(i);
            Trait t = ocsTrait(p);
            if (t == null) continue;
            boolean accessible = blFor(stack, i);
            if (accessible) { p.setOcsSecurity(OCS_CHANGE); continue; }
            if (t.ocsAirbase) { airbaseSeen = true; p.setOcsSecurity(OCS_VISIBLE); }
            else if (t.ocsShip) p.setOcsSecurity(OCS_VISIBLE);
            else if (t.ocsAircraft && !airbaseSeen) p.setOcsSecurity(OCS_VISIBLE);
            else if ("Land".equals(t.ocsCategory)) {
                if (!(bl && firstLand)) {
                    p.setOcsSecurity(OCS_CONCEALED);
                    firstLand = true;
                } else p.setOcsSecurity(OCS_HIDDEN);
            } else if (t.ocsDivisionMarker) {
                p.setOcsSecurity(OCS_HIDDEN);
            } else p.setOcsSecurity(OCS_HIDDEN);
        }
    }

    private int hasRangeEffect(List<GPiece> mapList, List<GPiece> stack) {
        int n = sideInHex(stack);
        if (n < 0) return hexRangeFlattened == 0 ? 0 : 1;
        int enemy = n == 0 ? 1 : 0;
        int minD = Integer.MAX_VALUE;
        boolean[] used = new boolean[mapList.size()];
        GPiece seed = stack.get(0);
        for (int i = 0; i < mapList.size(); i++) {
            if (used[i]) continue;
            GPiece p = mapList.get(i);
            if (p == null) { used[i] = true; continue; }
            List<GPiece> fs = new ArrayList<>();
            for (int j = i; j < mapList.size(); j++) {
                if (used[j]) continue;
                GPiece q = mapList.get(j);
                if (q != null && Math.abs(q.x - p.x) <= 2.5f && Math.abs(q.y - p.y) <= 2.5f) {
                    used[j] = true;
                    fs.add(q);
                }
            }
            if (fs == stack || !isFriendlyTo(fs, enemy)) continue;
            float sx = seed.x, sy = seed.y;
            float px = p.x, py = p.y;
            if (mainMapName.isEmpty()) configureFromModule();
            VmodModule.MapDef md = module == null ? null : module.findMap(mainMapName);
            if (md != null) {
                VmodModule.ZoneInfo sz = findOcsZone(md, seed);
                if (sz != null && sz.ocsZoneKind == 1) { sx = sz.cx; sy = sz.cy; }
                VmodModule.ZoneInfo pz = findOcsZone(md, p);
                if (pz != null && pz.ocsZoneKind == 1) { px = pz.cx; py = pz.cy; }
            }
            int d;
            if (hexRanges) {
                d = mapRange(sx, sy, px, py);
            } else {
                d = (int) Math.hypot(seed.x - p.x, seed.y - p.y);
            }
            if (d < minD) minD = d;
        }
        if (minD == Integer.MAX_VALUE) { applyAirHidden(stack); return -1; }
        double d = minD;
        double air = hexRanges ? hexRangeAirHidden : rangeAirHiddenPx;
        double hid = hexRanges ? hexRangeHidden : rangeHiddenPx;
        double con = hexRanges ? hexRangeConcealed : rangeConcealedPx;
        double fla = hexRanges ? hexRangeFlattened : rangeFlattenedPx;
        if (d > air) { applyAirHidden(stack); return -1; }
        if (d > hid) { applyHidden(stack); return -1; }
        if (d > con) { applyConcealedLevel(stack, d > fla); return -1; }
        return d > fla ? 0 : 1;
    }

    private boolean blFor(List<GPiece> stack, int i) {
        GPiece p = stack.get(i);
        Trait t = ocsTrait(p);
        if (t == null) return true;
        if ("Controlled".equals(t.ocsCategory) || "Unit".equals(t.ocsCategory) || "Land".equals(t.ocsCategory)) {
            return t.ocsSide == -1 || (t.ocsSide >= 0 && t.ocsSide < 2 && controlled[t.ocsSide]);
        }
        return true;
    }

    private boolean combatModeAttackCapable(GPiece p) {
        if (p == null) return false;
        Trait t = ocsTrait(p);
        if (t == null || !t.ocsAttackCapable && !t.ocsDefensive && !t.ocsArtillery && !t.ocsHq) return false;
        // only AttackCapable (ca) and defensive/artillery? Desktop: instanceof AttackCapable only (ca;).
        if (!t.ocsAttackCapable) return false;
        Trait e = null;
        for (Trait q : p.traits) {
            if ("emb2".equals(q.kind) || "emb1".equals(q.kind)) e = q;
        }
        if (e == null) return false;
        if (moduleId == 2) return e.value != 0; // Case Blue: combat mode iff value==0
        return !(e.value > 0); // Embellishment.isActive() == value > 0
    }

    private void stackVisibility(List<GPiece> stack, int n) {
        int sz = stack.size();
        Trait[] ocs = new Trait[sz];
        boolean[] bl = new boolean[sz];
        int[] sec = new int[sz];
        for (int i = 0; i < sz; i++) {
            GPiece p = stack.get(i);
            ocs[i] = ocsTrait(p);
            bl[i] = ocs[i] == null || blFor(stack, i);
        }
        // Over/Under inherit blArray from nearest Land below/above.
        for (int i = 0; i < sz; i++) {
            if (ocs[i] == null) continue;
            if (ocs[i].ocsOver) {
                for (int j = i - 1; j >= 0; j--) {
                    if (ocs[j] != null && "Land".equals(ocs[j].ocsCategory)) { bl[i] = bl[j]; break; }
                }
            } else if (ocs[i].ocsUnder) {
                for (int j = i + 1; j < sz; j++) {
                    if (ocs[j] != null && "Land".equals(ocs[j].ocsCategory)) { bl[i] = bl[j]; break; }
                }
            }
        }
        boolean airbaseSeen = false, hasDivision = false, hasSupply = false;
        int topCombat = -1, topTransportRep = -1;
        for (int i = sz - 1; i >= 0; i--) {
            Trait t = ocs[i];
            if (t == null) continue;
            if (bl[i]) { sec[i] = OCS_CHANGE; continue; }
            if (t.ocsAirbase) { airbaseSeen = true; sec[i] = OCS_VISIBLE; }
            else if (t.ocsHedgehog) { sec[i] = OCS_VISIBLE; }
            else if (t.ocsAircraft) { sec[i] = airbaseSeen ? OCS_HIDDEN : OCS_VISIBLE; }
            else if ("Land".equals(t.ocsCategory)) {
                sec[i] = n;
                if (topCombat < 0) topCombat = i;
                else if (!combatModeAttackCapable(stack.get(topCombat)) && combatModeAttackCapable(stack.get(i))) {
                    topCombat = i;
                }
            } else if (t.ocsReplacement || t.ocsTransport) {
                sec[i] = t.ocsTransport ? n : OCS_HIDDEN;
                if (topTransportRep < 0) topTransportRep = i;
                else if (t.ocsTransport && ocs[topTransportRep] != null && ocs[topTransportRep].ocsReplacement) {
                    topTransportRep = i;
                }
            } else if (t.ocsLeader) sec[i] = OCS_HIDDEN;
            else if (t.ocsShip) sec[i] = OCS_VISIBLE;
            else if (t.ocsUnder || t.ocsOver || t.ocsReserve) sec[i] = OCS_HIDDEN;
            else if (t.ocsDivisionMarker) { sec[i] = OCS_HIDDEN; hasDivision = true; }
            else if (t.ocsSupply) { sec[i] = n; hasSupply = true; }
            else sec[i] = OCS_CHANGE;
        }
        if (topCombat >= 0) sec[topCombat] = OCS_VISIBLE;
        else if (topTransportRep >= 0) sec[topTransportRep] = OCS_VISIBLE;

        if (hasSupply && n == 1) {
            boolean kept = false;
            for (int i = 0; i < sz; i++) {
                Trait t = ocs[i];
                if (t == null || !t.ocsSupply || bl[i]) continue;
                boolean prevTransport = i > 0 && ocs[i - 1] != null && ocs[i - 1].ocsTransport && !bl[i - 1];
                if (prevTransport || kept) sec[i] = OCS_HIDDEN;
                else kept = true;
            }
        }
        if (topCombat >= 0) {
            for (int i = 0; i < topCombat; i++) {
                Trait t = ocs[i];
                if (t == null || bl[i]) continue;
                if (t.ocsOver || t.ocsReserve) {
                    sec[i] = OCS_VISIBLE;
                    break;
                }
            }
        }
        // PZ flags for airbases (fighter of same side above it in stack).
        boolean[] hasPZ = new boolean[sz];
        for (int i = 0; i < sz; i++) {
            Trait t = ocs[i];
            if (t == null || !t.ocsAirbase) continue;
            for (int j = i + 1; j < sz; j++) {
                Trait a = ocs[j];
                if (a != null && a.ocsFighter && a.ocsSide == t.ocsSide) { hasPZ[i] = true; break; }
            }
        }
        for (int i = 0; i < sz; i++) {
            GPiece p = stack.get(i);
            Trait t = ocs[i];
            if (p == null || t == null) continue;
            p.setOcsSecurity(sec[i]);
            p.ocsHasZOC = t.ocsAttackCapable && sec[i] >= OCS_VISIBLE && combatModeAttackCapable(p);
            p.ocsHasPZ = hasPZ[i];
        }
    }
}
