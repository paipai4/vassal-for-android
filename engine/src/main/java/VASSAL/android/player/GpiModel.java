package VASSAL.android.player;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.Html;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.w3c.dom.Element;

/**
 * Runtime renderer for VASSAL GamePieceImageDefinitions
 * (GamePieceLayout / GamePieceImage / Item / ItemInstance).
 *
 * Modules normally ship a pre-rendered PNG for every GamePieceImage, but the
 * definitions themselves are also stored in buildFile.xml. When a referenced
 * image is missing (or a module chooses not to embed generated PNGs) we render
 * the counter directly from the layout definition, honouring per-image colour,
 * text, symbol, shape and image overrides exactly like the desktop engine.
 */
public class GpiModel {
    public static class FontSpec {
        public String family = "Dialog";
        public int style;
        public int size = 12;
        public boolean outline;
    }

    public static class Item {
        public String type = "";
        public String name = "";
        public String location = "Center";
        public int xoffset;
        public int yoffset;
        public int rotation;
        public boolean antialias = true;

        // Image
        public String imageName = "";
        public boolean imageFixed = true;

        // Text / TextBox
        public String fontStyle = "Default";
        public boolean textFixed;
        public String text = "";
        public int width = 40;
        public int height = 30;
        public boolean html;

        // Symbol
        public double lineWidth = 1.0;

        // Box
        public String shape = "Rectangle";
        public int bevel = 5;

        public int getWidth() {
            if ("Image".equals(type)) return 0;
            return width;
        }

        public int getHeight() {
            if ("Image".equals(type)) return 0;
            return height;
        }
    }

    public static class ItemInstance {
        public String type = "";
        public String name = "";
        public String location = "Center";
        public int fg = 0xFF000000;
        public int bg = 0x00000000;
        public int outline = 0xFFFF0000;
        public int border = 0xFF000000;
        public int sizeColor = 0xFF000000;
        public boolean hasFg = true;
        public boolean hasBg;
        public boolean hasSizeColor = true;

        // image
        public String imageName = "";
        // text / textbox
        public String value = "";
        // symbol
        public String symbolSize = "Division";
        public String symbol1 = "Infantry";
        public String symbol2 = "None";
    }

    public static class Layout {
        public String name = "";
        public int width = 54;
        public int height = 54;
        public String border = "3D";
        public final List<Item> items = new ArrayList<>();
        public final List<Def> images = new ArrayList<>();
    }

    public static class Def {
        public String name = "";
        public int bg = 0xFFFFFFFF;
        public int border = 0xFF000000;
        public Layout layout;
        public final List<ItemInstance> instances = new ArrayList<>();
        public String version = "0";

        public ItemInstance instance(String name) {
            for (ItemInstance i : instances) {
                if (name != null && name.equals(i.name)) return i;
            }
            return null;
        }
    }

    private final Map<String, Integer> colors = new HashMap<>();
    private final Map<String, FontSpec> fonts = new HashMap<>();
    private final Map<String, Layout> layouts = new HashMap<>();
    private final Map<String, Def> defs = new HashMap<>();
    private final Map<String, String> defAliases = new HashMap<>();
    private ModuleImages images;
    private VmodModule module;

    public GpiModel() {
        colors.put("WHITE", 0xFFFFFFFF);
        colors.put("GRAY", 0xFF808080);
        colors.put("BLACK", 0xFF000000);
        colors.put("CLEAR", 0x00000000);
        colors.put("RED", 0xFFFF0000);
        colors.put("GREEN", 0xFF00FF00);
        colors.put("BLUE", 0xFF0000FF);
        colors.put("ORANGE", 0xFFFFC800);
        colors.put("PINK", 0xFFFFAFC8);
        colors.put("CYAN", 0xFF00FFFF);
        colors.put("MAGENTA", 0xFFFF00FF);
        colors.put("YELLOW", 0xFFFFFF00);
        colors.put("LIGHT GRAY", 0xFFC0C0C0);
        colors.put("DARK GRAY", 0xFF404040);
        FontSpec def = new FontSpec();
        fonts.put("Default", def);
    }

    public void setImages(ModuleImages im, VmodModule mod) {
        images = im;
        module = mod;
    }

    public boolean isEmpty() {
        return defs.isEmpty();
    }

    public boolean hasDef(String name) {
        if (name == null || name.isEmpty()) return false;
        if (defs.containsKey(name)) return true;
        String alias = defAliases.get(name);
        return alias != null && defs.containsKey(alias);
    }

    public Def findDef(String name) {
        if (name == null || name.isEmpty()) return null;
        Def d = defs.get(name);
        if (d != null) return d;
        String alias = defAliases.get(name);
        if (alias != null) return defs.get(alias);
        // VASSAL v1 images use "<name>.png"; in-module references often omit it.
        if (name.toLowerCase(Locale.ROOT).endsWith(".png")) {
            d = defs.get(name.substring(0, name.length() - 4));
            if (d != null) return d;
        } else {
            d = defs.get(name + ".png");
            if (d != null) return d;
        }
        return null;
    }

    public int[] size(String name) {
        Def d = findDef(name);
        if (d == null || d.layout == null) return null;
        return new int[]{Math.max(1, d.layout.width), Math.max(1, d.layout.height)};
    }

    public Bitmap render(String name) {
        Def d = findDef(name);
        if (d == null || d.layout == null) return null;
        return render(d);
    }

    // ------------------------------------------------------------------
    // Parsing
    // ------------------------------------------------------------------

    public void parseDefinitions(Element root) {
        parseDefinitionsRecursive(root, true);
    }

    private void parseDefinitionsRecursive(Element e, boolean top) {
        for (Element c : children(e)) {
            String tag = local(c);
            if ("ColorManager".equals(tag)) {
                parseColorManager(c);
            } else if ("FontManager".equals(tag)) {
                parseFontManager(c);
            } else if ("GamePieceLayoutsContainer".equals(tag)) {
                parseLayoutsContainer(c);
            } else if ("GamePieceLayout".equals(tag)) {
                parseLayout(c);
            } else {
                // Keep scanning inside unrelated containers / folders.
                parseDefinitionsRecursive(c, false);
            }
        }
    }

    private void parseColorManager(Element e) {
        for (Element c : children(e)) {
            if (!"ColorSwatch".equals(local(c))) continue;
            parseColorSwatch(c);
        }
    }

    private void parseColorSwatch(Element c) {
        String name = attr(c, "name");
        String color = attr(c, "color");
        if (!name.isEmpty()) {
            colors.put(name, parseColor(color, 0xFFFFFFFF));
        }
    }

    private void parseFontManager(Element e) {
        for (Element c : children(e)) {
            if (!"FontStyle".equals(local(c))) continue;
            parseFontStyleElement(c);
        }
    }

    private void parseFontStyleElement(Element c) {
        String name = attr(c, "name");
        if (name.isEmpty()) return;
        fonts.put(name, parseFontStyle(attr(c, "style"), new FontSpec()));
    }

    /**
     * Mount an extension component at its resolved ComponentPath target.
     * Returns true when the target lies in the GamePieceImage definitions
     * subtree and the child was consumed.
     */
    public boolean parseExtensionTarget(Element target, Element child) {
        String tt = local(target);
        String ct = local(child);
        boolean gpiTarget = "GamePieceImageDefinitions".equals(tt) || "ColorManager".equals(tt)
            || "FontManager".equals(tt) || "GamePieceLayoutsContainer".equals(tt)
            || "GamePieceLayout".equals(tt) || "GamePieceImage".equals(tt)
            || "ColorSwatch".equals(tt) || "FontStyle".equals(tt);
        if (!gpiTarget) return false;
        if ("GamePieceImageDefinitions".equals(tt)) {
            if ("ColorSwatch".equals(ct)) parseColorSwatch(child);
            else if ("FontStyle".equals(ct)) parseFontStyleElement(child);
            else if ("GamePieceLayout".equals(ct)) parseLayout(child);
            else if ("ColorManager".equals(ct)) parseColorManager(child);
            else if ("FontManager".equals(ct)) parseFontManager(child);
            else if ("GamePieceLayoutsContainer".equals(ct)) parseLayoutsContainer(child);
            else parseDefinitionsRecursive(child, false);
            return true;
        }
        if ("ColorManager".equals(tt)) {
            if ("ColorSwatch".equals(ct)) parseColorSwatch(child);
            return true;
        }
        if ("FontManager".equals(tt)) {
            if ("FontStyle".equals(ct)) parseFontStyleElement(child);
            return true;
        }
        if ("GamePieceLayoutsContainer".equals(tt) || "GamePieceLayout".equals(tt)) {
            if ("GamePieceLayout".equals(ct)) {
                parseLayout(child);
            } else if ("GamePieceLayoutsContainer".equals(ct)) {
                parseLayoutsContainer(child);
            } else if ("GamePieceImage".equals(ct)) {
                Layout layout = "GamePieceLayout".equals(tt)
                    ? layouts.get(configureName(target)) : null;
                if (layout == null) {
                    // Find the layout currently being extended by class match.
                    layout = layouts.get(attr(target, "name"));
                }
                if (layout != null) parseImage(child, layout);
            } else {
                parseDefinitionsRecursive(child, false);
            }
            return true;
        }
        return "GamePieceImage".equals(tt);
    }

    private static String configureName(Element e) {
        if (e.hasAttribute("name")) return e.getAttribute("name");
        return "";
    }

    private void parseLayoutsContainer(Element e) {
        for (Element c : children(e)) {
            String tag = local(c);
            if ("GamePieceLayout".equals(tag)) parseLayout(c);
            else parseLayoutsContainer(c);
        }
    }

    private void parseLayout(Element e) {
        Layout layout = new Layout();
        layout.name = attr(e, "name");
        layout.width = parseInt(attr(e, "width"), 54);
        layout.height = parseInt(attr(e, "height"), 54);
        layout.border = attrDef(e, "border", "3D");
        String itemList = attr(e, "layout");
        if (!itemList.isEmpty()) {
            Seq.Decoder sd = new Seq.Decoder(itemList, ',');
            while (sd.hasMoreTokens()) {
                Item it = decodeItem(sd.nextToken());
                if (it != null) layout.items.add(it);
            }
        }
        if (!layout.name.isEmpty()) layouts.put(layout.name, layout);
        for (Element c : children(e)) {
            if ("GamePieceImage".equals(local(c))) parseImage(c, layout);
        }
    }

    private void parseImage(Element e, Layout layout) {
        Def d = new Def();
        d.name = attr(e, "name");
        d.layout = layout;
        d.version = attrDef(e, "version", "0");
        d.bg = lookupColor(attrDef(e, "bgColor", "WHITE"), 0xFFFFFFFF);
        d.border = lookupColor(attrDef(e, "borderColor", "BLACK"), 0xFF000000);
        String props = attr(e, "props");
        if (!props.isEmpty()) {
            Seq.Decoder sd = new Seq.Decoder(props, ',');
            while (sd.hasMoreTokens()) {
                ItemInstance inst = decodeInstance(sd.nextToken());
                if (inst != null) d.instances.add(inst);
            }
        }
        if (!d.name.isEmpty()) defs.put(d.name, d);
    }

    private Item decodeItem(String s) {
        if (s == null || s.isEmpty()) return null;
        Seq.Decoder main = new Seq.Decoder(s, '|');
        String t1 = main.nextToken("");
        String t2 = main.nextToken("");
        Item it = new Item();
        Seq.Decoder a = new Seq.Decoder(t1, ';');
        a.nextToken("");
        if (t1.startsWith("Symbol")) {
            it.type = "Symbol";
            it.width = a.nextInt(54);
            it.height = a.nextInt(54);
            it.lineWidth = a.nextDouble(1.0);
        } else if (t1.startsWith("TextBox")) {
            it.type = "TextBox";
            Seq.Decoder b = new Seq.Decoder(t1, ',');
            String s1 = b.nextToken("");
            String s2 = b.nextToken("");
            Seq.Decoder tb = new Seq.Decoder(s1, ';');
            tb.nextToken("");
            it.width = tb.nextInt(30);
            it.height = tb.nextInt(40);
            it.html = tb.nextBoolean(false);
            decodeTextBase(it, s2);
        } else if (t1.startsWith("Text")) {
            it.type = "Text";
            decodeTextBase(it, t1);
        } else if (t1.startsWith("Image")) {
            it.type = "Image";
            it.imageName = a.nextToken("");
            it.imageFixed = !"Specified in individual images".equals(
                a.nextToken("Fixed for this layout"));
        } else if (t1.startsWith("Box")) {
            it.type = "Box";
            it.width = a.nextInt(30);
            it.height = a.nextInt(40);
            it.shape = a.nextToken("Rectangle");
            it.bevel = a.nextInt(5);
        } else {
            return null;
        }
        Seq.Decoder loc = new Seq.Decoder(t2, ';');
        it.name = loc.nextToken("");
        it.location = loc.nextToken("Center");
        if (it.location.isEmpty()) it.location = "Center";
        it.xoffset = loc.nextInt(0);
        it.yoffset = loc.nextInt(0);
        it.rotation = loc.nextInt(0);
        it.antialias = loc.nextBoolean(true);
        return it;
    }

    private void decodeTextBase(Item it, String s) {
        Seq.Decoder a = new Seq.Decoder(s, ';');
        a.nextToken("");
        it.fontStyle = a.nextToken("Default");
        if (it.fontStyle.isEmpty()) it.fontStyle = "Default";
        String src = a.nextToken("Specified in individual images");
        it.textFixed = "Fixed for this layout".equals(src);
        it.text = a.nextToken("");
        // change/lock command + keystroke fields (parsed for completeness)
        a.nextToken("");
        a.nextToken("");
        a.nextToken("");
        a.nextToken("");
    }

    private ItemInstance decodeInstance(String s) {
        if (s == null || s.isEmpty()) return null;
        Seq.Decoder sd = new Seq.Decoder(s, ';');
        String type = sd.nextToken("");
        ItemInstance ins = new ItemInstance();
        ins.type = type;
        ins.name = sd.nextToken("");
        ins.location = sd.nextToken("Center");
        if (type.startsWith("Text") && !type.startsWith("TextBox")) {
            ins.fg = lookupColor(sd.nextToken("BLACK"), 0xFF000000);
            ins.hasFg = true;
            String bgName = sd.nextToken("CLEAR");
            ins.bg = lookupColor(bgName, 0x00000000);
            ins.hasBg = ins.bg != 0;
            ins.value = sd.nextToken("");
            ins.outline = lookupColor(sd.nextToken("RED"), 0xFFFF0000);
        } else if (type.startsWith("TextBox")) {
            ins.fg = lookupColor(sd.nextToken("BLACK"), 0xFF000000);
            ins.hasFg = true;
            String bgName = sd.nextToken("LIGHT GRAY");
            ins.bg = lookupColor(bgName, 0x00000000);
            ins.hasBg = ins.bg != 0;
            ins.value = sd.nextToken("");
        } else if (type.startsWith("Symbol")) {
            ins.fg = lookupColor(sd.nextToken("BLACK"), 0xFF000000);
            ins.hasFg = true;
            String bgName = sd.nextToken("CLEAR");
            ins.bg = lookupColor(bgName, 0x00000000);
            ins.hasBg = ins.bg != 0;
            ins.symbolSize = sd.nextToken("Division");
            ins.symbol1 = sd.nextToken("Infantry");
            ins.symbol2 = sd.nextToken("None");
            ins.sizeColor = lookupColor(sd.nextToken("BLACK"), 0xFF000000);
            if (ins.symbolSize == null || ins.symbolSize.isEmpty()) ins.symbolSize = "Division";
            if (ins.symbol1 == null || ins.symbol1.isEmpty()) ins.symbol1 = "Infantry";
            if (ins.symbol2 == null || ins.symbol2.isEmpty()) ins.symbol2 = "None";
        } else if (type.startsWith("Box")) {
            ins.fg = lookupColor(sd.nextToken("CLEAR"), 0x00000000);
            ins.hasFg = ins.fg != 0;
            ins.border = lookupColor(sd.nextToken("BLACK"), 0xFF000000);
        } else if (type.startsWith("Image")) {
            ins.imageName = sd.nextToken("");
        }
        return ins;
    }

    private static FontSpec parseFontStyle(String s, FontSpec fs) {
        if (s == null || s.isEmpty()) return fs;
        Seq.Decoder d = new Seq.Decoder(s, ',');
        fs.family = d.nextToken("Dialog");
        fs.style = d.nextInt(0);
        fs.size = d.nextInt(12);
        fs.outline = d.nextBoolean(false);
        return fs;
    }

    private static int lookupColorName(Map<String, Integer> map, String name, int def) {
        if (name == null) return def;
        String n = name.trim();
        if (n.isEmpty()) return def;
        Integer v = map.get(n);
        if (v == null) v = map.get(n.toUpperCase(Locale.ROOT));
        if (v == null) {
            if ("CLEAR".equalsIgnoreCase(n)) return 0x00000000;
            return def;
        }
        return v;
    }

    private int lookupColor(String name, int def) {
        return lookupColorName(colors, name, def);
    }

    private static int parseColor(String s, int def) {
        if (s == null || s.trim().isEmpty()) return def;
        String v = s.trim();
        if (!v.contains(",")) {
            try {
                String hex = v.startsWith("#") ? v.substring(1) : v;
                if (hex.length() == 6) return 0xFF000000 | Integer.parseInt(hex, 16);
                if (hex.length() == 8) return (int) Long.parseLong(hex, 16);
            } catch (Exception ignored) {
            }
            return def;
        }
        String[] p = v.split(",");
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

    // ------------------------------------------------------------------
    // Rendering
    // ------------------------------------------------------------------

    public Bitmap render(Def def) {
        Layout layout = def.layout;
        int w = Math.max(1, layout.width);
        int h = Math.max(1, layout.height);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        drawBackground(c, layout, def);
        for (Item it : layout.items) {
            if (it != null) drawItem(c, layout, def, it);
        }
        return bmp;
    }

    private void drawBackground(Canvas c, Layout layout, Def def) {
        int bg = def.bg;
        int w = layout.width;
        int h = layout.height;
        String border = layout.border == null ? "3D" : layout.border;
        if ("3D".equals(border)) {
            if ((bg >>> 24) != 0) {
                Paint p = new Paint();
                p.setColor(bg);
                c.drawRect(0, 0, w, h, p);
                // Raised 3D bevel matching AWT fill3DRect appearance.
                Paint hi = new Paint();
                hi.setColor(lighten(bg, 0.35f));
                c.drawRect(0, 0, w, 2, hi);
                c.drawRect(0, 0, 2, h, hi);
                Paint lo = new Paint();
                lo.setColor(darken(bg, 0.45f));
                c.drawRect(0, h - 2, w, h, lo);
                c.drawRect(w - 2, 0, w, h, lo);
            }
        } else {
            if ((bg >>> 24) != 0) {
                Paint p = new Paint();
                p.setColor(bg);
                c.drawRect(0, 0, w, h, p);
            }
            if ("Plain".equals(border) || "Fancy".equals(border)) {
                int bgc = (bg >>> 24) == 0 ? 0xFFFFFFFF : bg;
                Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG);
                bp.setStyle(Paint.Style.STROKE);
                bp.setStrokeWidth(1f);
                bp.setStrokeCap(Paint.Cap.ROUND);
                bp.setStrokeJoin(Paint.Join.ROUND);
                bp.setColor(def.border);
                c.drawRect(0f, 0f, w - 1f, h - 1f, bp);
                if ("Fancy".equals(border)) {
                    Paint dk = new Paint(Paint.ANTI_ALIAS_FLAG);
                    dk.setColor(lighten(darken(bg, 0.5f), 0f));
                    c.drawLine(1, 1, w - 3, 1, dk);
                    c.drawLine(1, 2, 1, h - 3, dk);
                    Paint lt = new Paint(Paint.ANTI_ALIAS_FLAG);
                    lt.setColor(lighten(bgc, 0.5f));
                    c.drawLine(w - 2, 2, w - 2, h - 2, lt);
                    c.drawLine(2, h - 2, w - 3, h - 2, lt);
                }
            }
        }
    }

    private static int lighten(int argb, float amt) {
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        r = Math.min(255, Math.round(r + (255 - r) * amt));
        g = Math.min(255, Math.round(g + (255 - g) * amt));
        b = Math.min(255, Math.round(b + (255 - b) * amt));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int darken(int argb, float amt) {
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        r = Math.round(r * (1f - amt));
        g = Math.round(g * (1f - amt));
        b = Math.round(b * (1f - amt));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private ItemInstance effectiveInstance(Def def, Item it) {
        ItemInstance ins = def.instance(it.name);
        if (ins != null) return ins;
        // Construct defaults matching the desktop *ItemInstance constructors.
        ins = new ItemInstance();
        ins.type = it.type;
        ins.name = it.name;
        ins.location = it.location;
        if ("Text".equals(it.type)) {
            ins.fg = 0xFF000000; ins.hasFg = true;
            ins.bg = 0x00000000; ins.hasBg = false;
            ins.outline = 0xFFFF0000;
            ins.value = "Xx";
        } else if ("TextBox".equals(it.type)) {
            ins.fg = 0xFF000000; ins.hasFg = true;
            ins.bg = 0xFFC0C0C0; ins.hasBg = true;
            ins.value = "";
        } else if ("Symbol".equals(it.type)) {
            ins.fg = 0xFF000000; ins.hasFg = true;
            ins.bg = 0x00000000; ins.hasBg = false;
            ins.sizeColor = 0xFF000000;
            ins.symbolSize = "Division";
            ins.symbol1 = "Infantry";
            ins.symbol2 = "None";
        } else if ("Box".equals(it.type)) {
            ins.fg = 0x00000000; ins.hasFg = false;
            ins.border = 0xFF000000;
        }
        return ins;
    }

    private String compass(String loc) {
        if (loc == null) return "CENTER";
        switch (loc) {
            case "Top": return "N";
            case "Bottom": return "S";
            case "Right": return "E";
            case "Left": return "W";
            case "Top Right": return "NE";
            case "Top Left": return "NW";
            case "Bottom Right": return "SE";
            case "Bottom Left": return "SW";
            case "Center": return "CENTER";
            default: return loc.toUpperCase(Locale.ROOT);
        }
    }

    private int[] itemSize(Def def, Item it) {
        if ("Image".equals(it.type)) {
            ItemInstance ins = effectiveInstance(def, it);
            String name = it.imageFixed ? it.imageName : ins.imageName;
            if (name == null) return new int[]{0, 0};
            if (name.isEmpty()) return new int[]{10, 10};
            if (images != null) {
                int[] sz = images.size(name);
                if (sz != null) return sz;
            }
            return new int[]{0, 0};
        }
        return new int[]{it.getWidth(), it.getHeight()};
    }

    private float[] itemPosition(Def def, Item it) {
        int[] size = itemSize(def, it);
        Layout layout = def.layout;
        String s = compass(it.location);
        float x;
        float y;
        char last = s.charAt(s.length() - 1);
        if (last == 'E') x = layout.width - size[0];
        else if (last == 'W') x = 0;
        else x = layout.width / 2f - size[0] / 2f;
        char first = s.charAt(0);
        if (first == 'N') y = 0;
        else if (first == 'S') y = layout.height - size[1];
        else y = layout.height / 2f - size[1] / 2f;
        return new float[]{x + it.xoffset, y + it.yoffset};
    }

    private void drawItem(Canvas c, Layout layout, Def def, Item it) {
        if ("Image".equals(it.type)) drawImageItem(c, def, it);
        else if ("TextBox".equals(it.type)) drawTextBoxItem(c, layout, def, it);
        else if ("Text".equals(it.type)) drawTextItem(c, layout, def, it);
        else if ("Symbol".equals(it.type)) drawSymbolItem(c, layout, def, it);
        else if ("Box".equals(it.type)) drawBoxItem(c, def, it);
    }

    private Bitmap itemImage(Item it, ItemInstance ins) {
        if (images == null) return null;
        String name = it.imageFixed ? it.imageName : ins.imageName;
        if (name == null) return null;
        if (name.isEmpty()) {
            Bitmap ph = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888);
            Canvas pc = new Canvas(ph);
            Paint pp = new Paint(Paint.ANTI_ALIAS_FLAG);
            pp.setStyle(Paint.Style.STROKE);
            pp.setStrokeWidth(1f);
            pp.setColor(0xFF000000);
            pc.drawRect(0, 0, 9, 9, pp);
            pc.drawLine(0, 0, 9, 9, pp);
            pc.drawLine(0, 9, 9, 0, pp);
            return ph;
        }
        return images.get(name);
    }

    private void drawImageItem(Canvas c, Def def, Item it) {
        ItemInstance ins = effectiveInstance(def, it);
        Bitmap bmp = itemImage(it, ins);
        if (bmp == null) return;
        float[] pos = itemPosition(def, it);
        c.drawBitmap(bmp, pos[0], pos[1], null);
    }

    private Typeface typeface(FontSpec fs) {
        String fam = fs.family == null ? "Dialog" : fs.family;
        int tfStyle = 0;
        if ((fs.style & 1) != 0) tfStyle |= Typeface.BOLD;
        if ((fs.style & 2) != 0) tfStyle |= Typeface.ITALIC;
        Typeface base;
        String f = fam.toLowerCase(Locale.ROOT);
        if (f.contains("mono") || f.contains("courier")) base = Typeface.MONOSPACE;
        else if (f.contains("serif") && !f.contains("sans")) base = Typeface.SERIF;
        else base = Typeface.SANS_SERIF;
        return Typeface.create(base, tfStyle);
    }

    private FontSpec fontFor(String name) {
        FontSpec fs = fonts.get(name);
        if (fs == null) fs = fonts.get("Default");
        if (fs == null) fs = new FontSpec();
        return fs;
    }

    private void drawTextItem(Canvas c, Layout layout, Def def, Item it) {
        ItemInstance ins = effectiveInstance(def, it);
        String text = it.textFixed ? it.text : ins.value;
        if (text == null) text = "";
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setFlags(it.antialias ? Paint.ANTI_ALIAS_FLAG : 0);
        FontSpec fs = fontFor(it.fontStyle);
        p.setTypeface(typeface(fs));
        p.setTextSize(fs.size);
        p.setColor(ins.fg);
        Paint.FontMetrics fm = p.getFontMetrics();
        float leading = Math.max(0f, fm.leading);
        float width = p.measureText(text) + 2f * leading;
        float height = fm.descent - fm.ascent + leading;
        float[] origin = itemPosition(def, it);
        String comp = compass(it.location);
        int hAlign = 0;
        if (comp.charAt(comp.length() - 1) == 'W') hAlign = 2;
        else if (comp.charAt(comp.length() - 1) == 'E') hAlign = 1;
        int vAlign = 0;
        if (comp.charAt(0) == 'N') vAlign = 3;
        else if (comp.charAt(0) == 'S') vAlign = 4;
        float x0 = origin[0];
        float y0 = origin[1];
        if (hAlign == 0) x0 -= width / 2f;
        else if (hAlign == 1) x0 -= width;
        if (vAlign == 0) y0 -= height / 2f;
        else if (vAlign == 4) y0 -= height;

        boolean hasBg = ins.hasBg || (ins.bg >>> 24) != 0;
        boolean hasFg = ins.hasFg || (ins.fg >>> 24) != 0;
        if (!hasBg && !hasFg) return;

        c.save();
        if (it.rotation != 0) {
            c.rotate(it.rotation, layout.width / 2f, layout.height / 2f);
        }
        if (ins.bg != 0) {
            Paint bgp = new Paint();
            bgp.setColor(ins.bg);
            c.drawRect(x0, y0, x0 + width, y0 + height, bgp);
        }
        float baseline = y0 + (fm.descent - fm.ascent) - fm.descent;
        float x1 = x0 + leading;
        if (fs.outline && ins.outline != 0) {
            Paint op = new Paint(p);
            op.setColor(ins.outline);
            c.drawText(text, x1 - 1, baseline - 1, op);
            c.drawText(text, x1 - 1, baseline + 1, op);
            c.drawText(text, x1 + 1, baseline - 1, op);
            c.drawText(text, x1 + 1, baseline + 1, op);
        }
        c.drawText(text, x1, baseline, p);
        c.restore();
    }

    private void drawTextBoxItem(Canvas c, Layout layout, Def def, Item it) {
        ItemInstance ins = effectiveInstance(def, it);
        String text = it.textFixed ? it.text : ins.value;
        if (text == null) text = "";
        float[] origin = itemPosition(def, it);
        float left = origin[0];
        float top = origin[1];
        float w = it.width;
        float h = it.height;
        c.save();
        if (it.rotation != 0) {
            c.rotate(it.rotation, layout.width / 2f, layout.height / 2f);
        }
        if (ins.bg != 0) {
            Paint bgp = new Paint();
            bgp.setColor(ins.bg);
            c.drawRect(left, top, left + w, top + h, bgp);
        }
        FontSpec fs = fontFor(it.fontStyle);
        CharSequence cs = it.html ? Html.fromHtml(text, Html.FROM_HTML_MODE_LEGACY) : text;
        String plain = cs == null ? "" : cs.toString();
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(typeface(fs));
        tp.setTextSize(fs.size);
        tp.setColor(ins.fg);
        tp.setTextAlign(Paint.Align.LEFT);
        Paint.FontMetrics fm = tp.getFontMetrics();
        float lineH = Math.max(1f, fm.descent - fm.ascent + fm.leading);
        float maxW = Math.max(1f, w - 2f);
        float maxY = top + h - 1f;
        float y = top + 1f - fm.ascent;
        c.save();
        c.clipRect(left + 1, top + 1, left + w - 1, top + h - 1);
        String[] paras = plain.split("\\n", -1);
        for (String para : paras) {
            String rem = para;
            if (rem.isEmpty()) {
                y += lineH;
                if (y - fm.ascent > maxY) break;
                continue;
            }
            while (!rem.isEmpty()) {
                int n = rem.length();
                while (n > 1 && tp.measureText(rem.substring(0, n)) > maxW) n--;
                // Prefer breaking at a space when wrapping a long line.
                int sp = rem.lastIndexOf(' ', n);
                if (sp > 0 && n < rem.length()) n = sp + 1;
                String line = rem.substring(0, n);
                c.drawText(line, left + 1f, y, tp);
                rem = rem.substring(n);
                y += lineH;
                if (y - fm.ascent > maxY) break;
            }
            if (y - fm.ascent > maxY) break;
        }
        c.restore();
        c.restore();
    }

    private void drawBoxItem(Canvas c, Def def, Item it) {
        ItemInstance ins = effectiveInstance(def, it);
        float[] pos = itemPosition(def, it);
        RectF r = new RectF(pos[0], pos[1], pos[0] + it.width, pos[1] + it.height);
        Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
        fp.setStyle(Paint.Style.FILL);
        fp.setColor(ins.fg);
        Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
        sp.setStyle(Paint.Style.STROKE);
        sp.setStrokeWidth(1f);
        sp.setColor(ins.border);
        if ("Rounded Rectangle".equals(it.shape)) {
            float rad = it.bevel;
            if ((ins.fg >>> 24) != 0) c.drawRoundRect(r, rad, rad, fp);
            if ((ins.border >>> 24) != 0) c.drawRoundRect(r, rad, rad, sp);
        } else if ("Oval".equals(it.shape)) {
            if ((ins.fg >>> 24) != 0) c.drawOval(r, fp);
            if ((ins.border >>> 24) != 0) c.drawOval(r, sp);
        } else {
            if ((ins.fg >>> 24) != 0) c.drawRect(r, fp);
            if ((ins.border >>> 24) != 0) c.drawRect(r, sp);
        }
    }

    // ------------------------------------------------------------------
    // NATO unit symbol drawing (port of Symbol.java)
    // ------------------------------------------------------------------

    private static class SizeOption {
        String name;
        int count;
        String type;
        SizeOption(String n, int c, String t) { name = n; count = c; type = t; }
    }

    private static final SizeOption[] SIZES = {
        new SizeOption("None", 0, ""),
        new SizeOption("Installation", 1, "m"),
        new SizeOption("Team", 1, "o"),
        new SizeOption("Squad", 1, "s"),
        new SizeOption("Platoon", 2, "s"),
        new SizeOption("Section", 3, "s"),
        new SizeOption("Echelon", 4, "s"),
        new SizeOption("Company", 1, "i"),
        new SizeOption("Battalion", 2, "i"),
        new SizeOption("Regiment", 3, "i"),
        new SizeOption("Brigade", 1, "x"),
        new SizeOption("Division", 2, "x"),
        new SizeOption("Corps", 3, "x"),
        new SizeOption("Army", 4, "x"),
        new SizeOption("Army Group", 5, "x"),
        new SizeOption("Region", 6, "x"),
    };

    private static SizeOption findSize(String name) {
        for (SizeOption s : SIZES) {
            if (s.name.equals(name)) return s;
        }
        return SIZES[0];
    }

    private void drawSymbolItem(Canvas c, Layout layout, Def def, Item it) {
        ItemInstance ins = effectiveInstance(def, it);
        float[] origin = itemPosition(def, it);
        RectF r = new RectF(origin[0], origin[1], origin[0] + it.width, origin[1] + it.height);
        c.save();
        if (it.rotation != 0) {
            c.rotate(it.rotation, origin[0], origin[1]);
        }
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        float lw = (float) it.lineWidth;
        if (ins.bg != 0) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(ins.bg);
            c.drawRect(r, p);
        }
        // Frame
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(lw);
        p.setColor(ins.fg);
        c.drawRect(r, p);
        // Size marks
        p.setColor(ins.sizeColor);
        drawSymbolSize(c, p, ins.symbolSize, r);
        // Functional symbols
        p.setColor(ins.fg);
        drawSymbol(c, p, ins.symbol1, r, false, lw);
        drawSymbol(c, p, ins.symbol2, r, true, lw);
        c.restore();
    }

    private void drawSymbolSize(Canvas c, Paint p, String size, RectF bounds) {
        if (size == null || size.isEmpty() || "None".equals(size)) return;
        SizeOption o = findSize(size);
        String type = o.type;
        int count = o.count;
        float symW = count <= 4 ? bounds.width() / 5f : bounds.width() / 7f;
        float symH = bounds.height() / 3f;
        float gap = bounds.width() / 15f;
        if ("m".equals(type)) symW *= 3;
        float totalW = symW * count + gap * (count - 1);
        float startX = bounds.left + bounds.width() / 2f - totalW / 2f + gap;
        float top = bounds.top - symH - 1f;
        Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
        sp.setColor(p.getColor());
        sp.setStyle(Paint.Style.STROKE);
        sp.setStrokeWidth(1f);
        sp.setStrokeCap(Paint.Cap.ROUND);
        Paint fp = new Paint(sp);
        fp.setStyle(Paint.Style.FILL);
        for (int i = 0; i < count; i++) {
            float x = startX + i * (symW + gap);
            if ("o".equals(type)) {
                float radius = symW / 2f;
                c.drawOval(new RectF(x, top + symH / 3f, x + radius * 2f, top + symH / 3f + radius * 2f), sp);
                c.drawLine(x, top + symH, x + symW, top, sp);
            } else if ("s".equals(type)) {
                float radius = symW / 2f;
                c.drawOval(new RectF(x, top + symH / 3f, x + radius * 2f, top + symH / 3f + radius * 2f), fp);
            } else if ("i".equals(type)) {
                c.drawLine(x + symW / 2f, top, x + symW / 2f, top + symH, sp);
            } else if ("x".equals(type)) {
                c.drawLine(x, top, x + symW, top + symH, sp);
                c.drawLine(x, top + symH, x + symW, top, sp);
            } else if ("m".equals(type)) {
                c.drawRect(x, top + symH / 2f, x + symW, top + symH, fp);
            }
        }
    }

    private static void arc(Canvas c, Paint p, float left, float top, float w, float h,
                            float startAwt, float extentAwt) {
        RectF r = new RectF(left, top, left + w, top + h);
        c.drawArc(r, -(startAwt + extentAwt), extentAwt, false, p);
    }

    private static Path path() {
        return new Path();
    }

    private void drawSymbol(Canvas c, Paint p, String name, RectF b, boolean drawLow, float lw) {
        if (name == null || name.isEmpty() || "None".equals(name) || "Marines".equals(name)) return;
        float xl = b.left;
        float xc = b.left + b.width() / 2f + 1f;
        float xr = b.right;
        float yt = b.top;
        float yc = b.top + b.height() / 2f;
        float yb = b.bottom;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(lw);
        switch (name) {
            case "Airborne": {
                float x1 = xc - b.width() / 4f;
                float y1 = yt + b.height() * 4f / 5f + 1f;
                arc(c, p, x1, y1, b.width() / 4f, b.height() / 4f, 0, 180);
                arc(c, p, xc, y1, b.width() / 4f, b.height() / 4f, 0, 180);
                break;
            }
            case "Air Defence":
                arc(c, p, xl, yt + b.height() / 4f, b.width(), b.height() * 1.5f, 0, 180);
                break;
            case "Air Force": {
                float xoff1 = b.width() * 0.15f;
                float xoff2 = b.width() * 0.2f;
                float yoff = b.height() * 0.35f;
                c.drawLine(xc - xoff2, yt + yoff, xc + xoff2, yb - yoff, p);
                c.drawLine(xc + xoff2, yt + yoff, xc - xoff2, yb - yoff, p);
                arc(c, p, xc - xoff2 - xoff1, yt + yoff, xoff1 * 2, b.height() - 2 * yoff, 90, 180);
                arc(c, p, xc + xoff2 - xoff1, yt + yoff, xoff1 * 2, b.height() - 2 * yoff, 270, 180);
                break;
            }
            case "Anti Tank":
                c.drawLine(xl, yb, xc, yt, p);
                c.drawLine(xc, yt, xr, yb, p);
                break;
            case "Armored": {
                float yoff = b.height() * 0.25f;
                float xoff1 = b.width() * 0.15f;
                float xoff2 = b.width() * 0.20f;
                c.drawLine(xl + xoff1 + xoff2, yt + yoff, xr - xoff1 - xoff2, yt + yoff, p);
                c.drawLine(xl + xoff1 + xoff2, yb - yoff, xr - xoff1 - xoff2, yb - yoff, p);
                arc(c, p, xl + xoff1, yt + yoff, xoff2 * 2, b.height() - 2 * yoff, 90, 180);
                arc(c, p, xr - xoff1 - 2 * xoff2, yt + yoff, xoff2 * 2, b.height() - 2 * yoff, 270, 180);
                break;
            }
            case "Army Aviation": {
                float xoff = b.height() * 0.25f;
                float yoff = b.height() * 0.33f;
                Path q = path();
                q.moveTo(xl + xoff, yt + yoff);
                q.lineTo(xr - yoff, yb - yoff);
                q.lineTo(xr - yoff, yt + yoff);
                q.lineTo(xl + xoff, yb - yoff);
                q.close();
                c.drawPath(q, p);
                break;
            }
            case "Artillery": {
                float radius = b.height() / 5f;
                float yoff = drawLow ? b.height() * 0.2f : 0f;
                Paint fp = new Paint(p);
                fp.setStyle(Paint.Style.FILL);
                c.drawOval(new RectF(xc - radius, yc - radius + yoff, xc + radius, yc + radius + yoff), fp);
                break;
            }
            case "Commando": {
                c.drawLine(xl, yt, xr, yb, p);
                c.drawLine(xl, yb, xr, yt, p);
                float x1 = b.width() / 2.5f;
                float y1 = b.height() / 2.5f;
                Path q = path();
                q.moveTo(xl, yt); q.lineTo(xl + x1, yt); q.lineTo(xl + x1, yt + y1); q.lineTo(xl, yt);
                q.moveTo(xr, yt); q.lineTo(xr - x1, yt); q.lineTo(xr - x1, yt + y1); q.lineTo(xr, yt);
                Paint fp = new Paint(p);
                fp.setStyle(Paint.Style.FILL);
                c.drawPath(q, fp);
                break;
            }
            case "Engineers": {
                Paint ep = new Paint(p);
                ep.setStrokeWidth(lw * 1.2f);
                float yh = b.height() * 0.2f;
                float y1 = drawLow ? yb - yh - 1f : yt + (b.height() - yh) / 2f;
                float y2 = y1 + yh;
                float x1 = xc - b.width() / 5f;
                float x2 = xc + b.width() / 5f;
                Path q = path();
                q.moveTo(x1, y2); q.lineTo(x1, y1); q.lineTo(x2, y1); q.lineTo(x2, y2);
                q.moveTo(xc, y2); q.lineTo(xc, y1);
                c.drawPath(q, ep);
                break;
            }
            case "Glider-Borne":
                c.drawLine(xl + (xc - xl) / 3f, yc, xr - (xc - xl) / 3f, yc, p);
                break;
            case "Guerrilla": {
                Path q = path();
                q.moveTo(xl, yt); q.lineTo(xr, yb); q.lineTo(xr, yt); q.lineTo(xl, yb); q.lineTo(xl, yt);
                Paint fp = new Paint(p);
                fp.setStyle(Paint.Style.FILL);
                c.drawPath(q, fp);
                break;
            }
            case "Infantry":
                c.drawLine(xl, yt, xr, yb, p);
                c.drawLine(xl, yb, xr, yt, p);
                break;
            case "Mountain": {
                float xoff = b.width() / 6f;
                Path q = path();
                q.moveTo(xc, yc); q.lineTo(xc + xoff, yb); q.lineTo(xc - xoff, yb); q.close();
                Paint fp = new Paint(p);
                fp.setStyle(Paint.Style.FILL);
                c.drawPath(q, fp);
                break;
            }
            case "Navy": {
                // NOTE: the desktop constant NAVY is "" so a Navy name never
                // matches in VASSAL; kept for completeness if a module stores
                // "Navy" literally.
                float yoff1 = b.height() * 0.20f;
                float yoff2 = b.height() * 0.15f;
                float xoff1 = b.width() * 0.15f;
                float xoff2 = b.width() * 0.30f;
                c.drawLine(xc, yt + yoff1, xc, yb - yoff1, p);
                c.drawLine(xc - xoff1, yt + yoff1 + yoff2, xc + xoff1, yt + yoff1 + yoff2, p);
                arc(c, p, xc - xoff2, yt + yoff1, xoff2 * 2, b.height() - 2 * yoff1, 225, 90);
                break;
            }
            case "Cavalry/Recon":
                c.drawLine(b.left, b.bottom, b.right, b.top, p);
                break;
            default:
                break;
        }
    }

    // ------------------------------------------------------------------
    // XML helpers
    // ------------------------------------------------------------------

    private static String local(Element e) {
        String t = e.getTagName();
        int i = t.lastIndexOf('.');
        return i >= 0 ? t.substring(i + 1) : t;
    }

    private static List<Element> children(Element e) {
        List<Element> out = new ArrayList<>();
        org.w3c.dom.NodeList nl = e.getChildNodes();
        for (int i = 0; i < nl.getLength(); i++) {
            org.w3c.dom.Node n = nl.item(i);
            if (n.getNodeType() == org.w3c.dom.Node.ELEMENT_NODE) out.add((Element) n);
        }
        return out;
    }

    private static String attr(Element e, String name) {
        String v = e.getAttribute(name);
        return v == null ? "" : v;
    }

    private static String attrDef(Element e, String name, String def) {
        String v = e.getAttribute(name);
        return v == null || v.isEmpty() ? def : v;
    }

    private static int parseInt(String s, int def) {
        if (s == null || s.trim().isEmpty()) return def;
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return def;
        }
    }
}
