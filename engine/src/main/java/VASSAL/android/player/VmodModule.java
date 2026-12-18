package VASSAL.android.player;

import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Lightweight VASSAL module (.vmod) reader for the native Android player.
 */
public class VmodModule {
    public static class ZoneInfo {
        public String name = "";
        public float[] path;
        public float cx;
        public float cy;
        public boolean useHighlight;
        public String highlightProperty = "";
        public String locationFormat = "$name$";
        /** OCS zone kinds: 0 normal, 1 OcsHexZone, 2 OcsSideZone, 3 OcsAirZone, 4 OcsAirZoneKorea. */
        public int ocsZoneKind;
        public String ocsHex = "";
        public String ocsSideName = "";
        public final List<String> ocsEntryPoints = new ArrayList<>();
        public final Map<String, String> properties = new LinkedHashMap<>();
    }

    /** ZonedGrid ZoneHighlight definition (fill/border stripe styles, image, opacity). */
    public static class ZoneHighlightDef {
        public String name = "";
        public int color = 0x80FF0000;
        public boolean hasColor = true;
        public String coverage = "Entire Zone";
        public int width = 1;
        public String style = "Plain";
        public String image = "";
        public int opacity = 100;
    }

    /** One BoardPicker slot entry from the module's default setup string. */
    public static class BoardPick {
        public String name = "";
        public boolean reversed;
        public int col;
        public int row;
    }

    public static class BoardDef {
        public String name = "";
        /** Translated display name (VASSAL localizedConfigureName); name stays the internal id. */
        public String localizedName = "";
        public String displayName() {
            return localizedName == null || localizedName.isEmpty() ? name : localizedName;
        }
        public String image = "";
        public boolean reversible;
        /** Reversed orientation from BoardPicker setup (/rev) or board state. */
        public boolean reversed;
        /** BoardPicker grid slot (column,row); -1 col means unset (default sequential). */
        public int col = -1;
        public int row = 0;
        /** Fixed board size attributes used when image is absent. */
        public int width;
        public int height;
        public final List<GridArea> zones = new ArrayList<>();
        public final List<ZoneInfo> zoneInfos = new ArrayList<>();
        public final Map<String, ZoneHighlightDef> zoneHighlights = new LinkedHashMap<>();
        public boolean hasZoneHighlighter;
        public GridArea backgroundGrid;
        /** OCS SetupBoard display board (text lines drawn over the board image). */
        public boolean setupBoard;
        public int setupPieceWidth = 100;
        public int setupPieceHeight = 100;
        public static class SetupLine {
            public String text = "";
            public int font;
            public int height = 32;
            public int y = 24;
            public int width = 500;
        }
        public final List<SetupLine> setupLines = new ArrayList<>();
    }

    public static class SetupPiece {
        public float x;
        public float y;
        public String location = "";
        public boolean useGridLocation;
        public String boardName = "";
        public String entryName = "";
        public String pieceDef = "";
        public String deckId = "";
        public String deckName = "";
        public boolean deckFaceDown;
    }

    public static class InventoryDef {
        public String name = "Inventory";
        public String buttonText = "Inventory";
        public String tooltip = "";
        public String icon = "/images/inventory.gif";
        public String hotkey = "";
        public String include = "";
        public final List<String> groupBy = new ArrayList<>();
        public String nonLeafFormat = "$PropertyValue$";
        public String leafFormat = "$PieceName$";
        public boolean sortPieces = true;
        public String sortFormat = "$PieceName$";
        public String sorting = "alpha";
        public boolean foldersOnly;
        public boolean drawPieces = true;
        public boolean zoomOn;
        public float pieceZoom = 0.25f;
        public float pieceZoom2 = 0.33f;
        public float pieceZoom3 = 0.40f;
        public final List<String> sides = new ArrayList<>();
        public String launchFunction = "functionHide";
        public String refreshHotkey = "";
        public boolean showMenu;
        public boolean centerOnPiece = true;
        public boolean forwardKeystroke;
        /** avl.AvlInventory specialized special-VP/territory/graveyard summary. */
        public boolean avlStats;
        public String destination = "Chat Window";
        public boolean incAllMaps = true;
        public String mapList = "";
        public String total = "";
    }

    public static class FlareDef {
        public String id = "Flare0";
        public String name = "Flare";
        public String description = "";
        public String key = "keyAlt";
        public int color = 0xFFFF0000;
        public int circleSize = 100;
        public boolean circleScale = true;
        public int pulses = 6;
        public double pulsesPerSec = 3.0;
        public String reportFormat = "";
        public boolean noAnimation;
    }

    /** pmeier82.vassal.LocationHighlighter (custom map component). */
    public static class LocationHighlighterDef {
        public int color = 0xFFFF0000;
        public int duration = 2000;
        public int radius = 60;
        public int thickness = 3;
    }

    /** PBU.LookAt (custom map component). */
    public static class LookAtDef {
        public int size = 100;
        public int color = 0xFFFF0000;
        public int duration = 2000;
    }

    public static class MapButtonDef {
        public String type = "";
        public String buttonText = "";
        public String tooltip = "";
        public String icon = "";
        public String hotkey = "";
        public String keyCommand = "";
        public String filter = "";
        public String property = "";
        public String propValue = "";
        public String condition = "";
        public String reportFormat = "";
        public boolean singleMap = true;
        public String moveCameraMode = "L";
        public String zoom = "";
        public String boardName = "";
        public String xPos = "0";
        public String yPos = "0";
        public String zoneName = "";
        public String gridLocation = "";
        public String regionName = "";
        public String propertyFilter = "";
        public String xOffset = "0";
        public String yOffset = "0";
        public String target = "";
    }

    public static class LosThreadDef {
        public String id = "";
        public String name = "LOS";
        public String label = "LOS";
        public String tooltip = "";
        public String icon = "/images/thread.gif";
        public String hotkey = "";
        public String report = "* $FromLocation$ to $ToLocation$: $Range$";
        public String persistence = "Ctrl-Click & Drag";
        public String persistentIcon = "/images/thread.gif";
        public String global = "Always";
        public boolean snapStart;
        public boolean snapEnd;
        public boolean drawRange;
        public int rangeScale;
        public String rangeRounding = "Nearest whole number";
        public boolean hideCounters;
        public int hideOpacity = 0;
        public int losThickness = 1;
        public int threadColor = 0xFF000000;
        public int rangeFg = 0xFFFFFFFF;
        public int rangeBg = 0xFF000000;
    }

    public static class CounterDetailDef {
        public String version = "";
        public boolean showGraph = true;
        public boolean showGraphSingle;
        public boolean showText;
        public boolean showTextSingle;
        public int minDisplayPieces = 2;
        public String hotkey = "";
        public int delay = 700;
        public String propertyFilter = "";
        public boolean showDeck;
        public int showNumberFromDeck = 1;
        public boolean showDeckMasked;
        public boolean showMoveSelected;
        public boolean showNoStack;
        public boolean showNonMovable;
        public boolean showOverlap;
        public boolean unrotatePieces;
        public String display = "from top-most layer only";
        public final List<String> layerList = new ArrayList<>();
        public String summaryReportFormat = "$LocationName$";
        public String counterReportFormat = "";
        public String emptyHexReportFormat = "$LocationName$";
        public String showTerrainBeneath = "never";
        public int showTerrainWidth = 150;
        public int showTerrainHeight = 150;
        public double showTerrainZoom = 1.0;
        public boolean showTerrainSnappy = true;
        public String showTerrainText = "$LocationName$";
        public int fgColor = 0xFF000000;
        public int bgColor = 0x00000000;
        public boolean bgColorSet;
        public int borderColor = 0xFF000000;
        public int fontSize = 9;
        public int extraTextPadding;
        public int borderWidth;
        public int borderThickness = 2;
        public int borderInnerThickness = 2;
        public boolean centerText;
        public boolean centerAll;
        public boolean combineCounterSummary;
        public boolean onlyShowFirstSummary;
        public int verticalOffset;
        public int verticalTopText = 5;
        public int verticalBottomText = 10;
        public boolean stretchWidthSummary;
        public boolean stretchWidthPieces;
        public double zoomLevel = 1.0;
        public double graphicsZoom = 1.0;
        public boolean centerPiecesVertically;
        public boolean showOnlyTopOfStack;
        public boolean enableHTML;
        public boolean stopAfterShowing;
    }

    public static class MapShaderDef {
        public String name = "MapShader";
        public boolean alwaysOn;
        public boolean startsOn;
        public String buttonText = "";
        public String tooltip = "";
        public String icon = "/images/shading.gif";
        public String hotkey = "";
        public boolean addToMapToolbar;
        public String boards = "Yes";
        public final List<String> boardList = new ArrayList<>();
        public String type = "Foreground"; // Foreground | Background
        public boolean drawOver;
        public String pattern = "25%";
        public int color = 0xFF000000;
        public String image = "";
        public boolean scaleImage;
        public int opacity = 100;
        public boolean border;
        public int borderColor = 0xFF000000;
        public int borderWidth = 1;
        public int borderOpacity = 100;
        public boolean visible;
        /** terrain.TerrainMapShader custom rules (AVL supply/movement/strategic...). */
        public String rulesClass = "";
        public String rulesParams = "";
        public boolean terrainShader;
        /** Live TerrainMapAreaOfEffect decorator state (not serialized). */
        public transient GPiece decoratorPiece;
        public transient Trait decoratorTrait;
        /** RsrMapShader shaded hex keys (not serialized). */
        public transient java.util.Set<Long> rsrHexes;

        public void reset() { visible = alwaysOn || startsOn; }
        public void toggle() { visible = !visible; }
    }

    public static class LayeredPieceCollectionDef {
        public String property = "";
        public final List<String> layerOrder = new ArrayList<>();
        public String description = "";
    }

    public static class LayerControlDef {
        public String name = "";
        public String buttonText = "Layer Control";
        public String tooltip = "";
        public String icon = "";
        public String hotkey = "";
        public String command = "Reset All Layers";
        public boolean skip = true;
        public final List<String> layers = new ArrayList<>();
        public String description = "";
    }

    public static class SelectionHighlighterDef {
        public String name = "";
        public String match = "";
        public int color = 0xFFFF0000;
        public int thickness = 3;
        public boolean useImage;
        public String image = "";
        public int xoffset;
        public int yoffset;
    }

    public static class GlobalMapDef {
        public String tooltip = "";
        public String buttonText = "Overview";
        public String icon = "/images/overview.gif";
        public String hotkey = "";
        public double scale = 0.19444444;
        public int color = 0xFF000000;
    }

    public static class MapDef {
        public String name = "";
        /** Translated display name (VASSAL localizedConfigureName); name stays the internal id. */
        public String localizedName = "";
        public String displayName() {
            return localizedName == null || localizedName.isEmpty() ? name : localizedName;
        }
        public String fileName = "";
        public int backgroundColor = 0xFFFFFFFF;
        public String buttonName = "";
        public String buttonTooltip = "";
        public String buttonIcon = "";
        public String buttonHotkey = "";
        public boolean launch;
        public boolean embedded;
        public String markMovedOption = "Always";
        /** Map-level NamedKeyStroke applied to every piece after it is moved on this map. */
        public String moveKey = "";
        /** Map built-in "mark all pieces unmoved" launch button/hotkey/report. */
        public String markUnmovedHotkey = "";
        public String markUnmovedReport = "";
        public String markUnmovedText = "";
        public String markUnmovedIcon = "";
        public String markUnmovedTooltip = "";
        public String showKey = "";
        public String hideKey = "";
        public int edgeWidth;
        public int edgeHeight;
        public String moveWithinFormat = "";
        public String moveToFormat = "";
        public String createFormat = "";
        public String changeFormat = "$message$";
        public String changeProperty = "";
        public boolean suppressAuto;
        public boolean onlyReportChangedLocation;
        public boolean highlightLastMoved;
        public int highlightLastMovedColor = 0xFFFF0000;
        public int highlightLastMovedThickness = 2;
        public int selectionColor = 0xFFFFD54F;
        public int selectionThickness = 2;
        public boolean privateMap;
        public boolean playerHand;
        /** Map attribute allowMultiple: BoardPicker may place more than one board. */
        public boolean allowMultiple;
        /** True when the module has no default BoardPicker setup and offers multiple boards. */
        public boolean boardSelectionNeeded;
        /** OCS MapOverride: multiple player views / view restrictions enabled. */
        public boolean viewsEnabled;
        public static class OcsView {
            public String name = "Main";
            public String owner;
            public boolean hasHere;
            public int x, y, w, h;
            public double lastZoom = 1.0;
            public boolean hasLast;
            public int lastX, lastY;
            public double startZoom = 1.0;
            public boolean hasInitial;
            public int initX, initY;
        }
        public final List<OcsView> ocsViews = new ArrayList<>();
        public int ocsActiveView = 0;
        public double ocsDefaultZoom = 1.0;
        public boolean privateVisibleToAll;
        public String useBoards = "";
        public final List<String> privateSides = new ArrayList<>();
        public int exSepX = 6;
        public int exSepY = 18;
        public int unexSepX = 2;
        public int unexSepY = 4;
        public int handSepX = 12;
        /** All Board definitions declared by the BoardPicker (not all are active). */
        public final List<BoardDef> possibleBoards = new ArrayList<>();
        /** Parsed default BoardPicker setup entries (empty when no default setup exists). */
        public final List<BoardPick> boardPickerSetup = new ArrayList<>();
        /** Active boards selected for this map in BoardPicker slot order. */
        public final List<BoardDef> boards = new ArrayList<>();
        public final List<SetupPiece> setupPieces = new ArrayList<>();
        public final List<CounterDetailDef> counterDetailViewers = new ArrayList<>();
        public final List<LosThreadDef> losThreads = new ArrayList<>();
        public final List<MapButtonDef> mapButtons = new ArrayList<>();
        public final List<FlareDef> flares = new ArrayList<>();
        public final List<MapShaderDef> mapShaders = new ArrayList<>();
        public final List<LayerControlDef> layerControls = new ArrayList<>();
        public final List<SelectionHighlighterDef> selectionHighlighters = new ArrayList<>();
        public LayeredPieceCollectionDef layeredCollection;
        public GlobalMapDef globalMap;
        public LocationHighlighterDef locationHighlighter;
        public LookAtDef lookAt;

        public boolean isPrivateAccessible(String side) {
            if (!privateMap) return true;
            if (side == null || side.isEmpty()) return false;
            for (String owner : privateSides) {
                if (side.equals(owner)) return true;
            }
            return false;
        }

        public boolean isPrivateVisible(String side) {
            return !privateMap || privateVisibleToAll || isPrivateAccessible(side);
        }

        public boolean isPrivateReadOnly(String side) {
            return privateMap && !isPrivateAccessible(side);
        }
    }

    public static class DeckCommandDef {
        public String type = "globalkey"; // globalkey | send | sort
        public String name = "";
        public String localizedName = "";
        public String description = "";
        public String displayName() {
            if (menuText != null && !menuText.isEmpty()) return menuText;
            return localizedName == null || localizedName.isEmpty() ? name : localizedName;
        }
        public String hotkey = "";
        public String reportFormat = "";
        // DeckGlobalKeyCommand
        public String filter = "";
        public String deckCount = "-1";
        public boolean reportSingle = true;
        public boolean suppressSounds;
        public String parameters = "";
        // DeckSendKeyCommand
        public String menuText = "";
        public boolean variableDeck;
        public String targetDeck = "";
        public String deckExpression = "{}";
        public boolean sendMatching;
        public String matchExpression = "{}";
        public boolean limitTotal;
        public String limitExpression = "{}";
        public boolean stop;
        public String stopExpression = "{}";
        public boolean stopInclude;
        public boolean applyOnMove;
        // DeckSortKeyCommand
        public String sortParameters = "";
    }

    public static class DrawPileDef {
        public String name = "";
        /** Translated display name (VASSAL localizedDeckName); name stays the internal id. */
        public String localizedName = "";
        public String displayName() {
            return localizedName == null || localizedName.isEmpty() ? name : localizedName;
        }
        public String mapName = "";
        public String owningBoard = "";
        public float x;
        public float y;
        public float width = 40f;
        public float height = 40f;
        public String faceDown = "Always";
        // Full DrawPile/Deck configuration (mirrors Deck defaults in VASSAL 3.8.5).
        public boolean drawOutline = true;
        public String outlineColor = "0,0,0";
        public boolean allowMultiple;
        public boolean allowSelect;
        public boolean drawFaceUp;
        public boolean reversible;
        public boolean persistable;
        public String selectDisplayProperty = "$BasicName$";
        public String selectSortProperty = "";
        public boolean restrictOption;
        public String restrictExpression = "";
        public boolean restrictAccess;
        public String[] owners = new String[0];
        public int maxStack = 10;
        public boolean expressionCounting;
        public String[] countExpressions = new String[0];
        public String[] globalCommands = new String[0];
        public boolean hotkeyOnEmpty;
        public String emptyHotkey = "";
        public String shuffleOption = "Always";
        public String shuffleCommand = "Shuffle";
        public String shuffleMsgFormat = "";
        public String shuffleKey = "";
        public String reverseCommand = "Reverse";
        public String reverseMsgFormat = "";
        public String reverseKey = "";
        public String faceDownMsgFormat = "";
        public String faceUpMsgFormat = "";
        public String faceUpMessage = "Face up";
        public String faceDownMessage = "Face down";
        public String drawMultipleMessage = "Draw multiple cards";
        public String drawSpecificMessage = "Draw specific cards";
        public String faceUpKey = "";
        public String faceDownKey = "";
        public String faceFlipKey = "";
        public String saveMessage = "Save Deck";
        public String saveKey = "";
        public String saveReport = "Deck Saved";
        public String loadMessage = "Load Deck";
        public String loadKey = "";
        public String loadReport = "Deck Loaded";
        public boolean reshufflable;
        public String reshuffleCommand = "";
        public String reshuffleTarget = "";
        public String reshuffleMsgFormat = "";
        public String reshuffleKey = "";
        public String description = "";
        public final List<DeckCommandDef> deckCommands = new ArrayList<>();

        /** Encode exactly like VASSAL's Deck.getType() so desktop clients can parse it. */
        public String deckType() {
            Seq.Encoder e = new Seq.Encoder(';');
            e.append(drawOutline)
                .append(outlineColor == null ? "0,0,0" : outlineColor)
                .append(String.valueOf(Math.round(width)))
                .append(String.valueOf(Math.round(height)))
                .append(faceDown == null || faceDown.isEmpty() ? "Always" : faceDown)
                .append(shuffleOption == null || shuffleOption.isEmpty() ? "Always" : shuffleOption)
                .append(allowMultiple)
                .append(allowSelect)
                .append(reversible)
                .append(reshuffleCommand)
                .append(reshuffleTarget)
                .append(reshuffleMsgFormat)
                .append(name)
                .append(shuffleMsgFormat)
                .append(reverseMsgFormat)
                .append(faceDownMsgFormat)
                .append(drawFaceUp)
                .append(persistable)
                .append(shuffleKey)
                .append(reshuffleKey)
                .append(maxStack)
                .append(arrayToken(countExpressions))
                .append(expressionCounting)
                .append(arrayToken(globalCommands))
                .append(hotkeyOnEmpty)
                .append(emptyHotkey)
                .append(selectDisplayProperty)
                .append(selectSortProperty)
                .append(restrictOption)
                .append(restrictExpression)
                .append(shuffleCommand)
                .append(reverseCommand)
                .append(reverseKey)
                .append(drawMultipleMessage)
                .append(drawSpecificMessage)
                .append(faceUpMessage)
                .append(faceDownMessage)
                .append(faceUpKey)
                .append(faceUpMsgFormat)
                .append(faceFlipKey)
                .append(faceDownKey)
                .append(saveMessage)
                .append(saveKey)
                .append(saveReport)
                .append(loadMessage)
                .append(loadKey)
                .append(loadReport)
                .append(restrictAccess)
                .append(arrayToken(owners));
            return "deck;" + e.getValue();
        }

        public static DrawPileDef fromDeckType(String type) {
            if (type == null || !type.startsWith("deck;")) return null;
            DrawPileDef d = new DrawPileDef();
            Seq.Decoder t = new Seq.Decoder(type.substring(5), ';');
            d.drawOutline = "true".equals(t.nextToken("true"));
            d.outlineColor = t.nextToken("0,0,0");
            d.width = parseDeckFloat(t.nextToken("40"), 40f);
            d.height = parseDeckFloat(t.nextToken("40"), 40f);
            d.faceDown = t.nextToken("Always");
            d.shuffleOption = t.nextToken("Always");
            d.allowMultiple = "true".equals(t.nextToken("true"));
            d.allowSelect = "true".equals(t.nextToken("true"));
            d.reversible = "true".equals(t.nextToken("true"));
            d.reshuffleCommand = t.nextToken("");
            d.reshuffleTarget = t.nextToken("");
            d.reshuffleMsgFormat = t.nextToken("");
            d.name = t.nextToken("");
            d.shuffleMsgFormat = t.nextToken("");
            d.reverseMsgFormat = t.nextToken("");
            d.faceDownMsgFormat = t.nextToken("");
            d.drawFaceUp = "true".equals(t.nextToken("false"));
            d.persistable = "true".equals(t.nextToken("false"));
            d.shuffleKey = t.nextToken("");
            d.reshuffleKey = t.nextToken("");
            d.maxStack = (int) parseDeckFloat(t.nextToken("10"), 10f);
            d.countExpressions = splitDeckArray(t.nextToken(""));
            d.expressionCounting = "true".equals(t.nextToken("false"));
            d.globalCommands = splitDeckArray(t.nextToken(""));
            d.hotkeyOnEmpty = "true".equals(t.nextToken("false"));
            d.emptyHotkey = t.nextToken("");
            d.selectDisplayProperty = t.nextToken("$BasicName$");
            d.selectSortProperty = t.nextToken("");
            d.restrictOption = "true".equals(t.nextToken("false"));
            d.restrictExpression = t.nextToken("");
            d.shuffleCommand = t.nextToken("Shuffle");
            d.reverseCommand = t.nextToken("Reverse");
            d.reverseKey = t.nextToken("");
            d.drawMultipleMessage = t.nextToken("Draw multiple cards");
            d.drawSpecificMessage = t.nextToken("Draw specific cards");
            d.faceUpMessage = t.nextToken("Face up");
            d.faceDownMessage = t.nextToken("Face down");
            d.faceUpKey = t.nextToken("");
            d.faceUpMsgFormat = t.nextToken("");
            d.faceFlipKey = t.nextToken("");
            d.faceDownKey = t.nextToken("");
            d.saveMessage = t.nextToken("Save Deck");
            d.saveKey = t.nextToken("");
            d.saveReport = t.nextToken("Deck Saved");
            d.loadMessage = t.nextToken("Load Deck");
            d.loadKey = t.nextToken("");
            d.loadReport = t.nextToken("Deck Loaded");
            d.restrictAccess = "true".equals(t.nextToken("false"));
            d.owners = splitDeckArray(t.nextToken(""));
            return d;
        }

        private static float parseDeckFloat(String s, float def) {
            try {
                return Float.parseFloat(s.trim());
            } catch (Exception e) {
                return def;
            }
        }

        private static String[] splitDeckArray(String s) {
            if (s == null || s.isEmpty()) return new String[0];
            List<String> l = Seq.split(s, ',');
            return l.toArray(new String[0]);
        }

        private static String arrayToken(String[] arr) {
            if (arr == null || arr.length == 0) return "";
            Seq.Encoder e = new Seq.Encoder(',');
            for (String s : arr) e.append(s == null ? "" : s);
            return e.getValue();
        }
    }

    public static class ChartDef {
        public String chartName = "";
        public String localizedName = "";
        public String fileName = "";
        public boolean html;
        public String displayName() {
            return localizedName == null || localizedName.isEmpty() ? chartName : localizedName;
        }
    }

    public static class WindowItem {
        /** "chart" (image), "html" (HtmlChart), or "map" (embedded WidgetMap). */
        public String kind = "chart";
        public String label = "";
        public String mapName = "";
        public ChartDef chart;
    }

    public static class ModuleWindowDef {
        public String type = "";
        public String name = "";
        public String localizedName = "";
        public String text = "";
        public String tooltip = "";
        public String icon = "";
        public final List<WindowItem> items = new ArrayList<>();
        public final List<ChartDef> charts = new ArrayList<>();
        public String displayName() {
            return localizedName == null || localizedName.isEmpty() ? name : localizedName;
        }
        public String displayText() {
            if (text != null && !text.isEmpty()) return text;
            return displayName();
        }
    }

    public static class PredefinedSetupDef {
        public String name = "";
        public String localizedName = "";
        public String file = "";
        public boolean useFile;
        public boolean isMenu;
        public String description = "";
        public PredefinedSetupDef parent;
        public final List<PredefinedSetupDef> children = new ArrayList<>();
        public String displayName() {
            return localizedName == null || localizedName.isEmpty() ? name : localizedName;
        }
    }
    private PredefinedSetupDef currentSetupMenu;

    public static class StartupCommandDef {
        public String name = "";
        public String hotkey = "";
        public String buttonHotkey = "";
        public String filter = "";
        public String reportFormat = "";
        public boolean reportSingle = true;
        public boolean suppressSounds;
        public String parameters = "";
        public String whenToApply = "everyLaunchOfSession";
        public String globalHotkey = "";
        public String hotkeyOrKeyCommand = "sendKeyCommand";
        public String target = "";
    }
    public final List<StartupCommandDef> startupCommands = new ArrayList<>();

    public static class SpecialDieFaceDef {
        public String text = "";
        public int value;
        public String icon = "";
        public String image = "";
    }

    public static class SpecialDieDef {
        public String name = "";
        public String format = "$result$";
        public final List<SpecialDieFaceDef> faces = new ArrayList<>();
    }

    public static class ToolbarDef {
        public String type = "";
        public String name = "";
        public String localizedName = "";
        public String displayName() {
            return localizedName == null || localizedName.isEmpty() ? name : localizedName;
        }
        /** Owning map name for map-scoped toolbar items; empty for module-level tools. */
        public String mapName = "";
        public String text = "";
        public String tooltip = "";
        public String icon = "";
        public String faces = "";
        public String reportFormat = "";
        public String menuItems = "";
        public int nDice = 1;
        public int plus = 0;
        public boolean numeric;
        public boolean reportTotal;
        public int addToTotal = 0;
        public String hotkey = "";
        public String buttonHotkey = "";
        public String filter = "";
        public String buttonText = "";
        public int nSides = 6;
        public boolean sortDice;
        public boolean promptAlways;
        public boolean lockDice;
        public boolean lockSides;
        public boolean lockPlus;
        public boolean lockAdd;
        public boolean keepDice;
        public String keepOption = ">";
        public int keepCount = 1;
        public String summary = "";
        // SpecialDiceButton / MultiRoll custom dice
        public boolean reportResultAsText = true;
        public boolean reportResultInWindow;
        public boolean reportResultInButton;
        public String chatResultFormat = "** $name$ = [$result1$] *** &lt;$PlayerName$&gt;";
        public String windowTitleResultFormat = "$name$";
        public int windowWidth = 100;
        public int windowHeight = 100;
        public int backgroundColor;
        public boolean hasBackgroundColor;
        public String description = "";
        public final List<SpecialDieDef> specialDice = new ArrayList<>();
        // DoActionButton / AbstractToolbarItem attributes
        public String tooltip2 = "";
        public boolean doReport;
        public String doReportFormat = "";
        public boolean doSound;
        public String soundClip = "";
        public boolean doHotkey;
        public String hotkeys = "";
        public boolean doLoop;
        public String loopType = "counted";
        public String loopCount = "1";
        public String whileExpression = "";
        public String untilExpression = "";
        public String preLoopKey = "";
        public String postLoopKey = "";
        public boolean hasIndex;
        public String indexProperty = "";
        public String indexStart = "1";
        public String indexStep = "1";
        public String propertyGate = "";
        public boolean canDisable;
        public String target = "";
    }

    /** Desktop ChangePropertyButton nested inside a GlobalProperty. */
    public static class ChangePropertyButtonDef {
        public String propertyName = "";
        public String propertyDescription = "";
        public String text = "";
        public String tooltip = "";
        public String icon = "";
        public String hotkey = "";
        public String description = "";
        public String reportFormat = "";
        public String propChanger = "";
        public boolean numeric;
        public int min = 0;
        public int max = 100;
        public boolean wrap;
    }

    public static class ModulePrefDef {
        public String type = "BooleanPreference";
        public String name = "";
        public String tab = "";
        public String desc = "";
        public String defaultValue = "";
        public final List<String> options = new ArrayList<>();
    }

    public static class PalettePiece {
        public String entryName = "";
        public String gpId = "";
        public String group = "";
        public String pieceDef = "";
    }

    public File file;
    public String name = "";
    public String localizedName = "";
    public String version = "";
    public String description = "";
    public String localizedDescription = "";
    public String displayName() {
        return localizedName == null || localizedName.isEmpty() ? name : localizedName;
    }
    public String displayDescription() {
        return localizedDescription == null || localizedDescription.isEmpty() ? description : localizedDescription;
    }
    /** Active module translation layer (VASSAL.i18n.Translation / Module_*.properties). */
    public ModuleI18n i18n = ModuleI18n.empty();
    /** Translated display names for player sides, keyed by the original side id. */
    public final java.util.LinkedHashMap<String, String> sideDisplayNames = new java.util.LinkedHashMap<>();
    public String displaySide(String side) {
        if (side == null) return "";
        String v = sideDisplayNames.get(side);
        return v == null || v.isEmpty() ? side : v;
    }
    public final List<MapDef> maps = new ArrayList<>();
    public final List<PalettePiece> palette = new ArrayList<>();
    /** Non-fatal load warnings for unsupported/custom components; the game still starts. */
    public final List<String> loadWarnings = new ArrayList<>();
    public final List<ToolbarDef> toolbar = new ArrayList<>();
    public final List<ChangePropertyButtonDef> changePropertyButtons = new ArrayList<>();
    public final List<InventoryDef> inventories = new ArrayList<>();
    public final List<ModulePrefDef> modulePrefs = new ArrayList<>();
    public final List<TurnTrackerModel> turnTrackers = new ArrayList<>();
    public ChessClockModel chessClock;
    public final List<ModuleWindowDef> windows = new ArrayList<>();
    /** Immutable trait interning cache (see PieceDecoder.shareImmutableTrait). */
    private final Map<String, Map<String, Trait>> sharedTraits = new HashMap<>();

    public Trait internSharedTrait(String kind, String key, Trait trait) {
        if (kind == null || key == null || trait == null) return trait;
        Map<String, Trait> byKey = sharedTraits.get(kind);
        if (byKey == null) {
            byKey = new HashMap<>();
            sharedTraits.put(kind, byKey);
        }
        Trait existing = byKey.get(key);
        if (existing != null) return existing;
        byKey.put(key, trait);
        return trait;
    }
    public final List<DrawPileDef> drawPiles = new ArrayList<>();
    public final List<PredefinedSetupDef> predefinedSetups = new ArrayList<>();
    public final java.util.LinkedHashMap<String, String> actionScripts = new java.util.LinkedHashMap<>();
    public final java.util.LinkedHashMap<String, String> generalScripts = new java.util.LinkedHashMap<>();
    public final List<String> sides = new ArrayList<>();
    public final List<Float> zoomLevels = new ArrayList<>();
    public String aboutFile = "";
    public String aboutTitle = "";
    public String globalOptionsDescription = "";
    public boolean nonOwnerUnmaskable;
    public boolean autoReport = true;
    public boolean chatterHtmlSupport;
    public boolean hotKeysOnClosedWindows;
    public boolean inventoryForAll;
    public boolean sendToLocationMoveTrails;
    public boolean showMarkMoved = true;
    public boolean soundGlobalMute;
    public boolean soundWakeupMute;
    public boolean centerOnMove = true;
    // Hybrid "Always / Never / Use Preferences Setting" modes (GlobalOptions).
    public String nonOwnerUnmaskableMode = "Never";
    public String autoReportMode = "Always";
    public String chatterHtmlSupportMode = "Never";
    public String hotKeysOnClosedWindowsMode = "Never";
    public String inventoryForAllMode = "Always";
    public String sendToLocationMoveTrailsMode = "Never";
    public String showMarkMovedMode = "Use Preferences Setting";
    public String soundGlobalMuteMode = "Use Preferences Setting";
    public String soundWakeupMuteMode = "Use Preferences Setting";
    public boolean translatableSupport = true;
    public boolean storeLeadingZeroIntegersAsStrings = false;
    public boolean purgeBlankPropertyPrompts = true;
    public boolean disablePieceIndexing = false;
    public int minMaxHeap = 0;
    public String playerIdFormat = "";
    public final List<String[]> helpFiles = new ArrayList<>();
    /** BrowserPDFFile entries {fileName, title}. */
    public final List<String[]> pdfFiles = new ArrayList<>();
    /** BrowserHelpFile entries {startingPage/url, title}. */
    public final List<String[]> browserHelpFiles = new ArrayList<>();
    /** ModulePlugin/Plugin component markers and custom Java plugin archives seen at load. */
    public final List<String> modulePlugins = new ArrayList<>();
    public final List<String> pluginClassArchives = new ArrayList<>();
    public final java.util.LinkedHashMap<String, String> globalProperties = new java.util.LinkedHashMap<>();
    private final Map<String, String> prototypes = new HashMap<>();
    private ZipFile zip;
    private final List<ZipFile> extensionZips = new ArrayList<>();
    public ModuleImages images;
    /** Native terrain.* extension model (AVL / Rsr): definitions plus terrain map cells. */
    public final TerrainModel terrain = new TerrainModel();
    /** Native OCS custom rules runtime (Statics / StackOverride / counter commands). */
    public final OcsRuntime ocs = new OcsRuntime(this);
    /** Rsr-v408 global debug/scenario state (0 = normal play). */
    public int rsrDebug = 0;
    public int rsrScenario = 6;
    public static class RsrButtonDef {
        public String name = "";
        public String text = "";
        public String tooltip = "";
        public String icon = "";
        public String hotkey = "";
        public String buttonClass = "";
        public String buttonParam = "";
    }
    public final java.util.List<RsrButtonDef> rsrButtons = new java.util.ArrayList<>();
    /** Runtime renderer for GamePieceImageDefinitions / GamePieceLayout. */
    public GpiModel gpi = new GpiModel();
    private int flareCounter;
    /** Local player context used by access-controlled traits (Obscurable/Hideable/Deck). */
    public String activePlayerId = "me";
    public String activePlayerSide = "";
    public String activePlayerName = "";
    public interface PieceLookup {
        GPiece find(String pieceId);
    }
    public PieceLookup pieceLookup;
    /** ObscurableOptions state (UNMASK command / local preference). */
    public Boolean obscurableOverride;
    public final List<String> obscurableAllowed = new ArrayList<>();

    public boolean canUnmaskObscured(String owner) {
        if (owner == null || owner.isEmpty()) return true;
        if (obscurableOverride != null) return obscurableOverride;
        return obscurableAllowed.contains(owner);
    }
    public interface ScriptEnv {
        String getGlobal(String name);
        void setGlobal(String name, String value);
        List<GPiece> sameStack(GPiece piece);
        List<GPiece> attached(GPiece piece, String attachName);
        void alert(String message);
        default List<GPiece> allPiecesScript() { return new ArrayList<>(); }
        default List<GPiece> piecesForMapScript(String mapName) { return new ArrayList<>(); }
        default String locationNameScript(GPiece piece) { return ""; }
        default String mapNameScript(GPiece piece) { return ""; }
        default String zoneNameScript(GPiece piece) { return ""; }
        default int rangeScript(GPiece source, float x1, float y1, float x2, float y2,
                                String mapName, boolean asPixels) {
            return (int) Math.round(Math.hypot(x2 - x1, y2 - y1));
        }
    }
    public ScriptEnv scriptEnv;

    public GPiece lookupPiece(String id) {
        if (pieceLookup == null || id == null || id.isEmpty()) {
            return null;
        }
        try {
            return pieceLookup.find(id);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public String getEffectiveAccessId(String access) {
        if (access != null && (access.equals("side:") || access.startsWith("sides:"))) {
            return activePlayerSide == null ? "" : activePlayerSide;
        }
        return activePlayerId == null || activePlayerId.isEmpty() ? "me" : activePlayerId;
    }

    public boolean accessHas(String access, String owner) {
        if (owner == null || owner.isEmpty() || "null".equals(owner)) {
            return true;
        }
        if ("nobody".equals(owner)) {
            // "nobody" means face-down to all players until dealt/unmasked.
            return false;
        }
        String side = activePlayerSide == null ? "" : activePlayerSide;
        if (access != null && access.startsWith("sides:")) {
            String list = access.substring("sides:".length());
            List<String> sides = Seq.split(list, ':');
            return sides.contains(owner) && sides.contains(side);
        }
        if (access != null && access.equals("side:")) {
            return !side.isEmpty() && owner.equals(side);
        }
        String id = activePlayerId == null || activePlayerId.isEmpty() ? "me" : activePlayerId;
        return owner.equals(id);
    }

    public boolean accessCanModify(String access, String owner) {
        if (access != null && access.startsWith("sides:")) {
            String side = activePlayerSide == null ? "" : activePlayerSide;
            return Seq.split(access.substring("sides:".length()), ':').contains(side);
        }
        if (owner == null || owner.isEmpty() || "null".equals(owner) || "nobody".equals(owner)) {
            return true;
        }
        String self = getEffectiveAccessId(access);
        return owner.equals(self);
    }

    public String getPrototype(String name) {
        return prototypes.get(name);
    }

    public DrawPileDef findDrawPile(String name) {
        if (name == null) {
            return null;
        }
        for (DrawPileDef dp : drawPiles) {
            if (name.equals(dp.name)) {
                return dp;
            }
        }
        return null;
    }

    public MapDef mapForBoard(String boardName) {
        if (boardName == null || boardName.isEmpty()) {
            return null;
        }
        for (MapDef md : maps) {
            for (BoardDef bd : md.boards) {
                if (boardName.equals(bd.name)) {
                    return md;
                }
            }
        }
        return null;
    }

    public MapDef getMainMap() {
        for (MapDef m : maps) {
            if (!m.embedded && !m.boards.isEmpty()) {
                return m;
            }
        }
        for (MapDef m : maps) {
            if (!m.boards.isEmpty()) {
                return m;
            }
        }
        return maps.isEmpty() ? null : maps.get(0);
    }

    public String pieceDefForGpId(String gpId) {
        if (gpId == null || gpId.isEmpty()) return null;
        for (PalettePiece pp : palette) {
            if (pp == null || pp.pieceDef == null || !pp.pieceDef.contains("+/")) continue;
            String id = pp.gpId;
            if (id == null || id.isEmpty()) id = gpIdOfDef(pp.pieceDef);
            if (gpId.equals(id)) return pp.pieceDef;
        }
        return null;
    }

    private String gpIdOfDef(String def) {
        if (def == null) return "";
        try {
            List<Trait> ts = PieceDecoder.decode(this, def);
            for (Trait t : ts) {
                if ("piece".equals(t.kind)) return t.gpId == null ? "" : t.gpId;
            }
        } catch (Throwable ignored) {
        }
        return "";
    }

    public static VmodModule load(File file) throws Exception {
        return load(file, null);
    }

    public static VmodModule load(File file, List<File> extensionFiles) throws Exception {
        VmodModule m = new VmodModule();
        m.file = file;
        m.zip = new ZipFile(file);
        m.images = new ModuleImages(m.zip);
        ZipEntry be = null;
        java.util.Enumeration<? extends ZipEntry> en = m.zip.entries();
        while (en.hasMoreElements()) {
            ZipEntry e = en.nextElement();
            String n = e.getName().toLowerCase(Locale.ROOT);
            if (n.equals("buildfile.xml") || n.equals("buildfile")) {
                be = e;
                break;
            }
        }
        if (be == null) {
            throw new IllegalStateException("buildFile not found in " + file.getName());
        }
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        f.setExpandEntityReferences(false);
        DocumentBuilder b = f.newDocumentBuilder();
        Document doc;
        try (InputStream in = m.zip.getInputStream(be)) {
            doc = b.parse(in);
        }
        Element root = doc.getDocumentElement();
        // Keep a working DOM tree so extension component paths can be resolved
        // against the module hierarchy, including components added by earlier
        // extensions (matching desktop build order).
        Element workRoot = (Element) root.cloneNode(true);
        m.name = workRoot.getAttribute("name");
        m.version = workRoot.getAttribute("version");
        m.description = workRoot.getAttribute("description");

        // Open applicable extensions and parse their buildFiles first: VASSAL collects
        // Language/Translation declarations and Module_*.properties from both the module
        // and its extensions before components are built/localized.
        List<Element> extensionRoots = new ArrayList<>();
        if (extensionFiles != null) {
            for (File ef : extensionFiles) {
                if (ef == null || !ef.isFile()) continue;
                try {
                    ZipFile ez = new ZipFile(ef);
                    if (!extensionApplies(ez, m.name)) {
                        ez.close();
                        continue;
                    }
                    m.extensionZips.add(ez);
                    m.images.addOverlayArchive(ez);
                    java.util.Enumeration<? extends ZipEntry> een = ez.entries();
                    int classCount = 0;
                    while (een.hasMoreElements()) {
                        ZipEntry ze = een.nextElement();
                        if (ze.getName().endsWith(".class")) classCount++;
                    }
                    if (classCount > 0) {
                        m.pluginClassArchives.add(ef.getName() + " (" + classCount + " classes)");
                    }
                    ZipEntry ebe = findZipEntry(ez, "buildFile.xml");
                    if (ebe == null) ebe = findZipEntry(ez, "buildfile");
                    if (ebe != null) {
                        try (InputStream in = ez.getInputStream(ebe)) {
                            Document edoc = b.parse(in);
                            extensionRoots.add(edoc.getDocumentElement());
                        }
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        try {
            m.i18n = ModuleI18n.build(m.zip, m.extensionZips, workRoot, extensionRoots);
        } catch (Throwable t) {
            if (m.loadWarnings.size() < 80) m.loadWarnings.add("i18n: " + t);
        }
        if (!m.i18n.isActive()) {
            m.localizedName = m.name;
            m.localizedDescription = m.description;
        } else {
            m.localizedName = m.i18n.get("name", m.name);
            m.localizedDescription = m.i18n.get("description", m.description);
            // Translate display-only XML attributes before the parser reads them.
            m.i18n.localizeSubtree(workRoot);
        }
        try { m.terrain.parseDefinitions(workRoot); } catch (Throwable t) {
            if (m.loadWarnings.size() < 80) m.loadWarnings.add("terrain: " + t);
        }
        m.walk(workRoot, null, "");
        try { m.collectGlobalProps(workRoot); } catch (Throwable t) {
            if (m.loadWarnings.size() < 80) m.loadWarnings.add("globalProps: " + t);
        }
        for (Element eroot : extensionRoots) {
            try {
                m.mountExtensionRoot(workRoot, eroot);
                m.collectGlobalProps(eroot);
                m.terrain.parseDefinitions(eroot);
            } catch (Throwable ignored) {
            }
        }
        m.applySideTranslations();
        try { m.ocs.configureFromModule(); } catch (Throwable t) {
            if (m.loadWarnings.size() < 80) m.loadWarnings.add("ocs configure: " + t);
        }
        if (m.ocs.present) m.addOcsPreferences();
        if (m.ocs.present) {
            try { m.ocs.configureFromModule(); } catch (Throwable t) {
                if (m.loadWarnings.size() < 80) m.loadWarnings.add("ocs configure2: " + t);
            }
        }
        try {
            m.gpi.setImages(m.images, m);
            m.images.setGpi(m.gpi);
        } catch (Throwable t) {
            if (m.loadWarnings.size() < 80) m.loadWarnings.add("gpi: " + t);
        }
        try { m.resolveBoardSelections(); } catch (Throwable t) {
            if (m.loadWarnings.size() < 80) m.loadWarnings.add("board selections: " + t);
        }
        // Load terrainMaps/<board>.txt files referenced by terrain.TerrainMap.
        {
            java.util.HashSet<String> seenBoards = new java.util.HashSet<>();
            for (MapDef md : m.maps) {
                if (md == null) continue;
                List<BoardDef> candidates = md.possibleBoards.isEmpty() ? md.boards : md.possibleBoards;
                for (BoardDef bd : candidates) {
                    if (bd == null || bd.name == null || bd.name.isEmpty()) continue;
                    if (!seenBoards.add(bd.name)) continue;
                    String txt = null;
                    try {
                        txt = m.readText("terrainMaps/" + bd.name + ".txt");
                    } catch (Throwable ignored) {
                    }
                    if (txt != null && !txt.isEmpty()) m.terrain.loadTerrainText(bd.name, txt);
                }
            }
        }
        for (MapDef md : m.maps) {
            if (md.privateMap && md.useBoards != null && !md.useBoards.isEmpty() && md.boards.isEmpty()) {
                for (MapDef other : m.maps) {
                    if (other != md && (md.useBoards.equals(other.name) || md.useBoards.equals(other.fileName))) {
                        md.boards.addAll(other.boards);
                        break;
                    }
                }
            }
        }
        for (ModulePrefDef p : m.modulePrefs) {
            if (p != null && !p.name.isEmpty() && !m.globalProperties.containsKey(p.name)) {
                String defVal = p.defaultValue == null ? "" : p.defaultValue;
                if ("BooleanPreference".equals(p.type)) {
                    defVal = "true".equalsIgnoreCase(defVal) ? "true" : "false";
                }
                m.globalProperties.put(p.name, defVal);
            }
        }
        java.util.HashSet<String> seen = new java.util.HashSet<>();
        for (PalettePiece pp : m.palette) {
            seen.add(pp.entryName + "|" + pp.pieceDef);
        }
        for (MapDef md : m.maps) {
            for (SetupPiece sp : md.setupPieces) {
                String key = sp.entryName + "|" + sp.pieceDef;
                if (seen.add(key)) {
                    PalettePiece pp = new PalettePiece();
                    pp.entryName = sp.entryName;
                    pp.gpId = m.gpIdOfDef(sp.pieceDef);
                    pp.group = md.name;
                    pp.pieceDef = sp.pieceDef;
                    m.palette.add(pp);
                }
            }
        }
        return m;
    }

    /**
     * VASSAL's PlayerRoster translation supplies the localized side list as one
     * comma-delimited attribute (PlayerRoster.sides). Keep the original side ids
     * for game logic/preferences and expose the translated labels separately.
     */
    private void applySideTranslations() {
        sideDisplayNames.clear();
        if (!i18n.isActive() || sides.isEmpty()) return;
        String tr = i18n.get("PlayerRoster.sides", null);
        if (tr == null || tr.isEmpty()) return;
        List<String> translated = Seq.split(tr, ',');
        if (translated == null || translated.size() != sides.size()) return;
        for (int i = 0; i < sides.size(); i++) {
            String disp = translated.get(i);
            if (disp != null && !disp.isEmpty()) {
                sideDisplayNames.put(sides.get(i), disp);
            }
        }
    }

    /**
     * Resolve BoardPicker slot setup entries into the active board list. VASSAL only places boards
     * selected by the default setup (or chosen by the player); declaring multiple scenario/variant
     * boards in a BoardPicker must not stitch every possible board onto the map.
     */
    private void resolveBoardSelections() {
        for (MapDef md : maps) {
            if (md == null) continue;
            md.boards.clear();
            md.boardSelectionNeeded = false;
            if (!md.boardPickerSetup.isEmpty()) {
                for (BoardPick pick : md.boardPickerSetup) {
                    BoardDef src = findPossibleBoard(md, pick.name);
                    if (src == null) continue;
                    BoardDef bd = copyBoardDef(src);
                    bd.col = pick.col;
                    bd.row = pick.row;
                    bd.reversed = pick.reversed;
                    md.boards.add(bd);
                }
            }
            if (md.boards.isEmpty()) {
                if (!md.possibleBoards.isEmpty()) {
                    boolean anyReversible = false;
                    for (BoardDef cand : md.possibleBoards) {
                        if (cand != null && cand.reversible) { anyReversible = true; break; }
                    }
                    BoardDef bd = copyBoardDef(md.possibleBoards.get(0));
                    bd.col = 0;
                    bd.row = 0;
                    md.boards.add(bd);
                    md.boardSelectionNeeded = md.boardPickerSetup.isEmpty()
                        && (md.possibleBoards.size() > 1 || anyReversible);
                }
            }
        }
    }

    private static BoardDef findPossibleBoard(MapDef md, String name) {
        if (md == null) return null;
        String wanted = name == null ? "" : name;
        for (BoardDef bd : md.possibleBoards) {
            if (wanted.equals(bd.name == null ? "" : bd.name)) return bd;
        }
        if (wanted.isEmpty() && md.possibleBoards.size() == 1) return md.possibleBoards.get(0);
        return null;
    }

    private static BoardDef copyBoardDef(BoardDef src) {
        BoardDef bd = new BoardDef();
        if (src == null) return bd;
        bd.name = src.name;
        bd.localizedName = src.localizedName;
        bd.image = src.image;
        bd.reversible = src.reversible;
        bd.reversed = src.reversed;
        bd.col = src.col;
        bd.row = src.row;
        bd.width = src.width;
        bd.height = src.height;
        bd.zones.addAll(src.zones);
        bd.zoneInfos.addAll(src.zoneInfos);
        bd.zoneHighlights.putAll(src.zoneHighlights);
        bd.hasZoneHighlighter = src.hasZoneHighlighter;
        bd.backgroundGrid = src.backgroundGrid;
        bd.setupBoard = src.setupBoard;
        bd.setupPieceWidth = src.setupPieceWidth;
        bd.setupPieceHeight = src.setupPieceHeight;
        bd.setupLines.addAll(src.setupLines);
        return bd;
    }

    /** Maps whose BoardPicker has several possible boards or reversible boards and no default setup selection. */
    public List<MapDef> boardSelectionMaps() {
        List<MapDef> out = new ArrayList<>();
        for (MapDef md : maps) {
            if (md != null && md.boardSelectionNeeded) out.add(md);
        }
        return out;
    }

    /**
     * Apply the player's BoardPicker choice. Selected boards are placed sequentially left to right
     * in BoardPicker slot order (slot (0,0), (1,0), ...), preserving each board's grid/zones.
     */
    public void applyBoardSelection(MapDef md, List<BoardDef> selected) {
        applyBoardSelection(md, selected, false);
    }

    public void applyBoardSelection(MapDef md, List<BoardDef> selected, boolean reverse) {
        if (md == null) return;
        List<BoardDef> use = new ArrayList<>();
        if (selected != null) {
            for (BoardDef bd : selected) {
                if (bd != null) use.add(bd);
            }
        }
        if (use.isEmpty() && !md.possibleBoards.isEmpty()) use.add(md.possibleBoards.get(0));
        md.boards.clear();
        int n = use.size();
        int cols = n <= 2 ? Math.max(1, n) : (int) Math.ceil(Math.sqrt(n));
        for (int i = 0; i < n; i++) {
            BoardDef bd = copyBoardDef(use.get(i));
            bd.col = i % cols;
            bd.row = i / cols;
            bd.reversed = reverse && bd.reversible;
            md.boards.add(bd);
        }
        // Private maps that reuse this map's boards must follow the new selection.
        for (MapDef other : maps) {
            if (other == null || other == md || !other.privateMap) continue;
            if (other.useBoards == null || other.useBoards.isEmpty()) continue;
            if (other.useBoards.equals(md.name) || other.useBoards.equals(md.fileName)) {
                other.boards.clear();
                for (int i = 0; i < md.boards.size(); i++) {
                    BoardDef bd = copyBoardDef(md.boards.get(i));
                    other.boards.add(bd);
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Module extension (.vmdx) targeted mounting
    // ------------------------------------------------------------------

    private void mountExtensionRoot(Element workRoot, Element eroot) {
        String rootTag = local(eroot);
        if ("Language".equals(rootTag) || "Translation".equals(rootTag)) return;
        List<Element> kids = children(eroot);
        if (kids.isEmpty()) {
            // A bare ExtensionElement / component root.
            if (!"ModuleExtension".equals(rootTag)) mountExtensionNode(workRoot, eroot);
        } else {
            for (Element ec : kids) {
                String t = local(ec);
                if ("Language".equals(t) || "Translation".equals(t)) continue;
                mountExtensionNode(workRoot, ec);
            }
        }
    }

    private void mountExtensionNode(Element workRoot, Element ec) {
        Element actual = ec;
        String targetPath = null;
        if ("ExtensionElement".equals(local(ec))) {
            targetPath = ec.getAttribute("target");
            actual = null;
            for (Element c : children(ec)) {
                actual = c;
                break;
            }
            if (actual == null) return;
        }
        Element target = targetPath == null || targetPath.isEmpty()
            ? workRoot : resolveComponentPath(workRoot, targetPath);
        if (target == null) return;
        Element mounted;
        try {
            mounted = (Element) actual.cloneNode(true);
            target.appendChild(mounted);
        } catch (Throwable ignored) {
            return;
        }
        if (i18n.isActive()) {
            try { i18n.localizeSubtree(mounted); } catch (Throwable ignored) {
            }
        }
        applyMountedComponent(target, mounted);
    }

    private void applyMountedComponent(Element target, Element actual) {
        String targetTag = local(target);
        String tag = local(actual);
        if (gpi.parseExtensionTarget(target, actual)) return;
        MapDef md = mapForTargetElement(target);
        if (md != null) {
            if (isMapTag(targetTag)) {
                parseMapChild(actual, md, groupForTarget(target));
                return;
            }
            if ("BoardPicker".equals(targetTag)) {
                if (isBoardTag(tag)) {
                    BoardDef bd = new BoardDef();
                    bd.name = actual.getAttribute("name");
                    bd.localizedName = i18n.localizedConfigureName(actual, "name", bd.name);
                    bd.image = actual.getAttribute("image");
                    bd.reversible = "true".equals(actual.getAttribute("reversible"));
                    bd.width = parseIntAttr(attrStr(actual, "width", "0"), 0);
                    bd.height = parseIntAttr(attrStr(actual, "height", "0"), 0);
                    if ("SetupBoard".equals(local(actual))) {
                        bd.setupBoard = true;
                        bd.setupPieceWidth = parseIntAttr(attrStr(actual, "PieceWidth", "100"), 100);
                        bd.setupPieceHeight = parseIntAttr(attrStr(actual, "PieceHeight", "100"), 100);
                    }
                    parseBoardGrid(actual, bd);
                    md.possibleBoards.add(bd);
                }
                return;
            }
            if (isBoardTag(targetTag)) {
                BoardDef bd = findBoardDef(md, configureName(target));
                if (bd != null) parseBoardGrid(actual, bd);
                return;
            }
            if ("ZonedGrid".equals(targetTag)) {
                BoardDef bd = boardAncestor(target, md);
                if (bd != null) {
                    if ("Zone".equals(tag) || "ZonedGridHighlighter".equals(tag)) {
                        Element tmp = target.getOwnerDocument().createElement("ZonedGrid");
                        tmp.appendChild(actual);
                        parseZonedGrid(tmp, bd);
                    } else if ("HexGrid".equals(tag) || "TerrainHexGrid".equals(tag) || "RegionGrid".equals(tag) || "SquareGrid".equals(tag)) {
                        if (bd.backgroundGrid == null) {
                            parseZonedGrid(actual.getParentNode() == null ? target : target, bd);
                        }
                    }
                }
                return;
            }
            if ("LayeredPieceCollection".equals(targetTag)) {
                if ("LayerControl".equals(tag)) {
                    Element tmp = target.getOwnerDocument().createElement("LayeredPieceCollection");
                    tmp.appendChild(actual);
                    parseLayeredPieceCollection(tmp, md);
                }
                return;
            }
            if ("GlobalMap".equals(targetTag) || "MapShader".equals(targetTag)) {
                return;
            }
        }
        // Widget / PieceWindow / PrototypesContainer / GameModule / other containers.
        walk(actual, targetTag.equals("Map") ? md : null, groupForTarget(target));
    }

    private static BoardDef findBoardDef(MapDef md, String name) {
        if (md == null) return null;
        for (BoardDef bd : md.possibleBoards) {
            if (name != null && name.equals(bd.name)) return bd;
        }
        for (BoardDef bd : md.boards) {
            if (name != null && name.equals(bd.name)) return bd;
        }
        if (!md.possibleBoards.isEmpty()) return md.possibleBoards.get(0);
        return md.boards.isEmpty() ? null : md.boards.get(0);
    }

    private MapDef mapForTargetElement(Element target) {
        for (Element cur = target; cur != null; cur = parentElement(cur)) {
            String tag = local(cur);
            if (isMapTag(tag)) {
                String n = configureName(cur);
                MapDef md = findMap(n);
                if (md != null) return md;
                // Fallback by document order among maps with the same model list.
                int idx = 0;
                for (Element other = cur; other != null; other = previousSiblingElement(other)) {
                    if (other != cur) {
                        String t = local(other);
                        if (isMapTag(t)) idx++;
                    }
                }
                if (idx >= 0 && idx < maps.size()) return maps.get(idx);
            }
        }
        return null;
    }

    private static Element parentElement(Element e) {
        if (e == null) return null;
        org.w3c.dom.Node p = e.getParentNode();
        return p instanceof Element ? (Element) p : null;
    }

    private static Element previousSiblingElement(Element e) {
        if (e == null) return null;
        org.w3c.dom.Node p = e.getPreviousSibling();
        while (p != null && !(p instanceof Element)) p = p.getPreviousSibling();
        return (Element) p;
    }

    private BoardDef boardAncestor(Element target, MapDef md) {
        for (Element cur = target; cur != null; cur = parentElement(cur)) {
            if (isBoardTag(local(cur))) {
                BoardDef bd = findBoardDef(md, configureName(cur));
                if (bd != null) return bd;
            }
        }
        if (md == null) return null;
        return !md.possibleBoards.isEmpty() ? md.possibleBoards.get(0)
            : (md.boards.isEmpty() ? null : md.boards.get(0));
    }

    private String groupForTarget(Element target) {
        for (Element cur = target; cur != null; cur = parentElement(cur)) {
            String tag = local(cur);
            if (!isPieceSlotTag(tag) && !"PrototypeDefinition".equals(tag)) {
                String entry = cur.getAttribute("entryName");
                if (entry != null && !entry.isEmpty()) return entry;
                if (("PieceWindow".equals(tag) || "TabWidget".equals(tag)
                    || "ListWidget".equals(tag) || "BoxWidget".equals(tag))) {
                    String n = cur.getAttribute("name");
                    if (n != null && !n.isEmpty()) return n;
                }
            }
        }
        return "";
    }

    private Element resolveComponentPath(Element root, String path) {
        if (path == null || path.isEmpty()) return root;
        List<String> tokens = new ArrayList<>();
        Seq.Decoder sd = new Seq.Decoder(path, '/');
        while (sd.hasMoreTokens()) tokens.add(sd.nextToken());
        return resolveFrom(root, tokens, 0);
    }

    private Element resolveFrom(Element parent, List<String> tokens, int idx) {
        if (idx >= tokens.size()) return parent;
        String token = tokens.get(idx);
        Seq.Decoder td = new Seq.Decoder(token, ':');
        String cls = td.hasMoreTokens() ? td.nextToken() : "";
        String name = td.hasMoreTokens() ? td.nextToken() : null;
        Element exact = null;
        List<Element> partial = new ArrayList<>();
        for (Element c : children(parent)) {
            String tag = c.getTagName();
            String ltag = local(c);
            if (!(tag.equals(cls) || ltag.equals(cls))) continue;
            partial.add(c);
            if (name == null) {
                if (configureName(c) == null && exact == null) exact = c;
            } else if (name.equals(configureName(c)) && exact == null) {
                exact = c;
            }
        }
        if (exact != null) {
            if (idx == tokens.size() - 1) return exact;
            return resolveFrom(exact, tokens, idx + 1);
        }
        if (partial.isEmpty()) return null;
        if (idx == tokens.size() - 1) return partial.get(0);
        for (Element cand : partial) {
            Element r = resolveFrom(cand, tokens, idx + 1);
            if (r != null) return r;
        }
        return null;
    }

    private static String configureName(Element e) {
        String tag = local(e);
        String v;
        if (isMapTag(tag)) {
            v = e.getAttribute("mapName");
            if (v != null && !v.isEmpty()) return v;
            v = e.getAttribute("name");
            return v == null ? null : v;
        }
        if ("TabWidget".equals(tag) || "ListWidget".equals(tag) || "BoxWidget".equals(tag)
            || "MapWidget".equals(tag) || "PanelWidget".equals(tag) || isPieceSlotTag(tag)
            || "CardSlot".equals(tag) || "Chart".equals(tag)) {
            v = e.getAttribute("entryName");
            if (v == null || v.isEmpty()) v = e.getAttribute("chartName");
            if (v == null || v.isEmpty()) v = e.getAttribute("name");
            return v == null ? null : v;
        }
        if (e.hasAttribute("name")) {
            v = e.getAttribute("name");
            return v == null ? null : v;
        }
        if (e.hasAttribute("entryName")) {
            v = e.getAttribute("entryName");
            if (v != null && !v.isEmpty()) return v;
        }
        if (e.hasAttribute("mapName")) {
            v = e.getAttribute("mapName");
            return v == null ? null : v;
        }
        return null;
    }

    private static ZipEntry findZipEntry(ZipFile z, String name) {
        ZipEntry e = z.getEntry(name);
        if (e != null) return e;
        java.util.Enumeration<? extends ZipEntry> en = z.entries();
        while (en.hasMoreElements()) {
            ZipEntry c = en.nextElement();
            if (c.getName().equalsIgnoreCase(name)) return c;
        }
        return null;
    }

    private static String zipTextPrefix(ZipFile z, String entryName, int max) {
        ZipEntry e = findZipEntry(z, entryName);
        if (e == null) return "";
        try (InputStream in = z.getInputStream(e)) {
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while (bos.size() < max && (n = in.read(buf, 0, Math.min(buf.length, max - bos.size()))) > 0) {
                bos.write(buf, 0, n);
            }
            return new String(bos.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (Throwable t) {
            return "";
        }
    }

    private static boolean extensionApplies(ZipFile ez, String moduleName) {
        String build = zipTextPrefix(ez, "buildFile.xml", 8192);
        if (build.isEmpty()) build = zipTextPrefix(ez, "buildfile", 8192);
        boolean declaredBase = false;
        if (!build.isEmpty()) {
            String universal = attrFromText(build, "anyModule");
            if (universal.isEmpty()) universal = attrFromText(build, "universal");
            if ("true".equalsIgnoreCase(universal)) return true;
            String base = attrFromText(build, "module");
            if (base.isEmpty()) base = attrFromText(build, "baseModuleName");
            if (!base.isEmpty()) {
                if (moduleName != null && moduleName.equals(base)) return true;
                declaredBase = true;
            }
        }
        String md = zipTextPrefix(ez, "extensiondata", 4096);
        if (md.isEmpty()) md = zipTextPrefix(ez, "moduledata", 4096);
        if (!md.isEmpty()) {
            String universal = attrFromText(md, "universal");
            if ("true".equalsIgnoreCase(universal)) return true;
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("<name>([^<]*)</name>").matcher(md);
            if (m.find()) {
                return moduleName != null && moduleName.equals(m.group(1).trim());
            }
        }
        // A buildFile naming a different base module means this extension does
        // not apply. Extensions without any base metadata are treated as
        // universal legacy extensions.
        return !declaredBase;
    }

    private static String attrFromText(String text, String attr) {
        if (text == null) return "";
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(
            "\\b" + java.util.regex.Pattern.quote(attr) + "\\s*=\\s*\"([^\"]*)\"").matcher(text);
        return m.find() ? m.group(1) : "";
    }

    private static boolean isToolbarComponent(String tag) {
        return "RandomTextButton".equals(tag) || "ToolbarMenu".equals(tag) || "DoActionButton".equals(tag)
            || "GlobalKeyCommand".equals(tag) || "DiceButton".equals(tag) || "SpecialDiceButton".equals(tag)
            || "AnimatedDiceButton".equals(tag) || "InternetDiceButton".equals(tag)
            || "MultiActionButton".equals(tag) || "ActionButton".equals(tag);
    }

    private void collectCharts(Element e, ModuleWindowDef w) {
        collectWindowItems(e, w, "");
    }

    private static String widgetLabel(Element e) {
        String v = e.getAttribute("entryName");
        if (v == null || v.isEmpty()) v = e.getAttribute("name");
        if (v == null || v.isEmpty()) v = e.getAttribute("chartName");
        if (v == null || v.isEmpty()) v = e.getAttribute("title");
        return v == null ? "" : v.trim();
    }

    private static String widgetMapName(Element mapWidget) {
        for (Element c : children(mapWidget)) {
            if (isMapTag(local(c))) {
                String n = c.getAttribute("mapName");
                if (n == null || n.isEmpty()) n = c.getAttribute("name");
                if (n != null && !n.isEmpty()) return n;
            }
            String deep = widgetMapName(c);
            if (deep != null && !deep.isEmpty()) return deep;
        }
        return "";
    }

    private void collectWindowItems(Element e, ModuleWindowDef w, String prefix) {
        for (Element c : children(e)) {
            String t = local(c);
            if ("Chart".equals(t) || "HtmlChart".equals(t)) {
                ChartDef cd = new ChartDef();
                cd.html = "HtmlChart".equals(t);
                cd.chartName = c.getAttribute("chartName");
                cd.fileName = c.getAttribute("fileName");
                if (cd.chartName.isEmpty()) cd.chartName = c.getAttribute("name");
                String rawChart = cd.chartName;
                cd.localizedName = i18n.localizedWidgetLabel(c, rawChart);
                if (cd.fileName.isEmpty() && cd.html) cd.fileName = c.getAttribute("file");
                if (!cd.fileName.isEmpty()) {
                    if (cd.chartName.isEmpty()) {
                        cd.chartName = cd.fileName;
                        cd.localizedName = cd.fileName;
                    }
                    WindowItem it = new WindowItem();
                    it.kind = cd.html ? "html" : "chart";
                    it.chart = cd;
                    String clbl = cd.displayName();
                    it.label = prefix.isEmpty() ? clbl : prefix + " · " + clbl;
                    w.items.add(it);
                    w.charts.add(cd);
                }
            } else if ("MapWidget".equals(t)) {
                String mapName = widgetMapName(c);
                if (!mapName.isEmpty()) {
                    WindowItem it = new WindowItem();
                    it.kind = "map";
                    it.mapName = mapName;
                    String rawLbl = widgetLabel(c);
                    String lbl = i18n.localizedWidgetLabel(c, rawLbl);
                    if (lbl.isEmpty()) lbl = mapName;
                    it.label = prefix.isEmpty() ? lbl : prefix + " · " + lbl;
                    w.items.add(it);
                }
            } else if ("WidgetMap".equals(t)) {
                // Handled by its enclosing MapWidget, parsed as a MapDef separately by walk().
            } else {
                String rawLbl = widgetLabel(c);
                String lbl = i18n.localizedWidgetLabel(c, rawLbl);
                String next = prefix;
                boolean windowName = rawLbl.isEmpty() || rawLbl.equals(w.name) || rawLbl.equals(w.text)
                    || lbl.isEmpty() || lbl.equals(w.name) || lbl.equals(w.text);
                if (!lbl.isEmpty() && !windowName) {
                    next = prefix.isEmpty() ? lbl : prefix + " · " + lbl;
                }
                collectWindowItems(c, w, next);
            }
        }
    }

    public InputStream openEntry(String name) {
        if (name == null || name.isEmpty()) {
            return null;
        }
        String n = name.startsWith("/") ? name.substring(1) : name;
        for (int zi = extensionZips.size() - 1; zi >= 0; zi--) {
            ZipFile ez = extensionZips.get(zi);
            if (ez == null) continue;
            ZipEntry e = findZipEntry(ez, n);
            if (e == null) e = findZipEntry(ez, "images/" + n);
            if (e != null) {
                try {
                    return ez.getInputStream(e);
                } catch (java.io.IOException ignored) {
                }
            }
        }
        ZipEntry e = findZipEntry(zip, n);
        if (e == null) e = findZipEntry(zip, "images/" + n);
        if (e == null) {
            java.util.Enumeration<? extends ZipEntry> en = zip.entries();
            while (en.hasMoreElements()) {
                ZipEntry c = en.nextElement();
                String cn = c.getName();
                if (cn.equalsIgnoreCase(n) || cn.equalsIgnoreCase("images/" + n)) {
                    e = c;
                    break;
                }
            }
        }
        if (e == null) {
            return null;
        }
        try {
            return zip.getInputStream(e);
        } catch (java.io.IOException ex) {
            return null;
        }
    }

    public byte[] readBytes(String name) {
        try (InputStream in = openEntry(name)) {
            if (in == null) {
                return null;
            }
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) {
                bos.write(buf, 0, n);
            }
            return bos.toByteArray();
        } catch (Throwable t) {
            return null;
        }
    }

    public String readText(String name) {
        byte[] b = readBytes(name);
        if (b == null) {
            return null;
        }
        return new String(b, java.nio.charset.StandardCharsets.UTF_8);
    }

    private void collectGlobalProps(Element e) {
        for (Element c : children(e)) {
            if ("GlobalProperty".equals(local(c))) {
                String n = c.getAttribute("name");
                if (!n.isEmpty()) {
                    globalProperties.put(n, c.getAttribute("initialValue"));
                    boolean numeric = attrBool(c, "isNumeric", false);
                    boolean wrap = attrBool(c, "wrap", false);
                    int min = parseIntAttr(attrStr(c, "min", "0"), 0);
                    int max = parseIntAttr(attrStr(c, "max", "100"), 100);
                    String propDesc = attrStr(c, "description", "");
                    for (Element b : children(c)) {
                        if (!"ChangePropertyButton".equals(local(b))) continue;
                        ChangePropertyButtonDef def = new ChangePropertyButtonDef();
                        def.propertyName = n;
                        def.propertyDescription = propDesc;
                        def.text = attrStr(b, "text", "");
                        def.tooltip = attrStr(b, "tooltip", "");
                        def.icon = attrStr(b, "icon", "");
                        def.hotkey = attrStr(b, "hotkey", "");
                        def.description = attrStr(b, "desc", propDesc);
                        def.reportFormat = attrStr(b, "reportFormat", "");
                        def.propChanger = attrStr(b, "propChanger", "");
                        def.numeric = numeric;
                        def.min = min;
                        def.max = max;
                        def.wrap = wrap;
                        changePropertyButtons.add(def);
                    }
                }
            }
            collectGlobalProps(c);
        }
    }

    private void addOcsPreferences() {
        addOcsBoolPref("OCS-hiddenoff", "OCS - Disable all Fog Of War", "false");
        addOcsBoolPref("OCS-userange", "OCS - Enable range based extra Fog Of War", "false");
        addOcsBoolPref("OCS-useformations", "OCS - Enable Formation Markers as in 13.7", "false");
        addOcsBoolPref("OCS-usehexranges", "OCS - Range Options use hexes rather than radii", "false");
        addOcsBoolPref("OCS-usenearestaep", "OCS - Use nearest AEP (rather than minimal distance)", "false");
        addOcsEnumPref("OCS-zonesecurity", "OCS - Display of pieces in off-map boxes", "Visible",
            new String[]{"Visible", "Masked", "Invisible"});
    }

    private void addOcsBoolPref(String name, String desc, String def) {
        for (ModulePrefDef p : modulePrefs) if (p != null && name.equals(p.name)) return;
        ModulePrefDef p = new ModulePrefDef();
        p.type = "BooleanPreference";
        p.name = name;
        p.tab = "General";
        p.desc = desc;
        p.defaultValue = def;
        modulePrefs.add(p);
    }

    private void addOcsEnumPref(String name, String desc, String def, String[] opts) {
        for (ModulePrefDef p : modulePrefs) if (p != null && name.equals(p.name)) return;
        ModulePrefDef p = new ModulePrefDef();
        p.type = "EnumPreference";
        p.name = name;
        p.tab = "General";
        p.desc = desc;
        p.defaultValue = def;
        for (String o : opts) p.options.add(o);
        modulePrefs.add(p);
    }

    public MapDef findMap(String id) {
        if (id == null) {
            return null;
        }
        for (MapDef md : maps) {
            if (id.equals(md.name) || id.equals(md.buttonName) || id.equals(md.fileName)) {
                return md;
            }
        }
        return null;
    }

    private static boolean isMapTag(String t) {
        return "Map".equals(t) || "PrivateMap".equals(t) || "PlayerHand".equals(t)
            || "WidgetMap".equals(t) || "MapOverride".equals(t);
    }

    private static boolean isBoardTag(String t) {
        return "Board".equals(t) || "SetupBoard".equals(t);
    }

    private static boolean isPieceSlotTag(String t) {
        return "PieceSlot".equals(t) || "PieceSlotOverride".equals(t);
    }

    private static boolean isStackMetricsTag(String t) {
        return "StackMetrics".equals(t) || "StackMetricsOverride".equals(t);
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
            if (n.getNodeType() == Node.ELEMENT_NODE) {
                out.add((Element) n);
            }
        }
        return out;
    }

    private void walk(Element e, MapDef currentMap, String group) {
        try {
            walkImpl(e, currentMap, group);
        } catch (Throwable t) {
            if (loadWarnings.size() < 80) {
                loadWarnings.add((e == null ? "?" : local(e)) + ": " + t);
            }
        }
    }

    private void walkImpl(Element e, MapDef currentMap, String group) {
        String tag = local(e);
        String entryName = e.getAttribute("entryName");
        String g = group;
        if (!"PieceSlot".equals(tag) && !"PrototypeDefinition".equals(tag)) {
            if (!entryName.isEmpty()) {
                g = entryName;
            } else if (("PieceWindow".equals(tag) || "TabWidget".equals(tag)
                || "ListWidget".equals(tag) || "BoxWidget".equals(tag))
                && !e.getAttribute("name").isEmpty()) {
                g = e.getAttribute("name");
            }
        }

        if ("BasicCommandEncoderOverride".equals(tag)) {
            ocs.present = true;
            ocs.customEncoder = true;
            return;
        }
        if ("DragHandlerReplace".equals(tag)) {
            ocs.present = true;
            ocs.dragHandlerReplace = true;
            return;
        }
        if ("Statics".equals(tag)) {
            ocs.present = true;
            ocs.side0 = attrStr(e, "FIRST", "Axis");
            ocs.side1 = attrStr(e, "SECOND", "Soviet");
            ocs.moduleId = OcsRuntime.moduleIdFromName(attrStr(e, "MODULE", "Baltic Gap"));
            return;
        }
        if ("RsrButton".equals(tag)) {
            RsrButtonDef b = new RsrButtonDef();
            b.name = attrStr(e, "name", "");
            b.text = attrStr(e, "text", "");
            b.tooltip = attrStr(e, "tooltip", "");
            b.icon = attrStr(e, "icon", "");
            b.hotkey = attrStr(e, "hotkey", "");
            b.buttonClass = attrStr(e, "button_class", "");
            b.buttonParam = attrStr(e, "button_param", "");
            rsrButtons.add(b);
            return;
        }
        if ("GamePieceImageDefinitions".equals(tag)) {
            gpi.parseDefinitions(e);
            return;
        }
        if ("ChessClockControl".equals(tag)) {
            ChessClockModel cc = ChessClockModel.parse(e);
            cc.resetStates();
            chessClock = cc;
            return;
        }
        if ("Inventory".equals(tag) || "AvlInventory".equals(tag)) {
            InventoryDef inv = new InventoryDef();
            inv.name = attrStr(e, "name", "Inventory");
            // Desktop Inventory uses the legacy "text" button attribute; an explicit
            // empty text with an icon still shows an icon-only button, while empty
            // text + icon is left to the toolbar's visibility rule.
            if (e.hasAttribute("text")) {
                inv.buttonText = e.getAttribute("text");
            } else if (e.hasAttribute("buttonText")) {
                inv.buttonText = e.getAttribute("buttonText");
            } else {
                inv.buttonText = inv.name;
            }
            inv.tooltip = attrStr(e, "tooltip", "");
            inv.icon = e.hasAttribute("icon") ? e.getAttribute("icon") : inv.icon;
            inv.hotkey = attrStr(e, "hotkey", "");
            inv.include = attrStr(e, "include", "");
            for (String gn : attrArray(e, "groupBy")) {
                if (gn != null && !gn.trim().isEmpty()) inv.groupBy.add(gn.trim());
            }
            if (inv.groupBy.isEmpty()) inv.groupBy.add("PieceName");
            inv.nonLeafFormat = attrStr(e, "nonLeafFormat", inv.nonLeafFormat);
            inv.leafFormat = attrStr(e, "leafFormat", inv.leafFormat);
            inv.sortPieces = attrBool(e, "sortPieces", true);
            inv.sortFormat = attrStr(e, "sortFormat", inv.sortFormat);
            inv.sorting = attrStr(e, "sorting", inv.sorting);
            inv.foldersOnly = attrBool(e, "foldersOnly", false);
            inv.drawPieces = attrBool(e, "drawPieces", true);
            inv.zoomOn = attrBool(e, "zoomOn", false);
            try {
                inv.pieceZoom = Float.parseFloat(attrStr(e, "pieceZoom", "0.25"));
            } catch (Exception ignored) {
            }
            try {
                inv.pieceZoom2 = Float.parseFloat(attrStr(e, "pieceZoom2", "0.33"));
            } catch (Exception ignored) {
            }
            try {
                inv.pieceZoom3 = Float.parseFloat(attrStr(e, "pieceZoom3", "0.40"));
            } catch (Exception ignored) {
            }
            for (String s : attrArray(e, "sides")) {
                if (s != null && !s.isEmpty()) inv.sides.add(s);
            }
            inv.launchFunction = attrStr(e, "launchFunction", inv.launchFunction);
            inv.refreshHotkey = attrStr(e, "refreshHotkey", "");
            inv.showMenu = attrBool(e, "showMenu", false);
            inv.centerOnPiece = attrBool(e, "centerOnPiece", true);
            inv.forwardKeystroke = attrBool(e, "forwardKeystroke", false);
            if ("AvlInventory".equals(tag)) {
                inv.avlStats = true;
                inv.destination = attrStr(e, "destination", "Chat Window");
                inv.incAllMaps = attrBool(e, "incAllMaps", true);
                inv.mapList = attrStr(e, "mapList", "");
                inv.total = attrStr(e, "total", "");
                if (inv.buttonText.isEmpty() && !inv.name.isEmpty()) inv.buttonText = inv.name;
            }
            inventories.add(inv);
            return;
        }
        if (tag.endsWith("Preference") && e.getTagName().startsWith("VASSAL.preferences.")) {
            ModulePrefDef p = new ModulePrefDef();
            p.type = tag;
            p.name = attrStr(e, "name", "");
            p.tab = attrStr(e, "tab", "");
            p.desc = attrStr(e, "desc", "");
            p.defaultValue = attrStr(e, "default", "");
            for (String o : attrArray(e, "list")) {
                if (o != null && !o.isEmpty()) p.options.add(o);
            }
            if (p.options.isEmpty()) {
                for (String o : attrArray(e, "values")) {
                    if (o != null && !o.isEmpty()) p.options.add(o);
                }
            }
            if (!p.name.isEmpty()) modulePrefs.add(p);
            return;
        }
        if ("GlobalOptions".equals(tag)) {
            globalOptionsDescription = attrStr(e, "description", "");
            nonOwnerUnmaskableMode = parseHybridMode(attrStr(e, "nonOwnerUnmaskable", "Never"), "Never");
            autoReportMode = parseHybridMode(attrStr(e, "autoReport", "Always"), "Always");
            chatterHtmlSupportMode = parseHybridMode(attrStr(e, "chatterHTMLSupport", "Never"), "Never");
            hotKeysOnClosedWindowsMode = parseHybridMode(attrStr(e, "hotKeysOnClosedWindows", "Never"), "Never");
            inventoryForAllMode = parseHybridMode(attrStr(e, "inventoryForAll", "Always"), "Always");
            sendToLocationMoveTrailsMode = parseHybridMode(attrStr(e, "sendToLocationMoveTrails", "Never"), "Never");
            showMarkMovedMode = parseHybridMode(attrStr(e, "showMarkMoved",
                attrStr(e, "markMoved", "Use Preferences Setting")), "Use Preferences Setting");
            soundGlobalMuteMode = parseHybridMode(attrStr(e, "soundGlobalMute", "Use Preferences Setting"),
                "Use Preferences Setting");
            soundWakeupMuteMode = parseHybridMode(attrStr(e, "soundWakeupMute", "Use Preferences Setting"),
                "Use Preferences Setting");
            nonOwnerUnmaskable = "Always".equals(nonOwnerUnmaskableMode);
            autoReport = !"Never".equals(autoReportMode);
            chatterHtmlSupport = "Always".equals(chatterHtmlSupportMode);
            hotKeysOnClosedWindows = "Always".equals(hotKeysOnClosedWindowsMode);
            inventoryForAll = !"Never".equals(inventoryForAllMode);
            sendToLocationMoveTrails = "Always".equals(sendToLocationMoveTrailsMode);
            showMarkMoved = !"Never".equals(showMarkMovedMode);
            soundGlobalMute = "Always".equals(soundGlobalMuteMode);
            soundWakeupMute = "Always".equals(soundWakeupMuteMode);
            centerOnMove = attrBool(e, "centerOnMove", true);
            translatableSupport = attrBool(e, "translatableSupport", true);
            storeLeadingZeroIntegersAsStrings = attrBool(e, "storeLeadingZeroIntegersAsStrings", false);
            purgeBlankPropertyPrompts = attrBool(e, "purgeBlankPropertyPrompts", true);
            disablePieceIndexing = attrBool(e, "disablePieceIndexing", false);
            minMaxHeap = parseIntAttr(attrStr(e, "minMaxHeap", "0"), 0);
            playerIdFormat = attrStr(e, "playerIdFormat", "");
            // Designer-defined module preferences are children of GlobalOptions.
            for (Element c : children(e)) {
                if (c.getTagName().startsWith("VASSAL.preferences.")) {
                    walk(c, currentMap, g);
                }
            }
            return;
        }
        if ("TurnTracker".equals(tag)) {
            TurnTrackerModel tm = TurnTrackerModel.parse(e);
            if (tm.id == null || tm.id.isEmpty()) {
                tm.id = "TurnTracker" + turnTrackers.size();
            }
            tm.reset();
            turnTrackers.add(tm);
            return;
        }
        if ("Zoomer".equals(tag)) {
            String levels = e.getAttribute("zoomLevels");
            if (levels != null && !levels.isEmpty()) {
                for (String s : Seq.split(levels, ',')) {
                    try {
                        float f = Float.parseFloat(s.trim());
                        if (f > 0f && !zoomLevels.contains(f)) zoomLevels.add(f);
                    } catch (Exception ignored) {
                    }
                }
            }
            return;
        }
        if ("HidePiecesButton".equals(tag)) {
            ToolbarDef td = new ToolbarDef();
            td.type = tag;
            td.name = "HidePiecesButton";
            td.mapName = currentMap == null || currentMap.name == null ? "" : currentMap.name;
            td.buttonText = e.hasAttribute("buttonText") ? e.getAttribute("buttonText") : "";
            td.text = td.buttonText;
            // Desktop HidePiecesButton swaps to showingIcon on game start; when no
            // custom text is set the toolbar button is icon-only.
            String showing = e.hasAttribute("showingIcon") ? e.getAttribute("showingIcon")
                : (e.hasAttribute("icon") ? e.getAttribute("icon") : "");
            td.icon = showing;
            if (td.text.isEmpty() && td.icon.isEmpty()) td.text = "隐藏/显示棋子";
            td.tooltip = attrStr(e, "tooltip", "");
            td.hotkey = attrStr(e, "hotkey", "");
            toolbar.add(td);
            return;
        }
        if ("ModulePlugin".equals(tag) || "Plugin".equals(tag)) {
            modulePlugins.add(e.getAttribute("name").isEmpty() ? tag : e.getAttribute("name"));
            for (Element c : children(e)) {
                walk(c, currentMap, g);
            }
            return;
        }
        if ("StartupGlobalKeyCommand".equals(tag)) {
            StartupCommandDef sd = new StartupCommandDef();
            sd.name = e.getAttribute("name");
            sd.hotkey = e.getAttribute("hotkey");
            sd.buttonHotkey = e.getAttribute("buttonHotkey");
            sd.filter = e.getAttribute("filter");
            sd.reportFormat = e.getAttribute("reportFormat");
            sd.reportSingle = attrBool(e, "reportSingle", true);
            sd.suppressSounds = attrBool(e, "suppressSounds", false);
            sd.parameters = e.getAttribute("parameters");
            sd.whenToApply = attrStr(e, "whenToApply", "everyLaunchOfSession");
            sd.globalHotkey = attrStr(e, "globalHotkey", "");
            sd.hotkeyOrKeyCommand = attrStr(e, "hotkeyOrKeyCommand", "sendKeyCommand");
            sd.target = attrStr(e, "target", "");
            if (!sd.name.isEmpty() || !sd.hotkey.isEmpty() || !sd.globalHotkey.isEmpty()) {
                startupCommands.add(sd);
            }
            return;
        }
        if (isToolbarComponent(tag)) {
            ToolbarDef td = new ToolbarDef();
            td.type = tag;
            td.name = e.getAttribute("name");
            td.localizedName = i18n.localizedConfigureName(e, "name", td.name);
            td.mapName = currentMap == null || currentMap.name == null ? "" : currentMap.name;
            if ("ToolbarMenu".equals(tag) || "MultiActionButton".equals(tag)) {
                // ToolbarMenu/MultiActionButton use the legacy "text" attribute; an
                // explicit empty text hides the button (unless it carries an icon).
                if (e.hasAttribute("text")) {
                    td.text = e.getAttribute("text");
                } else if (e.hasAttribute("buttonText")) {
                    td.text = e.getAttribute("buttonText");
                } else {
                    td.text = "ToolbarMenu".equals(tag) ? "菜单" : "组合按钮";
                }
                td.buttonText = td.text;
            } else {
                td.buttonText = e.getAttribute("buttonText");
                td.text = td.buttonText.isEmpty() ? e.getAttribute("text") : td.buttonText;
            }
            td.tooltip = e.getAttribute("tooltip");
            td.icon = e.getAttribute("icon");
            td.faces = e.getAttribute("faces");
            td.reportFormat = e.getAttribute("reportFormat");
            td.menuItems = e.getAttribute("menuItems");
            td.hotkey = e.getAttribute("hotkey");
            td.buttonHotkey = e.getAttribute("buttonHotkey");
            td.filter = e.getAttribute("filter");
            td.nDice = Math.max(1, (int) parseFloat(e.getAttribute("nDice"), 1f));
            td.nSides = Math.max(1, (int) parseFloat(e.getAttribute("nSides"), 6f));
            td.plus = (int) parseFloat(e.getAttribute("plus"), 0f);
            td.numeric = "true".equals(e.getAttribute("numeric"));
            td.reportTotal = "true".equals(e.getAttribute("reportTotal"));
            td.addToTotal = (int) parseFloat(e.getAttribute("addToTotal"), 0f);
            td.sortDice = "true".equals(e.getAttribute("sortDice"));
            td.promptAlways = attrBool(e, "prompt", false);
            td.lockDice = attrBool(e, "lockDice", false);
            td.lockSides = attrBool(e, "lockSides", false);
            td.lockPlus = attrBool(e, "lockPlus", false);
            td.lockAdd = attrBool(e, "lockAdd", false);
            td.keepDice = attrBool(e, "keepDice", false);
            td.keepOption = attrStr(e, "keepOption", ">");
            td.keepCount = parseIntAttr(attrStr(e, "keepCount", "1"), 1);
            td.reportResultAsText = attrBool(e, "resultChatter", true);
            td.chatResultFormat = attrStr(e, "format", td.chatResultFormat);
            td.reportResultInWindow = attrBool(e, "resultWindow", false);
            td.reportResultInButton = attrBool(e, "resultButton", false);
            td.windowTitleResultFormat = attrStr(e, "windowTitleResultFormat", td.windowTitleResultFormat);
            td.windowWidth = parseIntAttr(attrStr(e, "windowX", "100"), 100);
            td.windowHeight = parseIntAttr(attrStr(e, "windowY", "100"), 100);
            String bgColor = attrStr(e, "backgroundColor", "");
            if (!bgColor.isEmpty()) {
                td.backgroundColor = parseColorInt(bgColor, 0xFF000000);
                td.hasBackgroundColor = true;
            }
            td.description = attrStr(e, "description", "");
            if ("SpecialDiceButton".equals(tag)) {
                for (Element dc : children(e)) {
                    if (!"SpecialDie".equals(local(dc))) continue;
                    SpecialDieDef sd = new SpecialDieDef();
                    sd.name = attrStr(dc, "name", "");
                    sd.format = attrStr(dc, "format", "$result$");
                    for (Element fc : children(dc)) {
                        if (!"SpecialDieFace".equals(local(fc))) continue;
                        SpecialDieFaceDef f = new SpecialDieFaceDef();
                        f.text = attrStr(fc, "text", attrStr(fc, "name", ""));
                        f.value = parseIntAttr(attrStr(fc, "value", attrStr(fc, "numericalValue", "0")), 0);
                        f.icon = attrStr(fc, "icon", "");
                        f.image = attrStr(fc, "image", "");
                        sd.faces.add(f);
                    }
                    td.specialDice.add(sd);
                }
            }
            td.tooltip = e.getAttribute("tooltip");
            td.propertyGate = e.getAttribute("propertyGate");
            td.canDisable = "true".equals(e.getAttribute("canDisable"));
            td.target = attrStr(e, "target", "");
            if ("DoActionButton".equals(tag)) {
                td.doReport = "true".equals(e.getAttribute("doReport"));
                td.doReportFormat = e.getAttribute("reportFormat");
                td.doSound = "true".equals(e.getAttribute("doSound"));
                td.soundClip = e.getAttribute("soundClip");
                td.doHotkey = "true".equals(e.getAttribute("doHotkey"));
                td.hotkeys = e.getAttribute("hotkeys");
                td.doLoop = "true".equals(e.getAttribute("doLoop"));
                td.loopType = attrStr(e, "loopType", "counted");
                td.loopCount = attrStr(e, "loopCount", "1");
                td.whileExpression = e.getAttribute("whileExpression");
                td.untilExpression = e.getAttribute("untilExpression");
                td.preLoopKey = e.getAttribute("preLoopKey");
                td.postLoopKey = e.getAttribute("postLoopKey");
                td.hasIndex = "true".equals(e.getAttribute("index"));
                td.indexProperty = e.getAttribute("indexProperty");
                td.indexStart = attrStr(e, "indexStart", "1");
                td.indexStep = attrStr(e, "indexStep", "1");
            }
            toolbar.add(td);
            return;
        }
        if ("ChartWindow".equals(tag)) {
            ModuleWindowDef w = new ModuleWindowDef();
            w.type = tag;
            w.name = e.getAttribute("name");
            w.localizedName = i18n.localizedConfigureName(e, "name", w.name);
            w.text = e.hasAttribute("text") ? e.getAttribute("text") : e.getAttribute("buttonText");
            w.tooltip = e.getAttribute("tooltip");
            w.icon = e.hasAttribute("icon") ? e.getAttribute("icon") : "";
            collectCharts(e, w);
            windows.add(w);
            // ChartWindow may also host TabWidget/PanelWidget piece palettes.
            for (Element c : children(e)) {
                if (!"Chart".equals(local(c))) walk(c, currentMap, g);
            }
            return;
        }
        if ("NotesWindow".equals(tag)) {
            ModuleWindowDef w = new ModuleWindowDef();
            w.type = tag;
            w.name = e.getAttribute("name");
            w.localizedName = i18n.localizedConfigureName(e, "name", w.name);
            if (e.hasAttribute("buttonText")) {
                w.text = e.getAttribute("buttonText");
            } else if (e.hasAttribute("text")) {
                w.text = e.getAttribute("text");
            } else {
                w.text = w.name;
            }
            w.tooltip = e.getAttribute("tooltip");
            w.icon = e.hasAttribute("icon") ? e.getAttribute("icon") : "";
            windows.add(w);
            return;
        }
        if ("AboutScreen".equals(tag)) {
            String fn = e.getAttribute("fileName");
            if (!fn.isEmpty()) {
                aboutFile = fn;
                aboutTitle = e.getAttribute("title");
            }
            return;
        }
        if ("HelpFile".equals(tag)) {
            String fn = e.getAttribute("fileName");
            if (!fn.isEmpty()) {
                helpFiles.add(new String[]{fn, e.getAttribute("title")});
            }
            return;
        }
        if ("BrowserPDFFile".equals(tag)) {
            String fn = attrStr(e, "pdfFile", attrStr(e, "fileName", ""));
            if (!fn.isEmpty()) {
                pdfFiles.add(new String[]{fn, attrStr(e, "title", fn)});
            }
            return;
        }
        if ("BrowserHelpFile".equals(tag)) {
            String page = attrStr(e, "startingPage", "");
            if (!page.isEmpty()) {
                browserHelpFiles.add(new String[]{page, attrStr(e, "title", attrStr(e, "name", page))});
            }
            return;
        }
        if ("DrawPile".equals(tag)) {
            DrawPileDef dp = new DrawPileDef();
            dp.name = e.getAttribute("name");
            dp.localizedName = i18n.localizedConfigureName(e, "name", dp.name);
            dp.owningBoard = e.getAttribute("owningBoard");
            dp.x = (float) attrDouble(e, "x", 0);
            dp.y = (float) attrDouble(e, "y", 0);
            dp.width = (float) attrDouble(e, "width", 40);
            dp.height = (float) attrDouble(e, "height", 40);
            dp.faceDown = attrStr(e, "faceDown", "Always");
            dp.mapName = currentMap == null ? "" : currentMap.name;
            parseDrawPileConfig(e, dp);
            parseDeckCommands(e, dp);
            drawPiles.add(dp);
            if (currentMap != null) {
                collectDrawPileCards(e, currentMap, dp.x, dp.y, dp.name, dp);
            }
            return;
        }

        if ("PlayerRoster".equals(tag)) {
            for (Element c : children(e)) {
                if ("entry".equals(local(c))) {
                    String side = c.getTextContent();
                    if (side != null) {
                        side = side.trim();
                        if (!side.isEmpty()) {
                            sides.add(side);
                        }
                    }
                }
            }
            return;
        }

        if ("PredefinedSetup".equals(tag)) {
            PredefinedSetupDef ps = new PredefinedSetupDef();
            ps.name = e.getAttribute("name");
            ps.localizedName = i18n.localizedConfigureName(e, "name", ps.name);
            ps.file = e.getAttribute("file");
            ps.useFile = "true".equals(e.getAttribute("useFile"));
            ps.isMenu = "true".equals(e.getAttribute("isMenu"));
            ps.description = e.getAttribute("description");
            if (!ps.name.isEmpty()) {
                predefinedSetups.add(ps);
                if (currentSetupMenu != null) {
                    ps.parent = currentSetupMenu;
                    currentSetupMenu.children.add(ps);
                }
            }
            PredefinedSetupDef prev = currentSetupMenu;
            if (!ps.name.isEmpty()) currentSetupMenu = ps;
            for (Element c : children(e)) {
                walk(c, currentMap, g);
            }
            currentSetupMenu = prev;
            return;
        }

        if ("ActionScript".equals(tag) || "GeneralScript".equals(tag)) {
            String name = e.getAttribute("name");
            String script = e.getAttribute("script");
            if (!name.isEmpty() && script != null) {
                if ("ActionScript".equals(tag)) actionScripts.put(name, script);
                else generalScripts.put(name, script);
            }
            return;
        }
        if ("PrototypeDefinition".equals(tag)) {
            String pn = e.getAttribute("name");
            String text = e.getTextContent();
            if (!pn.isEmpty() && text != null) {
                prototypes.put(pn, text);
            }
            return;
        }

        if (isMapTag(tag)) {
            MapDef md = new MapDef();
            md.name = e.getAttribute("mapName");
            if (md.name.isEmpty()) {
                md.name = e.getAttribute("name");
            }
            md.localizedName = i18n.localizedConfigureName(e, "mapName", md.name);
            md.buttonName = e.hasAttribute("buttonName") ? e.getAttribute("buttonName") : "Map";
            md.buttonTooltip = attrStr(e, "tooltip", "");
            md.buttonIcon = e.hasAttribute("icon") ? e.getAttribute("icon") : "/images/map.gif";
            md.buttonHotkey = attrStr(e, "hotkey", "");
            md.launch = "true".equals(e.getAttribute("launch"));
            md.fileName = e.getAttribute("name");
            md.embedded = "WidgetMap".equals(tag);
            md.allowMultiple = attrBool(e, "allowMultiple", false);
            md.viewsEnabled = attrBool(e, "ViewsEnabled", false);
            md.markMovedOption = attrStr(e, "markMoved", "Always");
            md.moveKey = attrStr(e, "moveKey", "");
            md.markUnmovedHotkey = attrStr(e, "markUnmovedHotkey", "");
            md.markUnmovedReport = attrStr(e, "markUnmovedReport", "");
            md.markUnmovedText = attrStr(e, "markUnmovedText", "");
            md.markUnmovedIcon = attrStr(e, "markUnmovedIcon", "");
            md.markUnmovedTooltip = attrStr(e, "markUnmovedTooltip", "");
            md.showKey = attrStr(e, "showKey", "");
            md.hideKey = attrStr(e, "hideKey", "");
            md.edgeWidth = Math.max(0, parseIntAttr(attrStr(e, "edgeWidth", "0"), 0));
            md.edgeHeight = Math.max(0, parseIntAttr(attrStr(e, "edgeHeight", "0"), 0));
            md.moveWithinFormat = attrStr(e, "moveWithinFormat", "");
            md.moveToFormat = attrStr(e, "moveToFormat", "");
            md.createFormat = attrStr(e, "createFormat", "");
            md.changeFormat = attrStr(e, "changeFormat", "$message$");
            md.selectionColor = parseColorInt(attrStr(e, "color", "255,213,79"), 0xFFFFD54F);
            md.selectionThickness = parseIntAttr(attrStr(e, "thickness", "2"), 2);
            md.suppressAuto = attrBool(e, "suppressAuto", false);
            md.onlyReportChangedLocation = attrBool(e, "onlyReportChangedLocation", false);
            if ("PrivateMap".equals(tag) || "PlayerHand".equals(tag)) {
                md.privateMap = true;
                md.playerHand = "PlayerHand".equals(tag);
                md.privateVisibleToAll = "true".equalsIgnoreCase(e.getAttribute("visible"));
                md.useBoards = e.getAttribute("useBoards");
                for (String owner : attrArray(e, "side")) {
                    if (owner != null && !owner.isEmpty() && !md.privateSides.contains(owner)) {
                        md.privateSides.add(owner);
                    }
                }
            }
            parseMapContents(e, md, g);
            if (md.viewsEnabled && md.ocsViews.isEmpty()) {
                MapDef.OcsView mv = new MapDef.OcsView();
                mv.name = "Main";
                md.ocsViews.add(mv);
            }
            maps.add(md);
            return;
        }

        if ("SetupStack".equals(tag) && currentMap != null) {
            float x = parseFloat(e.getAttribute("x"), 0f);
            float y = parseFloat(e.getAttribute("y"), 0f);
            String loc = e.getAttribute("location");
            collectSlotPieces(e, currentMap, x, y, loc);
            return;
        }

        if (isPieceSlotTag(tag) && !(e.getParentNode() instanceof Element && "SetupStack".equals(local((Element) e.getParentNode())))) {
            String def = e.getTextContent();
            if (def != null && def.contains("+/")) {
                PalettePiece pp = new PalettePiece();
                pp.entryName = entryName;
                pp.gpId = e.getAttribute("gpid");
                pp.group = g == null ? "" : g;
                pp.pieceDef = def;
                palette.add(pp);
            }
            return;
        }

        for (Element c : children(e)) {
            walk(c, currentMap, g);
        }
    }

    private void parseMapContents(Element mapEl, MapDef md, String group) {
        String bg = mapEl.getAttribute("backgroundcolor");
        if (bg != null && !bg.isEmpty()) {
            String[] p = bg.split(",");
            if (p.length >= 3) {
                try {
                    int r = Integer.parseInt(p[0].trim());
                    int g = Integer.parseInt(p[1].trim());
                    int b = Integer.parseInt(p[2].trim());
                    md.backgroundColor = 0xFF000000 | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
                } catch (NumberFormatException ignored) {
                }
            }
        }
        for (Element c : children(mapEl)) {
            parseMapChild(c, md, group);
        }
    }

    /** Parse one child component of a Map (also reused for extension mounting). */
    private void parseMapChild(Element c, MapDef md, String group) {
            String tag = local(c);
            if ("BoardPicker".equals(tag)) {
                for (Element sc : children(c)) {
                    if (!"setup".equals(local(sc))) continue;
                    String setup = sc.getTextContent();
                    if (setup == null || setup.trim().isEmpty()) continue;
                    Seq.Decoder sd = new Seq.Decoder(setup.trim(), '\t');
                    if (sd.hasMoreTokens()) sd.nextToken(); // command/map prefix
                    while (sd.hasMoreTokens()) {
                        String token = sd.nextToken("");
                        if (token.isEmpty()) break;
                        List<String> np = Seq.split(token, '/');
                        String boardName = np.isEmpty() ? "" : np.get(0);
                        boolean rev = np.size() > 1 && "rev".equals(np.get(1));
                        int col = sd.nextInt(0);
                        int row = sd.nextInt(0);
                        BoardPick pick = new BoardPick();
                        pick.name = boardName;
                        pick.reversed = rev;
                        pick.col = col;
                        pick.row = row;
                        md.boardPickerSetup.add(pick);
                    }
                }
                for (Element b : children(c)) {
                    if (isBoardTag(local(b))) {
                        BoardDef bd = new BoardDef();
                        bd.name = b.getAttribute("name");
                        bd.localizedName = i18n.localizedConfigureName(b, "name", bd.name);
                        bd.image = b.getAttribute("image");
                        bd.reversible = "true".equals(b.getAttribute("reversible"));
                        bd.width = parseIntAttr(attrStr(b, "width", "0"), 0);
                        bd.height = parseIntAttr(attrStr(b, "height", "0"), 0);
                        if ("SetupBoard".equals(local(b))) {
                            bd.setupBoard = true;
                            bd.setupPieceWidth = parseIntAttr(attrStr(b, "PieceWidth", "100"), 100);
                            bd.setupPieceHeight = parseIntAttr(attrStr(b, "PieceHeight", "100"), 100);
                        }
                        parseBoardGrid(b, bd);
                        md.possibleBoards.add(bd);
                    }
                }
            } else if ("SetupStack".equals(tag)) {
                float x = parseFloat(c.getAttribute("x"), 0f);
                float y = parseFloat(c.getAttribute("y"), 0f);
                String loc = c.getAttribute("location");
                collectSlotPieces(c, md, x, y, loc);
            } else if (isStackMetricsTag(tag)) {
                md.exSepX = parseIntAttr(c.getAttribute("exSepX"), 6);
                md.exSepY = parseIntAttr(c.getAttribute("exSepY"), 18);
                md.unexSepX = parseIntAttr(c.getAttribute("unexSepX"), 2);
                md.unexSepY = parseIntAttr(c.getAttribute("unexSepY"), 4);
            } else if ("HandMetrics".equals(tag)) {
                md.handSepX = parseIntAttr(attrStr(c, "exSepX", "12"), 12);
            } else if ("CounterDetailViewer".equals(tag)) {
                md.counterDetailViewers.add(parseCounterDetailViewer(c));
            } else if ("LOS_Thread".equals(tag)) {
                LosThreadDef lt = parseLosThread(c, md);
                md.losThreads.add(lt);
            } else if ("HighlightLastMoved".equals(tag)) {
                md.highlightLastMoved = attrBool(c, "enabled", true);
                md.highlightLastMovedColor = parseColorInt(attrStr(c, "color", "255,0,0"), 0xFFFF0000);
                md.highlightLastMovedThickness = parseIntAttr(attrStr(c, "thickness", "2"), 2);
            } else if ("Flare".equals(tag)) {
                FlareDef f = new FlareDef();
                f.id = "Flare" + (flareCounter++);
                f.name = attrStr(c, "flareName", "Flare");
                f.description = attrStr(c, "description", "");
                f.key = attrStr(c, "flareKey", "keyAlt");
                f.color = parseColorInt(attrStr(c, "circleColor", "255,0,0"), 0xFFFF0000);
                f.circleSize = parseIntAttr(attrStr(c, "circleSize", "100"), 100);
                f.circleScale = attrBool(c, "circleScale", true);
                f.pulses = parseIntAttr(attrStr(c, "flarePulses", "6"), 6);
                try {
                    f.pulsesPerSec = Double.parseDouble(attrStr(c, "flarePulsesPerSec", "3"));
                } catch (Exception ignored) {
                }
                f.reportFormat = attrStr(c, "reportFormat", "");
                f.noAnimation = attrBool(c, "noFlareAnimation", false);
                md.flares.add(f);
            } else if ("LocationHighlighter".equals(tag)) {
                LocationHighlighterDef h = new LocationHighlighterDef();
                h.color = parseColorInt(attrStr(c, "color", "255,0,0"), 0xFFFF0000);
                h.duration = parseIntAttr(attrStr(c, "duration", "2000"), 2000);
                h.radius = parseIntAttr(attrStr(c, "radius", "60"), 60);
                h.thickness = parseIntAttr(attrStr(c, "thickness", "3"), 3);
                md.locationHighlighter = h;
            } else if ("LookAt".equals(tag)) {
                LookAtDef la = new LookAtDef();
                la.size = parseIntAttr(attrStr(c, "circlesize", "100"), 100);
                int r = parseIntAttr(attrStr(c, "colorred", "255"), 255);
                int g = parseIntAttr(attrStr(c, "colorgreen", "0"), 0);
                int b = parseIntAttr(attrStr(c, "colorblue", "0"), 0);
                la.color = 0xFF000000 | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
                md.lookAt = la;
            } else if ("PieceRecenterer".equals(tag)) {
                MapButtonDef mb = new MapButtonDef();
                mb.type = "PieceRecenterer";
                mb.buttonText = c.hasAttribute("text") ? c.getAttribute("text")
                    : (c.hasAttribute("buttonText") ? c.getAttribute("buttonText") : "居中棋子");
                mb.tooltip = attrStr(c, "tooltip", "");
                mb.icon = attrStr(c, "icon", "/images/recenter.gif");
                mb.hotkey = attrStr(c, "buttonHotkey", attrStr(c, "hotkey", ""));
                md.mapButtons.add(mb);
            } else if ("MoveCameraButton".equals(tag)) {
                MapButtonDef mb = new MapButtonDef();
                mb.type = "MoveCameraButton";
                mb.buttonText = c.hasAttribute("buttonText") ? c.getAttribute("buttonText")
                    : (c.hasAttribute("text") ? c.getAttribute("text") : "移动视角");
                mb.tooltip = attrStr(c, "tooltip", "");
                mb.icon = attrStr(c, "icon", "/images/recenter.gif");
                mb.hotkey = attrStr(c, "buttonHotkey", attrStr(c, "hotkey", ""));
                mb.moveCameraMode = attrStr(c, "moveCameraMode", "L");
                mb.zoom = attrStr(c, "zoom", "");
                mb.boardName = attrStr(c, "boardName", "");
                mb.xPos = attrStr(c, "xPos", "0");
                mb.yPos = attrStr(c, "yPos", "0");
                mb.zoneName = attrStr(c, "zoneName", "");
                mb.gridLocation = attrStr(c, "gridLocation", "");
                mb.regionName = attrStr(c, "regionName", "");
                mb.propertyFilter = attrStr(c, "propertyFilter", "");
                mb.xOffset = attrStr(c, "xOffset", "0");
                mb.yOffset = attrStr(c, "yOffset", "0");
                md.mapButtons.add(mb);
            } else if ("MassKeyCommand".equals(tag)) {
                MapButtonDef mb = new MapButtonDef();
                mb.type = tag;
                mb.buttonText = c.hasAttribute("buttonText") ? c.getAttribute("buttonText")
                    : (c.hasAttribute("text") ? c.getAttribute("text") : "");
                mb.tooltip = attrStr(c, "tooltip", "");
                mb.icon = attrStr(c, "icon", "");
                mb.hotkey = attrStr(c, "buttonHotkey", "");
                mb.keyCommand = attrStr(c, "hotkey", "");
                mb.filter = attrStr(c, "filter", "");
                mb.property = attrStr(c, "property", "");
                mb.propValue = attrStr(c, "propValue", "");
                mb.condition = attrStr(c, "condition", "");
                mb.reportFormat = attrStr(c, "reportFormat", "");
                mb.singleMap = attrBool(c, "singleMap", true);
                mb.target = attrStr(c, "target", "");
                md.mapButtons.add(mb);
            } else if ("ImageSaver".equals(tag) || "TextSaver".equals(tag)) {
                MapButtonDef mb = new MapButtonDef();
                mb.type = tag;
                // ImageSaver/TextSaver default to an empty button text; modules
                // normally pair that with a camera icon (icon-only button).
                mb.buttonText = c.hasAttribute("buttonText") ? c.getAttribute("buttonText")
                    : (c.hasAttribute("text") ? c.getAttribute("text")
                    : ("TextSaver".equals(tag) ? "保存地图文本" : ""));
                mb.tooltip = attrStr(c, "tooltip", "");
                mb.icon = c.hasAttribute("icon") ? c.getAttribute("icon")
                    : ("ImageSaver".equals(tag) ? "/images/camera.gif" : "");
                mb.hotkey = attrStr(c, "hotkey", "");
                md.mapButtons.add(mb);
            } else if ("MapShader".equals(tag) || "TerrainMapShader".equals(tag) || "RsrMapShader".equals(tag)) {
                MapShaderDef sh = parseMapShader(c);
                sh.terrainShader = "TerrainMapShader".equals(tag);
                if ("RsrMapShader".equals(tag)) sh.rulesClass = "rsr.RsrMapShader";
                md.mapShaders.add(sh);
            } else if ("LayeredPieceCollection".equals(tag)) {
                md.layeredCollection = parseLayeredPieceCollection(c, md);
            } else if ("SelectionHighlighters".equals(tag)) {
                for (Element hc : children(c)) {
                    if ("SelectionHighlighter".equals(local(hc))) {
                        md.selectionHighlighters.add(parseSelectionHighlighter(hc));
                    }
                }
            } else if ("GlobalMap".equals(tag)) {
                md.globalMap = parseGlobalMap(c);
            } else {
                walk(c, md, group);
            }
    }

    private static MapShaderDef parseMapShader(Element e) {
        MapShaderDef s = new MapShaderDef();
        s.name = attrStr(e, "name", "MapShader");
        s.alwaysOn = attrBool(e, "alwaysOn", false);
        s.startsOn = attrBool(e, "startsOn", false);
        s.buttonText = e.hasAttribute("buttonText") ? e.getAttribute("buttonText")
            : (e.hasAttribute("text") ? e.getAttribute("text") : "");
        s.tooltip = attrStr(e, "tooltip", "");
        s.icon = e.hasAttribute("icon") ? e.getAttribute("icon") : "/images/shading.gif";
        s.hotkey = attrStr(e, "hotkey", "");
        s.addToMapToolbar = attrBool(e, "addToMapToolbar", false);
        s.boards = attrStr(e, "boards", "Yes");
        for (String b : attrArray(e, "boardList")) {
            if (b != null && !b.isEmpty()) s.boardList.add(b);
        }
        s.type = attrStr(e, "type", "Foreground");
        s.drawOver = attrBool(e, "drawOver", false);
        s.pattern = attrStr(e, "pattern", "25%");
        s.color = parseColorInt(attrStr(e, "color", "0,0,0"), 0xFF000000);
        s.image = attrStr(e, "image", "");
        s.scaleImage = attrBool(e, "scaleImage", false);
        s.opacity = Math.max(0, Math.min(100, parseIntAttr(attrStr(e, "opacity", "100"), 100)));
        s.border = attrBool(e, "border", false);
        s.borderColor = parseColorInt(attrStr(e, "borderColor", "0,0,0"), 0xFF000000);
        s.borderWidth = Math.max(0, parseIntAttr(attrStr(e, "borderWidth", "1"), 1));
        s.borderOpacity = Math.max(0, Math.min(100, parseIntAttr(attrStr(e, "borderOpacity", "100"), 100)));
        s.rulesClass = attrStr(e, "rules_class", "");
        s.rulesParams = attrStr(e, "rules_params", "");
        s.reset();
        return s;
    }

    private static LayeredPieceCollectionDef parseLayeredPieceCollection(Element e, MapDef md) {
        LayeredPieceCollectionDef l = new LayeredPieceCollectionDef();
        l.property = attrStr(e, "property", "");
        l.description = attrStr(e, "description", "");
        for (String s : attrArray(e, "layerOrder")) {
            if (s != null && !s.trim().isEmpty()) l.layerOrder.add(s.trim());
        }
        if (md != null) {
            for (Element c : children(e)) {
                if ("LayerControl".equals(local(c))) {
                    LayerControlDef lc = new LayerControlDef();
                    lc.name = attrStr(c, "name", "");
                    lc.buttonText = c.hasAttribute("buttonText") ? c.getAttribute("buttonText")
                        : (c.hasAttribute("text") ? c.getAttribute("text")
                        : (lc.name.isEmpty() ? "Layer Control" : lc.name));
                    lc.tooltip = attrStr(c, "tooltip", "");
                    lc.icon = attrStr(c, "icon", "");
                    lc.hotkey = attrStr(c, "hotkey", "");
                    lc.command = attrStr(c, "command", "Reset All Layers");
                    lc.skip = attrBool(c, "skip", true);
                    lc.description = attrStr(c, "description", "");
                    for (String s : attrArray(c, "layers")) {
                        if (s != null && !s.trim().isEmpty()) lc.layers.add(s.trim());
                    }
                    md.layerControls.add(lc);
                }
            }
        }
        return l;
    }

    private static SelectionHighlighterDef parseSelectionHighlighter(Element e) {
        SelectionHighlighterDef h = new SelectionHighlighterDef();
        h.name = attrStr(e, "name", "");
        h.match = attrStr(e, "match", "");
        h.color = parseColorInt(attrStr(e, "color", "255,0,0"), 0xFFFF0000);
        h.thickness = parseIntAttr(attrStr(e, "thickness", "3"), 3);
        h.useImage = attrBool(e, "useImage", false);
        h.image = attrStr(e, "image", "");
        h.xoffset = parseIntAttr(attrStr(e, "xoffset", "0"), 0);
        h.yoffset = parseIntAttr(attrStr(e, "yoffset", "0"), 0);
        return h;
    }

    private static GlobalMapDef parseGlobalMap(Element e) {
        GlobalMapDef g = new GlobalMapDef();
        g.tooltip = attrStr(e, "tooltip", "");
        g.buttonText = e.hasAttribute("buttonText") ? e.getAttribute("buttonText")
            : (e.hasAttribute("text") ? e.getAttribute("text") : "");
        g.icon = e.hasAttribute("icon") ? e.getAttribute("icon") : "/images/overview.gif";
        g.hotkey = attrStr(e, "hotkey", "");
        g.scale = attrDouble(e, "scale", 0.19444444);
        g.color = parseColorInt(attrStr(e, "color", "0,0,0"), 0xFF000000);
        return g;
    }

    private static int parseColorInt(String s, int def) {
        if (s == null || s.trim().isEmpty()) return def;
        String v = s.trim();
        if (!v.contains(",")) {
            try {
                String hex = v.startsWith("#") ? v.substring(1) : v;
                if (hex.length() == 6) return 0xFF000000 | Integer.parseInt(hex, 16);
                if (hex.length() == 8) return (int) Long.parseLong(hex, 16);
            } catch (NumberFormatException ignored) {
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
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static LosThreadDef parseLosThread(Element e, MapDef md) {
        LosThreadDef d = new LosThreadDef();
        d.name = attrStr(e, "threadName", attrStr(e, "name", "LOS"));
        d.label = attrStr(e, "label", attrStr(e, "buttonText", d.name));
        d.tooltip = attrStr(e, "tooltip", "");
        d.icon = attrStr(e, "iconName", attrStr(e, "icon", d.icon));
        d.hotkey = attrStr(e, "hotkey", "");
        d.report = attrStr(e, "report", d.report);
        d.persistence = attrStr(e, "persistence", d.persistence);
        d.persistentIcon = attrStr(e, "persistentIconName", d.icon);
        d.global = attrStr(e, "global", d.global);
        d.snapStart = attrBool(e, "snapStart", false);
        d.snapEnd = attrBool(e, "snapEnd", false);
        d.drawRange = attrBool(e, "drawRange", false);
        d.rangeScale = parseIntAttr(attrStr(e, "scale", "0"), 0);
        d.rangeRounding = attrStr(e, "round", d.rangeRounding);
        d.hideCounters = attrBool(e, "hideCounters", false);
        d.hideOpacity = parseIntAttr(attrStr(e, "hideOpacity", "0"), 0);
        d.losThickness = parseIntAttr(attrStr(e, "losThickness", "1"), 1);
        d.threadColor = parseColorInt(attrStr(e, "threadColor", "0,0,0"), 0xFF000000);
        d.rangeFg = parseColorInt(attrStr(e, "rangeFg", "255,255,255"), 0xFFFFFFFF);
        d.rangeBg = parseColorInt(attrStr(e, "rangeBg", "0,0,0"), 0xFF000000);
        d.id = attrStr(e, "id", "");
        if (d.id.isEmpty()) {
            d.id = "LOS_Thread" + (md == null ? 0 : md.losThreads.size());
        }
        return d;
    }

    private static CounterDetailDef parseCounterDetailViewer(Element e) {
        CounterDetailDef d = new CounterDetailDef();
        d.version = attrStr(e, "version", "");
        d.showGraph = attrBool(e, "showgraph", true);
        d.showGraphSingle = attrBool(e, "showgraphsingle", false);
        d.showText = attrBool(e, "showtext", false);
        d.showTextSingle = attrBool(e, "showtextsingle", false);
        d.minDisplayPieces = parseIntAttr(attrStr(e, "minDisplayPieces", "2"), 2);
        if (d.showGraphSingle || d.showTextSingle) {
            if (d.minDisplayPieces > 1) d.minDisplayPieces = 1;
        }
        d.hotkey = attrStr(e, "hotkey", "");
        d.delay = parseIntAttr(attrStr(e, "delay", "700"), 700);
        d.propertyFilter = attrStr(e, "propertyFilter", "");
        d.showDeck = attrBool(e, "showDeck", false);
        d.showNumberFromDeck = parseIntAttr(attrStr(e, "showNumberFromDeck",
            attrStr(e, "showDeckDepth", "1")), 1);
        d.showDeckMasked = attrBool(e, "showDeckMasked", false);
        d.showMoveSelected = attrBool(e, "showMoveSelectde", attrBool(e, "showMoveSelected", false));
        d.showNoStack = attrBool(e, "showNoStack", false);
        d.showNonMovable = attrBool(e, "showNonMovable", false);
        d.showOverlap = attrBool(e, "showOverlap", false);
        d.unrotatePieces = attrBool(e, "unrotatePieces", false);
        d.display = attrStr(e, "display", "from top-most layer only");
        String layers = attrStr(e, "layerList", "");
        for (String s : Seq.split(layers, ',')) {
            if (s != null && !s.trim().isEmpty()) d.layerList.add(s.trim());
        }
        d.summaryReportFormat = attrStr(e, "summaryReportFormat", "$LocationName$");
        d.counterReportFormat = attrStr(e, "counterReportFormat", "");
        d.emptyHexReportFormat = attrStr(e, "emptyHexReportForma",
            attrStr(e, "emptyHexReportFormat", "$LocationName$"));
        d.showTerrainBeneath = attrStr(e, "showTerrainBeneath", "never");
        d.showTerrainWidth = parseIntAttr(attrStr(e, "showTerrainWidth", "150"), 150);
        d.showTerrainHeight = parseIntAttr(attrStr(e, "showTerrainHeight", "150"), 150);
        d.showTerrainZoom = attrDouble(e, "showTerrainZoom", 1.0);
        d.showTerrainSnappy = attrBool(e, "showTerrainSnappy", true);
        d.showTerrainText = attrStr(e, "showTerrainText", "$LocationName$");
        d.fgColor = parseColorInt(attrStr(e, "fgColor", "0,0,0"), 0xFF000000);
        String bg = attrStr(e, "bgColor", "");
        if (!bg.isEmpty()) {
            d.bgColor = parseColorInt(bg, 0x00000000);
            d.bgColorSet = true;
        }
        d.borderColor = parseColorInt(attrStr(e, "borderColor", "0,0,0"), 0xFF000000);
        d.fontSize = parseIntAttr(attrStr(e, "fontSize", "9"), 9);
        d.extraTextPadding = parseIntAttr(attrStr(e, "extraTextPadding", "0"), 0);
        d.borderWidth = parseIntAttr(attrStr(e, "borderWidth", "0"), 0);
        d.borderThickness = parseIntAttr(attrStr(e, "borderThickness", "2"), 2);
        d.borderInnerThickness = parseIntAttr(attrStr(e, "borderInnerThickness", "2"), 2);
        d.centerText = attrBool(e, "centerText", false);
        d.centerAll = attrBool(e, "centerAll", false);
        d.combineCounterSummary = attrBool(e, "combineCounterSummary", false);
        d.onlyShowFirstSummary = attrBool(e, "onlyShowFirstSummary", false);
        d.verticalOffset = parseIntAttr(attrStr(e, "verticalOffset", "0"), 0);
        d.verticalTopText = parseIntAttr(attrStr(e, "verticalTopText", "5"), 5);
        d.verticalBottomText = parseIntAttr(attrStr(e, "verticalBottomText", "10"), 10);
        d.stretchWidthSummary = attrBool(e, "stretchWidthSummary", false);
        d.stretchWidthPieces = attrBool(e, "stretchWidthPieces", false);
        d.zoomLevel = attrDouble(e, "zoomlevel", 1.0);
        d.graphicsZoom = attrDouble(e, "graphicsZoom", 1.0);
        d.centerPiecesVertically = attrBool(e, "centerPiecesVertically", false);
        d.showOnlyTopOfStack = attrBool(e, "showOnlyTopOfStack", false);
        d.enableHTML = attrBool(e, "enableHTML", false);
        d.stopAfterShowing = attrBool(e, "stopAfterShowing", false);
        boolean hasVal = "true".equalsIgnoreCase(attrStr(e, "hasValue", "true"));
        if (!hasVal) {
            d.showGraph = false;
            d.showText = false;
        }
        return d;
    }

    private static float[] parsePath(String path) {
        if (path == null || path.trim().isEmpty()) {
            return null;
        }
        String[] pts = path.split(";");
        java.util.ArrayList<Float> vals = new java.util.ArrayList<>();
        for (String pt : pts) {
            String[] xy = pt.trim().split(",");
            if (xy.length < 2) {
                continue;
            }
            try {
                vals.add(Float.parseFloat(xy[0].trim()));
                vals.add(Float.parseFloat(xy[1].trim()));
            } catch (NumberFormatException ignored) {
            }
        }
        if (vals.size() < 6) {
            return null;
        }
        float[] out = new float[vals.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = vals.get(i);
        }
        return out;
    }

    private static double attrDouble(Element e, String name, double def) {
        String v = e.getAttribute(name);
        if (v == null || v.isEmpty()) {
            return def;
        }
        try {
            return Double.parseDouble(v.trim());
        } catch (NumberFormatException ex) {
            return def;
        }
    }

    private static String parseHybridMode(String v, String def) {
        if (v == null || v.isEmpty()) return def;
        String t = v.trim();
        if ("Always".equalsIgnoreCase(t) || "true".equalsIgnoreCase(t)) return "Always";
        if ("Never".equalsIgnoreCase(t) || "false".equalsIgnoreCase(t)) return "Never";
        if ("Use Preferences Setting".equalsIgnoreCase(t)) return "Use Preferences Setting";
        return def;
    }

    private static String attrStr(Element e, String name, String def) {
        String v = e.getAttribute(name);
        return v == null || v.isEmpty() ? def : v;
    }

    private static boolean attrBool(Element e, String name, boolean def) {
        return "true".equalsIgnoreCase(attrStr(e, name, def ? "true" : "false"));
    }

    private static String[] attrArray(Element e, String name) {
        String v = e.getAttribute(name);
        if (v == null || v.isEmpty()) return new String[0];
        List<String> out = Seq.split(v, ',');
        return out.toArray(new String[0]);
    }

    private void parseDrawPileConfig(Element e, DrawPileDef dp) {
        dp.drawOutline = attrBool(e, "draw", dp.drawOutline);
        dp.outlineColor = attrStr(e, "color", dp.outlineColor);
        dp.allowMultiple = attrBool(e, "allowMultiple", dp.allowMultiple);
        dp.allowSelect = attrBool(e, "allowSelect", dp.allowSelect);
        dp.drawFaceUp = attrBool(e, "drawFaceUp", dp.drawFaceUp);
        dp.reversible = attrBool(e, "reversible", dp.reversible);
        dp.persistable = attrBool(e, "canSave", dp.persistable);
        dp.selectDisplayProperty = attrStr(e, "selectDisplayProperty", dp.selectDisplayProperty);
        dp.selectSortProperty = attrStr(e, "selectSortProperty", dp.selectSortProperty);
        dp.restrictOption = attrBool(e, "restrictOption", dp.restrictOption);
        dp.restrictExpression = attrStr(e, "restrictExpression", dp.restrictExpression);
        dp.restrictAccess = attrBool(e, "deckRestrictAccess", dp.restrictAccess);
        dp.owners = attrArray(e, "deckOwners");
        dp.maxStack = parseIntAttr(attrStr(e, "maxStack", "10"), dp.maxStack);
        dp.expressionCounting = attrBool(e, "expressionCounting", dp.expressionCounting);
        dp.countExpressions = attrArray(e, "countExpressions");
        dp.hotkeyOnEmpty = attrBool(e, "hotkeyOnEmpty", dp.hotkeyOnEmpty);
        dp.emptyHotkey = attrStr(e, "emptyHotkey", "");
        dp.shuffleOption = attrStr(e, "shuffle", dp.shuffleOption);
        dp.shuffleCommand = attrStr(e, "shuffleCommand", dp.shuffleCommand);
        dp.shuffleMsgFormat = attrStr(e, "shuffleFormat", "");
        dp.shuffleKey = attrStr(e, "shuffleHotkey", "");
        dp.reverseCommand = attrStr(e, "reverseCommand", dp.reverseCommand);
        dp.reverseMsgFormat = attrStr(e, "reverseFormat", "");
        dp.reverseKey = attrStr(e, "reverseHotkey", "");
        dp.faceDownMsgFormat = attrStr(e, "faceDownFormat", "");
        dp.faceUpMsgFormat = attrStr(e, "faceUpReportFormat", "");
        dp.faceUpMessage = attrStr(e, "faceUpMessage", dp.faceUpMessage);
        dp.faceDownMessage = attrStr(e, "faceDownMessage", dp.faceDownMessage);
        dp.drawMultipleMessage = attrStr(e, "drawMultipleMessage", dp.drawMultipleMessage);
        dp.drawSpecificMessage = attrStr(e, "drawSpecificMessage", dp.drawSpecificMessage);
        dp.faceUpKey = attrStr(e, "faceUpHotkey", "");
        dp.faceDownKey = attrStr(e, "faceDownHotkey", "");
        dp.faceFlipKey = attrStr(e, "faceFlipHotkey", "");
        dp.saveMessage = attrStr(e, "saveMessage", dp.saveMessage);
        dp.saveKey = attrStr(e, "saveHotkey", "");
        dp.saveReport = attrStr(e, "saveReportFormat", dp.saveReport);
        dp.loadMessage = attrStr(e, "loadMessage", dp.loadMessage);
        dp.loadKey = attrStr(e, "loadHotkey", "");
        dp.loadReport = attrStr(e, "loadReportFormat", dp.loadReport);
        dp.reshufflable = attrBool(e, "reshufflable", false);
        dp.reshuffleCommand = attrStr(e, "reshuffleCommand", "");
        dp.reshuffleTarget = attrStr(e, "reshuffleTarget", "");
        dp.reshuffleMsgFormat = attrStr(e, "reshuffleMessage", "");
        dp.reshuffleKey = attrStr(e, "reshuffleHotkey", "");
        dp.description = attrStr(e, "description", "");
    }

    private void parseDeckCommands(Element parent, DrawPileDef dp) {
        for (Element c : children(parent)) {
            String t = local(c);
            if ("CardSlot".equals(t) || isPieceSlotTag(t)) continue;
            if ("DeckGlobalKeyCommand".equals(t)) {
                DeckCommandDef d = new DeckCommandDef();
                d.type = "globalkey";
                d.name = attrStr(c, "name", "");
                d.localizedName = i18n.localizedConfigureName(c, "name", d.name);
                String mt = attrStr(c, "menuText", "");
                d.menuText = mt.isEmpty() ? d.localizedName : mt;
                d.hotkey = attrStr(c, "hotkey", "");
                d.filter = attrStr(c, "filter", "");
                d.deckCount = attrStr(c, "deckCount", "-1");
                d.reportFormat = attrStr(c, "reportFormat", "");
                d.reportSingle = attrBool(c, "reportSingle", true);
                d.suppressSounds = attrBool(c, "suppressSounds", false);
                d.parameters = attrStr(c, "parameters", "");
                d.description = attrStr(c, "description", "");
                dp.deckCommands.add(d);
            } else if ("DeckSendKeyCommand".equals(t)) {
                DeckCommandDef d = new DeckCommandDef();
                d.type = "send";
                d.name = attrStr(c, "name", "");
                d.localizedName = i18n.localizedConfigureName(c, "name", d.name);
                String mt = attrStr(c, "menuText", "");
                d.menuText = mt.isEmpty() ? d.localizedName : mt;
                d.description = attrStr(c, "description", "");
                d.hotkey = attrStr(c, "hotkey", "");
                d.reportFormat = attrStr(c, "reportFormat", "");
                d.variableDeck = attrBool(c, "variableDeck", false);
                d.targetDeck = attrStr(c, "targetDeck", "");
                d.deckExpression = attrStr(c, "deckExpression", "{}");
                d.sendMatching = attrBool(c, "sendMatching", false);
                d.matchExpression = attrStr(c, "matchExpression", "{}");
                d.limitTotal = attrBool(c, "limitTotal", false);
                d.limitExpression = attrStr(c, "limitExpression", "{}");
                d.stop = attrBool(c, "stop", false);
                d.stopExpression = attrStr(c, "stopExpression", "{}");
                d.stopInclude = attrBool(c, "stopInclude", false);
                d.applyOnMove = attrBool(c, "applyOnMove", false);
                dp.deckCommands.add(d);
            } else if ("DeckSortKeyCommand".equals(t)) {
                DeckCommandDef d = new DeckCommandDef();
                d.type = "sort";
                d.name = attrStr(c, "name", "");
                d.localizedName = i18n.localizedConfigureName(c, "name", d.name);
                String mt = attrStr(c, "menuText", "");
                d.menuText = mt.isEmpty() ? d.localizedName : mt;
                d.description = attrStr(c, "description", "");
                d.hotkey = attrStr(c, "hotkey", "");
                d.reportFormat = attrStr(c, "reportFormat", "");
                d.sortParameters = attrStr(c, "sortParameters", "");
                dp.deckCommands.add(d);
            } else {
                parseDeckCommands(c, dp);
            }
        }
    }

    private static void parseGridNumbering(GridArea g, Element parent) {
        for (Element c : children(parent)) {
            String t = local(c);
            if (!"HexGridNumbering".equals(t) && !"ObliqueHexGridNumbering".equals(t)
                && !"SquareGridNumbering".equals(t)) {
                continue;
            }
            g.hasNumbering = true;
            g.numOblique = "ObliqueHexGridNumbering".equals(t);
            String first = attrStr(c, "first", "H");
            g.numFirst = first.isEmpty() ? 'H' : first.charAt(0);
            g.numSep = attrStr(c, "sep", "");
            String ht = attrStr(c, "hType", "N");
            String vt = attrStr(c, "vType", "N");
            g.hNumType = ht.isEmpty() ? 'N' : ht.charAt(0);
            g.vNumType = vt.isEmpty() ? 'N' : vt.charAt(0);
            g.hLeading = parseIntAttr(attrStr(c, "hLeading", "1"), 1);
            g.vLeading = parseIntAttr(attrStr(c, "vLeading", "1"), 1);
            g.hOff = parseIntAttr(attrStr(c, "hOff", "1"), 1);
            g.vOff = parseIntAttr(attrStr(c, "vOff", "1"), 1);
            g.hDescending = "true".equalsIgnoreCase(c.getAttribute("hDescend"));
            g.vDescending = "true".equalsIgnoreCase(c.getAttribute("vDescend"));
            g.numStagger = !"false".equalsIgnoreCase(c.getAttribute("stagger"));
            g.numVisible = "true".equalsIgnoreCase(c.getAttribute("visible"));
            g.numFontSize = parseIntAttr(attrStr(c, "fontSize", "9"), 9);
            g.numColor = parseColorInt(attrStr(c, "color", "0,0,0"), 0xFF000000);
            g.locationFormat = attrStr(c, "locationFormat", "$gridLocation$");
        }
    }

    private static GridArea parseHexGrid(Element e) {
        GridArea g = new GridArea();
        g.gridType = GridArea.TYPE_HEX;
        g.dx = attrDouble(e, "dx", 100.0);
        g.dy = attrDouble(e, "dy", 100.0);
        g.ox = attrDouble(e, "x0", 0.0);
        g.oy = attrDouble(e, "y0", 0.0);
        g.sideways = "true".equals(e.getAttribute("sideways"));
        g.terrainGrid = "TerrainHexGrid".equals(local(e));
        g.snapTo = !"false".equals(e.getAttribute("snapTo"));
        g.edgesLegal = "true".equals(e.getAttribute("edgesLegal"));
        g.cornersLegal = "true".equals(e.getAttribute("cornersLegal"));
        parseGridNumbering(g, e);
        return g;
    }

    private static GridArea parseRegionGrid(Element e) {
        GridArea g = new GridArea();
        g.gridType = GridArea.TYPE_REGION;
        String snap = e.getAttribute("snapto");
        if (snap.isEmpty()) {
            snap = e.getAttribute("snapTo");
        }
        g.snapTo = !"false".equalsIgnoreCase(snap);
        for (Element c : children(e)) {
            if ("Region".equals(local(c))) {
                float x = (float) attrDouble(c, "originx", attrDouble(c, "x", 0));
                float y = (float) attrDouble(c, "originy", attrDouble(c, "y", 0));
                g.regions.add(new float[]{x, y});
                g.regionNames.add(c.getAttribute("name"));
            }
        }
        return g;
    }

    private static GridArea parseSquareGrid(Element e) {
        GridArea g = new GridArea();
        g.gridType = GridArea.TYPE_SQUARE;
        g.dx = attrDouble(e, "dx", 48.0);
        g.dy = attrDouble(e, "dy", 48.0);
        g.ox = attrDouble(e, "x0", 24.0);
        g.oy = attrDouble(e, "y0", 24.0);
        g.snapTo = !"false".equalsIgnoreCase(e.getAttribute("snapTo"));
        g.edgesLegal = "true".equalsIgnoreCase(e.getAttribute("edgesLegal"));
        g.cornersLegal = "true".equalsIgnoreCase(e.getAttribute("cornersLegal"));
        g.squareManhattan = "Manhattan".equalsIgnoreCase(e.getAttribute("range"));
        parseGridNumbering(g, e);
        return g;
    }

    private void parseBoardGrid(Element boardEl, BoardDef bd) {
        for (Element g : children(boardEl)) {
            String tag = local(g);
            if ("HexGrid".equals(tag) || "TerrainHexGrid".equals(tag)) {
                GridArea a = parseHexGrid(g);
                a.polygon = null;
                bd.backgroundGrid = a;
            } else if ("RegionGrid".equals(tag)) {
                GridArea a = parseRegionGrid(g);
                a.polygon = null;
                bd.backgroundGrid = a;
            } else if ("SquareGrid".equals(tag)) {
                GridArea a = parseSquareGrid(g);
                a.polygon = null;
                bd.backgroundGrid = a;
            } else if ("ZonedGrid".equals(tag)) {
                parseZonedGrid(g, bd);
            }
        }
    }

    private void parseZonedGrid(Element g, BoardDef bd) {
        for (Element z : children(g)) {
            String zt = local(z);
            if ("Zone".equals(zt) || "OcsHexZone".equals(zt) || "OcsSideZone".equals(zt)
                || "OcsAirZone".equals(zt) || "OcsAirZoneKorea".equals(zt)) {
                String zoneName = attrStr(z, "name", "");
                float[] zonePath = parsePath(z.getAttribute("path"));
                ZoneInfo zi = new ZoneInfo();
                zi.name = zoneName;
                zi.path = zonePath;
                if ("OcsHexZone".equals(zt)) { zi.ocsZoneKind = 1; zi.ocsHex = attrStr(z, "hex", ""); }
                else if ("OcsSideZone".equals(zt)) { zi.ocsZoneKind = 2; zi.ocsSideName = attrStr(z, "side", "Neutral"); }
                else if ("OcsAirZone".equals(zt)) { zi.ocsZoneKind = 3; for (String s : attrArray(z, "entrypoints")) if (s != null && !s.isEmpty()) zi.ocsEntryPoints.add(s); }
                else if ("OcsAirZoneKorea".equals(zt)) { zi.ocsZoneKind = 4; for (String s : attrArray(z, "entrypoints")) if (s != null && !s.isEmpty()) zi.ocsEntryPoints.add(s); }
                zi.useHighlight = attrBool(z, "useHighlight", false);
                zi.highlightProperty = attrStr(z, "highlightProperty", "");
                zi.locationFormat = attrStr(z, "locationFormat", "$name$");
                if (zonePath != null && zonePath.length >= 2) {
                    float sx = 0f;
                    float sy = 0f;
                    int n = zonePath.length / 2;
                    for (int i = 0; i < n; i++) {
                        sx += zonePath[i * 2];
                        sy += zonePath[i * 2 + 1];
                    }
                    zi.cx = sx / n;
                    zi.cy = sy / n;
                }
                GridArea area = null;
                String useParentGrid = "";
                for (Element zc : children(z)) {
                    String t2 = local(zc);
                    if ("HexGrid".equals(t2) || "TerrainHexGrid".equals(t2)) {
                        area = parseHexGrid(zc);
                    } else if ("RegionGrid".equals(t2)) {
                        area = parseRegionGrid(zc);
                    } else if ("SquareGrid".equals(t2)) {
                        area = parseSquareGrid(zc);
                    } else if ("ZoneProperty".equals(t2) || "MutableProperty".equals(t2)) {
                        String pn = attrStr(zc, "name", "");
                        if (!pn.isEmpty()) {
                            zi.properties.put(pn, attrStr(zc, "initialValue", attrStr(zc, "value", "")));
                        }
                    } else if ("ZonedGridHighlighter".equals(t2)) {
                        parseZonedGridHighlighter(zc, bd);
                    }
                }
                if (area == null && zi.useHighlight) {
                    // Zones with useParentGrid inherit the grid but still need a
                    // rendering record for highlighting.
                    area = new GridArea();
                    area.gridType = GridArea.TYPE_NONE;
                }
                if (area != null) {
                    area.name = zoneName;
                    area.polygon = zonePath;
                    area.useHighlight = zi.useHighlight;
                    area.highlightProperty = zi.highlightProperty;
                    bd.zones.add(area);
                }
                bd.zoneInfos.add(zi);
            } else if ("ZonedGridHighlighter".equals(zt)) {
                parseZonedGridHighlighter(z, bd);
            } else if ("HexGrid".equals(zt) || "TerrainHexGrid".equals(zt)) {
                GridArea a = parseHexGrid(z);
                a.polygon = null;
                bd.backgroundGrid = a;
            } else if ("RegionGrid".equals(zt)) {
                GridArea a = parseRegionGrid(z);
                a.polygon = null;
                bd.backgroundGrid = a;
            } else if ("SquareGrid".equals(zt)) {
                GridArea a = parseSquareGrid(z);
                a.polygon = null;
                bd.backgroundGrid = a;
            }
        }
    }

    private void parseZonedGridHighlighter(Element e, BoardDef bd) {
        bd.hasZoneHighlighter = true;
        for (Element hc : children(e)) {
            if (!"ZoneHighlight".equals(local(hc))) continue;
            ZoneHighlightDef h = new ZoneHighlightDef();
            h.name = attrStr(hc, "name", "");
            String cs = attrStr(hc, "color", "");
            if (!cs.isEmpty()) {
                h.color = parseColorInt(cs, 0x80FF0000);
                h.hasColor = true;
            } else {
                h.color = 0x00000000;
                h.hasColor = false;
            }
            h.coverage = attrStr(hc, "coverage", "Entire Zone");
            h.width = parseIntAttr(attrStr(hc, "width", "1"), 1);
            h.style = attrStr(hc, "style", "Plain");
            h.image = attrStr(hc, "image", "");
            h.opacity = Math.max(0, Math.min(100, parseIntAttr(attrStr(hc, "opacity", "100"), 100)));
            if (!h.name.isEmpty()) bd.zoneHighlights.put(h.name, h);
        }
    }

    private void collectDrawPileCards(Element parent, MapDef md, float x, float y, String loc, DrawPileDef dp) {
        for (Element c : children(parent)) {
            String t = local(c);
            if ("CardSlot".equals(t) || isPieceSlotTag(t)) {
                String def = c.getTextContent();
                if (def != null && def.contains("+/")) {
                    SetupPiece sp = new SetupPiece();
                    sp.x = x;
                    sp.y = y;
                    sp.location = loc == null ? "" : loc;
                    sp.entryName = c.getAttribute("entryName");
                    sp.pieceDef = def;
                    sp.deckId = "dp:" + md.name + ":" + Math.round(x) + ":" + Math.round(y) + ":"
                        + (loc == null ? "" : loc);
                    sp.boardName = dp == null || dp.owningBoard == null ? "" : dp.owningBoard;
                    sp.deckName = dp == null || dp.name == null ? "" : dp.name;
                    sp.deckFaceDown = dp != null && !"Never".equalsIgnoreCase(dp.faceDown)
                        && !"MenuDefaultUp".equalsIgnoreCase(dp.faceDown);
                    md.setupPieces.add(sp);
                }
            } else {
                collectDrawPileCards(c, md, x, y, loc, dp);
            }
        }
    }

    private void collectSlotPieces(Element stackEl, MapDef md, float x, float y, String loc) {
        boolean useGridLoc = attrBool(stackEl, "useGridLocation", false);
        String owningBoard = attrStr(stackEl, "owningBoard", "");
        List<Element> stack = new ArrayList<>();
        stack.add(stackEl);
        for (int i = 0; i < stack.size(); i++) {
            Element el = stack.get(i);
            for (Element c : children(el)) {
                String tag = local(c);
                if (isPieceSlotTag(tag)) {
                    String def = c.getTextContent();
                    if (def != null && def.contains("+/")) {
                        SetupPiece sp = new SetupPiece();
                        sp.x = x;
                        sp.y = y;
                        sp.location = loc;
                        sp.useGridLocation = useGridLoc;
                        sp.boardName = owningBoard;
                        sp.entryName = c.getAttribute("entryName");
                        sp.pieceDef = def;
                        md.setupPieces.add(sp);
                    }
                } else if ("CardSlot".equals(tag)) {
                    // CardSlot extends PieceSlot in VASSAL: inside a SetupStack it is just a stacked piece.
                    String def = c.getTextContent();
                    if (def != null && def.contains("+/")) {
                        SetupPiece sp = new SetupPiece();
                        sp.x = x;
                        sp.y = y;
                        sp.location = loc;
                        sp.useGridLocation = useGridLoc;
                        sp.boardName = owningBoard;
                        sp.entryName = c.getAttribute("entryName");
                        sp.pieceDef = def;
                        md.setupPieces.add(sp);
                    }
                } else {
                    stack.add(c);
                }
            }
        }
    }

    private static int parseIntAttr(String s, int def) {
        if (s == null || s.trim().isEmpty()) {
            return def;
        }
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static float parseFloat(String s, float def) {
        try {
            return Float.parseFloat(s.trim());
        } catch (Exception e) {
            return def;
        }
    }

    public void close() {
        try {
            if (zip != null) {
                zip.close();
            }
        } catch (Exception ignored) {
        }
        for (ZipFile ez : extensionZips) {
            try {
                if (ez != null) ez.close();
            } catch (Exception ignored) {
            }
        }
        extensionZips.clear();
    }
}
