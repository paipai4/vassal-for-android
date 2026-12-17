package java.awt;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public class RenderingHints implements Map<Object, Object>, Cloneable {
    public static class Key {
        private final int identity;
        private final String name;

        protected Key(int privateKey, String description) {
            this.identity = privateKey;
            this.name = description;
        }

        public final int getIdentity() {
            return identity;
        }

        public String toString() {
            return name;
        }
    }

    public static final Key KEY_ANTIALIASING = new Key(0, "Antialiasing");
    public static final Key KEY_TEXT_ANTIALIASING = new Key(1, "Text Antialiasing");
    public static final Key KEY_FRACTIONALMETRICS = new Key(2, "Fractional Metrics");
    public static final Key KEY_INTERPOLATION = new Key(3, "Interpolation");
    public static final Key KEY_RENDERING = new Key(4, "Rendering");
    public static final Key KEY_STROKE_CONTROL = new Key(5, "Stroke Control");
    public static final Key KEY_ALPHA_INTERPOLATION = new Key(6, "Alpha Interpolation");
    public static final Key KEY_COLOR_RENDERING = new Key(7, "Color Rendering");
    public static final Key KEY_DITHERING = new Key(8, "Dithering");
    public static final Key KEY_RESOLUTION_VARIANT = new Key(9, "Resolution Variant");
    public static final Key KEY_TEXT_LCD_CONTRAST = new Key(10, "Text LCD Contrast");

    public static final Object VALUE_ANTIALIAS_ON = "Antialiasing ON";
    public static final Object VALUE_ANTIALIAS_OFF = "Antialiasing OFF";
    public static final Object VALUE_ANTIALIAS_DEFAULT = "Antialiasing DEFAULT";
    public static final Object VALUE_TEXT_ANTIALIAS_ON = "Text Antialiasing ON";
    public static final Object VALUE_TEXT_ANTIALIAS_OFF = "Text Antialiasing OFF";
    public static final Object VALUE_TEXT_ANTIALIAS_DEFAULT = "Text Antialiasing DEFAULT";
    public static final Object VALUE_TEXT_ANTIALIAS_GASP = "Text Antialiasing GASP";
    public static final Object VALUE_TEXT_ANTIALIAS_LCD_HRGB = "Text Antialiasing LCD HRGB";
    public static final Object VALUE_TEXT_ANTIALIAS_LCD_HBGR = "Text Antialiasing LCD HBGR";
    public static final Object VALUE_TEXT_ANTIALIAS_LCD_VRGB = "Text Antialiasing LCD VRGB";
    public static final Object VALUE_TEXT_ANTIALIAS_LCD_VBGR = "Text Antialiasing LCD VBGR";
    public static final Object VALUE_FRACTIONALMETRICS_ON = "Fractional Metrics ON";
    public static final Object VALUE_FRACTIONALMETRICS_OFF = "Fractional Metrics OFF";
    public static final Object VALUE_FRACTIONALMETRICS_DEFAULT = "Fractional Metrics DEFAULT";
    public static final Object VALUE_INTERPOLATION_NEAREST_NEIGHBOR = "Nearest Neighbor";
    public static final Object VALUE_INTERPOLATION_BILINEAR = "Bilinear";
    public static final Object VALUE_INTERPOLATION_BICUBIC = "Bicubic";
    public static final Object VALUE_RENDER_SPEED = "Render Speed";
    public static final Object VALUE_RENDER_QUALITY = "Render Quality";
    public static final Object VALUE_RENDER_DEFAULT = "Render Default";
    public static final Object VALUE_STROKE_DEFAULT = "Stroke Default";
    public static final Object VALUE_STROKE_NORMALIZE = "Stroke Normalize";
    public static final Object VALUE_STROKE_PURE = "Stroke Pure";
    public static final Object VALUE_ALPHA_INTERPOLATION_SPEED = "Alpha Interpolation Speed";
    public static final Object VALUE_ALPHA_INTERPOLATION_QUALITY = "Alpha Interpolation Quality";
    public static final Object VALUE_ALPHA_INTERPOLATION_DEFAULT = "Alpha Interpolation Default";
    public static final Object VALUE_COLOR_RENDER_SPEED = "Color Render Speed";
    public static final Object VALUE_COLOR_RENDER_QUALITY = "Color Render Quality";
    public static final Object VALUE_COLOR_RENDER_DEFAULT = "Color Render Default";
    public static final Object VALUE_DITHER_DISABLE = "Dither Disable";
    public static final Object VALUE_DITHER_ENABLE = "Dither Enable";
    public static final Object VALUE_DITHER_DEFAULT = "Dither Default";

    private final Map<Object, Object> hints;

    public RenderingHints(Map<Key, ?> init) {
        hints = new HashMap<>();
        if (init != null) {
            hints.putAll(init);
        }
    }

    public RenderingHints(Key key, Object value) {
        hints = new HashMap<>();
        hints.put(key, value);
    }

    public RenderingHints(Key key1, Object value1, Key key2, Object value2) {
        hints = new HashMap<>();
        hints.put(key1, value1);
        hints.put(key2, value2);
    }

    public int size() { return hints.size(); }
    public boolean isEmpty() { return hints.isEmpty(); }
    public boolean containsKey(Object key) { return hints.containsKey(key); }
    public boolean containsValue(Object value) { return hints.containsValue(value); }
    public Object get(Object key) { return hints.get(key); }
    public Object put(Object key, Object value) { return hints.put(key, value); }
    public Object remove(Object key) { return hints.remove(key); }
    public void putAll(Map<?, ?> m) { hints.putAll(m); }
    public void clear() { hints.clear(); }
    public Set<Object> keySet() { return hints.keySet(); }
    public Collection<Object> values() { return hints.values(); }
    public Set<Map.Entry<Object, Object>> entrySet() { return hints.entrySet(); }

    public void add(RenderingHints hints) {
        if (hints != null) {
            this.hints.putAll(hints.hints);
        }
    }

    public Object clone() {
        RenderingHints r = new RenderingHints((Map<Key, ?>) null);
        r.hints.putAll(hints);
        return r;
    }

    public boolean equals(Object o) {
        return o instanceof RenderingHints && hints.equals(((RenderingHints) o).hints);
    }

    public int hashCode() {
        return hints.hashCode();
    }

    public String toString() {
        return "RenderingHints" + hints;
    }
}
