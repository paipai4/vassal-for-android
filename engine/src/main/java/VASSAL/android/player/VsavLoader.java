package VASSAL.android.player;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.tukaani.xz.XZInputStream;

/**
 * Loads VASSAL saved games (.vsav) that are embedded in modules (PredefinedSetup)
 * or picked by the user. Supports the legacy "!VCSK" hex/XOR format and the
 * VASSAL 3.8+ XZ format for the savedGame entry.
 */
public final class VsavLoader {
    private VsavLoader() {
    }

    public static class Result {
        public final Map<String, List<GPiece>> piecesByMap = new LinkedHashMap<>();
        public final List<Container> containers = new ArrayList<>();
        public final Map<String, String> turnStates = new LinkedHashMap<>();
        public final List<String> clockCommands = new ArrayList<>();
        public boolean loaded;
        public String error = "";
        public int skipped;
        public final List<String> warnings = new ArrayList<>();
    }

    public static class Container {
        public String id = "";
        public String type = "";
        public String map = "";
        public float x;
        public float y;
        public boolean deck;
        public boolean faceDown;
        public final List<String> children = new ArrayList<>();
    }

    private static class PieceRec {
        String id;
        String defText;
        String state;
        String moveMap;
        float moveX;
        float moveY;
        boolean moved;
    }

    private static class ContainerRec {
        String id;
        String type;
        String map;
        float x;
        float y;
        boolean deck;
        boolean faceDown;
        final List<String> children = new ArrayList<>();
    }

    public static Result load(VmodModule module, byte[] vsavBytes) {
        Result result = new Result();
        try {
            String text = readSavedGameText(vsavBytes);
            if (text == null) {
                result.error = "未找到 savedGame 条目";
                return result;
            }
            List<String> commands = splitCommands(text);
            text = null;
            // Drop references to command strings once records are built where possible.

            for (String cmd : commands) {
                if (cmd == null) {
                    continue;
                }
                if (cmd.startsWith("TURN")) {
                    int tab = cmd.indexOf('\t');
                    if (tab >= 4) {
                        result.turnStates.put(cmd.substring(4, tab), cmd.substring(tab + 1));
                    }
                } else if ((cmd.startsWith("CLOCK") || cmd.startsWith("LOS")) && cmd.indexOf('\t') >= 0) {
                    result.clockCommands.add(cmd);
                } else if (cmd.startsWith("OCS-board") || cmd.startsWith("OCS-res")
                    || cmd.startsWith("OCS-scen") || cmd.startsWith("OCS-views")
                    || cmd.startsWith("OCS-new-view") || cmd.startsWith("OCS-moved-view")
                    || cmd.startsWith("PLAYER\t")) {
                    try {
                        module.ocs.applyRestoreStreamCommand(module, cmd);
                    } catch (Throwable ignored) {
                    }
                }
            }
            Map<String, PieceRec> recs = new LinkedHashMap<>();
            Map<String, ContainerRec> containers = new LinkedHashMap<>();
            for (String cmd : commands) {
                if (cmd == null || cmd.isEmpty()) {
                    continue;
                }
                try {
                    if (cmd.startsWith("+/")) {
                        PieceDecoder.AddPiece ap = PieceDecoder.parseAdd(cmd);
                        if (ap == null) continue;
                        String kind = PieceDecoder.kindOf(ap.type);
                        if ("stack".equals(kind)) {
                            ContainerRec c = parseStack(ap.id, ap.state);
                            if (c != null) {
                                c.type = ap.type;
                                containers.put(c.id, c);
                            }
                        } else if ("deck".equals(kind)) {
                            ContainerRec c = parseDeck(ap.id, ap.state);
                            if (c != null) {
                                c.type = ap.type;
                                containers.put(c.id, c);
                            }
                        } else {
                            PieceRec r = new PieceRec();
                            r.id = ap.id;
                            r.defText = cmd;
                            r.state = ap.state;
                            recs.put(r.id, r);
                        }
                    } else if (cmd.startsWith("D/")) {
                        Seq.Decoder d = new Seq.Decoder(cmd.substring(2), '/');
                        String id = d.hasMoreTokens() ? d.nextToken() : "";
                        String state = d.hasMoreTokens() ? d.nextToken() : "";
                        PieceRec r = recs.get(id);
                        if (r != null) r.state = state;
                    } else if (cmd.startsWith("M/")) {
                        Seq.Decoder d = new Seq.Decoder(cmd.substring(2), '/');
                        String id = d.hasMoreTokens() ? d.nextToken() : "";
                        String map = d.hasMoreTokens() ? d.nextToken() : "";
                        int x = d.hasMoreTokens() ? parseInt(d.nextToken(), 0) : 0;
                        int y = d.hasMoreTokens() ? parseInt(d.nextToken(), 0) : 0;
                        PieceRec r = recs.get(id);
                        if (r != null) {
                            r.moveMap = map;
                            r.moveX = x;
                            r.moveY = y;
                            r.moved = true;
                        }
                    } else if (cmd.startsWith("-/")) {
                        recs.remove(cmd.substring(2));
                    }
                } catch (Throwable t) {
                    result.skipped++;
                    if (result.warnings.size() < 40) result.warnings.add(String.valueOf(t));
                }
            }
            commands.clear();

            // Resolve piece locations from stacks/decks, explicit moves, or BasicPiece state.
            Map<String, ContainerRec> childToContainer = new LinkedHashMap<>();
            for (ContainerRec c : containers.values()) {
                for (String child : c.children) {
                    childToContainer.put(child, c);
                }
            }
            for (PieceRec rec : recs.values()) {
                try {
                    List<Trait> traits = PieceDecoder.decode(module, rec.defText);
                    if (traits.isEmpty()) {
                        result.skipped++;
                        continue;
                    }
                    PieceDecoder.applyStateTokens(traits, rec.state);
                    String mapName = null;
                    float px = 0f;
                    float py = 0f;
                    ContainerRec c = childToContainer.get(rec.id);
                    if (c != null && c.map != null && !c.map.isEmpty() && !"null".equals(c.map)) {
                        mapName = c.map;
                        px = c.x;
                        py = c.y;
                    } else if (rec.moved && rec.moveMap != null && !"null".equals(rec.moveMap) && !rec.moveMap.isEmpty()) {
                        mapName = rec.moveMap;
                        px = rec.moveX;
                        py = rec.moveY;
                    } else {
                        Trait basic = null;
                        for (int i = traits.size() - 1; i >= 0; i--) {
                            if ("piece".equals(traits.get(i).kind)) {
                                basic = traits.get(i);
                                break;
                            }
                        }
                        if (basic != null && basic.mapName != null && !basic.mapName.isEmpty() && !"null".equals(basic.mapName)) {
                            mapName = basic.mapName;
                            px = basic.basicX;
                            py = basic.basicY;
                        }
                    }
                    if (mapName == null) {
                        result.skipped++;
                        continue;
                    }
                    VmodModule.MapDef md = module.findMap(mapName);
                    if (md == null) {
                        result.skipped++;
                        continue;
                    }
                    GPiece p = new GPiece(module, rec.defText, traits, px, py);
                    p.vassalId = rec.id;
                    p.entryName = p.getName();
                    List<GPiece> list = result.piecesByMap.get(md.name);
                    if (list == null) {
                        list = new ArrayList<>();
                        result.piecesByMap.put(md.name, list);
                    }
                    list.add(p);
                } catch (Throwable t) {
                    result.skipped++;
                    if (result.warnings.size() < 40) result.warnings.add(String.valueOf(t));
                }
            }
            for (ContainerRec c : containers.values()) {
                if (c == null || c.map == null || c.map.isEmpty() || "null".equals(c.map)) {
                    continue;
                }
                if (module.findMap(c.map) == null) {
                    continue;
                }
                Container out = new Container();
                out.id = c.id;
                out.type = c.type == null ? "" : c.type;
                out.map = c.map;
                out.x = c.x;
                out.y = c.y;
                out.deck = c.deck;
                out.faceDown = c.faceDown;
                out.children.addAll(c.children);
                result.containers.add(out);
            }
            result.loaded = !result.piecesByMap.isEmpty();
            if (!result.loaded) {
                result.error = "存档中没有可识别的棋子";
            }
        } catch (Throwable t) {
            result.loaded = false;
            result.error = String.valueOf(t);
        }
        return result;
    }

    private static ContainerRec parseStack(String id, String state) {
        if (state == null) {
            return null;
        }
        String[] f = state.split(";");
        if (f.length < 3) {
            return null;
        }
        ContainerRec c = new ContainerRec();
        c.id = id;
        c.map = f[0];
        c.x = parseInt(f[1], 0);
        c.y = parseInt(f[2], 0);
        for (int i = 3; i < f.length; i++) {
            String s = f[i];
            if (s != null && !s.isEmpty() && !s.startsWith("@@")) {
                c.children.add(s);
            }
        }
        return c;
    }

    private static ContainerRec parseDeck(String id, String state) {
        if (state == null) {
            return null;
        }
        String[] f = state.split(";");
        if (f.length < 4) {
            return null;
        }
        ContainerRec c = new ContainerRec();
        c.id = id;
        c.deck = true;
        c.map = f[0];
        c.x = parseInt(f[1], 0);
        c.y = parseInt(f[2], 0);
        c.faceDown = "true".equals(f[3]);
        if (f.length > 4 && f[4] != null) {
            for (String s : f[4].split(",")) {
                if (s != null && !s.trim().isEmpty()) {
                    c.children.add(s.trim());
                }
            }
        }
        return c;
    }

    private static int parseInt(String s, int def) {
        if (s == null) {
            return def;
        }
        try {
            return (int) Math.round(Double.parseDouble(s.trim()));
        } catch (Exception e) {
            return def;
        }
    }

    /** Extract and deobfuscate the savedGame text entry from a .vsav/.vlog zip. */
    public static String extractSavedGameText(byte[] archiveBytes) throws Exception {
        return readSavedGameText(archiveBytes);
    }

    private static final class ByteBuf {
        byte[] a = new byte[65536];
        int n;
        void add(int b) {
            if (n == a.length) {
                int cap = Math.min(Integer.MAX_VALUE - 16, a.length * 2);
                a = java.util.Arrays.copyOf(a, cap);
            }
            a[n++] = (byte) b;
        }
        void add(byte[] b, int off, int len) {
            if (n + len > a.length) {
                int cap = a.length;
                while (cap < n + len) cap = Math.min(Integer.MAX_VALUE - 16, cap * 2);
                a = java.util.Arrays.copyOf(a, cap);
            }
            System.arraycopy(b, off, a, n, len);
            n += len;
        }
        String utf8() {
            return new String(a, 0, n, StandardCharsets.UTF_8);
        }
    }

    private static int hexVal(int b) {
        if (b >= '0' && b <= '9') return b - '0';
        if (b >= 'a' && b <= 'f') return b - 'a' + 10;
        if (b >= 'A' && b <= 'F') return b - 'A' + 10;
        return -1;
    }

    /**
     * Stream the savedGame entry directly from the .vsav zip, decoding legacy !VCSK hex or XZ
     * without materialising the full ~43MB intermediate byte[] and hex String.
     */
    private static String readSavedGameText(byte[] vsav) throws Exception {
        try (java.util.zip.ZipInputStream zin =
                 new java.util.zip.ZipInputStream(new ByteArrayInputStream(vsav))) {
            java.util.zip.ZipEntry e;
            while ((e = zin.getNextEntry()) != null) {
                if (!"savedGame".equals(e.getName())) continue;
                java.io.BufferedInputStream bin = new java.io.BufferedInputStream(zin, 65536);
                bin.mark(8);
                byte[] hdr = new byte[6];
                int hn = 0;
                while (hn < hdr.length) {
                    int r = bin.read(hdr, hn, hdr.length - hn);
                    if (r <= 0) break;
                    hn += r;
                }
                bin.reset();
                if (hn >= 5 && hdr[0] == '!' && hdr[1] == 'V' && hdr[2] == 'C' && hdr[3] == 'S' && hdr[4] == 'K') {
                    byte[] skip = new byte[5];
                    readFully(bin, skip, 5);
                    byte[] k2 = new byte[2];
                    readFully(bin, k2, 2);
                    int key = (hexVal(k2[0]) << 4) | hexVal(k2[1]);
                    ByteBuf out = new ByteBuf();
                    int hi = -1;
                    int b;
                    while ((b = bin.read()) != -1) {
                        int v = hexVal(b);
                        if (v < 0) continue;
                        if (hi < 0) hi = v;
                        else {
                            out.add(((hi << 4) | v) ^ key);
                            hi = -1;
                        }
                    }
                    return out.utf8();
                }
                if (hn >= 6 && (hdr[0] & 0xFF) == 0xFD && hdr[1] == '7' && hdr[2] == 'z'
                    && hdr[3] == 'X' && hdr[4] == 'Z' && hdr[5] == 0) {
                    try (InputStream in = new XZInputStream(bin)) {
                        ByteBuf out = new ByteBuf();
                        byte[] buf = new byte[65536];
                        int r;
                        while ((r = in.read(buf)) > 0) out.add(buf, 0, r);
                        return out.utf8();
                    }
                }
                byte[] buf = new byte[65536];
                ByteBuf out = new ByteBuf();
                int r;
                while ((r = bin.read(buf)) > 0) out.add(buf, 0, r);
                return out.utf8();
            }
        }
        return null;
    }

    private static void readFully(InputStream in, byte[] b, int len) throws Exception {
        int off = 0;
        while (off < len) {
            int r = in.read(b, off, len - off);
            if (r < 0) throw new java.io.EOFException();
            off += r;
        }
    }

    private static byte[] extractSavedGame(byte[] vsav) throws Exception {
        try (java.util.zip.ZipInputStream zin = new java.util.zip.ZipInputStream(new ByteArrayInputStream(vsav))) {
            java.util.zip.ZipEntry e;
            while ((e = zin.getNextEntry()) != null) {
                if ("savedGame".equals(e.getName())) {
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = zin.read(buf)) > 0) {
                        bos.write(buf, 0, n);
                    }
                    return bos.toByteArray();
                }
            }
        }
        return null;
    }

    public static String deobfuscate(byte[] raw) throws Exception {
        if (raw.length >= 5 && raw[0] == '!' && raw[1] == 'V' && raw[2] == 'C' && raw[3] == 'S' && raw[4] == 'K') {
            String hex = new String(raw, 5, raw.length - 5, StandardCharsets.US_ASCII);
            int key = Integer.parseInt(hex.substring(0, 2), 16);
            byte[] out = new byte[(hex.length() - 2) / 2];
            for (int i = 2, j = 0; i + 1 < hex.length(); i += 2, j++) {
                out[j] = (byte) (Integer.parseInt(hex.substring(i, i + 2), 16) ^ key);
            }
            return new String(out, StandardCharsets.UTF_8);
        }
        if (raw.length >= 6 && (raw[0] & 0xFF) == 0xFD && raw[1] == '7' && raw[2] == 'z'
            && raw[3] == 'X' && raw[4] == 'Z' && raw[5] == 0) {
            try (InputStream in = new XZInputStream(new ByteArrayInputStream(raw))) {
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) {
                    bos.write(buf, 0, n);
                }
                return new String(bos.toByteArray(), StandardCharsets.UTF_8);
            }
        }
        return new String(raw, StandardCharsets.UTF_8);
    }

    private static List<String> splitCommands(String text) {
        List<String> out = new ArrayList<>();
        char esc = (char) 27;
        for (String tok : Seq.split(text, esc)) {
            if (tok.indexOf(esc) >= 0) {
                int start = 0;
                for (int i = 0; i <= tok.length(); i++) {
                    if (i == tok.length() || tok.charAt(i) == esc) {
                        if (i > start) {
                            out.add(tok.substring(start, i));
                        }
                        start = i + 1;
                    }
                }
            } else if (!tok.isEmpty()) {
                out.add(tok);
            }
        }
        return out;
    }
}
