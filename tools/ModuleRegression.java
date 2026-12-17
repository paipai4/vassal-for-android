import VASSAL.android.player.PieceDecoder;
import VASSAL.android.player.Trait;
import VASSAL.android.player.VmodModule;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Standalone regression harness for module loading.
 * Usage: java ... ModuleRegression <dir-or-vmod> [extension.vmdx ...]
 */
public final class ModuleRegression {
    private static int modules;
    private static int maps;
    private static int palette;
    private static int decoded;
    private static int failed;

    private static void scan(File f, List<File> extensions) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] arr = f.listFiles();
            if (arr == null) return;
            for (File c : arr) scan(c, extensions);
            return;
        }
        String n = f.getName().toLowerCase(java.util.Locale.ROOT);
        if (!n.endsWith(".vmod")) return;
        modules++;
        try {
            VmodModule m = VmodModule.load(f, extensions);
            maps += m.maps.size();
            palette += m.palette.size();
            int localDecoded = 0;
            for (VmodModule.PalettePiece pp : m.palette) {
                List<Trait> traits = PieceDecoder.decode(m, pp.pieceDef);
                if (!traits.isEmpty()) localDecoded++;
            }
            for (VmodModule.MapDef md : m.maps) {
                for (VmodModule.SetupPiece sp : md.setupPieces) {
                    List<Trait> traits = PieceDecoder.decode(m, sp.pieceDef);
                    if (!traits.isEmpty()) localDecoded++;
                }
            }
            decoded += localDecoded;
            if (m.maps.isEmpty()) {
                failed++;
                System.out.println("WARN no maps: " + f);
            } else {
                System.out.println("OK   " + f.getName() + " maps=" + m.maps.size()
                    + " palette=" + m.palette.size() + " decoded=" + localDecoded
                    + " trackers=" + m.turnTrackers.size()
                    + " gpi=" + !m.gpi.isEmpty());
            }
        } catch (Throwable t) {
            failed++;
            System.out.println("FAIL " + f + " -> " + t);
            t.printStackTrace(System.out);
        }
    }

    public static void main(String[] args) {
        List<File> roots = new ArrayList<>();
        List<File> exts = new ArrayList<>();
        for (String a : args) {
            File f = new File(a);
            if (a.toLowerCase(java.util.Locale.ROOT).endsWith(".vmdx")) exts.add(f);
            else roots.add(f);
        }
        if (roots.isEmpty()) roots.add(new File("E:/dsh"));
        for (File r : roots) scan(r, exts);
        System.out.println("SUMMARY modules=" + modules + " maps=" + maps + " palette=" + palette
            + " decoded=" + decoded + " failed=" + failed);
        if (failed > 0 || modules == 0) System.exit(1);
    }
}
