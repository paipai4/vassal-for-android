package VASSAL.android.player;

import java.util.ArrayList;
import java.util.List;

/**
 * VASSAL .vlog replay loader. A vlog is a zipped savedGame command stream
 * containing the initial board state followed by LOG-wrapped commands.
 */
public final class VlogLoader {
    private VlogLoader() {
    }

    public static class Result {
        public final List<String> initialLeaves = new ArrayList<>();
        public final List<String> replayCommands = new ArrayList<>();
        public String rawText = "";
        public boolean loaded;
        public String error = "";
    }

    public static Result load(byte[] vlogBytes) {
        Result r = new Result();
        try {
            String text = VsavLoader.extractSavedGameText(vlogBytes);
            r.rawText = text;
            List<String> leaves = splitStream(text);
            for (String leaf : leaves) {
                if (leaf == null || leaf.isEmpty()) continue;
                String cmd = leaf;
                boolean logged = false;
                while (cmd.startsWith("LOG\t")) {
                    logged = true;
                    cmd = cmd.substring(4);
                }
                if (logged) {
                    if (!cmd.isEmpty()) r.replayCommands.add(cmd);
                } else if (cmd.startsWith("UNDO\t")) {
                    // BasicLogger.UndoCommand(inProgress) marker; the actual
                    // inverse command follows as its own LOG leaf.
                    r.replayCommands.add(cmd);
                } else {
                    r.initialLeaves.add(cmd);
                }
            }
            r.loaded = true;
        } catch (Throwable t) {
            r.loaded = false;
            r.error = String.valueOf(t);
        }
        return r;
    }

    private static List<String> splitStream(String input) {
        List<String> out = new ArrayList<>();
        flatten(input, out, 0);
        return out;
    }

    private static void flatten(String s, List<String> out, int depth) {
        if (s == null || s.isEmpty() || depth > 512) return;
        Seq.Decoder d = new Seq.Decoder(s, (char) 27);
        if (!d.hasMoreTokens()) return;
        String first = d.nextToken();
        if (!d.hasMoreTokens()) {
            // A LOG command payload may itself contain escaped nested commands.
            if (first.startsWith("LOG\t") && first.indexOf((char) 27) >= 0) {
                String inner = first.substring(4);
                List<String> nested = new ArrayList<>();
                flatten(inner, nested, depth + 1);
                for (String n : nested) out.add("LOG\t" + n);
            } else {
                out.add(first);
            }
            return;
        }
        flatten(first, out, depth + 1);
        while (d.hasMoreTokens()) {
            flatten(d.nextToken(), out, depth + 1);
        }
    }
}
