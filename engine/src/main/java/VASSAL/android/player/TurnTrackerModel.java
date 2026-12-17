package VASSAL.android.player;

import java.util.ArrayList;
import java.util.List;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Native Android port of VASSAL's TurnTracker / CounterTurnLevel / ListTurnLevel
 * state machine. The XML definition is parsed by VmodModule; a mutable copy is
 * owned by BoardView so state participates in snapshots, save/load and online sync.
 */
public class TurnTrackerModel {
    public String id = "";
    public String name = "";
    public String description = "";
    public String buttonText = "";
    public String icon = "";
    public String hotkey = "";
    public String nextHotkey = "";
    public String prevHotkey = "";
    public String tooltip = "";
    public String turnFormat = "$level1$ $level2$ $level3$ $level4$";
    public String reportFormat = "* <$PlayerId$> Turn Updated from $oldTurn$ to $newTurn$";
    public String lengthStyle = "Maximum";
    public int length = -1;
    public int plusButtonWidth = 22;
    public int turnButtonHeight = 22;
    public boolean fwdOnly = false;

    public int currentLevel = 0;
    public final List<Level> levels = new ArrayList<>();
    public final List<GlobalHotkey> hotkeys = new ArrayList<>();

    public static class GlobalHotkey {
        public String name = "";
        public String hotkey = "";
        public String match = "";
        public String reportFormat = "";
    }

    public static class Level {
        public boolean counter;
        public String name = "";
        public String propertyName = "";
        public String turnFormat = "$value$";

        // CounterTurnLevel
        public int start = 1;
        public int incr = 1;
        public boolean loop = false;
        public int loopLimit = -1;

        // ListTurnLevel
        public String[] list = new String[0];
        public boolean[] active = new boolean[0];
        public int first = 0;

        public int current = 1;
        public int currentSubLevel = 0;
        public boolean rolledOver = false;
        public boolean subLevelRolledOver = false;
        public final List<Level> children = new ArrayList<>();

        public boolean isActive() {
            if (!counter) {
                for (boolean b : active) {
                    if (b) return true;
                }
                return false;
            }
            for (Level c : children) {
                if (c.isActive()) return true;
            }
            return true;
        }

        public void findMaximumStrings(List<String> out, int depth) {
            String s = longestFormattedValue();
            if (out.size() <= depth) {
                while (out.size() <= depth) out.add("");
            }
            if (out.get(depth) == null || out.get(depth).length() < s.length()) {
                out.set(depth, s);
            }
            for (Level c : children) {
                c.findMaximumStrings(out, depth + 1);
            }
        }

        private String longestFormattedValue() {
            String v;
            if (counter) {
                v = start < 10000 ? "9999" : String.valueOf(start);
            } else {
                v = "X";
                for (String s : list) {
                    if (s != null && s.length() > v.length()) v = s;
                }
            }
            return formatTurn(turnFormat, v);
        }

        public String getValueString() {
            if (counter) {
                return String.valueOf(current);
            }
            if (current >= 0 && current < list.length) {
                return list[current] == null ? "" : list[current];
            }
            return "";
        }

        public String getTurnString() {
            return formatTurn(turnFormat, getValueString());
        }

        private String formatTurn(String fmt, String value) {
            String out = fmt == null ? "" : fmt;
            out = out.replace("$value$", value == null ? "" : value);
            if (propertyName != null && !propertyName.isEmpty()) {
                out = out.replace("$" + propertyName + "$", value == null ? "" : value);
            }
            return out;
        }

        public void reset() {
            for (Level c : children) c.reset();
            currentSubLevel = 0;
            if (counter) {
                current = start;
                rolledOver = false;
                superSetLow();
            } else {
                if (active.length != list.length) {
                    active = new boolean[list.length];
                }
                for (int i = 0; i < active.length; i++) active[i] = true;
                current = first;
                rolledOver = false;
                if ((current >= 0 && current < active.length && !active[current])
                    || (list.length == 0 && children.isEmpty())) {
                    advance();
                }
                superSetLow();
            }
        }

        private void superSetLow() {
            if (!children.isEmpty()) {
                currentSubLevel = 0;
                children.get(0).setLow();
            }
        }

        public void setLow() {
            if (counter) {
                current = start;
                rolledOver = false;
                superSetLow();
            } else {
                current = first;
                rolledOver = false;
                if ((current >= 0 && current < active.length && !active[current])
                    || (list.length == 0 && children.isEmpty())) {
                    advance();
                }
                superSetLow();
            }
        }

        public void setHigh() {
            if (counter) {
                current = loopLimit;
                rolledOver = false;
            } else {
                rolledOver = false;
                current = first;
                int highIndex = current - 1;
                if (highIndex < 0) highIndex = list.length - 1;
                if (highIndex >= 0) current = highIndex;
                if ((current >= 0 && current < active.length && !active[current])
                    || (highIndex < 0 && children.isEmpty())) {
                    retreat();
                }
            }
            if (!children.isEmpty()) {
                currentSubLevel = children.size() - 1;
                children.get(currentSubLevel).setHigh();
            }
        }

        public List<Level> getActiveChildLevels() {
            List<Level> out = new ArrayList<>();
            if (!children.isEmpty()) {
                int idx = Math.max(0, Math.min(children.size() - 1, currentSubLevel));
                Level child = children.get(idx);
                out.add(child);
                out.addAll(child.getActiveChildLevels());
            }
            return out;
        }

        private void advanceChildren() {
            rolledOver = false;
            subLevelRolledOver = false;
            if (children.isEmpty()) return;
            int initial = currentSubLevel;
            if (currentSubLevel < 0 || currentSubLevel >= children.size()) currentSubLevel = 0;
            Level sub = children.get(currentSubLevel);
            sub.advance();
            int guard = 0;
            while (sub.hasRolledOver() && guard++ < children.size() * 2 + 2) {
                currentSubLevel++;
                if (currentSubLevel >= children.size()) {
                    currentSubLevel = 0;
                    subLevelRolledOver = true;
                }
                sub = children.get(currentSubLevel);
                if (initial != currentSubLevel) {
                    sub.setLow();
                } else {
                    break;
                }
            }
        }

        private void retreatChildren() {
            rolledOver = false;
            subLevelRolledOver = false;
            if (children.isEmpty()) return;
            int initial = currentSubLevel;
            if (currentSubLevel < 0 || currentSubLevel >= children.size()) currentSubLevel = 0;
            Level sub = children.get(currentSubLevel);
            sub.retreat();
            int guard = 0;
            while (sub.hasRolledOver() && guard++ < children.size() * 2 + 2) {
                currentSubLevel--;
                if (currentSubLevel < 0) {
                    currentSubLevel = children.size() - 1;
                    subLevelRolledOver = true;
                }
                sub = children.get(currentSubLevel);
                if (initial != currentSubLevel) {
                    sub.setHigh();
                } else {
                    break;
                }
            }
        }

        public void advance() {
            if (counter) {
                advanceChildren();
                if (children.isEmpty() || subLevelRolledOver) {
                    current += incr;
                    if (loop && current > loopLimit) {
                        current = start;
                        rolledOver = true;
                    }
                }
                return;
            }
            boolean inactive = current >= 0 && current < active.length && !active[current];
            if (inactive) {
                if (!children.isEmpty()) {
                    Level sub = children.get(Math.max(0, Math.min(children.size() - 1, currentSubLevel)));
                    sub.reset();
                }
            } else {
                advanceChildren();
            }
            if (children.isEmpty() || inactive || subLevelRolledOver) {
                boolean done = false;
                int guard = 0;
                while (!done && guard++ <= list.length + 1) {
                    current++;
                    if (current >= list.length) current = 0;
                    if (current == first) rolledOver = true;
                    done = current >= 0 && current < active.length && active[current];
                }
                if (!done) rolledOver = true;
            }
        }

        public void retreat() {
            if (counter) {
                retreatChildren();
                int oldCurrent = current;
                if (children.isEmpty() || subLevelRolledOver) {
                    current -= incr;
                    if (loop && oldCurrent <= start) {
                        current = loopLimit;
                        rolledOver = true;
                    }
                }
                return;
            }
            boolean inactive = current >= 0 && current < active.length && !active[current];
            if (inactive) {
                if (!children.isEmpty()) {
                    Level sub = children.get(Math.max(0, Math.min(children.size() - 1, currentSubLevel)));
                    sub.setHigh();
                }
            } else {
                retreatChildren();
            }
            if (children.isEmpty() || inactive || subLevelRolledOver) {
                boolean done = false;
                int guard = 0;
                while (!done && guard++ <= list.length + 1) {
                    if (current == first) rolledOver = true;
                    current--;
                    if (current < 0 || current > list.length - 1) current = list.length - 1;
                    done = current >= 0 && current < active.length && active[current];
                }
                if (!done) rolledOver = true;
            }
        }

        public boolean hasRolledOver() {
            return rolledOver;
        }

        public String getState() {
            Seq.Encoder se = new Seq.Encoder(';');
            se.append(String.valueOf(current));
            se.append(String.valueOf(currentSubLevel));
            if (counter) {
                se.append(loop ? "true" : "false");
                se.append(String.valueOf(loopLimit));
            } else {
                se.append(String.valueOf(first));
                Seq.Encoder arr = new Seq.Encoder(',');
                for (int i = 0; i < active.length; i++) {
                    arr.append(active[i] ? "true" : "false");
                }
                se.append(arr.getValue());
            }
            for (Level c : children) {
                se.append(c.getState());
            }
            return se.getValue();
        }

        public void setState(String code) {
            Seq.Decoder sd = new Seq.Decoder(code == null ? "" : code, ';');
            current = sd.nextInt(start);
            currentSubLevel = sd.nextInt(0);
            if (counter) {
                loop = sd.nextBoolean(loop);
                loopLimit = sd.nextInt(loopLimit);
            } else {
                first = sd.nextInt(0);
                String[] sa = sd.nextStringArray(0);
                active = new boolean[list.length];
                for (int i = 0; i < active.length; i++) active[i] = true;
                int l = Math.min(sa.length, active.length);
                for (int i = 0; i < l; i++) active[i] = "true".equals(sa[i]);
            }
            for (Level c : children) {
                c.setState(sd.nextToken(""));
            }
        }

        public void setCurrentValue(String value) {
            if (counter) {
                try {
                    current = Integer.parseInt(value == null ? "" : value.trim());
                } catch (NumberFormatException ignored) {
                }
            } else {
                for (int i = 0; i < list.length; i++) {
                    if (list[i].equals(value)) {
                        current = i;
                        break;
                    }
                }
            }
        }
    }

    public static TurnTrackerModel parse(Element e) {
        TurnTrackerModel m = new TurnTrackerModel();
        m.id = attr(e, "id", "");
        m.name = attr(e, "name", "");
        m.description = attr(e, "description", "");
        m.buttonText = attr(e, "buttonText", "");
        if (m.buttonText.isEmpty()) m.buttonText = attr(e, "text", "");
        m.icon = attr(e, "icon", "");
        m.hotkey = attr(e, "hotkey", "");
        m.nextHotkey = attr(e, "nexthotkey", "");
        m.prevHotkey = attr(e, "prevhotkey", "");
        m.turnFormat = attr(e, "turnFormat", m.turnFormat);
        m.reportFormat = attr(e, "reportFormat", m.reportFormat);
        m.tooltip = attr(e, "tooltip", "");
        m.lengthStyle = attr(e, "lengthStyle", "Maximum");
        m.length = intAttr(e, "length", -1);
        m.plusButtonWidth = intAttr(e, "plusButtonSize", 22);
        m.turnButtonHeight = intAttr(e, "turnButtonHeight", 22);
        m.fwdOnly = "true".equalsIgnoreCase(e.getAttribute("fwdOnly"));
        for (Element c : children(e)) {
            String t = local(c);
            if ("CounterTurnLevel".equals(t) || "ListTurnLevel".equals(t)) {
                m.levels.add(parseLevel(c));
            } else if ("TurnGlobalHotkey".equals(t)) {
                GlobalHotkey h = new GlobalHotkey();
                h.name = attr(c, "name", "");
                h.hotkey = attr(c, "hotkey", "");
                h.match = attr(c, "match", "");
                h.reportFormat = attr(c, "reportFormat", "");
                m.hotkeys.add(h);
            }
        }
        return m;
    }

    private static Level parseLevel(Element e) {
        Level l = new Level();
        String tag = local(e);
        l.counter = "CounterTurnLevel".equals(tag);
        l.name = attr(e, "name", "");
        l.propertyName = attr(e, "property", "");
        l.turnFormat = attr(e, "turnFormat", "$value$");
        if (l.counter) {
            l.start = intAttr(e, "start", 1);
            l.current = l.start;
            l.incr = intAttr(e, "incr", 1);
            l.loop = "true".equalsIgnoreCase(e.getAttribute("loop"));
            l.loopLimit = intAttr(e, "loopLimit", -1);
            if (l.loop && l.loopLimit < l.start) l.loopLimit = l.start;
        } else {
            String ls = attr(e, "list", "");
            List<String> items = Seq.split(ls, ',');
            l.list = items.toArray(new String[0]);
            l.active = new boolean[l.list.length];
            for (int i = 0; i < l.active.length; i++) l.active[i] = true;
            l.current = 0;
        }
        for (Element c : children(e)) {
            String t = local(c);
            if ("CounterTurnLevel".equals(t) || "ListTurnLevel".equals(t)) {
                l.children.add(parseLevel(c));
            }
        }
        return l;
    }

    public TurnTrackerModel copy() {
        TurnTrackerModel m = new TurnTrackerModel();
        m.id = id; m.name = name; m.description = description; m.buttonText = buttonText;
        m.icon = icon; m.hotkey = hotkey; m.nextHotkey = nextHotkey; m.prevHotkey = prevHotkey;
        m.tooltip = tooltip; m.turnFormat = turnFormat; m.reportFormat = reportFormat;
        m.lengthStyle = lengthStyle; m.length = length; m.plusButtonWidth = plusButtonWidth;
        m.turnButtonHeight = turnButtonHeight; m.fwdOnly = fwdOnly; m.currentLevel = currentLevel;
        for (Level l : levels) m.levels.add(copyLevel(l));
        for (GlobalHotkey h : hotkeys) {
            GlobalHotkey c = new GlobalHotkey();
            c.name = h.name; c.hotkey = h.hotkey; c.match = h.match; c.reportFormat = h.reportFormat;
            m.hotkeys.add(c);
        }
        return m;
    }

    private static Level copyLevel(Level l) {
        Level c = new Level();
        c.counter = l.counter; c.name = l.name; c.propertyName = l.propertyName; c.turnFormat = l.turnFormat;
        c.start = l.start; c.incr = l.incr; c.loop = l.loop; c.loopLimit = l.loopLimit;
        c.list = l.list.clone(); c.active = l.active.clone(); c.first = l.first;
        c.current = l.current; c.currentSubLevel = l.currentSubLevel;
        c.rolledOver = l.rolledOver; c.subLevelRolledOver = l.subLevelRolledOver;
        for (Level child : l.children) c.children.add(copyLevel(child));
        return c;
    }

    public void reset() {
        for (Level l : levels) l.reset();
        currentLevel = 0;
    }

    public List<Level> getActiveChildLevels() {
        List<Level> out = new ArrayList<>();
        if (levels.isEmpty()) return out;
        if (currentLevel < 0 || currentLevel >= levels.size()) currentLevel = 0;
        Level l = levels.get(currentLevel);
        out.add(l);
        out.addAll(l.getActiveChildLevels());
        return out;
    }

    public String getTurnString() {
        List<Level> active = getActiveChildLevels();
        String out = turnFormat == null ? "" : turnFormat;
        for (int i = 0; i < 15; i++) {
            String v = i < active.size() ? active.get(i).getTurnString() : "";
            out = out.replace("$level" + (i + 1) + "$", v);
        }
        return out;
    }

    public void next() {
        if (levels.isEmpty()) return;
        if (currentLevel < 0 || currentLevel >= levels.size()) currentLevel = 0;
        Level level = levels.get(currentLevel);
        int initial = currentLevel;
        level.advance();
        int guard = 0;
        while (level.hasRolledOver() && guard++ < levels.size() * 2 + 2) {
            currentLevel++;
            if (currentLevel >= levels.size()) currentLevel = 0;
            level = levels.get(currentLevel);
            if (initial != currentLevel) {
                level.setLow();
            } else {
                break;
            }
        }
    }

    public void prev() {
        if (levels.isEmpty()) return;
        if (currentLevel < 0 || currentLevel >= levels.size()) currentLevel = 0;
        Level level = levels.get(currentLevel);
        int initial = currentLevel;
        level.retreat();
        int guard = 0;
        while (level.hasRolledOver() && guard++ < levels.size() * 2 + 2) {
            currentLevel--;
            if (currentLevel < 0) currentLevel = levels.size() - 1;
            level = levels.get(currentLevel);
            if (initial != currentLevel) {
                level.setHigh();
            } else {
                break;
            }
        }
    }

    public String getState() {
        Seq.Encoder se = new Seq.Encoder('|');
        se.append(String.valueOf(currentLevel));
        for (Level l : levels) se.append(l.getState());
        return se.getValue();
    }

    public void setState(String state) {
        Seq.Decoder sd = new Seq.Decoder(state == null ? "" : state, '|');
        currentLevel = sd.nextInt(0);
        for (Level l : levels) l.setState(sd.nextToken(""));
    }

    public void setCurrentLevel(int index) {
        if (index >= 0 && index < levels.size()) currentLevel = index;
    }

    public void setValue(String value) {
        if (levels.isEmpty()) return;
        if (currentLevel < 0 || currentLevel >= levels.size()) currentLevel = 0;
        levels.get(currentLevel).setCurrentValue(value);
    }

    public void setActiveValues(java.util.List<String> values) {
        if (values == null) return;
        List<Level> chain = getActiveChildLevels();
        for (int i = 0; i < chain.size() && i < values.size(); i++) {
            String v = values.get(i);
            if (v != null) chain.get(i).setCurrentValue(v.trim());
        }
    }

    public String getLevelProperty(String key) {
        if (key != null && name != null) {
            if (key.equals(name + "_command")) return "Set";
            if (key.equals(name + "_value")) return getTurnString();
        }
        for (Level l : levels) {
            String v = findLevelProperty(l, key);
            if (v != null) return v;
        }
        return null;
    }

    private static String findLevelProperty(Level l, String key) {
        if (key == null) return null;
        if (l.propertyName != null && !l.propertyName.isEmpty() && key.equals(l.propertyName)) {
            return l.getValueString();
        }
        for (Level c : l.children) {
            String v = findLevelProperty(c, key);
            if (v != null) return v;
        }
        return null;
    }

    public void collectLevelProperties(java.util.Map<String, String> out) {
        if (out == null) return;
        for (Level l : levels) collectLevelProperties(l, out);
        if (name != null && !name.isEmpty()) {
            out.put(name + "_value", getTurnString());
            out.put(name + "_command", "Set");
        }
    }

    private static void collectLevelProperties(Level l, java.util.Map<String, String> out) {
        if (l.propertyName != null && !l.propertyName.isEmpty()) {
            out.put(l.propertyName, l.getValueString());
        }
        for (Level c : l.children) collectLevelProperties(c, out);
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

    private static String attr(Element e, String key, String def) {
        String v = e.getAttribute(key);
        return v == null || v.isEmpty() ? def : v;
    }

    private static int intAttr(Element e, String key, int def) {
        String v = e.getAttribute(key);
        if (v == null || v.trim().isEmpty()) return def;
        try {
            return Integer.parseInt(v.trim());
        } catch (NumberFormatException ex) {
            return def;
        }
    }
}
