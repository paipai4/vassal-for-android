package VASSAL.android.player;

import java.util.ArrayList;
import java.util.List;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Native port of VASSAL's ChessClockControl + ChessClock.
 * Holds the configurable control attributes and one or more clocks with
 * elapsed/verified millisecond counters and ticking state.
 */
public class ChessClockModel {
    public String name = "Chess Clocks";
    public String description = "";
    public String icon = "chess_clock.png";
    public String buttonText = "Chess Clocks";
    public String buttonTooltip = "";
    public String showHotkey = "";
    public String nextHotkey = "";
    public String startOpponentHotkey = "";
    public String pauseHotkey = "";
    public String showTenthSeconds = "Auto";
    public String showSeconds = "Auto";
    public String showHours = "Auto";
    public String showDays = "Auto";
    public boolean allowReset = false;
    public boolean visible = false;
    public final List<Clock> clocks = new ArrayList<>();

    public static class Clock {
        public String side = "Player";
        public String buttonText = "Player";
        public String icon = "";
        public String tooltip = "";
        public String description = "";
        public String startHotkey = "";
        public String stopHotkey = "";
        public int tickingBackgroundColor = 0xFFFFFF00;
        public int tickingFontColor = 0xFF333333;
        public int tockingFontColor = 0xFF000000;
        public long elapsed = 0L;
        public long verified = 0L;
        public boolean ticking = false;

        public String getSide() { return side; }
    }

    public static ChessClockModel parse(Element e) {
        ChessClockModel c = new ChessClockModel();
        c.name = attr(e, "name", c.name);
        c.description = attr(e, "description", "");
        c.icon = attr(e, "icon", c.icon);
        c.buttonText = attr(e, "buttonText", c.buttonText);
        c.buttonTooltip = attr(e, "buttonTooltip", "");
        c.showHotkey = attr(e, "showHotkey", "");
        c.nextHotkey = attr(e, "nextHotkey", "");
        c.startOpponentHotkey = attr(e, "startOpponentHotkey", "");
        c.pauseHotkey = attr(e, "pauseHotkey", "");
        c.showTenthSeconds = attr(e, "showTenths", "Auto");
        c.showSeconds = attr(e, "showSeconds", "Auto");
        c.showHours = attr(e, "showHours", "Auto");
        c.showDays = attr(e, "showDays", "Auto");
        c.allowReset = "true".equalsIgnoreCase(e.getAttribute("allowReset"));
        for (Element ch : children(e)) {
            if (!"ChessClock".equals(local(ch))) continue;
            Clock k = new Clock();
            k.side = attr(ch, "side", "Player");
            k.buttonText = attr(ch, "buttonText", k.side);
            k.icon = attr(ch, "icon", "");
            k.tooltip = attr(ch, "tooltip", "");
            k.description = attr(ch, "description", "");
            k.startHotkey = attr(ch, "startHotkey", "");
            k.stopHotkey = attr(ch, "stopHotkey", "");
            k.tickingBackgroundColor = color(attr(ch, "tickingBackgroundColor", "255,255,0"), 0xFFFFFF00);
            k.tickingFontColor = color(attr(ch, "tickingFontColor", "51,51,51"), 0xFF333333);
            k.tockingFontColor = color(attr(ch, "tockingFontColor", "0,0,0"), 0xFF000000);
            c.clocks.add(k);
        }
        return c;
    }

    public ChessClockModel copy() {
        ChessClockModel c = new ChessClockModel();
        c.name = name; c.description = description; c.icon = icon; c.buttonText = buttonText;
        c.buttonTooltip = buttonTooltip; c.showHotkey = showHotkey; c.nextHotkey = nextHotkey;
        c.startOpponentHotkey = startOpponentHotkey; c.pauseHotkey = pauseHotkey;
        c.showTenthSeconds = showTenthSeconds; c.showSeconds = showSeconds;
        c.showHours = showHours; c.showDays = showDays; c.allowReset = allowReset;
        c.visible = visible;
        for (Clock k : clocks) {
            Clock n = new Clock();
            n.side = k.side; n.buttonText = k.buttonText; n.icon = k.icon; n.tooltip = k.tooltip;
            n.description = k.description; n.startHotkey = k.startHotkey; n.stopHotkey = k.stopHotkey;
            n.tickingBackgroundColor = k.tickingBackgroundColor;
            n.tickingFontColor = k.tickingFontColor; n.tockingFontColor = k.tockingFontColor;
            n.elapsed = k.elapsed; n.verified = k.verified; n.ticking = k.ticking;
            c.clocks.add(n);
        }
        return c;
    }

    public void resetStates() {
        visible = false;
        for (Clock k : clocks) {
            k.elapsed = 0L;
            k.verified = 0L;
            k.ticking = false;
        }
    }

    public int tickingCount() {
        int n = 0;
        for (Clock k : clocks) if (k.ticking) n++;
        return n;
    }

    public int tickingIndex() {
        for (int i = 0; i < clocks.size(); i++) if (clocks.get(i).ticking) return i;
        return -1;
    }

    /** Advance timer accumulation by deltaMs for the ticking clock; returns true if a clock changed. */
    public boolean tick(long deltaMs) {
        if (deltaMs <= 0) return false;
        boolean changed = false;
        for (Clock k : clocks) {
            if (k.ticking) {
                k.elapsed += deltaMs;
                changed = true;
            }
        }
        return changed;
    }

    public boolean toggleClock(int index) {
        if (index < 0 || index >= clocks.size()) return false;
        if (tickingCount() > 0) {
            return startNextClock();
        }
        clocks.get(index).ticking = true;
        return true;
    }

    public boolean startNextClock() {
        if (clocks.isEmpty()) return false;
        int cur = tickingIndex();
        if (clocks.size() == 1) {
            clocks.get(0).ticking = !clocks.get(0).ticking;
            return true;
        }
        if (cur >= 0) clocks.get(cur).ticking = false;
        int next = cur >= 0 ? (cur + 1) % clocks.size() : 0;
        clocks.get(next).ticking = true;
        return true;
    }

    public boolean stopAll() {
        boolean changed = false;
        for (Clock k : clocks) {
            if (k.ticking) {
                k.ticking = false;
                changed = true;
            }
        }
        return changed;
    }

    public boolean startClock(int index) {
        if (index < 0 || index >= clocks.size()) return false;
        if (clocks.get(index).ticking) return false;
        for (Clock k : clocks) k.ticking = false;
        clocks.get(index).ticking = true;
        return true;
    }

    public boolean stopClock(int index) {
        if (index < 0 || index >= clocks.size()) return false;
        if (!clocks.get(index).ticking) return false;
        clocks.get(index).ticking = false;
        return true;
    }

    public boolean startOpponentClock(String mySide) {
        if (clocks.isEmpty() || clocks.size() != 2 || mySide == null || mySide.isEmpty()
            || mySide.contains("observer")) {
            return false;
        }
        boolean handled = false;
        boolean opponentTicking = false;
        for (Clock k : clocks) {
            if (!handled && !mySide.equals(k.side)) {
                if (!k.ticking) {
                    k.ticking = true;
                    handled = true;
                }
                opponentTicking = true;
            } else if (k.ticking && (mySide.equals(k.side) || opponentTicking)) {
                k.ticking = false;
            }
        }
        return handled;
    }

    public boolean resetClock(int index) {
        if (!allowReset || index < 0 || index >= clocks.size()) return false;
        Clock k = clocks.get(index);
        k.elapsed = 0L;
        k.verified = 0L;
        k.ticking = false;
        return true;
    }

    public String formatClock(Clock k) {
        long time = k.elapsed;
        int days = (int) (time / 86400000L);
        time %= 86400000L;
        int hours = (int) (time / 3600000L);
        time %= 3600000L;
        int minutes = (int) (time / 60000L);
        time %= 60000L;
        int seconds = (int) (time / 1000L);
        time %= 1000L;
        int tenths = (int) (time / 100L);
        boolean doDays = "Always".equals(showDays) || (days > 0 && !"Never".equals(showDays));
        boolean doHours = doDays || "Always".equals(showHours)
            || ((hours > 0 || "Never".equals(showTenthSeconds)) && !"Never".equals(showHours));
        boolean doTenths = "Always".equals(showTenthSeconds) || (!doHours && !"Never".equals(showTenthSeconds));
        boolean doSeconds = doTenths || "Always".equals(showSeconds)
            || (!doDays && !"Never".equals(showSeconds));
        String prefix = k.buttonText == null || k.buttonText.isEmpty() ? "" : k.buttonText + " ";
        if (doDays) {
            if (doTenths) return prefix + days + ":" + two(hours) + ":" + two(minutes) + ":" + two(seconds) + "." + tenths;
            if (doSeconds) return prefix + days + ":" + two(hours) + ":" + two(minutes) + ":" + two(seconds);
            return prefix + days + "d:" + two(hours) + ":" + two(minutes);
        }
        hours = hours + days * 24;
        if (doHours) {
            if (doTenths) return prefix + hours + ":" + two(minutes) + ":" + two(seconds) + "." + tenths;
            if (doSeconds) return prefix + hours + ":" + two(minutes) + ":" + two(seconds);
            return prefix + hours + ":" + two(minutes);
        }
        minutes = minutes + hours * 60;
        if (doTenths) return prefix + minutes + ":" + two(seconds) + "." + tenths;
        return prefix + minutes + ":" + two(seconds);
    }

    private static String two(int v) {
        return v < 10 ? "0" + v : String.valueOf(v);
    }

    public String serializeState() {
        Seq.Encoder e = new Seq.Encoder('|');
        e.append(visible ? "1" : "0");
        for (Clock k : clocks) {
            Seq.Encoder c = new Seq.Encoder(',');
            c.append(k.side);
            c.append(String.valueOf(k.elapsed));
            c.append(String.valueOf(k.verified));
            c.append(k.ticking ? "1" : "0");
            e.append(c.getValue());
        }
        return e.getValue();
    }

    public void restoreState(String state) {
        Seq.Decoder d = new Seq.Decoder(state == null ? "" : state, '|');
        visible = "1".equals(d.nextToken("0"));
        for (Clock k : clocks) {
            String tok = d.nextToken("");
            if (tok == null || tok.isEmpty()) continue;
            Seq.Decoder cd = new Seq.Decoder(tok, ',');
            String side = cd.nextToken("");
            if (!side.isEmpty() && !side.equals(k.side)) continue;
            try {
                k.elapsed = Long.parseLong(cd.nextToken(String.valueOf(k.elapsed)));
            } catch (NumberFormatException ignored) {
            }
            try {
                k.verified = Long.parseLong(cd.nextToken(String.valueOf(k.verified)));
            } catch (NumberFormatException ignored) {
            }
            k.ticking = "1".equals(cd.nextToken(k.ticking ? "1" : "0"));
        }
    }

    /** VASSAL CLOCK command line for this control's clocks (desktop format: CLOCK\twho\tname\telapsed\tverified\tticking\trestore). */
    public List<String> encodeClockCommands(String who) {
        List<String> out = new ArrayList<>();
        String w = who == null ? "" : who;
        for (Clock k : clocks) {
            out.add(encodeClockCommand(w, k));
        }
        return out;
    }

    private String encodeClockCommand(String who, Clock k) {
        return new Seq.Encoder('\t')
            .append("CLOCK")
            .append(who == null ? "" : who)
            .append(k.side)
            .append(String.valueOf(k.elapsed))
            .append(String.valueOf(k.verified))
            .append(k.ticking ? "true" : "false")
            .append("false")
            .getValue();
    }

    /**
     * Desktop UpdateTimerCommand handshake when a CLOCK arrives over the network.
     * Returns a verification reply CLOCK line when the reporter is reporting their own
     * clock (mirrors ChessClock.UpdateTimerCommand's who.equals(name) echo), else null.
     */
    public String applyClockCommandOnline(String cmd, String mySide) {
        if (cmd == null) return null;
        Seq.Decoder d = new Seq.Decoder(cmd, '\t');
        String tag = d.nextToken("");
        if (!tag.startsWith("CLOCK")) return null;
        String who;
        String clockSide;
        if ("CLOCK".equals(tag)) {
            who = d.nextToken("");
            clockSide = d.nextToken("");
        } else {
            who = tag.substring(5);
            clockSide = d.nextToken("");
        }
        Clock target = null;
        for (Clock k : clocks) {
            if (k.side.equals(clockSide)) {
                target = k;
                break;
            }
        }
        if (target == null) return null;
        try {
            long elapsed = Long.parseLong(d.nextToken(String.valueOf(target.elapsed)));
            long verified = Long.parseLong(d.nextToken(String.valueOf(target.verified)));
            boolean ticking = d.nextBoolean(target.ticking);
            boolean restore = d.nextBoolean(false);
            if (restore) {
                // no extra state; restore merely marks a restored game report in desktop
            }
            if (elapsed < 0 && verified < 0) {
                target.elapsed = 0;
                target.verified = 0;
                target.ticking = false;
                return null;
            }
            String me = mySide == null ? "" : mySide;
            boolean reporterIsMe = !me.isEmpty() && me.equals(who);
            boolean clockIsMine = !me.isEmpty() && me.equals(target.side);
            boolean reporterRunsOwnClock = who != null && who.equals(target.side);
            if (reporterIsMe) {
                long use = verified >= 0 ? verified : elapsed;
                target.elapsed = Math.max(0L, use);
                target.verified = Math.max(0L, use);
                target.ticking = ticking;
            } else if (clockIsMine) {
                if (verified > target.elapsed) {
                    target.elapsed = Math.max(0L, verified);
                    target.verified = Math.max(0L, verified);
                } else if (verified > 0L) {
                    target.verified = verified;
                }
            } else if (reporterRunsOwnClock) {
                target.elapsed = Math.max(0L, elapsed);
                target.verified = Math.max(0L, elapsed);
                target.ticking = ticking;
                if (!me.isEmpty() && !me.equals(who)) {
                    return encodeClockCommand(me, target);
                }
            } else {
                // referee / observer reporting: treat as authoritative
                target.elapsed = Math.max(0L, elapsed);
                target.verified = Math.max(0L, Math.max(elapsed, verified));
                target.ticking = ticking;
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    public void applyClockCommand(String cmd) {
        if (cmd == null) return;
        Seq.Decoder d = new Seq.Decoder(cmd, '\t');
        String tag = d.nextToken("");
        if (!tag.startsWith("CLOCK")) return;
        String who;
        String clockSide;
        if ("CLOCK".equals(tag)) {
            // Desktop format: CLOCK \t who \t name \t ...
            who = d.nextToken("");
            clockSide = d.nextToken("");
        } else {
            // Legacy app-generated format: CLOCK<who> \t name \t ...
            who = tag.substring(5);
            clockSide = d.nextToken("");
        }
        Clock target = null;
        for (Clock k : clocks) {
            if (k.side.equals(clockSide)) {
                target = k;
                break;
            }
        }
        if (target == null) return;
        try {
            long elapsed = Long.parseLong(d.nextToken(String.valueOf(target.elapsed)));
            long verified = Long.parseLong(d.nextToken(String.valueOf(target.verified)));
            boolean ticking = d.nextBoolean(target.ticking);
            boolean restore = d.nextBoolean(false);
            if (elapsed < 0 && verified < 0) {
                target.elapsed = 0;
                target.verified = 0;
                target.ticking = false;
            } else {
                // Game started / online: a reported elapsed time is authoritative and
                // also recorded as verified, matching desktop UpdateTimerCommand's
                // noChecks path.
                target.elapsed = Math.max(0L, elapsed);
                target.verified = Math.max(0L, elapsed);
                target.ticking = ticking;
            }
        } catch (Exception ignored) {
        }
    }

    private static String attr(Element e, String key, String def) {
        String v = e.getAttribute(key);
        return v == null || v.isEmpty() ? def : v;
    }

    private static int color(String s, int def) {
        if (s == null || s.trim().isEmpty()) return def;
        String[] p = s.trim().split(",");
        if (p.length < 3) return def;
        try {
            int r = Integer.parseInt(p[0].trim());
            int g = Integer.parseInt(p[1].trim());
            int b = Integer.parseInt(p[2].trim());
            return 0xFF000000 | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static String local(Element e) {
        String t = e.getTagName();
        int i = t.lastIndexOf('.');
        return i >= 0 ? t.substring(i + 1) : t;
    }

    private static List<Element> children(Element e) {
        List<Element> out = new ArrayList<>();
        NodeList nl = e.getChildNodes();
        for (int i = 0; i < nl.getLength(); i++) {
            Node n = nl.item(i);
            if (n.getNodeType() == Node.ELEMENT_NODE) out.add((Element) n);
        }
        return out;
    }
}
