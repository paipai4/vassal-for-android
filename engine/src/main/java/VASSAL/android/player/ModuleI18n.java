package VASSAL.android.player;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Native implementation of VASSAL's module translation system
 * (VASSAL.i18n.Language + VASSAL.i18n.Translation + Module[_lang[_COUNTRY]].properties).
 *
 * VASSAL stores translation keys as the full component i18n prefix followed by the
 * XML attribute name, e.g. "Map.Main Map.buttonName" or
 * "Map.Main Map..DrawPile.Soviet Draw Pile.shuffleCommand". Game piece strings use
 * the global "Piece." prefix (e.g. "Piece.Play Card"). Components are separated by
 * dots, and because every component prefix itself ends in a dot, nested prefixes
 * contain ".." just like desktop VASSAL.
 */
public class ModuleI18n {
    public static final String PIECE_PREFIX = "Piece.";

    private static final Set<String> NON_ATTRIBUTE_TEXT = new HashSet<>(Arrays.asList(
        // Identity / reference / structural attributes. These are never replaced in
        // the XML tree; display names are resolved separately via localizedName().
        "name", "mapName", "fileName", "file", "pdfFile", "owningBoard", "entryName",
        "chartName", "image", "icon", "showingIcon", "disabledIcon", "persistentIconName",
        "gpid", "target", "menuItems", "hotkey", "buttonHotkey", "moveKey", "showKey",
        "hideKey", "filter", "property", "propertyName", "propertyGate", "expression",
        "restrictExpression", "sendTo", "deckId", "owner", "sides", "side", "useBoards",
        "boardName", "zoneName", "regionName", "class", "className", "module",
        "moduleVersion", "vassalVersion", "version", "extensionId", "nextPieceSlotId",
        "anyModule", "universal", "key", "keys", "initialKey", "globalHotkey",
        "buttonKeyStroke", "ref", "reference", "path", "mapList", "gridLocation",
        "propertyFilter", "targetDeck", "deckExpression", "matchExpression",
        "limitExpression", "stopExpression", "returnDeckId", "reshuffleTarget",
        "deckName", "deckOwners",
        "countExpressions", "globalCommands", "selectDisplayProperty",
        "selectSortProperty", "owners", "parameters", "soundClip", "iconName",
        "bgColor", "borderColor", "color", "outlineColor", "threadColor", "rangeFg",
        "rangeBg", "hotkeyOnEmpty", "emptyHotkey", "shuffleKey", "reverseKey",
        "faceUpKey", "faceDownKey", "faceFlipKey", "saveKey", "loadKey", "reshuffleKey",
        "deckRestrictAccess", "restrictOption", "restrictAccess", "deckOwners",
        "layerList", "propertyChanger", "propChanger", "targetType"
    ));

    public static class Decl {
        public String language = "";
        public String country = "";
        public boolean isDefault;
        public String raw = "";
    }

    private final Map<String, String> strings = new LinkedHashMap<>();
    private final List<String> loadedBundles = new ArrayList<>();
    private Locale activeLocale = Locale.ROOT;
    private String activeLocaleTag = "";
    private boolean active;

    public ModuleI18n() {
    }

    public static ModuleI18n empty() {
        return new ModuleI18n();
    }

    public boolean isActive() {
        return active;
    }

    public String localeTag() {
        return activeLocaleTag;
    }

    public List<String> loadedBundles() {
        return Collections.unmodifiableList(loadedBundles);
    }

    public Map<String, String> strings() {
        return Collections.unmodifiableMap(strings);
    }

    public String get(String key, String fallback) {
        if (key == null || key.isEmpty() || strings.isEmpty()) return fallback;
        String v = strings.get(key);
        return v == null || v.isEmpty() ? fallback : v;
    }

    public String piece(String value) {
        if (value == null || value.isEmpty() || strings.isEmpty()) return value;
        String v = strings.get(PIECE_PREFIX + value);
        return v == null || v.isEmpty() ? value : v;
    }

    /** Build from the module DOM tree and all applicable extension archives. */
    public static ModuleI18n build(ZipFile baseZip, List<ZipFile> extensionZips,
                                   Element baseRoot, List<Element> extensionRoots) {
        ModuleI18n out = new ModuleI18n();
        try {
            List<Decl> decls = new ArrayList<>();
            collectDecls(baseRoot, decls);
            if (extensionRoots != null) {
                for (Element er : extensionRoots) collectDecls(er, decls);
            }
            if (decls.isEmpty()) return out;

            Locale system = Locale.getDefault();
            Locale target = selectLocale(decls, system);
            if (target == null) return out;
            out.activeLocale = target;
            out.activeLocaleTag = target.getLanguage()
                + (target.getCountry() == null || target.getCountry().isEmpty() ? "" : "_" + target.getCountry());

            // VASSAL merges: default bundle -> language bundle -> country bundle.
            // Later loaded properties override earlier ones (extension after base).
            List<String> files = new ArrayList<>();
            if (hasDecl(decls, "", "")) files.add("Module.properties");
            String lang = target.getLanguage();
            String country = target.getCountry() == null ? "" : target.getCountry();
            if (hasDecl(decls, lang, "")) files.add("Module_" + lang + ".properties");
            if (!country.isEmpty() && hasDecl(decls, lang, country)) {
                files.add("Module_" + lang + "_" + country + ".properties");
            }

            List<ZipFile> zips = new ArrayList<>();
            if (baseZip != null) zips.add(baseZip);
            if (extensionZips != null) {
                for (ZipFile z : extensionZips) if (z != null) zips.add(z);
            }
            for (String fn : files) {
                boolean any = false;
                for (ZipFile z : zips) {
                    ZipEntry ze = findEntry(z, fn);
                    if (ze == null) continue;
                    try (InputStream in = z.getInputStream(ze)) {
                        Properties p = loadProperties(in);
                        for (String key : p.stringPropertyNames()) {
                            String val = p.getProperty(key);
                            if (val != null && !val.isEmpty()) out.strings.put(key, val);
                        }
                        any = true;
                    } catch (Throwable ignored) {
                    }
                }
                if (any) out.loadedBundles.add(fn);
            }
            out.active = !out.strings.isEmpty();
        } catch (Throwable ignored) {
            return new ModuleI18n();
        }
        return out;
    }

    private static void collectDecls(Element e, List<Decl> out) {
        if (e == null) return;
        if ("Translation".equals(localName(e))) {
            String raw = e.getAttribute("locale");
            // Also accept nested <locale> text or lang attributes from hand-built bundles.
            if (raw == null || raw.isEmpty()) raw = e.getAttribute("lang");
            Decl d = parseLocale(raw);
            out.add(d);
            return;
        }
        for (Element c : children(e)) collectDecls(c, out);
    }

    private static Decl parseLocale(String raw) {
        Decl d = new Decl();
        d.raw = raw == null ? "" : raw.trim();
        String s = d.raw;
        if (s.isEmpty() || ",".equals(s)) {
            d.isDefault = true;
            return d;
        }
        String l = s;
        String c = "";
        int comma = s.indexOf(',');
        if (comma >= 0) {
            l = s.substring(0, comma).trim();
            c = s.substring(comma + 1).trim();
        } else {
            // Tolerate "zh_CN" / "zh-CN" locale strings.
            int sep = s.indexOf('_') >= 0 ? s.indexOf('_') : s.indexOf('-');
            if (sep > 0) {
                l = s.substring(0, sep).trim();
                c = s.substring(sep + 1).trim();
            }
        }
        d.language = l.toLowerCase(Locale.ROOT);
        d.country = c.toUpperCase(Locale.ROOT);
        d.isDefault = d.language.isEmpty();
        return d;
    }

    private static boolean matches(Decl d, String lang, String country) {
        if (d.isDefault) return false;
        if (!d.language.equals(lang)) return false;
        return d.country.isEmpty() || d.country.equals(country);
    }

    private static boolean hasDecl(List<Decl> decls, String lang, String country) {
        for (Decl d : decls) {
            if (d.isDefault) {
                if (lang.isEmpty() && country.isEmpty()) return true;
            } else if (d.language.equals(lang) && d.country.equals(country)) {
                return true;
            }
        }
        return false;
    }

    private static Locale selectLocale(List<Decl> decls, Locale system) {
        String sysLang = system.getLanguage() == null ? "" : system.getLanguage().toLowerCase(Locale.ROOT);
        String sysCountry = system.getCountry() == null ? "" : system.getCountry().toUpperCase(Locale.ROOT);

        // 1) Exact match for the device locale (language-only or language+country).
        for (Decl d : decls) {
            if (!d.isDefault && matches(d, sysLang, sysCountry)) {
                return new Locale(sysLang, d.country);
            }
        }
        // 2) If the system is already Chinese, accept any Chinese translation.
        if ("zh".equals(sysLang)) {
            String country = pickChineseCountry(decls, sysCountry);
            if (country != null) return new Locale("zh", country);
        }
        // 3) The Android UI is Simplified Chinese. When the device locale has no
        // matching module translation, fall back to an available Chinese one.
        if (!"zh".equals(sysLang) && hasChineseDecl(decls)) {
            String country = pickChineseCountry(decls, "CN");
            return new Locale("zh", country == null ? "" : country);
        }
        // 4) Default Module.properties only.
        for (Decl d : decls) if (d.isDefault) return Locale.ROOT;
        return null;
    }

    private static boolean hasChineseDecl(List<Decl> decls) {
        for (Decl d : decls) if (!d.isDefault && "zh".equals(d.language)) return true;
        return false;
    }

    private static String pickChineseCountry(List<Decl> decls, String preferred) {
        String first = null;
        boolean hasLangOnly = false;
        for (Decl d : decls) {
            if (d.isDefault || !"zh".equals(d.language)) continue;
            if (d.country.isEmpty()) hasLangOnly = true;
            else {
                if (preferred != null && d.country.equalsIgnoreCase(preferred)) return d.country;
                if (first == null) first = d.country;
            }
        }
        if (first != null) return first;
        return hasLangOnly ? "" : null;
    }

    private static Properties loadProperties(InputStream in) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        byte[] data = bos.toByteArray();
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(data)).toString();
        } catch (CharacterCodingException e) {
            text = new String(data, StandardCharsets.ISO_8859_1);
        }
        if (text.startsWith("\uFEFF")) text = text.substring(1);
        Properties p = new Properties();
        p.load(new StringReader(text));
        return p;
    }

    private static ZipEntry findEntry(ZipFile z, String name) {
        ZipEntry e = z.getEntry(name);
        if (e != null) return e;
        java.util.Enumeration<? extends ZipEntry> en = z.entries();
        while (en.hasMoreElements()) {
            ZipEntry c = en.nextElement();
            if (c.getName().equalsIgnoreCase(name)) return c;
        }
        return null;
    }

    /** Localized XML attribute lookup for a specific DOM element. */
    public String localizedAttr(Element e, String attr, String fallback) {
        if (e == null || attr == null) return fallback;
        return get(prefixOf(e) + attr, fallback);
    }

    /** Localized component name (VASSAL's localizedConfigureName). */
    public String localizedConfigureName(Element e, String nameAttr, String fallback) {
        if (e == null) return fallback;
        return get(prefixOf(e) + (nameAttr == null ? "name" : nameAttr), fallback);
    }

    /**
     * Localized label for palette/window widgets whose display text can live in
     * entryName, chartName, title or name.
     */
    public String localizedWidgetLabel(Element e, String fallback) {
        if (e == null) return fallback;
        String p = prefixOf(e);
        String[] attrs = {"entryName", "chartName", "name", "title"};
        for (String a : attrs) {
            String v = get(p + a, null);
            if (v != null) return v;
        }
        return fallback;
    }

    /**
     * Apply translated, display-only XML attributes throughout a component subtree
     * before it is parsed by the native engine. Identity attributes such as name,
     * mapName, entryName and chartName are intentionally left untouched.
     */
    public void localizeSubtree(Element root) {
        if (root == null || strings.isEmpty()) return;
        String tag = localName(root);
        if ("Language".equals(tag) || "Translation".equals(tag)) return;
        localizeElement(root);
        for (Element c : children(root)) localizeSubtree(c);
    }

    private void localizeElement(Element e) {
        String tag = localName(e);
        String p = prefixOf(e);
        boolean rootLevel = p.isEmpty() && ("GameModule".equals(tag) || "BasicModule".equals(tag)
            || "GlobalProperties".equals(tag) || "GlobalTranslatableMessages".equals(tag));
        // VASSAL looks up component attributes under the full component prefix.
        if (!p.isEmpty() || rootLevel) {
            NamedNodeMap attrs = e.getAttributes();
            if (attrs != null) {
                for (int i = 0; i < attrs.getLength(); i++) {
                    Node a = attrs.item(i);
                    String an = a.getNodeName();
                    if (an == null || an.startsWith("xmlns") || NON_ATTRIBUTE_TEXT.contains(an)) continue;
                    String tr = get(p + an, null);
                    if (tr != null) e.setAttribute(an, tr);
                }
            }
        }
    }

    /**
     * Compute the full VASSAL i18n prefix of a component, e.g.
     * "Map.Main Map." or "Map.Main Map..DrawPile.Soviet Draw Pile.".
     */
    public static String prefixOf(Element e) {
        if (e == null) return "";
        List<Element> chain = new ArrayList<>();
        for (Element cur = e; cur != null; cur = parentElement(cur)) chain.add(cur);
        Collections.reverse(chain);
        String full = "";
        for (Element cur : chain) {
            String own = ownPrefix(cur);
            if (own.isEmpty()) continue;
            if (!full.isEmpty()) full += ".";
            full += own;
        }
        return full;
    }

    private static String ownPrefix(Element e) {
        String tag = localName(e);
        if ("Language".equals(tag) || "Translation".equals(tag)
            || "ExtensionElement".equals(tag) || "ModuleExtension".equals(tag)) {
            return "";
        }
        // GameModule, GlobalProperties, GlobalTranslatableMessages and
        // VassalTranslation override getI18nPrefix() with an empty prefix.
        if ("GameModule".equals(tag) || "BasicModule".equals(tag)
            || "GlobalProperties".equals(tag) || "GlobalTranslatableMessages".equals(tag)
            || "VassalTranslation".equals(tag)) {
            return "";
        }
        String cls = simpleClass(tag);
        String name = configureNameForI18n(e, tag);
        StringBuilder sb = new StringBuilder(cls);
        if (name != null && !name.isEmpty()) sb.append('.').append(name);
        sb.append('.');
        return sb.toString();
    }

    private static String simpleClass(String tag) {
        int i = tag.lastIndexOf('.');
        return i >= 0 ? tag.substring(i + 1) : tag;
    }

    private static String configureNameForI18n(Element e, String tag) {
        if (tag.endsWith("Preference")) return "";
        if ("Map".equals(tag) || "PrivateMap".equals(tag) || "PlayerHand".equals(tag)
            || "WidgetMap".equals(tag) || "MapOverride".equals(tag)) {
            String v = e.getAttribute("mapName");
            if (v == null || v.isEmpty()) v = e.getAttribute("name");
            return v == null ? "" : v;
        }
        if ("TabWidget".equals(tag) || "ListWidget".equals(tag) || "BoxWidget".equals(tag)
            || "PanelWidget".equals(tag) || "MapWidget".equals(tag) || "Chart".equals(tag)) {
            String v = e.getAttribute("entryName");
            if (v == null || v.isEmpty()) v = e.getAttribute("chartName");
            if (v == null || v.isEmpty()) v = e.getAttribute("name");
            return v == null ? "" : v;
        }
        if ("AboutScreen".equals(tag) || "HelpFile".equals(tag)
            || "BrowserPDFFile".equals(tag) || "BrowserHelpFile".equals(tag)) {
            String v = e.getAttribute("name");
            if (v == null || v.isEmpty()) v = e.getAttribute("title");
            return v == null ? "" : v;
        }
        if (e.hasAttribute("name")) {
            String v = e.getAttribute("name");
            if (v != null) return v;
        }
        if (e.hasAttribute("entryName")) {
            String v = e.getAttribute("entryName");
            if (v != null && !v.isEmpty()) return v;
        }
        if (e.hasAttribute("mapName")) {
            String v = e.getAttribute("mapName");
            if (v != null && !v.isEmpty()) return v;
        }
        return "";
    }

    public static String localName(Element e) {
        String n = e.getTagName();
        int i = n.lastIndexOf('.');
        return i >= 0 ? n.substring(i + 1) : n;
    }

    public static Element parentElement(Element e) {
        if (e == null) return null;
        Node p = e.getParentNode();
        return p instanceof Element ? (Element) p : null;
    }

    public static List<Element> children(Element e) {
        List<Element> out = new ArrayList<>();
        if (e == null) return out;
        NodeList nl = e.getChildNodes();
        for (int i = 0; i < nl.getLength(); i++) {
            Node n = nl.item(i);
            if (n instanceof Element) out.add((Element) n);
        }
        return out;
    }
}
