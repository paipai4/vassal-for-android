package VASSAL.android.player;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Decodes VASSAL piece definitions ("+/null/type/state" AddPiece commands).
 *
 * Trait chains are encoded in layers: Decorator.getType() uses a tab-delimited
 * SequenceEncoder and append() escapes tabs in the already-encoded inner chain,
 * so deeper separators get progressively more backslashes. Decoding therefore
 * peels one trait per recursion level, exactly like BasicCommandEncoder.createPiece
 * and Decorator.setState do in VASSAL.
 */
public final class PieceDecoder {
    private PieceDecoder() {
    }

    public static class AddPiece {
        public String id = "";
        public String type = "";
        public String state = "";
    }

    public static AddPiece parseAdd(String def) {
        if (def == null) {
            return null;
        }
        int p = def.indexOf("+/");
        if (p < 0) {
            return null;
        }
        String s = def.substring(p + 2);
        Seq.Decoder d = new Seq.Decoder(s, '/');
        AddPiece ap = new AddPiece();
        if (!d.hasMoreTokens()) {
            return null;
        }
        ap.id = d.nextToken();
        if (!d.hasMoreTokens()) {
            return null;
        }
        ap.type = d.nextToken();
        ap.state = d.hasMoreTokens() ? d.nextToken() : "";
        return ap;
    }

    public static List<Trait> decode(VmodModule module, String defText) {
        List<Trait> out = new ArrayList<>();
        AddPiece ap = parseAdd(defText);
        if (ap == null) {
            return out;
        }
        decodeChain(module, ap.type, ap.state, out, new HashSet<String>(), 0);
        if (module != null && module.ocs.present) module.ocs.convertLegacyPiece(out);
        return out;
    }

    /** Decode an already separated AddPiece type/state pair (used by online sync). */
    public static List<Trait> decodeTypeState(VmodModule module, String type, String state) {
        List<Trait> out = new ArrayList<>();
        decodeChain(module, type, state, out, new HashSet<String>(), 0);
        if (module != null && module.ocs.present) module.ocs.convertLegacyPiece(out);
        return out;
    }

    private static void decodeChain(VmodModule module, String type, String state,
                                    List<Trait> out, Set<String> stack, int depth) {
        if (type == null || depth > 64) {
            return;
        }
        Seq.Decoder td = new Seq.Decoder(type, '\t');
        if (!td.hasMoreTokens()) {
            return;
        }
        String typeToken = td.nextToken();
        String innerType = td.hasMoreTokens() ? td.nextToken() : null;

        Seq.Decoder sd = new Seq.Decoder(state == null ? "" : state, '\t');
        String stateToken = sd.hasMoreTokens() ? sd.nextToken() : "";
        String innerState = sd.hasMoreTokens() ? sd.nextToken() : "";

        String kind = kindOf(typeToken);
        try {
            if ("prototype".equals(kind)) {
                String rest = typeToken.length() > kind.length() ? typeToken.substring(kind.length() + 1) : "";
                Seq.Decoder nd = new Seq.Decoder(rest, ';');
                String pname = nd.hasMoreTokens() ? nd.nextToken() : "";
                String pdef = module == null ? null : module.getPrototype(pname);
                if (pdef != null && !stack.contains(pname) && depth < 32) {
                    stack.add(pname);
                    AddPiece pap = parseAdd(pdef);
                    if (pap != null) {
                        List<Trait> pt = new ArrayList<>();
                        decodeChain(module, pap.type, pap.state, pt, stack, depth + 1);
                        for (int i = pt.size() - 1; i >= 0; i--) {
                            if ("piece".equals(pt.get(i).kind)) {
                                pt.remove(i);
                                break;
                            }
                        }
                        out.addAll(pt);
                    }
                    stack.remove(pname);
                }
            } else {
                Trait parsed = parseTrait(typeToken, stateToken);
                if (parsed != null) {
                    out.add(shareImmutableTrait(module, parsed));
                }
            }
        } catch (Throwable traitError) {
            if (module != null && module.loadWarnings.size() < 80) {
                module.loadWarnings.add("trait decode failed: " + kind);
            }
        }
        if (innerType != null) {
            decodeChain(module, innerType, innerState, out, stack, depth + 1);
        }
    }

    /**
     * Stateless decorators repeat thousands of times in large modules (e.g. OCS PlaceMarker /
     * SubMenu traits). Sharing one immutable Trait instance per type string avoids hundreds of
     * megabytes of duplicate field storage without changing runtime behaviour.
     */
    private static Trait shareImmutableTrait(VmodModule module, Trait t) {
        if (module == null || t == null) return t;
        String kind = t.kind;
        if (!("placemark".equals(kind) || "replace".equals(kind) || "return".equals(kind)
            || "delete".equals(kind) || "clone".equals(kind) || "submenu".equals(kind)
            || "menuSeparator".equals(kind) || "cmt".equals(kind) || "locmsg".equals(kind)
            || "globalkey".equals(kind) || "calcProp".equals(kind) || "immob".equals(kind))) {
            return t;
        }
        // Kinds with lazily generated fallback key ids mutate t.keyId / t.placeKeyId /
        // t.returnKeyId when a command has no configured key; only share those when explicit.
        if ("delete".equals(kind) || "clone".equals(kind)) {
            if (t.keyId == null || t.keyId.isEmpty()) return t;
        } else if ("placemark".equals(kind) || "replace".equals(kind)) {
            if (t.placeKeyId == null || t.placeKeyId.isEmpty()) return t;
        } else if ("return".equals(kind)) {
            if (t.returnKeyId == null || t.returnKeyId.isEmpty()) return t;
        }
        String key = t.typeToken == null ? "" : t.typeToken;
        if (t.stateToken != null && !t.stateToken.isEmpty()) {
            key = key + "\u0000" + t.stateToken;
        }
        return module.internSharedTrait(kind, key, t);
    }

    public static String kindOf(String typeToken) {
        if (typeToken == null) {
            return "";
        }
        int i = typeToken.indexOf(';');
        return i >= 0 ? typeToken.substring(0, i) : typeToken;
    }

    private static String restOf(String typeToken, String kind) {
        int i = typeToken.indexOf(';');
        return i >= 0 && i + 1 <= typeToken.length() ? typeToken.substring(i + 1) : "";
    }

    // ------------------------------------------------------------------
    // Key id helpers. A key is identified by name when it is a named key
    // (VASSAL matches named keys by name regardless of stored numeric code),
    // otherwise by keyCode + modifiers.
    // ------------------------------------------------------------------

    public static String parseKeyId(String token) {
        if (token == null) {
            return "";
        }
        String t = token.trim();
        if (t.isEmpty()) {
            return "";
        }
        int c1 = t.indexOf(',');
        if (c1 < 0) {
            char ch = t.charAt(0);
            if (ch == 0) {
                return "";
            }
            return "C:" + (int) ch + ":128";
        }
        int c2 = t.indexOf(',', c1 + 1);
        String sc = t.substring(0, c1).trim();
        String sm = c2 >= 0 ? t.substring(c1 + 1, c2).trim() : t.substring(c1 + 1).trim();
        String name = c2 >= 0 ? t.substring(c2 + 1) : "";
        try {
            int code = Integer.parseInt(sc);
            int mod = Integer.parseInt(sm);
            if (code == 0 && mod == 0 && name.isEmpty()) {
                return "";
            }
            if (!name.isEmpty()) {
                return "N:" + name;
            }
            // AWT KeyStroke encodings in modules may contain both legacy modifier bits
            // (SHIFT=1, CTRL=2, META=4, ALT=8) and extended down-masks
            // (SHIFT=64, CTRL=128, META=256, ALT=512). Normalize to extended masks so
            // desktop-recorded hotkeys match Android KeyEvent modifiers.
            int norm = mod;
            if ((norm & 1) != 0) norm |= 64;
            if ((norm & 2) != 0) norm |= 128;
            if ((norm & 4) != 0) norm |= 256;
            if ((norm & 8) != 0) norm |= 512;
            norm &= ~15;
            return "C:" + code + ":" + norm;
        } catch (NumberFormatException e) {
            return "";
        }
    }

    private static String plainKeyId(String plain) {
        if (plain == null || plain.isEmpty()) {
            return "";
        }
        char ch = plain.charAt(0);
        return ch == 0 ? "" : "C:" + (int) ch + ":128";
    }

    public static String[] parseKeyArray(String token) {
        if (token == null || token.isEmpty()) {
            return new String[0];
        }
        if (token.indexOf(',') < 0) {
            List<String> out = new ArrayList<>();
            for (int i = 0; i < token.length(); i++) {
                char ch = token.charAt(i);
                if (ch != 0 && ch != ' ') {
                    out.add("C:" + (int) ch + ":128");
                }
            }
            return out.toArray(new String[0]);
        }
        List<String> items = Seq.split(token, ',');
        List<String> out = new ArrayList<>();
        for (String it : items) {
            String id = parseKeyId(it);
            if (!id.isEmpty()) {
                out.add(id);
            }
        }
        return out.toArray(new String[0]);
    }

    // ------------------------------------------------------------------
    // Trait parsing
    // ------------------------------------------------------------------

    private static Trait parseTrait(String tt, String st) {
        Trait t = new Trait();
        t.typeToken = tt;
        t.stateToken = st;
        t.kind = kindOf(tt);
        switch (t.kind) {
            case "piece":
                parseBasicPiece(t, tt, st);
                break;
            case "emb":
                parseLegacyEmbellishment(t, tt, st);
                break;
            case "emb2":
            case "emb1":
                parseEmbellishment(t, tt, st);
                break;
            case "markmoved":
                parseMovementMarkable(t, tt, st);
                break;
            case "mark":
                parseMarker(t, tt, st);
                break;
            case "delete":
            case "clone": {
                Seq.Decoder d = new Seq.Decoder(restOf(tt, t.kind), ';');
                t.commandName = d.nextToken("");
                t.keyId = parseKeyId(d.nextToken(""));
                break;
            }
            case "sendto":
                parseSendTo(t, tt);
                break;
            case "macro":
                parseMacro(t, tt);
                break;
            case "report":
                parseReport(t, tt, st);
                break;
            case "setprop":
                parseSetprop(t, tt);
                break;
            case "footprint":
                parseFootprint(t, tt, st);
                break;
            case "label":
                parseLabel(t, tt, st);
                break;
            case "immob":
                parseImmob(t, tt);
                break;
            case "return":
                parseReturn(t, tt);
                break;
            case "placemark":
                parsePlacemark(t, tt);
                break;
            case "AreaOfEffect":
                parseAreaOfEffect(t, tt, st);
                break;
            case "PROP":
                parseDynamicProperty(t, tt, st);
                break;
            case "globalhotkey":
                parseGlobalHotKey(t, tt);
                break;
            case "rotate":
                parseFreeRotator(t, tt, st);
                break;
            case "pivot":
                parsePivot(t, tt);
                break;
            case "playSound":
                parsePlaySound(t, tt);
                break;
            case "calcProp":
                parseCalcProp(t, tt);
                break;
            case "globalkey":
                parseGlobalKeyTrait(t, tt);
                break;
            case "translate":
                parseTranslate(t, tt);
                break;
            case "replace":
                parsePlacemark(t, tt);
                break;
            case "setpieceprop":
                parseSetPieceProperty(t, tt);
                break;
            case "basicName":
                parseBasicName(t, tt);
                break;
            case "deselect":
                parseDeselect(t, tt);
                break;
            case "obs":
                parseObscurable(t, tt, st);
                break;
            case "hide":
                parseHideable(t, tt, st);
                break;
            case "mat":
                parseMat(t, tt, st);
                break;
            case "matPiece":
                parseMatCargo(t, tt, st);
                break;
            case "attach":
                parseAttachment(t, tt, st);
                break;
            case "nonRect2":
            case "nonRect":
                parseNonRectangular(t, tt);
                break;
            case "table":
                parseTableInfo(t, tt, st);
                break;
            case "propertysheet":
                parsePropertySheet(t, tt, st);
                break;
            case "border":
                parseBorderOutline(t, tt);
                break;
            case "restrict":
                parseRestricted(t, tt, st);
                break;
            case "hideCmd":
                parseRestrictCommands(t, tt);
                break;
            case "button":
                parseActionButton(t, tt);
                break;
            case "locCommand":
                parseMultiLocation(t, tt);
                break;
            case "cmt":
            case "locmsg":
            case "menuSeparator":
            case "submenu":
                // Comment/translation/menu grouping decorators have no runtime behaviour on Android.
                break;
            case "ca":
            case "cc":
            case "ar":
            case "hq":
            case "dc":
            case "tc":
            case "rs":
            case "ld":
            case "sc":
            case "ax":
            case "ac":
            case "ff":
            case "ab":
            case "hc":
            case "sp":
            case "rp":
            case "am":
            case "gc":
            case "rc":
            case "oc":
            case "uc":
                parseOcsTrait(t, tt);
                break;
            case "RsrGlobal":
                t.rsrGlobal = true;
                t.rsrDescription = restOf(tt, "RsrGlobal");
                t.rsrState = new String[31];
                break;
            case "RsrTrait":
                t.rsrTrait = true;
                t.rsrDescription = restOf(tt, "RsrTrait");
                t.rsrState = new String[27];
                break;
            case "rsr_immob":
                t.rsrImmob = true;
                break;
            case "TerrainMapAreaOfEffect":
                parseAvlTerrainArea(t, tt, st);
                break;
            case "TerrainMapCounterAreaCommand":
                parseAvlTerrainCounterCommand(t, tt);
                break;
            case "avlsendto":
                parseAvlSendTo(t, tt);
                break;
            case "info":
                t.infoText = restOf(tt, "info");
                break;
            default:
                break;
        }
        if (t.isOcs() || t.rsrGlobal || t.rsrTrait) {
            applyTraitState(t, st);
        }
        return t;
    }

    private static void parseAvlTerrainArea(Trait t, String tt, String st) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "TerrainMapAreaOfEffect"), ';');
        t.terrainCommandText = d.nextToken("Toggle visibility");
        t.terrainKeyId = parseKeyId(d.nextToken(""));
        String shader = d.nextToken("");
        t.terrainShaderName = shader == null ? "" : shader;
        t.terrainDesc = d.nextToken("");
        t.terrainActive = st != null && "true".equalsIgnoreCase(st.trim());
    }

    private static void parseAvlTerrainCounterCommand(Trait t, String tt) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "TerrainMapCounterAreaCommand"), ';');
        t.terrainCommandText = d.nextToken("");
        t.terrainKeyId = parseKeyId(d.nextToken(""));
        t.terrainFilter = d.nextToken("");
        t.terrainActive = false;
        t.terrainGlobalKeyId = parseKeyId(d.nextToken(""));
        t.terrainReportSingle = d.nextBoolean(true);
        t.terrainSelectFromDeck = d.nextInt(-1);
        String shader = d.nextToken("");
        t.terrainShaderName = shader == null ? "" : shader;
        t.terrainDesc = d.nextToken("");
    }

    private static void parseAvlSendTo(Trait t, String tt) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "avlsendto"), ';');
        t.avlSendCommandName = d.nextToken("");
        t.avlSendKeyId = parseKeyId(d.nextToken(""));
        t.avlSendMap = d.nextToken("");
        t.avlSendBoard = d.nextToken("");
        t.avlSendX = d.nextInt(0);
        t.avlSendY = d.nextInt(0);
        t.avlBackCommandName = d.nextToken("");
        t.avlBackKeyId = parseKeyId(d.nextToken(""));
    }

    /**
     * Native support for the OCS plugin counter decorators
     * (net.cantab.hayward.george.OCS.Counters): ca/ar/cc/hq are Land units
     * carrying side/factors/division; am/gc are plain markers.
     */
    private static void parseOcsCounter(Trait t, String tt, boolean land) {
        t.ocsLand = land;
        t.ocsSide = -1;
        t.ocsFactors = "";
        t.ocsDivision = "";
        if (!land) return;
        try {
            Seq.Decoder d = new Seq.Decoder(restOf(tt, t.kind), ';');
            if (d.hasMoreTokens()) t.ocsSide = d.nextInt(-1);
            if (d.hasMoreTokens()) t.ocsFactors = d.nextToken("");
            if (d.hasMoreTokens()) t.ocsDivision = d.nextToken("");
        } catch (Throwable ignored) {
        }
    }

    /** Full OCS counter model (net.cantab.hayward.george.OCS.Counters.*). */
    private static void parseOcsTrait(Trait t, String tt) {
        t.ocsSide = -1;
        t.ocsFactors = "";
        t.ocsDivision = "";
        String kind = t.kind;
        try {
            Seq.Decoder d = new Seq.Decoder(restOf(tt, kind), ';');
            if ("ca".equals(kind) || "cc".equals(kind) || "ar".equals(kind) || "hq".equals(kind)) {
                t.ocsCategory = "Land";
                t.ocsLand = true;
                if ("ca".equals(kind)) t.ocsAttackCapable = true;
                else if ("cc".equals(kind)) t.ocsDefensive = true;
                else if ("ar".equals(kind)) t.ocsArtillery = true;
                else if ("hq".equals(kind)) t.ocsHq = true;
                if (d.hasMoreTokens()) t.ocsSide = d.nextInt(-1);
                if (d.hasMoreTokens()) t.ocsFactors = d.nextToken("");
                if (d.hasMoreTokens()) t.ocsDivision = d.nextToken("");
            } else if ("dc".equals(kind) || "tc".equals(kind)) {
                t.ocsCategory = "Unit";
                if ("dc".equals(kind)) t.ocsDivisionMarker = true;
                else t.ocsTransport = true;
                if (d.hasMoreTokens()) t.ocsSide = d.nextInt(-1);
                if (d.hasMoreTokens()) t.ocsDivision = d.nextToken("");
            } else if ("rs".equals(kind) || "ld".equals(kind) || "sc".equals(kind)
                || "ax".equals(kind) || "ac".equals(kind) || "ff".equals(kind)) {
                t.ocsCategory = "Unit";
                if ("rs".equals(kind)) t.ocsReserve = true;
                else if ("ld".equals(kind)) t.ocsLeader = true;
                else if ("sc".equals(kind)) t.ocsShip = true;
                else {
                    t.ocsAircraft = true;
                    if ("ff".equals(kind)) t.ocsFighter = true;
                }
                if (d.hasMoreTokens()) t.ocsSide = d.nextInt(-1);
            } else if ("ab".equals(kind) || "hc".equals(kind) || "sp".equals(kind) || "rp".equals(kind)) {
                t.ocsCategory = "Controlled";
                if ("ab".equals(kind)) t.ocsAirbase = true;
                else if ("hc".equals(kind)) t.ocsHedgehog = true;
                else if ("sp".equals(kind)) t.ocsSupply = true;
                else t.ocsReplacement = true;
                // side is stored in the state token for Controlled pieces.
            } else if ("gc".equals(kind) || "am".equals(kind) || "rc".equals(kind)) {
                t.ocsCategory = "Marker";
                if ("gc".equals(kind)) t.ocsGameMarker = true;
                else if ("am".equals(kind)) t.ocsAttackMarker = true;
                else t.ocsReplaceCard = true;
            } else if ("oc".equals(kind) || "uc".equals(kind)) {
                t.ocsCategory = "Info";
                if ("oc".equals(kind)) t.ocsOver = true;
                else t.ocsUnder = true;
            }
        } catch (Throwable ignored) {
        }
    }

    private static void parseBasicPiece(Trait t, String tt, String st) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "piece"), ';');
        d.nextToken("");
        d.nextToken("");
        t.imageName = d.nextToken("");
        t.commonName = d.nextToken("");
        if (st != null && !st.isEmpty()) {
            Seq.Decoder sd = new Seq.Decoder(st, ';');
            t.mapName = sd.nextToken("null");
            t.basicX = sd.nextInt(0);
            t.basicY = sd.nextInt(0);
            t.gpId = sd.nextToken("0");
        }
    }

    private static void parseEmbellishment(Trait t, String tt, String st) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, t.kind), ';');
        t.activateCommand = d.nextToken("");
        d.nextInt(128); // activateModifiers
        t.activateKey = d.nextToken("A");
        t.upCommand = d.nextToken("");
        d.nextInt(128);
        t.upKey = d.nextToken("");
        t.downCommand = d.nextToken("");
        d.nextInt(128);
        t.downKey = d.nextToken("");
        t.resetCommand = d.nextToken("");
        String resetKeyTok = d.nextToken(""); // resetKey (NamedKeyStroke)
        t.resetLevel = d.nextToken("1");
        t.drawUnderneathWhenSelected = d.nextBoolean(false);
        t.xOff = d.nextInt(0);
        t.yOff = d.nextInt(0);
        t.layerImages = d.nextStringArray(1);
        t.layerNames = d.nextStringArray(t.layerImages.length);
        t.loopLevels = d.nextBoolean(true);
        t.layerName = d.nextToken("");
        String rndKeyTok = d.nextToken(""); // rndKey
        t.embRndText = d.nextToken("");
        t.followProperty = d.nextBoolean(false);
        t.propertyName = d.nextToken("");
        t.firstLevelValue = d.nextInt(1);
        t.version = d.nextInt(0);
        t.alwaysActive = d.nextBoolean(true);
        String actStrokeTok = d.nextToken(""); // activateKeyStroke
        String incStrokeTok = d.nextToken(""); // increaseKeyStroke
        String decStrokeTok = d.nextToken(""); // decreaseKeyStroke
        d.nextToken(""); // description
        t.layerScale = d.nextDouble(1.0);
        t.onlyPropertyName = d.nextToken("");
        t.onlyPropertyState = d.nextToken("true");

        t.activateKeyId = parseKeyId(actStrokeTok);
        if (t.activateKeyId.isEmpty() && !t.activateCommand.isEmpty()) {
            t.activateKeyId = plainKeyId(t.activateKey);
        }
        t.upKeyId = parseKeyId(incStrokeTok);
        if (t.upKeyId.isEmpty() && !t.upCommand.isEmpty()) {
            t.upKeyId = plainKeyId(t.upKey);
        }
        t.downKeyId = parseKeyId(decStrokeTok);
        if (t.downKeyId.isEmpty() && !t.downCommand.isEmpty()) {
            t.downKeyId = plainKeyId(t.downKey);
        }
        t.resetKeyId = parseKeyId(resetKeyTok);
        t.rndKeyId = parseKeyId(rndKeyTok);

        if (t.version == 0) {
            // Legacy Embellishment encoding (e.g. AVL Unit "Active" layer):
            // the layer can be toggled when an activation key char is present.
            t.alwaysActive = t.activateKey == null || t.activateKey.isEmpty();
            if (t.activateKeyId.isEmpty() && !t.activateKey.isEmpty()) {
                t.activateKeyId = plainKeyId(t.activateKey.substring(0, 1));
            }
        }
        int defValue = t.alwaysActive ? 1 : -1;
        int sv = defValue;
        if (st != null) {
            Seq.Decoder sd = new Seq.Decoder(st, ';');
            sv = sd.nextInt(defValue);
        }
        int n = t.layerImages.length;
        if (n > 0) {
            sv = Math.min(Math.max(-n, sv), n);
        }
        t.value = sv;
    }

    /**
     * Legacy Embellishment encoding ("emb;"): keyInfo;activateCommand;upKey;upCommand;
     * downKey;downCommand;xOffset;yOffset;image[,name];... . Converted to the modern
     * embellishment fields so drawing/key handling matches the desktop converter.
     */
    private static void parseLegacyEmbellishment(Trait t, String tt, String st) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "emb"), ';');
        String keyInfo = d.nextToken("");
        Seq.Decoder kd = new Seq.Decoder(keyInfo, ';');
        String actKey = normalizeLegacyKey(kd.nextToken(""));
        String resetCmd = "";
        String resetKeyTok = "";
        String resetLvl = "0";
        if (kd.hasMoreTokens()) {
            resetCmd = kd.nextToken("");
            resetKeyTok = kd.nextToken("");
            resetLvl = kd.nextToken("0");
        }
        t.activateKey = actKey;
        t.resetCommand = resetCmd;
        t.resetLevel = resetLvl;
        t.activateCommand = d.nextToken("");
        t.drawUnderneathWhenSelected = t.activateCommand.startsWith("_");
        if (t.drawUnderneathWhenSelected) {
            t.activateCommand = t.activateCommand.substring(1);
        }
        t.upKey = normalizeLegacyKey(d.nextToken(""));
        t.upCommand = d.nextToken("");
        t.downKey = normalizeLegacyKey(d.nextToken(""));
        t.downCommand = d.nextToken("");
        t.xOff = d.nextInt(0);
        t.yOff = d.nextInt(0);
        List<String> images = new ArrayList<>();
        List<String> names = new ArrayList<>();
        while (d.hasMoreTokens()) {
            String sub = d.nextToken("");
            List<String> parts = Seq.split(sub, ',');
            String img = parts.size() > 0 && parts.get(0) != null ? parts.get(0) : "";
            String nm = parts.size() > 1 && parts.get(1) != null ? parts.get(1) : "";
            images.add(img);
            names.add(nm);
        }
        if (images.isEmpty()) {
            images.add("");
            names.add("");
        }
        t.layerImages = images.toArray(new String[0]);
        t.layerNames = names.toArray(new String[0]);
        t.loopLevels = true;
        t.alwaysActive = actKey.isEmpty();
        t.activateKeyId = actKey.isEmpty() ? "" : plainKeyId(actKey);
        t.upKeyId = t.upKey.isEmpty() ? "" : plainKeyId(t.upKey);
        t.downKeyId = t.downKey.isEmpty() ? "" : plainKeyId(t.downKey);
        t.resetKeyId = parseKeyId(resetKeyTok);
        t.rndKeyId = "";
        t.kind = "emb2";
        int defValue = t.alwaysActive ? 1 : -1;
        int sv = defValue;
        if (st != null) {
            try {
                Seq.Decoder sd = new Seq.Decoder(st, ';');
                sv = sd.nextInt(defValue);
            } catch (Throwable ignored) {
            }
        }
        int n = t.layerImages.length;
        if (n > 0) sv = Math.min(Math.max(-n, sv), n);
        t.value = sv;
    }

    private static String normalizeLegacyKey(String s) {
        if (s == null) return "";
        String t = s.trim();
        return t.isEmpty() ? "" : t.substring(0, 1).toUpperCase(java.util.Locale.ROOT);
    }

    private static void parseMovementMarkable(Trait t, String tt, String st) {
        Seq.Decoder d = new Seq.Decoder(tt, ';');
        d.nextToken(); // ID
        t.movedIcon = d.nextToken("");
        t.movedXOff = d.nextInt(0);
        t.movedYOff = d.nextInt(0);
        t.moveCommand = d.nextToken("");
        t.keyId = parseKeyId(d.nextToken(""));
        d.nextToken(""); // description
        d.nextBoolean(false); // ignoreSameLocation
        t.moveCommandTrue = d.nextToken("");
        t.keyTrueId = parseKeyId(d.nextToken(""));
        t.moveCommandFalse = d.nextToken("");
        t.keyFalseId = parseKeyId(d.nextToken(""));
        t.hasMoved = "true".equals(st);
    }

    private static void parseMarker(Trait t, String tt, String st) {
        String rest = restOf(tt, "mark");
        List<String> keys = Seq.split(rest, ',');
        t.markerKeys = keys.toArray(new String[0]);
        t.markerValues = new String[t.markerKeys.length];
        for (int i = 0; i < t.markerValues.length; i++) {
            t.markerValues[i] = "";
        }
        if (st != null && !st.isEmpty()) {
            List<String> vals = Seq.split(st, ',');
            for (int i = 0; i < vals.size() && i < t.markerValues.length; i++) {
                t.markerValues[i] = vals.get(i);
            }
        }
    }

    private static void parseSendTo(Trait t, String tt) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "sendto"), ';');
        t.sendCommandName = d.nextToken("");
        t.sendKeyId = parseKeyId(d.nextToken(""));
        t.sendMap = d.nextToken("");
        t.sendBoard = d.nextToken("");
        t.sendX = d.nextToken("0");
        t.sendY = d.nextToken("0");
        t.sendBackCommand = d.nextToken("");
        t.sendBackKeyId = parseKeyId(d.nextToken(""));
        t.sendXIndex = d.nextToken("0");
        t.sendYIndex = d.nextToken("0");
        t.sendXOffset = d.nextToken("1");
        t.sendYOffset = d.nextToken("1");
        d.nextToken(""); // description
        t.sendDestination = d.nextToken("L");
        if (t.sendDestination.isEmpty()) {
            t.sendDestination = "L";
        }
        t.sendZone = d.nextToken("");
        t.sendRegion = d.nextToken("");
        t.sendPropertyFilter = d.nextToken("");
        t.sendGridLocation = d.nextToken("");
    }

    private static void parseMacro(Trait t, String tt) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "macro"), ';');
        d.nextToken(""); // name
        t.macroCommand = d.nextToken("");
        t.macroKeyId = parseKeyId(d.nextToken(""));
        t.macroPropertyMatch = d.nextToken("");
        String watchToken = d.nextToken("");
        String actionToken = d.nextToken("");
        t.macroWatchKeys = parseKeyArray(watchToken);
        t.macroActionKeys = parseKeyArray(actionToken);
        t.macroLoop = parseBoolTok(d.nextToken(""), false);
        t.macroPreLoopKeyId = parseKeyId(d.nextToken(""));
        t.macroPostLoopKeyId = parseKeyId(d.nextToken(""));
        String lt = d.nextToken("");
        t.macroLoopType = lt == null || lt.isEmpty() ? "counted" : lt;
        t.macroWhileExpr = d.nextToken("");
        t.macroUntilExpr = d.nextToken("");
        String lc = d.nextToken("");
        t.macroLoopCount = lc == null || lc.isEmpty() ? "1" : lc;
        t.macroIndex = parseBoolTok(d.nextToken(""), false);
        t.macroIndexProperty = d.nextToken("");
        String is = d.nextToken("");
        t.macroIndexStart = is == null || is.isEmpty() ? "1" : is;
        String ist = d.nextToken("");
        t.macroIndexStep = ist == null || ist.isEmpty() ? "1" : ist;
    }

    private static void parseReport(Trait t, String tt, String st) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "report"), ';');
        t.reportKeys = parseKeyArray(d.nextToken(""));
        t.reportFormat = d.nextToken("");
        t.reportCycleDownKeys = parseKeyArray(d.nextToken(""));
        String cycleToken = d.nextToken("");
        if (cycleToken != null && !cycleToken.isEmpty()) {
            List<String> cf = Seq.split(cycleToken, ',');
            t.reportCycleFormats = cf.toArray(new String[0]);
        } else {
            t.reportCycleFormats = new String[0];
        }
        d.nextToken(""); // description
        t.reportNoSuppress = parseBoolTok(d.nextToken(""), false);
        if (st != null && !st.isEmpty()) {
            try {
                t.reportCycleIndex = Integer.parseInt(st.trim());
            } catch (NumberFormatException ignored) {
                t.reportCycleIndex = -1;
            }
        }
    }

    private static void parseSetprop(Trait t, String tt) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "setprop"), ';');
        t.setpropName = d.nextToken("name");
        d.nextToken(""); // constraints
        String listToken = d.nextToken("");
        d.nextToken(""); // description
        d.nextToken(""); // propertyLevel
        d.nextToken(""); // searchName
        if (listToken == null || listToken.isEmpty()) {
            return;
        }
        List<String> entries = Seq.split(listToken, ',');
        List<String> names = new ArrayList<>();
        List<String> keys = new ArrayList<>();
        List<String> changers = new ArrayList<>();
        for (String entry : entries) {
            if (entry == null || entry.isEmpty()) {
                continue;
            }
            // Each entry was itself encoded with ':' delimiter inside a comma list.
            List<String> parts = Seq.split(entry, ':');
            if (parts.isEmpty()) {
                continue;
            }
            String cmdName = parts.size() > 0 ? parts.get(0) : "";
            String keyTok = parts.size() > 1 ? parts.get(1) : "";
            String changer = parts.size() > 2 ? parts.get(2) : "";
            names.add(cmdName);
            keys.add(parseKeyId(keyTok));
            changers.add(changer);
        }
        t.setpropCommandNames = names.toArray(new String[0]);
        t.setpropKeyIds = keys.toArray(new String[0]);
        t.setpropChangers = changers.toArray(new String[0]);
    }

    private static int parseIntTok(String tok, int def) {
        if (tok == null || tok.trim().isEmpty()) {
            return def;
        }
        try {
            return (int) Math.round(Double.parseDouble(tok.trim()));
        } catch (Exception e) {
            return def;
        }
    }

    private static double parseDoubleTok(String tok, double def) {
        if (tok == null || tok.trim().isEmpty()) {
            return def;
        }
        try {
            return Double.parseDouble(tok.trim());
        } catch (Exception e) {
            return def;
        }
    }

    private static boolean parseBoolTok(String tok, boolean def) {
        if (tok == null || tok.trim().isEmpty()) {
            return def;
        }
        return "true".equalsIgnoreCase(tok.trim());
    }

    private static char parseCharTok(String tok, char def) {
        if (tok == null || tok.isEmpty()) {
            return def;
        }
        return tok.charAt(0);
    }

    private static int parseColorTok(String tok, int def) {
        if (tok == null) {
            return def;
        }
        String s = tok.trim();
        if (s.isEmpty() || "null".equals(s)) {
            return def;
        }
        String[] p = s.split(",");
        try {
            int r = Integer.parseInt(p[0].trim());
            int g = p.length > 1 ? Integer.parseInt(p[1].trim()) : 0;
            int b = p.length > 2 ? Integer.parseInt(p[2].trim()) : 0;
            int a = p.length > 3 ? Integer.parseInt(p[3].trim()) : 255;
            return ((a & 0xFF) << 24) | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
        } catch (Exception e) {
            return def;
        }
    }

    public static void parseFootprintState(Trait t, String st) {
        Seq.Decoder sd = new Seq.Decoder(st == null ? "" : st, ';');
        t.trailGlobalVisibility = parseBoolTok(sd.nextToken(""), t.trailInitiallyVisible);
        t.trailLocalVisibility = t.trailGlobalVisibility;
        t.trailStartMap = sd.nextToken("");
        int items = parseIntTok(sd.nextToken(""), 0);
        t.trailPoints.clear();
        for (int i = 0; i < items; i++) {
            String point = sd.nextToken("");
            if (point.isEmpty()) {
                continue;
            }
            int comma = point.indexOf(',');
            if (comma < 0) {
                continue;
            }
            int px = parseIntTok(point.substring(0, comma), 0);
            int py = parseIntTok(point.substring(comma + 1), 0);
            t.trailPoints.add(new int[]{px, py});
        }
        t.trailEverInitialized = parseBoolTok(sd.nextToken(""), false);
        t.trailLastPointListSize = parseIntTok(sd.nextToken(""), t.trailPoints.size());
        t.trailInitialized = true;
    }

    private static void parseFootprint(Trait t, String tt, String st) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "footprint"), ';');
        t.trailKeyId = parseKeyId(d.nextToken(""));
        t.trailMenuCommand = d.nextToken("");
        t.trailInitiallyVisible = parseBoolTok(d.nextToken(""), false);
        t.trailGloballyVisible = parseBoolTok(d.nextToken(""), false);
        t.trailCircleRadius = parseIntTok(d.nextToken(""), 10);
        t.trailFillColor = parseColorTok(d.nextToken(""), 0xFFFFFFFF);
        t.trailLineColor = parseColorTok(d.nextToken(""), 0xFF000000);
        t.trailSelectedTransparency = parseIntTok(d.nextToken(""), 100);
        t.trailUnselectedTransparency = parseIntTok(d.nextToken(""), 50);
        t.trailEdgePointBuffer = parseIntTok(d.nextToken(""), 20);
        t.trailEdgeDisplayBuffer = parseIntTok(d.nextToken(""), 30);
        t.trailLineWidth = parseDoubleTok(d.nextToken(""), 1.0);
        t.trailKeyOnId = parseKeyId(d.nextToken(""));
        t.trailKeyOffId = parseKeyId(d.nextToken(""));
        t.trailKeyClearId = parseKeyId(d.nextToken(""));
        d.nextToken(""); // description
        t.trailIgnoreSameLocation = parseBoolTok(d.nextToken(""), false);
        parseFootprintState(t, st);
    }

    private static void parseLabel(Trait t, String tt, String st) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "label"), ';');
        t.labelKeyId = parseKeyId(d.nextToken(""));
        t.labelMenuCommand = d.nextToken("");
        t.labelFontSize = parseIntTok(d.nextToken(""), 10);
        t.labelTextBg = parseColorTok(d.nextToken(""), 0x00000000);
        t.labelTextFg = parseColorTok(d.nextToken(""), 0xFF000000);
        t.labelVerticalPos = parseCharTok(d.nextToken(""), 't');
        t.labelVerticalOffset = parseIntTok(d.nextToken(""), 0);
        t.labelHorizontalPos = parseCharTok(d.nextToken(""), 'c');
        t.labelHorizontalOffset = parseIntTok(d.nextToken(""), 0);
        t.labelVerticalJust = parseCharTok(d.nextToken(""), 'b');
        t.labelHorizontalJust = parseCharTok(d.nextToken(""), 'c');
        t.labelNameFormat = d.nextToken("$pieceName$ ($label$)");
        t.labelFontFamily = d.nextToken("Dialog");
        t.labelFontStyle = parseIntTok(d.nextToken(""), 0);
        t.labelRotateDegrees = parseIntTok(d.nextToken(""), 0);
        t.labelPropertyName = d.nextToken("TextLabel");
        t.labelDescription = d.nextToken("");
        t.labelAlwaysUseFormat = parseBoolTok(d.nextToken(""), false);
        t.labelText = st == null ? "" : st.trim();
    }

    private static void parseImmob(Trait t, String tt) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "immob"), ';');
        String sel = d.nextToken("");
        String mov = d.nextToken("");
        String stack = d.nextToken("R");
        d.nextToken(""); // description
        t.immobNeverSelect = sel.indexOf('n') >= 0;
        t.immobIgnoreGrid = sel.indexOf('g') >= 0;
        t.immobShiftToSelect = sel.indexOf('i') >= 0;
        t.immobCtrlToSelect = sel.indexOf('t') >= 0;
        t.immobAltToSelect = sel.indexOf('c') >= 0;
        char mv = mov.isEmpty() ? 'N' : mov.charAt(0);
        t.immobNeverMove = mv == 'V';
        t.immobMoveIfSelected = mv == 'I';
        t.immobCanStack = !stack.isEmpty() && stack.charAt(0) == 'L';
    }

    private static void parseReturn(Trait t, String tt) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "return"), ';');
        t.returnCommandName = d.nextToken("");
        t.returnKeyId = parseKeyId(d.nextToken(""));
        t.returnDeckId = d.nextToken("");
        d.nextToken(""); // selectDeckPrompt
        d.nextToken(""); // description
        int version = parseIntTok(d.nextToken(""), 0);
        if (version < 2) {
            t.returnDeckSelect = t.returnDeckId.isEmpty();
            t.returnDeckExpr = t.returnDeckId;
        } else {
            t.returnDeckSelect = parseBoolTok(d.nextToken(""), true);
            t.returnDeckExpr = d.nextToken("");
        }
    }

    private static void parsePlacemark(Trait t, String tt) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "placemark"), ';');
        t.placeCommandName = d.nextToken("");
        t.placeKeyId = parseKeyId(d.nextToken(""));
        t.placeMarkerSpec = d.nextToken("");
        if ("null".equals(t.placeMarkerSpec)) {
            t.placeMarkerSpec = "";
        }
        t.placeMarkerText = d.nextToken("null");
        if ("null".equals(t.placeMarkerText)) {
            t.placeMarkerText = "";
        }
        t.placeXOffset = d.nextToken("0");
        t.placeYOffset = d.nextToken("0");
        t.placeMatchRotation = parseBoolTok(d.nextToken(""), false);
        t.placeAfterBurnerKeyId = parseKeyId(d.nextToken(""));
        d.nextToken(""); // description
        t.placeGpId = parseIntTok(d.nextToken(""), 0);
        t.placePlacement = parseIntTok(d.nextToken("0"), 0);
        t.placeAbove = parseBoolTok(d.nextToken(""), false);
        t.placeCopyDpsByName = parseBoolTok(d.nextToken(""), false);
        d.nextToken(""); // parameterList
        d.nextToken(""); // version
    }

    public static void parseAreaState(Trait t, String st) {
        if (t.aoeAlwaysActive) {
            t.aoeActive = true;
            t.aoeLocallyActive = true;
        } else {
            t.aoeActive = "true".equals(st == null ? "" : st.trim());
            t.aoeLocallyActive = t.aoeActive;
        }
    }

    private static void parseAreaOfEffect(Trait t, String tt, String st) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "AreaOfEffect"), ';');
        t.aoeColor = parseColorTok(d.nextToken(""), 0xFF808080);
        t.aoeAlpha = parseIntTok(d.nextToken(""), 30) / 100.0f;
        t.aoeRadius = parseIntTok(d.nextToken(""), 1);
        t.aoeAlwaysActive = parseBoolTok(d.nextToken(""), true);
        if (t.aoeAlwaysActive) {
            t.aoeActive = true;
            t.aoeLocallyActive = true;
        }
        t.aoeActivateCommand = d.nextToken("");
        t.aoeActivateKeyId = parseKeyId(d.nextToken(""));
        t.aoeMapShaderName = d.nextToken("");
        t.aoeFixedRadius = parseBoolTok(d.nextToken(""), true);
        t.aoeRadiusMarker = d.nextToken("");
        t.aoeDescription = d.nextToken("");
        t.aoeName = d.nextToken("");
        t.aoeOnMenuText = d.nextToken("");
        t.aoeOnKeyId = parseKeyId(d.nextToken(""));
        t.aoeOffMenuText = d.nextToken("");
        t.aoeOffKeyId = parseKeyId(d.nextToken(""));
        t.aoeGloballyVisible = parseBoolTok(d.nextToken(""), true);
        t.aoeActive = t.aoeAlwaysActive;
        t.aoeLocallyActive = t.aoeActive;
        parseAreaState(t, st);
    }

    public static void parseDynamicCommands(Trait t, String listToken) {
        List<String> names = new ArrayList<>();
        List<String> keys = new ArrayList<>();
        List<String> changers = new ArrayList<>();
        if (listToken == null || listToken.isEmpty()) {
            t.dynCommandNames = new String[0];
            t.dynKeyIds = new String[0];
            t.dynChangers = new String[0];
            return;
        }
        for (String entry : Seq.split(listToken, ',')) {
            if (entry == null || entry.isEmpty()) {
                continue;
            }
            List<String> parts = Seq.split(entry, ':');
            if (parts.isEmpty()) {
                continue;
            }
            names.add(parts.get(0));
            keys.add(parseKeyId(parts.size() > 1 ? parts.get(1) : ""));
            changers.add(parts.size() > 2 ? parts.get(2) : "");
        }
        t.dynCommandNames = names.toArray(new String[0]);
        t.dynKeyIds = keys.toArray(new String[0]);
        t.dynChangers = changers.toArray(new String[0]);
    }

    private static void parseDynamicProperty(Trait t, String tt, String st) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "PROP"), ';');
        t.dynKey = d.nextToken("name");
        String cons = d.nextToken("");
        Seq.Decoder cd = new Seq.Decoder(cons, ',');
        t.dynNumeric = parseBoolTok(cd.nextToken(""), false);
        t.dynMin = parseIntTok(cd.nextToken(""), 0);
        t.dynMax = parseIntTok(cd.nextToken(""), 100);
        t.dynWrap = parseBoolTok(cd.nextToken(""), false);
        parseDynamicCommands(t, d.nextToken(""));
        t.dynDescription = d.nextToken("");
        t.dynValue = st == null ? "" : st;
    }

    private static void parseGlobalHotKey(Trait t, String tt) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "globalhotkey"), ';');
        t.globalHotCommandName = d.nextToken("");
        t.globalHotCommandKeyId = parseKeyId(d.nextToken(""));
        t.globalHotTargetKeyId = parseKeyId(d.nextToken(""));
        t.globalHotDescription = d.nextToken("");
    }

    public static void parseRotatorState(Trait t, String tok) {
        if (t.rotFacings <= 1) {
            try {
                t.rotFreeAngle = Double.parseDouble(tok == null ? "0" : tok.trim());
            } catch (Exception e) {
                t.rotFreeAngle = 0.0;
            }
        } else {
            int idx = parseIntTok(tok, 0);
            t.rotAngleIndex = Math.max(0, Math.min(t.rotFacings - 1, idx));
        }
    }

    private static void parseFreeRotator(Trait t, String tt, String st) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "rotate"), ';');
        t.rotFacings = Math.max(1, parseIntTok(d.nextToken("1"), 1));
        if (t.rotFacings == 1) {
            t.rotSetAngleKeyId = parseKeyId(d.nextToken(""));
            t.rotSetAngleText = d.nextToken("");
        } else {
            t.rotCwKeyId = parseKeyId(d.nextToken(""));
            t.rotCcwKeyId = parseKeyId(d.nextToken(""));
            t.rotCwText = d.nextToken("");
            t.rotCcwText = d.nextToken("");
        }
        t.rotRndKeyId = parseKeyId(d.nextToken(""));
        t.rotRndText = d.nextToken("");
        t.rotName = d.nextToken("");
        t.rotDesc = d.nextToken("");
        t.rotDirectKeyId = parseKeyId(d.nextToken(""));
        t.rotDirectText = d.nextToken("");
        t.rotDirectExpr = d.nextToken("");
        t.rotDirectFacing = parseBoolTok(d.nextToken(""), true);
        t.rotAngleIndex = 0;
        t.rotFreeAngle = 0.0;
        parseRotatorState(t, st);
    }

    private static void parsePivot(Trait t, String tt) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "pivot"), ';');
        t.pivotCommandName = d.nextToken("");
        t.pivotKeyId = parseKeyId(d.nextToken(""));
        t.pivotX = parseIntTok(d.nextToken("0"), 0);
        t.pivotY = parseIntTok(d.nextToken("0"), 0);
        t.pivotFixed = parseBoolTok(d.nextToken(""), true);
        t.pivotAngle = parseDoubleTok(d.nextToken("90"), 90.0);
        t.pivotDesc = d.nextToken("");
        t.pivotCommand2Name = d.nextToken("");
        t.pivotKey2Id = parseKeyId(d.nextToken(""));
        t.pivotAngle2 = parseDoubleTok(d.nextToken("270"), 270.0);
    }

    private static void parsePlaySound(Trait t, String tt) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "playSound"), ';');
        t.soundFormat = d.nextToken("");
        t.soundMenuText = d.nextToken("");
        t.soundKeyId = parseKeyId(d.nextToken(""));
        d.nextToken("false"); // sendToOthers
        t.soundDescription = d.nextToken("");
        t.soundNoSuppress = parseBoolTok(d.nextToken(""), false);
    }

    public static void parseObscurableState(Trait t, String tok) {
        Seq.Decoder sd = new Seq.Decoder(tok == null ? "" : tok, ';');
        String by = sd.nextToken("null");
        if (by == null || by.isEmpty() || "null".equals(by)) {
            t.obsObscuredBy = "";
            t.obsOptions = "";
        } else {
            t.obsObscuredBy = by;
            t.obsOptions = sd.nextToken("");
        }
        t.obsPeeking = false;
    }

    private static void parseObscurable(Trait t, String tt, String st) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "obs"), ';');
        t.obsKeyId = parseKeyId(d.nextToken(""));
        t.obsImage = d.nextToken("");
        t.obsHideCommand = d.nextToken("");
        String ds = d.nextToken("I");
        if (ds == null || ds.isEmpty()) {
            ds = "I";
        }
        t.obsDisplayStyle = ds.charAt(0);
        t.obsDisplayArg = ds.length() > 1 ? ds.substring(1) : "";
        t.obsMaskName = d.nextToken("?");
        t.obsAccess = d.nextToken("");
        t.obsPeekCommand = d.nextToken("");
        t.obsDescription = d.nextToken("");
        t.obsAutoPeek = parseBoolTok(d.nextToken("true"), true);
        t.obsDealKeyId = parseKeyId(d.nextToken(""));
        t.obsDealExpr = d.nextToken("");
        t.obsPeekKeyId = "";
        if (t.obsDisplayStyle == 'P' && !t.obsDisplayArg.isEmpty()) {
            if (t.obsDisplayArg.length() == 1) {
                t.obsPeekKeyId = "C:" + (int) t.obsDisplayArg.charAt(0) + ":128";
            } else {
                t.obsPeekKeyId = parseKeyId(t.obsDisplayArg);
            }
        }
        t.obsObscuredBy = "";
        t.obsOptions = "";
        t.obsPeeking = false;
        parseObscurableState(t, st);
    }

    private static void parseHideable(Trait t, String tt, String st) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "hide"), ';');
        t.hideKeyId = parseKeyId(d.nextToken("I"));
        t.hideCommand = d.nextToken("");
        t.hideBgColor = parseColorTok(d.nextToken(""), 0);
        t.hideAccess = d.nextToken("");
        t.hideTransparency = parseDoubleTok(d.nextToken("0.3"), 0.3);
        t.hideDesc = d.nextToken("");
        t.hideDisableAutoReportMove = parseBoolTok(d.nextToken("false"), false);
        t.hiddenBy = "";
        parseHideableState(t, st);
    }

    public static void parseHideableState(Trait t, String tok) {
        String s = tok == null ? "" : tok.trim();
        t.hiddenBy = (s.isEmpty() || "null".equals(s)) ? "" : s;
    }

    private static void parseMat(Trait t, String tt, String st) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "mat"), ';');
        t.matName = d.nextToken("");
        t.matDesc = d.nextToken("");
        t.matContents.clear();
        parseMatState(t, st);
    }

    public static void parseMatState(Trait t, String tok) {
        t.matContents.clear();
        Seq.Decoder d = new Seq.Decoder(tok == null ? "" : tok, ';');
        int n = d.nextInt(0);
        for (int i = 0; i < n && d.hasMoreTokens(); i++) {
            String id = d.nextToken("");
            if (!id.isEmpty()) t.matContents.add(id);
        }
    }

    private static void parseMatCargo(Trait t, String tt, String st) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "matPiece"), ';');
        t.mcDesc = d.nextToken("");
        t.mcMaintainFacing = parseBoolTok(d.nextToken("true"), true);
        t.mcDetectX = d.nextInt(0);
        t.mcDetectY = d.nextInt(0);
        t.mcFindKeyId = parseKeyId(d.nextToken(""));
        t.mcDetachKeyId = parseKeyId(d.nextToken(""));
        t.mcMatId = "";
        parseMatCargoState(t, st);
    }

    public static void parseMatCargoState(Trait t, String tok) {
        String s = tok == null ? "" : tok.trim();
        t.mcMatId = (s.isEmpty() || "noMat".equals(s)) ? "" : s;
    }

    private static void parseAttachment(Trait t, String tt, String st) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "attach"), ';');
        t.attachName = d.nextToken("");
        t.attachDesc = d.nextToken("");
        t.attachCommandName = d.nextToken("");
        t.attachKeyId = parseKeyId(d.nextToken(""));
        t.clearAllCommandName = d.nextToken("");
        t.clearAllKeyId = parseKeyId(d.nextToken(""));
        t.attachFilter = d.nextToken("");
        t.attachRestrictRange = parseBoolTok(d.nextToken("false"), false);
        t.attachRange = d.nextInt(1);
        t.attachFixedRange = parseBoolTok(d.nextToken("true"), true);
        t.attachRangeProperty = d.nextToken("");
        t.attachDeckExpr = d.nextToken("-1");
        t.attachTarget = d.nextToken("");
        parseGlobalTarget(t, t.attachTarget);
        t.clearMatchingCommandName = d.nextToken("");
        t.clearMatchingKeyId = parseKeyId(d.nextToken(""));
        t.clearMatchingFilter = d.nextToken("");
        t.onAttach = d.nextToken("nothing");
        t.onDetach = d.nextToken("nothing");
        t.beforeAttach = d.nextToken("clear");
        t.allowSelfAttach = parseBoolTok(d.nextToken("false"), false);
        t.autoAttach = parseBoolTok(d.nextToken("true"), true);
        t.attachContents.clear();
        parseAttachmentState(t, st);
    }

    public static void parseAttachmentState(Trait t, String tok) {
        t.attachContents.clear();
        Seq.Decoder d = new Seq.Decoder(tok == null ? "" : tok, ';');
        int n = d.nextInt(0);
        for (int i = 0; i < n && d.hasMoreTokens(); i++) {
            String id = d.nextToken("");
            if (!id.isEmpty()) t.attachContents.add(id);
        }
    }

    /** Decode GlobalCommandTarget (Counter GKC fast-match fields, '|' encoded). */
    private static void parseGlobalTarget(Trait t, String code) {
        t.gktFastLocation = false;
        t.gktFastProperty = false;
        t.gktType = "MAP";
        t.gktMap = ""; t.gktBoard = ""; t.gktZone = ""; t.gktLocation = "";
        t.gktDeck = ""; t.gktX = "0"; t.gktY = "0";
        t.gktProperty = ""; t.gktValue = ""; t.gktCompare = "EQUALS";
        t.gktAttachment = ""; t.gktAttachmentId = "";
        if (code == null || code.isEmpty()) return;
        try {
            Seq.Decoder d = new Seq.Decoder(code, '|');
            d.nextToken(""); // gkcType
            t.gktFastLocation = d.nextBoolean(false);
            t.gktType = attr(d.nextToken("MAP"), "MAP");
            t.gktMap = d.nextToken("");
            t.gktBoard = d.nextToken("");
            t.gktZone = d.nextToken("");
            t.gktLocation = d.nextToken("");
            t.gktX = d.nextToken("0");
            t.gktY = d.nextToken("0");
            t.gktDeck = d.nextToken("");
            t.gktFastProperty = d.nextBoolean(false);
            t.gktProperty = d.nextToken("");
            t.gktValue = d.nextToken("");
            t.gktCompare = attr(d.nextToken("EQUALS"), "EQUALS");
            t.gktAttachment = d.nextToken("");
            t.gktAttachmentId = d.nextToken("");
        } catch (Throwable ignored) {
        }
    }

    private static String attr(String v, String def) {
        return v == null || v.isEmpty() ? def : v;
    }

    private static void parseNonRectangular(Trait t, String tt) {
        if (tt.startsWith("nonRect;")) {
            t.nrScale = 1.0;
            t.nrShapeSpec = tt.substring("nonRect;".length());
        } else {
            Seq.Decoder d = new Seq.Decoder(restOf(tt, "nonRect2"), ';');
            t.nrScale = parseDoubleTok(d.nextToken("1.0"), 1.0);
            t.nrShapeSpec = d.hasMoreTokens() ? d.nextToken("") : "";
        }
    }

    private static void parseTableInfo(Trait t, String tt, String st) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "table"), ';');
        t.tableRows = d.nextInt(2);
        t.tableCols = d.nextInt(2);
        t.tableCommand = d.nextToken("");
        t.tableKeyId = parseKeyId(d.nextToken(""));
        t.tableDesc = d.nextToken("");
        t.tableState = st == null ? "" : st;
    }

    private static void parsePropertySheet(Trait t, String tt, String st) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "propertysheet"), ';');
        t.psDefinition = d.nextToken("");
        t.psMenuName = d.nextToken("");
        String launchPlain = d.nextToken("");
        t.psCommitStyle = d.nextInt(2);
        t.psBgRed = d.nextToken("");
        t.psBgGreen = d.nextToken("");
        t.psBgBlue = d.nextToken("");
        String launchKey = d.nextToken("");
        t.psDescription = d.nextToken("");
        if (!launchKey.isEmpty()) {
            t.psLaunchKeyId = parseKeyId(launchKey);
        } else if (!launchPlain.isEmpty()) {
            // Legacy PropertySheet used a single character default (usually 'P') + Ctrl.
            t.psLaunchKeyId = "C:" + (int) launchPlain.charAt(0) + ":128";
        } else {
            t.psLaunchKeyId = "";
        }
        t.psState = st == null ? "" : st;
    }

    private static void parseBorderOutline(Trait t, String tt) {
        Seq.Decoder d = new Seq.Decoder(tt, ';');
        d.nextToken(); // ID
        t.borderProp = d.nextToken("");
        t.borderDesc = d.nextToken("");
        t.borderThickness = d.nextInt(2);
        t.borderColor = parseColorTok(d.nextToken("255,0,0"), 0xFFFF0000);
        t.borderProp2 = d.nextToken("");
        t.borderCompare = d.nextToken("AND");
    }

    private static void parseRestricted(Trait t, String tt, String st) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "restrict"), ';');
        String sides = d.nextToken("");
        t.restrictedSides = sides.isEmpty() ? new String[0]
            : Seq.split(sides, ',').toArray(new String[0]);
        t.restrictByPlayer = parseBoolTok(d.nextToken("false"), false);
        t.restrictMovement = parseBoolTok(d.nextToken("true"), true);
        t.restrictedDesc = d.nextToken("");
        t.restrictedOwner = st == null ? "" : st.trim();
    }

    private static void parseRestrictCommands(Trait t, String tt) {
        Seq.Decoder d = new Seq.Decoder(tt, ';');
        d.nextToken(); // ID
        t.restrictCmdName = d.nextToken("");
        t.restrictAction = d.nextToken("Hide");
        t.restrictExpr = d.nextToken("");
        String keys = d.nextToken("");
        if (keys.indexOf(',') > 0) {
            List<String> raw;
            if (keys.indexOf('\\') < 0 && keys.indexOf(',') == keys.lastIndexOf(',')) {
                // Single unescaped "code,mods[,name]" key token.
                raw = new ArrayList<>();
                raw.add(keys);
            } else {
                raw = Seq.split(keys, ',');
            }
            List<String> out = new ArrayList<>();
            for (String k : raw) {
                String id = parseKeyId(k);
                if (!id.isEmpty()) out.add(id);
            }
            t.restrictWatchKeys = out.toArray(new String[0]);
        } else {
            List<String> out = new ArrayList<>();
            for (int i = 0; i < keys.length(); i++) {
                char ch = keys.charAt(i);
                if (ch != 0 && ch != ' ') {
                    out.add("C:" + (int) ch + ":128");
                }
            }
            t.restrictWatchKeys = out.toArray(new String[0]);
        }
    }

    private static void parseActionButton(Trait t, String tt) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "button"), ';');
        t.abKeyId = parseKeyId(d.nextToken(""));
        t.abX = parseIntTok(d.nextToken("0"), 0);
        t.abY = parseIntTok(d.nextToken("0"), 0);
        t.abW = parseIntTok(d.nextToken("0"), 0);
        t.abH = parseIntTok(d.nextToken("0"), 0);
        t.abDesc = d.nextToken("");
        t.abLaunchPopupMenu = parseBoolTok(d.nextToken("false"), false);
        t.abUseWholeShape = parseBoolTok(d.nextToken("false"), false);
        t.abVersion = parseIntTok(d.nextToken("0"), 0);
        if (t.abVersion >= 1) {
            int n = parseIntTok(d.nextToken("0"), 0);
            List<Integer> pts = new ArrayList<>();
            for (int i = 0; i < n && d.hasMoreTokens(); i++) {
                int x = parseIntTok(d.nextToken("0"), 0);
                int y = d.hasMoreTokens() ? parseIntTok(d.nextToken("0"), 0) : 0;
                pts.add(x);
                pts.add(y);
            }
            t.abPolygon = new int[pts.size()];
            for (int i = 0; i < pts.size(); i++) t.abPolygon[i] = pts.get(i);
        } else {
            t.abPolygon = new int[0];
            if (t.abW <= 0 || t.abH <= 0) t.abUseWholeShape = true;
        }
    }

    private static void parseMultiLocation(Trait t, String tt) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "locCommand"), ';');
        t.mlDesc = d.nextToken("");
        t.mlLocType = d.nextToken("locRegions");
        t.mlFilter = d.nextToken("");
        t.mlMenuText = d.nextToken("$LocationOfCommand$");
        t.mlKeyId = parseKeyId(d.nextToken(""));
        t.mlCurMapOnly = parseBoolTok(d.nextToken("true"), true);
        t.mlSortFormat = d.nextToken("");
        t.mlAscending = parseBoolTok(d.nextToken("true"), true);
        t.mlNumeric = parseBoolTok(d.nextToken("false"), false);
        t.mlSubMenu = d.nextToken("");
    }

    private static void parseBasicName(Trait t, String tt) {
        t.basicNameText = restOf(tt, "basicName");
    }

    private static void parseDeselect(Trait t, String tt) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "deselect"), ';');
        t.deselectCommandName = d.nextToken("");
        t.deselectKeyId = parseKeyId(d.nextToken(""));
        t.deselectDesc = d.nextToken("");
        t.deselectUnstack = parseBoolTok(d.nextToken("false"), false);
        String dt = d.nextToken("D");
        t.deselectType = dt == null || dt.isEmpty() ? "D" : dt.substring(0, 1);
    }

    private static void parseSetPieceProperty(Trait t, String tt) {
        parseDynamicProperty(t, tt, "");
        t.dynValue = "";
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "setpieceprop"), ';');
        d.nextToken(""); // key
        d.nextToken(""); // constraints
        d.nextToken(""); // commands
        d.nextToken(""); // description
        d.nextToken(""); // target
        t.sppFilter = d.nextToken("");
        t.sppRestrictRange = parseBoolTok(d.nextToken(""), false);
        t.sppRange = parseIntTok(d.nextToken("1"), 1);
        t.sppFixedRange = parseBoolTok(d.nextToken("true"), true);
        t.sppRangeProperty = d.nextToken("");
        d.nextToken("-1"); // deckExpr
        t.sppOverrideConstraints = parseBoolTok(d.nextToken(""), false);
    }

    private static void parseCalcProp(Trait t, String tt) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "calcProp"), ';');
        t.calcName = d.nextToken("");
        t.calcExpr = d.nextToken("");
        t.calcDesc = d.nextToken("");
    }

    private static void parseGlobalKeyTrait(Trait t, String tt) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "globalkey"), ';');
        t.gkCommandName = d.nextToken("");
        t.gkKeyId = parseKeyId(d.nextToken(""));
        t.gkGlobalKeyId = parseKeyId(d.nextToken(""));
        t.gkFilter = d.nextToken("");
        t.gkRestrictRange = parseBoolTok(d.nextToken("false"), false);
        t.gkRange = parseIntTok(d.nextToken("1"), 1);
        t.gkReportSingle = parseBoolTok(d.nextToken("true"), true);
        t.gkFixedRange = parseBoolTok(d.nextToken("true"), true);
        t.gkRangeProperty = d.nextToken("");
        t.gkDescription = d.nextToken("");
        t.gkDeckExpr = d.nextToken("-1");
        t.gkTarget = d.nextToken("");
        t.gkSuppressSounds = parseBoolTok(d.nextToken("false"), false);
        t.gkParameters = d.nextToken("");
    }

    private static void parseTranslate(Trait t, String tt) {
        Seq.Decoder d = new Seq.Decoder(restOf(tt, "translate"), ';');
        t.transCommandName = d.nextToken("");
        t.transKeyId = parseKeyId(d.nextToken(""));
        t.transXDist = d.nextToken("0");
        t.transYDist = d.nextToken("60");
        t.transMoveStack = parseBoolTok(d.nextToken("false"), false);
        t.transXIndex = d.nextToken("0");
        t.transYIndex = d.nextToken("0");
        t.transXOffset = d.nextToken("0");
        t.transYOffset = d.nextToken("0");
        t.transDesc = d.nextToken("");
    }

    /**
     * Apply a VASSAL state string (from a saved game ChangePiece or initial AddPiece)
     * onto an already-decoded expanded trait chain.
     */
    public static void applyStateTokens(List<Trait> traits, String state) {
        String rem = state == null ? "" : state;
        for (Trait t : traits) {
            Seq.Decoder d = new Seq.Decoder(rem, '	');
            String tok = d.hasMoreTokens() ? d.nextToken() : "";
            rem = d.hasMoreTokens() ? d.nextToken() : "";
            t.stateToken = tok;
            applyTraitState(t, tok);
        }
    }

    /** Apply one trait's raw state token to an already-decoded Trait. */
    public static void applyTraitState(Trait t, String tok) {
        if (t == null) return;
        t.stateToken = tok == null ? "" : tok;
        if ("emb2".equals(t.kind) || "emb1".equals(t.kind)) {
            Seq.Decoder sd = new Seq.Decoder(tok == null ? "" : tok, ';');
            int v = sd.nextInt(t.value);
            int n = t.layerImages.length;
            if (n > 0) {
                v = Math.min(Math.max(-n, v), n);
            }
            t.value = v;
        } else if ("markmoved".equals(t.kind)) {
            t.hasMoved = "true".equals(tok);
        } else if ("mark".equals(t.kind)) {
            List<String> vals = Seq.split(tok, ',');
            for (int i = 0; i < t.markerValues.length; i++) {
                t.markerValues[i] = i < vals.size() ? vals.get(i) : "";
            }
        } else if ("piece".equals(t.kind)) {
            Seq.Decoder sd = new Seq.Decoder(tok == null ? "" : tok, ';');
            t.mapName = sd.nextToken("null");
            t.basicX = sd.nextInt(0);
            t.basicY = sd.nextInt(0);
            t.gpId = sd.nextToken("0");
        } else if ("footprint".equals(t.kind)) {
            parseFootprintState(t, tok);
        } else if ("label".equals(t.kind)) {
            t.labelText = tok == null ? "" : tok.trim();
        } else if ("AreaOfEffect".equals(t.kind)) {
            parseAreaState(t, tok);
        } else if ("PROP".equals(t.kind)) {
            t.dynValue = tok == null ? "" : tok;
        } else if ("report".equals(t.kind)) {
            try {
                t.reportCycleIndex = Integer.parseInt(tok == null ? "" : tok.trim());
            } catch (NumberFormatException ignored) {
                t.reportCycleIndex = -1;
            }
        } else if ("rotate".equals(t.kind)) {
            parseRotatorState(t, tok);
        } else if ("obs".equals(t.kind)) {
            parseObscurableState(t, tok);
        } else if ("hide".equals(t.kind)) {
            parseHideableState(t, tok);
        } else if ("mat".equals(t.kind)) {
            parseMatState(t, tok);
        } else if ("matPiece".equals(t.kind)) {
            parseMatCargoState(t, tok);
        } else if ("attach".equals(t.kind)) {
            parseAttachmentState(t, tok);
        } else if ("table".equals(t.kind)) {
            t.tableState = tok == null ? "" : tok;
        } else if ("propertysheet".equals(t.kind)) {
            t.psState = tok == null ? "" : tok;
        } else if ("restrict".equals(t.kind)) {
            t.restrictedOwner = tok == null ? "" : tok.trim();
        } else if ("TerrainMapAreaOfEffect".equals(t.kind)) {
            t.terrainActive = tok != null && "true".equalsIgnoreCase(tok.trim());
        } else if ("ab".equals(t.kind) || "hc".equals(t.kind) || "sp".equals(t.kind) || "rp".equals(t.kind)) {
            try {
                String s = tok == null ? "" : tok.trim();
                t.ocsSide = s.isEmpty() ? -1 : Integer.parseInt(s);
            } catch (Exception ignored) {
                t.ocsSide = -1;
            }
        } else if (t.rsrGlobal || t.rsrTrait) {
            String[] parts = (tok == null ? "" : tok).split(";", -1);
            int n = t.rsrGlobal ? 31 : 27;
            String[] arr = new String[n];
            for (int i = 0; i < n; i++) arr[i] = i < parts.length ? parts[i] : "";
            t.rsrState = arr;
        }
    }
}
