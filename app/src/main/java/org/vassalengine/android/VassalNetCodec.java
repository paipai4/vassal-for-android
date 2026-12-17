package org.vassalengine.android;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import android.util.Base64;
import VASSAL.android.player.Seq;

/**
 * Codec helpers for the original VASSAL Node (chat server) protocol:
 * PropertiesEncoder-compatible key/value encoding, LIST / ROOM_INFO parsing,
 * ESC-delimited command stream flattening and !ZIP! message compression.
 */
public final class VassalNetCodec {
    public static final char ESC = (char) 27;
    public static final String ZIP_HEADER = "!ZIP!";

    private VassalNetCodec() {
    }

    public static String encodeProps(Map<String, String> props) {
        Seq.Encoder se = new Seq.Encoder('|');
        for (Map.Entry<String, String> en : props.entrySet()) {
            String k = en.getKey();
            if (k == null) {
                continue;
            }
            String line = escapeProp(k, true) + "=" + escapeProp(en.getValue() == null ? "" : en.getValue(), false);
            se.append(line);
        }
        return se.getValue();
    }

    public static Map<String, String> decodeProps(String s) {
        Map<String, String> out = new LinkedHashMap<>();
        if (s == null || s.isEmpty()) {
            return out;
        }
        Seq.Decoder sd = new Seq.Decoder(s, '|');
        StringBuilder buf = new StringBuilder();
        while (sd.hasMoreTokens()) {
            buf.append(sd.nextToken());
            if (sd.hasMoreTokens()) {
                buf.append('\n');
            }
        }
        String[] lines = buf.toString().split("\n", -1);
        int i = 0;
        while (i < lines.length) {
            String line = lines[i++];
            int p = 0;
            while (p < line.length() && (line.charAt(p) == ' ' || line.charAt(p) == '\t' || line.charAt(p) == '\f')) {
                p++;
            }
            if (p >= line.length()) {
                continue;
            }
            char c0 = line.charAt(p);
            if (c0 == '#' || c0 == '!') {
                continue;
            }
            while (endsWithOddBackslashes(line) && i < lines.length) {
                line = line.substring(0, line.length() - 1) + lines[i++];
            }
            int keyEnd = p;
            boolean escaped = false;
            while (keyEnd < line.length()) {
                char c = line.charAt(keyEnd);
                if (escaped) {
                    escaped = false;
                } else if (c == '\\') {
                    escaped = true;
                } else if (c == '=' || c == ':' || c == ' ' || c == '\t' || c == '\f') {
                    break;
                }
                keyEnd++;
            }
            String key = unescapeProp(line.substring(p, keyEnd));
            int valStart = keyEnd;
            while (valStart < line.length() && (line.charAt(valStart) == ' ' || line.charAt(valStart) == '\t'
                || line.charAt(valStart) == '\f')) {
                valStart++;
            }
            if (valStart < line.length() && (line.charAt(valStart) == '=' || line.charAt(valStart) == ':')) {
                valStart++;
                while (valStart < line.length() && (line.charAt(valStart) == ' ' || line.charAt(valStart) == '\t'
                    || line.charAt(valStart) == '\f')) {
                    valStart++;
                }
            }
            String val = unescapeProp(line.substring(Math.min(valStart, line.length())));
            out.put(key, val);
        }
        return out;
    }

    private static boolean endsWithOddBackslashes(String s) {
        int n = 0;
        for (int i = s.length() - 1; i >= 0 && s.charAt(i) == '\\'; i--) {
            n++;
        }
        return (n & 1) == 1;
    }

    private static String escapeProp(String s, boolean isKey) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case ' ':
                    if (i == 0 || isKey) {
                        sb.append("\\ ");
                    } else {
                        sb.append(' ');
                    }
                    break;
                case '\\': sb.append("\\\\"); break;
                case '\t': sb.append("\\t"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\f': sb.append("\\f"); break;
                case '=':
                case ':':
                    sb.append('\\').append(c);
                    break;
                case '#':
                case '!':
                    if (i == 0 || isKey) {
                        sb.append('\\');
                    }
                    sb.append(c);
                    break;
                default:
                    if (c < 0x20 || c > 0x7e) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.toString();
    }

    private static String unescapeProp(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c != '\\' || i + 1 >= s.length()) {
                sb.append(c);
                continue;
            }
            char n = s.charAt(++i);
            switch (n) {
                case 't': sb.append('\t'); break;
                case 'n': sb.append('\n'); break;
                case 'r': sb.append('\r'); break;
                case 'f': sb.append('\f'); break;
                case 'u':
                    if (i + 4 < s.length()) {
                        try {
                            sb.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16));
                            i += 4;
                        } catch (NumberFormatException e) {
                            sb.append('u');
                        }
                    } else {
                        sb.append('u');
                    }
                    break;
                default:
                    sb.append(n);
            }
        }
        return sb.toString();
    }

    public static String encodePlayerInfo(String id, String name, String side, String moduleVersion, String client) {
        Map<String, String> p = new LinkedHashMap<>();
        p.put("name", name == null ? "" : name);
        p.put("looking", "false");
        p.put("away", "false");
        p.put("profile", "");
        if (client != null && !client.isEmpty()) {
            p.put("client", client);
        }
        if (moduleVersion != null && !moduleVersion.isEmpty()) {
            p.put("moduleVersion", moduleVersion);
        }
        p.put("crc", "0");
        p.put("CombinedCrc", "0");
        p.put("id", id == null ? "" : id);
        return encodeProps(p);
    }

    public static String encodeRegister(String id, String moduleName, String roomName, String info) {
        String path = new Seq.Encoder(moduleName == null ? "" : moduleName, '/')
            .append(roomName == null ? "" : roomName).getValue();
        String body = new Seq.Encoder(id == null ? "" : id, '\t')
            .append(path).append(info).getValue();
        return "REG\t" + body;
    }

    public static String encodeJoin(String moduleName, String roomName) {
        String path = new Seq.Encoder(moduleName == null ? "" : moduleName, '/')
            .append(roomName == null ? "" : roomName).getValue();
        return "JOIN\t" + path;
    }

    public static String encodeJoin(String moduleName, String roomName, String password) {
        String path = new Seq.Encoder(moduleName == null ? "" : moduleName, '/')
            .append(roomName == null ? "" : roomName).getValue();
        return "JOIN\t" + path + "\t" + (password == null ? "" : password);
    }

    public static String encodeForward(String recipientPath, String message) {
        String body = new Seq.Encoder(recipientPath == null ? "" : recipientPath, '\t')
            .append(message == null ? "" : message).getValue();
        return "FWD\t" + body;
    }

    public static String encodeStats(String info) {
        return "STATS\t" + (info == null ? "" : info);
    }

    /** Parse LIST into a flat list of player entries (with room names). */
    public static List<NetPlayer> parseList(String msg, String moduleName) {
        List<NetPlayer> out = new ArrayList<>();
        if (msg == null || !msg.startsWith("LIST\t")) {
            return out;
        }
        String body = msg.substring(5);
        Seq.Decoder d = new Seq.Decoder(body, '\t');
        while (d.hasMoreTokens()) {
            String entry = d.nextToken();
            if (entry.isEmpty()) {
                continue;
            }
            Seq.Decoder eq = new Seq.Decoder(entry, '=');
            if (!eq.hasMoreTokens()) {
                continue;
            }
            String path = eq.nextToken();
            String info = eq.hasMoreTokens() ? eq.nextToken() : "";
            if (info.isEmpty()) {
                continue;
            }
            List<String> comps = Seq.split(path, '/');
            if (comps.size() < 3) {
                continue;
            }
            String mod = comps.get(0);
            if (moduleName != null && !moduleName.isEmpty() && !moduleName.equals(mod)) {
                continue;
            }
            String room = comps.get(1);
            String pathPlayer = comps.get(2);
            Map<String, String> props = decodeProps(info);
            String id = props.get("id");
            if (id == null || id.isEmpty()) {
                id = pathPlayer;
            }
            NetPlayer p = new NetPlayer();
            p.id = id;
            p.name = props.get("name") == null ? "???" : props.get("name");
            p.client = props.getOrDefault("client", "");
            p.moduleVersion = props.getOrDefault("moduleVersion", "");
            p.profile = props.getOrDefault("profile", "");
            p.room = room;
            p.looking = "true".equals(props.get("looking"));
            p.away = "true".equals(props.get("away"));
            p.ip = props.getOrDefault("ip", "");
            out.add(p);
        }
        return out;
    }

    public static Map<String, Map<String, String>> parseRoomsInfo(String msg) {
        Map<String, Map<String, String>> out = new LinkedHashMap<>();
        if (msg == null || !msg.startsWith("ROOM_INFO\t")) {
            return out;
        }
        Map<String, String> outer = decodeProps(msg.substring(10));
        for (Map.Entry<String, String> en : outer.entrySet()) {
            out.put(en.getKey(), decodeProps(en.getValue()));
        }
        return out;
    }

    /** Flatten an ESC-delimited VASSAL command stream exactly like GameModule.decode. */
    public static List<String> splitCommandStream(String input) {
        List<String> out = new ArrayList<>();
        flatten(input, out, 0);
        return out;
    }

    private static void flatten(String s, List<String> out, int depth) {
        if (s == null || s.isEmpty() || depth > 128) {
            return;
        }
        Seq.Decoder d = new Seq.Decoder(s, ESC);
        if (!d.hasMoreTokens()) {
            return;
        }
        String first = d.nextToken();
        if (s.equals(first)) {
            out.add(first);
            return;
        }
        flatten(first, out, depth + 1);
        while (d.hasMoreTokens()) {
            flatten(d.nextToken(), out, depth + 1);
        }
    }

    public static String compressIfNeeded(String msg, int limit) {
        if (msg == null || msg.length() <= limit) {
            return msg;
        }
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            try (ZipOutputStream zos = new ZipOutputStream(bos)) {
                zos.putNextEntry(new ZipEntry("Dummy"));
                zos.write(msg.getBytes(StandardCharsets.UTF_8));
                zos.closeEntry();
            }
            return ZIP_HEADER + Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP);
        } catch (Throwable t) {
            return msg;
        }
    }

    public static String decompressIfNeeded(String msg) {
        if (msg == null || !msg.startsWith(ZIP_HEADER)) {
            return msg;
        }
        try {
            byte[] raw = Base64.decode(msg.substring(ZIP_HEADER.length()), Base64.DEFAULT);
            try (ZipInputStream zin = new ZipInputStream(new ByteArrayInputStream(raw))) {
                zin.getNextEntry();
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[65536];
                int n;
                while ((n = zin.read(buf)) > 0) {
                    bos.write(buf, 0, n);
                }
                return new String(bos.toByteArray(), StandardCharsets.UTF_8);
            }
        } catch (Throwable t) {
            return msg;
        }
    }

    /** Convert simple HTML used by VASSAL Chatter.DisplayText to plain text. */
    public static String htmlToText(String s) {
        if (s == null) {
            return "";
        }
        String t = s.replaceAll("(?i)<br\\s*/?>", "\n");
        t = t.replaceAll("(?i)</p\\s*>", "\n");
        t = t.replaceAll("(?i)</tr\\s*>", "\n");
        t = t.replaceAll("(?i)</td\\s*>", " ");
        t = t.replaceAll("<[^>]+>", "");
        StringBuilder sb = new StringBuilder(t.length());
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c != '&') {
                sb.append(c);
                continue;
            }
            int semi = t.indexOf(';', i + 1);
            if (semi < 0 || semi - i > 12) {
                sb.append(c);
                continue;
            }
            String ent = t.substring(i + 1, semi);
            String rep = null;
            if ("lt".equals(ent)) rep = "<";
            else if ("gt".equals(ent)) rep = ">";
            else if ("amp".equals(ent)) rep = "&";
            else if ("quot".equals(ent)) rep = "\"";
            else if ("apos".equals(ent)) rep = "'";
            else if ("nbsp".equals(ent)) rep = " ";
            else if (ent.startsWith("#x") || ent.startsWith("#X")) {
                try {
                    rep = new String(Character.toChars(Integer.parseInt(ent.substring(2), 16)));
                } catch (Exception ignored) {
                }
            } else if (ent.startsWith("#")) {
                try {
                    rep = new String(Character.toChars(Integer.parseInt(ent.substring(1))));
                } catch (Exception ignored) {
                }
            }
            if (rep != null) {
                sb.append(rep);
                i = semi;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    public static String escapeHtml(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&': sb.append("&amp;"); break;
                case '<': sb.append("&lt;"); break;
                case '>': sb.append("&gt;"); break;
                default: sb.append(c);
            }
        }
        return sb.toString();
    }

    /** Encode a VASSAL PlayerRoster PLAYER command: PLAYER\tid\tname\tside. */
    public static String encodePlayerCommand(String id, String name, String side) {
        String s = side == null || side.trim().isEmpty() ? "<observer>" : side;
        return "PLAYER" + (char) 9 + new Seq.Encoder((char) 9)
            .append(id == null ? "" : id)
            .append(name == null ? "" : name)
            .append(s).getValue();
    }

    /** Decode PLAYER command -> {id, name, side}; returns null if not a PLAYER command. */
    public static String[] decodePlayerCommand(String cmd) {
        if (cmd == null || !cmd.startsWith("PLAYER" + (char) 9)) return null;
        Seq.Decoder d = new Seq.Decoder(cmd, (char) 9);
        d.nextToken();
        String id = d.nextToken("");
        String name = d.nextToken("");
        String side = d.nextToken("");
        if (id.isEmpty()) return null;
        return new String[]{id, name, side};
    }

    public static String encodeRemovePlayerCommand(String id) {
        return "PYREMOVE" + (char) 9 + (id == null ? "" : id);
    }

    public static String[] decodeRemovePlayerCommand(String cmd) {
        if (cmd == null || !cmd.startsWith("PYREMOVE" + (char) 9)) return null;
        return new String[]{cmd.substring(("PYREMOVE" + (char) 9).length())};
    }

    /** Encode VASSAL PrivateChatEncoder command: PRIV_CHAT/<sender properties>/<text>. */
    public static String encodePrivateChatCommand(String senderId, String senderName, String side,
                                                  String moduleVersion, String text) {
        String info = encodePlayerInfo(senderId, senderName, side, moduleVersion, "3.8.5");
        return new Seq.Encoder("PRIV_CHAT", '/').append(info).append(text == null ? "" : text).getValue();
    }

    /** Decode PRIV_CHAT -> {senderPropertiesString, message}; null if not private chat. */
    public static String[] decodePrivateChatCommand(String cmd) {
        if (cmd == null || !cmd.startsWith("PRIV_CHAT")) return null;
        Seq.Decoder d = new Seq.Decoder(cmd, '/');
        d.nextToken();
        if (!d.hasMoreTokens()) return null;
        String info = d.nextToken();
        String text = d.hasMoreTokens() ? d.nextToken() : "";
        return new String[]{info, text};
    }

    /** Encode VASSAL InviteEncoder command: INVITE\tinviterName\tinviterId\troom. */
    public static String encodeInviteCommand(String inviterName, String inviterId, String room) {
        return "INVITE" + (char) 9 + (inviterName == null ? "" : inviterName)
            + (char) 9 + (inviterId == null ? "" : inviterId) + (char) 9 + (room == null ? "" : room);
    }

    /** Decode INVITE -> {inviterName, inviterId, room}; null if not an invite. */
    public static String[] decodeInviteCommand(String cmd) {
        if (cmd == null || !cmd.startsWith("INVITE" + (char) 9)) return null;
        String[] p = cmd.split(String.valueOf((char) 9), -1);
        if (p.length < 4) return null;
        return new String[]{p[1], p[2], p[3]};
    }

    public static final String DICE_MARKER_START = "<!--VDICE|";
    public static final String DICE_MARKER_END = "-->";

    /** Encode overlay dice metadata invisibly inside a VASSAL DisplayText (HTML comment). */
    public static String encodeDiceMarker(String rollerId, String rollerName, String value) {
        return DICE_MARKER_START + encodeDicePart(rollerId) + "|" + encodeDicePart(rollerName)
            + "|" + encodeDicePart(value) + DICE_MARKER_END;
    }

    private static String encodeDicePart(String s) {
        try {
            return java.net.URLEncoder.encode(s == null ? "" : s, "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    private static String decodeDicePart(String s) {
        try {
            return java.net.URLDecoder.decode(s == null ? "" : s, "UTF-8");
        } catch (Exception e) {
            return s == null ? "" : s;
        }
    }

    /**
     * If text contains a VDICE marker, returns {strippedText, rollerId, rollerName, value};
     * otherwise returns null.
     */
    public static String[] parseDiceMarker(String text) {
        if (text == null) return null;
        int start = text.indexOf(DICE_MARKER_START);
        if (start < 0) return null;
        int end = text.indexOf(DICE_MARKER_END, start);
        if (end < 0) return null;
        String body = text.substring(start + DICE_MARKER_START.length(), end);
        String[] f = body.split(java.util.regex.Pattern.quote("|"), -1);
        if (f.length < 3) return null;
        String stripped = text.substring(0, start) + text.substring(end + DICE_MARKER_END.length());
        return new String[]{stripped, decodeDicePart(f[0]), decodeDicePart(f[1]), decodeDicePart(f[2])};
    }

    public static class NetPlayer {
        public String id = "";
        public String name = "";
        public String room = "";
        public String client = "";
        public String moduleVersion = "";
        public String profile = "";
        public String ip = "";
        public boolean looking;
        public boolean away;
    }
}
