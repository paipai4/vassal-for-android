package VASSAL.android.player;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapRegionDecoder;
import android.graphics.Rect;
import android.util.LruCache;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public class ModuleImages {
    private static final long LARGE_PIXELS = 16_000_000L;
    private static final int LARGE_DIM = 5000;

    private final java.util.List<ZipFile> archives = new java.util.ArrayList<>();
    private final Map<String, String> lowerToKey = new HashMap<>();
    private final Map<String, ZipFile> keyZip = new HashMap<>();
    private final Map<String, String> keyEntry = new HashMap<>();
    private int nextArchiveId = 0;
    private final Map<String, Bitmap> bitmaps = new ConcurrentHashMap<>();
    private final Map<String, int[]> sizes = new ConcurrentHashMap<>();
    private final Map<String, String> resolved = new ConcurrentHashMap<>();
    private GpiModel gpi;
    private final ThreadLocal<java.util.HashSet<String>> gpiRendering =
        ThreadLocal.withInitial(java.util.HashSet::new);
    private final Map<String, BitmapRegionDecoder> decoders = new ConcurrentHashMap<>();
    private final Map<String, Boolean> failedDecoders = new ConcurrentHashMap<>();
    private LruCache<String, Bitmap> scaledCache;
    private LruCache<String, Bitmap> tileCache;

    private LruCache<String, Bitmap> scaledCache() {
        if (scaledCache == null) {
            scaledCache = new LruCache<String, Bitmap>(64 * 1024 * 1024) {
                @Override
                protected int sizeOf(String key, Bitmap value) {
                    return value.getByteCount() / 1024;
                }
            };
        }
        return scaledCache;
    }

    private LruCache<String, Bitmap> tileCache() {
        if (tileCache == null) {
            tileCache = new LruCache<String, Bitmap>(32 * 1024 * 1024) {
                @Override
                protected int sizeOf(String key, Bitmap value) {
                    return value.getByteCount() / 1024;
                }
            };
        }
        return tileCache;
    }

    public ModuleImages(ZipFile zip) {
        addArchive(zip);
    }

    public void setGpi(GpiModel model) {
        gpi = model;
    }

    private void clearGpiCaches() {
        java.util.Iterator<Map.Entry<String, Bitmap>> bi = bitmaps.entrySet().iterator();
        while (bi.hasNext()) {
            if (bi.next().getKey().startsWith("@gpi:")) bi.remove();
        }
        java.util.Iterator<Map.Entry<String, int[]>> si = sizes.entrySet().iterator();
        while (si.hasNext()) {
            if (si.next().getKey().startsWith("@gpi-size:")) si.remove();
        }
    }

    public void addOverlayArchive(ZipFile zip) {
        addArchive(zip);
        resolved.clear();
        sizes.clear();
        bitmaps.clear();
        decoders.clear();
        failedDecoders.clear();
        if (scaledCache != null) scaledCache.evictAll();
        if (tileCache != null) tileCache.evictAll();
        clearGpiCaches();
    }

    private void addArchive(ZipFile zip) {
        if (zip == null) return;
        int aid = nextArchiveId++;
        archives.add(zip);
        java.util.Enumeration<? extends ZipEntry> en = zip.entries();
        while (en.hasMoreElements()) {
            ZipEntry e = en.nextElement();
            if (!e.isDirectory()) {
                String key = aid + "|" + e.getName();
                keyZip.put(key, zip);
                keyEntry.put(key, e.getName());
                lowerToKey.put(e.getName().toLowerCase(Locale.ROOT), key);
            }
        }
    }

    private InputStream openByKey(String key) throws java.io.IOException {
        ZipFile z = keyZip.get(key);
        String entry = keyEntry.get(key);
        if (z == null || entry == null) return null;
        ZipEntry ze = z.getEntry(entry);
        return ze == null ? null : z.getInputStream(ze);
    }

    private String resolve(String name) {
        if (name == null) {
            return null;
        }
        String n = name.trim().replace('\\', '/');
        if (n.isEmpty()) {
            return null;
        }
        if (resolved.containsKey(n)) {
            return resolved.get(n);
        }
        String stripped = n.startsWith("/") ? n.substring(1) : n;
        String[] candidates = stripped.startsWith("images/")
            ? new String[]{stripped}
            : new String[]{stripped, "images/" + stripped};
        String found = null;
        for (String c : candidates) {
            String k = lowerToKey.get(c.toLowerCase(Locale.ROOT));
            if (k != null) {
                found = k;
                break;
            }
        }
        if (found == null) {
            String k = lowerToKey.get(("images/" + stripped).toLowerCase(Locale.ROOT));
            if (k != null) found = k;
        }
        if (found != null) {
            resolved.put(n, found);
        }
        return found;
    }

    public boolean exists(String name) {
        return resolve(name) != null;
    }

    private Bitmap getGpiBitmap(String name) {
        if (gpi == null || name == null || gpi.isEmpty()) return null;
        String key = "@gpi:" + name;
        Bitmap cached = bitmaps.get(key);
        if (cached != null) return cached;
        String guardKey = name.toLowerCase(Locale.ROOT);
        java.util.HashSet<String> guard = gpiRendering.get();
        if (!guard.add(guardKey)) return null;
        try {
            Bitmap b = gpi.render(name);
            if (b != null) bitmaps.put(key, b);
            return b;
        } catch (Throwable t) {
            return null;
        } finally {
            guard.remove(guardKey);
        }
    }

    public Bitmap get(String name) {
        String entry = resolve(name);
        if (entry == null) {
            return getGpiBitmap(name);
        }
        if (bitmaps.containsKey(entry)) {
            return bitmaps.get(entry);
        }
        Bitmap bmp = null;
        try (InputStream in = openByKey(entry)) {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            bmp = BitmapFactory.decodeStream(in, null, opts);
        } catch (Throwable t) {
            bmp = null;
        }
        if (bmp != null) {
            bitmaps.put(entry, bmp);
        }
        return bmp;
    }

    /** Returns {width, height} of the image (unscaled), or null if missing. */
    public int[] size(String name) {
        String entry = resolve(name);
        if (entry == null) {
            String key = "@gpi-size:" + name;
            int[] gsz = sizes.get(key);
            if (gsz != null) return gsz;
            if (gpi != null) {
                int[] sz = gpi.size(name);
                if (sz != null) {
                    sizes.put(key, sz);
                    return sz;
                }
            }
            return null;
        }
        if (sizes.containsKey(entry)) {
            return sizes.get(entry);
        }
        int[] sz = new int[]{0, 0};
        try (InputStream in = openByKey(entry)) {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(in, null, opts);
            sz[0] = opts.outWidth;
            sz[1] = opts.outHeight;
        } catch (Throwable t) {
            sz[0] = sz[1] = 0;
        }
        if (sz[0] <= 0 || sz[1] <= 0) {
            return null;
        }
        sizes.put(entry, sz);
        return sz;
    }

    /** True when the image is too large to decode as a single bitmap on Android. */
    public boolean isLarge(String name) {
        int[] sz = size(name);
        if (sz == null) {
            return false;
        }
        return sz[0] > LARGE_DIM || sz[1] > LARGE_DIM || (long) sz[0] * sz[1] > LARGE_PIXELS;
    }

    private BitmapRegionDecoder decoder(String entry) {
        if (failedDecoders.containsKey(entry)) {
            return null;
        }
        BitmapRegionDecoder d = decoders.get(entry);
        if (d != null) {
            return d;
        }
        try {
            byte[] data;
            try (InputStream in = openByKey(entry)) {
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) {
                    bos.write(buf, 0, n);
                }
                data = bos.toByteArray();
            }
            d = BitmapRegionDecoder.newInstance(data, 0, data.length, false);
            if (d != null) {
                decoders.put(entry, d);
            } else {
                failedDecoders.put(entry, Boolean.TRUE);
            }
            return d;
        } catch (Throwable t) {
            failedDecoders.put(entry, Boolean.TRUE);
            return null;
        }
    }

    /**
     * Decode one tile of an image (world coordinates, tile origin = tx*tileW, ty*tileH),
     * downsampled by a power-of-two sample size. Returns null if unavailable.
     */
    public Bitmap getTile(String name, int tx, int ty, int tileW, int tileH, int sample) {
        String entry = resolve(name);
        if (entry == null) {
            return null;
        }
        int[] sz = size(name);
        if (sz == null) {
            return null;
        }
        int left = tx * tileW;
        int top = ty * tileH;
        if (left >= sz[0] || top >= sz[1]) {
            return null;
        }
        int right = Math.min(sz[0], left + tileW);
        int bottom = Math.min(sz[1], top + tileH);
        String key = entry + "|" + left + "|" + top + "|" + right + "|" + bottom + "|" + sample;
        Bitmap cached = tileCache().get(key);
        if (cached != null) {
            return cached;
        }
        BitmapRegionDecoder dec = decoder(entry);
        if (dec == null) {
            return null;
        }
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = Math.max(1, sample);
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            Bitmap bmp = dec.decodeRegion(new Rect(left, top, right, bottom), opts);
            if (bmp != null) {
                tileCache().put(key, bmp);
            }
            return bmp;
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * Decode an image downsampled so it fits within maxW x maxH pixels. Used by panel
     * thumbnails and chart views to avoid decoding huge full-resolution bitmaps on the UI thread.
     */
    public Bitmap getScaled(String name, int maxW, int maxH) {
        if (resolve(name) == null) {
            Bitmap base = getGpiBitmap(name);
            if (base == null) return null;
            int mw = Math.max(1, maxW);
            int mh = Math.max(1, maxH);
            if (base.getWidth() <= mw && base.getHeight() <= mh) return base;
            float sc = Math.min(mw / (float) base.getWidth(), mh / (float) base.getHeight());
            int w = Math.max(1, Math.round(base.getWidth() * sc));
            int h = Math.max(1, Math.round(base.getHeight() * sc));
            return Bitmap.createScaledBitmap(base, w, h, true);
        }
        int[] sz = size(name);
        if (sz == null || sz[0] <= 0 || sz[1] <= 0) {
            return null;
        }
        int sample = 1;
        int mw = Math.max(1, maxW);
        int mh = Math.max(1, maxH);
        while ((sz[0] / sample) > mw || (sz[1] / sample) > mh) {
            sample *= 2;
            if (sample >= 64) break;
        }
        if (sample <= 1) {
            return get(name);
        }
        return getDownsampled(name, sample);
    }

    /** True when the image is already decoded and cached at full resolution. */
    public boolean isCached(String name) {
        String entry = resolve(name);
        return entry != null && bitmaps.containsKey(entry);
    }

    /** Whole-image decode downsampled by a power-of-two sample size (for large boards when zoomed out). */
    public Bitmap getDownsampled(String name, int sample) {
        String entry = resolve(name);
        if (entry == null) {
            return null;
        }
        String key = entry + "|" + sample;
        Bitmap cached = scaledCache().get(key);
        if (cached != null) {
            return cached;
        }
        Bitmap bmp = null;
        try (InputStream in = openByKey(entry)) {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = Math.max(1, sample);
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            bmp = BitmapFactory.decodeStream(in, null, opts);
        } catch (Throwable t) {
            bmp = null;
        }
        if (bmp != null) {
            scaledCache().put(key, bmp);
        }
        return bmp;
    }

    public void recycleCache() {
        if (tileCache != null) tileCache.evictAll();
        if (scaledCache != null) scaledCache.evictAll();
    }
}
