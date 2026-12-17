package VASSAL.android.player;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Writes a VASSAL-compatible .vsav saved game from the Android player's state.
 *
 * Format details (from VASSAL 3.8 GameState / BasicCommandEncoder):
 *  - zip entries: savedGame, savedata, moduledata
 *  - savedGame is either XZ-compressed (3.8+) or legacy "!VCSK" hex/XOR
 *    (still readable by VASSAL 3.8 DeobfuscatingInputStream). We write the
 *    legacy form for maximum compatibility.
 *  - command log is ESC-delimited: begin_save, conditional (empty),
 *    AddPiece block, GlobalProperty commands, PLAYER, BoardPickers,
 *    SETUP_STACK, end_save.
 *  - AddPiece is "+/id/type/state"; type and state are tab-layered trait
 *    chains encoded with SequenceEncoder rules.
 */
public final class VsavWriter {
    private VsavWriter() {
    }

    private static final char ESC = (char) 27;

    public static class RestoreContainer {
        public String id = "";
        public String type = "stack";
        public String state = "";
    }

    public static byte[] write(VmodModule module,
                               Map<String, ? extends List<GPiece>> piecesByMap,
                               Map<String, String> globalProps) throws Exception {
        return write(module, piecesByMap, globalProps, null);
    }

    public static byte[] write(VmodModule module,
                               Map<String, ? extends List<GPiece>> piecesByMap,
                               Map<String, String> globalProps,
                               Map<String, String> turnStates) throws Exception {
        return write(module, piecesByMap, globalProps, turnStates, null);
    }

    public static byte[] write(VmodModule module,
                               Map<String, ? extends List<GPiece>> piecesByMap,
                               Map<String, String> globalProps,
                               Map<String, String> turnStates,
                               List<String> clockCommands) throws Exception {
        String savedGameText = encodeRestoreStream(module, piecesByMap, globalProps,
            "Android", "玩家", "<observer>", null, turnStates, clockCommands);
        byte[] obfuscated = obfuscate(savedGameText);

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(bos)) {
            zos.putNextEntry(new ZipEntry("savedGame"));
            zos.write(obfuscated);
            zos.closeEntry();

            long now = System.currentTimeMillis();
            zos.putNextEntry(new ZipEntry("savedata"));
            zos.write(metadataXml(module.version, module.name, module.description,
                "Android 端导出", now, false).getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();

            zos.putNextEntry(new ZipEntry("moduledata"));
            zos.write(metadataXml(module.version, module.name, module.description,
                module.name, now, true).getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
        return bos.toByteArray();
    }

    /**
     * Builds the raw VASSAL command stream produced by GameState.getRestoreCommand()
     * (ESC-delimited commands, no savedGame obfuscation/compression). Used both for
     * .vsav export and for online room synchronization (SYNC replies).
     */
    public static String encodeRestoreStream(VmodModule module,
                                             Map<String, ? extends List<GPiece>> piecesByMap,
                                             Map<String, String> globalProps,
                                             String playerId, String playerName,
                                             String playerSide) throws Exception {
        return encodeRestoreStream(module, piecesByMap, globalProps, playerId, playerName,
            playerSide, null, null, null);
    }

    public static String encodeRestoreStream(VmodModule module,
                                             Map<String, ? extends List<GPiece>> piecesByMap,
                                             Map<String, String> globalProps,
                                             String playerId, String playerName,
                                             String playerSide,
                                             List<RestoreContainer> containers) throws Exception {
        return encodeRestoreStream(module, piecesByMap, globalProps, playerId, playerName,
            playerSide, containers, null, null);
    }

    public static String encodeRestoreStream(VmodModule module,
                                             Map<String, ? extends List<GPiece>> piecesByMap,
                                             Map<String, String> globalProps,
                                             String playerId, String playerName,
                                             String playerSide,
                                             List<RestoreContainer> containers,
                                             Map<String, String> turnStates) throws Exception {
        return encodeRestoreStream(module, piecesByMap, globalProps, playerId, playerName,
            playerSide, containers, turnStates, null);
    }

    public static String encodeRestoreStream(VmodModule module,
                                             Map<String, ? extends List<GPiece>> piecesByMap,
                                             Map<String, String> globalProps,
                                             String playerId, String playerName,
                                             String playerSide,
                                             List<RestoreContainer> containers,
                                             Map<String, String> turnStates,
                                             List<String> clockCommands) throws Exception {
        Seq.Encoder top = new Seq.Encoder("begin_save", ESC);
        top.append(""); // conditional version check command encodes empty

        Seq.Encoder piecesBlock = new Seq.Encoder("", ESC);
        long nextId = System.currentTimeMillis() * 1000L;
        List<String> addCommands = new ArrayList<>();
        java.util.Set<String> usedMaps = new java.util.HashSet<>();
        for (VmodModule.MapDef md : module.maps) {
            List<GPiece> list = piecesByMap.get(md.name);
            if (list == null) {
                list = piecesByMap.get(md.fileName);
            }
            usedMaps.add(md.name);
            if (list == null) {
                continue;
            }
            for (GPiece p : list) {
                String id = p.vassalId;
                if (id == null || id.isEmpty()) {
                    id = String.valueOf(nextId++);
                    p.vassalId = id;
                }
                String cmd = encodeAddPiece(p, md.name, id);
                if (cmd != null) {
                    addCommands.add(cmd);
                }
            }
        }
        for (Map.Entry<String, ? extends List<GPiece>> en : piecesByMap.entrySet()) {
            if (usedMaps.contains(en.getKey())) {
                continue;
            }
            List<GPiece> list = en.getValue();
            if (list == null) {
                continue;
            }
            for (GPiece p : list) {
                String id = p.vassalId;
                if (id == null || id.isEmpty()) {
                    id = String.valueOf(nextId++);
                    p.vassalId = id;
                }
                String cmd = encodeAddPiece(p, en.getKey(), id);
                if (cmd != null) {
                    addCommands.add(cmd);
                }
            }
        }
        for (String cmd : addCommands) {
            piecesBlock.append(cmd);
        }
        top.append(piecesBlock.getValue());

        if (containers != null) {
            for (RestoreContainer rc : containers) {
                if (rc == null || rc.id == null || rc.id.isEmpty()) continue;
                String ctype = rc.type == null || rc.type.isEmpty() ? "stack" : rc.type;
                String cstate = rc.state == null ? "" : rc.state;
                String cmd = "+/" + new Seq.Encoder('/').append(rc.id).append(ctype)
                    .append(cstate).getValue();
                top.append(cmd);
            }
        }

        if (globalProps != null) {
            for (Map.Entry<String, String> en : globalProps.entrySet()) {
                String name = en.getKey();
                if (name == null || name.isEmpty()) {
                    continue;
                }
                String value = en.getValue() == null ? "" : en.getValue();
                String cmd = new Seq.Encoder("GlobalProperty" + (char) 9, ';')
                    .append(name)
                    .append(value)
                    .append("")
                    .getValue();
                top.append(cmd);
            }
        }

        if (turnStates != null) {
            for (Map.Entry<String, String> en : turnStates.entrySet()) {
                String tid = en.getKey() == null ? "" : en.getKey();
                String state = en.getValue() == null ? "" : en.getValue();
                String turnCmd = new Seq.Encoder('\t').append("TURN" + tid).append(state).getValue();
                top.append(turnCmd);
            }
        }
        if (clockCommands != null) {
            for (String cc : clockCommands) {
                if (cc != null && !cc.isEmpty()) top.append(cc);
            }
        }

        String pid = playerId == null || playerId.isEmpty() ? "Android" : playerId;
        String pname = playerName == null || playerName.isEmpty() ? "玩家" : playerName;
        String pside = playerSide == null || playerSide.isEmpty() ? "<observer>" : playerSide;
        String playerCmd = "PLAYER	" + new Seq.Encoder((char) 9).append(pid).append(pname).append(pside).getValue();
        top.append(playerCmd);

        for (VmodModule.MapDef md : module.maps) {
            if (md.boards.isEmpty() || md.embedded) {
                continue;
            }
            Seq.Encoder bp = new Seq.Encoder(md.name + "BoardPicker", '	');
            for (int i = 0; i < md.boards.size(); i++) {
                VmodModule.BoardDef bd = md.boards.get(i);
                String bname = bd.name == null ? "" : bd.name;
                Seq.Encoder b = new Seq.Encoder(bname, '/');
                bp.append(b.getValue()).append(i).append(0);
            }
            top.append(bp.getValue());
        }
        top.append("SETUP_STACK	");
        top.append("end_save");
        return top.getValue();
    }

    /** Encode the expanded trait type chain for a piece (used by online Add/Change commands). */
    public static String encodeType(GPiece p) {
        if (p == null || p.traits == null || p.traits.isEmpty()) {
            return "";
        }
        int n = p.traits.size();
        String[] ownTypes = new String[n];
        for (int i = 0; i < n; i++) {
            Trait t = p.traits.get(i);
            ownTypes[i] = t.typeToken == null ? "" : t.typeToken;
        }
        return chain(ownTypes);
    }

    /** Encode the full layered trait state chain for a piece at the given map/id. */
    public static String encodeState(GPiece p, String mapName, String id) {
        if (p == null || p.traits == null || p.traits.isEmpty()) {
            return "";
        }
        int n = p.traits.size();
        String[] ownStates = new String[n];
        String useId = id == null || id.isEmpty() ? p.vassalId : id;
        for (int i = 0; i < n; i++) {
            ownStates[i] = ownState(p.traits.get(i), mapName, p, useId);
        }
        return chain(ownStates);
    }

    /**
     * Signature of mutable trait states (excluding BasicPiece map/position) used to
     * detect when a ChangePiece command must be sent on the next local commit.
     */
    public static String encodeTraitSignature(GPiece p, String mapName, String id) {
        if (p == null || p.traits == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        String useId = id == null || id.isEmpty() ? p.vassalId : id;
        sb.append(p.traits.size()).append((char) 1);
        for (Trait t : p.traits) {
            if ("piece".equals(t.kind)) {
                continue;
            }
            sb.append(t.kind == null ? "" : t.kind).append((char) 2);
            sb.append(ownState(t, mapName, p, useId)).append((char) 3);
        }
        return sb.toString();
    }

    private static String encodeAddPiece(GPiece p, String mapName, String id) {
        if (p == null || p.traits == null || p.traits.isEmpty()) {
            return null;
        }
        int n = p.traits.size();
        String[] ownStates = new String[n];
        String[] ownTypes = new String[n];
        List<Trait> traits = p.traits;
        for (int i = 0; i < n; i++) {
            Trait t = traits.get(i);
            ownTypes[i] = t.typeToken == null ? "" : t.typeToken;
            ownStates[i] = ownState(t, mapName, p, id);
        }
        String typeChain = chain(ownTypes);
        String stateChain = chain(ownStates);
        Seq.Encoder params = new Seq.Encoder('/');
        params.append(id).append(typeChain).append(stateChain);
        return "+/" + params.getValue();
    }

    private static String chain(String[] own) {
        if (own.length == 0) {
            return "";
        }
        String acc = own[own.length - 1] == null ? "" : own[own.length - 1];
        for (int i = own.length - 2; i >= 0; i--) {
            String s = own[i] == null ? "" : own[i];
            acc = new Seq.Encoder(s, '\t').append(acc).getValue();
        }
        return acc;
    }

    /** Encode a single trait's own state token (public for JSON snapshot persistence). */
    public static String encodeTraitOwnState(Trait t, String mapName, GPiece p, String id) {
        return ownState(t, mapName, p, id == null ? "" : id);
    }

    private static String ownState(Trait t, String mapName, GPiece p, String id) {
        String kind = t.kind == null ? "" : t.kind;
        switch (kind) {
            case "piece": {
                Seq.Encoder e = new Seq.Encoder(';');
                e.append(mapName == null ? "null" : mapName)
                    .append(Math.round(p.x))
                    .append(Math.round(p.y))
                    .append(id)
                    .append(0);
                return e.getValue();
            }
            case "emb2":
            case "emb1":
                return String.valueOf(t.value);
            case "markmoved":
                return t.hasMoved ? "true" : "false";
            case "mark": {
                if (t.markerValues == null || t.markerValues.length == 0) {
                    return "";
                }
                Seq.Encoder e = new Seq.Encoder(',');
                for (String v : t.markerValues) {
                    e.append(v == null ? "" : v);
                }
                return e.getValue();
            }
            case "footprint": {
                Seq.Encoder e = new Seq.Encoder(';');
                e.append(t.trailGlobalVisibility)
                    .append(t.trailStartMap == null ? "" : t.trailStartMap)
                    .append(t.trailPoints.size());
                for (int[] pt : t.trailPoints) {
                    e.append(pt[0] + "," + pt[1]);
                }
                e.append(t.trailEverInitialized).append(t.trailLastPointListSize);
                return e.getValue();
            }
            case "label":
                return t.labelText == null ? "" : t.labelText;
            case "AreaOfEffect":
                return (t.aoeAlwaysActive || !t.aoeGloballyVisible) ? "false"
                    : String.valueOf(t.aoeActive);
            case "PROP":
                return t.dynValue == null ? "" : t.dynValue;
            case "rotate":
                return t.rotFacings <= 1 ? String.valueOf(t.rotFreeAngle)
                    : String.valueOf(t.rotAngleIndex);
            case "obs": {
                String by = t.obsObscuredBy == null || t.obsObscuredBy.isEmpty()
                    ? "null" : t.obsObscuredBy;
                String opt = (t.obsObscuredBy == null || t.obsObscuredBy.isEmpty())
                    ? "" : (t.obsOptions == null ? "" : t.obsOptions);
                return new Seq.Encoder(';').append(by).append(opt).getValue();
            }
            case "hide":
                return t.hiddenBy == null || t.hiddenBy.isEmpty() ? "null" : t.hiddenBy;
            case "mat": {
                Seq.Encoder e = new Seq.Encoder(';');
                e.append(t.matContents.size());
                for (String cid : t.matContents) e.append(cid);
                return e.getValue();
            }
            case "matPiece":
                return t.mcMatId == null || t.mcMatId.isEmpty() ? "noMat" : t.mcMatId;
            case "attach": {
                Seq.Encoder e = new Seq.Encoder(';');
                e.append(t.attachContents.size());
                for (String cid : t.attachContents) e.append(cid);
                return e.getValue();
            }
            case "table":
                return t.tableState == null ? "" : t.tableState;
            case "propertysheet":
                return t.psState == null ? "" : t.psState;
            case "nonRect2":
            case "nonRect":
            case "border":
            case "hideCmd":
            case "button":
            case "cmt":
            case "locmsg":
            case "menuSeparator":
            case "submenu":
                return "";
            case "restrict":
                return t.restrictedOwner == null ? "" : t.restrictedOwner;
            case "report":
                if (t.reportCycleIndex >= 0) {
                    return String.valueOf(t.reportCycleIndex);
                }
                return t.stateToken == null ? "" : t.stateToken;
            case "sendto": {
                if (t.hasBack) {
                    Seq.Encoder e = new Seq.Encoder(';');
                    e.append(t.backMap == null ? "" : t.backMap)
                        .append(t.backX).append(t.backY);
                    return e.getValue();
                }
                return t.stateToken == null ? "" : t.stateToken;
            }
            case "TerrainMapAreaOfEffect":
                return t.terrainActive ? "true" : "false";
            case "TerrainMapCounterAreaCommand":
            case "avlsendto":
            case "ca":
            case "ar":
            case "cc":
            case "hq":
            case "am":
            case "gc":
                return "";
            case "ab":
            case "hc":
            case "sp":
            case "rp":
                return String.valueOf(t.ocsSide);
            case "dc":
            case "tc":
            case "rs":
            case "ld":
            case "sc":
            case "ax":
            case "ac":
            case "ff":
            case "rc":
            case "oc":
            case "uc":
                return "";
            case "RsrGlobal":
            case "RsrTrait": {
                if (t.rsrState == null || t.rsrState.length == 0) {
                    return t.stateToken == null ? "" : t.stateToken;
                }
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < t.rsrState.length; i++) {
                    if (i > 0) sb.append(';');
                    sb.append(t.rsrState[i] == null ? "" : t.rsrState[i]);
                }
                return sb.toString();
            }
            case "rsr_immob":
                return "";
            default:
                return t.stateToken == null ? "" : t.stateToken;
        }
    }

    /** VASSAL's pre-3.8 !VCSK hex obfuscation (readable by VASSAL 3.8). */
    public static byte[] obfuscate(String text) {
        byte[] utf8 = text.getBytes(StandardCharsets.UTF_8);
        int key = 0x5A;
        byte[] out = new byte[5 + 2 + utf8.length * 2];
        out[0] = '!';
        out[1] = 'V';
        out[2] = 'C';
        out[3] = 'S';
        out[4] = 'K';
        String keyHex = String.format("%02x", key & 0xFF);
        out[5] = (byte) keyHex.charAt(0);
        out[6] = (byte) keyHex.charAt(1);
        char[] hex = "0123456789abcdef".toCharArray();
        for (int i = 0; i < utf8.length; i++) {
            int v = (utf8[i] & 0xFF) ^ key;
            out[7 + i * 2] = (byte) hex[(v >> 4) & 0xF];
            out[7 + i * 2 + 1] = (byte) hex[v & 0xF];
        }
        return out;
    }

    private static String metadataXml(String moduleVersion, String moduleName,
                                      String description, String desc, long date,
                                      boolean moduleMeta) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<data version=\"1\">\n");
        sb.append("  <version>").append(xml(moduleVersion == null ? "" : moduleVersion)).append("</version>\n");
        sb.append("  <VassalVersion>3.8.5</VassalVersion>\n");
        sb.append("  <dateSaved>").append(date).append("</dateSaved>\n");
        sb.append("  <description>").append(xml(desc == null ? "" : desc)).append("</description>\n");
        if (moduleMeta) {
            sb.append("  <name>").append(xml(moduleName == null ? "" : moduleName)).append("</name>\n");
        }
        sb.append("</data>\n");
        return sb.toString();
    }

    private static String xml(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder b = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&': b.append("&amp;"); break;
                case '<': b.append("&lt;"); break;
                case '>': b.append("&gt;"); break;
                case '"': b.append("&quot;"); break;
                case '\'': b.append("&apos;"); break;
                default:
                    if (c >= 32 || c == '\n' || c == '\r' || c == '\t') {
                        b.append(c);
                    }
            }
        }
        return b.toString();
    }
}
