package org.vassalengine.android;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.TextPaint;
import android.util.Log;
import android.view.GestureDetector;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewConfiguration;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;
import VASSAL.android.player.ChessClockModel;
import VASSAL.android.player.GPiece;
import VASSAL.android.player.GridArea;
import VASSAL.android.player.GridSnap;
import VASSAL.android.player.OcsRuntime;
import VASSAL.android.player.Seq;
import VASSAL.android.player.PieceDecoder;
import VASSAL.android.player.Trait;
import VASSAL.android.player.TurnTrackerModel;
import VASSAL.android.player.VmodModule;
import VASSAL.android.player.VsavLoader;
import VASSAL.android.player.VsavWriter;

public class BoardView extends View {
    public interface Listener {
        void onSelectionChanged(GPiece p);
        void onRequestMenu(GPiece p);
        default void onLog(String message) {
        }

        default void promptValue(GPiece p, Trait t, String prompt, String current,
                                 boolean numeric, int min, int max, boolean wrap,
                                 java.util.function.Consumer<String> onResult) {
        }

        default void editLabel(GPiece p, Trait t) {
        }

        default void fireGlobalHotKey(String keyId) {
        }

        default void playSound(String clipName) {
        }

        default void onStateCommitted() {
        }

        default void onVassalSyncRequest(String requesterId, String requesterName) {
        }

        default void onVassalReport(String text) {
        }

        default void onVassalDiceRoll(String rollerId, String rollerName, String value) {
        }

        default void onVassalRosterChanged() {
        }

        default void onVassalPrivateChat(String senderId, String senderName, String text) {
        }

        default void onVassalInvite(String inviterName, String inviterId, String room) {
        }

        default void editTable(GPiece p, Trait t) {
        }

        default void editPropertySheet(GPiece p, Trait t) {
        }
        default void onTurnTrackerChanged() {
        }
        default void onMapSideChanged() {
        }
        default void onChessClockChanged() {
        }
        default void onFlareTriggered(VmodModule.MapDef md, VmodModule.FlareDef def, float wx, float wy, String report) {
        }
        default void onSpecialDiceResults(String id, int[] rolls) {
        }
        default void onGameReport(String report) {
        }
        default void onMapWindowTools(VmodModule.MapDef md) {
        }
        default void onOpenHtmlChart(VmodModule.ChartDef chart) {
        }
        default void onCustomOnlineCommand(String command) {
        }
        default void promptChoice(GPiece p, Trait t, String prompt, String current,
                                  java.util.List<String> options,
                                  java.util.function.Consumer<String> onResult) {
        }
    }

    private static final String TAG = "VassalPlayer";
    private VmodModule module;
    private VmodModule.MapDef map;
    private List<GPiece> pieces = new ArrayList<>();
    private GPiece selected;
    private ContainerInfo selectedDeck;
    private Listener listener;
    private final Paint piecePaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Paint boardPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Paint selPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float scale = 1f;
    private float tx = 0f;
    private float ty = 0f;
    private float fitScale = 1f;
    private float mapW = 1000f;
    private float mapH = 1000f;
    private float[] boardLefts = new float[0];
    private float[] boardTops = new float[0];
    private boolean initialFitPending = true;
    private boolean fitMode = true;
    private final Paint badgeBg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint badgeText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int sbMode;
    private float sbStartX, sbStartY, sbStartTx, sbStartTy;
    private File saveDir;
    private final Map<String, List<GPiece>> mapPieces = new HashMap<>();
    private final Set<String> loadedMaps = new HashSet<>();
    private final LinkedHashMap<String, String> globalProps = new LinkedHashMap<>();
    private final List<String> logLines = new ArrayList<>();
    private String localPlayerName = "我";
    private String localPlayerSide = "";
    private String localPlayerId = "me";
    private static class UndoEntry {
        String beforeSnapshot;
        String afterSnapshot;
        String forwardCommands = "";
        String inverseCommands = "";
        String label = "";
    }
    private final List<UndoEntry> undoStack = new ArrayList<>();
    private final List<TurnTrackerModel> turnTrackers = new ArrayList<>();
    private ChessClockModel chessClock;
    private long lastClockTick;
    private String onlineBaselineClock = "";
    private String onlineBaselineLos = "";
    private final java.util.Random rng = new java.util.Random();
    private final List<String> vlogCommands = new ArrayList<>();
    private int vlogIndex;
    private final List<UndoEntry> redoStack = new ArrayList<>();
    private String dragBefore;

    // ---- Original VASSAL Node protocol online synchronization ----
    private boolean onlineMode;
    private boolean piecesVisible = true;
    private boolean applyingOnline;
    private boolean lastOnlineStreamFailed;
    private long nextOnlineId = System.currentTimeMillis() * 1000L;
    private static class PieceWire {
        String type = "";
        String state = "";
        String sig = "";
        String map = "";
        float x;
        float y;
    }
    private static class ContainerInfo {
        String map = "";
        float x;
        float y;
        boolean deck;
        boolean faceDown;
        String deckType = "";
        final List<String> children = new ArrayList<>();
    }
    private static class PendingAdd {
        GPiece piece;
        String id;
    }
    private final Map<String, PieceWire> onlineBaseline = new HashMap<>();
    private final Map<String, String> onlineBaselineProps = new HashMap<>();
    private final Map<String, String> onlineBaselineContainers = new LinkedHashMap<>();
    private final Map<String, String> onlineBaselineTurns = new LinkedHashMap<>();
    private final Map<String, ContainerInfo> restoreContainers = new LinkedHashMap<>();
    private final Map<String, Boolean> onlineContainerDeck = new HashMap<>();
    private final List<PendingAdd> restorePending = new ArrayList<>();
    private final Map<String, GPiece> onlineOffMap = new LinkedHashMap<>();
    private final LinkedHashMap<String, String[]> onlineRoster = new LinkedHashMap<>();
    private boolean restoringOnline;

    private ScaleGestureDetector scaleDetector;
    private GestureDetector gestureDetector;
    private int touchSlop;
    private float downX, downY, lastX, lastY;
    private int mode; // 0 none, 1 pan, 2 drag piece, 3 transform
    private GPiece dragPiece;
    private float dragOffX, dragOffY;
    private float dragStartX, dragStartY;
    private boolean dragStarted;
    private float lastFocusX, lastFocusY;
    private boolean lastFocusSet;
    private boolean movedDuringGesture;
    private int pointerCount;

    private static class ExpandedStack {
        float anchorX;
        float anchorY;
        final List<GPiece> order;
        ExpandedStack(float ax, float ay, List<GPiece> o) {
            anchorX = ax;
            anchorY = ay;
            order = o;
        }
    }
    private ExpandedStack expandedStack;
    private RectF expandedCollapseRect;
    private boolean dragFromExpanded;
    private ExpandedStack dragPrevExpanded;
    private float dragVisualX, dragVisualY;
    private final List<GPiece> dragGroup = new ArrayList<>();
    private final List<float[]> dragGroupStart = new ArrayList<>();
    // OCS DragHandlerReplace flight cursor range (aircraft drag from AirZone / entrypoints).
    private VASSAL.android.player.OcsRuntime.FlightInfo flightInfo;
    private String flightRangeText = "";
    private float flightScreenX, flightScreenY;
    private static class FlareAnim {
        float x;
        float y;
        long start;
        VmodModule.FlareDef def;
        String mapName;
    }
    private final List<FlareAnim> flareAnims = new ArrayList<>();
    private final Set<GPiece> lastMovedPieces = java.util.Collections.newSetFromMap(
        new java.util.IdentityHashMap<GPiece, Boolean>());
    // LayeredPieceCollection runtime state (per map): bottom layer index and disabled layer keys.
    private final Map<String, Integer> layerBottomIndex = new HashMap<>();
    private final Map<String, Set<String>> layerDisabled = new HashMap<>();
    private volatile boolean suspendDraw;
    private boolean markMovedPref = true;
    public boolean autoReportEnabled = true;
    public boolean sendToLocationMoveTrails = false;
    public boolean inventoryVisibleToAll = true;
    public String playerIdFormat = "";

    /** Floating map windows for VASSAL maps marked launch=true (e.g. 增援 / 部队战损). */
    private static class MapWindow {
        VmodModule.MapDef md;
        RectF rect = new RectF();
        RectF contentRect = new RectF();
        RectF closeRect = new RectF();
        RectF toolsRect = new RectF();
        float titleH;
        float worldW;
        float worldH;
        float fitScale = 1f;
        float fitTx;
        float fitTy;
        final List<Float> boardLefts = new ArrayList<>();
        final List<Float> boardTops = new ArrayList<>();
        final Map<GPiece, float[]> handVisual = new HashMap<>();
    }
    private final List<MapWindow> mapWindows = new ArrayList<>();
    private MapWindow activeWindowTouch;
    private int windowTouchMode; // 0 none, 1 move window, 2 piece, 3 close, 6 select deck
    private GPiece windowDragPiece;
    private ContainerInfo windowTouchDeck;
    private boolean windowPieceCanDrag;
    private boolean windowPieceDragging;
    private float windowDownX, windowDownY;
    private float windowGrabX, windowGrabY;
    private float windowPieceStartX, windowPieceStartY;
    private float windowPieceOffX, windowPieceOffY;
    private String windowDragBefore;

    /** Floating VASSAL ChartWindow: image/html charts plus embedded WidgetMap counter trays. */
    private static class ChartWin {
        VmodModule.ModuleWindowDef def;
        final List<VmodModule.WindowItem> items = new ArrayList<>();
        final RectF rect = new RectF();
        final RectF contentRect = new RectF();
        final RectF closeRect = new RectF();
        final RectF zoomInRect = new RectF();
        final RectF zoomOutRect = new RectF();
        final RectF tabBarRect = new RectF();
        final List<RectF> tabRects = new ArrayList<>();
        final Map<Integer, float[]> transforms = new HashMap<>();
        int active = 0;
        float titleH;
        float tabH;
        float tabScrollX;
        float totalTabWidth;
        String bitmapKey = "";
        int bitmapItem = -1;
        int bitmapGen = 0;
        Bitmap chartBitmap;
        boolean chartLoading;
    }
    private static final int CW_NONE = 0;
    private static final int CW_MOVE = 1;
    private static final int CW_RESIZE = 2;
    private static final int CW_CLOSE = 3;
    private static final int CW_TAB = 4;
    private static final int CW_CONTENT = 5;
    private static final int CW_PIECE = 6;
    private static final int CW_PINCH = 7;
    private static final int CW_HTML = 8;
    private static final int CW_ZOOM_IN = 9;
    private static final int CW_ZOOM_OUT = 10;
    private final List<ChartWin> chartWindows = new ArrayList<>();
    private ChartWin activeChart;
    /** True only while the current gesture began inside a floating ChartWindow. */
    private boolean chartTouchActive;
    private int cwMode = CW_NONE;
    private int cwResizeEdges;
    private final RectF cwStartRect = new RectF();
    private float cwDownX, cwDownY;
    private float cwGrabX, cwGrabY;
    private float cwPanStartX, cwPanStartY, cwStartPanX, cwStartPanY;
    private float cwTabStartScroll, cwTabDownX;
    private int cwDownTab = -1;
    private boolean cwTabDragged;
    private GPiece cwDragPiece;
    private VmodModule.MapDef cwDragMap;
    private String cwDragBefore;
    private float cwDragOffX, cwDragOffY;
    private float cwDragStartX, cwDragStartY;
    private boolean cwDragMoved;
    private float cwPinchStartDist, cwPinchStartScale;
    private float cwPinchWorldX, cwPinchWorldY;
    private long cwLastTapTime;
    private float cwLastTapX, cwLastTapY;
    private VmodModule.LosThreadDef losDef;
    private VmodModule.MapDef losMap;
    private boolean losActive, losVisible, losPersisting, losDragging;
    private float losAx, losAy, losBx, losBy;
    private String losFrom = "", losTo = "", losRangeText = "";
    // Custom map components: pmeier82.vassal.LocationHighlighter / PBU.LookAt
    private int highlightKind; // 1 = LocationHighlighter, 2 = LookAt (2s circle)
    private VmodModule.MapDef highlightMap;
    private float highlightX, highlightY;
    private int highlightColor = 0xFFFF0000;
    private int highlightThickness = 3;
    private float highlightRadius = 60f;
    private long highlightUntil;
    private final Runnable highlightEndRunnable = new Runnable() {
        @Override public void run() {
            highlightKind = 0;
            highlightUntil = 0L;
            invalidate();
        }
    };

    public BoardView(Context context) {
        super(context);
        setFocusable(true);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        badgeBg.setColor(0xE62F5D8A);
        badgeText.setColor(0xFFFFFFFF);
        badgeText.setTextAlign(Paint.Align.CENTER);
        badgeText.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        scaleDetector = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector d) {
                float f = d.getScaleFactor();
                if (Float.isNaN(f) || f <= 0f) {
                    return false;
                }
                float ns = Math.max(0.03f, Math.min(16f, scale * f));
                float factor = ns / scale;
                float fx = d.getFocusX();
                float fy = d.getFocusY();
                tx = fx - (fx - tx) * factor;
                ty = fy - (fy - ty) * factor;
                scale = ns;
                fitMode = false;
                invalidate();
                return true;
            }
        });
        gestureDetector = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) {
                return true;
            }

            @Override
            public boolean onSingleTapUp(MotionEvent e) {
                if (movedDuringGesture) {
                    return true;
                }
                // Desktop HighlightLastMoved clears its outline on the next mouse
                // release; do the same so the old red frame does not linger beside
                // the newly selected piece.
                if (!lastMovedPieces.isEmpty()) {
                    lastMovedPieces.clear();
                    invalidate();
                }
                float sx = e.getX();
                float sy = e.getY();
                if (expandedStack != null && expandedCollapseRect != null) {
                    RectF r = new RectF(expandedCollapseRect);
                    float margin = 6f * getResources().getDisplayMetrics().density;
                    r.inset(-margin, -margin);
                    if (r.contains(sx, sy)) {
                        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                        collapseExpandedStack();
                        return true;
                    }
                }
                if (cycleStackAtScreen(sx, sy)) {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    return true;
                }
                float wx = screenToWorldX(sx);
                float wy = screenToWorldY(sy);
                GPiece p = findPiece(wx, wy);
                // ActionButton hotspots fire their bound key command directly (desktop behaviour).
                if (p != null) {
                    Trait ab = p.hitActionButton(wx, wy);
                    if (ab != null) {
                        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                        fireActionButton(p, ab);
                        return true;
                    }
                }
                // Individual pieces in an expanded stack remain selectable first.
                if (p != null && expandedStack != null && expandedStack.order.contains(p)) {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    select(p);
                    return true;
                }
                if (selected != null && pieces != null && pieces.contains(selected)) {
                    boolean onMap = isWorldOnMap(wx, wy);
                    boolean sameSpot = p != null && sameStackPos(selected, p);
                    // Tap-to-move only targets empty map space. Tapping another counter
                    // selects that counter instead of moving the current one onto it;
                    // dragging the selected counter remains unchanged.
                    if (p == null && onMap && selected.canDrag(true)) {
                        boolean moved = moveSelectedToTap(wx, wy);
                        if (moved) {
                            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                        }
                        return true;
                    }
                    if (!onMap) {
                        if (expandedStack != null) {
                            expandedStack = null;
                            expandedCollapseRect = null;
                        }
                        select(null);
                        return true;
                    }
                    if (sameSpot) {
                        if (p != selected) {
                            select(p);
                        }
                        return true;
                    }
                }
                if (p == null && map != null) {
                    ContainerInfo deck = findDeckAtForSelect(map, wx, wy);
                    if (deck != null) {
                        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                        selectDeck(deck);
                        return true;
                    }
                }
                if (p != null) {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                } else if (expandedStack != null) {
                    expandedStack = null;
                    expandedCollapseRect = null;
                }
                select(p);
                return true;
            }

            @Override
            public boolean onDoubleTap(MotionEvent e) {
                float wx = screenToWorldX(e.getX());
                float wy = screenToWorldY(e.getY());
                GPiece hit = findPiece(wx, wy);
                if (hit != null && (isStackExpanded(hit) || stackCount(hit) > 1)) {
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    toggleStackExpansion(hit);
                }
                // Double-tap on the map/piece must not zoom or reset the view to fit.
                return true;
            }

            @Override
            public void onLongPress(MotionEvent e) {
                GPiece p = findPiece(screenToWorldX(e.getX()), screenToWorldY(e.getY()));
                if (p != null) {
                    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    if (isStackExpanded(p)) {
                        select(p);
                        if (listener != null) {
                            listener.onRequestMenu(p);
                        }
                    } else if (stackCount(p) > 1) {
                        expandStack(p);
                    } else {
                        select(p);
                        if (listener != null) {
                            listener.onRequestMenu(p);
                        }
                    }
                } else {
                    if (expandedStack != null) {
                        expandedStack = null;
                        expandedCollapseRect = null;
                    }
                    float hwx = screenToWorldX(e.getX());
                    float hwy = screenToWorldY(e.getY());
                    ContainerInfo deck = map == null ? null : findDeckAtForSelect(map, hwx, hwy);
                    if (deck != null) {
                        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                        selectDeck(deck);
                        return;
                    }
                    if (map != null && map.locationHighlighter != null) {
                        triggerLocationHighlight(map, hwx, hwy, false, false);
                    } else if (map != null && map.lookAt != null) {
                        triggerLookAt(map, hwx, hwy, false);
                    } else if (map != null && !map.flares.isEmpty()) {
                        triggerFlare(map, hwx, hwy);
                    }
                    select(null);
                }
            }
        });
    }

    public void setListener(Listener l) {
        this.listener = l;
    }

    public void setSaveDir(File dir) {
        this.saveDir = dir;
        if (dir != null && !dir.exists()) {
            dir.mkdirs();
        }
    }

    public void saveState() {
        if (map != null) {
            saveStateFor(map, pieces);
        }
    }

    public void saveAll() {
        if (module == null || saveDir == null) {
            return;
        }
        for (VmodModule.MapDef md : module.maps) {
            if (loadedMaps.contains(md.name)) {
                saveStateFor(md, mapPieces.get(md.name));
            }
        }
        if (map != null) {
            saveStateFor(map, pieces);
        }
    }

    public byte[] exportVsav() {
        if (module == null) {
            return null;
        }
        try {
            LinkedHashMap<String, List<GPiece>> byMap = new LinkedHashMap<>();
            for (VmodModule.MapDef md : module.maps) {
                List<GPiece> list;
                if (loadedMaps.contains(md.name)) {
                    list = mapPieces.get(md.name);
                } else if (md == map) {
                    list = pieces;
                } else {
                    try {
                        list = piecesForMap(md);
                    } catch (Throwable t) {
                        list = new ArrayList<>();
                    }
                }
                if (list != null) {
                    byMap.put(md.name, list);
                }
            }
            LinkedHashMap<String, String> turns = new LinkedHashMap<>();
            for (TurnTrackerModel tm : turnTrackers) {
                turns.put(tm.id == null ? "" : tm.id, tm.getState());
            }
            List<String> clockCmds = new ArrayList<String>();
            if (chessClock != null) clockCmds.addAll(clockCommandsForState(chessClock.serializeState()));
            String losCmd = encodeLosCommandForState(losStateString());
            if (!losCmd.isEmpty() && !losStateString().isEmpty()) clockCmds.add(losCmd);
            return VsavWriter.write(module, byMap, globalProps, turns, clockCmds);
        } catch (Throwable t) {
            Log.w(TAG, "export vsav failed", t);
            return null;
        }
    }

    private void saveStateFor(VmodModule.MapDef md, List<GPiece> list) {
        if (md == null || list == null || saveDir == null) {
            return;
        }
        try {
            JSONObject rootObj = new JSONObject();
            JSONArray arr = new JSONArray();
            for (GPiece p : list) {
                JSONObject po = new JSONObject();
                po.put("def", p.defText);
                po.put("en", p.entryName == null ? "" : p.entryName);
                if (p.vassalId != null && !p.vassalId.isEmpty()) {
                    po.put("vid", p.vassalId);
                }
                po.put("x", (double) p.x);
                po.put("y", (double) p.y);
                JSONArray ta = new JSONArray();
                for (Trait t : p.traits) {
                    JSONObject to = new JSONObject();
                    to.put("k", t.kind);
                    try {
                        to.put("s", VsavWriter.encodeTraitOwnState(t, md.name, p, p.vassalId));
                    } catch (Throwable ignored) {
                    }
                    if ("emb2".equals(t.kind) || "emb1".equals(t.kind)) {
                        to.put("v", t.value);
                    } else if ("markmoved".equals(t.kind)) {
                        to.put("m", t.hasMoved);
                    } else if ("mark".equals(t.kind)) {
                        JSONArray mk = new JSONArray();
                        for (String mv : t.markerValues) {
                            mk.put(mv == null ? "" : mv);
                        }
                        to.put("mk", mk);
                    } else if ("footprint".equals(t.kind)) {
                        to.put("fg", t.trailGlobalVisibility);
                        to.put("fl", t.trailLocalVisibility);
                        to.put("fs", t.trailStartMap == null ? "" : t.trailStartMap);
                        to.put("fi", t.trailInitialized);
                        to.put("fe", t.trailEverInitialized);
                        JSONArray pts = new JSONArray();
                        for (int[] pt : t.trailPoints) {
                            JSONArray pa = new JSONArray();
                            pa.put(pt[0]);
                            pa.put(pt[1]);
                            pts.put(pa);
                        }
                        to.put("fp", pts);
                    } else if ("label".equals(t.kind)) {
                        to.put("lt", t.labelText == null ? "" : t.labelText);
                    } else if ("AreaOfEffect".equals(t.kind)) {
                        to.put("aa", t.aoeActive);
                        to.put("al", t.aoeLocallyActive);
                    } else if ("PROP".equals(t.kind)) {
                        to.put("dv", t.dynValue == null ? "" : t.dynValue);
                    } else if ("report".equals(t.kind)) {
                        to.put("rc", t.reportCycleIndex);
                    } else if ("rotate".equals(t.kind)) {
                        to.put("ri", t.rotAngleIndex);
                        to.put("rf", t.rotFreeAngle);
                    } else if ("obs".equals(t.kind)) {
                        to.put("ob", t.obsObscuredBy == null ? "" : t.obsObscuredBy);
                    }
                    ta.put(to);
                }
                po.put("t", ta);
                arr.put(po);
            }
            rootObj.put("pieces", arr);
            JSONObject props = new JSONObject();
            for (Map.Entry<String, String> en : globalProps.entrySet()) {
                if (en.getKey() != null) {
                    props.put(en.getKey(), en.getValue() == null ? "" : en.getValue());
                }
            }
            rootObj.put("props", props);
            File f = saveFileFor(md);
            File tmp = new File(f.getAbsolutePath() + ".tmp");
            try (FileOutputStream fos = new FileOutputStream(tmp)) {
                fos.write(rootObj.toString().getBytes(StandardCharsets.UTF_8));
            }
            if (f.exists()) {
                f.delete();
            }
            tmp.renameTo(f);
        } catch (Throwable t) {
            Log.w(TAG, "save state failed", t);
        }
    }

    private File saveFileFor(VmodModule.MapDef md) {
        String base = module.file.getName();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < base.length() && sb.length() < 24; i++) {
            char c = base.charAt(i);
            sb.append(Character.isLetterOrDigit(c) ? c : '_');
        }
        return new File(saveDir, sb + "_" + Integer.toHexString(md.name.hashCode()) + ".json");
    }

    private void loadStateInto(File f, List<GPiece> target) {
        try {
            String txt = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            JSONObject rootObj = new JSONObject(txt);
            JSONArray arr = rootObj.optJSONArray("pieces");
            if (arr != null) {
                target.clear();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject po = arr.getJSONObject(i);
                    String def = po.optString("def", "");
                    List<Trait> traits = PieceDecoder.decode(module, def);
                    if (traits.isEmpty()) {
                        continue;
                    }
                    JSONArray ta = po.optJSONArray("t");
                    if (ta != null) {
                        for (int j = 0; j < ta.length() && j < traits.size(); j++) {
                            JSONObject to = ta.getJSONObject(j);
                            Trait t = traits.get(j);
                            if (!t.kind.equals(to.optString("k", ""))) {
                                continue;
                            }
                            if (to.has("s")) {
                                PieceDecoder.applyTraitState(t, to.optString("s", ""));
                            } else if ("emb2".equals(t.kind) || "emb1".equals(t.kind)) {
                                t.value = to.optInt("v", t.value);
                            } else if ("markmoved".equals(t.kind)) {
                                t.hasMoved = to.optBoolean("m", t.hasMoved);
                            } else if ("mark".equals(t.kind)) {
                                JSONArray mk = to.optJSONArray("mk");
                                if (mk != null) {
                                    for (int k = 0; k < mk.length() && k < t.markerValues.length; k++) {
                                        t.markerValues[k] = mk.optString(k, "");
                                    }
                                }
                            } else if ("footprint".equals(t.kind)) {
                                t.trailGlobalVisibility = to.optBoolean("fg", t.trailGlobalVisibility);
                                t.trailLocalVisibility = to.optBoolean("fl", t.trailLocalVisibility);
                                t.trailStartMap = to.optString("fs", t.trailStartMap);
                                t.trailInitialized = to.optBoolean("fi", t.trailInitialized);
                                t.trailEverInitialized = to.optBoolean("fe", t.trailEverInitialized);
                                JSONArray pts = to.optJSONArray("fp");
                                if (pts != null) {
                                    t.trailPoints.clear();
                                    for (int k = 0; k < pts.length(); k++) {
                                        JSONArray pa = pts.optJSONArray(k);
                                        if (pa != null) {
                                            t.trailPoints.add(new int[]{pa.optInt(0), pa.optInt(1)});
                                        }
                                    }
                                }
                            } else if ("label".equals(t.kind)) {
                                t.labelText = to.optString("lt", t.labelText);
                            } else if ("AreaOfEffect".equals(t.kind)) {
                                t.aoeActive = to.optBoolean("aa", t.aoeActive);
                                t.aoeLocallyActive = to.optBoolean("al", t.aoeLocallyActive);
                            } else if ("PROP".equals(t.kind)) {
                                t.dynValue = to.optString("dv", t.dynValue);
                            } else if ("report".equals(t.kind)) {
                                t.reportCycleIndex = to.optInt("rc", t.reportCycleIndex);
                            } else if ("rotate".equals(t.kind)) {
                                t.rotAngleIndex = to.optInt("ri", t.rotAngleIndex);
                                t.rotFreeAngle = to.optDouble("rf", t.rotFreeAngle);
                            } else if ("obs".equals(t.kind)) {
                                t.obsObscuredBy = to.optString("ob", t.obsObscuredBy);
                            }
                        }
                    }
                    GPiece p = new GPiece(module, def, traits, (float) po.optDouble("x", 0), (float) po.optDouble("y", 0));
                    p.entryName = po.optString("en", "");
                    p.vassalId = po.optString("vid", "");
                    target.add(p);
                }
                Log.i(TAG, "restored " + target.size() + " pieces from save");
            }
            JSONObject props = rootObj.optJSONObject("props");
            if (props != null) {
                java.util.Iterator<String> it = props.keys();
                while (it.hasNext()) {
                    String k = it.next();
                    globalProps.put(k, props.optString(k, ""));
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "load state failed", t);
        }
    }

    private List<GPiece> loadMapPieces(VmodModule.MapDef md) {
        ensureDeckContainers(md);
        List<GPiece> list = new ArrayList<>();
        int deckSeq = 0;
        for (VmodModule.SetupPiece sp : md.setupPieces) {
            try {
                List<Trait> traits = PieceDecoder.decode(module, sp.pieceDef);
                if (traits.isEmpty()) {
                    continue;
                }
                float px = sp.x;
                float py = sp.y;
                if (sp.useGridLocation) {
                    float[] gp = setupGridPosition(md, sp);
                    if (gp != null) {
                        px = gp[0];
                        py = gp[1];
                    } else if (!sp.boardName.isEmpty()) {
                        float[] bo = boardOriginFor(md, sp.boardName);
                        px += bo[0];
                        py += bo[1];
                    } else {
                        px += Math.max(0, md.edgeWidth);
                        py += Math.max(0, md.edgeHeight);
                    }
                } else if (sp.boardName != null && !sp.boardName.isEmpty()) {
                    // SetupStack/DrawPile x,y are local to their owning board in VASSAL.
                    float[] bo = boardOriginFor(md, sp.boardName);
                    px += bo[0];
                    py += bo[1];
                } else {
                    // SetupStack with no owning board is anchored at the map edge buffer.
                    px += Math.max(0, md.edgeWidth);
                    py += Math.max(0, md.edgeHeight);
                }
                GPiece p = new GPiece(module, sp.pieceDef, traits, px, py);
                p.entryName = sp.entryName;
                if (sp.deckId != null && !sp.deckId.isEmpty()) {
                    p.vassalId = sp.deckId + ":" + (deckSeq++);
                    ContainerInfo c = restoreContainers.get(sp.deckId);
                    if (c == null) {
                        VmodModule.DrawPileDef deckDef = null;
                        if (sp.deckName != null && !sp.deckName.isEmpty()) {
                            for (VmodModule.DrawPileDef d : module.drawPiles) {
                                if (d != null && sp.deckName.equals(d.name)
                                    && (d.mapName == null || d.mapName.isEmpty() || md.name.equals(d.mapName))) {
                                    deckDef = d;
                                    break;
                                }
                            }
                        }
                        if (deckDef == null) deckDef = findDrawPileConfig(md.name, sp.x, sp.y, null);
                        c = new ContainerInfo();
                        c.map = md.name;
                        c.x = px;
                        c.y = py;
                        c.deck = true;
                        c.faceDown = sp.deckFaceDown;
                        c.deckType = deckDef != null ? deckDef.deckType() : "";
                        restoreContainers.put(sp.deckId, c);
                        onlineContainerDeck.put(sp.deckId, true);
                    }
                    if (c.deckType == null || c.deckType.isEmpty()) {
                        VmodModule.DrawPileDef dp = findDrawPileConfig(md.name, c.x, c.y, null);
                        if (dp != null) c.deckType = dp.deckType();
                    }
                    c.children.add(p.vassalId);
                }
                list.add(p);
            } catch (Throwable t) {
                Log.w(TAG, "decode setup piece failed", t);
            }
        }
        if (saveDir != null) {
            File sf = saveFileFor(md);
            if (sf.isFile()) {
                loadStateInto(sf, list);
            }
        }
        autoAttachPieces(list);
        return list;
    }

    private List<GPiece> piecesForMap(VmodModule.MapDef md) {
        if (md == null) {
            return new ArrayList<>();
        }
        if (!loadedMaps.contains(md.name)) {
            if (onlineMode) {
                mapPieces.put(md.name, new ArrayList<>());
            } else {
                mapPieces.put(md.name, loadMapPieces(md));
            }
            loadedMaps.add(md.name);
        }
        return mapPieces.get(md.name);
    }

    public void setModule(VmodModule m, VmodModule.MapDef mapDef) {
        this.module = m;
        turnTrackers.clear();
        onlineBaselineTurns.clear();
        lastMovedPieces.clear();
        if (m != null) {
            for (TurnTrackerModel tm : m.turnTrackers) {
                TurnTrackerModel copy = tm.copy();
                copy.reset();
                turnTrackers.add(copy);
            }
        }
        chessClock = m != null && m.chessClock != null ? m.chessClock.copy() : null;
        if (chessClock != null) chessClock.resetStates();
        onlineBaselineClock = "";
        onlineBaselineLos = "";
        lastClockTick = 0L;
        mapPieces.clear();
        loadedMaps.clear();
        globalProps.clear();
        onlineRoster.clear();
        restoreContainers.clear();
        onlineContainerDeck.clear();
        onlineBaselineContainers.clear();
        logLines.clear();
        undoStack.clear();
        redoStack.clear();
        clearExpansion();
        clearVlogReplay();
        mapWindows.clear();
        closeAllChartWindows();
        activeWindowTouch = null;
        windowTouchMode = 0;
        windowDragPiece = null;
        windowTouchDeck = null;
        windowPieceDragging = false;
        selectedDeck = null;
        if (m != null) {
            globalProps.putAll(m.globalProperties);
            m.pieceLookup = this::onlineFindPieceById;
            m.scriptEnv = new VmodModule.ScriptEnv() {
                @Override public String getGlobal(String name) {
                    if (name == null) return "";
                    if ("playerSide".equals(name) || "PlayerSide".equals(name) || "side".equals(name) || "Side".equals(name)) {
                        return localPlayerSide;
                    }
                    if ("playerName".equals(name) || "PlayerName".equals(name)) return localPlayerName;
                    String v = globalProps.get(name);
                    return v == null ? "" : v;
                }
                @Override public void setGlobal(String name, String value) {
                    if (name == null || name.isEmpty()) return;
                    globalProps.put(name, value == null ? "" : value);
                    addLog("[属性] " + name + " = " + (value == null ? "" : value));
                }
                @Override public List<GPiece> sameStack(GPiece piece) {
                    List<GPiece> out = new ArrayList<GPiece>();
                    if (piece == null || pieces == null) return out;
                    for (GPiece q : pieces) {
                        if (q != null && sameStackPos(piece, q)) out.add(q);
                    }
                    return out;
                }
                @Override public List<GPiece> attached(GPiece piece, String attachName) {
                    return piece == null ? new ArrayList<GPiece>() : piece.attachedPieces(attachName);
                }
                @Override public void alert(String message) {
                    if (message != null) {
                        addLog("[脚本] " + message);
                    }
                }
                @Override public List<GPiece> allPiecesScript() {
                    return allPiecesUnique();
                }
                @Override public List<GPiece> piecesForMapScript(String mapName) {
                    if (module == null) return new ArrayList<GPiece>();
                    if (mapName == null || mapName.trim().isEmpty()) return allPiecesUnique();
                    VmodModule.MapDef md = module.findMap(mapName.trim());
                    if (md == null) return new ArrayList<GPiece>();
                    List<GPiece> l = mapPieces.get(md.name);
                    return l == null ? new ArrayList<GPiece>() : new ArrayList<GPiece>(l);
                }
                @Override public String locationNameScript(GPiece piece) {
                    if (piece == null) return "";
                    VmodModule.MapDef md = ownerMapFor(piece);
                    return md == null ? "" : counterDetailLocation(md, piece.x, piece.y);
                }
                @Override public String mapNameScript(GPiece piece) {
                    if (piece == null) return "";
                    VmodModule.MapDef md = ownerMapFor(piece);
                    return md == null ? "" : md.name;
                }
                @Override public String zoneNameScript(GPiece piece) {
                    if (piece == null) return "";
                    VmodModule.MapDef md = ownerMapFor(piece);
                    if (md == null || module == null) return "";
                    float[][] lay = layoutBoards(md, null);
                    for (int bi = 0; bi < md.boards.size() && bi < lay.length; bi++) {
                        VmodModule.BoardDef bd = md.boards.get(bi);
                        float bx = lay[bi][0], by = lay[bi][1];
                        float bw = lay[bi][2], bh = lay[bi][3];
                        float[] gl = boardWorldToGrid(bd, bx, by, bw, bh, piece.x, piece.y);
                        for (VmodModule.ZoneInfo zi : bd.zoneInfos) {
                            if (zi != null && zi.path != null && GridSnap.pointInPolygon(zi.path, gl[0], gl[1])
                                && zi.name != null && !zi.name.isEmpty()) {
                                return zi.name;
                            }
                        }
                    }
                    return "";
                }
                @Override public int rangeScript(GPiece source, float x1, float y1, float x2, float y2,
                                                   String mapName, boolean asPixels) {
                    if (asPixels || module == null) {
                        return (int) Math.round(Math.hypot(x2 - x1, y2 - y1));
                    }
                    VmodModule.MapDef md = null;
                    if (mapName != null && !mapName.trim().isEmpty()) md = module.findMap(mapName.trim());
                    if (md == null && source != null) md = ownerMapFor(source);
                    if (md == null) md = map;
                    if (md == null) return (int) Math.round(Math.hypot(x2 - x1, y2 - y1));
                    float[][] lay = layoutBoards(md, null);
                    for (int bi = 0; bi < md.boards.size() && bi < lay.length; bi++) {
                        VmodModule.BoardDef bd = md.boards.get(bi);
                        float bx = lay[bi][0], by = lay[bi][1], bw = lay[bi][2], bh = lay[bi][3];
                        if (bw <= 0f || bh <= 0f) continue;
                        if (x1 < bx || x1 > bx + bw || y1 < by || y1 > by + bh) continue;
                        float[] g1 = boardWorldToGrid(bd, bx, by, bw, bh, x1, y1);
                        float[] g2 = boardWorldToGrid(bd, bx, by, bw, bh, x2, y2);
                        float lx1 = g1[0], ly1 = g1[1];
                        float lx2 = g2[0], ly2 = g2[1];
                        GridArea g = null;
                        if (bd.zones != null) {
                            for (GridArea zg : bd.zones) {
                                if (zg == null || (zg.gridType != GridArea.TYPE_HEX && zg.gridType != GridArea.TYPE_SQUARE)) continue;
                                if (zg.polygon == null || GridSnap.pointInPolygon(zg.polygon, lx1, ly1)) {
                                    g = zg;
                                    break;
                                }
                            }
                        }
                        if (g == null) g = bd.backgroundGrid;
                        if (g != null && (g.gridType == GridArea.TYPE_HEX || g.gridType == GridArea.TYPE_SQUARE)) {
                            return GridSnap.rangeArea(g, lx1, ly1, lx2, ly2);
                        }
                        break;
                    }
                    return (int) Math.round(Math.hypot(x2 - x1, y2 - y1));
                }
            };
            m.activePlayerId = localPlayerId;
            m.activePlayerSide = localPlayerSide;
            m.activePlayerName = localPlayerName;
        }
        setMap(mapDef);
    }

    public void setMap(VmodModule.MapDef md) {
        if (module != null && map != null && map != md) {
            saveState();
        }
        this.map = md;
        clearExpansion();
        selected = null;
        selectedDeck = null;
        if (md == null || module == null) {
            pieces = new ArrayList<>();
            invalidate();
            return;
        }
        float[] total = new float[2];
        float[][] lay = layoutBoards(md, total);
        boardLefts = new float[md.boards.size()];
        boardTops = new float[md.boards.size()];
        for (int i = 0; i < md.boards.size() && i < lay.length; i++) {
            boardLefts[i] = lay[i][0];
            boardTops[i] = lay[i][1];
        }
        mapW = Math.max(600f, total[0] + Math.max(0, md.edgeWidth));
        mapH = Math.max(400f, total[1] + Math.max(0, md.edgeHeight));
        pieces = piecesForMap(md);
        for (GPiece p : pieces) {
            for (Trait t : p.traits) {
                if ("footprint".equals(t.kind) && t.trailStartMap != null
                    && !t.trailStartMap.isEmpty() && !t.trailStartMap.equals(md.name)) {
                    p.resetTrailAtNewMap(t, md.name);
                }
            }
        }
        Log.i(TAG, "map " + md.name + ": boards=" + md.boards.size() + " pieces=" + pieces.size());
        initialFitPending = true;
        if (getWidth() > 0) {
            fitToScreen();
        }
        invalidate();
        if (listener != null) {
            listener.onSelectionChanged(null);
        }
    }

    /** Recompute board geometry after a BoardPicker selection changes (keeps loaded pieces). */
    public void refreshBoardLayout() {
        if (module == null || map == null) return;
        applyGeometry(map);
        clearExpansion();
        selected = null;
        selectedDeck = null;
        initialFitPending = true;
        if (getWidth() > 0) fitToScreen();
        invalidate();
        if (listener != null) listener.onSelectionChanged(null);
    }

    public void fitToScreen() {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            initialFitPending = true;
            return;
        }
        initialFitPending = false;
        float pad = 0.97f;
        fitScale = Math.min(w / mapW, h / mapH) * pad;
        if (fitScale <= 0f || Float.isNaN(fitScale)) {
            fitScale = 1f;
        }
        scale = fitScale;
        fitMode = true;
        tx = (w - mapW * scale) / 2f;
        ty = (h - mapH * scale) / 2f;
        invalidate();
    }

    private float[] boardSize(VmodModule.BoardDef bd) {
        if (bd == null) return new float[]{0f, 0f};
        int[] sz = module == null ? null : module.images.size(bd.image);
        float w = sz != null ? sz[0] : 0f;
        float h = sz != null ? sz[1] : 0f;
        if (w <= 0f && bd.width > 0) w = bd.width;
        if (h <= 0f && bd.height > 0) h = bd.height;
        return new float[]{w, h};
    }

    private static boolean isBoardReversed(VmodModule.BoardDef bd) {
        return bd != null && bd.reversed;
    }

    /** Board-local displayed coords -> un-reversed grid/image coords (VASSAL Board.localCoordinates). */
    private static float[] boardLocalToGrid(VmodModule.BoardDef bd, float lx, float ly, float bw, float bh) {
        if (isBoardReversed(bd) && bw > 0f && bh > 0f) {
            return new float[]{bw - lx, bh - ly};
        }
        return new float[]{lx, ly};
    }

    /** Grid/image coords -> board-local displayed coords (VASSAL Board.globalCoordinates). */
    private static float[] boardGridToLocal(VmodModule.BoardDef bd, float gx, float gy, float bw, float bh) {
        if (isBoardReversed(bd) && bw > 0f && bh > 0f) {
            return new float[]{bw - gx, bh - gy};
        }
        return new float[]{gx, gy};
    }

    private static float[] boardWorldToGrid(VmodModule.BoardDef bd, float bx, float by,
                                            float bw, float bh, float wx, float wy) {
        return boardLocalToGrid(bd, wx - bx, wy - by, bw, bh);
    }

    private static float[] boardGridToWorld(VmodModule.BoardDef bd, float bx, float by,
                                            float bw, float bh, float gx, float gy) {
        float[] l = boardGridToLocal(bd, gx, gy, bw, bh);
        return new float[]{bx + l[0], by + l[1]};
    }

    private void drawBoardBitmap(Canvas canvas, Bitmap bmp, RectF dest, VmodModule.BoardDef bd) {
        if (bmp == null || dest == null) return;
        if (isBoardReversed(bd)) {
            canvas.save();
            canvas.rotate(180f, dest.centerX(), dest.centerY());
            canvas.drawBitmap(bmp, null, dest, boardPaint);
            canvas.restore();
        } else {
            canvas.drawBitmap(bmp, null, dest, boardPaint);
        }
    }

    /**
     * Port of VASSAL Map.setBoardBoundaries layout: boards occupy BoardPicker grid
     * slots (col,row); column widths and row heights are summed per row/column.
     * Returns per-board {x, y, width, height} in map world coordinates.
     */
    private float[][] layoutBoards(VmodModule.MapDef md, float[] totalOut) {
        int n = md == null ? 0 : md.boards.size();
        float[][] out = new float[n][4];
        if (n == 0) {
            if (totalOut != null) {
                totalOut[0] = 0f;
                totalOut[1] = 0f;
            }
            return out;
        }
        int maxCol = 0, maxRow = 0;
        int[] cols = new int[n];
        int[] rows = new int[n];
        for (int i = 0; i < n; i++) {
            VmodModule.BoardDef bd = md.boards.get(i);
            int col = bd.col >= 0 ? bd.col : i;
            int row = Math.max(0, bd.row);
            cols[i] = col;
            rows[i] = row;
            maxCol = Math.max(maxCol, col);
            maxRow = Math.max(maxRow, row);
        }
        float[][] widths = new float[maxCol + 1][maxRow + 1];
        float[][] heights = new float[maxCol + 1][maxRow + 1];
        for (int i = 0; i < n; i++) {
            VmodModule.BoardDef bd = md.boards.get(i);
            float[] sz = boardSize(bd);
            out[i][2] = sz[0];
            out[i][3] = sz[1];
            widths[cols[i]][rows[i]] = sz[0];
            heights[cols[i]][rows[i]] = sz[1];
        }
        float totalW = 0f, totalH = 0f;
        float ox = Math.max(0, md.edgeWidth);
        float oy = Math.max(0, md.edgeHeight);
        for (int i = 0; i < n; i++) {
            int col = cols[i], row = rows[i];
            float dx = 0f;
            for (int x = 0; x < col; x++) dx += widths[x][row];
            float dy = 0f;
            for (int y = 0; y < row; y++) dy += heights[col][y];
            // VASSAL Map.setBoardBoundaries offsets every board by the map edge buffer.
            out[i][0] = ox + dx;
            out[i][1] = oy + dy;
            totalW = Math.max(totalW, ox + dx + out[i][2]);
            totalH = Math.max(totalH, oy + dy + out[i][3]);
        }
        if (totalOut != null) {
            totalOut[0] = totalW;
            totalOut[1] = totalH;
        }
        return out;
    }

    private float boardLeftAt(int index) {
        return index >= 0 && index < boardLefts.length ? boardLefts[index] : 0f;
    }

    private float boardTopAt(int index) {
        return index >= 0 && index < boardTops.length ? boardTops[index] : 0f;
    }

    private void fitIfPending() {
        if (initialFitPending && getWidth() > 0) {
            fitToScreen();
        }
    }

    public float screenToWorldX(float sx) {
        return (sx - tx) / scale;
    }

    public float screenToWorldY(float sy) {
        return (sy - ty) / scale;
    }

    public GPiece getSelected() {
        return selected;
    }

    public VmodModule getModule() {
        return module;
    }

    public VmodModule.MapDef getMap() {
        return map;
    }

    public List<GPiece> getPieces() {
        return pieces;
    }

    private GPiece findPiece(float wx, float wy) {
        if (!piecesVisible) return null;
        float tol = 10f / Math.max(0.05f, scale);
        if (expandedStack != null) {
            List<float[]> centers = computeExpandedCenters(expandedStack);
            if (selected != null && selected.isSelectable()) {
                int si = expandedStack.order.indexOf(selected);
                if (si >= 0 && si < centers.size()) {
                    RectF b = shiftedBounds(selected, centers.get(si));
                    b.inset(-tol, -tol);
                    if (b.contains(wx, wy)) {
                        return selected;
                    }
                }
            }
            for (int i = expandedStack.order.size() - 1; i >= 0; i--) {
                GPiece p = expandedStack.order.get(i);
                if (p == selected || !p.isSelectable() || i >= centers.size() || !pieceLayerVisible(map, p)) {
                    continue;
                }
                RectF b = shiftedBounds(p, centers.get(i));
                b.inset(-tol, -tol);
                if (b.contains(wx, wy)) {
                    return p;
                }
            }
        }
        for (int i = pieces.size() - 1; i >= 0; i--) {
            GPiece p = pieces.get(i);
            if (!p.isSelectable() || !pieceLayerVisible(map, p)) {
                continue;
            }
            if (expandedStack != null && expandedStack.order.contains(p)) {
                continue;
            }
            RectF b = p.bounds();
            b.inset(-tol, -tol);
            if (b.contains(wx, wy)) {
                return p;
            }
        }
        return null;
    }

    private void bringToFront(GPiece p) {
        List<GPiece> owner = ownerListFor(p);
        if (owner != null && owner.remove(p)) {
            owner.add(p);
        }
    }

    private List<GPiece> ownerListFor(GPiece p) {
        if (p == null) return null;
        for (List<GPiece> list : mapPieces.values()) {
            if (list != null && list.contains(p)) return list;
        }
        if (pieces != null && pieces.contains(p)) return pieces;
        return null;
    }

    private VmodModule.MapDef ownerMapFor(GPiece p) {
        if (p == null || module == null) return null;
        for (Map.Entry<String, List<GPiece>> en : mapPieces.entrySet()) {
            if (en.getValue() != null && en.getValue().contains(p)) {
                return module.findMap(en.getKey());
            }
        }
        if (pieces != null && pieces.contains(p)) return map;
        return null;
    }

    private boolean isOnVisibleMap(GPiece p) {
        if (p == null) return false;
        if (pieces != null && pieces.contains(p)) return true;
        if (module == null) return false;
        for (MapWindow mw : mapWindows) {
            if (mw == null || mw.md == null) continue;
            List<GPiece> list = mapPieces.get(mw.md.name);
            if (list != null && list.contains(p)) return true;
        }
        return false;
    }

    public void select(GPiece p) {
        if (p != null && !isOnVisibleMap(p)) {
            p = null;
        }
        selectedDeck = null;
        if (selected != null && selected != p) {
            selected.clearPeeking();
        }
        selected = p;
        syncSelectedFlags();
        if (p != null && !isStackExpanded(p)) {
            bringToFront(p);
        }
        invalidate();
        if (listener != null) {
            listener.onSelectionChanged(p);
        }
    }

    public void selectByIdentity(GPiece p) {
        if (p != null && !isOnVisibleMap(p)) {
            p = null;
        }
        selectedDeck = null;
        if (selected != null && selected != p) {
            selected.clearPeeking();
        }
        selected = p;
        syncSelectedFlags();
        if (listener != null) {
            listener.onSelectionChanged(p);
        }
    }

    /**
     * Keep GPiece.selected in sync with the map selection. Desktop VASSAL
     * exposes SELECTED on the piece, and traits such as Footprint use it to
     * pick selectedTransparency vs unselectedTransparency (BCS uses 0% for
     * unselected trails, so an unsynced flag makes every trail invisible).
     */
    private void syncSelectedFlags() {
        if (pieces != null) {
            for (int i = 0; i < pieces.size(); i++) {
                GPiece q = pieces.get(i);
                if (q != null) q.selected = (q == selected);
            }
        }
        for (List<GPiece> list : mapPieces.values()) {
            if (list == null) continue;
            for (int i = 0; i < list.size(); i++) {
                GPiece q = list.get(i);
                if (q != null) q.selected = (q == selected);
            }
        }
    }

    /** Select a deck container directly (including an empty DrawPile with no top card). */
    private void selectDeck(ContainerInfo c) {
        if (c == null || !c.deck) {
            select(null);
            return;
        }
        if (selected != null) {
            selected.clearPeeking();
        }
        selected = null;
        selectedDeck = c;
        syncSelectedFlags();
        invalidate();
        if (listener != null) {
            listener.onSelectionChanged(null);
        }
    }

    public boolean hasSelectedDeck() {
        if (selectedDeck == null) return false;
        if (!restoreContainers.containsValue(selectedDeck)) {
            selectedDeck = null;
            return false;
        }
        return true;
    }

    public String getSelectedDeckDisplayName() {
        if (!hasSelectedDeck()) return "";
        VmodModule.DrawPileDef dp = deckConfigFor(selectedDeck);
        if (dp != null && dp.name != null && !dp.name.isEmpty()) return dp.displayName();
        return "牌堆";
    }

    // ------------------------------------------------------------------
    // Floating map windows (VASSAL Map launch=true, e.g. 回合/增援)
    // ------------------------------------------------------------------

    private MapWindow findMapWindow(VmodModule.MapDef md) {
        if (md == null) return null;
        for (MapWindow mw : mapWindows) {
            if (mw != null && mw.md == md) return mw;
        }
        return null;
    }

    public boolean isMapWindowOpen(VmodModule.MapDef md) {
        return findMapWindow(md) != null;
    }

    public void toggleMapWindow(VmodModule.MapDef md) {
        MapWindow mw = findMapWindow(md);
        if (mw != null) {
            closeMapWindow(mw);
        } else {
            openMapWindow(md);
        }
    }

    public void openMapWindow(VmodModule.MapDef md) {
        if (md == null || module == null) return;
        if (md == map) return;
        if (md.privateMap && !md.isPrivateVisible(localPlayerSide)) {
            return;
        }
        MapWindow existing = findMapWindow(md);
        if (existing != null) {
            mapWindows.remove(existing);
            mapWindows.add(existing);
            invalidate();
            return;
        }
        MapWindow mw = new MapWindow();
        mw.md = md;
        piecesForMap(md);
        measureMapWindowWorld(mw);
        int vw = getWidth() > 0 ? getWidth() : getResources().getDisplayMetrics().widthPixels;
        int vh = getHeight() > 0 ? getHeight() : getResources().getDisplayMetrics().heightPixels;
        float dens = getResources().getDisplayMetrics().density;
        float w = Math.min(vw - 12f * dens, Math.max(240f * dens, vw * 0.9f));
        float h;
        if (mw.worldW > 0f && mw.worldH > 0f) {
            // Fit the floating window to the map's own aspect ratio so it stays compact
            // and leaves the main map visible underneath for drag-transfer.
            float aspectH = mw.worldH / mw.worldW;
            h = w * aspectH + 34f * dens;
            h = Math.max(170f * dens, Math.min(vh - 12f * dens, h));
        } else {
            h = Math.max(190f * dens, vh * 0.52f);
            h = Math.min(vh - 12f * dens, h);
        }
        int idx = mapWindows.size();
        float left = Math.max(6f * dens, (vw - w) / 2f + (idx % 3) * 12f * dens);
        float top = Math.max(6f * dens, Math.min(vh - h - 6f * dens, vh * 0.1f + idx * 16f * dens));
        mw.rect.set(left, top, left + w, top + h);
        mapWindows.add(mw);
        invalidate();
        Log.i(TAG, "map window opened: " + md.name);
    }

    public boolean isPrivateMapVisible(VmodModule.MapDef md) {
        return md == null || md.isPrivateVisible(localPlayerSide);
    }

    public boolean isPrivateMapAccessible(VmodModule.MapDef md) {
        return md == null || md.isPrivateAccessible(localPlayerSide);
    }

    private void closeMapWindow(MapWindow mw) {
        if (mw == null) return;
        mapWindows.remove(mw);
        if (activeWindowTouch == mw) {
            activeWindowTouch = null;
            windowTouchMode = 0;
            windowDragPiece = null;
            windowTouchDeck = null;
            windowPieceDragging = false;
        }
        if (selectedDeck != null && mw.md != null && mw.md.name != null
            && mw.md.name.equals(canonicalMapName(selectedDeck.map == null ? "" : selectedDeck.map))) {
            selectedDeck = null;
            if (listener != null) listener.onSelectionChanged(null);
        }
        List<GPiece> list = module == null ? null : mapPieces.get(mw.md.name);
        if (selected != null && list != null && list.contains(selected)) {
            select(null);
        }
        invalidate();
    }

    public void closeAllMapWindows() {
        if (!mapWindows.isEmpty()) {
            mapWindows.clear();
            activeWindowTouch = null;
            windowTouchMode = 0;
            windowDragPiece = null;
            windowTouchDeck = null;
            windowPieceDragging = false;
            selectedDeck = null;
            invalidate();
        }
    }

    private void measureMapWindowWorld(MapWindow mw) {
        mw.boardLefts.clear();
        mw.boardTops.clear();
        if (mw.md != null && mw.md.playerHand) {
            mw.worldW = 200f;
            mw.worldH = 200f;
            if (module != null) {
                float[] total = new float[2];
                float[][] lay = layoutBoards(mw.md, total);
                if (total[0] > 0f) mw.worldW = Math.max(mw.worldW, total[0]);
                if (total[1] > 0f) mw.worldH = Math.max(mw.worldH, total[1]);
                mw.boardLefts.clear();
                mw.boardTops.clear();
                for (int i = 0; i < lay.length; i++) {
                    mw.boardLefts.add(lay[i][0]);
                    mw.boardTops.add(lay[i][1]);
                }
            }
            layoutHandWindow(mw);
            return;
        }
        float totalW = 0f, totalH = 0f;
        if (mw.md != null && module != null) {
            float[] total = new float[2];
            float[][] lay = layoutBoards(mw.md, total);
            for (int i = 0; i < lay.length; i++) {
                mw.boardLefts.add(lay[i][0]);
                mw.boardTops.add(lay[i][1]);
            }
            if (total[0] > 0f && total[1] > 0f) {
                totalW = total[0];
                totalH = total[1];
            } else {
                // Fallback when board images/sizes are unavailable.
                int seq = 0;
                for (VmodModule.BoardDef bd : mw.md.boards) {
                    float[] sz = boardSize(bd);
                    float w = sz[0] > 0 ? sz[0] : 320f;
                    float h = sz[1] > 0 ? sz[1] : 200f;
                    if (mw.boardLefts.size() > seq) {
                        mw.boardLefts.set(seq, totalW);
                        mw.boardTops.set(seq, 0f);
                    } else {
                        mw.boardLefts.add(totalW);
                        mw.boardTops.add(0f);
                    }
                    totalW += w;
                    totalH = Math.max(totalH, h);
                    seq++;
                }
            }
            totalW += Math.max(0, mw.md.edgeWidth);
            totalH += Math.max(0, mw.md.edgeHeight);
        }
        mw.worldW = Math.max(100f, totalW);
        mw.worldH = Math.max(80f, totalH);
    }

    /** Port of VASSAL PlayerHand / HandMetrics: stacks of colliding cards spread horizontally. */
    private void layoutHandWindow(MapWindow mw) {
        mw.handVisual.clear();
        if (mw == null || mw.md == null || !mw.md.playerHand) return;
        List<GPiece> list = mapPieces.get(mw.md.name);
        if (list == null || list.isEmpty()) {
            mw.worldW = Math.max(200f, mw.worldW);
            mw.worldH = Math.max(200f, mw.worldH);
            return;
        }
        List<List<GPiece>> groups = new ArrayList<>();
        List<float[]> anchors = new ArrayList<>();
        for (GPiece p : list) {
            if (p == null || isDeckPiece(p)) continue;
            int found = -1;
            for (int gi = 0; gi < anchors.size(); gi++) {
                float[] a = anchors.get(gi);
                if (Math.abs(p.x - a[0]) <= 0.75f && Math.abs(p.y - a[1]) <= 0.75f) {
                    found = gi;
                    break;
                }
            }
            if (found < 0) {
                groups.add(new ArrayList<GPiece>());
                anchors.add(new float[]{p.x, p.y});
                found = groups.size() - 1;
            }
            groups.get(found).add(p);
        }
        float maxR = Math.max(200f, mw.worldW);
        float maxB = Math.max(200f, mw.worldH);
        float gap = mw.md.handSepX > 0 ? mw.md.handSepX : 12f;
        for (int gi = 0; gi < groups.size(); gi++) {
            float ax = anchors.get(gi)[0];
            float ay = anchors.get(gi)[1];
            float cursorRight = Float.NEGATIVE_INFINITY;
            for (GPiece p : groups.get(gi)) {
                RectF b = p.bounds();
                float w = Math.max(8f, b.width());
                float h = Math.max(8f, b.height());
                float vx;
                if (cursorRight == Float.NEGATIVE_INFINITY) {
                    vx = ax;
                } else {
                    vx = cursorRight + gap + w / 2f;
                }
                mw.handVisual.put(p, new float[]{vx, ay});
                cursorRight = vx + w / 2f;
                maxR = Math.max(maxR, vx + w / 2f + 24f);
                maxB = Math.max(maxB, ay + h / 2f + 24f);
            }
        }
        mw.worldW = maxR;
        mw.worldH = maxB;
    }

    private void computeMapWindowLayout(MapWindow mw) {
        float dens = getResources().getDisplayMetrics().density;
        mw.titleH = 30f * dens;
        clampMapWindow(mw);
        if (mw.md != null && mw.md.playerHand) {
            layoutHandWindow(mw);
        }
        mw.contentRect.set(mw.rect.left + 1f, mw.rect.top + mw.titleH, mw.rect.right - 1f, mw.rect.bottom - 1f);
        float cw = Math.max(1f, mw.contentRect.width());
        float ch = Math.max(1f, mw.contentRect.height());
        float fit = Math.min(cw / Math.max(1f, mw.worldW), ch / Math.max(1f, mw.worldH));
        if (fit <= 0f || Float.isNaN(fit)) fit = 1f;
        mw.fitScale = fit;
        mw.fitTx = mw.contentRect.left + (cw - mw.worldW * fit) / 2f;
        mw.fitTy = mw.contentRect.top + (ch - mw.worldH * fit) / 2f;
        mw.closeRect.set(mw.rect.right - 30f * dens, mw.rect.top + 3f * dens,
            mw.rect.right - 4f * dens, mw.rect.top + mw.titleH - 3f * dens);
        if (mapHasLocalTools(mw.md)) {
            mw.toolsRect.set(mw.closeRect.left - 36f * dens, mw.rect.top + 3f * dens,
                mw.closeRect.left - 3f * dens, mw.rect.top + mw.titleH - 3f * dens);
        } else {
            mw.toolsRect.setEmpty();
        }
    }

    /** True when this map owns desktop-style map-window toolbar tools. */
    private boolean mapHasLocalTools(VmodModule.MapDef md) {
        if (md == null) return false;
        if (!md.mapButtons.isEmpty() || !md.losThreads.isEmpty()
            || !md.layerControls.isEmpty() || md.globalMap != null || !md.flares.isEmpty()) {
            return true;
        }
        for (VmodModule.MapShaderDef s : md.mapShaders) {
            if (s != null && !s.alwaysOn) return true;
        }
        if (module != null) {
            for (VmodModule.ToolbarDef td : module.toolbar) {
                if (td != null && td.mapName != null && td.mapName.equals(md.name)) return true;
            }
        }
        return false;
    }

    private void clampMapWindow(MapWindow mw) {
        int vw = getWidth();
        int vh = getHeight();
        if (vw <= 0 || vh <= 0) return;
        float w = mw.rect.width();
        float h = mw.rect.height();
        if (w > vw) w = vw;
        if (h > vh) h = vh;
        float left = Math.max(0f, Math.min(vw - w, mw.rect.left));
        // Keep the whole window (including title bar and close button) inside the view.
        float top = Math.max(0f, Math.min(vh - h, mw.rect.top));
        mw.rect.set(left, top, left + w, top + h);
    }

    private String counterDetailLocation(VmodModule.MapDef md, float wx, float wy) {
        if (md == null) return "";
        if (module != null) {
            float[][] lay = layoutBoards(md, null);
            for (int bi = 0; bi < md.boards.size() && bi < lay.length; bi++) {
                VmodModule.BoardDef bd = md.boards.get(bi);
                float bx = lay[bi][0], by = lay[bi][1];
                float bw = lay[bi][2], bh = lay[bi][3];
                if (bw <= 0f || bh <= 0f) continue;
                if (wx >= bx && wx <= bx + bw && wy >= by && wy <= by + bh) {
                    float[] gl = boardLocalToGrid(bd, wx - bx, wy - by, bw, bh);
                    float lx = gl[0];
                    float ly = gl[1];
                    if (bd.zones != null) {
                        for (GridArea z : bd.zones) {
                            if (z.containsPoint(lx, ly) && z.hasNumbering) {
                                String n = GridSnap.gridLocationName(z, lx, ly, bw, bh);
                                if (n != null && !n.isEmpty()) return n;
                            }
                        }
                    }
                    if (bd.backgroundGrid != null && bd.backgroundGrid.hasNumbering) {
                        String n = GridSnap.gridLocationName(bd.backgroundGrid, lx, ly, bw, bh);
                        if (n != null && !n.isEmpty()) return n;
                    }
                    for (VmodModule.ZoneInfo zi : bd.zoneInfos) {
                        if (zi != null && zi.path != null && GridSnap.pointInPolygon(zi.path, lx, ly)
                            && zi.name != null && !zi.name.isEmpty()) {
                            return zi.name;
                        }
                    }
                    break;
                }
            }
        }
        return Math.round(wx) + "," + Math.round(wy);
    }

    private String formatCounterDetailText(String fmt, GPiece p, VmodModule.MapDef md, float wx, float wy) {
        if (fmt == null || fmt.isEmpty()) return "";
        String loc = counterDetailLocation(md, wx, wy);
        String mapName = md == null || md.name == null ? "" : md.name;
        String s = fmt.replace("$LocationName$", loc)
            .replace("$locationName$", loc)
            .replace("$location$", loc)
            .replace("$CurrentMap$", mapName)
            .replace("$currentMap$", mapName)
            .replace("$MapName$", mapName);
        s = formatText(s, p);
        return formatWithGlobals(s);
    }

    private List<GPiece> collectCounterDetailPieces(VmodModule.MapDef md, List<GPiece> list,
                                                    GPiece anchor, VmodModule.CounterDetailDef d) {
        List<GPiece> out = new ArrayList<>();
        if (list == null || anchor == null || d == null) return out;
        int deckShown = 0;
        int topLayer = -1;
        String display = d.display == null ? "from top-most layer only" : d.display;
        // Desktop Visitor insertion: pieces are passed top-down and inserted at
        // the front (bottom-up final order).
        for (int i = list.size() - 1; i >= 0; i--) {
            GPiece p = list.get(i);
            if (p == null || p.invisibleToMe()) continue;
            if ("true".equals(p.getProperty("NoStack")) && !d.showNoStack) continue;
            String nonMovable = p.getProperty("cannotMove");
            if ("true".equals(nonMovable)) {
                if (!d.showNonMovable) continue;
            } else {
                String terrain = p.getProperty("Immobile");
                if ("true".equals(terrain) && !d.showMoveSelected) continue;
            }
            String cid = findDeckContainerId(p);
            if (cid != null) {
                if (!d.showDeck) continue;
                if (deckShown >= Math.max(1, d.showNumberFromDeck)) continue;
                ContainerInfo info = restoreContainers.get(cid);
                if (info != null && info.faceDown && !d.showDeckMasked) continue;
            }
            boolean same = sameStackPos(anchor, p);
            if (!same && d.showOverlap) {
                RectF b = p.bounds();
                if (!b.contains(anchor.x, anchor.y)) continue;
            } else if (!same) {
                continue;
            }
            if (!d.propertyFilter.trim().isEmpty() && !matchesFilter(p, d.propertyFilter)) continue;
            int layer = layerOf(md, p);
            String layerName = layerNameFor(md, layer);
            if (topLayer < 0) topLayer = layer;
            if ("from top-most layer only".equals(display)) {
                if (layer != topLayer) continue;
            } else if ("from listed layers only".equals(display)) {
                boolean ok = false;
                for (String ln : d.layerList) {
                    if (ln != null && ln.equals(layerName)) { ok = true; break; }
                }
                if (!ok) continue;
            } else if ("from layers other than those listed".equals(display)) {
                boolean exc = false;
                for (String ln : d.layerList) {
                    if (ln != null && ln.equals(layerName)) { exc = true; break; }
                }
                if (exc) continue;
            } // "from all layers" accepts everything
            // Insert at the front to obtain the bottom-up order used when drawing.
            out.add(0, p);
            if (cid != null) deckShown++;
            if (d.showOnlyTopOfStack) break;
        }
        if (out.isEmpty() && sameStackPos(anchor, anchor)) out.add(anchor);
        return out;
    }

    private String losStateString() {
        if (losDef == null || losMap == null || !losVisible) return "";
        return losMap.name + "|" + losDef.id + "|" + losAx + "|" + losAy + "|"
            + losBx + "|" + losBy + "|" + (losPersisting ? "1" : "0");
    }

    private void applyLosStateString(String s) {
        if (s == null || s.trim().isEmpty()) {
            losDef = null;
            losMap = null;
            losVisible = false;
            losPersisting = false;
            losActive = false;
            losDragging = false;
            losFrom = losTo = losRangeText = "";
            return;
        }
        try {
            String[] f = s.split("\\|");
            if (f.length < 7) return;
            VmodModule.MapDef md = module == null ? null : module.findMap(f[0]);
            if (md == null) return;
            VmodModule.LosThreadDef def = null;
            for (VmodModule.LosThreadDef d : md.losThreads) {
                if (d.id != null && d.id.equals(f[1])) {
                    def = d;
                    break;
                }
            }
            if (def == null) return;
            losMap = md;
            losDef = def;
            losAx = Float.parseFloat(f[2]);
            losAy = Float.parseFloat(f[3]);
            losBx = Float.parseFloat(f[4]);
            losBy = Float.parseFloat(f[5]);
            losPersisting = "1".equals(f[6]);
            losVisible = true;
            losActive = losPersisting;
            losDragging = false;
            updateLosRange();
        } catch (Throwable ignored) {
        }
    }

    private String encodeLosCommandForState(String s) {
        String id = "";
        float ax = 0, ay = 0, bx = 0, by = 0;
        boolean persisting = false;
        boolean reset = true;
        if (s != null && !s.trim().isEmpty()) {
            try {
                String[] f = s.split("\\|");
                if (f.length >= 7) {
                    id = f[1];
                    ax = Float.parseFloat(f[2]);
                    ay = Float.parseFloat(f[3]);
                    bx = Float.parseFloat(f[4]);
                    by = Float.parseFloat(f[5]);
                    persisting = "1".equals(f[6]);
                    reset = false;
                }
            } catch (Throwable ignored) {
            }
        }
        if (reset && losDef != null && losDef.id != null) id = losDef.id;
        if (id == null || id.isEmpty()) return "";
        Seq.Encoder e = new Seq.Encoder('\t');
        e.append("LOS").append(id)
            .append(String.valueOf(Math.round(ax))).append(String.valueOf(Math.round(ay)))
            .append(String.valueOf(Math.round(bx))).append(String.valueOf(Math.round(by)))
            .append(persisting ? "true" : "false").append("false")
            .append(reset ? "true" : "false");
        return e.getValue();
    }

    private void notifyLosOnlineChange() {
        if (onlineMode && !applyingOnline && listener != null) listener.onStateCommitted();
    }

    private String resetLosCommandForId(String id) {
        if (id == null || id.isEmpty()) return "";
        Seq.Encoder e = new Seq.Encoder('\t');
        e.append("LOS").append(id).append("0").append("0").append("0").append("0")
            .append("false").append("false").append("true");
        return e.getValue();
    }

    private void applyLosCommandString(String cmd) {
        if (cmd == null || !cmd.startsWith("LOS")) return;
        Seq.Decoder d = new Seq.Decoder(cmd, '\t');
        String head = d.nextToken("");
        if (!"LOS".equals(head)) return;
        String id = d.nextToken("");
        if (id.isEmpty()) return;
        int ax = d.nextInt(0);
        int ay = d.nextInt(0);
        int bx = d.nextInt(0);
        int by = d.nextInt(0);
        boolean persisting = d.nextBoolean(false);
        boolean mirroring = d.nextBoolean(false);
        boolean reset = d.nextBoolean(false);
        VmodModule.MapDef md = null;
        VmodModule.LosThreadDef def = null;
        if (module != null) {
            for (VmodModule.MapDef m : module.maps) {
                for (VmodModule.LosThreadDef l : m.losThreads) {
                    if (l.id != null && l.id.equals(id)) {
                        md = m;
                        def = l;
                        break;
                    }
                }
                if (def != null) break;
            }
        }
        if (reset || def == null) {
            losDef = null;
            losMap = null;
            losVisible = false;
            losPersisting = false;
            losActive = false;
            losDragging = false;
            losFrom = losTo = losRangeText = "";
            invalidate();
            return;
        }
        losMap = md;
        losDef = def;
        losAx = ax;
        losAy = ay;
        losBx = bx;
        losBy = by;
        losPersisting = persisting;
        losVisible = true;
        losActive = persisting;
        losDragging = false;
        updateLosRange();
        invalidate();
    }

    private String formatMapMoveReport(VmodModule.MapDef md, GPiece p, String fromLoc, String toLoc, boolean crossMap) {
        if (md == null || p == null) return "";
        String fmt = crossMap ? md.moveToFormat : md.moveWithinFormat;
        if (fmt == null || fmt.trim().isEmpty()) return "";
        if (md.onlyReportChangedLocation && fromLoc != null && fromLoc.equals(toLoc)) return "";
        String loc = toLoc == null ? "" : toLoc;
        String prev = fromLoc == null ? "" : fromLoc;
        String mapName = md.name == null ? "" : md.name;
        String s = fmt.replace("$pieceName$", p.getName() == null ? "" : p.getName())
            .replace("$oldPieceName$", p.getName() == null ? "" : p.getName())
            .replace("$previousLocation$", prev)
            .replace("$location$", loc)
            .replace("$previousMap$", mapName)
            .replace("$mapName$", mapName)
            .replace("$CurrentMap$", mapName)
            .replace("$playerName$", localPlayerName == null ? "" : localPlayerName)
            .replace("$PlayerName$", localPlayerName == null ? "" : localPlayerName)
            .replace("$playerSide$", localPlayerSide == null ? "" : localPlayerSide)
            .replace("$PlayerSide$", localPlayerSide == null ? "" : localPlayerSide);
        s = formatText(s, p);
        return formatWithGlobals(s);
    }

    private boolean shouldAutoMarkMoved(VmodModule.MapDef md) {
        if (md == null) return true;
        String opt = md.markMovedOption == null ? "Always" : md.markMovedOption;
        if ("Never".equalsIgnoreCase(opt)) return false;
        if ("Always".equalsIgnoreCase(opt)) return true;
        // "Use Preferences Setting"
        return markMovedPref;
    }

    private void logMapMoveReport(VmodModule.MapDef md, GPiece p, String fromLoc, String toLoc, boolean crossMap) {
        if (md != null && md.suppressAuto) return;
        if (!autoReportEnabled) return;
        String report = formatMapMoveReport(md, p, fromLoc, toLoc, crossMap);
        if (report != null && !report.trim().isEmpty()) addReportLog(report);
    }

    private void addReportLog(String report) {
        if (report == null || report.trim().isEmpty()) return;
        addLog(report);
        if (!applyingOnline && listener != null) listener.onGameReport(report);
    }

    public void setAutoReportEnabled(boolean enabled) {
        autoReportEnabled = enabled;
    }

    public void setSendToLocationMoveTrails(boolean enabled) {
        sendToLocationMoveTrails = enabled;
    }

    public void toggleLosThread(VmodModule.MapDef md, int index) {
        if (md == null || index < 0 || index >= md.losThreads.size()) return;
        VmodModule.LosThreadDef def = md.losThreads.get(index);
        if ((losActive || losVisible) && losDef == def && losMap == md) {
            losActive = false;
            losVisible = false;
            losPersisting = false;
            losDragging = false;
            losDef = null;
            losMap = null;
            losFrom = losTo = losRangeText = "";
            invalidate();
            notifyLosOnlineChange();
            return;
        }
        if (md != map) {
            addLog("[系统] 请先切换到地图「" + md.name + "」再使用视线工具");
            return;
        }
        losMap = md;
        losDef = def;
        losActive = true;
        losVisible = false;
        losPersisting = false;
        losDragging = false;
        losAx = losAy = losBx = losBy = 0f;
        losFrom = losTo = losRangeText = "";
        invalidate();
    }

    public boolean isLosActive() {
        return losActive || losVisible;
    }

    /** Piece opacity while an LOS thread with hideCounters is active on this map. */
    private int losPieceOpacityAlpha(VmodModule.MapDef md) {
        if (losDef != null && losDef.hideCounters && losMap == md && (losActive || losVisible)) {
            int pct = Math.max(0, Math.min(100, losDef.hideOpacity));
            return pct * 255 / 100;
        }
        return 255;
    }

    private String losLocationName(float wx, float wy) {
        return counterDetailLocation(map, wx, wy);
    }

    private void updateLosRange() {
        if (losDef == null || map == null) {
            losRangeText = "";
            return;
        }
        losFrom = losLocationName(losAx, losAy);
        losTo = losLocationName(losBx, losBy);
        int range = 0;
        if (losDef.rangeScale > 0) {
            double dist = Math.hypot(losBx - losAx, losBy - losAy);
            double round = 0.5;
            if ("Up".equalsIgnoreCase(losDef.rangeRounding)) round = 1.0;
            else if ("Down".equalsIgnoreCase(losDef.rangeRounding)) round = 0.0;
            range = (int) (round + dist / Math.max(1, losDef.rangeScale));
        } else if (module != null) {
            float[][] lay = layoutBoards(map, null);
            for (int bi = 0; bi < map.boards.size() && bi < lay.length; bi++) {
                VmodModule.BoardDef bd = map.boards.get(bi);
                float bx = lay[bi][0], by = lay[bi][1];
                float bw = lay[bi][2], bh = lay[bi][3];
                float[] gl = boardWorldToGrid(bd, bx, by, bw, bh, losAx, losAy);
                float lx = gl[0], ly = gl[1];
                if (bw > 0 && bh > 0 && lx >= 0 && lx <= bw && ly >= 0 && ly <= bh) {
                    GridArea grid = null;
                    for (GridArea z : bd.zones) {
                        if (z.containsPoint(lx, ly) && z.hasGrid()) {
                            grid = z;
                            break;
                        }
                    }
                    if (grid == null && bd.backgroundGrid != null && bd.backgroundGrid.hasGrid()) {
                        grid = bd.backgroundGrid;
                    }
                    if (grid != null) {
                        float[] g2 = boardWorldToGrid(bd, bx, by, bw, bh, losBx, losBy);
                        range = GridSnap.rangeArea(grid, lx, ly, g2[0], g2[1]);
                    }
                    break;
                }
            }
        }
        losRangeText = String.valueOf(Math.max(0, range));
    }

    private void reportLos() {
        if (losDef == null || losRangeText == null || losRangeText.isEmpty()) return;
        String fmt = losDef.report == null ? "" : losDef.report;
        if (fmt.trim().isEmpty()) return;
        fmt = fmt.replace("$FromLocation$", losFrom == null ? "" : losFrom)
            .replace("$from$", losFrom == null ? "" : losFrom)
            .replace("$ToLocation$", losTo == null ? "" : losTo)
            .replace("$to$", losTo == null ? "" : losTo)
            .replace("$Range$", losRangeText)
            .replace("$range$", losRangeText)
            .replace("$NumberOfLocationsChecked$", "0")
            .replace("$AllLocationsChecked$", "");
        fmt = formatWithGlobals(fmt);
        if (!fmt.isEmpty()) addReportLog(fmt);
    }

    private boolean handleLosTouch(MotionEvent event) {
        if (!losActive && !losVisible) return false;
        if (losDef == null || map == null || losMap != map) {
            losActive = false;
            losVisible = false;
            return false;
        }
        int action = event.getActionMasked();
        float x = event.getX();
        float y = event.getY();
        if (action == MotionEvent.ACTION_DOWN) {
            if (losPersisting) return true;
            losAx = screenToWorldX(x);
            losAy = screenToWorldY(y);
            if (losDef.snapStart && hasGridSnap()) {
                float[] sn = snapWorld(losAx, losAy);
                losAx = sn[0];
                losAy = sn[1];
            }
            losBx = losAx;
            losBy = losAy;
            losVisible = true;
            losDragging = true;
            updateLosRange();
            invalidate();
            return true;
        }
        if (action == MotionEvent.ACTION_MOVE) {
            if (!losDragging) return true;
            losBx = screenToWorldX(x);
            losBy = screenToWorldY(y);
            if (losDef.snapEnd && hasGridSnap()) {
                float[] sn = snapWorld(losBx, losBy);
                losBx = sn[0];
                losBy = sn[1];
            }
            updateLosRange();
            invalidate();
            return true;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            if (!losDragging) return true;
            losDragging = false;
            if (action == MotionEvent.ACTION_UP) {
                updateLosRange();
                reportLos();
                if ("Always".equalsIgnoreCase(losDef.persistence)) {
                    losPersisting = true;
                    losVisible = true;
                    losActive = true;
                } else {
                    losPersisting = false;
                    losVisible = false;
                    losActive = false;
                }
            } else {
                losPersisting = false;
                losVisible = false;
                losActive = false;
            }
            if (action == MotionEvent.ACTION_UP) notifyLosOnlineChange();
            invalidate();
            return true;
        }
        return true;
    }

    private void drawLosThread(Canvas canvas) {
        if (!losVisible || losDef == null || map == null || losMap != map) return;
        float dens = getResources().getDisplayMetrics().density;
        float x1 = losAx * scale + tx;
        float y1 = losAy * scale + ty;
        float x2 = losBx * scale + tx;
        float y2 = losBy * scale + ty;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(losDef.threadColor);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, losDef.losThickness * dens * 0.6f));
        canvas.drawLine(x1, y1, x2, y2, p);
        p.setStyle(Paint.Style.FILL);
        canvas.drawCircle(x1, y1, 3f * dens, p);
        canvas.drawCircle(x2, y2, 3f * dens, p);
        if (losDef.drawRange && losRangeText != null && !losRangeText.isEmpty()) {
            Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
            tp.setTextSize(Math.max(11f * dens, 13f * dens));
            Paint.FontMetrics fm = tp.getFontMetrics();
            float tw = tp.measureText(losRangeText);
            float padH = 4f * dens;
            float boxW = tw + padH * 2f;
            float boxH = (fm.descent - fm.ascent) + 4f * dens;
            float mx = (x1 + x2) / 2f;
            float my = (y1 + y2) / 2f;
            RectF r = new RectF(mx - boxW / 2f, my - boxH / 2f, mx + boxW / 2f, my + boxH / 2f);
            Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
            bg.setColor(losDef.rangeBg);
            canvas.drawRoundRect(r, 4f * dens, 4f * dens, bg);
            tp.setColor(losDef.rangeFg);
            tp.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(losRangeText, mx, my - (fm.ascent + fm.descent) / 2f, tp);
        }
    }

    public void triggerFlare(VmodModule.MapDef md, float wx, float wy) {
        if (md == null || md.flares.isEmpty()) return;
        VmodModule.FlareDef def = md.flares.get(0);
        FlareAnim fa = new FlareAnim();
        fa.x = wx;
        fa.y = wy;
        fa.def = def;
        fa.mapName = md.name;
        fa.start = android.os.SystemClock.uptimeMillis();
        flareAnims.add(fa);
        String loc = counterDetailLocation(md, wx, wy);
        String fmt = def.reportFormat == null ? "" : def.reportFormat;
        String reportText = "";
        if (!fmt.trim().isEmpty()) {
            String s = fmt.replace("$FlareName$", def.name == null ? "" : def.name)
                .replace("$FlareLocation$", loc)
                .replace("$FlareZone$", loc)
                .replace("$FlareMap$", md.name == null ? "" : md.name)
                .replace("$playerName$", localPlayerName == null ? "" : localPlayerName)
                .replace("$PlayerName$", localPlayerName == null ? "" : localPlayerName)
                .replace("$playerSide$", localPlayerSide == null ? "" : localPlayerSide)
                .replace("$PlayerSide$", localPlayerSide == null ? "" : localPlayerSide);
            s = formatWithGlobals(s);
            if (!s.isEmpty()) {
                reportText = s.startsWith("*") ? s : "* " + s;
                addLog(reportText);
            }
        }
        invalidate();
        if (listener != null) listener.onFlareTriggered(md, def, wx, wy, reportText);
    }

    /** Trigger the map's default flare at the map center (used by the map-window tools menu). */
    public void triggerFlareOnMap(VmodModule.MapDef md) {
        if (md == null || md.flares.isEmpty()) return;
        MapWindow mw = findMapWindow(md);
        float cx, cy;
        if (mw != null && mw.worldW > 0f && mw.worldH > 0f) {
            cx = mw.worldW / 2f;
            cy = mw.worldH / 2f;
        } else {
            cx = mapW / 2f;
            cy = mapH / 2f;
        }
        triggerFlare(md, cx, cy);
    }

    /** Remote FLARE command from another client: show animation without re-broadcasting. */
    public void applyRemoteFlare(String cmd) {
        if (cmd == null || !cmd.startsWith("FLARE" + '\t')) return;
        Seq.Decoder sd = new Seq.Decoder(cmd, '\t');
        sd.nextToken(""); // FLARE
        String id = sd.nextToken("");
        float wx = (float) sd.nextDouble(0);
        float wy = (float) sd.nextDouble(0);
        if (module == null) return;
        for (VmodModule.MapDef md : module.maps) {
            for (VmodModule.FlareDef f : md.flares) {
                if (f != null && id.equals(f.id)) {
                    FlareAnim fa = new FlareAnim();
                    fa.x = wx;
                    fa.y = wy;
                    fa.def = f;
                    fa.mapName = md.name;
                    fa.start = android.os.SystemClock.uptimeMillis();
                    flareAnims.add(fa);
                    invalidate();
                    return;
                }
            }
        }
    }

    private void drawFlares(Canvas canvas) {
        if (flareAnims.isEmpty() || map == null) return;
        long now = android.os.SystemClock.uptimeMillis();
        float dens = getResources().getDisplayMetrics().density;
        for (int i = flareAnims.size() - 1; i >= 0; i--) {
            FlareAnim fa = flareAnims.get(i);
            if (fa == null || fa.def == null) {
                flareAnims.remove(i);
                continue;
            }
            double pps = Math.max(0.2, fa.def.pulsesPerSec);
            long duration = (long) (Math.max(1, fa.def.pulses) * 1000.0 / pps);
            if (!fa.def.noAnimation) duration = Math.max(800L, duration);
            long elapsed = now - fa.start;
            if (elapsed > duration) {
                flareAnims.remove(i);
                continue;
            }
            if (!map.name.equals(fa.mapName)) continue;
            float sx = fa.x * scale + tx;
            float sy = fa.y * scale + ty;
            float baseR = Math.max(8f, fa.def.circleSize * scale);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(fa.def.color);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.5f * dens);
            if (fa.def.noAnimation) {
                p.setAlpha(200);
                canvas.drawCircle(sx, sy, baseR, p);
            } else {
                double cycle = (elapsed / 1000.0) * pps;
                float phase = (float) (cycle - Math.floor(cycle));
                float r = baseR * (fa.def.circleScale ? phase : 1f);
                p.setAlpha((int) (220 * (1f - phase)));
                canvas.drawCircle(sx, sy, Math.max(2f, r), p);
            }
        }
        if (!flareAnims.isEmpty()) postInvalidateOnAnimation();
    }

    private void sendCustomOnlineCommand(String cmd) {
        if (cmd == null || cmd.isEmpty()) return;
        if (onlineMode && !applyingOnline && listener != null) {
            listener.onCustomOnlineCommand(cmd);
        }
    }

    private void triggerLocationHighlight(VmodModule.MapDef md, float wx, float wy,
                                           boolean fromRemote, boolean broadcast) {
        if (md == null || md.locationHighlighter == null) return;
        VmodModule.LocationHighlighterDef def = md.locationHighlighter;
        long dur = Math.max(100, def.duration);
        removeCallbacks(highlightEndRunnable);
        highlightKind = 1;
        highlightMap = md;
        highlightX = wx;
        highlightY = wy;
        highlightColor = def.color;
        highlightRadius = Math.max(1f, def.radius);
        highlightThickness = Math.max(1, def.thickness);
        highlightUntil = android.os.SystemClock.uptimeMillis() + dur;
        postDelayed(highlightEndRunnable, dur);
        if (fromRemote) {
            if (broadcast && md == map) centerMapOnWorld(wx, wy);
        } else {
            sendCustomOnlineCommand("LOCATION_HIGHLIGHTER:" + Math.round(wx) + "," + Math.round(wy) + ",false");
        }
        invalidate();
    }

    private void triggerLookAt(VmodModule.MapDef md, float wx, float wy, boolean fromRemote) {
        if (md == null || md.lookAt == null) return;
        VmodModule.LookAtDef def = md.lookAt;
        removeCallbacks(highlightEndRunnable);
        highlightKind = 2;
        highlightMap = md;
        highlightX = wx;
        highlightY = wy;
        highlightColor = def.color;
        highlightRadius = Math.max(1f, def.size / 2f);
        highlightThickness = 3;
        highlightUntil = android.os.SystemClock.uptimeMillis() + Math.max(100, def.duration);
        postDelayed(highlightEndRunnable, Math.max(100, def.duration));
        if (fromRemote) {
            if (md == map) centerMapOnWorld(wx, wy);
        } else {
            sendCustomOnlineCommand("LOOKAT:" + Math.round(wx) + "," + Math.round(wy));
        }
        invalidate();
    }

    private void drawMapHighlight(Canvas canvas) {
        if (highlightKind == 0 || map == null) return;
        if (android.os.SystemClock.uptimeMillis() > highlightUntil) {
            highlightKind = 0;
            return;
        }
        if (highlightMap != null && highlightMap != map) return;
        float cx = highlightX * scale + tx;
        float cy = highlightY * scale + ty;
        float r = Math.max(2f, highlightRadius * scale);
        float dens = getResources().getDisplayMetrics().density;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(highlightColor);
        p.setStrokeWidth(highlightKind == 2 ? Math.max(1f, 3f * dens)
            : Math.max(1f, highlightThickness * dens));
        canvas.drawOval(cx - r, cy - r, cx + r, cy + r, p);
    }

    // ------------------------------------------------------------------
    // LayeredPieceCollection / LayerControl
    // ------------------------------------------------------------------

    private int layerCount(VmodModule.MapDef md) {
        if (md == null || md.layeredCollection == null) return 1;
        return md.layeredCollection.layerOrder.size() + 1;
    }

    private int layerOf(VmodModule.MapDef md, GPiece p) {
        if (md == null || md.layeredCollection == null || p == null) return 0;
        String propName = md.layeredCollection.property;
        if (propName == null || propName.isEmpty()) return md.layeredCollection.layerOrder.size();
        String v = p.getProperty(propName);
        if (v == null) v = formatWithGlobals(propName);
        if (v != null) {
            for (int i = 0; i < md.layeredCollection.layerOrder.size(); i++) {
                if (v.equals(md.layeredCollection.layerOrder.get(i))) return i;
            }
        }
        return md.layeredCollection.layerOrder.size();
    }

    private String layerKey(VmodModule.MapDef md, int idx) {
        if (md != null && md.layeredCollection != null && idx >= 0
            && idx < md.layeredCollection.layerOrder.size()) {
            return md.layeredCollection.layerOrder.get(idx);
        }
        return "#" + idx;
    }

    private String layerNameFor(VmodModule.MapDef md, int idx) {
        if (md == null || md.layeredCollection == null) return "";
        return layerKey(md, idx);
    }

    private boolean layerEnabled(VmodModule.MapDef md, int idx) {
        Set<String> dis = layerDisabled.get(md == null ? "" : md.name);
        return dis == null || !dis.contains(layerKey(md, idx));
    }

    private boolean pieceLayerVisible(VmodModule.MapDef md, GPiece p) {
        if (md == null || md.layeredCollection == null || p == null) return true;
        return layerEnabled(md, layerOf(md, p));
    }

    private List<GPiece> orderedPiecesForMap(VmodModule.MapDef md, List<GPiece> list) {
        if (md == null || md.layeredCollection == null || list == null || list.isEmpty()) return list;
        int n = layerCount(md);
        int bottom = layerBottomIndex.containsKey(md.name) ? layerBottomIndex.get(md.name) : 0;
        bottom = ((bottom % n) + n) % n;
        List<GPiece> out = new ArrayList<>(list.size());
        for (int k = 0; k < n; k++) {
            int li = (bottom + k) % n;
            if (!layerEnabled(md, li)) continue;
            for (GPiece p : list) {
                if (p != null && layerOf(md, p) == li) out.add(p);
            }
        }
        return out;
    }

    /** Execute a LayerControl button action (Rotate/Enable/Disable/Toggle/Reset). */
    public boolean handleLayerControl(VmodModule.MapDef md, VmodModule.LayerControlDef lc) {
        if (md == null || lc == null || md.layeredCollection == null) return false;
        int n = layerCount(md);
        String cmd = lc.command == null ? "" : lc.command;
        Set<String> dis = layerDisabled.get(md.name);
        if (dis == null) {
            dis = new LinkedHashSet<>();
            layerDisabled.put(md.name, dis);
        }
        if ("Reset All Layers".equals(cmd)) {
            layerBottomIndex.put(md.name, 0);
            dis.clear();
        } else if ("Rotate Layer Order Up".equals(cmd) || "Rotate Layer Order Down".equals(cmd)) {
            boolean up = cmd.endsWith("Up");
            int bottom = layerBottomIndex.containsKey(md.name) ? layerBottomIndex.get(md.name) : 0;
            int targetBottom = bottom;
            int tries = lc.skip ? n : 1;
            for (int t = 0; t < tries; t++) {
                targetBottom = up ? targetBottom - 1 : targetBottom + 1;
                targetBottom = ((targetBottom % n) + n) % n;
                int top = (targetBottom - 1 + n) % n;
                if (!lc.skip) break;
                boolean has = false;
                List<GPiece> list = md == map ? pieces : mapPieces.get(md.name);
                if (list != null) {
                    for (GPiece p : list) {
                        if (p != null && layerOf(md, p) == top) { has = true; break; }
                    }
                }
                if (has) break;
            }
            layerBottomIndex.put(md.name, targetBottom);
        } else {
            for (String spec : lc.layers) {
                if (spec == null || spec.isEmpty()) continue;
                int idx = -1;
                try {
                    idx = Integer.parseInt(spec);
                } catch (NumberFormatException e) {
                    for (int i = 0; i < md.layeredCollection.layerOrder.size(); i++) {
                        if (spec.equals(md.layeredCollection.layerOrder.get(i))) { idx = i; break; }
                    }
                }
                if (idx < 0 || idx >= n) continue;
                String key = layerKey(md, idx);
                if ("Make Layer Active".equals(cmd)) dis.remove(key);
                else if ("Make Layer Inactive".equals(cmd)) dis.add(key);
                else if ("Switch Layer between Active and Inactive".equals(cmd)) {
                    if (!dis.remove(key)) dis.add(key);
                }
            }
        }
        invalidate();
        return true;
    }

    public void setMarkMovedPreference(boolean value) {
        markMovedPref = value;
        if (module != null) module.showMarkMoved = value;
        invalidate();
    }

    // ------------------------------------------------------------------
    // MapShader / AreaOfEffect shading
    // ------------------------------------------------------------------

    public void toggleMapShader(VmodModule.MapShaderDef s, VmodModule.MapDef md) {
        if (s == null || s.alwaysOn) return;
        s.toggle();
        invalidate();
    }

    private Path boardShadePath(VmodModule.MapDef md, VmodModule.MapShaderDef s) {
        Path p = new Path();
        float[][] lay = layoutBoards(md, null);
        for (int bi = 0; bi < md.boards.size() && bi < lay.length; bi++) {
            VmodModule.BoardDef bd = md.boards.get(bi);
            float bx = lay[bi][0], by = lay[bi][1];
            float bw = lay[bi][2], bh = lay[bi][3];
            if (bw > 0f && bh > 0f) {
                boolean doShade;
                if ("No, exclude Boards in list".equals(s.boards)) {
                    doShade = !s.boardList.contains(bd.name);
                } else if ("No, only shade Boards in List".equals(s.boards)) {
                    doShade = s.boardList.contains(bd.name);
                } else {
                    doShade = true;
                }
                if (doShade) p.addRect(bx, by, bx + bw, by + bh, Path.Direction.CW);
            }
        }
        return p;
    }

    private float gridScaleForPiece(VmodModule.MapDef md, GPiece piece, float wx) {
        if (md == null || module == null) return 0f;
        float[][] lay = layoutBoards(md, null);
        for (int bi = 0; bi < md.boards.size() && bi < lay.length; bi++) {
            VmodModule.BoardDef bd = md.boards.get(bi);
            float bx = lay[bi][0], by = lay[bi][1];
            float bw = lay[bi][2], bh = lay[bi][3];
            if (bw > 0f && bh > 0f && wx >= bx && wx <= bx + bw
                && piece.y >= by && piece.y <= by + bh) {
                float[] gl = boardWorldToGrid(bd, bx, by, bw, bh, wx, piece.y);
                float lx = gl[0];
                float ly = gl[1];
                GridArea best = null;
                for (GridArea z : bd.zones) {
                    if (z != null && z.gridType != GridArea.TYPE_NONE && z.containsPoint(lx, ly)) {
                        best = z;
                        break;
                    }
                }
                if (best == null) best = bd.backgroundGrid;
                if (best != null) {
                    if (best.gridType == GridArea.TYPE_SQUARE) return (float) Math.max(best.dx, best.dy);
                    if (best.gridType == GridArea.TYPE_HEX) return (float) Math.max(best.dx, best.dy);
                }
                return 0f;
            }
        }
        return 0f;
    }

    private Path aoeShapeForPiece(VmodModule.MapDef md, GPiece p, Trait t) {
        if (md == null || p == null || t == null) return null;
        if (!(t.aoeAlwaysActive || t.aoeActive || t.aoeLocallyActive)) return null;
        if (t.aoeMapShaderName == null || t.aoeMapShaderName.isEmpty()) return null;
        int cells = t.aoeRadius;
        if (!t.aoeFixedRadius && t.aoeRadiusMarker != null && !t.aoeRadiusMarker.isEmpty()) {
            String rv = p.getProperty(t.aoeRadiusMarker);
            if (rv == null) rv = formatWithGlobals(t.aoeRadiusMarker);
            try {
                cells = Integer.parseInt(rv == null ? "0" : rv.trim());
            } catch (Exception e) {
                cells = 0;
            }
        }
        if (cells >= 1) {
            Path gridPath = buildAoePath(md, p, cells);
            if (gridPath != null) return gridPath;
        }
        if (cells <= 1) {
            float scaleGrid = gridScaleForPiece(md, p, p.x);
            float radius = cells <= 0 ? 0f : (scaleGrid > 0f ? scaleGrid * 0.85f : 50f);
            if (radius <= 0f) radius = 50f;
            Path path = new Path();
            path.addCircle(p.x, p.y, radius, Path.Direction.CW);
            return path;
        }
        float scaleGrid = gridScaleForPiece(md, p, p.x);
        float radius = scaleGrid > 0f ? scaleGrid * (cells + 0.35f) : cells * 50f;
        Path path = new Path();
        path.addCircle(p.x, p.y, radius, Path.Direction.CW);
        return path;
    }

    /** Exact GeometricGrid-style cell union for AreaOfEffect radius on Hex/Square grids. */
    private Path buildAoePath(VmodModule.MapDef md, GPiece p, int cells) {
        if (module == null || md == null || p == null || cells < 1) return null;
        float[][] lay = layoutBoards(md, null);
        for (int bi = 0; bi < md.boards.size() && bi < lay.length; bi++) {
            VmodModule.BoardDef bd = md.boards.get(bi);
            float bx = lay[bi][0], by = lay[bi][1];
            float bw = lay[bi][2], bh = lay[bi][3];
            if (bw > 0f && bh > 0f && p.x >= bx && p.x <= bx + bw
                && p.y >= by && p.y <= by + bh) {
                float[] gl = boardWorldToGrid(bd, bx, by, bw, bh, p.x, p.y);
                float lx = gl[0];
                float ly = gl[1];
                GridArea g = null;
                for (GridArea z : bd.zones) {
                    if (z != null && (z.gridType == GridArea.TYPE_HEX || z.gridType == GridArea.TYPE_SQUARE)
                        && z.containsPoint(lx, ly)) {
                        g = z;
                        break;
                    }
                }
                if (g == null && bd.backgroundGrid != null
                    && (bd.backgroundGrid.gridType == GridArea.TYPE_HEX
                        || bd.backgroundGrid.gridType == GridArea.TYPE_SQUARE)) {
                    g = bd.backgroundGrid;
                }
                if (g == null) return null;
                Path out = new Path();
                if (g.gridType == GridArea.TYPE_HEX) {
                    double dx = g.dx > 0 ? g.dx : 100.0;
                    double dy = g.dy > 0 ? g.dy : 100.0;
                    int c0 = (int) Math.floor((lx - g.ox) / dx + 0.5);
                    double off0 = (c0 % 2 == 0) ? 0 : dy / 2.0;
                    int r0 = (int) Math.round((ly - g.oy - off0) / dy);
                    int pad = cells + 2;
                    for (int c = c0 - pad; c <= c0 + pad; c++) {
                        double off = (Math.abs(c) % 2 == 0) ? 0 : dy / 2.0;
                        double cx = g.ox + c * dx;
                        for (int r = r0 - pad; r <= r0 + pad; r++) {
                            double cy = g.oy + r * dy + off;
                            if (GridSnap.rangeArea(g, lx, ly, (float) cx, (float) cy) > cells) continue;
                            Path cell = new Path();
                            float wx = (float) (bx + cx);
                            float wy = (float) (by + cy);
                            cell.moveTo(wx, wy - (float) (dy / 2.0));
                            cell.lineTo(wx + (float) (dx / 2.0), wy - (float) (dy / 4.0));
                            cell.lineTo(wx + (float) (dx / 2.0), wy + (float) (dy / 4.0));
                            cell.lineTo(wx, wy + (float) (dy / 2.0));
                            cell.lineTo(wx - (float) (dx / 2.0), wy + (float) (dy / 4.0));
                            cell.lineTo(wx - (float) (dx / 2.0), wy - (float) (dy / 4.0));
                            cell.close();
                            try {
                                out.op(cell, Path.Op.UNION);
                            } catch (Throwable ignored) {
                            }
                        }
                    }
                } else {
                    double dx = g.dx > 0 ? g.dx : 48.0;
                    double dy = g.dy > 0 ? g.dy : 48.0;
                    float[] snap = GridSnap.snapSquare(g, lx, ly);
                    float nx0 = Math.round((float) ((snap[0] - g.ox) / (dx / 2.0)));
                    float ny0 = Math.round((float) ((snap[1] - g.oy) / (dy / 2.0)));
                    int pad = cells * 2 + 2;
                    for (int nx = (int) nx0 - pad; nx <= nx0 + pad; nx++) {
                        double cx = g.ox + nx * dx / 2.0;
                        for (int ny = (int) ny0 - pad; ny <= ny0 + pad; ny++) {
                            double cy = g.oy + ny * dy / 2.0;
                            if (GridSnap.rangeArea(g, lx, ly, (float) cx, (float) cy) > cells) continue;
                            float wx = (float) (bx + cx);
                            float wy = (float) (by + cy);
                            RectF cell = new RectF(wx - (float) (dx / 2.0), wy - (float) (dy / 2.0),
                                wx + (float) (dx / 2.0), wy + (float) (dy / 2.0));
                            Path cp = new Path();
                            cp.addRect(cell, Path.Direction.CW);
                            try {
                                out.op(cp, Path.Op.UNION);
                            } catch (Throwable ignored) {
                            }
                        }
                    }
                }
                if (isBoardReversed(bd)) {
                    Matrix rm = new Matrix();
                    rm.setRotate(180f, bx + bw / 2f, by + bh / 2f);
                    out.transform(rm);
                }
                return out;
            }
        }
        return null;
    }

    private Path mapShaderShape(VmodModule.MapDef md, VmodModule.MapShaderDef s, List<GPiece> list) {
        if ("rsr.RsrMapShader".equals(s.rulesClass)) {
            return rsrShaderPath(md, s);
        }
        if (TerrainShaderEngine.supports(s)) {
            GPiece dec = s.decoratorTrait != null && s.decoratorTrait.terrainActive ? s.decoratorPiece : null;
            return TerrainShaderEngine.buildPath(this, md, s, dec);
        }
        boolean foreground = "Foreground".equals(s.type);
        Path base = foreground ? new Path() : boardShadePath(md, s);
        if (list != null) {
            for (GPiece p : list) {
                if (p == null || p.invisibleToMe()) continue;
                for (Trait t : p.traits) {
                    if (!"AreaOfEffect".equals(t.kind)) continue;
                    if (t.aoeMapShaderName == null || !t.aoeMapShaderName.equals(s.name)) continue;
                    Path a = aoeShapeForPiece(md, p, t);
                    if (a == null) continue;
                    try {
                        if (foreground) base.op(a, Path.Op.UNION);
                        else base.op(a, Path.Op.DIFFERENCE);
                    } catch (Throwable ignored) {
                    }
                }
            }
        }
        return base;
    }

    private Shader shaderPattern(VmodModule.MapShaderDef s, float pxScale) {
        Bitmap tile;
        if ("Custom Image".equals(s.pattern)) {
            tile = module.images.get(s.image);
            if (tile == null) return null;
        } else {
            tile = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888);
            Canvas tc = new Canvas(tile);
            Paint tp = new Paint();
            tp.setColor((s.color & 0x00FFFFFF) | 0xFF000000);
            int c = (s.color >>> 24) & 0xFF;
            tp.setAlpha(c);
            if ("25%".equals(s.pattern)) {
                tc.drawPoint(0, 0, tp);
            } else if ("50%".equals(s.pattern)) {
                tc.drawPoint(0, 0, tp);
                tc.drawPoint(1, 1, tp);
            } else if ("75%".equals(s.pattern)) {
                tc.drawPoint(0, 0, tp);
                tc.drawPoint(1, 0, tp);
                tc.drawPoint(1, 1, tp);
            } else {
                tc.drawRect(0, 0, 2, 2, tp);
            }
        }
        if (tile == null) return null;
        BitmapShader bs = new BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        if ("Custom Image".equals(s.pattern) && !s.scaleImage) {
            // Fixed-size image pattern: keep the tile at image pixel size on screen.
            Matrix m = new Matrix();
            float inv = 1f / Math.max(0.05f, pxScale);
            m.setScale(inv, inv);
            bs.setLocalMatrix(m);
        }
        return bs;
    }

    private void drawMapShaders(Canvas canvas, VmodModule.MapDef md, float pxScale, List<GPiece> list, boolean above) {
        if (module == null || md == null || md.mapShaders.isEmpty()) return;
        for (VmodModule.MapShaderDef s : md.mapShaders) {
            if (s == null || !s.visible) continue;
            if (s.drawOver != above) continue;
            if (s.opacity <= 0) continue;
            Path shape = mapShaderShape(md, s, list);
            if (shape == null || shape.isEmpty()) continue;
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.FILL);
            if ("Custom Image".equals(s.pattern)) {
                Shader sh = shaderPattern(s, pxScale);
                if (sh != null) {
                    p.setShader(sh);
                    p.setAlpha(Math.round(255f * s.opacity / 100f));
                } else {
                    p.setColor(s.color);
                    int a = Math.round(((s.color >>> 24) & 0xFF) * (s.opacity / 100f));
                    p.setAlpha(a);
                }
            } else {
                Shader sh = shaderPattern(s, pxScale);
                if (sh != null) p.setShader(sh);
                // Pattern tile carries the configured color+alpha; Paint alpha is only the opacity slider.
                p.setAlpha(Math.round(255f * s.opacity / 100f));
            }
            canvas.drawPath(shape, p);
            if (s.border && s.borderWidth > 0 && s.borderOpacity > 0) {
                Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG);
                bp.setStyle(Paint.Style.STROKE);
                bp.setStrokeWidth(Math.max(1f, s.borderWidth) / Math.max(0.05f, pxScale));
                bp.setStrokeCap(Paint.Cap.ROUND);
                bp.setStrokeJoin(Paint.Join.ROUND);
                bp.setColor(s.borderColor);
                bp.setAlpha(Math.round(((s.borderColor >>> 24) & 0xFF) * (s.borderOpacity / 100f)));
                canvas.drawPath(shape, bp);
            }
        }
    }

    // ------------------------------------------------------------------
    // ZonedGrid ZoneHighlight
    // ------------------------------------------------------------------

    private void drawZoneHighlights(Canvas canvas, VmodModule.MapDef md, float pxScale, float boardLeft, float boardTop, VmodModule.BoardDef bd) {
        if (module == null || md == null || bd == null || bd.zoneHighlights.isEmpty()) return;
        float dens = getResources().getDisplayMetrics().density;
        float[] bsz = boardSize(bd);
        boolean rotated = isBoardReversed(bd) && bsz[0] > 0f && bsz[1] > 0f;
        if (rotated) {
            canvas.save();
            canvas.rotate(180f, boardLeft + bsz[0] / 2f, boardTop + bsz[1] / 2f);
        }
        for (VmodModule.ZoneInfo zi : bd.zoneInfos) {
            if (zi == null || !zi.useHighlight || zi.path == null || zi.path.length < 6) continue;
            String prop = zi.highlightProperty == null ? "" : zi.highlightProperty;
            String hname = "";
            if (!prop.isEmpty()) {
                if (zi.properties.containsKey(prop)) hname = zi.properties.get(prop);
                else if (globalProps.containsKey(prop)) hname = globalProps.get(prop);
            }
            if (hname == null) hname = "";
            VmodModule.ZoneHighlightDef h = bd.zoneHighlights.get(hname);
            if (h == null || h.opacity <= 0) continue;
            if (h.hasColor == false && !"Tiled Image".equals(h.style)) continue;
            Path path = new Path();
            int n = zi.path.length / 2;
            path.moveTo(boardLeft + zi.path[0], boardTop + zi.path[1]);
            for (int i = 1; i < n; i++) {
                path.lineTo(boardLeft + zi.path[i * 2], boardTop + zi.path[i * 2 + 1]);
            }
            path.close();
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            boolean plain = h.style == null || h.style.isEmpty() || "Plain".equals(h.style);
            if (plain) {
                p.setStyle("Zone Border".equals(h.coverage) ? Paint.Style.STROKE : Paint.Style.FILL);
                p.setColor(h.color);
                p.setAlpha(Math.round(((h.color >>> 24) & 0xFF) * (h.opacity / 100f)));
                if ("Zone Border".equals(h.coverage)) {
                    p.setStrokeWidth(Math.max(1f, h.width) / Math.max(0.05f, pxScale));
                    p.setStrokeCap(Paint.Cap.ROUND);
                    p.setStrokeJoin(Paint.Join.ROUND);
                }
            } else {
                Bitmap tile;
                if ("Tiled Image".equals(h.style)) {
                    tile = module.images.get(h.image);
                } else {
                    tile = Bitmap.createBitmap(6, 6, Bitmap.Config.ARGB_8888);
                    Canvas tc = new Canvas(tile);
                    Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
                    tp.setColor((h.color & 0x00FFFFFF) | 0xFF000000);
                    tp.setStrokeWidth(1f);
                    tp.setStyle(Paint.Style.STROKE);
                    tc.drawLine(0, 5, 5, 0, tp);
                    if ("Crosshatched".equals(h.style)) tc.drawLine(1, 0, 5, 4, tp);
                }
                if (tile != null) {
                    p.setShader(new BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
                } else {
                    p.setColor(h.color);
                }
                p.setStyle("Zone Border".equals(h.coverage) ? Paint.Style.STROKE : Paint.Style.FILL);
                p.setAlpha(Math.round(((h.color >>> 24) & 0xFF) * (h.opacity / 100f)));
                if ("Zone Border".equals(h.coverage)) {
                    p.setStrokeWidth(Math.max(1f, h.width) / Math.max(0.05f, pxScale));
                }
            }
            canvas.drawPath(path, p);
        }
        if (rotated) canvas.restore();
    }

    // ------------------------------------------------------------------
    // SelectionHighlighters (additional highlighters on selected piece)
    // ------------------------------------------------------------------

    private void drawSelectionHighlighters(Canvas canvas, GPiece p, VmodModule.MapDef md, float scaleDenom) {
        if (p == null || md == null || md.selectionHighlighters.isEmpty()) return;
        for (VmodModule.SelectionHighlighterDef h : md.selectionHighlighters) {
            if (h == null) continue;
            String expr = h.match == null ? "" : formatWithGlobals(h.match).trim();
            if (!expr.isEmpty() && !matchesFilter(p, expr)) continue;
            if (h.useImage) {
                Bitmap bmp = module.images.get(h.image);
                if (bmp != null) {
                    float bw = bmp.getWidth();
                    float bh = bmp.getHeight();
                    float cx = p.x + h.xoffset;
                    float cy = p.y + h.yoffset;
                    canvas.drawBitmap(bmp, null, new RectF(cx - bw / 2f, cy - bh / 2f, cx + bw / 2f, cy + bh / 2f), piecePaint);
                }
            } else if (h.thickness > 0) {
                RectF r = p.bounds();
                float m = Math.max(1f, h.thickness) / Math.max(0.05f, scaleDenom);
                r.inset(-m, -m);
                Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
                hp.setStyle(Paint.Style.STROKE);
                hp.setStrokeWidth(Math.max(1f, h.thickness) / Math.max(0.05f, scaleDenom));
                hp.setColor(h.color);
                float rr = outlineCorner(r, 6f / Math.max(0.05f, scaleDenom));
                canvas.drawRoundRect(r, rr, rr, hp);
            }
        }
    }

    private void drawWindowFlares(Canvas canvas, MapWindow mw) {
        if (mw == null || mw.md == null || mw.md.name == null || flareAnims.isEmpty()) return;
        long now = android.os.SystemClock.uptimeMillis();
        float sc = Math.max(0.02f, mw.fitScale);
        for (FlareAnim fa : flareAnims) {
            if (fa == null || fa.def == null || !mw.md.name.equals(fa.mapName)) continue;
            double pps = Math.max(0.2, fa.def.pulsesPerSec);
            long duration = (long) (Math.max(1, fa.def.pulses) * 1000.0 / pps);
            if (!fa.def.noAnimation) duration = Math.max(800L, duration);
            long elapsed = now - fa.start;
            if (elapsed > duration) continue;
            float baseR = fa.def.circleScale ? Math.max(8f, fa.def.circleSize) : Math.max(8f, fa.def.circleSize / sc);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(fa.def.color);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.5f / sc);
            if (fa.def.noAnimation) {
                p.setAlpha(200);
                canvas.drawCircle(fa.x, fa.y, baseR, p);
            } else {
                double cycle = (elapsed / 1000.0) * pps;
                float phase = (float) (cycle - Math.floor(cycle));
                float r = baseR * (fa.def.circleScale ? 1f : 1f) * phase;
                p.setAlpha((int) (220 * (1f - phase)));
                canvas.drawCircle(fa.x, fa.y, Math.max(2f / sc, r), p);
            }
        }
    }

    private void drawGridNumbering(Canvas canvas, VmodModule.MapDef md, float pxScale,
                                   float visLeft, float visTop, float visRight, float visBottom) {
        if (module == null || md == null || pxScale <= 0f) return;
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTypeface(Typeface.DEFAULT);
        float[][] lay = layoutBoards(md, null);
        for (int bi = 0; bi < md.boards.size() && bi < lay.length; bi++) {
            VmodModule.BoardDef bd = md.boards.get(bi);
            float bx = lay[bi][0], by = lay[bi][1];
            float bw = lay[bi][2], bh = lay[bi][3];
            if (bw <= 0 || bh <= 0) continue;
            if (bx > visRight || bx + bw < visLeft || by > visBottom || by + bh < visTop) continue;
            boolean rotated = isBoardReversed(bd);
            if (rotated) {
                canvas.save();
                canvas.rotate(180f, bx + bw / 2f, by + bh / 2f);
            }
            List<GridArea> grids = new ArrayList<GridArea>(bd.zones);
            if (bd.backgroundGrid != null) grids.add(bd.backgroundGrid);
            for (GridArea g : grids) {
                if (g == null || !g.hasNumbering || !g.numVisible) continue;
                // Desktop RegularGridNumbering.forceDraw uses size = round(scale * fontSize)
                // in screen pixels and skips the grid when the size drops below 5 px.
                int fontSizePx = (int) (g.numFontSize * pxScale + 0.5f);
                if (fontSizePx < 5) continue;
                tp.setColor(g.numColor);
                tp.setTextSize(Math.max(1f, fontSizePx / pxScale));
                Paint.FontMetrics fm = tp.getFontMetrics();
                float baseOff = -(fm.ascent + fm.descent) / 2f;
                float localVisLeft = visLeft - bx, localVisRight = visRight - bx;
                float localVisTop = visTop - by, localVisBottom = visBottom - by;
                if (g.gridType == GridArea.TYPE_SQUARE) {
                    double dx = g.dx > 0 ? g.dx : 48.0;
                    double dy = g.dy > 0 ? g.dy : 48.0;
                    int c0 = (int) Math.floor((localVisLeft - g.ox) / dx) - 1;
                    int c1 = (int) Math.ceil((localVisRight - g.ox) / dx) + 1;
                    int r0 = (int) Math.floor((localVisTop - g.oy) / dy) - 1;
                    int r1 = (int) Math.ceil((localVisBottom - g.oy) / dy) + 1;
                    c0 = Math.max(0, c0);
                    r0 = Math.max(0, r0);
                    c1 = Math.min((int) Math.ceil(bw / dx) + 1, c1);
                    r1 = Math.min((int) Math.ceil(bh / dy) + 1, r1);
                    if ((long) (c1 - c0 + 1) * (r1 - r0 + 1) > 12000) continue;
                    for (int c = c0; c <= c1; c++) {
                        for (int r = r0; r <= r1; r++) {
                            float lx = (float) (g.ox + c * dx);
                            float ly = (float) (g.oy + r * dy);
                            if (lx < 0 || lx > bw || ly < 0 || ly > bh) continue;
                            if (g.polygon != null && !g.containsPoint(lx, ly)) continue;
                            String label = GridSnap.gridLocationName(g, lx, ly, bw, bh);
                            if (label == null || label.isEmpty()) continue;
                            canvas.drawText(label, bx + lx, by + ly + baseOff, tp);
                        }
                    }
                } else if (g.gridType == GridArea.TYPE_HEX) {
                    double dx = g.dx > 0 ? g.dx : 100.0;
                    double dy = g.dy > 0 ? g.dy : 100.0;
                    int c0 = (int) Math.floor((localVisLeft - g.ox) / dx) - 1;
                    int c1 = (int) Math.ceil((localVisRight - g.ox) / dx) + 1;
                    c0 = Math.max(0, c0);
                    c1 = Math.min((int) Math.ceil(bw / dx) + 1, c1);
                    if ((long) (c1 - c0 + 1) > 12000) continue;
                    for (int c = c0; c <= c1; c++) {
                        double baseY = g.oy + ((c % 2 != 0) ? dy / 2.0 : 0.0);
                        int r0 = (int) Math.floor((localVisTop - baseY) / dy) - 1;
                        int r1 = (int) Math.ceil((localVisBottom - baseY) / dy) + 1;
                        r0 = Math.max(0, r0);
                        r1 = Math.min((int) Math.ceil(bh / dy) + 1, r1);
                        if ((long) (r1 - r0 + 1) * (c1 - c0 + 1) > 12000) continue;
                        for (int r = r0; r <= r1; r++) {
                            float lx = (float) (g.ox + c * dx);
                            float ly = (float) (baseY + r * dy);
                            if (lx < 0 || lx > bw || ly < 0 || ly > bh) continue;
                            if (g.polygon != null && !g.containsPoint(lx, ly)) continue;
                            String label = GridSnap.gridLocationName(g, lx, ly, bw, bh);
                            if (label == null || label.isEmpty()) continue;
                            canvas.drawText(label, bx + lx, by + ly + baseOff, tp);
                        }
                    }
                }
            }
            if (rotated) canvas.restore();
        }
    }

    private void drawPieceHighlight(Canvas canvas, GPiece p, int color, float thickness, float scaleDenom) {
        if (p == null) return;
        RectF r = p.bounds();
        float m = 2f / Math.max(0.02f, scaleDenom);
        r.inset(-m, -m);
        Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
        hp.setStyle(Paint.Style.STROKE);
        hp.setStrokeWidth(Math.max(1f, thickness) / Math.max(0.02f, scaleDenom));
        hp.setColor(color);
        float rr = outlineCorner(r, 6f / Math.max(0.02f, scaleDenom));
        canvas.drawRoundRect(r, rr, rr, hp);
    }

    /** Keep highlight outlines rectangular on tiny zoomed-out counters instead of turning into circles. */
    private static float outlineCorner(RectF r, float desiredWorld) {
        if (r == null) return 0f;
        float dim = Math.max(0f, Math.min(r.width(), r.height()));
        return Math.min(Math.max(0f, desiredWorld), dim * 0.12f);
    }

    private void drawCounterDetail(Canvas canvas) {
        if (module == null || selected == null) return;
        // Counter detail viewer conflicts with an expanded stack (covers the
        // fanned pieces and the 收起 control); suppress it while expanded.
        if (expandedStack != null) return;
        VmodModule.MapDef md = ownerMapFor(selected);
        if (md == null || md.counterDetailViewers.isEmpty()) return;
        List<GPiece> list = mapPieces.get(md.name);
        if (list == null || !list.contains(selected)) return;
        VmodModule.CounterDetailDef d = md.counterDetailViewers.get(0);
        if (d == null || (!d.showGraph && !d.showText)) return;
        List<GPiece> pieces = collectCounterDetailPieces(md, list, selected, d);
        int minPieces = d.showTextSingle || d.showGraphSingle ? 1 : Math.max(1, d.minDisplayPieces);
        if (pieces.isEmpty() || pieces.size() < minPieces) return;
        float dens = getResources().getDisplayMetrics().density;
        float gz = (float) Math.max(0.2, Math.min(3.0, d.graphicsZoom * (d.zoomLevel > 0 ? d.zoomLevel : 1.0)));
        float maxW = Math.max(120f * dens, getWidth() * 0.86f);
        float pad = (8f + Math.max(0, d.extraTextPadding)) * dens;
        float textSize = Math.max(8f * dens, d.fontSize * dens * 0.9f);

        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(d.fgColor);
        tp.setTextSize(textSize);
        Paint.FontMetrics fm = tp.getFontMetrics();
        String summary = "";
        if (d.showText && d.summaryReportFormat != null && !d.summaryReportFormat.trim().isEmpty()) {
            summary = formatCounterDetailText(d.summaryReportFormat, pieces.get(0), md, selected.x, selected.y);
            if (d.enableHTML) summary = plainHtml(summary);
        }
        float summaryW = summary.isEmpty() ? 0f : Math.min(tp.measureText(summary), maxW - pad * 2f);
        boolean showTerrain = "always".equalsIgnoreCase(d.showTerrainBeneath)
            || ("ifOne".equalsIgnoreCase(d.showTerrainBeneath) && pieces.size() <= 1);
        float terrainW = 0f, terrainH = 0f;
        String terrainText = "";
        if (showTerrain) {
            terrainW = Math.max(16f, Math.min(maxW - pad * 2f,
                (float) Math.round(d.showTerrainWidth * dens * d.showTerrainZoom)));
            terrainH = Math.max(16f, (float) Math.round(d.showTerrainHeight * dens * d.showTerrainZoom));
            terrainText = formatTerrainBeneathText(d, md, selected.x, selected.y);
            if (d.enableHTML) terrainText = plainHtml(terrainText);
            if (!terrainText.isEmpty()) tp.setTextSize(Math.max(7f * dens, textSize * 0.82f));
        }
        float terrainTextW = terrainText.isEmpty() ? 0f : Math.min(tp.measureText(terrainText), maxW - pad * 2f);
        float terrainTextH = terrainText.isEmpty() ? 0f : (tp.getFontMetrics().descent - tp.getFontMetrics().ascent) + 3f * dens;
        tp.setTextSize(textSize);
        float rowH = 0f;
        List<Float> pieceWidths = new ArrayList<>();
        List<Float> pieceHeights = new ArrayList<>();
        for (GPiece p : pieces) {
            RectF b = p.bounds();
            float w = Math.max(10f, b.width() * gz);
            float h = Math.max(10f, b.height() * gz);
            pieceWidths.add(w);
            pieceHeights.add(h);
            rowH = Math.max(rowH, h);
        }
        float totalW = 0f;
        for (int i = 0; i < pieceWidths.size(); i++) {
            totalW += pieceWidths.get(i) + (i > 0 ? Math.max(0f, d.borderWidth) * dens : 0f);
        }
        float maxPiecesW = maxW - pad * 2f;
        if (totalW > maxPiecesW && totalW > 0f) {
            float shrink = maxPiecesW / totalW;
            gz *= shrink;
            totalW = 0f;
            rowH = 0f;
            for (int i = 0; i < pieces.size(); i++) {
                RectF b = pieces.get(i).bounds();
                float w = Math.max(6f, b.width() * gz);
                float h = Math.max(6f, b.height() * gz);
                pieceWidths.set(i, w);
                pieceHeights.set(i, h);
                totalW += w + (i > 0 ? Math.max(0f, d.borderWidth) * dens : 0f);
                rowH = Math.max(rowH, h);
            }
        }
        float innerW = Math.max(summaryW, totalW);
        if (d.stretchWidthSummary) innerW = Math.max(innerW, summaryW);
        if (d.stretchWidthPieces) innerW = Math.max(innerW, Math.min(maxW - pad * 2f, maxPiecesW));
        innerW = Math.max(innerW, terrainW);
        innerW = Math.max(innerW, terrainTextW);
        float panelW = Math.min(maxW, Math.max(90f * dens, innerW + pad * 2f));
        float summaryH = summary.isEmpty() ? 0f : (fm.descent - fm.ascent) + 4f * dens;
        float terrainBlock = showTerrain ? (terrainH + (terrainTextH > 0f ? terrainTextH + 2f * dens : 0f)
            + 4f * dens) : 0f;
        float labelH = (d.showGraph && d.showText && d.counterReportFormat != null
            && !d.counterReportFormat.trim().isEmpty()
            && (!d.onlyShowFirstSummary || pieces.size() > 0)) ? textSize * 1.25f : 0f;
        float panelH = pad * 2f + terrainBlock + summaryH + (d.showGraph ? rowH + labelH : 0f);
        float sx;
        float sy;
        if (md == map) {
            sx = selected.x * scale + tx;
            sy = selected.y * scale + ty;
        } else {
            MapWindow mw = findMapWindow(md);
            if (mw != null) {
                computeMapWindowLayout(mw);
                sx = mw.fitTx + selected.x * mw.fitScale;
                sy = mw.fitTy + selected.y * mw.fitScale;
            } else {
                sx = getWidth() / 2f;
                sy = getHeight() / 3f;
            }
        }
        float left = sx - panelW / 2f;
        left = Math.max(4f * dens, Math.min(getWidth() - panelW - 4f * dens, left));
        float top = sy - panelH - (28f * dens + Math.max(0, d.verticalOffset) * dens);
        if (top < 4f * dens) top = sy + 28f * dens;
        top = Math.max(4f * dens, Math.min(getHeight() - panelH - 4f * dens, top));
        RectF panel = new RectF(left, top, left + panelW, top + panelH);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(d.bgColorSet ? d.bgColor : 0xE8F7F9FC);
        canvas.drawRoundRect(panel, 6f * dens, 6f * dens, bg);
        if (d.borderThickness > 0) {
            Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG);
            bp.setStyle(Paint.Style.STROKE);
            bp.setStrokeWidth(Math.max(1f, d.borderThickness * dens * 0.5f));
            bp.setColor(d.borderColor);
            canvas.drawRoundRect(panel, 6f * dens, 6f * dens, bp);
            if (d.borderInnerThickness > 0) {
                RectF inner = new RectF(panel);
                float ins = Math.max(1f, d.borderInnerThickness * dens * 0.5f) + bp.getStrokeWidth();
                inner.inset(ins, ins);
                Paint bp2 = new Paint(bp);
                bp2.setStrokeWidth(Math.max(1f, d.borderInnerThickness * dens * 0.5f));
                canvas.drawRoundRect(inner, 5f * dens, 5f * dens, bp2);
            }
        }
        canvas.save();
        canvas.clipRect(panel);
        float cy = top + pad;
        if (showTerrain) {
            float tLeft = left + pad + Math.max(0f, (innerW - terrainW) / 2f);
            RectF tdst = new RectF(tLeft, cy, tLeft + terrainW, cy + terrainH);
            drawTerrainBeneath(canvas, md, selected.x, selected.y, tdst, d.showTerrainSnappy);
            cy += terrainH;
            if (!terrainText.isEmpty()) {
                Paint ttp = new Paint(tp);
                ttp.setTextSize(Math.max(7f * dens, textSize * 0.82f));
                Paint.FontMetrics tfm = ttp.getFontMetrics();
                cy += 2f * dens;
                float txOff = d.centerText || d.centerAll
                    ? left + (panelW - ttp.measureText(terrainText)) / 2f
                    : left + pad;
                canvas.drawText(terrainText, txOff, cy - tfm.ascent, ttp);
                cy += terrainTextH;
            }
            cy += 4f * dens;
        }
        if (!summary.isEmpty()) {
            float txOff = d.centerText || d.centerAll
                ? left + (panelW - tp.measureText(summary)) / 2f
                : left + pad;
            canvas.drawText(summary, txOff, cy - fm.ascent, tp);
            cy += summaryH;
        }
        if (d.showGraph) {
            float cursor = left + pad + Math.max(0f, (innerW - totalW) / 2f);
            for (int i = 0; i < pieces.size(); i++) {
                GPiece p = pieces.get(i);
                RectF b = p.bounds();
                float w = pieceWidths.get(i);
                float h = pieceHeights.get(i);
                float dstTop = cy + (d.centerPiecesVertically ? Math.max(0f, (rowH - h) / 2f) : 0f);
                canvas.save();
                canvas.translate(cursor, dstTop);
                canvas.scale(gz, gz);
                canvas.translate(-b.left, -b.top);
                boolean oldSkip = p.skipRotation;
                boolean oldSuppress = p.suppressTrail;
                if (d.unrotatePieces) p.skipRotation = true;
                p.suppressTrail = true;
                try {
                    p.draw(canvas, piecePaint);
                } finally {
                    p.skipRotation = oldSkip;
                    p.suppressTrail = oldSuppress;
                }
                canvas.restore();
                if (d.showText && d.counterReportFormat != null && !d.counterReportFormat.trim().isEmpty()
                    && (!d.onlyShowFirstSummary || i == 0)) {
                    String ct = formatCounterDetailText(d.counterReportFormat, p, md, p.x, p.y);
                    if (d.enableHTML) ct = plainHtml(ct);
                    if (!ct.isEmpty()) {
                        Paint cp = new Paint(tp);
                        cp.setTextSize(Math.max(7f * dens, textSize * 0.8f));
                        cp.setTextAlign(Paint.Align.CENTER);
                        canvas.drawText(ct, cursor + w / 2f, cy + rowH + cp.getFontMetrics().descent
                            + 2f * dens, cp);
                    }
                }
                cursor += w + Math.max(0f, d.borderWidth) * dens;
            }
        }
        canvas.restore();
    }

    private static String plainHtml(String s) {
        if (s == null || s.indexOf('<') < 0) return s == null ? "" : s;
        try {
            return android.text.Html.fromHtml(s, android.text.Html.FROM_HTML_MODE_LEGACY).toString();
        } catch (Throwable t) {
            return s;
        }
    }

    private String formatTerrainBeneathText(VmodModule.CounterDetailDef d, VmodModule.MapDef md,
                                             float wx, float wy) {
        String fmt = d.showTerrainText == null || d.showTerrainText.isEmpty()
            ? "$LocationName$" : d.showTerrainText;
        float px = wx, py = wy;
        if (d.showTerrainSnappy) {
            float[] sn = snapWorld(wx, wy);
            px = sn[0]; py = sn[1];
        }
        String loc = counterDetailLocation(md, px, py);
        String mapName = md == null || md.name == null ? "" : md.name;
        String boardName = "";
        String zoneName = "";
        if (md != null && module != null) {
            float[][] lay = layoutBoards(md, null);
            for (int bi = 0; bi < md.boards.size() && bi < lay.length; bi++) {
                VmodModule.BoardDef bd = md.boards.get(bi);
                float bx = lay[bi][0], by = lay[bi][1];
                float bw = lay[bi][2], bh = lay[bi][3];
                if (bw <= 0f || bh <= 0f) continue;
                if (px >= bx && px <= bx + bw && py >= by && py <= by + bh) {
                    boardName = bd.name == null ? "" : bd.name;
                    float[] gl = boardWorldToGrid(bd, bx, by, bw, bh, px, py);
                    for (VmodModule.ZoneInfo zi : bd.zoneInfos) {
                        if (zi != null && zi.path != null && GridSnap.pointInPolygon(zi.path, gl[0], gl[1])) {
                            zoneName = zi.name == null ? "" : zi.name;
                            break;
                        }
                    }
                    break;
                }
            }
        }
        String s = fmt.replace("$LocationName$", loc).replace("$locationName$", loc)
            .replace("$CurrentMap$", mapName).replace("$MapName$", mapName)
            .replace("$CurrentBoard$", boardName).replace("$CurrentZone$", zoneName)
            .replace("$playerName$", localPlayerName == null ? "" : localPlayerName)
            .replace("$PlayerName$", localPlayerName == null ? "" : localPlayerName);
        return formatWithGlobals(s);
    }

    private void drawTerrainBeneath(Canvas canvas, VmodModule.MapDef md, float wx, float wy, RectF dst,
                                    boolean snappy) {
        if (module == null || md == null || dst.width() <= 1f || dst.height() <= 1f) return;
        float px = wx, py = wy;
        if (snappy) {
            float[] sn = snapWorld(wx, wy);
            px = sn[0]; py = sn[1];
        }
        float[][] lay = layoutBoards(md, null);
        for (int bi = 0; bi < md.boards.size() && bi < lay.length; bi++) {
            VmodModule.BoardDef bd = md.boards.get(bi);
            float bx = lay[bi][0], by = lay[bi][1];
            float bw = lay[bi][2], bh = lay[bi][3];
            if (bw <= 0f || bh <= 0f) continue;
            if (px >= bx - 1f && px <= bx + bw + 1f && py >= by - 1f && py <= by + bh + 1f) {
                // Terrain preview is small; never decode a full multi-megapixel board bitmap here.
                Bitmap bmp = module.images.getScaled(bd.image, 1024, 1024);
                if (bmp == null) return;
                float scaleX = bmp.getWidth() / bw;
                float scaleY = bmp.getHeight() / bh;
                float srcW = dst.width() * scaleX;
                float srcH = dst.height() * scaleY;
                float cx = (px - bx) * scaleX;
                float cy = (py - by) * scaleY;
                float srcL = Math.max(0f, Math.min(bmp.getWidth() - srcW, cx - srcW / 2f));
                float srcT = Math.max(0f, Math.min(bmp.getHeight() - srcH, cy - srcH / 2f));
                RectF src = new RectF(srcL, srcT, srcL + srcW, srcT + srcH);
                android.graphics.Rect srcR = new android.graphics.Rect();
                src.round(srcR);
                android.graphics.Rect dstR = new android.graphics.Rect();
                dst.round(dstR);
                canvas.drawBitmap(bmp, srcR, dstR, boardPaint);
                Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG);
                bp.setStyle(Paint.Style.STROKE);
                bp.setStrokeWidth(1f);
                bp.setColor(0xFF333333);
                canvas.drawRect(dst, bp);
                return;
            }
        }
    }

    private void drawMapWindows(Canvas canvas) {
        if (module == null || mapWindows.isEmpty()) return;
        float dens = getResources().getDisplayMetrics().density;
        for (MapWindow mw : mapWindows) {
            if (mw == null || mw.md == null) continue;
            if (mw.md.privateMap && !mw.md.isPrivateVisible(localPlayerSide)) continue;
            computeMapWindowLayout(mw);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(0x44000000);
            RectF shadow = new RectF(mw.rect);
            shadow.offset(3f * dens, 3f * dens);
            canvas.drawRect(shadow, p);
            p.setColor(0xFFFFFFFF);
            canvas.drawRect(mw.rect, p);

            canvas.save();
            canvas.clipRect(mw.contentRect);
            canvas.drawColor(mw.md.backgroundColor);
            for (int bi = 0; bi < mw.md.boards.size(); bi++) {
                VmodModule.BoardDef bd = mw.md.boards.get(bi);
                float[] bsz = boardSize(bd);
                float bw = bsz[0], bh = bsz[1];
                if (bw <= 0 || bh <= 0) continue;
                float left = bi < mw.boardLefts.size() ? mw.boardLefts.get(bi) : 0f;
                float top = bi < mw.boardTops.size() ? mw.boardTops.get(bi) : 0f;
                RectF dest = new RectF(
                    mw.fitTx + left * mw.fitScale,
                    mw.fitTy + top * mw.fitScale,
                    mw.fitTx + (left + bw) * mw.fitScale,
                    mw.fitTy + (top + bh) * mw.fitScale);
                Bitmap bmp = module.images.getScaled(bd.image,
                    Math.max(1, (int) Math.ceil(dest.width())),
                    Math.max(1, (int) Math.ceil(dest.height())));
                drawBoardBitmap(canvas, bmp, dest, bd);
            }
            List<GPiece> list = mapPieces.get(mw.md.name);
            if (list == null) list = new ArrayList<GPiece>();
            canvas.save();
            canvas.translate(mw.fitTx, mw.fitTy);
            canvas.scale(mw.fitScale, mw.fitScale);
            if (module != null) drawSetupBoardLines(canvas, mw.md, mw.fitScale);
            {
                // Zone highlights for floating map.
                for (int bi = 0; bi < mw.md.boards.size(); bi++) {
                    VmodModule.BoardDef bd = mw.md.boards.get(bi);
                    float bl = bi < mw.boardLefts.size() ? mw.boardLefts.get(bi) : 0f;
                    float bt = bi < mw.boardTops.size() ? mw.boardTops.get(bi) : 0f;
                    drawZoneHighlights(canvas, mw.md, mw.fitScale, bl, bt, bd);
                }
            }
            drawMapShaders(canvas, mw.md, mw.fitScale, list, false);
            drawGridNumbering(canvas, mw.md, mw.fitScale,
                0f, 0f, mw.worldW, mw.worldH);
        if (piecesVisible) {
        int losAlpha = losPieceOpacityAlpha(mw.md);
        piecePaint.setAlpha(losAlpha);
        List<GPiece> windowList = mapPieces.get(mw.md.name);
        if (windowList == null) windowList = new ArrayList<GPiece>();
        if (module != null && module.ocs.present) {
            boolean isMain = module.ocs.mainMapName != null && module.ocs.mainMapName.equals(mw.md.name);
            module.ocs.applyVisibility(mw.md, windowList, isMain);
        }
        for (GPiece gp : orderedPiecesForMap(mw.md, windowList)) {
                if (gp == null) continue;
                float[] hv = mw.handVisual.get(gp);
                if (hv != null && (Math.abs(hv[0] - gp.x) > 0.001f || Math.abs(hv[1] - gp.y) > 0.001f)) {
                    canvas.save();
                    canvas.translate(hv[0] - gp.x, hv[1] - gp.y);
                    gp.draw(canvas, piecePaint);
                    canvas.restore();
                } else {
                    gp.draw(canvas, piecePaint);
                }
                if (mw.md.highlightLastMoved && lastMovedPieces.contains(gp) && gp != selected) {
                    float[] hv2 = mw.handVisual.get(gp);
                    if (hv2 != null) {
                        canvas.save();
                        canvas.translate(hv2[0] - gp.x, hv2[1] - gp.y);
                        drawPieceHighlight(canvas, gp, mw.md.highlightLastMovedColor,
                            mw.md.highlightLastMovedThickness, 1f);
                        canvas.restore();
                    } else {
                        drawPieceHighlight(canvas, gp, mw.md.highlightLastMovedColor,
                            mw.md.highlightLastMovedThickness, 1f);
                    }
                }
            }
        piecePaint.setAlpha(255);
        }
            drawDeckCoversFor(canvas, mw.md.name);
            drawMapShaders(canvas, mw.md, mw.fitScale, list, true);
            drawWindowFlares(canvas, mw);
            if (selected != null && list.contains(selected)) {
                RectF r = selected.bounds();
                float[] hv = mw.handVisual.get(selected);
                float txOff = hv != null ? hv[0] - selected.x : 0f;
                float tyOff = hv != null ? hv[1] - selected.y : 0f;
                if (hv != null) {
                    r.offset(hv[0] - selected.x, hv[1] - selected.y);
                }
                float m = Math.max(1f, mw.md.selectionThickness) / Math.max(0.05f, mw.fitScale);
                r.inset(-m, -m);
                Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
                sp.setStyle(Paint.Style.STROKE);
                sp.setStrokeWidth(Math.max(1f, mw.md.selectionThickness + 0.5f) / Math.max(0.05f, mw.fitScale));
                sp.setColor(mw.md.selectionColor);
                float rr = outlineCorner(r, 8f / Math.max(0.05f, mw.fitScale));
                canvas.drawRoundRect(r, rr, rr, sp);
                if (hv != null) {
                    canvas.save();
                    canvas.translate(txOff, tyOff);
                }
                drawSelectionHighlighters(canvas, selected, mw.md, mw.fitScale);
                if (hv != null) canvas.restore();
            }
            canvas.restore();
            canvas.restore();

            Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
            border.setStyle(Paint.Style.STROKE);
            border.setStrokeWidth(1.2f * dens);
            border.setColor(0xFF4F5B66);
            canvas.drawRect(mw.rect, border);

            RectF tb = new RectF(mw.rect.left, mw.rect.top, mw.rect.right, mw.rect.top + mw.titleH);
            Paint tbg = new Paint();
            tbg.setColor(0xFFE1E8F0);
            canvas.drawRect(tb, tbg);
            Paint sep = new Paint();
            sep.setColor(0xFF9AA7B4);
            canvas.drawLine(tb.left, tb.bottom, tb.right, tb.bottom, sep);

            String title = mw.md.buttonName == null || mw.md.buttonName.isEmpty()
                ? mw.md.displayName() : mw.md.buttonName;
            Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
            tp.setColor(0xFF1F2328);
            tp.setTextSize(12f * dens);
            tp.setTypeface(Typeface.DEFAULT_BOLD);
            Paint.FontMetrics fm = tp.getFontMetrics();
            float baseline = tb.top + (tb.height() - (fm.ascent + fm.descent)) / 2f;
            canvas.drawText(title == null ? "" : title, tb.left + 10f * dens, baseline, tp);

            if (!mw.toolsRect.isEmpty()) {
                Paint toolsBg = new Paint(Paint.ANTI_ALIAS_FLAG);
                toolsBg.setColor(0xFFD2DAE2);
                canvas.drawRoundRect(mw.toolsRect, 4f * dens, 4f * dens, toolsBg);
                Paint ttp = new Paint(Paint.ANTI_ALIAS_FLAG);
                ttp.setColor(0xFF1F2328);
                ttp.setTextAlign(Paint.Align.CENTER);
                ttp.setTextSize(11f * dens);
                Paint.FontMetrics tfm = ttp.getFontMetrics();
                canvas.drawText("工具", mw.toolsRect.centerX(),
                    mw.toolsRect.centerY() - (tfm.ascent + tfm.descent) / 2f, ttp);
            }
            Paint cb = new Paint(Paint.ANTI_ALIAS_FLAG);
            cb.setColor(0xFFD2DAE2);
            canvas.drawRoundRect(mw.closeRect, 4f * dens, 4f * dens, cb);
            Paint xp = new Paint(Paint.ANTI_ALIAS_FLAG);
            xp.setColor(0xFF1F2328);
            xp.setTextAlign(Paint.Align.CENTER);
            xp.setTextSize(16f * dens);
            Paint.FontMetrics xfm = xp.getFontMetrics();
            canvas.drawText("×", mw.closeRect.centerX(),
                mw.closeRect.centerY() - (xfm.ascent + xfm.descent) / 2f, xp);
        }
    }

    private GPiece findWindowPiece(MapWindow mw, float wx, float wy) {
        if (mw == null) return null;
        List<GPiece> list = mapPieces.get(mw.md.name);
        if (list == null) return null;
        if (mw.md.playerHand) {
            for (int i = list.size() - 1; i >= 0; i--) {
                GPiece p = list.get(i);
                if (p == null || p.invisibleToMe() || !pieceLayerVisible(mw.md, p)) continue;
                RectF b = p.bounds();
                float[] hv = mw.handVisual.get(p);
                if (hv != null) b.offset(hv[0] - p.x, hv[1] - p.y);
                if (b.contains(wx, wy)) return p;
            }
            return null;
        }
        for (int i = list.size() - 1; i >= 0; i--) {
            GPiece p = list.get(i);
            if (p != null && !p.invisibleToMe() && pieceLayerVisible(mw.md, p) && p.contains(wx, wy)) return p;
        }
        return null;
    }

    private boolean handleMapWindowTouch(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            activeWindowTouch = null;
            windowTouchMode = 0;
            windowDragPiece = null;
            windowTouchDeck = null;
            windowPieceDragging = false;
            if (module == null || mapWindows.isEmpty()) return false;
            float x = event.getX();
            float y = event.getY();
            for (int i = mapWindows.size() - 1; i >= 0; i--) {
                MapWindow mw = mapWindows.get(i);
                if (mw == null || mw.md == null) continue;
                if (mw.md.privateMap && !mw.md.isPrivateVisible(localPlayerSide)) continue;
                computeMapWindowLayout(mw);
                if (mw.rect.contains(x, y)) {
                    activateMapWindowTouch(mw, x, y);
                    return true;
                }
            }
            return false;
        }
        if (activeWindowTouch == null) return false;
        MapWindow mw = activeWindowTouch;
        float x = event.getX();
        float y = event.getY();
        if (action == MotionEvent.ACTION_MOVE) {
            if (windowTouchMode == 1) {
                mw.rect.offsetTo(x - windowGrabX, y - windowGrabY);
                computeMapWindowLayout(mw);
                invalidate();
            } else if (windowTouchMode == 2 && windowDragPiece != null) {
                if (!windowPieceDragging && windowPieceCanDrag
                    && Math.hypot(x - windowDownX, y - windowDownY) > touchSlop) {
                    windowDragBefore = snapshotState();
                    if (mw.md.playerHand) {
                        // Detach the picked hand card at its visual (expanded) position.
                        windowDragPiece.x = windowPieceStartX;
                        windowDragPiece.y = windowPieceStartY;
                    }
                    windowPieceDragging = true;
                }
                if (windowPieceDragging && mw.contentRect.contains(x, y)) {
                    float wx = (x - mw.fitTx) / Math.max(0.0001f, mw.fitScale);
                    float wy = (y - mw.fitTy) / Math.max(0.0001f, mw.fitScale);
                    windowDragPiece.x = wx - windowPieceOffX;
                    windowDragPiece.y = wy - windowPieceOffY;
                    invalidate();
                }
            }
            return true;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            if (action == MotionEvent.ACTION_UP && windowTouchMode == 6) {
                if (windowTouchDeck != null && mw.contentRect.contains(x, y)) {
                    selectDeck(windowTouchDeck);
                }
            } else if (action == MotionEvent.ACTION_UP && windowTouchMode == 3) {
                if (mw.closeRect.contains(x, y)) closeMapWindow(mw);
            } else if (action == MotionEvent.ACTION_UP && windowTouchMode == 4) {
                if (!mw.toolsRect.isEmpty() && mw.toolsRect.contains(x, y) && listener != null) {
                    listener.onMapWindowTools(mw.md);
                }
            } else if (windowTouchMode == 2 && windowDragPiece != null) {
                GPiece p = windowDragPiece;
                if (!windowPieceDragging) {
                    if (action == MotionEvent.ACTION_UP) {
                        boolean fired = false;
                        float wx = (x - mw.fitTx) / Math.max(0.0001f, mw.fitScale);
                        float wy = (y - mw.fitTy) / Math.max(0.0001f, mw.fitScale);
                        float abx = wx;
                        float aby = wy;
                        float[] hv = mw.handVisual.get(p);
                        if (hv != null) {
                            abx -= hv[0] - p.x;
                            aby -= hv[1] - p.y;
                        }
                        Trait ab = p.hitActionButton(abx, aby);
                        if (ab != null) {
                            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                            fireActionButton(p, ab);
                            fired = true;
                        }
                        if (!fired) select(p);
                    }
                } else if (action == MotionEvent.ACTION_UP && !mw.rect.contains(x, y) && piecesVisible) {
                    transferWindowPieceToMain(mw, p, x, y);
                } else if (action == MotionEvent.ACTION_UP && mw.contentRect.contains(x, y)) {
                    finishWindowPieceMove(mw, p);
                } else {
                    p.x = windowPieceStartX;
                    p.y = windowPieceStartY;
                    invalidate();
                }
            }
            activeWindowTouch = null;
            windowTouchMode = 0;
            windowDragPiece = null;
            windowTouchDeck = null;
            windowPieceDragging = false;
            windowDragBefore = null;
            return true;
        }
        return true;
    }

    private void activateMapWindowTouch(MapWindow mw, float x, float y) {
        mapWindows.remove(mw);
        mapWindows.add(mw);
        activeWindowTouch = mw;
        windowDownX = x;
        windowDownY = y;
        windowDragPiece = null;
        windowTouchDeck = null;
        windowPieceDragging = false;
        windowDragBefore = null;
        windowTouchMode = 0;
        if (mw.closeRect.contains(x, y)) {
            windowTouchMode = 3;
            return;
        }
        if (!mw.toolsRect.isEmpty() && mw.toolsRect.contains(x, y)) {
            windowTouchMode = 4;
            return;
        }
        if (y < mw.rect.top + mw.titleH) {
            windowTouchMode = 1;
            windowGrabX = x - mw.rect.left;
            windowGrabY = y - mw.rect.top;
            return;
        }
        if (!mw.contentRect.contains(x, y)) return;
        if (mw.md.privateMap && !mw.md.isPrivateAccessible(localPlayerSide)) return;
        float wx = (x - mw.fitTx) / Math.max(0.0001f, mw.fitScale);
        float wy = (y - mw.fitTy) / Math.max(0.0001f, mw.fitScale);
        GPiece p = findWindowPiece(mw, wx, wy);
        if (p != null) {
            windowTouchMode = 2;
            windowDragPiece = p;
            float vx = p.x;
            float vy = p.y;
            if (mw.md.playerHand) {
                float[] hv = mw.handVisual.get(p);
                if (hv != null) {
                    vx = hv[0];
                    vy = hv[1];
                }
            }
            windowPieceCanDrag = p.canDrag(selected == p);
            windowPieceStartX = vx;
            windowPieceStartY = vy;
            windowPieceOffX = wx - vx;
            windowPieceOffY = wy - vy;
        } else {
            ContainerInfo deck = findDeckAtForSelect(mw.md, wx, wy);
            if (deck != null) {
                windowTouchMode = 6;
                windowTouchDeck = deck;
            }
        }
    }

    private void finishWindowPieceMove(MapWindow mw, GPiece p) {
        if (p == null || mw == null) return;
        boolean moved = Math.abs(p.x - windowPieceStartX) > 0.01f || Math.abs(p.y - windowPieceStartY) > 0.01f;
        if (!moved) {
            select(p);
            return;
        }
        for (Trait t : p.traits) {
            if ("markmoved".equals(t.kind)) t.hasMoved = true;
        }
        settleDeckAfterMove(p, mw.md);
        p.recordTrailMove(mw.md.name, windowPieceStartX, windowPieceStartY, mw.md.name);
        applyMapMoveKey(mw.md, java.util.Collections.singletonList(p));
        lastMovedPieces.clear();
        lastMovedPieces.add(p);
        invalidate();
        if (windowDragBefore != null) commitUndo(windowDragBefore);
        select(p);
        if (listener != null) listener.onSelectionChanged(selected);
    }

    private void transferWindowPieceToMain(MapWindow mw, GPiece p, float screenX, float screenY) {
        if (mw == null || p == null || map == null || module == null) return;
        if (mw.md == map) return;
        removeFromDeck(p);
        List<GPiece> fromList = mapPieces.get(mw.md.name);
        if (fromList != null) fromList.remove(p);
        float nx = screenToWorldX(screenX);
        float ny = screenToWorldY(screenY);
        if (!p.ignoresGrid()) {
            float[] sn = snapWorld(nx, ny);
            nx = sn[0];
            ny = sn[1];
        }
        p.x = nx;
        p.y = ny;
        if (pieces == null) pieces = new ArrayList<GPiece>();
        pieces.add(p);
        settleDeckAfterMove(p, map);
        for (Trait t : p.traits) {
            if ("markmoved".equals(t.kind)) t.hasMoved = true;
        }
        p.recordTrailMove(mw.md.name, windowPieceStartX, windowPieceStartY, map.name);
        applyMapMoveKey(map, java.util.Collections.singletonList(p));
        pruneExpandedStack();
        lastMovedPieces.clear();
        lastMovedPieces.add(p);
        invalidate();
        addLog("[地图] " + p.getName() + "：从「" + mw.md.name + "」移至「" + map.name + "」");
        if (windowDragBefore != null) commitUndo(windowDragBefore);
        select(p);
        if (listener != null) listener.onSelectionChanged(selected);
    }

    private void fireActionButton(GPiece p, Trait ab) {
        if (p == null || ab == null) return;
        if (ab.abLaunchPopupMenu) {
            select(p);
            return;
        }
        if (ab.abKeyId == null || ab.abKeyId.isEmpty()) return;
        String before = snapshotState();
        dispatchKey(p, ab.abKeyId, 0);
        pruneExpandedStack();
        invalidate();
        commitUndo(before);
        if (listener != null) {
            listener.onSelectionChanged(selected == p ? p : selected);
        }
    }

    // ------------------------------------------------------------------
    // Floating ChartWindow (charts with zoom/pan + embedded WidgetMap counter trays)
    // ------------------------------------------------------------------

    public boolean showChartWindow(VmodModule.ModuleWindowDef wd) {
        if (wd == null || wd.items.isEmpty()) return false;
        for (int i = 0; i < chartWindows.size(); i++) {
            ChartWin ex = chartWindows.get(i);
            if (ex.def == wd) {
                bringChartToFront(ex);
                activeChart = ex;
                invalidate();
                return true;
            }
        }
        ChartWin cw = new ChartWin();
        cw.def = wd;
        cw.items.addAll(wd.items);
        int vw = getWidth() > 0 ? getWidth() : getResources().getDisplayMetrics().widthPixels;
        int vh = getHeight() > 0 ? getHeight() : getResources().getDisplayMetrics().heightPixels;
        float dens = getResources().getDisplayMetrics().density;
        float w = vw > vh
            ? Math.min(vw - 16f * dens, Math.max(300f * dens, vw * 0.58f))
            : Math.min(vw - 16f * dens, Math.max(260f * dens, vw * 0.92f));
        float h = vw > vh
            ? Math.min(vh - 16f * dens, Math.max(220f * dens, vh * 0.82f))
            : Math.min(vh - 16f * dens, Math.max(220f * dens, vh * 0.58f));
        int idx = chartWindows.size();
        float left = Math.max(4f * dens, (vw - w) / 2f + (idx % 3 - 1) * 14f * dens);
        float top = Math.max(4f * dens, (vh - h) / 2f + (idx % 3 - 1) * 14f * dens);
        cw.rect.set(left, top, left + w, top + h);
        chartWindows.add(cw);
        activeChart = cw;
        setChartActiveItem(cw, 0);
        invalidate();
        addLog("[图表] 打开窗口：" + wd.displayText());
        return true;
    }

    public boolean hasOpenChartWindows() {
        return !chartWindows.isEmpty();
    }

    public void closeAllChartWindows() {
        if (chartWindows.isEmpty()) return;
        chartWindows.clear();
        activeChart = null;
        chartTouchActive = false;
        cwMode = CW_NONE;
        cwDragPiece = null;
        invalidate();
    }

    private void bringChartToFront(ChartWin cw) {
        chartWindows.remove(cw);
        chartWindows.add(cw);
    }

    private ChartWin chartWindowUnder(float x, float y) {
        for (int i = chartWindows.size() - 1; i >= 0; i--) {
            ChartWin cw = chartWindows.get(i);
            computeChartLayout(cw);
            if (cw.rect.contains(x, y)) return cw;
        }
        return null;
    }

    private void closeChartWindow(ChartWin cw) {
        if (cw == null) return;
        chartWindows.remove(cw);
        if (activeChart == cw) {
            activeChart = null;
            chartTouchActive = false;
            cwMode = CW_NONE;
            cwDragPiece = null;
        }
        if (selected != null) {
            VmodModule.MapDef md = ownerMapFor(selected);
            if (md != null) {
                for (VmodModule.WindowItem it : cw.items) {
                    if ("map".equals(it.kind) && md.name.equals(it.mapName)) {
                        select(null);
                        break;
                    }
                }
            }
        }
        invalidate();
    }

    private void clampChartRect(ChartWin cw) {
        int vw = getWidth() > 0 ? getWidth() : getResources().getDisplayMetrics().widthPixels;
        int vh = getHeight() > 0 ? getHeight() : getResources().getDisplayMetrics().heightPixels;
        float dens = getResources().getDisplayMetrics().density;
        float minW = Math.min(vw, 240f * dens);
        float minH = Math.min(vh, 170f * dens);
        float w = Math.max(minW, Math.min(vw, cw.rect.width()));
        float h = Math.max(minH, Math.min(vh, cw.rect.height()));
        float left = Math.max(0f, Math.min(vw - w, cw.rect.left));
        float top = Math.max(0f, Math.min(vh - h, cw.rect.top));
        cw.rect.set(left, top, left + w, top + h);
    }

    private void computeChartLayout(ChartWin cw) {
        if (cw == null) return;
        float dens = getResources().getDisplayMetrics().density;
        cw.titleH = 30f * dens;
        cw.tabH = cw.items.size() > 1 ? 28f * dens : 0f;
        clampChartRect(cw);
        float bw = 30f * dens;
        cw.closeRect.set(cw.rect.right - bw, cw.rect.top, cw.rect.right, cw.rect.top + cw.titleH);
        cw.zoomInRect.set(cw.closeRect.left - bw, cw.rect.top, cw.closeRect.left, cw.rect.top + cw.titleH);
        cw.zoomOutRect.set(cw.zoomInRect.left - bw, cw.rect.top, cw.zoomInRect.left, cw.rect.top + cw.titleH);
        cw.tabBarRect.set(cw.rect.left, cw.rect.top + cw.titleH, cw.rect.right,
            cw.rect.top + cw.titleH + cw.tabH);
        cw.contentRect.set(cw.rect.left + 1f, cw.tabBarRect.bottom + (cw.tabH > 0f ? 1f : 0f),
            cw.rect.right - 1f, cw.rect.bottom - 1f);

        cw.tabRects.clear();
        if (cw.tabH > 0f) {
            TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            tp.setTextSize(11f * dens);
            float total = 4f * dens;
            float[] widths = new float[cw.items.size()];
            for (int i = 0; i < cw.items.size(); i++) {
                String label = cw.items.get(i).label;
                if (label == null || label.isEmpty()) label = "表 " + (i + 1);
                widths[i] = Math.min(170f * dens, Math.max(64f * dens, tp.measureText(label) + 18f * dens));
                total += widths[i] + 4f * dens;
            }
            cw.totalTabWidth = total;
            float maxScroll = Math.max(0f, total - (cw.tabBarRect.width() - 4f * dens));
            cw.tabScrollX = Math.max(0f, Math.min(maxScroll, cw.tabScrollX));
            float x = cw.tabBarRect.left + 4f * dens - cw.tabScrollX;
            for (int i = 0; i < cw.items.size(); i++) {
                cw.tabRects.add(new RectF(x, cw.tabBarRect.top + 2f * dens,
                    x + widths[i], cw.tabBarRect.bottom - 2f * dens));
                x += widths[i] + 4f * dens;
            }
        }
    }

    private int chartTabAt(ChartWin cw, float x, float y) {
        if (cw == null || cw.tabH <= 0f || !cw.tabBarRect.contains(x, y)) return -1;
        for (int i = 0; i < cw.tabRects.size(); i++) {
            if (cw.tabRects.get(i).contains(x, y)) return i;
        }
        return -1;
    }

    private void setChartActiveItem(ChartWin cw, int index) {
        if (cw == null || index < 0 || index >= cw.items.size()) return;
        cw.active = index;
        VmodModule.WindowItem it = cw.items.get(index);
        if ("map".equals(it.kind) && module != null) {
            VmodModule.MapDef md = module.findMap(it.mapName);
            if (md != null) piecesForMap(md);
        } else if ("chart".equals(it.kind)) {
            ensureChartBitmap(cw, it);
        }
        invalidate();
    }

    private float[] chartTransform(ChartWin cw, int index, boolean create) {
        if (cw == null) return new float[]{1f, 0f, 0f};
        float[] tr = cw.transforms.get(index);
        if (tr != null) return tr;
        if (!create) return null;
        tr = chartFitTransform(cw, index);
        cw.transforms.put(index, tr);
        return tr;
    }

    private float[] chartFitTransform(ChartWin cw, int index) {
        float dens = getResources().getDisplayMetrics().density;
        float cwW = Math.max(1f, cw.contentRect.width());
        float cwH = Math.max(1f, cw.contentRect.height());
        float[] ws = chartItemWorldSize(cw, index, true);
        float w = Math.max(1f, ws[0]);
        float h = Math.max(1f, ws[1]);
        float pad = 4f * dens;
        float fit = Math.min((cwW - 2f * pad) / w, (cwH - 2f * pad) / h);
        if (fit <= 0f || Float.isNaN(fit)) fit = 0.1f;
        float panX = (cwW - w * fit) / 2f;
        float panY = (cwH - h * fit) / 2f;
        return new float[]{fit, panX, panY};
    }

    /** Returns {worldW, worldH} for a chart-window item. */
    private float[] chartItemWorldSize(ChartWin cw, int index, boolean allowDecode) {
        if (cw == null || index < 0 || index >= cw.items.size()) return new float[]{400f, 300f};
        VmodModule.WindowItem it = cw.items.get(index);
        if ("map".equals(it.kind)) {
            VmodModule.MapDef md = module == null ? null : module.findMap(it.mapName);
            if (md != null) {
                float[] total = new float[2];
                layoutBoards(md, total);
                return new float[]{Math.max(1f, total[0]), Math.max(1f, total[1])};
            }
            return new float[]{500f, 400f};
        }
        if ("chart".equals(it.kind) && it.chart != null) {
            int[] sz = module == null ? null : module.images.size(it.chart.fileName);
            if (sz == null && cw.bitmapItem == index && cw.chartBitmap != null) {
                sz = new int[]{cw.chartBitmap.getWidth(), cw.chartBitmap.getHeight()};
            }
            if (sz != null && sz[0] > 0 && sz[1] > 0) return new float[]{sz[0], sz[1]};
        }
        return new float[]{600f, 450f};
    }

    private void ensureChartBitmap(ChartWin cw, VmodModule.WindowItem it) {
        if (cw == null || it == null || it.chart == null || module == null) return;
        String name = it.chart.fileName;
        if (name == null || name.isEmpty() || name.equals(cw.bitmapKey)) return;
        cw.bitmapKey = name;
        cw.bitmapItem = cw.active;
        cw.chartLoading = true;
        cw.chartBitmap = null;
        final int gen = ++cw.bitmapGen;
        final VmodModule mod = module;
        int maxW = Math.max(256, Math.min(2048, getWidth() * 2));
        int maxH = Math.max(256, Math.min(2048, getHeight() * 2));
        new Thread(() -> {
            Bitmap b = null;
            try {
                b = mod.images.getScaled(name, maxW, maxH);
            } catch (Throwable ignored) {
            }
            final Bitmap fb = b;
            post(() -> {
                if (gen != cw.bitmapGen) return;
                cw.chartLoading = false;
                cw.chartBitmap = fb;
                invalidate();
            });
        }, "chart-image-load").start();
    }

    private float[] chartScreenToWorld(ChartWin cw, float sx, float sy) {
        float[] tr = chartTransform(cw, cw.active, true);
        float s = Math.max(0.0001f, tr[0]);
        return new float[]{
            (sx - cw.contentRect.left - tr[1]) / s,
            (sy - cw.contentRect.top - tr[2]) / s
        };
    }

    private GPiece findChartPiece(VmodModule.MapDef md, float wx, float wy) {
        if (md == null || module == null) return null;
        List<GPiece> list = piecesForMap(md);
        if (list == null) return null;
        for (int i = list.size() - 1; i >= 0; i--) {
            GPiece p = list.get(i);
            if (p == null || p.invisibleToMe() || !pieceLayerVisible(md, p)) continue;
            if (p.contains(wx, wy)) return p;
        }
        return null;
    }

    private void applyChartZoom(ChartWin cw, float factor, float focusX, float focusY) {
        if (cw == null || cw.items.isEmpty()) return;
        float[] tr = chartTransform(cw, cw.active, true);
        float[] fit = chartFitTransform(cw, cw.active);
        float old = Math.max(0.0001f, tr[0]);
        float ns = old * factor;
        ns = Math.max(fit[0] * 0.25f, Math.min(fit[0] * 8f, ns));
        float lx = focusX - cw.contentRect.left;
        float ly = focusY - cw.contentRect.top;
        float wx = (lx - tr[1]) / old;
        float wy = (ly - tr[2]) / old;
        tr[0] = ns;
        tr[1] = lx - wx * ns;
        tr[2] = ly - wy * ns;
        cw.transforms.put(cw.active, tr);
        invalidate();
    }

    private void drawChartWindows(Canvas canvas) {
        if (chartWindows.isEmpty() || module == null) return;
        float dens = getResources().getDisplayMetrics().density;
        for (ChartWin cw : chartWindows) {
            computeChartLayout(cw);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(0x44000000);
            RectF shadow = new RectF(cw.rect);
            shadow.offset(3f * dens, 3f * dens);
            canvas.drawRect(shadow, p);
            p.setColor(0xFFFFFFFF);
            canvas.drawRect(cw.rect, p);

            drawChartWindowContent(canvas, cw);

            // Title bar
            RectF tb = new RectF(cw.rect.left, cw.rect.top, cw.rect.right, cw.rect.top + cw.titleH);
            Paint tbg = new Paint();
            tbg.setColor(0xFFE1E8F0);
            canvas.drawRect(tb, tbg);
            Paint sep = new Paint();
            sep.setColor(0xFF9AA7B4);
            canvas.drawLine(tb.left, tb.bottom, tb.right, tb.bottom, sep);

            Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
            tp.setColor(0xFF1F2328);
            tp.setTextSize(12f * dens);
            tp.setTypeface(Typeface.DEFAULT_BOLD);
            String title = cw.def.displayText();
            if (title == null) title = "图表";
            canvas.save();
            canvas.clipRect(cw.rect.left + 6f * dens, cw.rect.top,
                Math.max(cw.rect.left + 6f * dens, cw.zoomOutRect.left - 4f * dens), tb.bottom);
            Paint.FontMetrics fm = tp.getFontMetrics();
            canvas.drawText(title, cw.rect.left + 8f * dens,
                tb.top + (tb.height() - (fm.ascent + fm.descent)) / 2f, tp);
            canvas.restore();

            drawChartTitleButton(canvas, cw.zoomOutRect, "−", dens);
            drawChartTitleButton(canvas, cw.zoomInRect, "+", dens);
            drawChartTitleButton(canvas, cw.closeRect, "×", dens);

            // Tab strip
            if (cw.tabH > 0f) {
                Paint tabBg = new Paint();
                tabBg.setColor(0xFFF0F0F0);
                canvas.drawRect(cw.tabBarRect, tabBg);
                canvas.save();
                canvas.clipRect(cw.tabBarRect);
                for (int i = 0; i < cw.tabRects.size() && i < cw.items.size(); i++) {
                    RectF r = cw.tabRects.get(i);
                    boolean selected = i == cw.active;
                    Paint rp = new Paint(Paint.ANTI_ALIAS_FLAG);
                    rp.setColor(selected ? 0xFFFFFFFF : 0xFFD9D9D9);
                    canvas.drawRoundRect(r, 3f * dens, 3f * dens, rp);
                    Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG);
                    bp.setStyle(Paint.Style.STROKE);
                    bp.setStrokeWidth(1f);
                    bp.setColor(0xFF8A8A8A);
                    canvas.drawRoundRect(r, 3f * dens, 3f * dens, bp);
                    Paint textP = new Paint(Paint.ANTI_ALIAS_FLAG);
                    textP.setColor(0xFF1F2328);
                    textP.setTextSize(11f * dens);
                    if (selected) textP.setTypeface(Typeface.DEFAULT_BOLD);
                    String label = cw.items.get(i).label;
                    if (label == null || label.isEmpty()) label = "表 " + (i + 1);
                    String fit = ellipsizeText(textP, label, Math.max(8f, r.width() - 10f * dens));
                    float tx = r.left + (r.width() - textP.measureText(fit)) / 2f;
                    Paint.FontMetrics tfm = textP.getFontMetrics();
                    float ty = r.top + (r.height() - (tfm.ascent + tfm.descent)) / 2f;
                    canvas.drawText(fit, tx, ty, textP);
                }
                canvas.restore();
            }

            Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
            border.setStyle(Paint.Style.STROKE);
            border.setStrokeWidth(1.2f * dens);
            border.setColor(0xFF4F5B66);
            canvas.drawRect(cw.rect, border);

            // Bottom-right resize grip
            Paint grip = new Paint(Paint.ANTI_ALIAS_FLAG);
            grip.setColor(0xFF7A8794);
            grip.setStrokeWidth(1.4f * dens);
            float gx = cw.rect.right - 4f * dens;
            float gy = cw.rect.bottom - 4f * dens;
            for (int i = 1; i <= 3; i++) {
                canvas.drawLine(gx - i * 5f * dens, gy, gx, gy - i * 5f * dens, grip);
            }
        }
    }

    private void drawChartTitleButton(Canvas canvas, RectF r, String text, float dens) {
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(0xFFD2DAE2);
        canvas.drawRoundRect(r, 4f * dens, 4f * dens, bg);
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(0xFF1F2328);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTextSize("×".equals(text) ? 16f * dens : 15f * dens);
        Paint.FontMetrics fm = tp.getFontMetrics();
        canvas.drawText(text, r.centerX(), r.centerY() - (fm.ascent + fm.descent) / 2f, tp);
    }

    private String ellipsizeText(Paint p, String text, float maxW) {
        if (text == null) return "";
        if (p.measureText(text) <= maxW) return text;
        String ell = "…";
        int n = text.length();
        while (n > 1 && p.measureText(text.substring(0, n) + ell) > maxW) n--;
        return text.substring(0, Math.max(0, n)) + ell;
    }

    private void drawChartWindowContent(Canvas canvas, ChartWin cw) {
        if (cw.contentRect.width() <= 1f || cw.contentRect.height() <= 1f || cw.items.isEmpty()) return;
        VmodModule.WindowItem it = cw.items.get(Math.max(0, Math.min(cw.active, cw.items.size() - 1)));
        canvas.save();
        canvas.clipRect(cw.contentRect);
        Paint bg = new Paint();
        bg.setColor(0xFFFFFFFF);
        canvas.drawRect(cw.contentRect, bg);
        float dens = getResources().getDisplayMetrics().density;
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(0xFF666666);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTextSize(12f * dens);

        if ("chart".equals(it.kind) && it.chart != null) {
            ensureChartBitmap(cw, it);
            float[] tr = chartTransform(cw, cw.active, true);
            float[] ws = chartItemWorldSize(cw, cw.active, true);
            Bitmap bmp = (cw.bitmapItem == cw.active) ? cw.chartBitmap : null;
            if (bmp != null) {
                float left = cw.contentRect.left + tr[1];
                float top = cw.contentRect.top + tr[2];
                RectF dst = new RectF(left, top, left + ws[0] * tr[0], top + ws[1] * tr[0]);
                canvas.drawBitmap(bmp, null, dst, new Paint(Paint.FILTER_BITMAP_FLAG));
            } else if (cw.chartLoading && cw.bitmapItem == cw.active) {
                canvas.drawText("正在载入图表…", cw.contentRect.centerX(), cw.contentRect.centerY(), tp);
            } else {
                canvas.drawText("找不到图表图片：" + it.chart.fileName, cw.contentRect.centerX(),
                    cw.contentRect.centerY(), tp);
            }
        } else if ("html".equals(it.kind)) {
            canvas.drawText("HTML 图表", cw.contentRect.centerX(),
                cw.contentRect.centerY() - 10f * dens, tp);
            Paint hint = new Paint(tp);
            hint.setTextSize(10f * dens);
            canvas.drawText("点击打开", cw.contentRect.centerX(),
                cw.contentRect.centerY() + 12f * dens, hint);
        } else if ("map".equals(it.kind)) {
            VmodModule.MapDef md = module.findMap(it.mapName);
            if (md == null) {
                canvas.drawText("找不到辅助地图：" + it.mapName, cw.contentRect.centerX(),
                    cw.contentRect.centerY(), tp);
            } else {
                drawChartMapContent(canvas, cw, md);
            }
        }
        canvas.restore();
    }

    private void drawChartMapContent(Canvas canvas, ChartWin cw, VmodModule.MapDef md) {
        float[] tr = chartTransform(cw, cw.active, true);
        float s = Math.max(0.0001f, tr[0]);
        float[] total = new float[2];
        float[][] lay = layoutBoards(md, total);
        float worldW = Math.max(1f, total[0]);
        float worldH = Math.max(1f, total[1]);
        List<GPiece> list = piecesForMap(md);
        canvas.save();
        canvas.translate(cw.contentRect.left + tr[1], cw.contentRect.top + tr[2]);
        canvas.scale(s, s);
        Paint mapBg = new Paint();
        mapBg.setColor(md.backgroundColor);
        canvas.drawRect(0f, 0f, worldW, worldH, mapBg);
        for (int bi = 0; bi < md.boards.size() && bi < lay.length; bi++) {
            VmodModule.BoardDef bd = md.boards.get(bi);
            float left = lay[bi][0], top = lay[bi][1];
            float bw = lay[bi][2], bh = lay[bi][3];
            if (bw <= 0f || bh <= 0f) continue;
            Bitmap bmp = null;
            if (bd.image != null && !bd.image.isEmpty() && module != null) {
                int tw = (int) Math.max(1f, Math.min(2048f, Math.ceil(bw * s)));
                int th = (int) Math.max(1f, Math.min(2048f, Math.ceil(bh * s)));
                bmp = module.images.getScaled(bd.image, tw, th);
            }
            if (bmp != null) {
                drawBoardBitmap(canvas, bmp, new RectF(left, top, left + bw, top + bh), bd);
            } else {
                Paint wp = new Paint();
                wp.setColor(0xFFFFFFFF);
                canvas.drawRect(left, top, left + bw, top + bh, wp);
            }
        }
        if (list != null && !list.isEmpty()) {
            int oldAlpha = piecePaint.getAlpha();
            piecePaint.setAlpha(255);
            List<GPiece> order = orderedPiecesForMap(md, list);
            if (order != null) {
                for (GPiece gp : order) {
                    if (gp == null || !pieceLayerVisible(md, gp)) continue;
                    drawPreviewPiece(canvas, gp, piecePaint);
                }
            }
            piecePaint.setAlpha(oldAlpha);
            if (selected != null && list.contains(selected)) {
                RectF r = selected.bounds();
                float m = Math.max(1f, md.selectionThickness) / Math.max(0.05f, s);
                r.inset(-m, -m);
                Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
                sp.setStyle(Paint.Style.STROKE);
                sp.setStrokeWidth(Math.max(1f, md.selectionThickness + 0.5f) / Math.max(0.05f, s));
                sp.setColor(md.selectionColor);
                float rr = outlineCorner(r, 6f / Math.max(0.05f, s));
                canvas.drawRoundRect(r, rr, rr, sp);
            }
        }
        canvas.restore();
    }

    private float[] snapChartWorld(VmodModule.MapDef md, float wx, float wy) {
        if (md == null) return new float[]{wx, wy};
        float[] total = new float[2];
        float[][] lay = layoutBoards(md, total);
        for (int i = 0; i < md.boards.size() && i < lay.length; i++) {
            VmodModule.BoardDef bd = md.boards.get(i);
            float left = lay[i][0], top = lay[i][1];
            float bw = lay[i][2], bh = lay[i][3];
            float[] gl = boardWorldToGrid(bd, left, top, bw, bh, wx, wy);
            for (GridArea z : bd.zones) {
                if (z.hasGrid() && z.containsPoint(gl[0], gl[1])) {
                    float[] s = GridSnap.snapArea(z, gl[0], gl[1]);
                    if (s != null) return boardGridToWorld(bd, left, top, bw, bh, s[0], s[1]);
                }
            }
        }
        for (int i = 0; i < md.boards.size() && i < lay.length; i++) {
            VmodModule.BoardDef bd = md.boards.get(i);
            if (bd.backgroundGrid != null && bd.backgroundGrid.hasGrid()) {
                float left = lay[i][0], top = lay[i][1];
                float bw = lay[i][2], bh = lay[i][3];
                float[] gl = boardWorldToGrid(bd, left, top, bw, bh, wx, wy);
                float[] s = GridSnap.snapArea(bd.backgroundGrid, gl[0], gl[1]);
                if (s != null) return boardGridToWorld(bd, left, top, bw, bh, s[0], s[1]);
            }
        }
        return new float[]{wx, wy};
    }

    private void removeChartDeckMembership(GPiece p) {
        removeFromDeck(p);
    }

    private List<GPiece> chartPieceList(VmodModule.MapDef md) {
        if (md == null) return null;
        if (md == map) return pieces;
        return piecesForMap(md);
    }

    private void finishChartPieceMove(ChartWin cw, GPiece p) {
        if (cw == null || p == null || cwDragMap == null) return;
        boolean moved = Math.abs(p.x - cwDragStartX) > 0.01f || Math.abs(p.y - cwDragStartY) > 0.01f;
        if (!moved) {
            select(p);
            if (listener != null) listener.onSelectionChanged(p);
            return;
        }
        if (!p.ignoresGrid() && !cwDragMap.playerHand) {
            float[] sn = snapChartWorld(cwDragMap, p.x, p.y);
            p.x = sn[0];
            p.y = sn[1];
        }
        settleDeckAfterMove(p, cwDragMap);
        if (shouldAutoMarkMoved(cwDragMap)) {
            for (Trait t : p.traits) if ("markmoved".equals(t.kind)) t.hasMoved = true;
        }
        p.recordTrailMove(cwDragMap.name, cwDragStartX, cwDragStartY, cwDragMap.name);
        applyMapMoveKey(cwDragMap, java.util.Collections.singletonList(p));
        pruneExpandedStack();
        lastMovedPieces.clear();
        lastMovedPieces.add(p);
        invalidate();
        if (cwDragBefore != null) commitUndo(cwDragBefore);
        select(p);
        if (listener != null) listener.onSelectionChanged(p);
    }

    private void transferChartPiece(GPiece p, VmodModule.MapDef from, VmodModule.MapDef to,
                                    float wx, float wy, String before) {
        if (p == null || from == null || to == null) return;
        if (from == to) {
            finishChartPieceMove(activeChart, p);
            return;
        }
        removeChartDeckMembership(p);
        List<GPiece> fromList = chartPieceList(from);
        if (fromList != null) fromList.remove(p);
        if (to == map) {
            if (pieces == null) pieces = new ArrayList<>();
            if (!pieces.contains(p)) pieces.add(p);
        } else {
            List<GPiece> toList = piecesForMap(to);
            if (toList != null && !toList.contains(p)) toList.add(p);
        }
        if (!p.ignoresGrid() && !to.playerHand) {
            float[] sn = snapChartWorld(to, wx, wy);
            wx = sn[0];
            wy = sn[1];
        }
        p.x = wx;
        p.y = wy;
        settleDeckAfterMove(p, to);
        if (shouldAutoMarkMoved(to)) {
            for (Trait t : p.traits) if ("markmoved".equals(t.kind)) t.hasMoved = true;
        }
        p.recordTrailMove(from.name, cwDragStartX, cwDragStartY, to.name);
        applyMapMoveKey(to, java.util.Collections.singletonList(p));
        pruneExpandedStack();
        lastMovedPieces.clear();
        lastMovedPieces.add(p);
        addLog("[地图] " + p.getName() + "：从「" + from.name + "」移至「" + to.name + "」");
        invalidate();
        if (before != null) commitUndo(before);
        select(p);
        if (listener != null) listener.onSelectionChanged(p);
    }

    private void revertChartPieceDrag() {
        if (cwDragPiece != null && cwDragMoved) {
            cwDragPiece.x = cwDragStartX;
            cwDragPiece.y = cwDragStartY;
            invalidate();
        }
        cwDragPiece = null;
        cwDragMap = null;
        cwDragBefore = null;
        cwDragMoved = false;
    }

    private void clampChartPan(ChartWin cw) {
        if (cw == null) return;
        float[] tr = chartTransform(cw, cw.active, true);
        float cwW = cw.contentRect.width();
        float cwH = cw.contentRect.height();
        float[] ws = chartItemWorldSize(cw, cw.active, false);
        float sw = ws[0] * tr[0];
        float sh = ws[1] * tr[0];
        if (sw <= cwW) tr[1] = (cwW - sw) / 2f;
        else tr[1] = Math.max(cwW - sw - 40f, Math.min(40f, tr[1]));
        if (sh <= cwH) tr[2] = (cwH - sh) / 2f;
        else tr[2] = Math.max(cwH - sh - 40f, Math.min(40f, tr[2]));
    }

    private boolean handleChartWindowTouch(MotionEvent event) {
        int action = event.getActionMasked();
        float dens = getResources().getDisplayMetrics().density;
        if (action == MotionEvent.ACTION_DOWN) {
            chartTouchActive = false;
            cwMode = CW_NONE;
            if (module == null || chartWindows.isEmpty()) return false;
            float x = event.getX(), y = event.getY();
            ChartWin cw = null;
            for (int i = chartWindows.size() - 1; i >= 0; i--) {
                ChartWin cand = chartWindows.get(i);
                computeChartLayout(cand);
                if (cand.rect.contains(x, y)) {
                    cw = cand;
                    break;
                }
            }
            // A gesture starting outside every chart window belongs to the map below.
            if (cw == null) return false;
            chartTouchActive = true;
            bringChartToFront(cw);
            activeChart = cw;
            cwDownX = x;
            cwDownY = y;
            cwStartRect.set(cw.rect);
            cwMode = CW_NONE;
            cwDragPiece = null;
            cwDragMap = null;
            cwDragBefore = null;
            cwDragMoved = false;
            cwDownTab = -1;
            cwTabDragged = false;
            if (cw.closeRect.contains(x, y)) {
                cwMode = CW_CLOSE;
                return true;
            }
            if (cw.zoomInRect.contains(x, y)) {
                cwMode = CW_ZOOM_IN;
                return true;
            }
            if (cw.zoomOutRect.contains(x, y)) {
                cwMode = CW_ZOOM_OUT;
                return true;
            }
            float edge = 12f * dens;
            float topEdge = Math.max(4f * dens, edge * 0.45f);
            boolean nearL = x <= cw.rect.left + edge;
            boolean nearR = x >= cw.rect.right - edge;
            boolean nearT = y <= cw.rect.top + topEdge;
            boolean nearB = y >= cw.rect.bottom - edge;
            if (nearL || nearR || nearT || nearB) {
                cwMode = CW_RESIZE;
                cwResizeEdges = (nearL ? 1 : 0) | (nearR ? 2 : 0) | (nearT ? 4 : 0) | (nearB ? 8 : 0);
                return true;
            }
            if (y <= cw.rect.top + cw.titleH) {
                cwMode = CW_MOVE;
                cwGrabX = x - cw.rect.left;
                cwGrabY = y - cw.rect.top;
                return true;
            }
            int tab = chartTabAt(cw, x, y);
            if (tab >= 0) {
                cwMode = CW_TAB;
                cwDownTab = tab;
                cwTabDownX = x;
                cwTabStartScroll = cw.tabScrollX;
                return true;
            }
            if (!cw.contentRect.contains(x, y)) {
                return true;
            }
            if (cw.items.isEmpty()) {
                cwMode = CW_CONTENT;
                return true;
            }
            VmodModule.WindowItem it = cw.items.get(cw.active);
            if ("html".equals(it.kind)) {
                cwMode = CW_HTML;
                return true;
            }
            if ("chart".equals(it.kind)) {
                cwMode = CW_CONTENT;
                cwPanStartX = x;
                cwPanStartY = y;
                float[] tr = chartTransform(cw, cw.active, true);
                cwStartPanX = tr[1];
                cwStartPanY = tr[2];
                return true;
            }
            if ("map".equals(it.kind)) {
                VmodModule.MapDef md = module.findMap(it.mapName);
                if (md != null) {
                    float[] w = chartScreenToWorld(cw, x, y);
                    GPiece p = findChartPiece(md, w[0], w[1]);
                    if (p != null && p.canDrag(selected == p)) {
                        cwMode = CW_PIECE;
                        cwDragPiece = p;
                        cwDragMap = md;
                        cwDragOffX = w[0] - p.x;
                        cwDragOffY = w[1] - p.y;
                        cwDragStartX = p.x;
                        cwDragStartY = p.y;
                        return true;
                    }
                }
                cwMode = CW_CONTENT;
                cwPanStartX = x;
                cwPanStartY = y;
                float[] tr = chartTransform(cw, cw.active, true);
                cwStartPanX = tr[1];
                cwStartPanY = tr[2];
                return true;
            }
            cwMode = CW_CONTENT;
            return true;
        }

        if (!chartTouchActive || activeChart == null) return false;
        ChartWin cw = activeChart;
        float x = event.getX();
        float y = event.getY();

        if (action == MotionEvent.ACTION_POINTER_DOWN && event.getPointerCount() == 2) {
            if (cwMode == CW_CONTENT || cwMode == CW_PIECE) {
                if (cwMode == CW_PIECE) revertChartPieceDrag();
                float fx = (event.getX(0) + event.getX(1)) / 2f;
                float fy = (event.getY(0) + event.getY(1)) / 2f;
                float dx = event.getX(0) - event.getX(1);
                float dy = event.getY(0) - event.getY(1);
                cwPinchStartDist = Math.max(1f, (float) Math.hypot(dx, dy));
                float[] tr = chartTransform(cw, cw.active, true);
                cwPinchStartScale = Math.max(0.0001f, tr[0]);
                cwPinchWorldX = (fx - cw.contentRect.left - tr[1]) / cwPinchStartScale;
                cwPinchWorldY = (fy - cw.contentRect.top - tr[2]) / cwPinchStartScale;
                cwMode = CW_PINCH;
                return true;
            }
            return true;
        }

        if (action == MotionEvent.ACTION_MOVE) {
            if (cwMode == CW_MOVE) {
                cw.rect.offsetTo(x - cwGrabX, y - cwGrabY);
                clampChartRect(cw);
                computeChartLayout(cw);
                invalidate();
                return true;
            }
            if (cwMode == CW_RESIZE) {
                float left = cwStartRect.left, top = cwStartRect.top;
                float right = cwStartRect.right, bottom = cwStartRect.bottom;
                if ((cwResizeEdges & 1) != 0) left = Math.min(right - 120f * dens, x);
                if ((cwResizeEdges & 2) != 0) right = Math.max(left + 120f * dens, x);
                if ((cwResizeEdges & 4) != 0) top = Math.min(bottom - 90f * dens, y);
                if ((cwResizeEdges & 8) != 0) bottom = Math.max(top + 90f * dens, y);
                cw.rect.set(left, top, right, bottom);
                clampChartRect(cw);
                cw.transforms.clear();
                computeChartLayout(cw);
                invalidate();
                return true;
            }
            if (cwMode == CW_TAB) {
                float dx = x - cwTabDownX;
                if (Math.abs(dx) > 6f * dens) cwTabDragged = true;
                if (cwTabDragged) {
                    float maxScroll = Math.max(0f, cw.totalTabWidth - (cw.tabBarRect.width() - 4f * dens));
                    cw.tabScrollX = Math.max(0f, Math.min(maxScroll, cwTabStartScroll - dx));
                    computeChartLayout(cw);
                    invalidate();
                }
                return true;
            }
            if (cwMode == CW_PINCH) {
                if (event.getPointerCount() >= 2) {
                    float fx = (event.getX(0) + event.getX(1)) / 2f;
                    float fy = (event.getY(0) + event.getY(1)) / 2f;
                    float dx = event.getX(0) - event.getX(1);
                    float dy = event.getY(0) - event.getY(1);
                    float dist = Math.max(1f, (float) Math.hypot(dx, dy));
                    float[] fit = chartFitTransform(cw, cw.active);
                    float ns = cwPinchStartScale * (dist / cwPinchStartDist);
                    ns = Math.max(fit[0] * 0.25f, Math.min(fit[0] * 8f, ns));
                    float[] tr = chartTransform(cw, cw.active, true);
                    tr[0] = ns;
                    tr[1] = (fx - cw.contentRect.left) - cwPinchWorldX * ns;
                    tr[2] = (fy - cw.contentRect.top) - cwPinchWorldY * ns;
                    cw.transforms.put(cw.active, tr);
                    invalidate();
                }
                return true;
            }
            if (cwMode == CW_CONTENT) {
                float dx = x - cwPanStartX;
                float dy = y - cwPanStartY;
                if (Math.abs(dx) > 2f * dens || Math.abs(dy) > 2f * dens) {
                    float[] tr = chartTransform(cw, cw.active, true);
                    tr[1] = cwStartPanX + dx;
                    tr[2] = cwStartPanY + dy;
                    cw.transforms.put(cw.active, tr);
                    invalidate();
                }
                return true;
            }
            if (cwMode == CW_PIECE && cwDragPiece != null) {
                if (!cwDragMoved && Math.hypot(x - cwDownX, y - cwDownY) > 6f * dens) {
                    cwDragMoved = true;
                    cwDragBefore = snapshotState();
                    select(cwDragPiece);
                    if (listener != null) listener.onSelectionChanged(cwDragPiece);
                }
                if (cwDragMoved) {
                    float[] w = chartScreenToWorld(cw, x, y);
                    cwDragPiece.x = w[0] - cwDragOffX;
                    cwDragPiece.y = w[1] - cwDragOffY;
                    invalidate();
                }
                return true;
            }
            return true;
        }

        if (action == MotionEvent.ACTION_POINTER_UP) {
            if (cwMode == CW_PINCH) {
                cwMode = CW_CONTENT;
                cwPanStartX = event.getX(0);
                cwPanStartY = event.getY(0);
                float[] tr = chartTransform(cw, cw.active, true);
                cwStartPanX = tr[1];
                cwStartPanY = tr[2];
            }
            return true;
        }

        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            int mode = cwMode;
            cwMode = CW_NONE;
            chartTouchActive = false;
            if (action == MotionEvent.ACTION_CANCEL) {
                if (mode == CW_PIECE) revertChartPieceDrag();
                return true;
            }
            if (mode == CW_CLOSE) {
                if (cw.closeRect.contains(x, y)) closeChartWindow(cw);
            } else if (mode == CW_ZOOM_IN || mode == CW_ZOOM_OUT) {
                RectF r = mode == CW_ZOOM_IN ? cw.zoomInRect : cw.zoomOutRect;
                if (r.contains(x, y)) {
                    applyChartZoom(cw, mode == CW_ZOOM_IN ? 1.25f : 0.8f,
                        cw.contentRect.centerX(), cw.contentRect.centerY());
                }
            } else if (mode == CW_MOVE || mode == CW_RESIZE) {
                computeChartLayout(cw);
                invalidate();
            } else if (mode == CW_TAB) {
                if (!cwTabDragged && cwDownTab >= 0 && cwDownTab < cw.items.size()) {
                    setChartActiveItem(cw, cwDownTab);
                    VmodModule.WindowItem it = cw.items.get(cw.active);
                    if ("html".equals(it.kind) && listener != null) listener.onOpenHtmlChart(it.chart);
                }
            } else if (mode == CW_HTML) {
                if (cw.contentRect.contains(x, y) && !cw.items.isEmpty()) {
                    VmodModule.WindowItem it = cw.items.get(cw.active);
                    if ("html".equals(it.kind) && listener != null) listener.onOpenHtmlChart(it.chart);
                }
            } else if (mode == CW_CONTENT) {
                long now = android.os.SystemClock.uptimeMillis();
                if (now - cwLastTapTime <= 350L
                    && Math.hypot(x - cwLastTapX, y - cwLastTapY) <= 32f * dens) {
                    cw.transforms.remove(cw.active);
                    cwLastTapTime = 0L;
                } else {
                    cwLastTapTime = now;
                    cwLastTapX = x;
                    cwLastTapY = y;
                }
                clampChartPan(cw);
                invalidate();
            } else if (mode == CW_PIECE && cwDragPiece != null) {
                GPiece p = cwDragPiece;
                if (!cwDragMoved) {
                    select(p);
                    if (listener != null) listener.onSelectionChanged(p);
                    cwDragPiece = null;
                    cwDragMap = null;
                    cwDragBefore = null;
                } else {
                    boolean handled = false;
                    // Drop onto a tab of any chart window (same window or another window).
                    ChartWin tabWin = null;
                    int tabIdx = -1;
                    for (int i = chartWindows.size() - 1; i >= 0; i--) {
                        ChartWin w = chartWindows.get(i);
                        computeChartLayout(w);
                        if (!w.rect.contains(x, y)) continue;
                        int ti = chartTabAt(w, x, y);
                        if (ti >= 0) {
                            tabWin = w;
                            tabIdx = ti;
                            break;
                        }
                    }
                    if (tabWin != null && tabIdx < tabWin.items.size()) {
                        VmodModule.WindowItem toItem = tabWin.items.get(tabIdx);
                        if ("map".equals(toItem.kind) && module != null) {
                            VmodModule.MapDef toMd = module.findMap(toItem.mapName);
                            if (toMd != null && toMd != cwDragMap) {
                                float[] ws = chartItemWorldSize(tabWin, tabIdx, false);
                                transferChartPiece(p, cwDragMap, toMd, ws[0] / 2f, ws[1] / 2f, cwDragBefore);
                                bringChartToFront(tabWin);
                                activeChart = tabWin;
                                setChartActiveItem(tabWin, tabIdx);
                                handled = true;
                            }
                        }
                    }
                    if (!handled) {
                        ChartWin other = null;
                        for (int i = chartWindows.size() - 1; i >= 0; i--) {
                            ChartWin w = chartWindows.get(i);
                            if (w == cw) continue;
                            if (w.rect.contains(x, y)) {
                                other = w;
                                break;
                            }
                        }
                        if (other != null) {
                            computeChartLayout(other);
                            VmodModule.WindowItem oit = other.items.isEmpty() ? null
                                : other.items.get(other.active);
                            if (oit != null && "map".equals(oit.kind) && module != null
                                && other.contentRect.contains(x, y)) {
                                VmodModule.MapDef toMd = module.findMap(oit.mapName);
                                if (toMd != null && toMd != cwDragMap) {
                                    float[] wpt = chartScreenToWorld(other, x, y);
                                    transferChartPiece(p, cwDragMap, toMd, wpt[0], wpt[1], cwDragBefore);
                                    bringChartToFront(other);
                                    activeChart = other;
                                    handled = true;
                                }
                            }
                        } else if (!cw.rect.contains(x, y) && map != null && module != null
                            && x >= 0f && y >= 0f && x <= getWidth() && y <= getHeight()) {
                            float nx = screenToWorldX(x);
                            float ny = screenToWorldY(y);
                            transferChartPiece(p, cwDragMap, map, nx, ny, cwDragBefore);
                            handled = true;
                        } else if (cw.contentRect.contains(x, y)) {
                            finishChartPieceMove(cw, p);
                            handled = true;
                        }
                    }
                    if (!handled) revertChartPieceDrag();
                    cwDragPiece = null;
                    cwDragMap = null;
                    cwDragBefore = null;
                    cwDragMoved = false;
                    invalidate();
                }
            }
            activeChart = cw;
            return true;
        }
        return chartTouchActive;
    }

    private boolean isWorldOnMap(float wx, float wy) {
        if (map == null || module == null) {
            return false;
        }
        if (map.boards.isEmpty()) {
            return true;
        }
        boolean anySize = false;
        for (int i = 0; i < map.boards.size(); i++) {
            VmodModule.BoardDef bd = map.boards.get(i);
            float[] sz = boardSize(bd);
            if (sz[0] <= 0 || sz[1] <= 0) {
                continue;
            }
            anySize = true;
            float left = boardLeftAt(i);
            float top = boardTopAt(i);
            if (wx >= left && wx <= left + sz[0] && wy >= top && wy <= top + sz[1]) {
                return true;
            }
        }
        return !anySize;
    }

    /**
     * Default tap-to-move: with an expanded-stack piece selected, move only that piece;
     * otherwise move the entire stack at the selected piece's position.
     */
    private boolean moveSelectedToTap(float tapWx, float tapWy) {
        if (selected == null || map == null || module == null || pieces == null || !pieces.contains(selected)) {
            return false;
        }
        GPiece anchor = selected;
        boolean individual = isStackExpanded(anchor);
        List<GPiece> group = new ArrayList<GPiece>();
        List<float[]> bases = new ArrayList<float[]>();
        if (individual) {
            group.add(anchor);
            bases.add(new float[]{anchor.x, anchor.y});
        } else {
            for (GPiece q : pieces) {
                if (q != null && sameStackPos(anchor, q)) {
                    group.add(q);
                    bases.add(new float[]{q.x, q.y});
                }
            }
            if (group.isEmpty()) {
                group.add(anchor);
                bases.add(new float[]{anchor.x, anchor.y});
            }
        }
        for (int i = 0; i < group.size(); i++) {
            GPiece q = group.get(i);
            if (isMatPiece(q)) addMatCargoToGroup(q, group, bases);
        }
        float[] target = anchor.ignoresGrid()
            ? new float[]{tapWx, tapWy} : snapWorld(tapWx, tapWy);
        float deltaX = target[0] - anchor.x;
        float deltaY = target[1] - anchor.y;
        boolean changed = Math.abs(deltaX) > 0.001f || Math.abs(deltaY) > 0.001f;
        if (!changed) {
            return false;
        }
        String before = snapshotState();
        String oldLoc = map == null ? "" : counterDetailLocation(map, anchor.x, anchor.y);
        boolean autoMark = shouldAutoMarkMoved(map);
        if (individual && expandedStack != null) {
            expandedStack.order.remove(anchor);
            if (expandedStack.order.size() < 2) {
                expandedStack = null;
                expandedCollapseRect = null;
            }
        }
        for (int i = 0; i < group.size(); i++) {
            GPiece q = group.get(i);
            float[] base = i < bases.size() ? bases.get(i) : new float[]{q.x, q.y};
            float oldX = q.x;
            float oldY = q.y;
            q.x = base[0] + deltaX;
            q.y = base[1] + deltaY;
            if (autoMark) {
                for (Trait t : q.traits) {
                    if ("markmoved".equals(t.kind)) {
                        t.hasMoved = true;
                    }
                }
            }
            if (map != null && (Math.abs(oldX - q.x) > 0.001f || Math.abs(oldY - q.y) > 0.001f)) {
                q.recordTrailMove(map.name, oldX, oldY, map.name);
            }
        }
        afterMoveUpdateMats(group);
        if (map != null) {
            for (GPiece q : group) {
                if (q != null) settleDeckAfterMove(q, map);
            }
        }
        applyMapMoveKey(map, group);
        lastMovedPieces.clear();
        for (GPiece q : group) {
            if (q != null) lastMovedPieces.add(q);
        }
        if (map != null) {
            String newLoc = counterDetailLocation(map, anchor.x, anchor.y);
            if (!oldLoc.equals(newLoc)) {
                for (GPiece q : group) logMapMoveReport(map, q, oldLoc, newLoc, false);
            }
        }
        invalidate();
        pruneExpandedStack();
        commitUndo(before);
        if (listener != null) {
            listener.onSelectionChanged(selected);
        }
        return true;
    }

    private void captureDragGroup(GPiece p, boolean expandedPiece) {
        dragGroup.clear();
        dragGroupStart.clear();
        if (p == null) {
            return;
        }
        if (expandedPiece) {
            dragGroup.add(p);
            dragGroupStart.add(new float[]{p.x, p.y});
            if (isMatPiece(p)) addMatCargoToGroup(p, dragGroup, dragGroupStart);
            return;
        }
        for (GPiece q : pieces) {
            if (q != null && sameStackPos(p, q)) {
                dragGroup.add(q);
                dragGroupStart.add(new float[]{q.x, q.y});
            }
        }
        if (dragGroup.isEmpty()) {
            dragGroup.add(p);
            dragGroupStart.add(new float[]{p.x, p.y});
        }
        for (int i = 0; i < dragGroup.size(); i++) {
            GPiece q = dragGroup.get(i);
            if (isMatPiece(q)) addMatCargoToGroup(q, dragGroup, dragGroupStart);
        }
    }

    private void applyDragGroupOffsets() {
        if (dragFromExpanded || dragPiece == null || dragGroup.size() <= 1) {
            return;
        }
        float dx = dragPiece.x - dragStartX;
        float dy = dragPiece.y - dragStartY;
        for (int i = 0; i < dragGroup.size(); i++) {
            GPiece q = dragGroup.get(i);
            float[] base = i < dragGroupStart.size() ? dragGroupStart.get(i) : null;
            if (q == null || base == null) {
                continue;
            }
            q.x = base[0] + dx;
            q.y = base[1] + dy;
        }
    }

    private void restoreDragGroup() {
        for (int i = 0; i < dragGroup.size(); i++) {
            GPiece q = dragGroup.get(i);
            float[] base = i < dragGroupStart.size() ? dragGroupStart.get(i) : null;
            if (q != null && base != null) {
                q.x = base[0];
                q.y = base[1];
            }
        }
    }

    private static int chooseSample(float sc) {
        int sample = 1;
        if (sc <= 0f) {
            return 16;
        }
        double inv = 1.0 / sc;
        while (sample < 16 && sample * 2 <= inv) {
            sample *= 2;
        }
        return sample;
    }

    private void drawBoardTiles(Canvas canvas, String image, float boardLeft, float boardTop) {
        int[] sz = module.images.size(image);
        if (sz == null) {
            return;
        }
        int sample = chooseSample(scale);
        int tile = 1024;
        float worldLeft = screenToWorldX(0f) - boardLeft;
        float worldRight = screenToWorldX(getWidth()) - boardLeft;
        float worldTop = screenToWorldY(0f) - boardTop;
        float worldBottom = screenToWorldY(getHeight()) - boardTop;
        int tx0 = Math.max(0, (int) Math.floor(worldLeft / tile));
        int tx1 = Math.min((sz[0] - 1) / tile, (int) Math.floor(worldRight / tile));
        int ty0 = Math.max(0, (int) Math.floor(worldTop / tile));
        int ty1 = Math.min((sz[1] - 1) / tile, (int) Math.floor(worldBottom / tile));
        for (int ty = ty0; ty <= ty1; ty++) {
            for (int tx = tx0; tx <= tx1; tx++) {
                Bitmap tb = module.images.getTile(image, tx, ty, tile, tile, sample);
                if (tb == null) {
                    continue;
                }
                int srcLeft = tx * tile;
                int srcTop = ty * tile;
                int srcW = Math.min(tile, sz[0] - srcLeft);
                int srcH = Math.min(tile, sz[1] - srcTop);
                float dl = boardLeft + srcLeft;
                float dt = boardTop + srcTop;
                canvas.drawBitmap(tb, null, new RectF(dl, dt, dl + srcW, dt + srcH), boardPaint);
            }
        }
    }

    /** While true the view draws only its background; used during off-thread game setup. */
    public void setSuspendDraw(boolean suspend) {
        suspendDraw = suspend;
        if (!suspend) invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int saveCount = canvas.save();
        try {
            onDrawImpl(canvas);
        } catch (Throwable t) {
            Log.w(TAG, "onDraw failed", t);
        } finally {
            canvas.restoreToCount(saveCount);
        }
    }

    private void onDrawImpl(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(map == null ? 0xFFE9E9E9 : map.backgroundColor);
        if (suspendDraw) {
            return;
        }
        if (module == null || map == null) {
            return;
        }
        if (initialFitPending) {
            fitToScreen();
        }
        syncSelectedFlags();
        canvas.save();
        canvas.translate(tx, ty);
        canvas.scale(scale, scale);
        if (map.viewsEnabled && !map.ocsViews.isEmpty()) {
            int vi = map.ocsActiveView;
            if (vi < 0 || vi >= map.ocsViews.size()) vi = 0;
            VmodModule.MapDef.OcsView av = map.ocsViews.get(vi);
            if (av != null && av.hasHere && av.w > 0 && av.h > 0) {
                canvas.clipRect(av.x, av.y, av.x + av.w, av.y + av.h);
            }
        }
        for (int i = 0; i < map.boards.size(); i++) {
            VmodModule.BoardDef bd = map.boards.get(i);
            float left = boardLeftAt(i);
            float top = boardTopAt(i);
            float[] bsz = boardSize(bd);
            float bw = bsz[0], bh = bsz[1];
            if (bw <= 0f && bh <= 0f) continue;
            if (module.images.isLarge(bd.image)) {
                if (scale < 0.45f) {
                    int sample = Math.max(4, chooseSample(scale));
                    Bitmap b = module.images.getDownsampled(bd.image, sample);
                    int[] sz = module.images.size(bd.image);
                    if (b != null && sz != null) {
                        drawBoardBitmap(canvas, b, new RectF(left, top, left + sz[0], top + sz[1]), bd);
                    }
                } else {
                    if (isBoardReversed(bd) && bw > 0f && bh > 0f) {
                        canvas.save();
                        canvas.rotate(180f, left + bw / 2f, top + bh / 2f);
                        drawBoardTiles(canvas, bd.image, left, top);
                        canvas.restore();
                    } else {
                        drawBoardTiles(canvas, bd.image, left, top);
                    }
                }
            } else {
                Bitmap b = module.images.get(bd.image);
                if (b != null) {
                    float dw = bw > 0 ? bw : b.getWidth();
                    float dh = bh > 0 ? bh : b.getHeight();
                    drawBoardBitmap(canvas, b, new RectF(left, top, left + dw, top + dh), bd);
                }
            }
        }
        // Zone highlighting is drawn over the board images and under grid numbers/counters.
        if (module != null) drawSetupBoardLines(canvas, map, scale);
        {
            for (int bi = 0; bi < map.boards.size(); bi++) {
                VmodModule.BoardDef bd = map.boards.get(bi);
                drawZoneHighlights(canvas, map, scale, boardLeftAt(bi), boardTopAt(bi), bd);
            }
        }
        drawMapShaders(canvas, map, scale, pieces, false);
        drawGridNumbering(canvas, map, scale,
            screenToWorldX(0), screenToWorldY(0), screenToWorldX(getWidth()), screenToWorldY(getHeight()));
        if (piecesVisible) {
        if (module != null && module.ocs.present) module.ocs.applyVisibility(map, pieces, true);
        piecePaint.setAlpha(losPieceOpacityAlpha(map));
        if (module != null && module.ocs.present) drawOcsZones(canvas, map, pieces);
        drawDeckBases(canvas);
        List<float[]> expCenters = expandedStack != null ? computeExpandedCenters(expandedStack) : null;
        List<GPiece> drawOrder = orderedPiecesForMap(map, pieces);
        for (GPiece p : drawOrder) {
            if (p == selected) {
                continue;
            }
            if (expandedStack != null && expandedStack.order.contains(p)) {
                continue;
            }
            p.draw(canvas, piecePaint);
            if (map != null && map.highlightLastMoved && lastMovedPieces.contains(p) && p != selected) {
                drawPieceHighlight(canvas, p, map.highlightLastMovedColor, map.highlightLastMovedThickness, scale);
            }
        }
        if (expandedStack != null && expCenters != null) {
            for (int i = 0; i < expandedStack.order.size() && i < expCenters.size(); i++) {
                GPiece p = expandedStack.order.get(i);
                if (p == selected) {
                    continue;
                }
                float[] c = expCenters.get(i);
                canvas.save();
                canvas.translate(c[0] - p.x, c[1] - p.y);
                p.draw(canvas, piecePaint);
                canvas.restore();
            }
        }
        if (selected != null && pieces != null && pieces.contains(selected)) {
            float[] sc = null;
            if (expandedStack != null && expCenters != null) {
                int si = expandedStack.order.indexOf(selected);
                if (si >= 0 && si < expCenters.size()) {
                    sc = expCenters.get(si);
                }
            }
            if (sc != null) {
                canvas.save();
                canvas.translate(sc[0] - selected.x, sc[1] - selected.y);
            }
            selected.draw(canvas, piecePaint);
            RectF r = selected.bounds();
            float m = Math.max(1f, map == null ? 2 : map.selectionThickness) / Math.max(0.05f, scale);
            r.inset(-m, -m);
            selPaint.setStyle(Paint.Style.STROKE);
            selPaint.setStrokeWidth(Math.max(1f, (map == null ? 2 : map.selectionThickness) + 0.5f) / scale);
            selPaint.setColor(map == null ? 0xFFFFD54F : map.selectionColor);
            float rr = outlineCorner(r, 8f / scale);
            canvas.drawRoundRect(r, rr, rr, selPaint);
            if (map != null) drawSelectionHighlighters(canvas, selected, map, scale);
            if (sc != null) {
                canvas.restore();
            }
        }
        piecePaint.setAlpha(255);
        drawDeckCovers(canvas);
        }
        drawMapShaders(canvas, map, scale, pieces, true);
        canvas.restore();
        if (piecesVisible) drawStackBadges(canvas);
        drawScrollbars(canvas);
        drawMapWindows(canvas);
        drawCounterDetail(canvas);
        drawLosThread(canvas);
        drawFlares(canvas);
        drawFlightRange(canvas);
        drawMapHighlight(canvas);
        drawChartWindows(canvas);
    }

    /** OCS DragHandlerReplace drag cursor number (flight range to nearest entrypoint). */
    private void drawFlightRange(Canvas canvas) {
        if (flightInfo == null || flightRangeText == null || flightRangeText.isEmpty()) return;
        if (mode != 2 || dragPiece == null || !dragStarted) return;
        float dens = getResources().getDisplayMetrics().density;
        TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextSize(14f * dens);
        tp.setTypeface(Typeface.DEFAULT_BOLD);
        tp.setTextAlign(Paint.Align.CENTER);
        float w = Math.max(28f * dens, tp.measureText(flightRangeText) + 12f * dens);
        float h = 22f * dens;
        float cx = Math.min(getWidth() - w / 2f, Math.max(w / 2f, flightScreenX));
        float cy = Math.min(getHeight() - h, Math.max(h, flightScreenY - 34f * dens));
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(0xE6FFFFFF);
        bg.setStyle(Paint.Style.FILL);
        canvas.drawRoundRect(cx - w / 2f, cy - h, cx + w / 2f, cy, 5f * dens, 5f * dens, bg);
        Paint bd = new Paint(Paint.ANTI_ALIAS_FLAG);
        bd.setColor(0xFF1C3B63);
        bd.setStyle(Paint.Style.STROKE);
        bd.setStrokeWidth(1.5f * dens);
        canvas.drawRoundRect(cx - w / 2f, cy - h, cx + w / 2f, cy, 5f * dens, 5f * dens, bd);
        tp.setColor(0xFF1C3B63);
        Paint.FontMetrics fm = tp.getFontMetrics();
        canvas.drawText(flightRangeText, cx, cy - (h + fm.ascent + fm.descent) / 2f, tp);
    }

    public void setPiecesVisible(boolean visible) {
        piecesVisible = visible;
        invalidate();
    }

    public boolean isPiecesVisible() {
        return piecesVisible;
    }

    /** Set an absolute zoom scale about the centre of the viewport. */
    public void setZoomLevel(float newScale) {
        if (newScale <= 0f || Float.isNaN(newScale)) return;
        int w = getWidth();
        int h = getHeight();
        float cx = w > 0 ? screenToWorldX(w / 2f) : 0f;
        float cy = h > 0 ? screenToWorldY(h / 2f) : 0f;
        float old = scale;
        scale = Math.max(0.03f, Math.min(16f, newScale));
        fitMode = false;
        if (w > 0 && h > 0 && old > 0f) {
            tx = w / 2f - cx * scale;
            ty = h / 2f - cy * scale;
        }
        invalidate();
    }

    private static int parseRgbColor(String s, int def) {
        if (s == null) return def;
        String[] p = s.trim().split(",");
        if (p.length >= 3) {
            try {
                int r = Integer.parseInt(p[0].trim());
                int g = Integer.parseInt(p[1].trim());
                int b = Integer.parseInt(p[2].trim());
                return 0xFF000000 | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
            } catch (Exception ignored) {
            }
        }
        return def;
    }

    private RectF deckRect(ContainerInfo c, VmodModule.DrawPileDef dp) {
        float w = dp != null ? dp.width : 0f;
        float h = dp != null ? dp.height : 0f;
        if (w < 12f) w = 70f;
        if (h < 12f) h = 70f;
        return new RectF(c.x - w / 2f, c.y - h / 2f, c.x + w / 2f, c.y + h / 2f);
    }

    /**
     * Deck footprint used for drawing and hit testing. VASSAL Deck.boundingBox follows
     * the top card's actual shape when the deck is non-empty; DrawPile width/height is
     * only the empty-deck fallback (EAK cards are 363x511 while the configured deck
     * footprint is 251x335).
     */
    private RectF deckVisualRect(ContainerInfo c, VmodModule.DrawPileDef dp) {
        RectF r = deckRect(c, dp);
        if (c != null && c.children != null && !c.children.isEmpty()) {
            GPiece top = onlineFindPieceById(c.children.get(c.children.size() - 1));
            if (top != null) {
                RectF tb = top.bounds();
                float w = Math.max(12f, tb.width());
                float h = Math.max(12f, tb.height());
                r.set(c.x - w / 2f, c.y - h / 2f, c.x + w / 2f, c.y + h / 2f);
            }
        }
        return r;
    }

    private void drawDeckBases(Canvas canvas) {
        if (map == null || module == null) return;
        for (ContainerInfo c : restoreContainers.values()) {
            if (c == null || !c.deck) continue;
            if (c.map == null || !c.map.equals(map.name)) continue;
            VmodModule.DrawPileDef dp = deckConfigFor(c);
            if (dp != null && !dp.drawOutline) continue;
            RectF r = deckVisualRect(c, dp);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.5f / Math.max(0.05f, scale));
            p.setColor(dp == null ? 0xFF333333 : parseRgbColor(dp.outlineColor, 0xFF333333));
            canvas.drawRoundRect(r, 4f, 4f, p);
        }
    }

    private void drawDeckCovers(Canvas canvas) {
        drawDeckCoversFor(canvas, map == null ? null : map.name);
    }

    private void drawDeckCoversFor(Canvas canvas, String mapName) {
        if (mapName == null || module == null) return;
        for (ContainerInfo c : restoreContainers.values()) {
            if (c == null || !c.deck) continue;
            if (c.map == null || !c.map.equals(mapName)) continue;
            VmodModule.DrawPileDef dp = deckConfigFor(c);
            boolean accessible = deckAccessible(c, dp);
            if (!accessible || (c.faceDown && !c.children.isEmpty())) {
                RectF r = deckVisualRect(c, dp);
                Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
                fill.setColor(accessible ? 0xE61F3A5F : 0xE63A1F1F);
                canvas.drawRoundRect(r, 5f, 5f, fill);
                Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
                border.setStyle(Paint.Style.STROKE);
                border.setStrokeWidth(2f);
                border.setColor(accessible ? 0xFFD8E6F5 : 0xFFE0B0B0);
                canvas.drawRoundRect(r, 5f, 5f, border);
                String text = accessible
                    ? ((dp == null || dp.name == null || dp.name.isEmpty() ? "牌堆" : dp.displayName())
                        + " × " + c.children.size())
                    : "?";
                Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
                tp.setColor(0xFFFFFFFF);
                tp.setTextAlign(Paint.Align.CENTER);
                tp.setTextSize(Math.max(9f, Math.min(r.width(), r.height()) * 0.16f));
                float maxW = Math.max(12f, r.width() - 12f);
                String drawText = text;
                if (tp.measureText(drawText) > maxW) {
                    float ts = tp.getTextSize();
                    while (ts > 8f && tp.measureText(drawText) > maxW) {
                        ts -= 1f;
                        tp.setTextSize(ts);
                    }
                    if (tp.measureText(drawText) > maxW) {
                        String ell = "…";
                        while (drawText.length() > 1 && tp.measureText(drawText + ell) > maxW) {
                            drawText = drawText.substring(0, drawText.length() - 1);
                        }
                        drawText = drawText + ell;
                    }
                }
                Paint.FontMetrics fm = tp.getFontMetrics();
                canvas.drawText(drawText, r.centerX(), r.centerY() - (fm.ascent + fm.descent) / 2f, tp);
            }
        }
    }

    private void autoPanForDrag(float cx, float cy) {
        float dens = getResources().getDisplayMetrics().density;
        float edge = 38f * dens;
        float maxSpeed = 8f * dens;
        float panX = 0f;
        float panY = 0f;
        int w = getWidth();
        int h = getHeight();
        if (cx < edge) {
            panX = maxSpeed * (edge - cx) / edge;
        } else if (cx > w - edge) {
            panX = -maxSpeed * (cx - (w - edge)) / edge;
        }
        if (cy < edge) {
            panY = maxSpeed * (edge - cy) / edge;
        } else if (cy > h - edge) {
            panY = -maxSpeed * (cy - (h - edge)) / edge;
        }
        if (panX != 0f || panY != 0f) {
            fitMode = false;
            tx += Math.max(-maxSpeed, Math.min(maxSpeed, panX));
            ty += Math.max(-maxSpeed, Math.min(maxSpeed, panY));
        }
    }

    private static float focusX(MotionEvent e) {
        float sum = 0f;
        for (int i = 0; i < e.getPointerCount(); i++) {
            sum += e.getX(i);
        }
        return sum / e.getPointerCount();
    }

    private static float focusY(MotionEvent e) {
        float sum = 0f;
        for (int i = 0; i < e.getPointerCount(); i++) {
            sum += e.getY(i);
        }
        return sum / e.getPointerCount();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        boolean orientationChanged = oldw > 0 && oldh > 0 && ((w > h) != (oldw > oldh));
        if (initialFitPending || fitMode || orientationChanged) {
            fitToScreen();
        }
        for (MapWindow mw : mapWindows) {
            computeMapWindowLayout(mw);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (suspendDraw) {
            return false;
        }
        if (handleChartWindowTouch(event)) {
            return true;
        }
        if (handleLosTouch(event)) {
            return true;
        }
        if (handleMapWindowTouch(event)) {
            return true;
        }
        if (handleScrollbarTouch(event)) {
            return true;
        }
        scaleDetector.onTouchEvent(event);
        gestureDetector.onTouchEvent(event);
        int action = event.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN: {
                downX = lastX = event.getX();
                downY = lastY = event.getY();
                movedDuringGesture = false;
                lastFocusSet = false;
                float wx = screenToWorldX(downX);
                float wy = screenToWorldY(downY);
                GPiece p = findPiece(wx, wy);
                dragStarted = false;
                dragBefore = null;
                dragFromExpanded = false;
                dragPrevExpanded = null;
                dragGroup.clear();
                dragGroupStart.clear();
                flightInfo = null;
                flightRangeText = "";
                if (p != null && p.canDrag(selected == p)) {
                    mode = 2;
                    dragPiece = p;
                    float[] vp = expandedVisualPos(p);
                    if (vp != null) {
                        dragFromExpanded = true;
                        dragVisualX = vp[0];
                        dragVisualY = vp[1];
                        dragOffX = wx - vp[0];
                        dragOffY = wy - vp[1];
                    } else {
                        dragOffX = wx - p.x;
                        dragOffY = wy - p.y;
                    }
                    dragStartX = p.x;
                    dragStartY = p.y;
                    captureDragGroup(p, dragFromExpanded);
                } else if (p != null) {
                    mode = 0;
                    dragPiece = null;
                } else {
                    mode = 1;
                    dragPiece = null;
                }
                break;
            }
            case MotionEvent.ACTION_POINTER_DOWN:
                if (mode == 2 && dragPiece != null && dragStarted) {
                    if (dragFromExpanded && dragPrevExpanded != null) {
                        expandedStack = dragPrevExpanded;
                    }
                    restoreDragGroup();
                    invalidate();
                }
                dragGroup.clear();
                dragGroupStart.clear();
                dragPrevExpanded = null;
                dragFromExpanded = false;
                dragStarted = false;
                dragBefore = null;
                dragPiece = null;
                mode = 3;
                movedDuringGesture = true;
                lastFocusX = focusX(event);
                lastFocusY = focusY(event);
                lastFocusSet = true;
                break;
            case MotionEvent.ACTION_MOVE:
                if (event.getPointerCount() >= 2) {
                    float fx = focusX(event);
                    float fy = focusY(event);
                    if (lastFocusSet) {
                        fitMode = false;
                        tx += fx - lastFocusX;
                        ty += fy - lastFocusY;
                        invalidate();
                    }
                    lastFocusX = fx;
                    lastFocusY = fy;
                    lastFocusSet = true;
                    movedDuringGesture = true;
                } else {
                    lastFocusSet = false;
                    float cx = event.getX();
                    float cy = event.getY();
                    float dx = cx - lastX;
                    float dy = cy - lastY;
                    lastX = cx;
                    lastY = cy;
                    if (!movedDuringGesture && (Math.abs(cx - downX) > touchSlop || Math.abs(cy - downY) > touchSlop)) {
                        movedDuringGesture = true;
                        if (mode == 2 && dragPiece != null) {
                            dragStarted = true;
                            dragBefore = snapshotState();
                            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                            if (dragFromExpanded && expandedStack != null
                                && expandedStack.order.contains(dragPiece)) {
                                dragPrevExpanded = new ExpandedStack(expandedStack.anchorX,
                                    expandedStack.anchorY, new ArrayList<GPiece>(expandedStack.order));
                                expandedStack.order.remove(dragPiece);
                                if (expandedStack.order.size() < 2) {
                                    expandedStack = null;
                                    expandedCollapseRect = null;
                                }
                                dragPiece.x = dragVisualX;
                                dragPiece.y = dragVisualY;
                            }
                            if (module != null && module.ocs.present) {
                                List<GPiece> fg = dragGroup.isEmpty()
                                    ? java.util.Collections.singletonList(dragPiece)
                                    : new ArrayList<>(dragGroup);
                                flightInfo = module.ocs.beginFlight(dragPiece, fg, allPiecesUnique());
                                if (flightInfo != null) {
                                    flightRangeText = String.valueOf(module.ocs.flightRange(flightInfo, dragPiece.x, dragPiece.y));
                                    flightScreenX = cx; flightScreenY = cy;
                                }
                            }
                            select(dragPiece);
                        }
                    }
                    if (movedDuringGesture) {
                        if (mode == 2 && dragPiece != null && dragStarted) {
                            autoPanForDrag(cx, cy);
                            dragPiece.x = screenToWorldX(cx) - dragOffX;
                            dragPiece.y = screenToWorldY(cy) - dragOffY;
                            applyDragGroupOffsets();
                            if (flightInfo != null && module != null && module.ocs.present) {
                                flightScreenX = cx; flightScreenY = cy;
                                flightRangeText = String.valueOf(module.ocs.flightRange(flightInfo, dragPiece.x, dragPiece.y));
                            }
                            invalidate();
                        } else if (mode == 1) {
                            fitMode = false;
                            tx += dx;
                            ty += dy;
                            invalidate();
                        }
                    }
                }
                break;
            case MotionEvent.ACTION_POINTER_UP:
                lastFocusSet = false;
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (mode == 2 && dragPiece != null && dragStarted) {
                    if (action == MotionEvent.ACTION_UP) {
                        float oldX = dragPiece.x;
                        float oldY = dragPiece.y;
                        float[] sn = dragPiece.ignoresGrid() ? new float[]{oldX, oldY} : snapWorld(oldX, oldY);
                        float snapDx = sn[0] - oldX;
                        float snapDy = sn[1] - oldY;
                        if (snapDx != 0f || snapDy != 0f) {
                            dragPiece.x = sn[0];
                            dragPiece.y = sn[1];
                            if (!dragFromExpanded && dragGroup.size() > 1) {
                                for (GPiece q : dragGroup) {
                                    if (q != null && q != dragPiece) {
                                        q.x += snapDx;
                                        q.y += snapDy;
                                    }
                                }
                            }
                            Log.d(TAG, "snap piece (" + oldX + "," + oldY + ") -> (" + sn[0] + "," + sn[1] + ")");
                        }
                        int groupCount = dragGroup.isEmpty() ? 1 : dragGroup.size();
                        boolean autoMark = shouldAutoMarkMoved(map);
                        String dragOldLoc = map == null ? "" : counterDetailLocation(map, dragStartX, dragStartY);
                        for (int gi = 0; gi < groupCount; gi++) {
                            GPiece q = dragGroup.isEmpty() ? dragPiece : dragGroup.get(gi);
                            if (q == null) {
                                continue;
                            }
                            if (autoMark) {
                                for (Trait t : q.traits) {
                                    if ("markmoved".equals(t.kind)) {
                                        t.hasMoved = true;
                                    }
                                }
                            }
                            float bx = dragStartX;
                            float by = dragStartY;
                            if (!dragGroup.isEmpty() && gi < dragGroupStart.size()) {
                                float[] base = dragGroupStart.get(gi);
                                bx = base[0];
                                by = base[1];
                            }
                            boolean moved = map != null && (Math.abs(bx - q.x) > 0.001f || Math.abs(by - q.y) > 0.001f);
                            if (moved) {
                                settleDeckAfterMove(q, map);
                                q.recordTrailMove(map.name, bx, by, map.name);
                                String newLoc = counterDetailLocation(map, q.x, q.y);
                                if (!dragOldLoc.equals(newLoc)) logMapMoveReport(map, q, dragOldLoc, newLoc, false);
                            }
                        }
                        if (map != null) {
                            List<GPiece> movedDrag = dragGroup.isEmpty()
                                ? (dragPiece == null ? new ArrayList<GPiece>()
                                    : java.util.Collections.singletonList(dragPiece))
                                : new ArrayList<GPiece>(dragGroup);
                            afterMoveUpdateMats(movedDrag);
                            applyMapMoveKey(map, movedDrag);
                        }
                        lastMovedPieces.clear();
                        if (dragGroup.isEmpty()) {
                            if (dragPiece != null) lastMovedPieces.add(dragPiece);
                        } else {
                            for (GPiece q : dragGroup) if (q != null) lastMovedPieces.add(q);
                        }
                        invalidate();
                        commitUndo(dragBefore);
                        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                        if (dragFromExpanded && dragPrevExpanded != null
                            && Math.abs(dragPiece.x - dragPrevExpanded.anchorX) <= STACK_EPS
                            && Math.abs(dragPiece.y - dragPrevExpanded.anchorY) <= STACK_EPS) {
                            expandedStack = dragPrevExpanded;
                        }
                        pruneExpandedStack();
                        if (listener != null) {
                            listener.onSelectionChanged(selected);
                        }
                    } else {
                        if (dragFromExpanded && dragPrevExpanded != null) {
                            expandedStack = dragPrevExpanded;
                        }
                        restoreDragGroup();
                        invalidate();
                    }
                }
                dragGroup.clear();
                dragGroupStart.clear();
                dragStarted = false;
                dragBefore = null;
                dragPiece = null;
                dragPrevExpanded = null;
                dragFromExpanded = false;
                flightInfo = null;
                flightRangeText = "";
                mode = 0;
                invalidate();
                lastFocusSet = false;
                break;
            default:
                break;
        }
        return true;
    }

    public GPiece addPieceFromDef(String defText, String entryName) {
        if (module == null || map == null) {
            return null;
        }
        float wx = screenToWorldX(getWidth() / 2f);
        float wy = screenToWorldY(getHeight() / 2f);
        if (hasGridSnap()) {
            float[] sn = snapWorld(wx, wy);
            wx = sn[0];
            wy = sn[1];
        } else {
            int tries = 0;
            while (tries < 12) {
                boolean clash = false;
                for (GPiece p : pieces) {
                    if (Math.abs(p.x - wx) < 12f && Math.abs(p.y - wy) < 12f) {
                        clash = true;
                        break;
                    }
                }
                if (!clash) {
                    break;
                }
                wx += 26f / Math.max(0.1f, scale);
                wy += 26f / Math.max(0.1f, scale);
                tries++;
            }
        }
        return addPieceAt(defText, entryName, wx, wy);
    }

    public GPiece addPieceAt(String defText, String entryName, float wx, float wy) {
        if (module == null || map == null) {
            return null;
        }
        String before = undoBatchDepth > 0 ? null : snapshotState();
        List<Trait> traits = PieceDecoder.decode(module, defText);
        if (traits.isEmpty()) {
            return null;
        }
        GPiece p = new GPiece(module, defText, traits, wx, wy);
        p.entryName = entryName == null ? "" : entryName;
        pieces.add(p);
        autoAttachPieces(java.util.Collections.singletonList(p));
        if (isCargoPiece(p)) {
            updateCargoMat(p);
        }
        if (expandedStack != null && nearAnchor(expandedStack, p)) {
            expandedStack.order.add(p);
        }
        select(p);
        invalidate();
        commitUndo(before);
        if (map != null && autoReportEnabled && !map.suppressAuto
            && map.createFormat != null && !map.createFormat.trim().isEmpty()) {
            String loc = counterDetailLocation(map, p.x, p.y);
            String mapName = map.name == null ? "" : map.name;
            String s = map.createFormat.replace("$pieceName$", p.getName() == null ? "" : p.getName())
                .replace("$location$", loc).replace("$LocationName$", loc)
                .replace("$mapName$", mapName).replace("$MapName$", mapName)
                .replace("$playerName$", localPlayerName == null ? "" : localPlayerName)
                .replace("$PlayerName$", localPlayerName == null ? "" : localPlayerName)
                .replace("$playerSide$", localPlayerSide == null ? "" : localPlayerSide);
            s = formatText(s, p);
            s = formatWithGlobals(s);
            if (!s.trim().isEmpty()) addReportLog(s);
        }
        return p;
    }

    public boolean applyAction(GPiece p, GPiece.Action a) {
        if (p == null || a == null) {
            return false;
        }
        String before = snapshotState();
        boolean result = true;
        if (a.type == GPiece.ACT_KEY || (a.keyId != null && !a.keyId.isEmpty())) {
            if (a.trait != null && "locCommand".equals(a.trait.kind)) {
                a.trait.mlEvalName = a.locName;
                a.trait.mlEvalZone = a.locZone;
                a.trait.mlEvalBoard = a.locBoard;
                a.trait.mlEvalMap = a.locMap;
                a.trait.mlEvalX = a.locX;
                a.trait.mlEvalY = a.locY;
            }
            dispatchKey(p, a.keyId, 0);
            invalidate();
            if (ownerListFor(p) != null && isOnVisibleMap(p)) {
                selectByIdentity(p);
            } else if (!isOnVisibleMap(p)) {
                select(null);
            }
        } else if (a.type == GPiece.ACT_DELETE) {
            List<GPiece> owner = ownerListFor(p);
            if (owner != null) owner.remove(p);
            if (selected == p) {
                select(null);
            }
            invalidate();
        } else if (a.type == GPiece.ACT_CLONE) {
            GPiece c = p.cloneForBoard(26f, 26f);
            List<GPiece> owner = ownerListFor(p);
            (owner != null ? owner : pieces).add(c);
            select(c);
            invalidate();
        } else {
            result = p.apply(a);
            invalidate();
            if (result) {
                selectByIdentity(p);
            }
        }
        pruneExpandedStack();
        commitUndo(before);
        return result;
    }

    public void deleteSelected() {
        if (selected != null) {
            String before = snapshotState();
            List<GPiece> owner = ownerListFor(selected);
            if (owner != null) owner.remove(selected);
            pruneTraitRefs(selected.vassalId);
            select(null);
            invalidate();
            pruneExpandedStack();
            commitUndo(before);
        }
    }

    public boolean hasGridSnap() {
        if (map == null) {
            return false;
        }
        for (VmodModule.BoardDef bd : map.boards) {
            if (bd.backgroundGrid != null && bd.backgroundGrid.hasGrid()) {
                return true;
            }
            for (GridArea z : bd.zones) {
                if (z.hasGrid()) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Snap a world-space point using the current map's Zone/HexGrid/RegionGrid rules. */
    public float[] snapWorld(float wx, float wy) {
        if (module == null || map == null) {
            return new float[]{wx, wy};
        }
        for (int i = 0; i < map.boards.size(); i++) {
            VmodModule.BoardDef bd = map.boards.get(i);
            float left = boardLeftAt(i);
            float top = boardTopAt(i);
            float[] bsz = boardSize(bd);
            float[] gl = boardWorldToGrid(bd, left, top, bsz[0], bsz[1], wx, wy);
            for (GridArea z : bd.zones) {
                if (z.hasGrid() && z.containsPoint(gl[0], gl[1])) {
                    float[] s = GridSnap.snapArea(z, gl[0], gl[1]);
                    if (s != null) {
                        return boardGridToWorld(bd, left, top, bsz[0], bsz[1], s[0], s[1]);
                    }
                }
            }
        }
        for (int i = 0; i < map.boards.size(); i++) {
            VmodModule.BoardDef bd = map.boards.get(i);
            if (bd.backgroundGrid != null && bd.backgroundGrid.hasGrid()) {
                float left = boardLeftAt(i);
                float top = boardTopAt(i);
                float[] bsz = boardSize(bd);
                float[] gl = boardWorldToGrid(bd, left, top, bsz[0], bsz[1], wx, wy);
                float[] s = GridSnap.snapArea(bd.backgroundGrid, gl[0], gl[1]);
                if (s != null) {
                    return boardGridToWorld(bd, left, top, bsz[0], bsz[1], s[0], s[1]);
                }
            }
        }
        return new float[]{wx, wy};
    }

    private static final float STACK_EPS = 2.5f;

    private static boolean sameStackPos(GPiece a, GPiece b) {
        return Math.abs(a.x - b.x) <= STACK_EPS && Math.abs(a.y - b.y) <= STACK_EPS;
    }

    public int stackCount(GPiece p) {
        if (p == null) {
            return 0;
        }
        int n = 0;
        for (GPiece q : pieces) {
            if (sameStackPos(p, q)) {
                n++;
            }
        }
        return n;
    }

    private void clearExpansion() {
        expandedStack = null;
        expandedCollapseRect = null;
        dragPrevExpanded = null;
        dragFromExpanded = false;
    }

    public boolean isStackExpanded(GPiece p) {
        return expandedStack != null && p != null && expandedStack.order.contains(p);
    }

    private static boolean nearAnchor(ExpandedStack es, GPiece p) {
        return es != null && p != null
            && Math.abs(p.x - es.anchorX) <= STACK_EPS && Math.abs(p.y - es.anchorY) <= STACK_EPS;
    }

    private void expandStack(GPiece p) {
        if (p == null || module == null) {
            return;
        }
        List<GPiece> group = new ArrayList<GPiece>();
        for (GPiece q : pieces) {
            if (q != null && sameStackPos(p, q)) {
                group.add(q);
            }
        }
        if (group.size() < 2) {
            return;
        }
        expandedCollapseRect = null;
        expandedStack = new ExpandedStack(p.x, p.y, group);
        GPiece sel = null;
        for (int i = group.size() - 1; i >= 0; i--) {
            if (group.get(i).isSelectable()) {
                sel = group.get(i);
                break;
            }
        }
        selected = sel;
        invalidate();
        if (listener != null) {
            listener.onSelectionChanged(sel);
        }
    }

    private void collapseExpanded(boolean selectTop) {
        if (expandedStack == null) {
            return;
        }
        ExpandedStack es = expandedStack;
        expandedStack = null;
        expandedCollapseRect = null;
        GPiece sel = selected;
        if (selectTop) {
            sel = null;
            for (int i = es.order.size() - 1; i >= 0; i--) {
                GPiece p = es.order.get(i);
                if (p != null && p.isSelectable() && pieces.contains(p)) {
                    sel = p;
                    break;
                }
            }
        }
        if (sel != null && !pieces.contains(sel)) {
            sel = null;
        }
        selected = sel;
        invalidate();
        if (listener != null) {
            listener.onSelectionChanged(sel);
        }
    }

    public void collapseExpandedStack() {
        collapseExpanded(true);
    }

    /** VASSAL StackExpander-style inline toggle (double-tap / action bar button). */
    public void toggleStackExpansion(GPiece p) {
        if (p == null) {
            return;
        }
        if (isStackExpanded(p)) {
            collapseExpandedStack();
        } else if (stackCount(p) > 1) {
            expandStack(p);
        }
    }

    private void pruneExpandedStack() {
        if (expandedStack == null) {
            return;
        }
        List<GPiece> keep = new ArrayList<GPiece>();
        boolean changed = false;
        for (GPiece p : expandedStack.order) {
            if (p != null && pieces.contains(p) && nearAnchor(expandedStack, p)) {
                keep.add(p);
            } else {
                changed = true;
            }
        }
        if (keep.size() < 2) {
            expandedStack = null;
            expandedCollapseRect = null;
            if (selected != null && !pieces.contains(selected)) {
                selected = null;
            }
            if (listener != null) {
                listener.onSelectionChanged(selected);
            }
            return;
        }
        if (changed) {
            expandedStack.order.clear();
            expandedStack.order.addAll(keep);
            if (selected != null && !expandedStack.order.contains(selected) && !pieces.contains(selected)) {
                selected = null;
            }
            if (listener != null) {
                listener.onSelectionChanged(selected);
            }
        }
    }

    /** Compute VASSAL StackMetrics-style expanded centers (bottom -> top order). */
    private List<float[]> computeExpandedCenters(ExpandedStack es) {
        List<float[]> out = new ArrayList<float[]>();
        if (es == null || map == null) {
            return out;
        }
        // Match desktop StackMetrics.getContents exactly: exSepX/exSepY are
        // world-space offsets between consecutive pieces. Do not inflate them
        // with a fixed screen-dp minimum (that made OCS expanded stacks fan out
        // as wide as full counters instead of the desktop tight offset).
        float dx = map.exSepX;
        float dy = map.exSepY;
        float prevCX = es.anchorX;
        float prevCY = es.anchorY;
        RectF prevBounds = null;
        for (int i = 0; i < es.order.size(); i++) {
            GPiece p = es.order.get(i);
            if (p == null) {
                out.add(new float[]{prevCX, prevCY});
                continue;
            }
            RectF local = p.bounds();
            local.offset(-p.x, -p.y);
            float cx;
            float cy;
            if (i == 0) {
                cx = es.anchorX;
                cy = es.anchorY;
            } else {
                if (dx > 0f) {
                    cx = prevBounds.left + dx - local.left;
                } else if (dx < 0f) {
                    cx = prevBounds.left + prevBounds.width() - local.width() + dx - local.left;
                } else {
                    cx = prevCX;
                }
                if (dy > 0f) {
                    cy = prevBounds.top + prevBounds.height() - local.height() - local.top - dy;
                } else if (dy < 0f) {
                    cy = prevBounds.top - dy - local.top;
                } else {
                    cy = prevCY;
                }
            }
            RectF mb = new RectF(local);
            mb.offset(cx, cy);
            out.add(new float[]{cx, cy});
            prevCX = cx;
            prevCY = cy;
            prevBounds = mb;
        }
        return out;
    }

    private float[] expandedVisualPos(GPiece p) {
        if (expandedStack == null || p == null) {
            return null;
        }
        int idx = expandedStack.order.indexOf(p);
        if (idx < 0) {
            return null;
        }
        List<float[]> centers = computeExpandedCenters(expandedStack);
        return idx < centers.size() ? centers.get(idx) : null;
    }

    private static RectF shiftedBounds(GPiece p, float[] center) {
        RectF r = p.bounds();
        if (center != null) {
            r.offset(center[0] - p.x, center[1] - p.y);
        }
        return r;
    }

    public void cycleStack(GPiece p) {
        if (p == null || isStackExpanded(p)) {
            return;
        }
        List<GPiece> stack = new ArrayList<>();
        for (GPiece q : pieces) {
            if (sameStackPos(p, q)) {
                stack.add(q);
            }
        }
        if (stack.size() < 2) {
            return;
        }
        int idx = stack.indexOf(p);
        GPiece next = stack.get((idx + 1) % stack.size());
        bringToFront(next);
        select(next);
        invalidate();
    }

    /**
     * Desktop VASSAL StackMetrics stack-order controls (touch equivalent of the
     * Move Up / Move Down / Move to Top / Move to Bottom key commands).
     * Stack order is bottom -> top in the owning map's piece list.
     */
    public boolean moveStackTop(GPiece p) {
        return reorderStack(p, 3);
    }

    public boolean moveStackBottom(GPiece p) {
        return reorderStack(p, 0);
    }

    public boolean moveStackUp(GPiece p) {
        return reorderStack(p, 1);
    }

    public boolean moveStackDown(GPiece p) {
        return reorderStack(p, 2);
    }

    private boolean reorderStack(GPiece p, int op) {
        if (p == null || pieces == null) return false;
        List<GPiece> owner = ownerListFor(p);
        if (owner == null) return false;
        List<Integer> slots = new ArrayList<>();
        List<GPiece> group = new ArrayList<>();
        for (int i = 0; i < owner.size(); i++) {
            GPiece q = owner.get(i);
            if (q != null && sameStackPos(p, q)) {
                slots.add(i);
                group.add(q);
            }
        }
        if (group.size() < 2) return false;
        int idx = group.indexOf(p);
        int target;
        if (op == 3) target = group.size() - 1;
        else if (op == 0) target = 0;
        else if (op == 1) target = Math.min(group.size() - 1, idx + 1);
        else target = Math.max(0, idx - 1);
        if (target < 0 || target == idx) return false;
        String before = snapshotState();
        group.remove(idx);
        group.add(target, p);
        for (int k = 0; k < slots.size(); k++) {
            owner.set(slots.get(k), group.get(k));
        }
        if (expandedStack != null && expandedStack.order.contains(p)) {
            expandedStack.order.clear();
            expandedStack.order.addAll(group);
        }
        commitUndo(before);
        // Keep the same piece selected without bringToFront(), otherwise moving
        // it down/bottom would immediately snap it back to the top.
        selectByIdentity(p);
        invalidate();
        if (listener != null) listener.onSelectionChanged(p);
        return true;
    }

    private RectF stackBadgeRect(GPiece p, int n, float dens) {
        RectF b = p.bounds();
        float minPx = 14f * dens;
        if (b.width() * scale < minPx || b.height() * scale < minPx) {
            return null;
        }
        badgeText.setTextSize(11f * dens);
        float padH = 5f * dens;
        float h = 18f * dens;
        float sx = b.right * scale + tx;
        float sy = b.top * scale + ty;
        String label = String.valueOf(n);
        float tw = badgeText.measureText(label);
        float w = Math.max(h, tw + 2f * padH);
        float left = sx - w * 0.35f;
        float topY = sy - h * 0.65f;
        if (left > getWidth() || topY > getHeight() || left + w < 0 || topY + h < 0) {
            return null;
        }
        return new RectF(left, topY, left + w, topY + h);
    }

    private boolean cycleStackAtScreen(float sx, float sy) {
        if (map == null || pieces.size() < 2) {
            return false;
        }
        float dens = getResources().getDisplayMetrics().density;
        for (int i = pieces.size() - 1; i >= 0; i--) {
            GPiece p = pieces.get(i);
            if (expandedStack != null && expandedStack.order.contains(p)) {
                continue;
            }
            boolean top = true;
            for (int j = i + 1; j < pieces.size(); j++) {
                if (sameStackPos(p, pieces.get(j))) {
                    top = false;
                    break;
                }
            }
            if (!top) {
                continue;
            }
            int n = 1;
            for (int j = 0; j < pieces.size(); j++) {
                if (j != i && sameStackPos(p, pieces.get(j))) {
                    n++;
                }
            }
            if (n < 2) {
                continue;
            }
            RectF br = stackBadgeRect(p, n, dens);
            if (br == null) {
                continue;
            }
            float margin = 4f * dens;
            br.inset(-margin, -margin);
            if (br.contains(sx, sy)) {
                cycleStack(p);
                return true;
            }
        }
        return false;
    }

    private void drawStackBadges(Canvas canvas) {
        if (pieces.isEmpty()) {
            return;
        }
        float dens = getResources().getDisplayMetrics().density;
        float h = 18f * dens;
        float r = 7f * dens;
        for (int i = 0; i < pieces.size(); i++) {
            GPiece p = pieces.get(i);
            if (expandedStack != null && expandedStack.order.contains(p)) {
                continue;
            }
            boolean top = true;
            for (int j = i + 1; j < pieces.size(); j++) {
                if (sameStackPos(p, pieces.get(j))) {
                    top = false;
                    break;
                }
            }
            if (!top) {
                continue;
            }
            int n = 1;
            for (int j = 0; j < pieces.size(); j++) {
                if (j != i && sameStackPos(p, pieces.get(j))) {
                    n++;
                }
            }
            if (n < 2) {
                continue;
            }
            RectF br = stackBadgeRect(p, n, dens);
            if (br == null) {
                continue;
            }
            canvas.drawRoundRect(br, r, r, badgeBg);
            float baseline = br.top + h / 2f - (badgeText.descent() + badgeText.ascent()) / 2f;
            canvas.drawText(String.valueOf(n), br.centerX(), baseline, badgeText);
        }
        drawExpandedCollapseBadge(canvas);
    }

    private void drawExpandedCollapseBadge(Canvas canvas) {
        if (expandedStack == null || map == null || expandedStack.order.isEmpty()) {
            expandedCollapseRect = null;
            return;
        }
        List<float[]> centers = computeExpandedCenters(expandedStack);
        int idx = expandedStack.order.size() - 1;
        if (idx < 0 || idx >= centers.size()) {
            expandedCollapseRect = null;
            return;
        }
        GPiece top = expandedStack.order.get(idx);
        RectF b = shiftedBounds(top, centers.get(idx));
        float dens = getResources().getDisplayMetrics().density;
        badgeText.setTextSize(10f * dens);
        String label = "收起";
        float padH = 4f * dens;
        float h = 17f * dens;
        float tw = badgeText.measureText(label);
        float w = Math.max(h, tw + 2f * padH);
        float sx = b.right * scale + tx;
        float sy = b.top * scale + ty;
        float left = sx + 4f * dens;
        float topY = sy - h * 0.5f;
        if (left + w > getWidth() - 2f * dens) {
            left = b.left * scale + tx - w - 4f * dens;
        }
        if (left < 2f * dens) left = 2f * dens;
        if (topY < 2f * dens) topY = 2f * dens;
        if (topY + h > getHeight() - 2f * dens) topY = getHeight() - 2f * dens - h;
        if (left > getWidth() || left + w < 0 || topY > getHeight() || topY + h < 0) {
            expandedCollapseRect = null;
            return;
        }
        RectF r = new RectF(left, topY, left + w, topY + h);
        expandedCollapseRect = r;
        canvas.drawRoundRect(r, 8f * dens, 8f * dens, badgeBg);
        float baseline = r.top + h / 2f - (badgeText.descent() + badgeText.ascent()) / 2f;
        canvas.drawText(label, r.centerX(), baseline, badgeText);
    }

    // ------------------------------------------------------------------
    // GlobalMap overview helpers
    // ------------------------------------------------------------------

    public float[] mapWorldSize(VmodModule.MapDef md) {
        if (module == null || md == null) return new float[]{mapW, mapH};
        if (md == map) return new float[]{mapW, mapH};
        float[] total = new float[2];
        layoutBoards(md, total);
        return new float[]{Math.max(1f, total[0] + Math.max(0, md.edgeWidth)),
            Math.max(1f, total[1] + Math.max(0, md.edgeHeight))};
    }

    public List<GPiece> piecesForOverview(VmodModule.MapDef md) {
        if (md == null) return new ArrayList<>();
        if (md == map) return pieces == null ? new ArrayList<>() : new ArrayList<>(pieces);
        List<GPiece> l = mapPieces.get(md.name);
        return l == null ? new ArrayList<>() : new ArrayList<>(l);
    }

    /** Visible region of the main map in world coordinates {left, top, right, bottom}. */
    public float[] mainViewportWorld() {
        return new float[]{screenToWorldX(0f), screenToWorldY(0f),
            screenToWorldX(getWidth()), screenToWorldY(getHeight())};
    }

    public void centerMapOnWorld(float wx, float wy) {
        fitMode = false;
        tx = getWidth() / 2f - wx * scale;
        ty = getHeight() / 2f - wy * scale;
        invalidate();
    }

    /** Draw a scaled overview of md (used by the GlobalMap window). */
    public void drawOverview(Canvas canvas, VmodModule.MapDef md, float sc, float[] viewport) {
        if (module == null || md == null || sc <= 0f) return;
        canvas.drawColor(md.backgroundColor);
        float[][] lay = layoutBoards(md, null);
        for (int bi = 0; bi < md.boards.size() && bi < lay.length; bi++) {
            VmodModule.BoardDef bd = md.boards.get(bi);
            float bx = lay[bi][0], by = lay[bi][1];
            float bw = lay[bi][2], bh = lay[bi][3];
            if (bw <= 0f || bh <= 0f) continue;
            Bitmap bmp = bd.image == null || bd.image.isEmpty() ? null
                : module.images.getScaled(bd.image,
                    Math.max(1, (int) Math.ceil(bw * sc)), Math.max(1, (int) Math.ceil(bh * sc)));
            if (bmp != null) {
                drawBoardBitmap(canvas, bmp, new RectF(bx * sc, by * sc, (bx + bw) * sc, (by + bh) * sc), bd);
            }
        }
        canvas.save();
        canvas.scale(sc, sc);
        float[] vp = viewport != null ? viewport : (md == map ? mainViewportWorld() : null);
        if (vp != null) {
            // Shade outside the viewport with a translucent veil and draw its rectangle.
            Path outer = new Path();
            outer.addRect(-100000f, -100000f, 100000f, 100000f, Path.Direction.CW);
            Path inner = new Path();
            inner.addRect(vp[0], vp[1], vp[2], vp[3], Path.Direction.CW);
            try {
                outer.op(inner, Path.Op.DIFFERENCE);
                Paint veil = new Paint();
                veil.setColor(0x33000000);
                canvas.drawPath(outer, veil);
            } catch (Throwable ignored) {
            }
        }
        for (GPiece p : orderedPiecesForMap(md, piecesForOverview(md))) {
            if (p == null || p.invisibleToMe()) continue;
            drawPreviewPiece(canvas, p, piecePaint);
        }
        if (vp != null) {
            Paint rp = new Paint(Paint.ANTI_ALIAS_FLAG);
            rp.setStyle(Paint.Style.STROKE);
            rp.setColor(md.globalMap != null ? md.globalMap.color : 0xFF000000);
            float lw = 1.5f / Math.max(0.05f, sc);
            rp.setStrokeWidth(lw);
            canvas.drawRect(vp[0], vp[1], vp[2], vp[3], rp);
            rp.setStrokeWidth(lw * 3f);
            rp.setAlpha(90);
            canvas.drawRect(vp[0], vp[1], vp[2], vp[3], rp);
        }
        canvas.restore();
    }

    // ------------------------------------------------------------------
    // GameRefresher: replace pieces with current module definitions while
    // preserving mutable played state (position, markers, values, etc.)
    // ------------------------------------------------------------------

    private static void copyTraitState(Trait o, Trait n) {
        if (o == null || n == null) return;
        n.labelText = o.labelText;
        n.dynValue = o.dynValue;
        n.hasMoved = o.hasMoved;
        if (n.kind.equals("emb2") || n.kind.equals("emb1")) {
            n.value = o.value;
        }
        if (o.kind.equals("rotate") && n.kind.equals("rotate")) {
            n.rotFreeAngle = o.rotFreeAngle;
            n.rotAngleIndex = o.rotAngleIndex;
        }
        if (o.kind.equals("mark") && n.kind.equals("mark")) {
            for (int i = 0; i < o.markerKeys.length && i < n.markerKeys.length; i++) {
                if (o.markerKeys[i].equals(n.markerKeys[i])) n.markerValues[i] = o.markerValues[i];
            }
        }
        if (o.kind.equals("obs") && n.kind.equals("obs")) {
            n.obsObscuredBy = o.obsObscuredBy;
            n.obsAccess = o.obsAccess;
            n.obsOptions = o.obsOptions;
            n.obsPeeking = o.obsPeeking;
        }
        if (o.kind.equals("hide") && n.kind.equals("hide")) {
            n.hiddenBy = o.hiddenBy;
            n.hideAccess = o.hideAccess;
            n.hideTransparency = o.hideTransparency;
        }
        if (o.kind.equals("mat") && n.kind.equals("mat")) {
            n.matContents.clear();
            n.matContents.addAll(o.matContents);
        }
        if (o.kind.equals("matPiece") && n.kind.equals("matPiece")) {
            n.mcMatId = o.mcMatId;
        }
        if (o.kind.equals("attach") && n.kind.equals("attach")) {
            n.attachContents.clear();
            n.attachContents.addAll(o.attachContents);
        }
        if (o.kind.equals("footprint") && n.kind.equals("footprint")) {
            n.trailPoints.clear();
            n.trailPoints.addAll(o.trailPoints);
            n.trailKeyId = o.trailKeyId;
            n.trailLocalVisibility = o.trailLocalVisibility;
            n.trailGlobalVisibility = o.trailGlobalVisibility;
        }
        if (o.kind.equals("macro") && n.kind.equals("macro")) {
            n.macroIndexValue = o.macroIndexValue;
        }
        if (o.kind.equals("AreaOfEffect") && n.kind.equals("AreaOfEffect")) {
            n.aoeActive = o.aoeActive;
            n.aoeLocallyActive = o.aoeLocallyActive;
        }
        if (o.kind.equals("table") && n.kind.equals("table")) {
            n.tableState = o.tableState;
        }
        if (o.kind.equals("propertysheet") && n.kind.equals("propertysheet")) {
            n.psState = o.psState;
        }
    }

    /** Returns {refreshed, total} piece counts. */
    public int[] refreshPiecesFromModule() {
        if (module == null) return new int[]{0, 0};
        int refreshed = 0, total = 0;
        for (VmodModule.MapDef md : module.maps) {
            List<GPiece> list = md == map ? pieces : mapPieces.get(md.name);
            if (list == null) continue;
            for (GPiece p : list) {
                if (p == null) continue;
                total++;
                Trait basic = p.basic();
                if (basic == null) continue;
                String gpId = basic.gpId;
                String def = module.pieceDefForGpId(gpId);
                if (def == null || def.trim().isEmpty()) continue;
                List<Trait> fresh = PieceDecoder.decode(module, def);
                if (fresh.isEmpty()) continue;
                for (int i = 0; i < fresh.size() && i < p.traits.size(); i++) {
                    Trait ft = fresh.get(i);
                    Trait ot = p.traits.get(i);
                    if (ot != null && ft != null && ot.kind.equals(ft.kind)) {
                        copyTraitState(ot, ft);
                    }
                }
                // Also match by kind when trait order shifted due to prototypes.
                for (Trait ft : fresh) {
                    for (Trait ot : p.traits) {
                        if (ot != null && ft != null && ot.kind.equals(ft.kind)) {
                            copyTraitState(ot, ft);
                            break;
                        }
                    }
                }
                p.traits.clear();
                p.traits.addAll(fresh);
                p.updateFollowProperties();
                refreshed++;
            }
        }
        // Refresh standalone deck cards stored in restore containers as well.
        for (ContainerInfo c : restoreContainers.values()) {
            if (c == null) continue;
            for (String cid : c.children) {
                GPiece cp = onlineFindPieceById(cid);
                if (cp != null) cp.updateFollowProperties();
            }
        }
        addLog("[系统] GameRefresher 刷新棋子 " + refreshed + "/" + total);
        invalidate();
        return new int[]{refreshed, total};
    }

    public String exportMapAsText() {
        if (map == null) return "";
        StringBuilder sb = new StringBuilder();
        if (pieces != null) {
            for (GPiece p : pieces) {
                if (p == null) continue;
                String name = p.getName();
                if (name == null) name = "";
                String loc = counterDetailLocation(map, p.x, p.y);
                sb.append(loc).append(": ").append(name).append('\n');
            }
        }
        return sb.toString();
    }

    /** Draw a piece in a non-map preview (overview, chart map, PNG export). */
    private void drawPreviewPiece(Canvas canvas, GPiece p, Paint paint) {
        if (p == null) return;
        boolean oldSuppress = p.suppressTrail;
        p.suppressTrail = true;
        try {
            p.draw(canvas, paint);
        } finally {
            p.suppressTrail = oldSuppress;
        }
    }

    public Bitmap exportMapBitmap() {
        if (map == null || module == null) return null;
        try {
            float maxDim = 4096f;
            float factor = Math.min(1f, maxDim / Math.max(1f, Math.max(mapW, mapH)));
            int bw = Math.max(1, (int) Math.ceil(mapW * factor));
            int bh = Math.max(1, (int) Math.ceil(mapH * factor));
            Bitmap out = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            c.drawColor(map.backgroundColor);
            c.scale(factor, factor);
            for (int i = 0; i < map.boards.size(); i++) {
                VmodModule.BoardDef bd = map.boards.get(i);
                float[] bsz = boardSize(bd);
                if (bsz[0] <= 0 || bsz[1] <= 0 || bd.image.isEmpty()) continue;
                float left = boardLeftAt(i);
                float top = boardTopAt(i);
                Bitmap bmp = module.images.getScaled(bd.image,
                    Math.max(1, (int) Math.ceil(bsz[0] * factor)),
                    Math.max(1, (int) Math.ceil(bsz[1] * factor)));
                if (bmp != null) {
                    drawBoardBitmap(c, bmp, new RectF(left, top, left + bsz[0], top + bsz[1]), bd);
                }
            }
            if (pieces != null) {
                for (GPiece p : pieces) {
                    if (p != null) drawPreviewPiece(c, p, piecePaint);
                }
            }
            drawDeckCoversFor(c, map.name);
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    public boolean recenterPiecesOnMap(VmodModule.MapDef md) {
        if (md == null || module == null) return false;
        List<GPiece> list = md == map ? pieces : mapPieces.get(md.name);
        if (list == null || list.isEmpty()) return false;
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (GPiece p : list) {
            if (p == null) continue;
            RectF b = p.bounds();
            minX = Math.min(minX, b.left);
            minY = Math.min(minY, b.top);
            maxX = Math.max(maxX, b.right);
            maxY = Math.max(maxY, b.bottom);
        }
        if (minX > maxX) return false;
        float[] center = new float[]{mapW / 2f, mapH / 2f};
        if (md.playerHand) {
            center = new float[]{100f, 100f};
        }
        float dx = center[0] - (minX + maxX) / 2f;
        float dy = center[1] - (minY + maxY) / 2f;
        if (Math.abs(dx) < 0.01f && Math.abs(dy) < 0.01f) return false;
        String before = snapshotState();
        for (GPiece p : list) {
            if (p == null) continue;
            float ox = p.x, oy = p.y;
            p.x += dx;
            p.y += dy;
            for (Trait t : p.traits) if ("markmoved".equals(t.kind)) t.hasMoved = true;
            p.recordTrailMove(md.name, ox, oy, md.name);
        }
        lastMovedPieces.clear();
        for (GPiece p : list) if (p != null) lastMovedPieces.add(p);
        invalidate();
        commitUndo(before);
        addLog("[系统] 已居中地图「" + md.name + "」上的棋子");
        return true;
    }

    public boolean moveCameraButton(VmodModule.MapDef md, VmodModule.MapButtonDef mb) {
        if (md == null || mb == null || module == null) return false;
        if (md != map) return false;
        float wx = 0f, wy = 0f;
        boolean found = false;
        String mode = mb.moveCameraMode == null || mb.moveCameraMode.isEmpty() ? "L" : mb.moveCameraMode;
        if ("L".equals(mode)) {
            float[] bo = boardOriginFor(md, formatWithGlobals(mb.boardName));
            wx = parseIntOr(formatWithGlobals(mb.xPos), 0) + bo[0];
            wy = parseIntOr(formatWithGlobals(mb.yPos), 0) + bo[1];
            found = true;
        } else if ("G".equals(mode)) {
            float[] p = gridLocationFor(md, formatWithGlobals(mb.boardName), formatWithGlobals(mb.gridLocation));
            if (p != null) { wx = p[0]; wy = p[1]; found = true; }
        } else if ("Z".equals(mode)) {
            float[] p = zoneCenterFor(md, formatWithGlobals(mb.zoneName));
            if (p != null) { wx = p[0]; wy = p[1]; found = true; }
        } else if ("R".equals(mode)) {
            float[] p = regionOriginFor(md, formatWithGlobals(mb.regionName));
            if (p != null) { wx = p[0]; wy = p[1]; found = true; }
        } else if ("A".equals(mode) || "C".equals(mode) || "N".equals(mode)) {
            List<GPiece> all = allPiecesUnique();
            GPiece best = null;
            double bestD = Double.MAX_VALUE;
            for (GPiece p : all) {
                if (p == null) continue;
                if (!formatWithGlobals(mb.propertyFilter).trim().isEmpty()
                    && !matchesFilter(p, formatWithGlobals(mb.propertyFilter))) continue;
                if ("A".equals(mode)) { best = p; break; }
                double d = Math.hypot(p.x - mapW / 2f, p.y - mapH / 2f);
                if (d < bestD) { bestD = d; best = p; }
            }
            if (best != null) { wx = best.x; wy = best.y; found = true; }
        }
        if (!found) return false;
        wx += parseIntOr(formatWithGlobals(mb.xOffset), 0);
        wy += parseIntOr(formatWithGlobals(mb.yOffset), 0);
        if (mb.zoom != null && !mb.zoom.trim().isEmpty()) {
            float z = parseIntOr(formatWithGlobals(mb.zoom), -1);
            if (z > 0) scale = Math.max(0.03f, Math.min(16f, z));
        }
        fitMode = false;
        tx = getWidth() / 2f - wx * scale;
        ty = getHeight() / 2f - wy * scale;
        invalidate();
        return true;
    }

    public List<String> buildInventoryLines(VmodModule.InventoryDef inv) {
        List<String> out = new ArrayList<>();
        if (inv == null) return out;
        List<GPiece> all = allPiecesUnique();
        Map<String, List<GPiece>> groups = new LinkedHashMap<>();
        for (GPiece p : all) {
            if (p == null) continue;
            VmodModule.MapDef invOwner = ownerMapFor(p);
            if (!inventoryVisibleToAll && invOwner != null && invOwner.privateMap
                && !invOwner.isPrivateVisible(localPlayerSide)) continue;
            if (inv.include != null && !inv.include.trim().isEmpty() && !matchesFilter(p, inv.include)) continue;
            StringBuilder key = new StringBuilder();
            for (int i = 0; i < inv.groupBy.size(); i++) {
                String prop = inv.groupBy.get(i);
                String val = p.getProperty(prop);
                if (val == null || val.isEmpty()) {
                    if ("PieceName".equals(prop) || "BasicName".equals(prop)) val = p.getName();
                    else if ("LocationName".equals(prop)) {
                        VmodModule.MapDef md = ownerMapFor(p);
                        val = md == null ? "" : counterDetailLocation(md, p.x, p.y);
                    } else if ("CurrentMap".equals(prop) || "MapName".equals(prop)) {
                        VmodModule.MapDef md = ownerMapFor(p);
                        val = md == null ? "" : md.name;
                    } else if ("CurrentBoard".equals(prop) || "BoardName".equals(prop)) {
                        val = "";
                    }
                }
                if (val == null || val.isEmpty()) val = "(none)";
                if (i > 0) key.append(" / ");
                key.append(formatWithGlobals(inv.nonLeafFormat.replace("$PropertyValue$", val)));
            }
            String gk = key.toString();
            List<GPiece> list = groups.get(gk);
            if (list == null) {
                list = new ArrayList<>();
                groups.put(gk, list);
            }
            list.add(p);
        }
        List<String> groupKeys = new ArrayList<>(groups.keySet());
        java.util.Collections.sort(groupKeys, (a, b) -> {
            if ("numeric".equalsIgnoreCase(inv.sorting)) {
                try {
                    double da = Double.parseDouble(a.replaceAll("[^0-9.\\-]", ""));
                    double db = Double.parseDouble(b.replaceAll("[^0-9.\\-]", ""));
                    return Double.compare(da, db);
                } catch (Exception ignored) {
                }
            } else if ("length".equalsIgnoreCase(inv.sorting)) {
                return Integer.compare(a.length(), b.length());
            }
            return a.compareToIgnoreCase(b);
        });
        for (String gk : groupKeys) {
            List<GPiece> list = groups.get(gk);
            if (!gk.isEmpty()) out.add("▸ " + gk + " (" + list.size() + ")");
            if (inv.foldersOnly) continue;
            if (!inv.sortPieces && inv.sortFormat == null) {
                for (GPiece p : list) {
                    String leaf = formatWithGlobals(formatText(inv.leafFormat, p));
                    out.add("    " + leaf);
                }
                continue;
            }
            List<String> leaves = new ArrayList<>();
            for (GPiece p : list) {
                String sortVal = formatWithGlobals(formatText(
                    inv.sortFormat == null || inv.sortFormat.isEmpty() ? "$PieceName$" : inv.sortFormat, p));
                String leaf = formatWithGlobals(formatText(inv.leafFormat, p));
                leaves.add(sortVal + "\u0001" + leaf);
            }
            if (inv.sortPieces) {
                java.util.Collections.sort(leaves, (a, b) -> {
                    String sa = a.substring(0, a.indexOf('\u0001'));
                    String sb = b.substring(0, b.indexOf('\u0001'));
                    if ("numeric".equalsIgnoreCase(inv.sorting)) {
                        try {
                            return Double.compare(Double.parseDouble(sa.replaceAll("[^0-9.\\-]", "")),
                                Double.parseDouble(sb.replaceAll("[^0-9.\\-]", "")));
                        } catch (Exception ignored) {
                        }
                    } else if ("length".equalsIgnoreCase(inv.sorting)) {
                        return Integer.compare(sa.length(), sb.length());
                    }
                    return sa.compareToIgnoreCase(sb);
                });
            }
            Map<String, Integer> counts = new LinkedHashMap<>();
            for (String s : leaves) {
                String leaf = s.substring(s.indexOf('\u0001') + 1);
                Integer c = counts.get(leaf);
                counts.put(leaf, c == null ? 1 : c + 1);
            }
            for (Map.Entry<String, Integer> en : counts.entrySet()) {
                out.add("    " + en.getKey() + (en.getValue() > 1 ? " × " + en.getValue() : ""));
            }
        }
        return out;
    }

    public List<String> getLogs() {
        return logLines;
    }

    public int pieceCountForMap(VmodModule.MapDef md) {
        if (md == null) return 0;
        if (md == map) return pieces == null ? 0 : pieces.size();
        List<GPiece> l = mapPieces.get(md.name);
        return l == null ? 0 : l.size();
    }

    public int allPiecesCount() {
        return allPiecesUnique().size();
    }

    public int containerCount() {
        return restoreContainers.size();
    }

    public int undoDepth() {
        return undoStack.size();
    }

    public int redoDepth() {
        return redoStack.size();
    }

    public String getLosStateSummary() {
        if (!losVisible || losDef == null || losMap == null) return "";
        return losMap.name + " / " + losDef.name + " " + losFrom + " → " + losTo
            + (losRangeText.isEmpty() ? "" : " (" + losRangeText + ")");
    }

    public Map<String, String> getGlobalProperties() {
        return globalProps;
    }

    public void addLog(String s) {
        if (s == null || s.isEmpty()) {
            return;
        }
        logLines.add(s);
        while (logLines.size() > 300) {
            logLines.remove(0);
        }
        if (listener != null) {
            listener.onLog(s);
        }
    }

    private String formatText(String fmt, GPiece p) {
        if (fmt == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        int i = 0;
        while (i < fmt.length()) {
            char c = fmt.charAt(i);
            if (c == '$') {
                int j = fmt.indexOf('$', i + 1);
                if (j > i + 1) {
                    String key = fmt.substring(i + 1, j);
                    String val = lookupTextProperty(key, p);
                    sb.append(val == null ? "" : val);
                    i = j + 1;
                    continue;
                }
            }
            sb.append(c);
            i++;
        }
        return sb.toString();
    }

    /**
     * Evaluate a module value / report format: $property$ references plus VASSAL
     * {BeanShell/expression} segments. Filter expressions must keep using
     * formatText so their braces remain for matchesFilter/ExprEval.
     */
    private String formatValue(String fmt, GPiece p) {
        if (fmt == null) {
            return "";
        }
        String s = formatText(fmt, p);
        if (s.indexOf('{') < 0) {
            return s;
        }
        StringBuilder sb = new StringBuilder();
        int i = 0;
        while (i < s.length()) {
            int a = s.indexOf('{', i);
            if (a < 0) {
                sb.append(s, i, s.length());
                break;
            }
            sb.append(s, i, a);
            int b = findExprClose(s, a + 1);
            if (b < 0) {
                sb.append(s, a, s.length());
                break;
            }
            String expr = s.substring(a + 1, b).trim();
            boolean evaluated = false;
            if (expr.isEmpty()) {
                evaluated = true;
            } else {
                try {
                    Object v = VASSAL.android.player.ExprEval.eval(expr, p, this::lookupTextProperty);
                    if (v != null) {
                        sb.append(VASSAL.android.player.ExprEval.asString(v));
                        evaluated = true;
                    }
                } catch (Throwable ignored) {
                }
            }
            if (!evaluated) {
                sb.append(s, a, b + 1);
            }
            i = b + 1;
        }
        return sb.toString();
    }

    private static int findExprClose(String s, int from) {
        int depth = 1;
        char quote = 0;
        for (int i = from; i < s.length(); i++) {
            char c = s.charAt(i);
            if (quote != 0) {
                if (c == quote) quote = 0;
                continue;
            }
            if (c == '"' || c == '\'') {
                quote = c;
                continue;
            }
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) return i;
            }
        }
        return -1;
    }

    private String lookupTextProperty(String key, GPiece p) {
        if (key == null) {
            return "";
        }
        if (p != null) {
            VmodModule.MapDef pmd = ownerMapFor(p);
            if ("CurrentMap".equals(key) || "MapName".equals(key) || "mapName".equals(key)
                || "map".equals(key) || "CurrentMapName".equals(key)) {
                return pmd == null || pmd.name == null ? "" : pmd.name;
            }
            if ("CurrentBoard".equals(key) || "BoardName".equals(key) || "boardName".equals(key)) {
                return boardNameAt(pmd, p.x, p.y);
            }
            if ("CurrentZone".equals(key) || "ZoneName".equals(key) || "zoneName".equals(key)) {
                return zoneNameAt(pmd, p.x, p.y);
            }
            if ("DeckName".equals(key)) {
                return deckNameForPiece(p);
            }
            if ("DeckPosition".equals(key)) {
                String cid = findDeckContainerId(p);
                ContainerInfo c = cid == null ? null : restoreContainers.get(cid);
                if (c != null && p.vassalId != null) {
                    int idx = c.children.indexOf(p.vassalId);
                    if (idx >= 0) return String.valueOf(c.children.size() - idx);
                }
                return "0";
            }
            if ("LocationName".equals(key) || "locationName".equals(key) || "CurrentLocation".equals(key)) {
                return pmd == null ? "" : counterDetailLocation(pmd, p.x, p.y);
            }
            if ("CurrentX".equals(key)) return String.valueOf(Math.round(p.x));
            if ("CurrentY".equals(key)) return String.valueOf(Math.round(p.y));
            if ("pieceName".equals(key) || "oldPieceName".equals(key) || "newPieceName".equals(key)
                || "basicName".equals(key) || "BasicName".equals(key) || "PieceName".equals(key)
                || "name".equals(key) || "Name".equals(key)) {
                return p.getName();
            }
            String v = p.getProperty(key);
            if (v != null) {
                return v;
            }
        }
        if ("playerName".equals(key) || "PlayerName".equals(key) || "realName".equals(key)) {
            return localPlayerName;
        }
        if ("playerSide".equals(key) || "PlayerSide".equals(key) || "side".equals(key) || "Side".equals(key)) {
            return localPlayerSide;
        }
        if ("playerId".equals(key) || "PlayerId".equals(key)) {
            if (playerIdFormat != null && !playerIdFormat.isEmpty()) {
                String f = playerIdFormat
                    .replace("$PlayerName$", localPlayerName == null ? "" : localPlayerName)
                    .replace("$playerName$", localPlayerName == null ? "" : localPlayerName)
                    .replace("$PlayerSide$", localPlayerSide == null ? "" : localPlayerSide)
                    .replace("$playerSide$", localPlayerSide == null ? "" : localPlayerSide)
                    .replace("$PlayerId$", localPlayerId == null ? "" : localPlayerId)
                    .replace("$playerId$", localPlayerId == null ? "" : localPlayerId);
                return f;
            }
            return localPlayerId;
        }
        if ("map".equals(key) || "mapName".equals(key) || "currentMap".equals(key)) {
            return map == null ? "" : map.name;
        }
        String deckVal = deckPropertyValue(key);
        if (deckVal != null) {
            return deckVal;
        }
        for (TurnTrackerModel tm : turnTrackers) {
            String tv = tm.getLevelProperty(key);
            if (tv != null) return tv;
        }
        String gv = globalProps.get(key);
        return gv != null ? gv : "";
    }

    /** Deck properties: <deck>_numPieces and countExpressions "<name>:<expression>". */
    private String deckPropertyValue(String key) {
        if (module == null || restoreContainers.isEmpty()) return null;
        for (ContainerInfo c : restoreContainers.values()) {
            if (c == null || !c.deck) continue;
            VmodModule.DrawPileDef dp = deckConfigFor(c);
            if (dp == null || dp.name == null || dp.name.isEmpty()) continue;
            String dn = dp.name;
            if (key.equals(dn + "_numPieces")) {
                return String.valueOf(c.children.size());
            }
            if (!key.startsWith(dn + "_")) continue;
            String sub = key.substring(dn.length() + 1);
            for (String ce : dp.countExpressions) {
                if (ce == null) continue;
                int colon = ce.indexOf(':');
                if (colon <= 0) continue;
                String name = ce.substring(0, colon).trim();
                if (!sub.equals(name)) continue;
                String expr = ce.substring(colon + 1).trim();
                int count = 0;
                for (String cid : c.children) {
                    GPiece card = onlineFindPieceById(cid);
                    if (card == null) continue;
                    String formatted = formatText(expr, card);
                    boolean match;
                    if ("true".equalsIgnoreCase(formatted.trim())) {
                        match = true;
                    } else if ("false".equalsIgnoreCase(formatted.trim())) {
                        match = false;
                    } else {
                        match = matchesFilter(card, formatted);
                    }
                    if (match) count++;
                }
                return String.valueOf(count);
            }
        }
        return null;
    }

    private boolean deckMayContain(VmodModule.DrawPileDef dp, GPiece p) {
        if (dp == null || p == null) return true;
        if (!dp.restrictOption) return true;
        if (dp.restrictExpression == null || dp.restrictExpression.trim().isEmpty()) return true;
        String expr = formatText(dp.restrictExpression, p);
        if (expr.trim().isEmpty() || "true".equalsIgnoreCase(expr.trim())) return true;
        return matchesFilter(p, expr);
    }

    private int undoBatchDepth;

    public void dispatchKey(GPiece p, String keyId, int depth) {
        if (p == null || keyId == null || keyId.isEmpty() || depth > 24) {
            return;
        }
        if (p.isRestricted() || p.isKeyRestricted(keyId)) {
            return;
        }
        if (module != null && module.ocs.present && p.isOcsPiece()
            && !module.ocs.userCanChange(p)) {
            return;
        }
        // VASSAL dispatches key events from the outermost decorator inwards:
        // Decorator.keyEvent handles its own command before delegating to the
        // inner piece (EAK buttons rely on SetGlobalProperty running before
        // the GlobalKeyCommand on the same key).
        for (int i = 0; i < p.traits.size(); i++) {
            Trait t = p.traits.get(i);
            try {
                switch (t.kind) {
                case "emb2":
                case "emb1":
                    handleEmbellishmentKey(p, t, keyId);
                    break;
                case "markmoved":
                    handleMarkMovedKey(p, t, keyId);
                    break;
                case "delete":
                    if (!t.keyId.isEmpty() && t.keyId.equals(keyId)) {
                        List<GPiece> owner = ownerListFor(p);
                        if (owner != null) owner.remove(p);
                        pruneTraitRefs(p.vassalId);
                        if (selected == p) {
                            select(null);
                        }
                    }
                    break;
                case "clone":
                    if (!t.keyId.isEmpty() && t.keyId.equals(keyId)) {
                        GPiece c = p.cloneForBoard(26f, 26f);
                        List<GPiece> owner = ownerListFor(p);
                        (owner != null ? owner : pieces).add(c);
                        select(c);
                    }
                    break;
                case "sendto":
                    handleSendToKey(p, t, keyId);
                    break;
                case "macro":
                    handleMacroKey(p, t, keyId, depth);
                    break;
                case "report":
                    handleReportKey(p, t, keyId);
                    break;
                case "setprop":
                    handleSetpropKey(p, t, keyId);
                    break;
                case "footprint":
                    handleFootprintKey(p, t, keyId);
                    break;
                case "return":
                    handleReturnKey(p, t, keyId);
                    break;
                case "placemark":
                    handlePlacemarkKey(p, t, keyId);
                    break;
                case "replace":
                    handleReplaceKey(p, t, keyId);
                    break;
                case "setpieceprop":
                    handleSetPiecePropertyKey(p, t, keyId);
                    break;
                case "AreaOfEffect":
                    handleAreaKey(p, t, keyId);
                    break;
                case "PROP":
                    handleDynamicPropertyKey(p, t, keyId);
                    break;
                case "globalhotkey":
                    handleGlobalHotKey(p, t, keyId);
                    break;
                case "label":
                    if (!t.labelKeyId.isEmpty() && t.labelKeyId.equals(keyId)) {
                        if (listener != null) {
                            listener.editLabel(p, t);
                        }
                    }
                    break;
                case "globalkey":
                    handleGlobalKeyTrait(p, t, keyId, depth);
                    break;
                case "translate":
                    handleTranslateKey(p, t, keyId);
                    break;
                case "rotate":
                    handleRotateKey(p, t, keyId);
                    break;
                case "pivot":
                    handlePivotKey(p, t, keyId);
                    break;
                case "playSound":
                    if (!t.soundKeyId.isEmpty() && t.soundKeyId.equals(keyId)) {
                        String clip = formatText(t.soundFormat, p).trim();
                        if (!clip.isEmpty() && listener != null) {
                            listener.playSound(clip);
                        }
                    }
                    break;
                case "obs":
                    handleObscurableKey(p, t, keyId);
                    break;
                case "hide":
                    handleHideableKey(p, t, keyId);
                    break;
                case "matPiece":
                    handleMatCargoKey(p, t, keyId);
                    break;
                case "attach":
                    handleAttachmentKey(p, t, keyId);
                    break;
                case "table":
                    if (tableKeyMatches(t, keyId) && listener != null) {
                        listener.editTable(p, t);
                    }
                    break;
                case "propertysheet":
                    if (propertySheetKeyMatches(t, keyId) && listener != null) {
                        listener.editPropertySheet(p, t);
                    }
                    break;
                case "deselect":
                    if (!t.deselectKeyId.isEmpty() && t.deselectKeyId.equals(keyId)) {
                        if ("S".equals(t.deselectType)) {
                            select(p);
                        } else {
                            select(null);
                        }
                    }
                    break;
                case "TerrainMapAreaOfEffect":
                    if (t.terrainKeyId != null && !t.terrainKeyId.isEmpty() && t.terrainKeyId.equals(keyId)) {
                        t.terrainActive = !t.terrainActive;
                        applyTerrainAreaToggle(p, t);
                        addLog("[地形] " + p.getName() + (t.terrainActive ? " 显示遮罩：" : " 隐藏遮罩：")
                            + (t.terrainShaderName == null ? "" : t.terrainShaderName));
                    }
                    break;
                case "TerrainMapCounterAreaCommand":
                    if (t.terrainKeyId != null && !t.terrainKeyId.isEmpty() && t.terrainKeyId.equals(keyId)) {
                        executeTerrainCounterCommand(p, t);
                    }
                    break;
                case "avlsendto":
                    handleAvlSendToKey(p, t, keyId);
                    break;
                case "info":
                    if ("C:86:128".equals(keyId)) {
                        t.infoShow = !t.infoShow;
                    }
                    break;
                default:
                    break;
                }
            } catch (Throwable traitError) {
                Log.w(TAG, "trait key failed: " + (t.kind == null ? "?" : t.kind) + " " + keyId, traitError);
            }
        }
        invalidate();
    }

    private List<GPiece> allPiecesUnique() {
        List<GPiece> out = new ArrayList<GPiece>();
        Set<GPiece> seen = java.util.Collections.newSetFromMap(
            new java.util.IdentityHashMap<GPiece, Boolean>());
        for (List<GPiece> list : mapPieces.values()) {
            if (list == null) continue;
            for (GPiece p : list) {
                if (p != null && seen.add(p)) out.add(p);
            }
        }
        if (pieces != null) {
            for (GPiece p : pieces) {
                if (p != null && seen.add(p)) out.add(p);
            }
        }
        return out;
    }

    private GPiece pieceById(String id) {
        if (id == null || id.isEmpty() || module == null) return null;
        return module.lookupPiece(id);
    }

    private void pruneTraitRefs(String pieceId) {
        if (pieceId == null || pieceId.isEmpty()) return;
        for (GPiece q : allPiecesUnique()) {
            for (Trait t : q.traits) {
                if ("mat".equals(t.kind)) t.matContents.remove(pieceId);
                else if ("attach".equals(t.kind)) t.attachContents.remove(pieceId);
            }
        }
        for (GPiece q : allPiecesUnique()) {
            for (Trait t : q.traits) {
                if ("matPiece".equals(t.kind) && pieceId.equals(t.mcMatId)) {
                    t.mcMatId = "";
                }
            }
        }
    }

    private boolean tableKeyMatches(Trait t, String keyId) {
        String explicit = t.tableKeyId == null ? "" : t.tableKeyId;
        if (!explicit.isEmpty()) return explicit.equals(keyId);
        return ("X:table:" + System.identityHashCode(t)).equals(keyId);
    }

    private boolean propertySheetKeyMatches(Trait t, String keyId) {
        String explicit = t.psLaunchKeyId == null ? "" : t.psLaunchKeyId;
        if (!explicit.isEmpty()) return explicit.equals(keyId);
        return ("X:propertysheet:" + System.identityHashCode(t)).equals(keyId);
    }

    private void handleObscurableKey(GPiece p, Trait t, String keyId) {
        String explicitPeek = t.obsPeekKeyId == null ? "" : t.obsPeekKeyId;
        String fallbackPeek = "X:obs:peek:" + System.identityHashCode(t);
        boolean peekMatch = (!explicitPeek.isEmpty() && explicitPeek.equals(keyId))
            || (explicitPeek.isEmpty() && fallbackPeek.equals(keyId));
        if (peekMatch) {
            if (p.isObscuredToOthers(t) && !p.isObscuredToMe(t)) {
                t.obsPeeking = !t.obsPeeking;
                addLog("[遮挡] " + p.getName() + (t.obsPeeking ? " 查看牌面" : " 恢复遮罩"));
            }
            return;
        }
        if (!t.obsDealKeyId.isEmpty() && t.obsDealKeyId.equals(keyId)
            && t.obsDealExpr != null && !t.obsDealExpr.isEmpty()) {
            if (!p.isObscuredToMe(t) || "nobody".equals(t.obsObscuredBy)) {
                String whom = formatText(t.obsDealExpr, p).trim();
                String by = null;
                if (t.obsAccess != null && (t.obsAccess.equals("side:") || t.obsAccess.startsWith("sides:"))) {
                    for (String side : module.sides) {
                        if (side.equals(whom)) {
                            by = side;
                            break;
                        }
                    }
                } else if (!whom.isEmpty()) {
                    for (Map.Entry<String, String[]> en : onlineRoster.entrySet()) {
                        String[] info = en.getValue();
                        if (info != null && info.length > 1 && whom.equals(info[1])) {
                            by = en.getKey();
                            break;
                        }
                    }
                    if (by == null) by = whom;
                }
                t.obsObscuredBy = by == null ? "" : by;
                t.obsOptions = "";
                t.obsPeeking = false;
                addLog("[遮挡] " + p.getName() + " 交给 " + (by == null ? "无人" : by));
            }
            return;
        }
        if (t.obsKeyId.isEmpty() || !t.obsKeyId.equals(keyId)) return;
        if (p.isObscured(t) && !p.canModifyObscured(t)) {
            addLog("[遮挡] 无权揭示 " + p.getName());
            return;
        }
        if (p.isObscured(t)) {
            t.obsObscuredBy = "";
            t.obsOptions = "";
            t.obsPeeking = false;
            addLog("[遮挡] 揭示 " + p.getName());
        } else {
            t.obsObscuredBy = p.getObscureOwnerId(t);
            t.obsOptions = "";
            t.obsPeeking = false;
            addLog("[遮挡] 遮挡 " + p.getName());
        }
    }

    private void handleHideableKey(GPiece p, Trait t, String keyId) {
        if (t.hideKeyId == null || t.hideKeyId.isEmpty() || !t.hideKeyId.equals(keyId)) return;
        if (!p.canModifyHidden(t)) {
            addLog("[隐藏] 无权更改 " + p.getName());
            return;
        }
        if (t.hiddenBy != null && !t.hiddenBy.isEmpty()) {
            t.hiddenBy = "";
            addLog("[隐藏] 显示 " + p.getName());
        } else {
            t.hiddenBy = p.getHideOwnerId(t);
            addLog("[隐藏] 隐藏 " + p.getName());
        }
    }

    private boolean isMatPiece(GPiece p) {
        return p != null && p.hasKind("mat");
    }

    private boolean isCargoPiece(GPiece p) {
        return p != null && p.hasKind("matPiece");
    }

    private void detachCargoFromMats(GPiece cargo) {
        if (cargo == null) return;
        Trait mc = cargo.findTrait("matPiece");
        if (mc == null) return;
        ensureOnlineIds();
        String cid = cargo.vassalId;
        for (GPiece q : allPiecesUnique()) {
            if (q == cargo) continue;
            Trait mt = q.findTrait("mat");
            if (mt != null && cid != null) mt.matContents.remove(cid);
        }
        mc.mcMatId = "";
    }

    private void handleMatCargoKey(GPiece p, Trait t, String keyId) {
        if (t.mcDetachKeyId != null && !t.mcDetachKeyId.isEmpty() && t.mcDetachKeyId.equals(keyId)) {
            detachCargoFromMats(p);
            addLog("[垫子] " + p.getName() + " 离开垫子");
            return;
        }
        if (t.mcFindKeyId != null && !t.mcFindKeyId.isEmpty() && t.mcFindKeyId.equals(keyId)) {
            updateCargoMat(p);
            GPiece mat = pieceById(t.mcMatId);
            addLog("[垫子] " + p.getName() + (mat == null ? " 未找到垫子" : " 加入垫子：" + mat.getName()));
        }
    }

    private GPiece locateMatAt(float wx, float wy, GPiece cargo) {
        if (pieces == null) return null;
        for (int i = pieces.size() - 1; i >= 0; i--) {
            GPiece q = pieces.get(i);
            if (q == null || q == cargo || !isMatPiece(q)) continue;
            if (q.invisibleToMe()) continue;
            if (q.contains(wx, wy)) return q;
        }
        return null;
    }

    private GPiece findMatForCargo(GPiece cargo, Trait mc) {
        GPiece m = locateMatAt(cargo.x, cargo.y, cargo);
        if (m == null && (mc.mcDetectX != 0 || mc.mcDetectY != 0)) {
            float dx = mc.mcDetectX;
            float dy = mc.mcDetectY;
            m = locateMatAt(cargo.x + dx, cargo.y + dy, cargo);
            if (m == null) m = locateMatAt(cargo.x - dx, cargo.y + dy, cargo);
            if (m == null) m = locateMatAt(cargo.x + dx, cargo.y - dy, cargo);
            if (m == null) m = locateMatAt(cargo.x - dx, cargo.y - dy, cargo);
        }
        return m;
    }

    private void attachCargoToMat(GPiece cargo, Trait mc, GPiece mat) {
        if (cargo == null || mc == null || mat == null) return;
        ensureOnlineIds();
        Trait mt = mat.findTrait("mat");
        if (mt == null || cargo.vassalId == null || cargo.vassalId.isEmpty()) return;
        for (GPiece q : allPiecesUnique()) {
            if (q == mat) continue;
            Trait om = q.findTrait("mat");
            if (om != null) om.matContents.remove(cargo.vassalId);
        }
        if (!mt.matContents.contains(cargo.vassalId)) mt.matContents.add(cargo.vassalId);
        mc.mcMatId = mat.vassalId;
    }

    private void updateCargoMat(GPiece cargo) {
        if (cargo == null) return;
        Trait mc = cargo.findTrait("matPiece");
        if (mc == null) return;
        ensureOnlineIds();
        GPiece mat = findMatForCargo(cargo, mc);
        if (mat != null) {
            attachCargoToMat(cargo, mc, mat);
        } else {
            detachCargoFromMats(cargo);
        }
    }

    /** Add a Mat's cargo to the move group so it moves with the Mat. */
    private void addMatCargoToGroup(GPiece mat, List<GPiece> group, List<float[]> starts) {
        if (mat == null || group == null) return;
        Trait mt = mat.findTrait("mat");
        if (mt == null) return;
        ensureOnlineIds();
        for (String cid : new ArrayList<String>(mt.matContents)) {
            GPiece c = pieceById(cid);
            if (c == null || group.contains(c) || c.invisibleToMe()) continue;
            group.add(c);
            if (starts != null) starts.add(new float[]{c.x, c.y});
            addMatCargoToGroup(c, group, starts);
        }
    }

    /** Re-evaluate cargo/mat membership and keep Mat contents in sync after a move. */
    private void afterMoveUpdateMats(List<GPiece> moved) {
        if (moved == null || moved.isEmpty()) return;
        ensureOnlineIds();
        Set<GPiece> movedSet = java.util.Collections.newSetFromMap(
            new java.util.IdentityHashMap<GPiece, Boolean>());
        movedSet.addAll(moved);
        Set<String> movedIds = new HashSet<String>();
        for (GPiece p : moved) {
            if (p != null && p.vassalId != null) movedIds.add(p.vassalId);
        }
        // Cargo whose Mat was moved along with it keeps its membership.
        for (GPiece p : moved) {
            if (p == null) continue;
            Trait mc = p.findTrait("matPiece");
            if (mc == null) continue;
            boolean kept = false;
            if (mc.mcMatId != null && !mc.mcMatId.isEmpty()) {
                GPiece mat = pieceById(mc.mcMatId);
                if (mat != null && movedSet.contains(mat) && isMatPiece(mat)) {
                    Trait mt = mat.findTrait("mat");
                    if (mt != null && mt.matContents.contains(p.vassalId)) {
                        kept = true;
                    }
                }
            }
            if (!kept) updateCargoMat(p);
        }
        // Cargo left behind when its Mat moved away is detached.
        for (GPiece p : allPiecesUnique()) {
            if (movedSet.contains(p)) continue;
            Trait mc = p.findTrait("matPiece");
            if (mc == null || mc.mcMatId == null || mc.mcMatId.isEmpty()) continue;
            if (movedIds.contains(mc.mcMatId)) updateCargoMat(p);
        }
    }

    private Trait findAttachmentByName(GPiece p, String name) {
        if (p == null) return null;
        for (Trait t : p.traits) {
            if ("attach".equals(t.kind) && (name == null ? t.attachName == null : name.equals(t.attachName))) {
                return t;
            }
        }
        return null;
    }

    private void autoAttachPieces(List<GPiece> added) {
        if (added == null || added.isEmpty()) return;
        ensureOnlineIds();
        List<GPiece> all = allPiecesUnique();
        for (GPiece q : all) {
            if (q == null) continue;
            for (Trait ta : q.findTraits("attach")) {
                if (!ta.autoAttach) continue;
                if (ta.allowSelfAttach && q.vassalId != null && !ta.attachContents.contains(q.vassalId)) {
                    ta.attachContents.add(q.vassalId);
                }
                for (GPiece other : all) {
                    if (other == null || other == q) continue;
                    if (findAttachmentByName(other, ta.attachName) == null) continue;
                    if (other.vassalId != null && !other.vassalId.isEmpty()
                        && !ta.attachContents.contains(other.vassalId)) {
                        ta.attachContents.add(other.vassalId);
                    }
                }
            }
        }
    }

    private GPiece matForPiece(GPiece q) {
        if (q == null) return null;
        if (q.hasKind("mat")) return q;
        Trait mc = q.findTrait("matPiece");
        if (mc == null || mc.mcMatId == null || mc.mcMatId.isEmpty() || module == null) return null;
        return module.lookupPiece(mc.mcMatId);
    }

    private boolean candidateInDeck(GPiece q, String deckName) {
        if (q == null || q.vassalId == null || q.vassalId.isEmpty() || deckName == null) return false;
        if (restoreContainers == null) return false;
        for (Map.Entry<String, ContainerInfo> en : restoreContainers.entrySet()) {
            ContainerInfo c = en.getValue();
            if (c == null || !c.deck || c.children == null || !c.children.contains(q.vassalId)) continue;
            VmodModule.DrawPileDef dp = deckConfigFor(c);
            String dn = dp == null ? (c.deckType == null ? "" : c.deckType) : (dp.name == null ? "" : dp.name);
            if (deckName.equals(dn) || deckName.equals(en.getKey())) return true;
        }
        return false;
    }

    /** Evaluate Attachment GlobalCommandTarget (Counter GKC fast match) for candidate q relative to source. */
    private boolean matchesAttachmentTarget(GPiece q, GPiece source, Trait t) {
        if (q == null || t == null || t.attachTarget == null || t.attachTarget.isEmpty()) return true;
        if (t.gktFastLocation) {
            String type = t.gktType == null ? "MAP" : t.gktType;
            VmodModule.MapDef qMap = ownerMapFor(q);
            VmodModule.MapDef pMap = ownerMapFor(source);
            if ("CURSTACK".equals(type)) {
                if (qMap != pMap || !sameStackPos(q, source)) return false;
            } else if ("CURMAP".equals(type)) {
                if (qMap != pMap) return false;
            } else if ("CURZONE".equals(type)) {
                String qz = module != null && module.scriptEnv != null ? module.scriptEnv.zoneNameScript(q) : "";
                String pz = module != null && module.scriptEnv != null ? module.scriptEnv.zoneNameScript(source) : "";
                if (!qz.equals(pz)) return false;
            } else if ("CURLOC".equals(type)) {
                String ql = qMap == null ? "" : counterDetailLocation(qMap, q.x, q.y);
                String pl = pMap == null ? "" : counterDetailLocation(pMap, source.x, source.y);
                if (!ql.equals(pl)) return false;
            } else if ("MAP".equals(type)) {
                String want = evalFormattedValue(t.gktMap, source);
                VmodModule.MapDef tm = module == null ? null : module.findMap(want);
                if (tm != null) {
                    if (qMap != tm) return false;
                } else if (qMap == null || !(want.equals(qMap.name) || want.equals(qMap.fileName))) {
                    return false;
                }
            } else if ("ZONE".equals(type)) {
                String wantMap = evalFormattedValue(t.gktMap, source);
                VmodModule.MapDef tm = wantMap.isEmpty() || module == null ? null : module.findMap(wantMap);
                if (tm != null && qMap != tm) return false;
                String wantZone = evalFormattedValue(t.gktZone, source);
                String qz = module != null && module.scriptEnv != null ? module.scriptEnv.zoneNameScript(q) : "";
                if (!wantZone.equals(qz)) return false;
            } else if ("LOCATION".equals(type)) {
                String wantMap = evalFormattedValue(t.gktMap, source);
                VmodModule.MapDef tm = wantMap.isEmpty() || module == null ? null : module.findMap(wantMap);
                if (tm != null && qMap != tm) return false;
                String wantLoc = evalFormattedValue(t.gktLocation, source);
                String ql = qMap == null ? "" : counterDetailLocation(qMap, q.x, q.y);
                if (!wantLoc.equals(ql)) return false;
            } else if ("XY".equals(type)) {
                String wantMap = evalFormattedValue(t.gktMap, source);
                VmodModule.MapDef tm = wantMap.isEmpty() || module == null ? null : module.findMap(wantMap);
                if (tm != null && qMap != tm) return false;
                float tx = parseIntOr(evalFormattedValue(t.gktX, source), 0);
                float ty = parseIntOr(evalFormattedValue(t.gktY, source), 0);
                if (Math.abs(q.x - tx) > 0.6f || Math.abs(q.y - ty) > 0.6f) return false;
            } else if ("DECK".equals(type)) {
                String wantDeck = evalFormattedValue(t.gktDeck, source);
                if (!candidateInDeck(q, wantDeck)) return false;
            } else if ("CURMAT".equals(type)) {
                GPiece ma = matForPiece(source);
                GPiece mb = matForPiece(q);
                if (ma == null || ma != mb) return false;
            } else if ("CURATTACH".equals(type)) {
                String wantName = evalFormattedValue(t.gktAttachment, source);
                String wantId = evalFormattedValue(t.gktAttachmentId, source);
                boolean ok = false;
                for (Trait at : source.findTraits("attach")) {
                    if (at == null) continue;
                    if (!wantName.isEmpty() && !wantName.equals(at.attachName)) continue;
                    if (q.vassalId != null && at.attachContents.contains(q.vassalId)
                        && (wantId.isEmpty() || wantId.equals(q.getName()))) {
                        ok = true;
                        break;
                    }
                }
                if (!ok) return false;
            }
        }
        if (t.gktFastProperty && t.gktProperty != null && !t.gktProperty.trim().isEmpty()) {
            String propName = evalFormattedValue(t.gktProperty, source);
            String fastValue = evalFormattedValue(t.gktValue, source);
            Object prop = q.getProperty(propName);
            String value = prop == null ? null : String.valueOf(prop);
            String cmp = t.gktCompare == null ? "EQUALS" : t.gktCompare.toUpperCase(java.util.Locale.ROOT);
            if ("EQUALS".equals(cmp)) return fastValue.equals(value);
            if ("NOT_EQUALS".equals(cmp)) return !fastValue.equals(value);
            if (value == null) return false;
            if ("MATCH".equals(cmp) || "NOT_MATCH".equals(cmp)) {
                try {
                    boolean m = java.util.regex.Pattern.compile(fastValue).matcher(value).matches();
                    return "MATCH".equals(cmp) ? m : !m;
                } catch (Exception e) {
                    return false;
                }
            }
            double num = 0; boolean fnum = false, vnum = false;
            try { num = Double.parseDouble(value); vnum = true; } catch (Exception ignored) {}
            double fval = 0;
            try { fval = Double.parseDouble(fastValue); fnum = true; } catch (Exception ignored) {}
            if (fnum && vnum) {
                if ("GREATER".equals(cmp)) return num > fval;
                if ("GREATER_EQUALS".equals(cmp)) return num >= fval;
                if ("LESS".equals(cmp)) return num < fval;
                if ("LESS_EQUALS".equals(cmp)) return num <= fval;
            } else {
                int c = value.compareTo(fastValue);
                if ("GREATER".equals(cmp)) return c > 0;
                if ("GREATER_EQUALS".equals(cmp)) return c >= 0;
                if ("LESS".equals(cmp)) return c < 0;
                if ("LESS_EQUALS".equals(cmp)) return c <= 0;
            }
        }
        return true;
    }

    private void handleAttachmentKey(GPiece p, Trait t, String keyId) {
        String kAttach = t.attachKeyId == null || t.attachKeyId.isEmpty()
            ? "X:attach:" + System.identityHashCode(t) + ":a" : t.attachKeyId;
        String kClear = t.clearAllKeyId == null || t.clearAllKeyId.isEmpty()
            ? "X:attach:" + System.identityHashCode(t) + ":c" : t.clearAllKeyId;
        String kMatch = t.clearMatchingKeyId == null || t.clearMatchingKeyId.isEmpty()
            ? "X:attach:" + System.identityHashCode(t) + ":m" : t.clearMatchingKeyId;
        ensureOnlineIds();
        if (kAttach.equals(keyId) && !t.attachCommandName.isEmpty()) {
            if ("clear".equals(t.beforeAttach)) t.attachContents.clear();
            String filter = t.attachFilter == null ? "" : t.attachFilter;
            float range = t.attachFixedRange ? t.attachRange
                : parseIntOr(formatText(t.attachRangeProperty, p), t.attachRange);
            float unit = gridUnitForMap(map);
            List<GPiece> all = new ArrayList<GPiece>();
            if (t.attachRestrictRange) all.addAll(pieces);
            else all.addAll(allPiecesUnique());
            int added = 0;
            for (GPiece q : all) {
                if (q == null || q == p) {
                    if (q == p && !t.allowSelfAttach) continue;
                }
                if (q.vassalId == null || q.vassalId.isEmpty()) continue;
                if (t.attachRestrictRange && map != null && !pieces.contains(q)) continue;
                if (!matchesFilter(q, filter)) continue;
                if (!matchesAttachmentTarget(q, p, t)) continue;
                if (t.attachRestrictRange) {
                    float dx = q.x - p.x;
                    float dy = q.y - p.y;
                    float maxD = range * unit;
                    if (dx * dx + dy * dy > maxD * maxD) continue;
                }
                if (t.attachContents.contains(q.vassalId)) continue;
                t.attachContents.add(q.vassalId);
                added++;
                Trait targetAttach = findAttachmentByName(q, t.attachName);
                if (targetAttach != null && (t.autoAttach || !"nothing".equals(targetAttach.onAttach))) {
                    if (p.vassalId != null && !p.vassalId.isEmpty()
                        && !targetAttach.attachContents.contains(p.vassalId)) {
                        targetAttach.attachContents.add(p.vassalId);
                    }
                    if (t.autoAttach || "attachAll".equals(targetAttach.onAttach)) {
                        for (String prev : new ArrayList<String>(t.attachContents)) {
                            if (prev.equals(q.vassalId)) continue;
                            if (!targetAttach.attachContents.contains(prev)) targetAttach.attachContents.add(prev);
                        }
                    }
                }
            }
            addLog("[附加] " + p.getName() + " 附加了 " + added + " 个棋子");
        } else if (kClear.equals(keyId) && !t.clearAllCommandName.isEmpty()) {
            List<String> old = new ArrayList<String>(t.attachContents);
            t.attachContents.clear();
            if ("remove".equals(t.onDetach)) {
                for (String id : old) {
                    GPiece q = pieceById(id);
                    Trait oa = findAttachmentByName(q, t.attachName);
                    if (oa != null && p.vassalId != null) oa.attachContents.remove(p.vassalId);
                }
            }
            addLog("[附加] " + p.getName() + " 清空附加");
        } else if (kMatch.equals(keyId) && !t.clearMatchingCommandName.isEmpty()) {
            String filter = t.clearMatchingFilter == null ? "" : t.clearMatchingFilter;
            List<String> keep = new ArrayList<String>();
            int removed = 0;
            for (String id : t.attachContents) {
                GPiece q = pieceById(id);
                if (q != null && matchesFilter(q, filter)) {
                    removed++;
                    if ("remove".equals(t.onDetach)) {
                        Trait oa = findAttachmentByName(q, t.attachName);
                        if (oa != null && p.vassalId != null) oa.attachContents.remove(p.vassalId);
                    }
                } else {
                    keep.add(id);
                }
            }
            t.attachContents.clear();
            t.attachContents.addAll(keep);
            addLog("[附加] " + p.getName() + " 移除匹配附加 " + removed + " 个");
        }
    }

    private void handleEmbellishmentKey(GPiece p, Trait t, String keyId) {
        boolean matchAct = !t.alwaysActive && !t.activateKeyId.isEmpty() && t.activateKeyId.equals(keyId);
        boolean matchUp = !t.upKeyId.isEmpty() && t.upKeyId.equals(keyId);
        boolean matchDown = !t.downKeyId.isEmpty() && t.downKeyId.equals(keyId);
        boolean matchReset = !t.resetKeyId.isEmpty() && t.resetKeyId.equals(keyId);
        boolean matchRnd = !t.followProperty && !t.rndKeyId.isEmpty() && t.rndKeyId.equals(keyId);
        if (!(matchAct || matchUp || matchDown || matchReset || matchRnd)) {
            return;
        }
        if (matchAct) {
            t.value = -t.value;
        }
        if (t.followProperty) {
            return;
        }
        if (matchRnd && t.nValues() > 0) {
            int val = 1 + (int) (Math.random() * t.nValues());
            t.value = t.value >= 0 ? val : -val;
        }
        int n = t.nValues();
        if (n <= 0) {
            return;
        }
        if (matchUp) {
            int val = Math.abs(t.value) + 1;
            if (val > n) {
                val = t.loopLevels ? 1 : n;
            }
            t.value = t.value >= 0 ? val : -val;
        }
        if (matchDown) {
            int val = Math.abs(t.value) - 1;
            if (val < 1) {
                val = t.loopLevels ? n : 1;
            }
            t.value = t.value >= 0 ? val : -val;
        }
        if (matchReset) {
            int lvl = parseIntOr(formatText(t.resetLevel, p), 1);
            int av = Math.max(1, Math.min(n, Math.abs(lvl)));
            t.value = lvl > 0 ? av : -av;
        }
    }

    private void handleMarkMovedKey(GPiece p, Trait t, String keyId) {
        if (!t.keyId.isEmpty() && t.keyId.equals(keyId)) {
            // Desktop sets Properties.MOVED on the entire piece; Footprint
            // clears (or initializes) its movement trail on the same call.
            p.setMovedState(!t.hasMoved);
        } else if (!t.keyTrueId.isEmpty() && t.keyTrueId.equals(keyId)) {
            p.setMovedState(true);
        } else if (!t.keyFalseId.isEmpty() && t.keyFalseId.equals(keyId)) {
            p.setMovedState(false);
        }
    }

    private static class SendTarget {
        VmodModule.MapDef map;
        float x;
        float y;
    }

    private void drawSetupBoardLines(Canvas canvas, VmodModule.MapDef md, float pxScale) {
        if (md == null || md.boards.isEmpty()) return;
        float[][] lay = layoutBoards(md, null);
        boolean any = false;
        for (VmodModule.BoardDef bd : md.boards) {
            if (bd != null && bd.setupBoard && !bd.setupLines.isEmpty()) { any = true; break; }
        }
        if (!any) return;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFF000000);
        for (int bi = 0; bi < md.boards.size() && bi < lay.length; bi++) {
            VmodModule.BoardDef bd = md.boards.get(bi);
            if (bd == null || !bd.setupBoard || bd.setupLines.isEmpty()) continue;
            float left = lay[bi][0], top = lay[bi][1];
            float bw = lay[bi][2], bh = lay[bi][3];
            boolean rotated = isBoardReversed(bd);
            if (rotated) {
                canvas.save();
                canvas.rotate(180f, left + bw / 2f, top + bh / 2f);
            }
            for (VmodModule.BoardDef.SetupLine line : bd.setupLines) {
                if (line == null || line.text == null || line.text.isEmpty()) continue;
                int font = line.font;
                float size = font == 2 ? 20f : 16f;
                p.setTextSize(size);
                p.setTypeface(font == 1 || font == 2 ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                canvas.drawText(line.text, left + 10f, top + line.y, p);
            }
            if (rotated) canvas.restore();
        }
    }

    private void drawOcsZones(Canvas canvas, VmodModule.MapDef md, List<GPiece> list) {
        if (module == null || md == null || list == null || !module.ocs.present) return;
        if (md.name == null || !md.name.equals(module.ocs.mainMapName)) return;
        for (GPiece p : list) {
            if (p == null || p.getOcsSecurity() == OcsRuntime.OCS_HIDDEN) continue;
            Trait t = OcsRuntime.ocsTrait(p);
            if (t == null) continue;
            int side = t.ocsSide;
            if (side < 0 || side > 1) continue;
            int color = 0;
            int radius = 0;
            if (t.ocsAttackCapable && p.ocsHasZOC && module.ocs.showZOCs[side]) {
                color = 0x4DFF0000; radius = 1;
            } else if (t.ocsAirbase && p.ocsHasPZ && module.ocs.showPZs[side]) {
                color = 0x4D00FF00; radius = 10;
            } else if (t.ocsHq && module.ocs.showHQs[side]) {
                color = 0x4D0000FF; radius = 1;
            }
            if (radius <= 0 || color == 0) continue;
            Path shape = buildAoePath(md, p, radius);
            if (shape == null) continue;
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color);
            canvas.drawPath(shape, paint);
        }
    }

    private void updateOcsIdentityUi() {
        if (module == null || !module.ocs.present) return;
        module.ocs.userIdChanged(localPlayerName == null ? "玩家" : localPlayerName, "");
    }

    private void applyTerrainAreaToggle(GPiece p, Trait t) {
        if (p == null || t == null) return;
        VmodModule.MapDef md = ownerMapFor(p);
        if (md == null || t.terrainShaderName == null) return;
        for (VmodModule.MapShaderDef s : md.mapShaders) {
            if (s == null || !t.terrainShaderName.equals(s.name)) continue;
            if (t.terrainActive) {
                t.terrainPrevShaderVisible = s.visible;
                if (s.decoratorTrait != null && s.decoratorTrait != t) {
                    s.decoratorTrait.terrainActive = false;
                }
                s.decoratorTrait = t;
                s.decoratorPiece = p;
                s.visible = true;
            } else if (s.decoratorTrait == t) {
                s.decoratorTrait = null;
                s.decoratorPiece = null;
                s.visible = t.terrainPrevShaderVisible;
            }
            break;
        }
        invalidate();
    }

    private void executeTerrainCounterCommand(GPiece p, Trait t) {
        if (p == null || t == null) return;
        VmodModule.MapDef md = ownerMapFor(p);
        if (md == null) return;
        VmodModule.MapShaderDef s = null;
        for (VmodModule.MapShaderDef cand : md.mapShaders) {
            if (cand != null && cand.terrainShader && t.terrainShaderName != null
                && t.terrainShaderName.equals(cand.name)) {
                s = cand;
                break;
            }
        }
        String cmdName = t.terrainCommandText == null || t.terrainCommandText.isEmpty()
            ? "区域命令" : t.terrainCommandText;
        if (s == null) {
            addLog("[地形] " + p.getName() + "：" + cmdName + "（找不到遮罩）");
            return;
        }
        java.util.Set<Long> hexes = TerrainShaderEngine.computeHexes(this, md, s, p);
        TerrainShaderEngine.GridCtx grid = TerrainShaderEngine.findGrid(this, md);
        if (hexes.isEmpty() || grid == null) {
            addLog("[地形] " + p.getName() + "：" + cmdName + "（没有可选区域）");
            return;
        }
        String keyId = t.terrainGlobalKeyId == null ? "" : t.terrainGlobalKeyId;
        if (keyId.isEmpty()) {
            addLog("[地形] " + p.getName() + "：" + cmdName + "（未配置全局命令键）");
            return;
        }
        String before = snapshotState();
        int count = 0;
        String filterExpr = t.terrainFilter == null ? "" : t.terrainFilter;
        if (filterExpr.indexOf('$') >= 0) filterExpr = expandDollarProps(filterExpr, p);
        undoBatchDepth++;
        try {
            for (GPiece q : allPiecesUnique()) {
                if (q == null) continue;
                if (!filterExpr.trim().isEmpty() && !matchesFilter(q, filterExpr)) continue;
                long h = grid.hexAt(q.x, q.y);
                if (!hexes.contains(h)) continue;
                dispatchKey(q, keyId, 0);
                count++;
            }
        } finally {
            undoBatchDepth--;
        }
        invalidate();
        pruneExpandedStack();
        commitUndo(before);
        addLog("[地形] " + p.getName() + "：" + cmdName + "，影响 " + count + " 枚棋子");
    }

    private void handleAvlSendToKey(GPiece p, Trait t, String keyId) {
        if (t == null) return;
        if (t.avlSendKeyId != null && !t.avlSendKeyId.isEmpty() && t.avlSendKeyId.equals(keyId)) {
            VmodModule.MapDef target = module == null ? null : module.findMap(t.avlSendMap);
            if (target == null) target = map;
            if (target == null) return;
            int offset = 1;
            String off = p.getProperty("Offset");
            if (off != null && !off.trim().isEmpty()) {
                try { offset = Integer.parseInt(off.trim()); } catch (Exception ignored) {}
            }
            float nx = t.avlSendX + (offset - 1) * 50f;
            float ny = t.avlSendY;
            float[] bo = boardOriginFor(target, t.avlSendBoard);
            nx += bo[0];
            ny += bo[1];
            VmodModule.MapDef cur = ownerMapFor(p);
            t.avlHasBack = true;
            t.avlBackMap = cur == null ? "" : cur.name;
            t.avlBackX = p.x;
            t.avlBackY = p.y;
            if (cur == target) {
                float ox = p.x, oy = p.y;
                p.x = nx;
                p.y = ny;
                if (map != null && cur == map) p.recordTrailMove(map.name, ox, oy, map.name);
            } else {
                movePieceToRaw(p, target.name, nx, ny);
            }
            applyMapMoveKey(target, java.util.Collections.singletonList(p));
            addLog("[系统] " + p.getName() + " → 地图 " + target.name);
            invalidate();
        } else if (t.avlBackKeyId != null && !t.avlBackKeyId.isEmpty() && t.avlBackKeyId.equals(keyId) && t.avlHasBack) {
            VmodModule.MapDef back = module == null || t.avlBackMap == null ? null : module.findMap(t.avlBackMap);
            if (back == null) back = map;
            if (back != null) {
                VmodModule.MapDef cur = ownerMapFor(p);
                if (cur == back) {
                    p.x = t.avlBackX;
                    p.y = t.avlBackY;
                } else {
                    movePieceToRaw(p, back.name, t.avlBackX, t.avlBackY);
                }
                applyMapMoveKey(back, java.util.Collections.singletonList(p));
            }
            t.avlHasBack = false;
            invalidate();
        }
    }

    private void handleSendToKey(GPiece p, Trait t, String keyId) {
        boolean send = !t.sendKeyId.isEmpty() && t.sendKeyId.equals(keyId);
        boolean back = !t.sendBackKeyId.isEmpty() && t.sendBackKeyId.equals(keyId);
        if (!send && !back) {
            return;
        }
        if (back) {
            if (t.hasBack) {
                String bm = t.backMap;
                int bx = t.backX;
                int by = t.backY;
                t.hasBack = false;
                movePieceTo(p, bm, bx, by);
            }
            return;
        }
        String destType = t.sendDestination == null || t.sendDestination.isEmpty()
            ? "L" : t.sendDestination.substring(0, 1).toUpperCase();
        String mapId = formatValue(t.sendMap, p);
        VmodModule.MapDef target = module == null ? null : module.findMap(mapId);
        if (target == null) {
            target = map;
        }
        VmodModule.MapDef destMap = target;
        float destX;
        float destY;
        if ("L".equals(destType)) {
            destX = parseIntOr(formatValue(t.sendX, p), 0);
            destY = parseIntOr(formatValue(t.sendY, p), 0);
            float[] bo = boardOriginFor(target, formatValue(t.sendBoard, p));
            destX += bo[0];
            destY += bo[1];
        } else if ("Z".equals(destType)) {
            String zoneName = formatValue(t.sendZone, p);
            float[] c = zoneCenterFor(target, zoneName);
            if (c == null) {
                addLog("[系统] " + p.getName() + "：找不到目标区域(Zone) " + zoneName);
                return;
            }
            destX = c[0];
            destY = c[1];
        } else if ("R".equals(destType)) {
            String regionName = formatValue(t.sendRegion, p);
            float[] c = regionOriginFor(target, regionName);
            if (c == null) {
                addLog("[系统] " + p.getName() + "：找不到目标区域(Region) " + regionName);
                return;
            }
            destX = c[0];
            destY = c[1];
        } else if ("G".equals(destType)) {
            String gridLoc = formatValue(t.sendGridLocation, p);
            String boardName = formatValue(t.sendBoard, p);
            float[] c = gridLocationFor(target, boardName, gridLoc);
            if (c == null) {
                addLog("[系统] " + p.getName() + "：找不到格子位置 " + gridLoc);
                return;
            }
            destX = c[0];
            destY = c[1];
        } else if ("A".equals(destType) || "C".equals(destType) || "N".equals(destType)) {
            SendTarget st = findSendToCounter(p, target, t.sendPropertyFilter, destType);
            if (st == null) {
                addLog("[系统] " + p.getName() + "：找不到符合条件的传送目标棋子");
                return;
            }
            destMap = st.map;
            destX = st.x;
            destY = st.y;
        } else {
            addLog("[系统] " + p.getName() + "：暂不支持该传送目标类型(" + destType + ")");
            return;
        }
        int xi = parseIntOr(formatValue(t.sendXIndex, p), 0);
        int yi = parseIntOr(formatValue(t.sendYIndex, p), 0);
        int xo = parseIntOr(formatValue(t.sendXOffset, p), 1);
        int yo = parseIntOr(formatValue(t.sendYOffset, p), 1);
        destX += xi * xo;
        destY += yi * yo;
        VmodModule.MapDef ownerMap = ownerMapFor(p);
        t.backMap = ownerMap == null ? (map == null ? "" : map.name) : ownerMap.name;
        t.backX = (int) Math.round(p.x);
        t.backY = (int) Math.round(p.y);
        t.hasBack = true;
        if (destMap == null || (ownerMap != null && destMap == ownerMap)) {
            VmodModule.MapDef curMap = ownerMap != null ? ownerMap : destMap;
            float preX = p.x;
            float preY = p.y;
            float[] sn = (p.ignoresGrid() || (curMap != null && curMap.playerHand))
                ? new float[]{destX, destY} : snapWorld(destX, destY);
            p.x = sn[0];
            p.y = sn[1];
            if (curMap != null) settleDeckAfterMove(p, curMap);
            if (ownerMap != null && (preX != p.x || preY != p.y)) {
                if (sendToLocationMoveTrails) {
                    p.recordTrailMove(ownerMap.name, preX, preY, ownerMap.name);
                }
            }
            addLog("[系统] " + p.getName() + " → (" + Math.round(p.x) + "," + Math.round(p.y) + ")");
        } else {
            movePieceTo(p, destMap.name, destX, destY);
        }
        applyMapMoveKey(destMap, java.util.Collections.singletonList(p));
    }

    private float[] zoneCenterFor(VmodModule.MapDef md, String zoneName) {
        if (md == null || zoneName == null || zoneName.isEmpty()) {
            return null;
        }
        float[][] lay = layoutBoards(md, null);
        for (int bi = 0; bi < md.boards.size() && bi < lay.length; bi++) {
            VmodModule.BoardDef bd = md.boards.get(bi);
            float bx = lay[bi][0], by = lay[bi][1];
            float bw = lay[bi][2], bh = lay[bi][3];
            for (VmodModule.ZoneInfo zi : bd.zoneInfos) {
                if (zoneName.equals(zi.name)) {
                    return boardGridToWorld(bd, bx, by, bw, bh, zi.cx, zi.cy);
                }
            }
        }
        return null;
    }

    private float[] gridLocationFor(VmodModule.MapDef md, String boardName, String loc) {
        if (md == null || loc == null || loc.trim().isEmpty()) {
            return null;
        }
        float[][] lay = layoutBoards(md, null);
        for (int bi = 0; bi < md.boards.size() && bi < lay.length; bi++) {
            VmodModule.BoardDef bd = md.boards.get(bi);
            float bx = lay[bi][0], by = lay[bi][1];
            float bw = lay[bi][2], bh = lay[bi][3];
            if (boardName == null || boardName.isEmpty() || boardName.equals(bd.name)) {
                float[] p = GridSnap.resolveBoardLocation(bd, loc.trim(), bw, bh);
                if (p != null) {
                    return boardGridToWorld(bd, bx, by, bw, bh, p[0], p[1]);
                }
            }
        }
        return null;
    }

    /** Resolve a SetupStack using grid/region location (VASSAL useGridLocation=true). */
    private float[] setupGridPosition(VmodModule.MapDef md, VmodModule.SetupPiece sp) {
        if (md == null || sp == null || !sp.useGridLocation
            || sp.location == null || sp.location.trim().isEmpty()) {
            return null;
        }
        float[][] lay = layoutBoards(md, null);
        for (int bi = 0; bi < md.boards.size() && bi < lay.length; bi++) {
            VmodModule.BoardDef bd = md.boards.get(bi);
            float bx = lay[bi][0], by = lay[bi][1];
            float bw = lay[bi][2], bh = lay[bi][3];
            if (sp.boardName == null || sp.boardName.isEmpty() || sp.boardName.equals(bd.name)) {
                float[] p = GridSnap.resolveBoardLocation(bd, sp.location.trim(), bw, bh);
                if (p != null) return boardGridToWorld(bd, bx, by, bw, bh, p[0], p[1]);
            }
        }
        return null;
    }

    /** Apply the map's moveKey (apply-on-move named keystroke) to pieces that just moved. */
    private int moveKeyDispatchDepth;

    private void applyMapMoveKey(VmodModule.MapDef md, List<GPiece> moved) {
        if (md == null || moved == null || moved.isEmpty()) return;
        if (md.moveKey == null || md.moveKey.trim().isEmpty()) return;
        if (moveKeyDispatchDepth >= 8) return;
        String keyId = PieceDecoder.parseKeyId(md.moveKey);
        if (keyId.isEmpty()) return;
        List<GPiece> copy = new ArrayList<>(moved);
        moveKeyDispatchDepth++;
        try {
            for (GPiece q : copy) {
                if (q != null) dispatchKey(q, keyId, 0);
            }
        } finally {
            moveKeyDispatchDepth--;
        }
    }

    /**
     * Port of PieceMover's "Mark All Pieces Unmoved" button/hotkey:
     * clears the moved state of every piece on the map and emits the map's report.
     */
    public void applyMapMarkUnmoved(VmodModule.MapDef md) {
        if (md == null || module == null) return;
        if ("Never".equalsIgnoreCase(md.markMovedOption)) return;
        List<GPiece> list = md == map ? pieces : piecesForMap(md);
        if (list == null) return;
        boolean any = false;
        for (GPiece p : list) {
            if (p == null) continue;
            for (Trait t : p.traits) {
                if ("markmoved".equals(t.kind) && t.hasMoved) {
                    any = true;
                    break;
                }
                // Footprint trails are cleared together with moved markers by
                // desktop VASSAL's Mark All Pieces Unmoved button (even a
                // single-point trail between the previous and current hex).
                if ("footprint".equals(t.kind)) {
                    any = true;
                    break;
                }
            }
            if (any) break;
        }
        if (any) {
            String before = snapshotState();
            for (GPiece p : list) {
                if (p == null) continue;
                p.setMovedState(false);
            }
            if (!lastMovedPieces.isEmpty()) lastMovedPieces.clear();
            invalidate();
            commitUndo(before);
        } else if (!lastMovedPieces.isEmpty()) {
            lastMovedPieces.clear();
            invalidate();
        }
        String fmt = md.markUnmovedReport == null ? "" : md.markUnmovedReport;
        if (!fmt.trim().isEmpty()) {
            String report = fmt
                .replace("$MapName$", md.name == null ? "" : md.name)
                .replace("$mapName$", md.name == null ? "" : md.name)
                .replace("$map$", md.name == null ? "" : md.name);
            report = formatWithGlobals(report);
            if (!report.trim().isEmpty()) {
                if (!report.startsWith("*")) report = "* " + report;
                addReportLog(report);
            }
        }
    }

    /** Map-level hotkeys: show/hide map windows and Mark All Pieces Unmoved. */
    public boolean handleMapHotkey(String keyId) {
        if (module == null || keyId == null || keyId.isEmpty()) return false;
        for (VmodModule.MapDef md : module.maps) {
            if (md == null) continue;
            if (keyId.equals(PieceDecoder.parseKeyId(md.markUnmovedHotkey))) {
                applyMapMarkUnmoved(md);
                return true;
            }
            if (keyId.equals(PieceDecoder.parseKeyId(md.showKey))) {
                if (md != map) openMapWindow(md);
                return true;
            }
            if (keyId.equals(PieceDecoder.parseKeyId(md.hideKey))) {
                MapWindow mw = findMapWindow(md);
                if (mw != null) closeMapWindow(mw);
                return true;
            }
        }
        return false;
    }

    private float[] regionOriginFor(VmodModule.MapDef md, String regionName) {
        if (md == null || regionName == null || regionName.isEmpty()) {
            return null;
        }
        float[][] lay = layoutBoards(md, null);
        for (int bi = 0; bi < md.boards.size() && bi < lay.length; bi++) {
            VmodModule.BoardDef bd = md.boards.get(bi);
            float bx = lay[bi][0], by = lay[bi][1];
            float bw = lay[bi][2], bh = lay[bi][3];
            GridArea[] grids = new GridArea[bd.zones.size() + 1];
            for (int i = 0; i < bd.zones.size(); i++) {
                grids[i] = bd.zones.get(i);
            }
            grids[bd.zones.size()] = bd.backgroundGrid;
            for (GridArea g : grids) {
                if (g == null || g.gridType != GridArea.TYPE_REGION) {
                    continue;
                }
                for (int i = 0; i < g.regions.size() && i < g.regionNames.size(); i++) {
                    if (regionName.equals(g.regionNames.get(i))) {
                        float[] r = g.regions.get(i);
                        return boardGridToWorld(bd, bx, by, bw, bh, r[0], r[1]);
                    }
                }
            }
        }
        return null;
    }

    private SendTarget findSendToCounter(GPiece p, VmodModule.MapDef preferredMap,
                                         String filter, String destType) {
        if (module == null) {
            return null;
        }
        ensureAllMapsLoadedForActions();
        java.util.List<SendTarget> cands = new java.util.ArrayList<>();
        java.util.Set<GPiece> seen = new java.util.HashSet<>();
        for (VmodModule.MapDef md : module.maps) {
            List<GPiece> list;
            if (md == map) {
                list = pieces;
            } else {
                list = mapPieces.get(md.name);
            }
            if (list == null) {
                continue;
            }
            for (GPiece q : list) {
                if (q == p || !seen.add(q)) {
                    continue;
                }
                if (!matchesFilter(q, filter)) {
                    continue;
                }
                SendTarget st = new SendTarget();
                st.map = md;
                st.x = q.x;
                st.y = q.y;
                cands.add(st);
            }
        }
        if (cands.isEmpty()) {
            return null;
        }
        if ("A".equals(destType)) {
            return cands.get(0);
        }
        if ("N".equals(destType)) {
            SendTarget best = cands.get(0);
            double bestD = Double.MAX_VALUE;
            for (SendTarget st : cands) {
                boolean same = st.map == (preferredMap == null ? map : preferredMap);
                double dx = st.x - p.x;
                double dy = st.y - p.y;
                double d = dx * dx + dy * dy + (same ? 0 : 1e12);
                if (d < bestD) {
                    bestD = d;
                    best = st;
                }
            }
            return best;
        }
        for (SendTarget st : cands) {
            boolean samePlace = st.map == map && Math.abs(st.x - p.x) <= 0.5f && Math.abs(st.y - p.y) <= 0.5f;
            if (!samePlace) {
                return st;
            }
        }
        return cands.get(0);
    }

    private float boardOffsetFor(VmodModule.MapDef md, String boardName) {
        return boardOriginFor(md, boardName)[0];
    }

    /** Board origin {x,y} in map world coordinates (edge-buffer origin when not found). */
    private float[] boardOriginFor(VmodModule.MapDef md, String boardName) {
        if (md == null) {
            return new float[]{0f, 0f};
        }
        float ox = Math.max(0, md.edgeWidth);
        float oy = Math.max(0, md.edgeHeight);
        if (boardName == null || boardName.isEmpty()) {
            return new float[]{ox, oy};
        }
        float[][] lay = layoutBoards(md, null);
        for (int i = 0; i < md.boards.size() && i < lay.length; i++) {
            if (boardName.equals(md.boards.get(i).name)) {
                return new float[]{lay[i][0], lay[i][1]};
            }
        }
        return new float[]{ox, oy};
    }

    private void movePieceTo(GPiece p, String targetMapName, float nx, float ny) {
        VmodModule.MapDef target = module.findMap(targetMapName);
        if (target == null) {
            p.x = nx;
            p.y = ny;
            return;
        }
        VmodModule.MapDef ownerMap = ownerMapFor(p);
        if (ownerMap != null && ownerMap.name.equals(target.name)) {
            if (!p.ignoresGrid() && !ownerMap.playerHand) {
                float[] sn = snapWorld(nx, ny);
                nx = sn[0];
                ny = sn[1];
            }
            p.x = nx;
            p.y = ny;
            settleDeckAfterMove(p, target);
            return;
        }
        List<GPiece> targetList = piecesForMap(target);
        List<GPiece> fromList = ownerListFor(p);
        if (fromList != null && fromList.remove(p)) {
            removeFromDeck(p);
            if (selected == p) {
                selected = null;
                if (listener != null) {
                    listener.onSelectionChanged(null);
                }
            }
            p.x = nx;
            p.y = ny;
            for (Trait t : p.traits) {
                if ("footprint".equals(t.kind)) {
                    p.resetTrailAtNewMap(t, target.name);
                }
            }
            targetList.add(p);
            settleDeckAfterMove(p, target);
            addLog("[系统] " + p.getName() + " → 地图 " + target.name);
        }
    }

    private void handleAreaKey(GPiece p, Trait t, String keyId) {
        if (t.aoeAlwaysActive) {
            return;
        }
        boolean isActive = t.aoeActive || t.aoeLocallyActive;
        if (t.aoeActivateKeyId != null && !t.aoeActivateKeyId.isEmpty() && t.aoeActivateKeyId.equals(keyId)) {
            if (t.aoeGloballyVisible) {
                t.aoeActive = !t.aoeActive;
                t.aoeLocallyActive = t.aoeActive;
            } else {
                t.aoeLocallyActive = !t.aoeLocallyActive;
            }
            return;
        }
        if (!isActive && t.aoeOnKeyId != null && !t.aoeOnKeyId.isEmpty() && t.aoeOnKeyId.equals(keyId)) {
            if (t.aoeGloballyVisible) {
                t.aoeActive = true;
            }
            t.aoeLocallyActive = true;
            return;
        }
        if (isActive && t.aoeOffKeyId != null && !t.aoeOffKeyId.isEmpty() && t.aoeOffKeyId.equals(keyId)) {
            if (t.aoeGloballyVisible) {
                t.aoeActive = false;
            }
            t.aoeLocallyActive = false;
        }
    }

    private void handleReturnKey(GPiece p, Trait t, String keyId) {
        if (t.returnKeyId == null || t.returnKeyId.isEmpty() || !t.returnKeyId.equals(keyId)) {
            return;
        }
        String deckName = t.returnDeckExpr == null ? "" : formatValue(t.returnDeckExpr, p);
        if (deckName.isEmpty() && t.returnDeckId != null) {
            deckName = t.returnDeckId;
        }
        VmodModule.DrawPileDef dp = module == null ? null : module.findDrawPile(deckName);
        if (dp == null) {
            addLog("[系统] " + p.getName() + "：找不到目标牌堆/盒「" + deckName + "」");
            return;
        }
        if (!deckMayContain(dp, p)) {
            addLog("[牌堆] " + p.getDisplayName() + " 不符合牌堆「" + dp.displayName() + "」的容纳限制");
            return;
        }
        VmodModule.MapDef targetMap = dp.owningBoard == null || dp.owningBoard.isEmpty()
            ? map : module.mapForBoard(dp.owningBoard);
        if (targetMap == null) {
            targetMap = map;
        }
        float[] bo = boardOriginFor(targetMap, dp.owningBoard);
        float tx = bo[0] + dp.x + Math.max(0f, dp.width / 2f);
        float ty = bo[1] + dp.y + Math.max(0f, dp.height / 2f);
        boolean locationChanged = targetMap != map || Math.abs(p.x - tx) > 0.001f || Math.abs(p.y - ty) > 0.001f;
        if (targetMap == map) {
            float preX = p.x;
            float preY = p.y;
            p.x = tx;
            p.y = ty;
            if (map != null && (preX != p.x || preY != p.y)) {
                p.recordTrailMove(map.name, preX, preY, map.name);
            }
        } else {
            movePieceToRaw(p, targetMap.name, tx, ty);
        }
        if (locationChanged) {
            applyMapMoveKey(targetMap, java.util.Collections.singletonList(p));
        }
        addLog("[系统] " + p.getDisplayName() + " 返回牌堆/盒：" + dp.displayName());
    }

    private String resolveMarkerDef(Trait t, String[] entryOut) {
        String spec = t.placeMarkerSpec == null ? "" : t.placeMarkerSpec;
        if (spec.startsWith("+/")) {
            return spec;
        }
        if (module != null) {
            int colon = spec.lastIndexOf(':');
            String leaf = colon >= 0 ? spec.substring(colon + 1) : spec;
            for (VmodModule.PalettePiece pp : module.palette) {
                if (leaf.equals(pp.entryName) && pp.pieceDef != null && pp.pieceDef.contains("+/")) {
                    if (entryOut != null && entryOut.length > 0) {
                        entryOut[0] = pp.entryName;
                    }
                    return pp.pieceDef;
                }
            }
        }
        return null;
    }

    private void handleReplaceKey(GPiece p, Trait t, String keyId) {
        if (t.placeKeyId == null || t.placeKeyId.isEmpty() || !t.placeKeyId.equals(keyId)) {
            return;
        }
        String[] entryOut = new String[]{""};
        String defText = resolveMarkerDef(t, entryOut);
        if (defText == null) {
            addLog("[系统] " + p.getName() + "：找不到替换模板 " + t.placeMarkerSpec);
            return;
        }
        List<Trait> traits = PieceDecoder.decode(module, defText);
        if (traits.isEmpty()) {
            return;
        }
        GPiece np = new GPiece(module, defText, traits, p.x, p.y);
        np.entryName = entryOut[0];
        if (t.placeMatchRotation) matchReplacementTraits(p, t, np);
        int idx = pieces.indexOf(p);
        if (idx >= 0) {
            pieces.set(idx, np);
        } else {
            pieces.add(np);
        }
        if (p.vassalId != null) pruneTraitRefs(p.vassalId);
        arrangeReplacedMarker(np, t);
        if (selected == p) {
            selected = np;
        }
        if (t.placeAfterBurnerKeyId != null && !t.placeAfterBurnerKeyId.isEmpty()) {
            dispatchKey(np, t.placeAfterBurnerKeyId, 0);
        }
        addLog("[系统] " + p.getName() + " 替换为：" + np.getName());
    }

    /** Desktop Replace.matchTraits: copy matching trait states when "Match Rotation" is enabled. */
    private void matchReplacementTraits(GPiece src, Trait replaceTrait, GPiece marker) {
        if (src == null || src.traits == null || marker == null || marker.traits == null) return;
        int baseStart = 0;
        if (replaceTrait != null && replaceTrait.placeAbove) {
            for (int i = 0; i < src.traits.size(); i++) {
                if (src.traits.get(i) == replaceTrait) {
                    baseStart = i;
                    break;
                }
            }
        }
        boolean copyDpsByName = replaceTrait != null && replaceTrait.placeCopyDpsByName;
        for (Trait mt : marker.traits) {
            if (mt == null || "mark".equals(mt.kind)) continue;
            for (int i = baseStart; i < src.traits.size(); i++) {
                Trait cand = src.traits.get(i);
                if (cand == null || !mt.kind.equals(cand.kind)) continue;
                boolean match;
                if ("PROP".equals(mt.kind) && copyDpsByName) {
                    match = mt.dynKey != null && mt.dynKey.equals(cand.dynKey);
                } else if ("label".equals(mt.kind)) {
                    match = mt.typeToken != null && mt.typeToken.equals(cand.typeToken)
                        && cand.labelKeyId != null && !cand.labelKeyId.isEmpty();
                } else {
                    match = mt.typeToken != null && mt.typeToken.equals(cand.typeToken);
                }
                if (match) {
                    copyTraitState(cand, mt);
                    break;
                }
            }
        }
    }

    private void handleSetPiecePropertyKey(GPiece p, Trait t, String keyId) {
        for (int i = 0; i < t.dynKeyIds.length; i++) {
            if (t.dynKeyIds[i] == null || !t.dynKeyIds[i].equals(keyId)) {
                continue;
            }
            String changer = i < t.dynChangers.length ? t.dynChangers[i] : "";
            String propName = formatText(t.dynKey, p);
            String filter = formatText(t.sppFilter, p);
            int range = t.sppFixedRange ? t.sppRange
                : parseIntOr(formatText(t.sppRangeProperty, p), t.sppRange);
            float unit = gridUnitForMap(map);
            List<GPiece> all = new ArrayList<>();
            if (t.sppRestrictRange) {
                all.addAll(pieces);
            } else {
                Set<GPiece> seen = new HashSet<>();
                for (List<GPiece> list : mapPieces.values()) {
                    for (GPiece q : list) {
                        if (seen.add(q)) {
                            all.add(q);
                        }
                    }
                }
                for (GPiece q : pieces) {
                    if (seen.add(q)) {
                        all.add(q);
                    }
                }
            }
            for (GPiece q : all) {
                if (!matchesFilter(q, filter)) {
                    continue;
                }
                if (t.sppRestrictRange) {
                    float dx = q.x - p.x;
                    float dy = q.y - p.y;
                    float maxD = range * unit;
                    if (dx * dx + dy * dy > maxD * maxD) {
                        continue;
                    }
                }
                for (Trait pt : q.traits) {
                    if ("PROP".equals(pt.kind) && propName.equals(pt.dynKey)) {
                        applyTraitChanger(q, pt, changer);
                    }
                }
            }
        }
    }

    /** Desktop PlaceMarker stack placement: 0 top, 1 bottom, 2 above parent, 3 below parent. */
    private void arrangePlacedMarker(GPiece marker, GPiece reference, Trait t) {
        if (marker == null || reference == null || pieces == null || t == null) return;
        int mi = pieces.indexOf(marker);
        if (mi < 0) return;
        if (!sameStackPos(marker, reference)) return;
        pieces.remove(mi);
        int ref = pieces.indexOf(reference);
        if (ref < 0) {
            pieces.add(Math.min(mi, pieces.size()), marker);
            return;
        }
        int first = ref;
        while (first > 0 && sameStackPos(pieces.get(first - 1), reference)) first--;
        int last = ref;
        while (last + 1 < pieces.size() && sameStackPos(pieces.get(last + 1), reference)) last++;
        int pos;
        if (t.placePlacement == 1) pos = first;            // STACK_BOTTOM
        else if (t.placePlacement == 2) pos = ref + 1;     // ABOVE
        else if (t.placePlacement == 3) pos = ref;         // BELOW
        else pos = last + 1;                               // STACK_TOP
        pos = Math.max(0, Math.min(pieces.size(), pos));
        pieces.add(pos, marker);
    }

    private void arrangeReplacedMarker(GPiece marker, Trait t) {
        if (marker == null || pieces == null || t == null) return;
        if (t.placePlacement != 0 && t.placePlacement != 1) return;
        int mi = pieces.indexOf(marker);
        if (mi < 0) return;
        pieces.remove(mi);
        int first = mi;
        while (first > 0 && sameStackPos(pieces.get(first - 1), marker)) first--;
        int last = Math.max(first - 1, mi - 1);
        while (last + 1 < pieces.size() && sameStackPos(pieces.get(last + 1), marker)) last++;
        int pos = t.placePlacement == 1 ? first : last + 1;
        pos = Math.max(0, Math.min(pieces.size(), pos));
        pieces.add(pos, marker);
    }

    private void handlePlacemarkKey(GPiece p, Trait t, String keyId) {
        if (t.placeKeyId == null || t.placeKeyId.isEmpty() || !t.placeKeyId.equals(keyId)) {
            return;
        }
        String defText = null;
        String entry = "";
        String spec = t.placeMarkerSpec == null ? "" : t.placeMarkerSpec;
        if (spec.startsWith("+/")) {
            defText = spec;
        } else if (module != null) {
            int colon = spec.lastIndexOf(':');
            String leaf = colon >= 0 ? spec.substring(colon + 1) : spec;
            for (VmodModule.PalettePiece pp : module.palette) {
                if (leaf.equals(pp.entryName) && pp.pieceDef != null && pp.pieceDef.contains("+/")) {
                    defText = pp.pieceDef;
                    entry = pp.entryName;
                    break;
                }
            }
        }
        if (defText == null) {
            addLog("[系统] " + p.getName() + "：找不到标记模板 " + spec);
            return;
        }
        int dx = parseIntOr(formatText(t.placeXOffset, p), 0);
        int dy = parseIntOr(formatText(t.placeYOffset, p), 0);
        float mx = p.x + dx;
        float my = p.y - dy;
        if (t.placeMatchRotation) {
            double rot = p.getRotationAngle();
            if (rot != 0.0) {
                double rad = -Math.toRadians(rot); // desktop FreeRotator.getAngleInRadians()
                double cos = Math.cos(rad), sin = Math.sin(rad);
                double ox = dx, oy = -dy;
                mx = p.x + (float) (ox * cos - oy * sin);
                my = p.y + (float) (ox * sin + oy * cos);
            }
        }
        boolean ignoreGrid = false;
        for (Trait mt : PieceDecoder.decode(module, defText)) {
            if ("immob".equals(mt.kind) && mt.immobIgnoreGrid) {
                ignoreGrid = true;
                break;
            }
        }
        if (!ignoreGrid && hasGridSnap()) {
            float[] sn = snapWorld(mx, my);
            mx = sn[0];
            my = sn[1];
        }
        GPiece marker = addPieceAt(defText, entry, mx, my);
        if (marker != null) {
            arrangePlacedMarker(marker, p, t);
            if (t.placeMatchRotation) {
                Trait srcRot = p.findTrait("rotate");
                Trait dstRot = marker.findTrait("rotate");
                if (srcRot != null && dstRot != null) {
                    dstRot.rotAngleIndex = srcRot.rotAngleIndex;
                    dstRot.rotFreeAngle = srcRot.rotFreeAngle;
                }
            }
            if (t.placeAfterBurnerKeyId != null && !t.placeAfterBurnerKeyId.isEmpty()) {
                dispatchKey(marker, t.placeAfterBurnerKeyId, 0);
            }
            if (t.placeMarkerText != null && !t.placeMarkerText.trim().isEmpty()) {
                String loc = counterDetailLocation(map, p.x, p.y);
                addReportLog(" * " + loc + ":  " + p.getName() + " " + t.placeMarkerText + " * ");
            }
            addLog("[系统] " + p.getName() + " 放置标记：" + marker.getName());
        }
    }

    private void movePieceToRaw(GPiece p, String targetMapName, float nx, float ny) {
        VmodModule.MapDef target = module == null ? null : module.findMap(targetMapName);
        if (target == null) {
            p.x = nx;
            p.y = ny;
            return;
        }
        List<GPiece> targetList = piecesForMap(target);
        List<GPiece> fromList = ownerListFor(p);
        if (fromList != null && fromList.remove(p)) {
            removeFromDeck(p);
            if (selected == p) {
                selected = null;
                if (listener != null) {
                    listener.onSelectionChanged(null);
                }
            }
            p.x = nx;
            p.y = ny;
            for (Trait tr : p.traits) {
                if ("footprint".equals(tr.kind)) {
                    p.resetTrailAtNewMap(tr, target.name);
                }
            }
            targetList.add(p);
            settleDeckAfterMove(p, target);
        }
    }

    private int clampDynValue(Trait t, int v) {
        if (!t.dynNumeric) {
            return v;
        }
        if (t.dynWrap) {
            int range = t.dynMax - t.dynMin + 1;
            if (range <= 0) {
                return v;
            }
            return t.dynMin + (((v - t.dynMin) % range + range) % range);
        }
        return Math.max(t.dynMin, Math.min(t.dynMax, v));
    }

    private void handleDynamicPropertyKey(GPiece p, Trait t, String keyId) {
        for (int i = 0; i < t.dynKeyIds.length; i++) {
            if (t.dynKeyIds[i] == null || !t.dynKeyIds[i].equals(keyId)) {
                continue;
            }
            String changer = i < t.dynChangers.length ? t.dynChangers[i] : "";
            applyTraitChanger(p, t, changer);
        }
    }

    private void applyTraitChanger(GPiece p, Trait t, String changerToken) {
        List<String> parts = Seq.split(changerToken == null ? "" : changerToken, ',');
        char type = 'P';
        if (!parts.isEmpty() && !parts.get(0).isEmpty()) {
            type = Character.toUpperCase(parts.get(0).charAt(0));
        }
        String old = t.dynValue == null ? "" : t.dynValue;
        if (type == 'I') {
            String incRaw = parts.size() > 1 ? parts.get(1) : "1";
            int inc = parseIntOr(formatValue(incRaw, p), 1);
            int base = parseIntOr(old, 0);
            t.dynValue = String.valueOf(clampDynValue(t, base + inc));
        } else if (type == 'P') {
            String raw = parts.size() > 1 ? parts.get(1) : "";
            String val = formatValue(raw, p);
            if (t.dynNumeric) {
                int v = parseIntOr(val, parseIntOr(old, 0));
                t.dynValue = String.valueOf(clampDynValue(t, v));
            } else {
                t.dynValue = val;
            }
        } else if (type == 'R' || type == 'E') {
            String prompt = parts.size() > 1 ? formatValue(parts.get(1), p) : ("输入 " + t.dynKey);
            if (type == 'E') {
                List<String> options = parseEnumeratedOptions(parts.size() > 2 ? parts.get(2) : "", p);
                if (!options.isEmpty() && listener != null) {
                    listener.promptChoice(p, t, prompt, old, options, val -> {
                        if (val == null) {
                            return;
                        }
                        if (t.dynNumeric) {
                            int v = parseIntOr(val, parseIntOr(old, 0));
                            t.dynValue = String.valueOf(clampDynValue(t, v));
                        } else {
                            t.dynValue = val;
                        }
                        addLog("[属性] " + t.dynKey + " = " + t.dynValue);
                        invalidate();
                    });
                    return;
                }
            }
            if (listener != null) {
                listener.promptValue(p, t, prompt, old, t.dynNumeric, t.dynMin, t.dynMax, t.dynWrap, val -> {
                    if (val == null) {
                        return;
                    }
                    if (t.dynNumeric) {
                        int v = parseIntOr(formatValue(val, p), parseIntOr(old, 0));
                        t.dynValue = String.valueOf(clampDynValue(t, v));
                    } else {
                        t.dynValue = formatValue(val, p);
                    }
                    invalidate();
                });
            } else {
                addLog("[系统] 属性 " + t.dynKey + " 需要手工输入新值");
            }
        }
    }

    /** EnumeratedPropertyPrompt values are formatted strings evaluated as expressions. */
    private List<String> parseEnumeratedOptions(String rawList, GPiece p) {
        List<String> out = new ArrayList<>();
        if (rawList == null || rawList.isEmpty()) return out;
        for (String raw : Seq.split(rawList, ',')) {
            if (raw == null) continue;
            String val = formatValue(raw, p);
            String expr = val.trim();
            if (expr.startsWith("{") && expr.endsWith("}") && expr.length() >= 2) {
                expr = expr.substring(1, expr.length() - 1).trim();
                try {
                    Object v = VASSAL.android.player.ExprEval.eval(expr, p, this::lookupTextProperty);
                    if (v != null) val = VASSAL.android.player.ExprEval.asString(v);
                } catch (Throwable ignored) {
                }
            }
            out.add(val == null ? "" : val);
        }
        return out;
    }

    private static float gridUnitForMap(VmodModule.MapDef md) {
        if (md != null) {
            for (VmodModule.BoardDef bd : md.boards) {
                GridArea[] gs = new GridArea[bd.zones.size() + 1];
                for (int i = 0; i < bd.zones.size(); i++) {
                    gs[i] = bd.zones.get(i);
                }
                gs[bd.zones.size()] = bd.backgroundGrid;
                for (GridArea g : gs) {
                    if (g != null && g.gridType == GridArea.TYPE_HEX) {
                        return (float) Math.max(g.dx, g.dy);
                    }
                }
            }
        }
        return 100f;
    }

    private void handleGlobalKeyTrait(GPiece p, Trait t, String keyId, int depth) {
        if (depth > 5 || t.gkKeyId.isEmpty() || !t.gkKeyId.equals(keyId)) {
            return;
        }
        ensureAllMapsLoadedForActions();
        String filter = formatText(t.gkFilter, p);
        int range = t.gkFixedRange ? t.gkRange
            : parseIntOr(formatValue(t.gkRangeProperty, p), t.gkRange);
        float unit = gridUnitForMap(map);
        int deckSelect = parseIntOr(formatValue(
            t.gkDeckExpr == null || t.gkDeckExpr.isEmpty() ? "-1" : t.gkDeckExpr, p).trim(), -1);
        java.util.List<GPiece> all = new ArrayList<>();
        java.util.List<ContainerInfo> decks = new ArrayList<>();
        Set<String> deckCardIds = new HashSet<>();
        Set<GPiece> seen = new HashSet<>();
        for (ContainerInfo c : restoreContainers.values()) {
            if (c == null || !c.deck || c.map == null) continue;
            VmodModule.MapDef cmd = module == null ? null : module.findMap(c.map);
            if (cmd == null) continue;
            if (t.gkRestrictRange && (map == null || !cmd.name.equals(map.name))) continue;
            decks.add(c);
            for (String id : c.children) if (id != null) deckCardIds.add(id);
        }
        if (t.gkRestrictRange) {
            for (GPiece q : pieces) {
                if (q == null) continue;
                if (q.vassalId != null && deckCardIds.contains(q.vassalId)) continue;
                if (seen.add(q)) all.add(q);
            }
        } else {
            for (List<GPiece> list : mapPieces.values()) {
                if (list == null) continue;
                for (GPiece q : list) {
                    if (q == null) continue;
                    if (q.vassalId != null && deckCardIds.contains(q.vassalId)) continue;
                    if (seen.add(q)) all.add(q);
                }
            }
            if (pieces != null) {
                for (GPiece q : pieces) {
                    if (q == null) continue;
                    if (q.vassalId != null && deckCardIds.contains(q.vassalId)) continue;
                    if (seen.add(q)) all.add(q);
                }
            }
        }
        int count = 0;
        for (GPiece q : all) {
            if (!matchesFilter(q, filter)) {
                continue;
            }
            if (!globalTargetMatches(t.gkTarget, q, p)) {
                continue;
            }
            if (t.gkRestrictRange) {
                float dx = q.x - p.x;
                float dy = q.y - p.y;
                float maxD = range * unit;
                if (dx * dx + dy * dy > maxD * maxD) {
                    continue;
                }
            }
            dispatchKey(q, t.gkGlobalKeyId, depth + 1);
            count++;
        }
        // Deck traversal mirrors VASSAL GlobalCommandVisitor.visitDeck:
        // deckSelect == 0 skips decks, > 0 limits matching cards per deck, < 0 all.
        if (deckSelect != 0) {
            for (ContainerInfo c : decks) {
                VmodModule.DrawPileDef dp = deckConfigFor(c);
                if (!deckAccessible(c, dp)) continue;
                List<String> ids = new ArrayList<>(c.children);
                if (dp != null && "Always".equalsIgnoreCase(dp.shuffleOption)) {
                    java.util.Collections.shuffle(ids, rng);
                } else {
                    java.util.Collections.reverse(ids);
                }
                int selectedFromDeck = 0;
                for (String id : ids) {
                    if (id == null) continue;
                    GPiece q = onlineFindPieceById(id);
                    if (q == null) continue;
                    if (t.gkRestrictRange) {
                        float dx = q.x - p.x;
                        float dy = q.y - p.y;
                        float maxD = range * unit;
                        if (dx * dx + dy * dy > maxD * maxD) continue;
                    }
                    if (!matchesFilter(q, filter)) continue;
                    if (!globalTargetMatches(t.gkTarget, q, p)) continue;
                    dispatchKey(q, t.gkGlobalKeyId, depth + 1);
                    count++;
                    selectedFromDeck++;
                    if (deckSelect > 0 && selectedFromDeck >= deckSelect) break;
                }
            }
        }
        if (count > 0 && t.gkReportSingle) {
            // reports are produced by ReportState traits; nothing extra needed here
        }
    }

    private void handleTranslateKey(GPiece p, Trait t, String keyId) {
        if (t.transKeyId.isEmpty() || !t.transKeyId.equals(keyId)) {
            return;
        }
        double xdist = parseDoubleOr(formatText(t.transXDist, p), 0);
        double xidx = parseDoubleOr(formatText(t.transXIndex, p), 0);
        double xoff = parseDoubleOr(formatText(t.transXOffset, p), 0);
        double ydist = parseDoubleOr(formatText(t.transYDist, p), 60);
        double yidx = parseDoubleOr(formatText(t.transYIndex, p), 0);
        double yoff = parseDoubleOr(formatText(t.transYOffset, p), 0);
        double dx = xdist + xidx * xoff;
        double dy = -(ydist + yidx * yoff);
        double rad = Math.toRadians(-p.getEffectiveRotationAngle());
        double rx = dx * Math.cos(rad) - dy * Math.sin(rad);
        double ry = dx * Math.sin(rad) + dy * Math.cos(rad);
        float preX = p.x;
        float preY = p.y;
        float nx = p.x + (float) Math.round(rx);
        float ny = p.y + (float) Math.round(ry);
        if (!p.ignoresGrid()) {
            float[] sn = snapWorld(nx, ny);
            nx = sn[0];
            ny = sn[1];
        }
        float ddx = nx - preX;
        float ddy = ny - preY;
        java.util.List<GPiece> movers = new java.util.ArrayList<>();
        movers.add(p);
        if (t.transMoveStack) {
            for (GPiece q : pieces) {
                if (q != p && sameStackPos(p, q)) {
                    movers.add(q);
                }
            }
        }
        for (GPiece q : movers) {
            float ox = q.x;
            float oy = q.y;
            q.x = ox + ddx;
            q.y = oy + ddy;
            if (map != null && (ox != q.x || oy != q.y)) {
                if (q != p) {
                    // record trail for stacked movers too
                }
                q.recordTrailMove(map.name, ox, oy, map.name);
            }
        }
        applyMapMoveKey(map, movers);
    }

    private static double normalizeRotAngle(double angle) {
        return ((angle % 360.0) - 360.0) % 360.0;
    }

    private static double parseDoubleOr(String s, double def) {
        if (s == null) {
            return def;
        }
        try {
            return Double.parseDouble(s.trim());
        } catch (Exception e) {
            return def;
        }
    }

    private void handleRotateKey(GPiece p, Trait t, String keyId) {
        boolean free = t.rotFacings <= 1;
        if (free && !t.rotSetAngleKeyId.isEmpty() && t.rotSetAngleKeyId.equals(keyId)) {
            if (listener != null) {
                listener.promptValue(p, t,
                    t.rotSetAngleText.isEmpty() ? "旋转角度" : t.rotSetAngleText,
                    String.valueOf(Math.round(-t.rotFreeAngle)),
                    true, 0, 360, false, val -> {
                        if (val == null) {
                            return;
                        }
                        double ang = parseDoubleOr(formatText(val, p), 0);
                        t.rotFreeAngle = normalizeRotAngle(-ang);
                        invalidate();
                    });
            }
            return;
        }
        boolean cw = !t.rotCwKeyId.isEmpty() && t.rotCwKeyId.equals(keyId);
        boolean ccw = !t.rotCcwKeyId.isEmpty() && t.rotCcwKeyId.equals(keyId);
        boolean rnd = !t.rotRndKeyId.isEmpty() && t.rotRndKeyId.equals(keyId);
        boolean direct = !t.rotDirectKeyId.isEmpty() && t.rotDirectKeyId.equals(keyId);
        if (!(cw || ccw || rnd || direct)) {
            return;
        }
        if (!free) {
            if (cw) {
                t.rotAngleIndex = (t.rotAngleIndex + 1) % t.rotFacings;
            }
            if (ccw) {
                t.rotAngleIndex = (t.rotAngleIndex - 1 + t.rotFacings) % t.rotFacings;
            }
        }
        if (rnd) {
            if (free) {
                t.rotFreeAngle = normalizeRotAngle(Math.random() * 360.0);
            } else {
                t.rotAngleIndex = (int) (Math.random() * t.rotFacings) % t.rotFacings;
            }
        }
        if (direct) {
            double target = parseDoubleOr(formatText(t.rotDirectExpr, p), 0);
            if (free || !t.rotDirectFacing) {
                t.rotFreeAngle = normalizeRotAngle(-target);
            } else {
                int idx = (((int) target - 1) % t.rotFacings + t.rotFacings) % t.rotFacings;
                t.rotAngleIndex = idx;
            }
        }
    }

    private void handlePivotKey(GPiece p, Trait t, String keyId) {
        boolean first = !t.pivotKeyId.isEmpty() && t.pivotKeyId.equals(keyId);
        boolean second = !t.pivotKey2Id.isEmpty() && t.pivotKey2Id.equals(keyId);
        if (!first && !second) {
            return;
        }
        double ang = first ? t.pivotAngle : t.pivotAngle2;
        Trait rot = null;
        for (Trait tr : p.traits) {
            if ("rotate".equals(tr.kind)) {
                rot = tr;
                break;
            }
        }
        if (rot == null) {
            return;
        }
        double oldAngle = rot.rotFacings <= 1 ? rot.rotFreeAngle
            : -rot.rotAngleIndex * (360.0 / rot.rotFacings);
        double newAngle = oldAngle - ang;
        if (rot.rotFacings <= 1) {
            rot.rotFreeAngle = normalizeRotAngle(newAngle);
        } else {
            double ex = (-newAngle / 360.0) * rot.rotFacings;
            int idx = ((int) Math.round(ex)) % rot.rotFacings;
            if (idx < 0) {
                idx += rot.rotFacings;
            }
            rot.rotAngleIndex = idx;
        }
    }

    private void handleGlobalHotKey(GPiece p, Trait t, String keyId) {
        if (!t.globalHotCommandKeyId.isEmpty() && t.globalHotCommandKeyId.equals(keyId)) {
            if (listener != null) {
                listener.fireGlobalHotKey(t.globalHotTargetKeyId);
            } else if (!t.globalHotTargetKeyId.isEmpty()) {
                applyGlobalKey(t.globalHotTargetKeyId, "");
            }
        }
    }

    public void applyLabelEdit(GPiece p, Trait t, String text) {
        if (p == null || t == null) {
            return;
        }
        String before = snapshotState();
        t.labelText = text == null ? "" : text.trim();
        invalidate();
        selectByIdentity(p);
        commitUndo(before);
    }

    public void applyTableState(GPiece p, Trait t, String state) {
        if (p == null || t == null) return;
        String before = snapshotState();
        t.tableState = state == null ? "" : state;
        invalidate();
        selectByIdentity(p);
        commitUndo(before);
    }

    public void applyPropertySheetState(GPiece p, Trait t, String state) {
        if (p == null || t == null) return;
        String before = snapshotState();
        t.psState = state == null ? "" : state;
        invalidate();
        selectByIdentity(p);
        commitUndo(before);
    }

    private void handleFootprintKey(GPiece p, Trait t, String keyId) {
        if (t.trailKeyId != null && !t.trailKeyId.isEmpty() && t.trailKeyId.equals(keyId)) {
            p.initTrail(t);
            if (t.trailGloballyVisible) {
                t.trailGlobalVisibility = !t.trailGlobalVisibility;
                t.trailLocalVisibility = t.trailGlobalVisibility;
            } else {
                t.trailLocalVisibility = !t.trailLocalVisibility;
            }
            return;
        }
        if (t.trailKeyOnId != null && !t.trailKeyOnId.isEmpty() && t.trailKeyOnId.equals(keyId)) {
            p.initTrail(t);
            if (t.trailGloballyVisible) {
                t.trailGlobalVisibility = true;
            }
            t.trailLocalVisibility = true;
            return;
        }
        if (t.trailKeyOffId != null && !t.trailKeyOffId.isEmpty() && t.trailKeyOffId.equals(keyId)) {
            p.initTrail(t);
            if (t.trailGloballyVisible) {
                t.trailGlobalVisibility = false;
            }
            t.trailLocalVisibility = false;
            return;
        }
        if (t.trailKeyClearId != null && !t.trailKeyClearId.isEmpty() && t.trailKeyClearId.equals(keyId)) {
            p.clearTrail(t);
        }
    }

    private void handleMacroKey(GPiece p, Trait t, String keyId, int depth) {
        if (depth > 24) {
            return;
        }
        boolean seen = !t.macroKeyId.isEmpty() && t.macroKeyId.equals(keyId);
        if (!seen) {
            for (String k : t.macroWatchKeys) {
                if (k != null && k.equals(keyId)) {
                    seen = true;
                    break;
                }
            }
        }
        if (!seen) {
            return;
        }
        if (!matchesFilter(p, t.macroPropertyMatch)) {
            return;
        }
        if (!t.macroLoop) {
            for (String ak : t.macroActionKeys) {
                if (ak != null && !ak.isEmpty()) {
                    dispatchKey(p, ak, depth + 1);
                }
            }
            return;
        }
        String lt = t.macroLoopType == null ? "counted" : t.macroLoopType.toLowerCase();
        boolean counted = lt.startsWith("count");
        boolean whileLoop = lt.startsWith("while");
        boolean untilLoop = lt.startsWith("until");
        int countLimit = counted ? parseIntOr(formatText(t.macroLoopCount, p), 1) : 1;
        int indexValue = parseIntOr(formatText(t.macroIndexStart, p), 1);
        int step = parseIntOr(formatText(t.macroIndexStep, p), 1);
        if (!t.macroPreLoopKeyId.isEmpty()) {
            dispatchKey(p, t.macroPreLoopKeyId, depth + 1);
        }
        int counter = 0;
        if (countLimit > 0) {
            for (int iter = 0; iter < 80; iter++) {
                if (whileLoop && !matchesFilter(p, t.macroWhileExpr)) {
                    break;
                }
                t.macroIndexValue = indexValue;
                for (String ak : t.macroActionKeys) {
                    if (ak != null && !ak.isEmpty()) {
                        dispatchKey(p, ak, depth + 1);
                    }
                }
                if (untilLoop && matchesFilter(p, t.macroUntilExpr)) {
                    break;
                }
                counter++;
                if (counted && counter >= countLimit) {
                    break;
                }
                indexValue += step;
            }
        }
        if (!t.macroPostLoopKeyId.isEmpty()) {
            dispatchKey(p, t.macroPostLoopKeyId, depth + 1);
        }
    }

    private void handleReportKey(GPiece p, Trait t, String keyId) {
        boolean primary = false;
        for (String k : t.reportKeys) {
            if (k != null && k.equals(keyId)) {
                primary = true;
                break;
            }
        }
        boolean cycleDown = false;
        if (!primary) {
            for (String k : t.reportCycleDownKeys) {
                if (k != null && k.equals(keyId)) {
                    cycleDown = true;
                    break;
                }
            }
        }
        if (!primary && !cycleDown) {
            return;
        }
        String fmt = t.reportFormat;
        if (t.reportCycleFormats != null && t.reportCycleFormats.length > 0 && t.reportCycleIndex >= 0) {
            int len = t.reportCycleFormats.length;
            if (primary) {
                fmt = t.reportCycleFormats[t.reportCycleIndex % len];
                t.reportCycleIndex = (t.reportCycleIndex + 1) % len;
            } else {
                t.reportCycleIndex = (t.reportCycleIndex + len - 1) % len;
                fmt = t.reportCycleFormats[t.reportCycleIndex];
            }
        }
        String text = formatValue(fmt, p);
        if (text != null && !text.isEmpty()) {
            addLog(text);
            if (listener != null) {
                listener.onVassalReport(text);
            }
        }
    }

    private void handleSetpropKey(GPiece p, Trait t, String keyId) {
        for (int i = 0; i < t.setpropKeyIds.length; i++) {
            if (t.setpropKeyIds[i] == null || !t.setpropKeyIds[i].equals(keyId)) {
                continue;
            }
            String changer = i < t.setpropChangers.length ? t.setpropChangers[i] : "";
            applyPropertyChanger(t.setpropName, changer, p);
        }
    }

    private void applyPropertyChanger(String propName, String changerToken, GPiece p) {
        if (propName == null || propName.isEmpty()) {
            return;
        }
        List<String> parts = Seq.split(changerToken == null ? "" : changerToken, ',');
        String type = "P";
        if (!parts.isEmpty() && !parts.get(0).isEmpty()) {
            type = parts.get(0).substring(0, 1).toUpperCase();
        }
        String old = globalProps.get(propName);
        if (old == null) {
            old = "";
        }
        String newVal = old;
        if ("I".equals(type)) {
            String incRaw = parts.size() > 1 ? parts.get(1) : "1";
            int inc = parseIntOr(formatValue(incRaw, p), 1);
            int base = parseIntOr(old, 0);
            newVal = String.valueOf(base + inc);
        } else if ("P".equals(type)) {
            String raw = parts.size() > 1 ? parts.get(1) : "";
            newVal = formatValue(raw, p);
        } else if ("R".equals(type) || "E".equals(type)) {
            String prompt = parts.size() > 1 ? formatValue(parts.get(1), p) : ("输入 " + propName);
            if ("E".equals(type) && listener != null) {
                List<String> options = parseEnumeratedOptions(parts.size() > 2 ? parts.get(2) : "", p);
                if (!options.isEmpty()) {
                    final String prop = propName;
                    final String beforeProp = snapshotState();
                    listener.promptChoice(p, null, prompt, old, options, val -> {
                        if (val == null) return;
                        globalProps.put(prop, val);
                        addLog("[属性] " + prop + " = " + val);
                        commitUndo(beforeProp);
                    });
                    return;
                }
            }
            if (listener != null) {
                final String prop = propName;
                final String beforeProp = snapshotState();
                listener.promptValue(p, null, prompt, old, false, 0, 0, false, val -> {
                    if (val == null) {
                        return;
                    }
                    String nv = formatValue(val, p);
                    globalProps.put(prop, nv);
                    addLog("[属性] " + prop + " = " + nv);
                    commitUndo(beforeProp);
                });
            } else {
                addLog("[系统] 属性 " + propName + " 需要手动输入新值");
            }
            return;
        }
        globalProps.put(propName, newVal);
        addLog("[属性] " + propName + " = " + newVal);
    }

    private static int parseIntOr(String s, int def) {
        if (s == null) {
            return def;
        }
        try {
            return (int) Math.round(Double.parseDouble(s.trim()));
        } catch (Exception e) {
            return def;
        }
    }

    public void addMessage(String s) {
        addLog(s);
    }

    public void addChatMessage(String s) {
        if (s != null && !s.isEmpty()) {
            addLog(localPlayerName + ": " + s);
        }
    }

    public void setLocalPlayer(String name, String side) {
        if (name != null && !name.trim().isEmpty()) {
            localPlayerName = name.trim();
        }
        localPlayerSide = side == null ? "" : side.trim();
        if (module != null && module.ocs.present
            && (module.ocs.curCommander == null || !module.ocs.curCommander.name.equals(localPlayerName))) {
            module.ocs.userIdChanged(localPlayerName, "");
        }
        pushPlayerContext();
        for (int i = mapWindows.size() - 1; i >= 0; i--) {
            MapWindow mw = mapWindows.get(i);
            if (mw != null && mw.md != null && mw.md.privateMap
                && !mw.md.isPrivateVisible(localPlayerSide)) {
                closeMapWindow(mw);
            }
        }
        if (listener != null) listener.onMapSideChanged();
        invalidate();
    }

    public void setLocalPlayerId(String id) {
        localPlayerId = (id == null || id.trim().isEmpty()) ? "me" : id.trim();
        pushPlayerContext();
    }

    private void pushPlayerContext() {
        if (module != null) {
            module.activePlayerId = localPlayerId;
            module.activePlayerSide = localPlayerSide;
            module.activePlayerName = localPlayerName;
        }
    }

    public String getLocalPlayerName() {
        return localPlayerName;
    }

    public String getLocalPlayerSide() {
        return localPlayerSide;
    }

    public boolean hasAutosave() {
        if (module == null || saveDir == null) {
            return false;
        }
        for (VmodModule.MapDef md : module.maps) {
            File f = saveFileFor(md);
            if (f != null && f.isFile()) {
                return true;
            }
        }
        return false;
    }

    public void clearSavedStates() {
        if (module == null || saveDir == null) {
            return;
        }
        for (VmodModule.MapDef md : module.maps) {
            File f = saveFileFor(md);
            if (f != null && f.exists()) {
                f.delete();
            }
        }
    }

    public String formatWithGlobals(String fmt) {
        return formatText(fmt, null);
    }

    /** Evaluate a BeanShell/property expression against module globals (no piece context). */
    public Object evalGlobalExpr(String expr) {
        if (expr == null || expr.trim().isEmpty()) return null;
        try {
            return VASSAL.android.player.ExprEval.eval(expr, null,
                (k, p) -> lookupTextProperty(k, null));
        } catch (Throwable t) {
            return null;
        }
    }

    public void setGlobalPropertyDirect(String key, String value) {
        if (key == null || key.isEmpty()) return;
        globalProps.put(key, value == null ? "" : value);
    }

    /** Desktop GlobalProperty + ChangePropertyButton toolbar action. */
    public void performChangePropertyButton(final VmodModule.ChangePropertyButtonDef def) {
        if (def == null || def.propertyName == null || def.propertyName.isEmpty()) return;
        final String prop = def.propertyName;
        final String old = globalProps.get(prop) == null ? "" : globalProps.get(prop);
        List<String> parts = Seq.split(def.propChanger == null ? "" : def.propChanger, ',');
        String type = "P";
        if (!parts.isEmpty() && parts.get(0) != null && !parts.get(0).isEmpty()) {
            type = parts.get(0).substring(0, 1).toUpperCase(java.util.Locale.ROOT);
        }
        if ("I".equals(type)) {
            String incRaw = parts.size() > 1 && parts.get(1) != null ? parts.get(1) : "1";
            int inc = parseIntOr(evalFormattedValue(incRaw, null), 1);
            int value = parseIntOr(old, 0) + inc;
            if (def.numeric) {
                if (def.wrap) {
                    int range = def.max - def.min + 1;
                    if (range > 0) value = def.min + (((value - def.min) % range + range) % range);
                } else {
                    value = Math.max(def.min, Math.min(def.max, value));
                }
            }
            applyChangePropertyButtonValue(def, old, String.valueOf(value));
        } else if ("R".equals(type) || "E".equals(type)) {
            String prompt = parts.size() > 1 && parts.get(1) != null ? parts.get(1) : ("输入 " + prop);
            if (listener == null) return;
            if ("E".equals(type)) {
                List<String> options = parseEnumeratedOptions(parts.size() > 2 && parts.get(2) != null ? parts.get(2) : "", null);
                if (!options.isEmpty()) {
                    listener.promptChoice(null, null, prompt, old, options, val -> {
                        if (val == null) return;
                        applyChangePropertyButtonValue(def, old, evalFormattedValue(val, null));
                    });
                    return;
                }
            }
            listener.promptValue(null, null, prompt, old, def.numeric, def.min, def.max, def.wrap, val -> {
                if (val == null) return;
                String nv = evalFormattedValue(val, null);
                if (def.numeric && !changePropNumericInRange(nv, def)) return;
                applyChangePropertyButtonValue(def, old, nv);
            });
        } else {
            String raw = parts.size() > 1 && parts.get(1) != null ? parts.get(1) : "";
            applyChangePropertyButtonValue(def, old, evalFormattedValue(raw, null));
        }
    }

    private boolean changePropNumericInRange(String s, VmodModule.ChangePropertyButtonDef def) {
        try {
            int v = Integer.parseInt(s == null ? "" : s.trim());
            return v >= def.min && v <= def.max;
        } catch (Exception e) {
            return false;
        }
    }

    private String evalFormattedValue(String raw, GPiece p) {
        if (raw == null) return "";
        String t = raw.trim();
        if (t.startsWith("{") && t.endsWith("}") && t.length() >= 2) {
            try {
                Object v = VASSAL.android.player.ExprEval.eval(
                    t.substring(1, t.length() - 1), p, this::lookupTextProperty);
                if (v != null) return formatWithGlobals(formatText(VASSAL.android.player.ExprEval.asString(v), p));
            } catch (Throwable ignored) {
            }
        }
        return formatWithGlobals(formatText(raw, p));
    }

    private void applyChangePropertyButtonValue(VmodModule.ChangePropertyButtonDef def, String oldVal, String newVal) {
        if (def == null || newVal == null || newVal.equals(oldVal == null ? "" : oldVal)) return;
        String before = snapshotState();
        globalProps.put(def.propertyName, newVal);
        String report = def.reportFormat == null ? "" : def.reportFormat;
        if (!report.trim().isEmpty()) {
            report = report.replace("$oldValue$", oldVal == null ? "" : oldVal)
                .replace("$newValue$", newVal)
                .replace("$description$", def.propertyDescription == null ? "" : def.propertyDescription);
            report = formatWithGlobals(formatValue(report, null));
            if (!report.trim().isEmpty()) addReportLog("* " + report);
        }
        addLog("[属性] " + def.propertyName + " = " + newVal);
        commitUndo(before);
        invalidate();
    }

    // ------------------------------------------------------------------
    // VASSAL TurnTracker (CounterTurnLevel / ListTurnLevel / TurnGlobalHotkey)
    // ------------------------------------------------------------------
    public List<TurnTrackerModel> getTurnTrackers() {
        return turnTrackers;
    }

    public void resetTurnTrackers() {
        for (TurnTrackerModel tm : turnTrackers) tm.reset();
        onlineBaselineTurns.clear();
        if (listener != null) listener.onTurnTrackerChanged();
        invalidate();
    }

    public boolean turnTrackerNext(int index) {
        return stepTurnTracker(index, true);
    }

    public boolean turnTrackerPrev(int index) {
        return stepTurnTracker(index, false);
    }

    private boolean stepTurnTracker(int index, boolean next) {
        if (index < 0 || index >= turnTrackers.size() || module == null) return false;
        TurnTrackerModel tm = turnTrackers.get(index);
        String before = snapshotState();
        String oldState = tm.getState();
        String oldTurn = tm.getTurnString();
        if (next) tm.next(); else tm.prev();
        String newState = tm.getState();
        String newTurn = tm.getTurnString();
        boolean changed = !oldState.equals(newState);
        if (changed) {
            String report = formatTurnReport(tm, oldTurn, newTurn);
            if (!report.isEmpty()) {
                addLog("* " + report);
            }
        }
        fireTurnGlobalHotkeys(tm);
        if (changed) {
            commitUndo(before);
        }
        if (listener != null) {
            listener.onTurnTrackerChanged();
        }
        invalidate();
        return changed;
    }

    public boolean turnTrackerSetValue(int index, String value) {
        if (index < 0 || index >= turnTrackers.size()) return false;
        TurnTrackerModel tm = turnTrackers.get(index);
        String before = snapshotState();
        String oldState = tm.getState();
        String oldTurn = tm.getTurnString();
        tm.setValue(value);
        String newState = tm.getState();
        String newTurn = tm.getTurnString();
        boolean changed = !oldState.equals(newState);
        if (changed) {
            String report = formatTurnReport(tm, oldTurn, newTurn);
            if (!report.isEmpty()) addLog("* " + report);
            fireTurnGlobalHotkeys(tm);
            commitUndo(before);
        }
        if (listener != null) listener.onTurnTrackerChanged();
        invalidate();
        return changed;
    }

    public boolean turnTrackerSetCurrentLevel(int index, int level) {
        if (index < 0 || index >= turnTrackers.size()) return false;
        turnTrackers.get(index).setCurrentLevel(level);
        if (listener != null) listener.onTurnTrackerChanged();
        invalidate();
        return true;
    }

    public boolean turnTrackerSetValues(int index, List<String> values) {
        if (index < 0 || index >= turnTrackers.size()) return false;
        TurnTrackerModel tm = turnTrackers.get(index);
        String before = snapshotState();
        String oldState = tm.getState();
        String oldTurn = tm.getTurnString();
        tm.setActiveValues(values);
        String newState = tm.getState();
        String newTurn = tm.getTurnString();
        boolean changed = !oldState.equals(newState);
        if (changed) {
            String report = formatTurnReport(tm, oldTurn, newTurn);
            if (!report.isEmpty()) addLog("* " + report);
            fireTurnGlobalHotkeys(tm);
            commitUndo(before);
        }
        if (listener != null) listener.onTurnTrackerChanged();
        invalidate();
        return changed;
    }

    public boolean turnTrackerSetState(int index, String state) {
        if (index < 0 || index >= turnTrackers.size()) return false;
        turnTrackers.get(index).setState(state);
        if (listener != null) listener.onTurnTrackerChanged();
        invalidate();
        return true;
    }

    private String formatTurnReport(TurnTrackerModel tm, String oldTurn, String newTurn) {
        String fmt = tm == null || tm.reportFormat == null ? "" : tm.reportFormat;
        if (fmt.trim().isEmpty()) return "";
        fmt = fmt.replace("$oldTurn$", oldTurn == null ? "" : oldTurn)
            .replace("$newTurn$", newTurn == null ? "" : newTurn)
            .replace("$PlayerId$", localPlayerName == null ? "" : localPlayerName)
            .replace("$playerId$", localPlayerId == null ? "" : localPlayerId)
            .replace("$playerName$", localPlayerName == null ? "" : localPlayerName)
            .replace("$PlayerName$", localPlayerName == null ? "" : localPlayerName)
            .replace("$playerSide$", localPlayerSide == null ? "" : localPlayerSide)
            .replace("$PlayerSide$", localPlayerSide == null ? "" : localPlayerSide);
        return formatWithGlobals(fmt);
    }

    private boolean evalTurnMatch(String match) {
        String f = match == null ? "" : match.trim();
        if (f.isEmpty() || "true".equalsIgnoreCase(f)) return true;
        try {
            Object v = VASSAL.android.player.ExprEval.eval(f, null, (k, p) -> lookupTextProperty(k, null));
            if (v != null) return VASSAL.android.player.ExprEval.isTrue(v);
        } catch (Throwable ignored) {
        }
        return false;
    }

    private void fireTurnGlobalHotkeys(TurnTrackerModel tm) {
        if (tm == null || tm.hotkeys.isEmpty()) return;
        for (TurnTrackerModel.GlobalHotkey hk : tm.hotkeys) {
            if (hk == null || !evalTurnMatch(hk.match)) continue;
            String key = formatWithGlobals(hk.hotkey == null ? "" : hk.hotkey).trim();
            String keyId = PieceDecoder.parseKeyId(key);
            if (keyId.isEmpty()) continue;
            List<GPiece> all = allPiecesUnique();
            for (GPiece q : all) {
                dispatchKey(q, keyId, 0);
            }
            if (hk.reportFormat != null && !hk.reportFormat.trim().isEmpty()) {
                String text = formatWithGlobals(hk.reportFormat);
                if (!text.isEmpty()) addLog("* " + text);
            }
        }
        pruneExpandedStack();
    }

    // ------------------------------------------------------------------
    // VASSAL ChessClockControl / ChessClock
    // ------------------------------------------------------------------
    public ChessClockModel getChessClock() {
        return chessClock;
    }

    public void tickChessClocks(long nowMs) {
        if (chessClock == null) return;
        if (lastClockTick <= 0L) {
            lastClockTick = nowMs;
            return;
        }
        if (nowMs <= lastClockTick) return;
        long delta = nowMs - lastClockTick;
        lastClockTick = nowMs;
        if (delta > 5000L) delta = 1000L;
        if (chessClock.tick(delta)) {
            if (listener != null) listener.onChessClockChanged();
        }
    }

    private void commitClockChange(String before) {
        commitUndo(before);
        lastClockTick = System.currentTimeMillis();
        if (listener != null) listener.onChessClockChanged();
        invalidate();
    }

    public boolean chessClockClick(int index) {
        if (chessClock == null || index < 0 || index >= chessClock.clocks.size()) return false;
        String before = snapshotState();
        boolean changed = chessClock.toggleClock(index);
        if (changed) commitClockChange(before);
        return changed;
    }

    public boolean chessClockStartNext() {
        if (chessClock == null) return false;
        String before = snapshotState();
        boolean changed = chessClock.startNextClock();
        if (changed) commitClockChange(before);
        return changed;
    }

    public boolean chessClockStopAll() {
        if (chessClock == null) return false;
        String before = snapshotState();
        boolean changed = chessClock.stopAll();
        if (changed) commitClockChange(before);
        return changed;
    }

    public boolean chessClockStartOpponent() {
        if (chessClock == null) return false;
        String before = snapshotState();
        boolean changed = chessClock.startOpponentClock(localPlayerSide);
        if (changed) commitClockChange(before);
        return changed;
    }

    public boolean chessClockStart(int index) {
        if (chessClock == null) return false;
        String before = snapshotState();
        boolean changed = chessClock.startClock(index);
        if (changed) commitClockChange(before);
        return changed;
    }

    public boolean chessClockStop(int index) {
        if (chessClock == null) return false;
        String before = snapshotState();
        boolean changed = chessClock.stopClock(index);
        if (changed) commitClockChange(before);
        return changed;
    }

    public boolean chessClockReset(int index) {
        if (chessClock == null) return false;
        String before = snapshotState();
        boolean changed = chessClock.resetClock(index);
        if (changed) {
            addLog("[棋钟] 已重置 " + chessClock.clocks.get(index).side + " 的计时");
            commitClockChange(before);
        }
        return changed;
    }

    public List<String> clockCommandsForState(String state) {
        if (chessClock == null) return new ArrayList<>();
        ChessClockModel temp = chessClock.copy();
        if (state != null && !state.isEmpty()) temp.restoreState(state);
        String who = localPlayerSide == null || localPlayerSide.isEmpty() ? localPlayerName : localPlayerSide;
        return temp.encodeClockCommands(who);
    }

    public void applyClockCommands(List<String> commands) {
        if (chessClock == null || commands == null) return;
        for (String cmd : commands) {
            if (cmd != null && cmd.startsWith("CLOCK")) chessClock.applyClockCommand(cmd);
        }
        if (listener != null) listener.onChessClockChanged();
        invalidate();
    }

    public void resetCurrentMap() {
        if (module == null || map == null) {
            return;
        }
        String before = snapshotState();
        if (saveDir != null) {
            File f = saveFileFor(map);
            if (f.exists()) {
                f.delete();
            }
        }
        loadedMaps.remove(map.name);
        mapPieces.remove(map.name);
        for (int i = mapWindows.size() - 1; i >= 0; i--) {
            if (mapWindows.get(i) != null && mapWindows.get(i).md == map) {
                closeMapWindow(mapWindows.get(i));
            }
        }
        List<String> drop = new ArrayList<String>();
        for (Map.Entry<String, ContainerInfo> en : restoreContainers.entrySet()) {
            ContainerInfo c = en.getValue();
            if (c != null && (map.name.equals(c.map) || canonicalMapName(c.map).equals(map.name))) {
                drop.add(en.getKey());
            }
        }
        for (String id : drop) {
            restoreContainers.remove(id);
            onlineContainerDeck.remove(id);
        }
        setMap(map);
        commitUndo(before);
        addLog("[系统] 已重置当前地图初始棋子");
    }

    public void resetAll() {
        if (module == null) {
            return;
        }
        if (saveDir != null) {
            for (VmodModule.MapDef md : module.maps) {
                File f = saveFileFor(md);
                if (f.exists()) {
                    f.delete();
                }
            }
        }
        loadedMaps.clear();
        mapPieces.clear();
        mapWindows.clear();
        closeAllChartWindows();
        activeWindowTouch = null;
        windowTouchMode = 0;
        windowDragPiece = null;
        windowPieceDragging = false;
        restoreContainers.clear();
        onlineContainerDeck.clear();
        globalProps.clear();
        globalProps.putAll(module.globalProperties);
        for (TurnTrackerModel tm : turnTrackers) tm.reset();
        if (chessClock != null) chessClock.resetStates();
        onlineBaselineClock = "";
        onlineBaselineLos = "";
        lastClockTick = 0L;
        onlineBaselineTurns.clear();
        if (map != null) {
            setMap(map);
        }
        undoStack.clear();
        redoStack.clear();
        if (listener != null) {
            listener.onStateCommitted();
        }
        addLog("[系统] 已重置全部存档与全局属性");
    }

    private boolean handleScrollbarTouch(MotionEvent e) {
        if (map == null || module == null) {
            sbMode = 0;
            return false;
        }
        float sb = 18f * getResources().getDisplayMetrics().density;
        int w = getWidth();
        int h = getHeight();
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            float x = e.getX();
            float y = e.getY();
            boolean v = x >= w - sb && y < h - sb;
            boolean hb = y >= h - sb && x < w - sb;
            if (v && mapH * scale > h + 1f) {
                sbMode = 1;
                sbStartY = y;
                sbStartTy = ty;
                return true;
            }
            if (hb && mapW * scale > w + 1f) {
                sbMode = 2;
                sbStartX = x;
                sbStartTx = tx;
                return true;
            }
            sbMode = 0;
            return false;
        }
        if (sbMode == 0) {
            return false;
        }
        if (action == MotionEvent.ACTION_MOVE) {
            if (sbMode == 1) {
                float track = h - 2f * sb;
                float content = mapH * scale;
                float maxScroll = content - h;
                float thumb = Math.max(sb * 2f, track * h / content);
                float range = track - thumb;
                if (range > 0.5f) {
                    float dy = e.getY() - sbStartY;
                    ty = sbStartTy - dy * maxScroll / range;
                    if (ty > 0f) ty = 0f;
                    if (ty < -maxScroll) ty = -maxScroll;
                    fitMode = false;
                    invalidate();
                }
            } else if (sbMode == 2) {
                float track = w - 2f * sb;
                float content = mapW * scale;
                float maxScroll = content - w;
                float thumb = Math.max(sb * 2f, track * w / content);
                float range = track - thumb;
                if (range > 0.5f) {
                    float dx = e.getX() - sbStartX;
                    tx = sbStartTx - dx * maxScroll / range;
                    if (tx > 0f) tx = 0f;
                    if (tx < -maxScroll) tx = -maxScroll;
                    fitMode = false;
                    invalidate();
                }
            }
            return true;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            sbMode = 0;
            return true;
        }
        return true;
    }

    private void drawScrollbars(Canvas canvas) {
        if (map == null || map.boards.isEmpty()) {
            return;
        }
        float dens = getResources().getDisplayMetrics().density;
        float sb = 18f * dens;
        float w = getWidth();
        float h = getHeight();
        if (w < sb * 3 || h < sb * 3) {
            return;
        }
        sbPaint.setStyle(Paint.Style.FILL);
        sbPaint.setColor(0xFFF0F0F0);
        canvas.drawRect(w - sb, h - sb, w, h, sbPaint);
        canvas.drawRect(w - sb, 0, w, h - sb, sbPaint);
        canvas.drawRect(0, h - sb, w - sb, h, sbPaint);
        sbPaint.setColor(0xFF505050);
        drawTri(canvas, w - sb / 2f, sb * 0.5f, sb * 0.22f, true, false);
        drawTri(canvas, w - sb / 2f, h - sb - sb * 0.5f, sb * 0.22f, true, true);
        drawTri(canvas, sb * 0.5f, h - sb / 2f, sb * 0.22f, false, false);
        drawTri(canvas, w - sb - sb * 0.5f, h - sb / 2f, sb * 0.22f, false, true);
        drawSbThumb(canvas, w - sb, 0, w, h - sb, true, sb);
        drawSbThumb(canvas, 0, h - sb, w - sb, h, false, sb);
        sbPaint.setStyle(Paint.Style.STROKE);
        sbPaint.setStrokeWidth(1f);
        sbPaint.setColor(0xFF9A9A9A);
        canvas.drawRect(w - sb + 0.5f, 0.5f, w - 0.5f, h - sb - 0.5f, sbPaint);
        canvas.drawRect(0.5f, h - sb + 0.5f, w - sb - 0.5f, h - 0.5f, sbPaint);
        canvas.drawRect(w - sb + 0.5f, h - sb + 0.5f, w - 0.5f, h - 0.5f, sbPaint);
        canvas.drawLine(w - sb, sb, w, sb, sbPaint);
        canvas.drawLine(w - sb, h - 2f * sb, w, h - 2f * sb, sbPaint);
        canvas.drawLine(sb, h - sb, sb, h, sbPaint);
        canvas.drawLine(w - 2f * sb, h - sb, w - 2f * sb, h, sbPaint);
    }

    private void drawTri(Canvas canvas, float cx, float cy, float s, boolean vertical, boolean flip) {
        android.graphics.Path p = new android.graphics.Path();
        float dir = flip ? 1f : -1f;
        if (vertical) {
            p.moveTo(cx, cy + dir * s);
            p.lineTo(cx + s * 0.85f, cy - dir * s * 0.6f);
            p.lineTo(cx - s * 0.85f, cy - dir * s * 0.6f);
        } else {
            p.moveTo(cx + dir * s, cy);
            p.lineTo(cx - dir * s * 0.6f, cy + s * 0.85f);
            p.lineTo(cx - dir * s * 0.6f, cy - s * 0.85f);
        }
        p.close();
        sbPaint.setStyle(Paint.Style.FILL);
        canvas.drawPath(p, sbPaint);
    }

    private void drawSbThumb(Canvas canvas, float l, float t, float r, float b, boolean vertical, float sb) {
        float content = (vertical ? mapH : mapW) * scale;
        float view = vertical ? getHeight() : getWidth();
        if (content <= view + 1f) {
            return;
        }
        float track = (vertical ? (b - t) : (r - l)) - 2f * sb;
        if (track <= 0) {
            return;
        }
        float thumb = Math.max(sb * 2f, track * view / content);
        float maxScroll = content - view;
        float offset = vertical ? ty : tx;
        float frac = Math.max(0f, Math.min(1f, -offset / maxScroll));
        float start = (vertical ? t : l) + sb + frac * (track - thumb);
        float tl = vertical ? l + 2f : start;
        float tt = vertical ? start : t + 2f;
        float tr = vertical ? r - 2f : start + thumb;
        float tb = vertical ? start + thumb : b - 2f;
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xFFF6F6F6, 0xFFCDCDCD});
        g.setStroke((int) Math.max(1f, getResources().getDisplayMetrics().density * 0.6f), 0xFF7A7A7A);
        g.setCornerRadius(2f * getResources().getDisplayMetrics().density);
        g.setBounds((int) tl, (int) tt, (int) tr, (int) tb);
        g.draw(canvas);
    }

    private JSONArray serializePiecesJson(List<GPiece> list, String mapName) throws Exception {
        JSONArray arr = new JSONArray();
        for (GPiece p : list) {
            JSONObject po = new JSONObject();
            po.put("def", p.defText);
            po.put("en", p.entryName == null ? "" : p.entryName);
            if (p.vassalId != null && !p.vassalId.isEmpty()) {
                po.put("vid", p.vassalId);
            }
            po.put("x", (double) p.x);
            po.put("y", (double) p.y);
            JSONArray ta = new JSONArray();
            for (Trait t : p.traits) {
                JSONObject to = new JSONObject();
                to.put("k", t.kind);
                try {
                    to.put("s", VsavWriter.encodeTraitOwnState(t, mapName, p, p.vassalId));
                } catch (Throwable ignored) {
                }
                if ("emb2".equals(t.kind) || "emb1".equals(t.kind)) {
                    to.put("v", t.value);
                } else if ("markmoved".equals(t.kind)) {
                    to.put("m", t.hasMoved);
                } else if ("mark".equals(t.kind)) {
                    JSONArray mk = new JSONArray();
                    for (String mv : t.markerValues) {
                        mk.put(mv == null ? "" : mv);
                    }
                    to.put("mk", mk);
                } else if ("footprint".equals(t.kind)) {
                    to.put("fg", t.trailGlobalVisibility);
                    to.put("fl", t.trailLocalVisibility);
                    to.put("fs", t.trailStartMap == null ? "" : t.trailStartMap);
                    to.put("fi", t.trailInitialized);
                    to.put("fe", t.trailEverInitialized);
                    JSONArray pts = new JSONArray();
                    for (int[] pt : t.trailPoints) {
                        JSONArray pa = new JSONArray();
                        pa.put(pt[0]);
                        pa.put(pt[1]);
                        pts.put(pa);
                    }
                    to.put("fp", pts);
                } else if ("label".equals(t.kind)) {
                    to.put("lt", t.labelText == null ? "" : t.labelText);
                } else if ("AreaOfEffect".equals(t.kind)) {
                    to.put("aa", t.aoeActive);
                    to.put("al", t.aoeLocallyActive);
                } else if ("PROP".equals(t.kind)) {
                    to.put("dv", t.dynValue == null ? "" : t.dynValue);
                } else if ("report".equals(t.kind)) {
                    to.put("rc", t.reportCycleIndex);
                } else if ("rotate".equals(t.kind)) {
                    to.put("ri", t.rotAngleIndex);
                    to.put("rf", t.rotFreeAngle);
                } else if ("obs".equals(t.kind)) {
                    to.put("ob", t.obsObscuredBy == null ? "" : t.obsObscuredBy);
                }
                ta.put(to);
            }
            po.put("t", ta);
            arr.put(po);
        }
        return arr;
    }

    private List<GPiece> deserializePiecesJson(JSONArray arr) throws Exception {
        List<GPiece> list = new ArrayList<>();
        if (arr == null) {
            return list;
        }
        for (int i = 0; i < arr.length(); i++) {
            JSONObject po = arr.getJSONObject(i);
            String def = po.optString("def", "");
            List<Trait> traits = PieceDecoder.decode(module, def);
            if (traits.isEmpty()) {
                continue;
            }
            JSONArray ta = po.optJSONArray("t");
            if (ta != null) {
                for (int j = 0; j < ta.length() && j < traits.size(); j++) {
                    JSONObject to = ta.getJSONObject(j);
                    Trait t = traits.get(j);
                    if (!t.kind.equals(to.optString("k", ""))) {
                        continue;
                    }
                    if (to.has("s")) {
                        PieceDecoder.applyTraitState(t, to.optString("s", ""));
                    } else if ("emb2".equals(t.kind) || "emb1".equals(t.kind)) {
                        t.value = to.optInt("v", t.value);
                    } else if ("markmoved".equals(t.kind)) {
                        t.hasMoved = to.optBoolean("m", t.hasMoved);
                    } else if ("mark".equals(t.kind)) {
                        JSONArray mk = to.optJSONArray("mk");
                        if (mk != null) {
                            for (int k = 0; k < mk.length() && k < t.markerValues.length; k++) {
                                t.markerValues[k] = mk.optString(k, "");
                            }
                        }
                    } else if ("footprint".equals(t.kind)) {
                        t.trailGlobalVisibility = to.optBoolean("fg", t.trailGlobalVisibility);
                        t.trailLocalVisibility = to.optBoolean("fl", t.trailLocalVisibility);
                        t.trailStartMap = to.optString("fs", t.trailStartMap);
                        t.trailInitialized = to.optBoolean("fi", t.trailInitialized);
                        t.trailEverInitialized = to.optBoolean("fe", t.trailEverInitialized);
                        JSONArray pts = to.optJSONArray("fp");
                        if (pts != null) {
                            t.trailPoints.clear();
                            for (int k = 0; k < pts.length(); k++) {
                                JSONArray pa = pts.optJSONArray(k);
                                if (pa != null) {
                                    t.trailPoints.add(new int[]{pa.optInt(0), pa.optInt(1)});
                                }
                            }
                        }
                    } else if ("label".equals(t.kind)) {
                        t.labelText = to.optString("lt", t.labelText);
                    } else if ("AreaOfEffect".equals(t.kind)) {
                        t.aoeActive = to.optBoolean("aa", t.aoeActive);
                        t.aoeLocallyActive = to.optBoolean("al", t.aoeLocallyActive);
                    } else if ("PROP".equals(t.kind)) {
                        t.dynValue = to.optString("dv", t.dynValue);
                    } else if ("report".equals(t.kind)) {
                        t.reportCycleIndex = to.optInt("rc", t.reportCycleIndex);
                    } else if ("rotate".equals(t.kind)) {
                        t.rotAngleIndex = to.optInt("ri", t.rotAngleIndex);
                        t.rotFreeAngle = to.optDouble("rf", t.rotFreeAngle);
                    } else if ("obs".equals(t.kind)) {
                        t.obsObscuredBy = to.optString("ob", t.obsObscuredBy);
                    }
                }
            }
            GPiece p = new GPiece(module, def, traits, (float) po.optDouble("x", 0), (float) po.optDouble("y", 0));
            p.entryName = po.optString("en", "");
            p.vassalId = po.optString("vid", "");
            list.add(p);
        }
        return list;
    }

    private JSONArray serializeContainersJson() throws Exception {
        JSONArray arr = new JSONArray();
        for (Map.Entry<String, ContainerInfo> en : restoreContainers.entrySet()) {
            ContainerInfo c = en.getValue();
            if (c == null || en.getKey() == null) {
                continue;
            }
            JSONObject co = new JSONObject();
            co.put("id", en.getKey());
            co.put("map", c.map == null ? "" : c.map);
            co.put("x", (double) c.x);
            co.put("y", (double) c.y);
            co.put("deck", c.deck);
            co.put("fd", c.faceDown);
            if (c.deckType != null && !c.deckType.isEmpty()) co.put("dt", c.deckType);
            JSONArray ch = new JSONArray();
            for (String s : c.children) {
                if (s != null) ch.put(s);
            }
            co.put("children", ch);
            arr.put(co);
        }
        return arr;
    }

    private void deserializeContainersJson(JSONArray arr) {
        restoreContainers.clear();
        onlineContainerDeck.clear();
        if (arr == null) {
            return;
        }
        for (int i = 0; i < arr.length(); i++) {
            JSONObject co = arr.optJSONObject(i);
            if (co == null) {
                continue;
            }
            String id = co.optString("id", "");
            if (id.isEmpty()) {
                continue;
            }
            ContainerInfo c = new ContainerInfo();
            c.map = co.optString("map", "");
            c.x = (float) co.optDouble("x", 0);
            c.y = (float) co.optDouble("y", 0);
            c.deck = co.optBoolean("deck", false);
            c.faceDown = co.optBoolean("fd", false);
            c.deckType = co.optString("dt", "");
            JSONArray ch = co.optJSONArray("children");
            if (ch != null) {
                for (int j = 0; j < ch.length(); j++) {
                    c.children.add(ch.optString(j, ""));
                }
            }
            restoreContainers.put(id, c);
            onlineContainerDeck.put(id, c.deck);
        }
    }

    private String snapshotState() {
        if (module == null) {
            return null;
        }
        try {
            ensureOnlineIds();
            JSONObject rootObj = new JSONObject();
            JSONArray mapsArr = new JSONArray();
            for (VmodModule.MapDef md : module.maps) {
                if (!loadedMaps.contains(md.name)) {
                    continue;
                }
                JSONObject mo = new JSONObject();
                mo.put("name", md.name);
                mo.put("pieces", serializePiecesJson(mapPieces.get(md.name), md.name));
                mapsArr.put(mo);
            }
            rootObj.put("maps", mapsArr);
            rootObj.put("current", map == null ? "" : map.name);
            JSONObject props = new JSONObject();
            for (Map.Entry<String, String> en : globalProps.entrySet()) {
                if (en.getKey() != null) {
                    props.put(en.getKey(), en.getValue() == null ? "" : en.getValue());
                }
            }
            rootObj.put("props", props);
            rootObj.put("containers", serializeContainersJson());
            JSONArray turns = new JSONArray();
            for (TurnTrackerModel tm : turnTrackers) {
                JSONObject to = new JSONObject();
                to.put("id", tm.id == null ? "" : tm.id);
                to.put("state", tm.getState());
                turns.put(to);
            }
            rootObj.put("turns", turns);
            if (chessClock != null) {
                rootObj.put("clock", chessClock.serializeState());
            }
            rootObj.put("los", losStateString());
            return rootObj.toString();
        } catch (Throwable t) {
            Log.w(TAG, "snapshot failed", t);
            return null;
        }
    }

    private void applyGeometry(VmodModule.MapDef md) {
        float[] total = new float[2];
        float[][] lay = layoutBoards(md, total);
        boardLefts = new float[md.boards.size()];
        boardTops = new float[md.boards.size()];
        for (int i = 0; i < md.boards.size() && i < lay.length; i++) {
            boardLefts[i] = lay[i][0];
            boardTops[i] = lay[i][1];
        }
        mapW = Math.max(600f, total[0] + Math.max(0, md.edgeWidth));
        mapH = Math.max(400f, total[1] + Math.max(0, md.edgeHeight));
    }

    private void restoreSnapshot(String snapshot) {
        if (snapshot == null || module == null) {
            return;
        }
        try {
            clearExpansion();
            JSONObject rootObj = new JSONObject(snapshot);
            JSONArray mapsArr = rootObj.optJSONArray("maps");
            mapPieces.clear();
            loadedMaps.clear();
            if (mapsArr != null) {
                for (int i = 0; i < mapsArr.length(); i++) {
                    JSONObject mo = mapsArr.getJSONObject(i);
                    String name = mo.optString("name", "");
                    VmodModule.MapDef md = module.findMap(name);
                    if (md == null) {
                        continue;
                    }
                    mapPieces.put(md.name, deserializePiecesJson(mo.optJSONArray("pieces")));
                    loadedMaps.add(md.name);
                }
            }
            JSONObject props = rootObj.optJSONObject("props");
            if (props != null) {
                globalProps.clear();
                java.util.Iterator<String> it = props.keys();
                while (it.hasNext()) {
                    String k = it.next();
                    globalProps.put(k, props.optString(k, ""));
                }
            }
            deserializeContainersJson(rootObj.optJSONArray("containers"));
            JSONArray turns = rootObj.optJSONArray("turns");
            if (turns != null) {
                for (int i = 0; i < turns.length(); i++) {
                    JSONObject to = turns.optJSONObject(i);
                    if (to == null) continue;
                    String tid = to.optString("id", "");
                    String tstate = to.optString("state", "");
                    for (TurnTrackerModel tm : turnTrackers) {
                        if (tid.equals(tm.id)) {
                            tm.setState(tstate);
                            break;
                        }
                    }
                }
            }
            String clockState = rootObj.optString("clock", "");
            if (chessClock != null && !clockState.isEmpty()) {
                chessClock.restoreState(clockState);
            }
            applyLosStateString(rootObj.optString("los", ""));
            String curName = rootObj.optString("current", "");
            VmodModule.MapDef targetMap = module.findMap(curName);
            if (targetMap == null) {
                targetMap = map;
            }
            boolean mapChanged = targetMap != null && targetMap != map;
            map = targetMap;
            if (map != null) {
                applyGeometry(map);
                pieces = piecesForMap(map);
            }
            selected = null;
            selectedDeck = null;
            if (mapChanged) {
                initialFitPending = true;
                if (getWidth() > 0) {
                    fitToScreen();
                }
            }
            invalidate();
            if (listener != null) {
                listener.onSelectionChanged(null);
            }
        } catch (Throwable t) {
            Log.w(TAG, "restore snapshot failed", t);
        }
    }

    private void commitUndo(String before) {
        if (before == null || undoBatchDepth > 0) {
            return;
        }
        syncLocalDeckContainers();
        String now = snapshotState();
        if (now != null && !before.equals(now)) {
            UndoEntry entry = new UndoEntry();
            entry.beforeSnapshot = before;
            entry.afterSnapshot = now;
            try {
                List<String> fwd = new ArrayList<String>();
                List<String> inv = new ArrayList<String>();
                buildSnapshotDiff(before, now, fwd, inv);
                entry.forwardCommands = joinCommandLog(fwd);
                entry.inverseCommands = joinCommandLog(inv);
            } catch (Throwable t) {
                Log.w(TAG, "build command log diff failed", t);
            }
            undoStack.add(entry);
            while (undoStack.size() > 25) {
                undoStack.remove(0);
            }
            redoStack.clear();
            if (listener != null) {
                listener.onStateCommitted();
            }
        }
    }

    private static String joinCommandLog(List<String> cmds) {
        if (cmds == null || cmds.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cmds.size(); i++) {
            if (i > 0) sb.append((char) 27);
            sb.append(cmds.get(i));
        }
        return sb.toString();
    }

    private Map<String, PieceWire> snapshotPieceWires(JSONObject root) throws Exception {
        Map<String, PieceWire> out = new LinkedHashMap<String, PieceWire>();
        JSONArray maps = root.optJSONArray("maps");
        if (maps == null) return out;
        for (int mi = 0; mi < maps.length(); mi++) {
            JSONObject mo = maps.getJSONObject(mi);
            String mapName = mo.optString("name", "");
            JSONArray pieces = mo.optJSONArray("pieces");
            if (pieces == null) continue;
            for (int pi = 0; pi < pieces.length(); pi++) {
                JSONObject po = pieces.getJSONObject(pi);
                String id = po.optString("vid", "");
                if (id.isEmpty()) continue;
                String def = po.optString("def", "");
                List<Trait> tr = PieceDecoder.decode(module, def);
                if (tr.isEmpty()) continue;
                JSONArray ta = po.optJSONArray("t");
                if (ta != null) {
                    for (int ti = 0; ti < ta.length() && ti < tr.size(); ti++) {
                        JSONObject to = ta.optJSONObject(ti);
                        if (to == null) continue;
                        Trait t = tr.get(ti);
                        if (!t.kind.equals(to.optString("k", ""))) continue;
                        if (to.has("s")) PieceDecoder.applyTraitState(t, to.optString("s", ""));
                    }
                }
                GPiece p = new GPiece(module, def, tr,
                    (float) po.optDouble("x", 0), (float) po.optDouble("y", 0));
                p.vassalId = id;
                p.entryName = po.optString("en", "");
                out.put(id, buildPieceWire(p, mapName));
            }
        }
        return out;
    }

    private Map<String, String> snapshotContainerStates(JSONObject root) throws Exception {
        Map<String, String> out = new LinkedHashMap<String, String>();
        JSONArray arr = root.optJSONArray("containers");
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject co = arr.optJSONObject(i);
            if (co == null) continue;
            String id = co.optString("id", "");
            if (id.isEmpty()) continue;
            ContainerInfo c = new ContainerInfo();
            c.map = co.optString("map", "");
            c.x = (float) co.optDouble("x", 0);
            c.y = (float) co.optDouble("y", 0);
            c.deck = co.optBoolean("deck", false);
            c.faceDown = co.optBoolean("fd", false);
            c.deckType = co.optString("dt", "");
            JSONArray ch = co.optJSONArray("children");
            if (ch != null) {
                for (int j = 0; j < ch.length(); j++) c.children.add(ch.optString(j, ""));
            }
            out.put(id, encodeContainerState(c));
        }
        return out;
    }

    private static Map<String, String> snapshotProps(JSONObject root) {
        Map<String, String> out = new LinkedHashMap<String, String>();
        JSONObject p = root.optJSONObject("props");
        if (p == null) return out;
        java.util.Iterator<String> it = p.keys();
        while (it.hasNext()) {
            String k = it.next();
            out.put(k, p.optString(k, ""));
        }
        return out;
    }

    private static Map<String, String> snapshotTurnStates(JSONObject root) {
        Map<String, String> out = new LinkedHashMap<String, String>();
        JSONArray arr = root.optJSONArray("turns");
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject to = arr.optJSONObject(i);
            if (to == null) continue;
            out.put(to.optString("id", ""), to.optString("state", ""));
        }
        return out;
    }

    private static String encodeTurnCommand(String id, String state) {
        return new Seq.Encoder('\t').append("TURN" + (id == null ? "" : id))
            .append(state == null ? "" : state).getValue();
    }

    /**
     * Build forward and inverse VASSAL command logs describing the transition
     * between two snapshots: Add/RemovePiece (+/-, -/), MovePiece (M/),
     * ChangePiece (D/), GlobalProperty and container changes.
     */
    private void buildSnapshotDiff(String beforeSnap, String afterSnap,
                                   List<String> forward, List<String> inverse) throws Exception {
        JSONObject oldRoot = new JSONObject(beforeSnap);
        JSONObject newRoot = new JSONObject(afterSnap);
        Map<String, PieceWire> oldP = snapshotPieceWires(oldRoot);
        Map<String, PieceWire> newP = snapshotPieceWires(newRoot);
        Set<String> ids = new java.util.LinkedHashSet<String>();
        ids.addAll(oldP.keySet());
        ids.addAll(newP.keySet());
        for (String id : ids) {
            PieceWire a = oldP.get(id);
            PieceWire b = newP.get(id);
            if (a == null && b != null) {
                forward.add("+/" + new Seq.Encoder('/').append(id).append(b.type).append(b.state).getValue());
                inverse.add("-/" + id);
            } else if (a != null && b == null) {
                forward.add("-/" + id);
                inverse.add("+/" + new Seq.Encoder('/').append(id).append(a.type).append(a.state).getValue());
            } else if (a != null) {
                if (!a.type.equals(b.type)) {
                    forward.add("-/" + id);
                    forward.add("+/" + new Seq.Encoder('/').append(id).append(b.type).append(b.state).getValue());
                    inverse.add("-/" + id);
                    inverse.add("+/" + new Seq.Encoder('/').append(id).append(a.type).append(a.state).getValue());
                } else {
                    boolean moved = !a.map.equals(b.map) || a.x != b.x || a.y != b.y;
                    if (moved) {
                        forward.add(encodeOnlineMove(id, b, a, localPlayerId));
                        inverse.add(encodeOnlineMove(id, a, b, localPlayerId));
                    }
                    if (!a.sig.equals(b.sig)) {
                        forward.add(encodeOnlineChange(id, b.state));
                        inverse.add(encodeOnlineChange(id, a.state));
                    }
                }
            }
        }
        Map<String, String> oldC = snapshotContainerStates(oldRoot);
        Map<String, String> newC = snapshotContainerStates(newRoot);
        Set<String> cids = new java.util.LinkedHashSet<String>();
        cids.addAll(oldC.keySet());
        cids.addAll(newC.keySet());
        for (String cid : cids) {
            String a = oldC.get(cid);
            String b = newC.get(cid);
            boolean isDeck = Boolean.TRUE.equals(onlineContainerDeck.get(cid));
            String ctype = isDeck ? "deck" : "stack";
            if (a == null && b != null) {
                forward.add("+/" + new Seq.Encoder('/').append(cid).append(ctype).append(b).getValue());
                inverse.add("-/" + cid);
            } else if (a != null && b == null) {
                forward.add("-/" + cid);
                inverse.add("+/" + new Seq.Encoder('/').append(cid).append(ctype).append(a).getValue());
            } else if (a != null && b != null && !a.equals(b)) {
                forward.add(encodeOnlineChange(cid, b));
                inverse.add(encodeOnlineChange(cid, a));
            }
        }
        Map<String, String> oldPr = snapshotProps(oldRoot);
        Map<String, String> newPr = snapshotProps(newRoot);
        Set<String> keys = new java.util.LinkedHashSet<String>();
        keys.addAll(oldPr.keySet());
        keys.addAll(newPr.keySet());
        for (String k : keys) {
            if (k == null || k.isEmpty()) continue;
            String a = oldPr.get(k) == null ? "" : oldPr.get(k);
            String b = newPr.get(k) == null ? "" : newPr.get(k);
            if (!a.equals(b)) {
                forward.add(encodeOnlineGlobalProperty(k, b));
                inverse.add(encodeOnlineGlobalProperty(k, a));
            }
        }
        Map<String, String> oldT = snapshotTurnStates(oldRoot);
        Map<String, String> newT = snapshotTurnStates(newRoot);
        Set<String> tids = new java.util.LinkedHashSet<String>();
        tids.addAll(oldT.keySet());
        tids.addAll(newT.keySet());
        for (String tid : tids) {
            String a = oldT.get(tid);
            String b = newT.get(tid);
            if (a == null) a = "";
            if (b == null) b = "";
            if (!a.equals(b)) {
                forward.add(encodeTurnCommand(tid, b));
                inverse.add(encodeTurnCommand(tid, a));
            }
        }
        String oldClock = oldRoot.optString("clock", "");
        String newClock = newRoot.optString("clock", "");
        if (!oldClock.equals(newClock)) {
            forward.addAll(clockCommandsForState(newClock));
            inverse.addAll(clockCommandsForState(oldClock));
        }
        String oldLos = oldRoot.optString("los", "");
        String newLos = newRoot.optString("los", "");
        if (!oldLos.equals(newLos)) {
            String fc = encodeLosCommandForState(newLos);
            if (!fc.isEmpty()) forward.add(fc);
            String ic = encodeLosCommandForState(oldLos);
            if (!ic.isEmpty()) inverse.add(ic);
        }
    }

    private boolean applyCommandLog(String stream) {
        if (stream == null || stream.isEmpty()) return false;
        applyOnlineStream(stream);
        if (selected != null && (pieces == null || !pieces.contains(selected))) {
            selected = null;
        }
        pruneExpandedStack();
        invalidate();
        return true;
    }

    private boolean applyUndoEntry(UndoEntry entry, boolean undoDirection) {
        if (entry == null) return false;
        String cmd = undoDirection ? entry.inverseCommands : entry.forwardCommands;
        String target = undoDirection ? entry.beforeSnapshot : entry.afterSnapshot;
        boolean ok = false;
        if (cmd != null && !cmd.isEmpty()) {
            try {
                applyCommandLog(cmd);
                ok = true;
            } catch (Throwable t) {
                Log.w(TAG, "command log replay failed, restoring snapshot", t);
                ok = false;
            }
        }
        if (!ok && target != null) {
            restoreSnapshot(target);
        }
        return true;
    }

    public int startVlogReplay(List<String> commands) {
        vlogCommands.clear();
        vlogIndex = 0;
        if (commands != null) {
            for (String c : commands) {
                if (c != null && !c.isEmpty()) vlogCommands.add(c);
            }
        }
        if (!vlogCommands.isEmpty()) {
            addLog("[回放] 已载入 VLOG：共 " + vlogCommands.size() + " 条命令，等待回放");
        }
        return vlogCommands.size();
    }

    public void clearVlogReplay() {
        vlogCommands.clear();
        vlogIndex = 0;
    }

    public int replayRemaining() {
        return Math.max(0, vlogCommands.size() - vlogIndex);
    }

    public int replayTotal() {
        return vlogCommands.size();
    }

    public boolean replayNext() {
        if (vlogIndex >= vlogCommands.size()) {
            addLog("[回放] 已到达日志末尾");
            return false;
        }
        String cmd = vlogCommands.get(vlogIndex++);
        if (cmd != null && !cmd.isEmpty() && !cmd.startsWith("UNDO\t")) {
            String before = snapshotState();
            applyOnlineStream(cmd);
            if (lastOnlineStreamFailed) {
                restoreSnapshot(before);
                addLog("[回放] 步骤 " + vlogIndex + " 执行失败，已回退快照");
            }
        }
        addLog("[回放] 步骤 " + vlogIndex + "/" + vlogCommands.size());
        invalidate();
        if (listener != null) {
            listener.onSelectionChanged(selected);
        }
        return true;
    }

    public int replayAll() {
        int applied = 0;
        String before = snapshotState();
        boolean failed = false;
        while (vlogIndex < vlogCommands.size()) {
            String cmd = vlogCommands.get(vlogIndex++);
            if (cmd != null && !cmd.isEmpty() && !cmd.startsWith("UNDO\t")) {
                applyOnlineStream(cmd);
                if (lastOnlineStreamFailed) { failed = true; break; }
                applied++;
            }
        }
        if (failed) {
            restoreSnapshot(before);
            addLog("[回放] 回放失败，已回退到回放前快照");
        } else {
            addLog("[回放] 全部回放完成（" + replayTotal() + " 条命令）");
        }
        invalidate();
        if (listener != null) {
            listener.onSelectionChanged(selected);
        }
        return applied;
    }

    public boolean undo() {
        if (undoStack.isEmpty()) {
            addLog("[系统] 没有可撤销的操作");
            return false;
        }
        UndoEntry entry = undoStack.remove(undoStack.size() - 1);
        applyUndoEntry(entry, true);
        redoStack.add(entry);
        if (listener != null) {
            listener.onSelectionChanged(selected);
            listener.onStateCommitted();
        }
        addLog("[命令日志] 撤销（反向命令 " + countStreamLeaves(entry.inverseCommands) + " 条）");
        return true;
    }

    public boolean redo() {
        if (redoStack.isEmpty()) {
            addLog("[系统] 没有可重做的步骤");
            return false;
        }
        UndoEntry entry = redoStack.remove(redoStack.size() - 1);
        applyUndoEntry(entry, false);
        undoStack.add(entry);
        if (listener != null) {
            listener.onSelectionChanged(selected);
            listener.onStateCommitted();
        }
        addLog("[命令日志] 重做（正向命令 " + countStreamLeaves(entry.forwardCommands) + " 条）");
        return true;
    }

    private static int countStreamLeaves(String stream) {
        if (stream == null || stream.isEmpty()) return 0;
        int n = 1;
        for (int i = 0; i < stream.length(); i++) {
            if (stream.charAt(i) == (char) 27) n++;
        }
        return n;
    }

    public int loadExternalGame(Map<String, List<GPiece>> loaded, String label) {
        return loadExternalGame(loaded, null, label);
    }

    public int loadExternalGame(Map<String, List<GPiece>> loaded,
                                List<VsavLoader.Container> containers, String label) {
        return loadExternalGame(loaded, containers, null, null, label);
    }

    public int loadExternalGame(Map<String, List<GPiece>> loaded,
                                List<VsavLoader.Container> containers,
                                Map<String, String> turnStates, String label) {
        return loadExternalGame(loaded, containers, turnStates, null, label);
    }

    public int loadExternalGame(Map<String, List<GPiece>> loaded,
                                List<VsavLoader.Container> containers,
                                Map<String, String> turnStates,
                                List<String> clockCommands, String label) {
        if (module == null || loaded == null) {
            return 0;
        }
        clearSavedStates();
        clearExpansion();
        closeAllMapWindows();
        closeAllChartWindows();
        mapPieces.clear();
        loadedMaps.clear();
        restoreContainers.clear();
        onlineContainerDeck.clear();
        onlineBaselineTurns.clear();
        onlineBaselineClock = "";
        lastClockTick = 0L;
        for (TurnTrackerModel tm : turnTrackers) tm.reset();
        if (turnStates != null) {
            for (TurnTrackerModel tm : turnTrackers) {
                String st = turnStates.get(tm.id == null ? "" : tm.id);
                if (st != null) tm.setState(st);
            }
        }
        if (chessClock != null) {
            chessClock.resetStates();
            if (clockCommands != null) {
                for (String cc : clockCommands) {
                    if (cc == null) continue;
                    if (cc.startsWith("CLOCK")) chessClock.applyClockCommand(cc);
                    else if (cc.startsWith("LOS")) applyLosCommandString(cc);
                }
            }
        } else if (clockCommands != null) {
            for (String cc : clockCommands) {
                if (cc != null && cc.startsWith("LOS")) applyLosCommandString(cc);
            }
        }
        undoStack.clear();
        redoStack.clear();
        clearVlogReplay();
        int total = 0;
        List<GPiece> loadedList = new ArrayList<GPiece>();
        for (Map.Entry<String, List<GPiece>> en : loaded.entrySet()) {
            VmodModule.MapDef md = module.findMap(en.getKey());
            if (md == null) {
                continue;
            }
            List<GPiece> copy = new ArrayList<>(en.getValue());
            mapPieces.put(md.name, copy);
            loadedMaps.add(md.name);
            total += en.getValue().size();
            loadedList.addAll(copy);
        }
        if (containers != null) {
            for (VsavLoader.Container vc : containers) {
                if (vc == null || vc.id == null || vc.id.isEmpty()) {
                    continue;
                }
                ContainerInfo c = new ContainerInfo();
                c.map = vc.map == null ? "" : vc.map;
                c.x = vc.x;
                c.y = vc.y;
                c.deck = vc.deck;
                c.faceDown = vc.faceDown;
                c.deckType = vc.type == null ? "" : vc.type;
                c.children.addAll(vc.children);
                restoreContainers.put(vc.id, c);
                onlineContainerDeck.put(vc.id, c.deck);
            }
        }
        for (String mn : new ArrayList<>(loadedMaps)) {
            VmodModule.MapDef md = module.findMap(mn);
            if (md != null) ensureDeckContainers(md);
        }
        VmodModule.MapDef target = (map != null && mapPieces.containsKey(map.name)) ? map : null;
        if (target == null) {
            int best = -1;
            for (Map.Entry<String, List<GPiece>> en : mapPieces.entrySet()) {
                if (en.getValue().size() > best) {
                    best = en.getValue().size();
                    target = module.findMap(en.getKey());
                }
            }
        }
        if (target == null) {
            target = module.getMainMap();
        }
        if (target != null) {
            map = target;
            applyGeometry(target);
            pieces = piecesForMap(target);
            selected = null;
            selectedDeck = null;
            initialFitPending = true;
            if (getWidth() > 0) {
                fitToScreen();
            }
        } else {
            pieces = new ArrayList<>();
        }
        invalidate();
        if (listener != null) {
            listener.onSelectionChanged(null);
        }
        if (listener != null) {
            listener.onStateCommitted();
        }
        if (listener != null) {
            listener.onTurnTrackerChanged();
        }
        if (listener != null) {
            listener.onChessClockChanged();
        }
        autoAttachPieces(loadedList);
        addLog("[系统] 已载入存档：" + label + "（" + total + " 枚棋子）");
        return total;
    }

    // ================= Original VASSAL online synchronization =================

    private String canonicalMapName(String key) {
        VmodModule.MapDef md = module == null ? null : module.findMap(key);
        return md != null ? md.name : key;
    }

    private GPiece onlineFindPieceById(String id) {
        if (id == null || id.isEmpty()) return null;
        GPiece off = onlineOffMap.get(id);
        if (off != null) return off;
        for (List<GPiece> list : mapPieces.values()) {
            if (list == null) continue;
            for (GPiece p : list) {
                if (p != null && id.equals(p.vassalId)) return p;
            }
        }
        if (pieces != null) {
            for (GPiece p : pieces) {
                if (p != null && id.equals(p.vassalId)) return p;
            }
        }
        return null;
    }

    public void setOnlineRosterEntry(String id, String name, String side) {
        if (id == null || id.isEmpty()) {
            return;
        }
        onlineRoster.put(id, new String[]{name == null ? "" : name, side == null ? "" : side});
        if (listener != null) {
            listener.onVassalRosterChanged();
        }
    }

    public void removeOnlineRosterEntry(String id) {
        if (id == null || id.isEmpty()) {
            return;
        }
        if (onlineRoster.remove(id) != null && listener != null) {
            listener.onVassalRosterChanged();
        }
    }

    public String[] getOnlineRosterEntry(String id) {
        if (id == null) {
            return null;
        }
        return onlineRoster.get(id);
    }

    public Map<String, String[]> getOnlineRoster() {
        return new LinkedHashMap<String, String[]>(onlineRoster);
    }

    public void clearOnlineRoster() {
        if (!onlineRoster.isEmpty()) {
            onlineRoster.clear();
            if (listener != null) {
                listener.onVassalRosterChanged();
            }
        }
    }

    private void ensureOnlineIds() {
        long now = System.currentTimeMillis() * 1000L;
        if (nextOnlineId < now) nextOnlineId = now;
        Set<String> seenIds = new HashSet<String>();
        List<List<GPiece>> lists = new ArrayList<List<GPiece>>(mapPieces.values());
        if (pieces != null) lists.add(pieces);
        Set<List<GPiece>> visitedLists = java.util.Collections.newSetFromMap(
            new java.util.IdentityHashMap<List<GPiece>, Boolean>());
        Set<GPiece> visitedPieces = java.util.Collections.newSetFromMap(
            new java.util.IdentityHashMap<GPiece, Boolean>());
        for (List<GPiece> list : lists) {
            if (list == null || !visitedLists.add(list)) continue;
            for (GPiece p : list) {
                if (p == null || !visitedPieces.add(p)) continue;
                if (p.vassalId == null || p.vassalId.isEmpty() || seenIds.contains(p.vassalId)) {
                    String nid;
                    do { nid = String.valueOf(nextOnlineId++); }
                    while (seenIds.contains(nid) || onlineFindPieceById(nid) != null);
                    p.vassalId = nid;
                }
                seenIds.add(p.vassalId);
            }
        }
    }

    private List<GPiece> onlineListForMap(String mapName) {
        String key = canonicalMapName(mapName);
        List<GPiece> list = mapPieces.get(key);
        if (list == null) {
            list = new ArrayList<GPiece>();
            mapPieces.put(key, list);
            loadedMaps.add(key);
        }
        return list;
    }

    private static Trait findBasicTrait(List<Trait> traits) {
        if (traits == null) return null;
        for (int i = traits.size() - 1; i >= 0; i--) {
            if ("piece".equals(traits.get(i).kind)) return traits.get(i);
        }
        for (Trait t : traits) {
            if ("piece".equals(t.kind)) return t;
        }
        return null;
    }

    private void removeFromAllMaps(GPiece p) {
        for (List<GPiece> list : mapPieces.values()) {
            if (list != null) list.remove(p);
        }
        if (pieces != null) pieces.remove(p);
        if (p != null) onlineOffMap.remove(p.vassalId);
    }

    private PieceWire buildPieceWire(GPiece p, String mapName) {
        PieceWire w = new PieceWire();
        w.type = VsavWriter.encodeType(p);
        w.state = VsavWriter.encodeState(p, mapName, p.vassalId);
        w.sig = VsavWriter.encodeTraitSignature(p, mapName, p.vassalId);
        w.map = mapName == null ? "null" : mapName;
        w.x = Math.round(p.x);
        w.y = Math.round(p.y);
        return w;
    }

    private Map<String, PieceWire> collectCurrentWires() {
        Map<String, PieceWire> cur = new LinkedHashMap<String, PieceWire>();
        for (Map.Entry<String, List<GPiece>> en : mapPieces.entrySet()) {
            String mapName = canonicalMapName(en.getKey());
            List<GPiece> list = en.getValue();
            if (list == null) continue;
            for (GPiece p : list) {
                if (p == null || p.vassalId == null || p.vassalId.isEmpty()) continue;
                cur.put(p.vassalId, buildPieceWire(p, mapName));
            }
        }
        if (map != null && pieces != null && mapPieces.get(map.name) != pieces) {
            for (GPiece p : pieces) {
                if (p == null || p.vassalId == null || p.vassalId.isEmpty()) continue;
                cur.put(p.vassalId, buildPieceWire(p, map.name));
            }
        }
        return cur;
    }

    public void prepareOnlineMode() {
        if (module == null) return;
        if (onlineMode) {
            ensureOnlineIds();
            resetOnlineBaseline();
            return;
        }
        onlineMode = false;
        for (VmodModule.MapDef md : module.maps) piecesForMap(md);
        onlineMode = true;
        ensureOnlineIds();
        resetOnlineBaseline();
    }

    public void setOnlineMode(boolean on) {
        if (!on) {
            onlineMode = false;
            applyingOnline = false;
            restoringOnline = false;
            onlineBaseline.clear();
            onlineBaselineProps.clear();
            onlineBaselineContainers.clear();
            restoreContainers.clear();
            onlineContainerDeck.clear();
            restorePending.clear();
            onlineOffMap.clear();
            onlineRoster.clear();
            return;
        }
        if (!onlineMode) prepareOnlineMode();
    }

    public boolean isOnlineMode() { return onlineMode; }

    public void clearForOnlineSync() {
        if (module == null) return;
        onlineMode = true;
        closeAllMapWindows();
        closeAllChartWindows();
        clearExpansion();
        mapPieces.clear();
        loadedMaps.clear();
        restoreContainers.clear();
        onlineContainerDeck.clear();
        restorePending.clear();
        onlineOffMap.clear();
        onlineRoster.clear();
        globalProps.clear();
        globalProps.putAll(module.globalProperties);
        undoStack.clear();
        redoStack.clear();
        selected = null;
        selectedDeck = null;
        pieces = new ArrayList<GPiece>();
        onlineBaseline.clear();
        onlineBaselineProps.clear();
        onlineBaselineContainers.clear();
        onlineBaselineTurns.clear();
        onlineBaselineClock = "";
        onlineBaselineLos = "";
        if (chessClock != null) chessClock.resetStates();
        losDef = null;
        losMap = null;
        losVisible = false;
        losPersisting = false;
        losActive = false;
        losDragging = false;
        losFrom = losTo = losRangeText = "";
        for (TurnTrackerModel tm : turnTrackers) tm.reset();
        if (map != null) applyGeometry(map);
        invalidate();
        if (listener != null) listener.onSelectionChanged(null);
    }

    public void resetOnlineBaseline() {
        onlineBaseline.clear();
        onlineBaselineProps.clear();
        onlineBaselineContainers.clear();
        if (module == null) return;
        if (onlineMode || restoringOnline) syncLocalStackContainers();
        ensureOnlineIds();
        onlineBaseline.putAll(collectCurrentWires());
        onlineBaselineProps.putAll(globalProps);
        onlineBaselineClock = chessClock == null ? "" : chessClock.serializeState();
        onlineBaselineLos = losStateString();
        onlineBaselineTurns.clear();
        for (TurnTrackerModel tm : turnTrackers) {
            onlineBaselineTurns.put(tm.id == null ? "" : tm.id, tm.getState());
        }
        for (Map.Entry<String, ContainerInfo> en : restoreContainers.entrySet()) {
            if (en.getValue() != null) {
                onlineBaselineContainers.put(en.getKey(), encodeContainerState(en.getValue()));
            }
        }
    }

    private static String encodeOnlineAdd(String id, PieceWire w) {
        return "+/" + new Seq.Encoder('/').append(id).append(w.type).append(w.state).getValue();
    }

    private static String encodeOnlineChange(String id, String state) {
        return "D/" + new Seq.Encoder('/').append(id).append(state).getValue();
    }

    private static String encodeOnlineMove(String id, PieceWire now, PieceWire old, String playerId) {
        Seq.Encoder e = new Seq.Encoder('/');
        e.append(id).append(now.map).append((int) now.x).append((int) now.y).append("null")
            .append(old.map).append((int) old.x).append((int) old.y).append("null")
            .append(playerId == null ? "" : playerId);
        return "M/" + e.getValue();
    }

    private static String encodeOnlineGlobalProperty(String name, String value) {
        return new Seq.Encoder("GlobalProperty" + (char) 9, ';').append(name).append(value).append("").getValue();
    }

    public String buildLocalOnlineCommands(String playerId) {
        if (!onlineMode || module == null) return null;
        ensureOnlineIds();
        syncLocalStackContainers();
        Map<String, PieceWire> cur = collectCurrentWires();
        List<String> cmds = new ArrayList<String>();
        for (Map.Entry<String, PieceWire> en : cur.entrySet()) {
            String id = en.getKey();
            PieceWire now = en.getValue();
            if (now.type == null || now.type.isEmpty()) continue;
            PieceWire old = onlineBaseline.get(id);
            if (old == null) {
                cmds.add(encodeOnlineAdd(id, now));
            } else if (!old.type.equals(now.type)) {
                cmds.add("-/" + id);
                cmds.add(encodeOnlineAdd(id, now));
            } else {
                boolean moved = !old.map.equals(now.map) || old.x != now.x || old.y != now.y;
                if (moved) cmds.add(encodeOnlineMove(id, now, old, playerId));
                if (!old.sig.equals(now.sig)) cmds.add(encodeOnlineChange(id, now.state));
            }
        }
        for (String id : onlineBaseline.keySet()) {
            if (!cur.containsKey(id)) cmds.add("-/" + id);
        }
        Set<String> keys = new LinkedHashSet<String>();
        keys.addAll(onlineBaselineProps.keySet());
        keys.addAll(globalProps.keySet());
        for (String k : keys) {
            if (k == null || k.isEmpty()) continue;
            String ov = onlineBaselineProps.get(k);
            String nv = globalProps.get(k);
            if (ov == null) ov = "";
            if (nv == null) nv = "";
            if (!ov.equals(nv)) cmds.add(encodeOnlineGlobalProperty(k, nv));
        }
        for (Map.Entry<String, ContainerInfo> en : restoreContainers.entrySet()) {
            ContainerInfo c = en.getValue();
            if (c == null || en.getKey() == null || en.getKey().isEmpty()) {
                continue;
            }
            String sig = encodeContainerState(c);
            String oldSig = onlineBaselineContainers.get(en.getKey());
            if (c.deck) {
                if (oldSig == null || !oldSig.equals(sig)) {
                    cmds.add(encodeDeckChangeCommand(en.getKey(), c));
                }
            } else if (oldSig == null) {
                cmds.add(encodeOnlineAddContainer(en.getKey(), "stack", sig));
            } else if (!oldSig.equals(sig)) {
                cmds.add(encodeOnlineChange(en.getKey(), sig));
            }
        }
        for (TurnTrackerModel tm : turnTrackers) {
            String tid = tm.id == null ? "" : tm.id;
            String oldState = onlineBaselineTurns.get(tid);
            String curState = tm.getState();
            if (oldState == null || !oldState.equals(curState)) {
                cmds.add("TURN" + tid + (char) 9 + curState);
            }
        }
        if (chessClock != null) {
            String curClock = chessClock.serializeState();
            if (!curClock.equals(onlineBaselineClock)) {
                String who = localPlayerSide == null || localPlayerSide.isEmpty() ? localPlayerName : localPlayerSide;
                cmds.addAll(chessClock.encodeClockCommands(who));
            }
        }
        String curLos = losStateString();
        if (!curLos.equals(onlineBaselineLos)) {
            String lc = encodeLosCommandForState(curLos);
            if (lc.isEmpty() && onlineBaselineLos != null && !onlineBaselineLos.isEmpty()) {
                try {
                    String[] bf = onlineBaselineLos.split("\\|");
                    if (bf.length >= 2) lc = resetLosCommandForId(bf[1]);
                } catch (Throwable ignored) {
                }
            }
            if (!lc.isEmpty()) cmds.add(lc);
        }
        onlineBaseline.clear();
        onlineBaseline.putAll(cur);
        onlineBaselineProps.clear();
        onlineBaselineProps.putAll(globalProps);
        onlineBaselineClock = chessClock == null ? "" : chessClock.serializeState();
        onlineBaselineLos = curLos;
        onlineBaselineTurns.clear();
        for (TurnTrackerModel tm : turnTrackers) {
            onlineBaselineTurns.put(tm.id == null ? "" : tm.id, tm.getState());
        }
        onlineBaselineContainers.clear();
        for (Map.Entry<String, ContainerInfo> en : restoreContainers.entrySet()) {
            if (en.getValue() != null) {
                onlineBaselineContainers.put(en.getKey(), encodeContainerState(en.getValue()));
            }
        }
        if (cmds.isEmpty()) return null;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cmds.size(); i++) {
            if (i > 0) sb.append((char) 27);
            sb.append(cmds.get(i));
        }
        return sb.toString();
    }

    public String buildOnlineRestoreStream(String playerId, String playerName, String playerSide) {
        if (module == null) return "";
        ensureOnlineIds();
        syncLocalStackContainers();
        LinkedHashMap<String, List<GPiece>> byMap = new LinkedHashMap<String, List<GPiece>>();
        for (VmodModule.MapDef md : module.maps) {
            List<GPiece> list = mapPieces.get(md.name);
            if (list == null && map == md && pieces != null) list = pieces;
            if (list != null) byMap.put(md.name, list);
        }
        for (Map.Entry<String, List<GPiece>> en : mapPieces.entrySet()) {
            if (!byMap.containsKey(en.getKey()) && en.getValue() != null) byMap.put(en.getKey(), en.getValue());
        }
        if (byMap.isEmpty() && map != null && pieces != null) byMap.put(map.name, pieces);
        List<VsavWriter.RestoreContainer> rcs = new ArrayList<VsavWriter.RestoreContainer>();
        for (Map.Entry<String, ContainerInfo> en : restoreContainers.entrySet()) {
            ContainerInfo c = en.getValue();
            if (c == null || en.getKey() == null || en.getKey().isEmpty()) continue;
            VsavWriter.RestoreContainer rc = new VsavWriter.RestoreContainer();
            rc.id = en.getKey();
            rc.state = encodeContainerState(c);
            if (c.deck) {
                String tp = c.deckType;
                if (tp == null || !tp.startsWith("deck;")) {
                    VmodModule.DrawPileDef dp = deckConfigFor(c);
                    tp = dp == null ? "" : dp.deckType();
                }
                if (tp == null || !tp.startsWith("deck;")) continue;
                rc.type = tp;
            } else {
                rc.type = "stack";
            }
            rcs.add(rc);
        }
        LinkedHashMap<String, String> turns = new LinkedHashMap<>();
        for (TurnTrackerModel tm : turnTrackers) {
            turns.put(tm.id == null ? "" : tm.id, tm.getState());
        }
        List<String> clockCmds = new ArrayList<String>();
        if (chessClock != null) clockCmds.addAll(clockCommandsForState(chessClock.serializeState()));
        String losCmd = encodeLosCommandForState(losStateString());
        if (!losCmd.isEmpty() && !losStateString().isEmpty()) clockCmds.add(losCmd);
        if (clockCmds.isEmpty()) clockCmds = null;
        try {
            return VsavWriter.encodeRestoreStream(module, byMap, globalProps, playerId, playerName,
                playerSide, rcs, turns, clockCmds);
        } catch (Throwable t) {
            Log.w(TAG, "build online restore stream failed", t);
            return "";
        }
    }

    private void beginOnlineRestore() {
        if (module == null) return;
        onlineMode = true;
        restoringOnline = true;
        closeAllMapWindows();
        closeAllChartWindows();
        clearExpansion();
        mapPieces.clear();
        loadedMaps.clear();
        onlineBaselineContainers.clear();
        restoreContainers.clear();
        onlineContainerDeck.clear();
        restorePending.clear();
        onlineOffMap.clear();
        onlineRoster.clear();
        globalProps.clear();
        globalProps.putAll(module.globalProperties);
        onlineBaselineTurns.clear();
        if (chessClock != null) chessClock.resetStates();
        lastClockTick = 0L;
        for (TurnTrackerModel tm : turnTrackers) tm.reset();
        undoStack.clear();
        redoStack.clear();
        selected = null;
        selectedDeck = null;
        pieces = new ArrayList<GPiece>();
        if (listener != null) listener.onSelectionChanged(null);
        if (listener != null) listener.onTurnTrackerChanged();
        if (listener != null) listener.onChessClockChanged();
    }

    private void endOnlineRestore() {
        if (module == null) {
            restoringOnline = false;
            return;
        }
        // Resolve children whose BasicPiece has no map: place at their Stack/Deck container.
        for (PendingAdd pend : restorePending) {
            GPiece p = pend.piece;
            ContainerInfo parent = null;
            for (ContainerInfo c : restoreContainers.values()) {
                if (c != null && c.children.contains(pend.id)) {
                    parent = c;
                    break;
                }
            }
            if (parent != null && parent.map != null && !parent.map.isEmpty() && !"null".equals(parent.map)) {
                VmodModule.MapDef md = module.findMap(parent.map);
                if (md != null) {
                    p.x = parent.x;
                    p.y = parent.y;
                    onlineListForMap(md.name).add(p);
                    continue;
                }
            }
            onlineOffMap.put(pend.id, p);
        }
        restorePending.clear();
        VmodModule.MapDef cur = map != null ? map : module.getMainMap();
        if (cur != null) {
            map = cur;
            applyGeometry(cur);
            pieces = onlineListForMap(cur.name);
        } else {
            pieces = new ArrayList<GPiece>();
        }
        selected = null;
        selectedDeck = null;
        undoStack.clear();
        redoStack.clear();
        initialFitPending = true;
        if (getWidth() > 0) fitToScreen();
        restoringOnline = false;
        autoAttachPieces(allPiecesUnique());
        applyAllStackContainerOrders();
        resetOnlineBaseline();
        Log.d(TAG, "online restore done pieces=" + (pieces == null ? -1 : pieces.size())
            + " maps=" + mapPieces.size() + " offmap=" + onlineOffMap.size());
        invalidate();
        if (listener != null) listener.onSelectionChanged(null);
    }

    /** Apply an incoming VASSAL command stream (from another player or a SYNC reply). */
    public void applyOnlineStream(String stream) {
        lastOnlineStreamFailed = false;
        if (stream == null || stream.isEmpty() || module == null) return;
        boolean prev = applyingOnline;
        applyingOnline = true;
        boolean changed = false;
        try {
            List<String> leaves = VassalNetCodec.splitCommandStream(stream);
            for (String leaf : leaves) {
                if (leaf == null || leaf.isEmpty()) continue;
                if (applyOnlineLeaf(leaf)) changed = true;
            }
        } catch (Throwable t) {
            lastOnlineStreamFailed = true;
            Log.w(TAG, "apply online stream failed", t);
        } finally {
            applyingOnline = prev;
            pruneExpandedStack();
            if (changed) resetOnlineBaseline();
            invalidate();
        }
    }

    private boolean applyOnlineLeaf(String cmd) {
        if (cmd.equals("begin_save")) {
            beginOnlineRestore();
            return true;
        }
        if (cmd.equals("end_save")) {
            endOnlineRestore();
            return true;
        }
        if (cmd.startsWith("+/")) {
            applyRemoteAdd(cmd);
            return true;
        }
        if (cmd.startsWith("-/")) {
            applyRemoteRemove(cmd);
            return true;
        }
        if (cmd.startsWith("OCS-cmd\t")) {
            if (module != null) {
                module.ocs.applyOnlineCmdTokens(Seq.split(cmd.substring(8), '\t'));
                invalidate();
            }
            return true;
        }
        if (cmd.startsWith("OCS-") || cmd.startsWith("PLAYER\t")) {
            if (module != null) {
                module.ocs.applyRestoreStreamCommand(module, cmd);
                invalidate();
            }
            return true;
        }
        if (cmd.startsWith("TURN")) {
            int tab = cmd.indexOf('\t');            if (tab >= 4) {
                String tid = cmd.substring(4, tab);
                String tstate = cmd.substring(tab + 1);
                for (TurnTrackerModel tm : turnTrackers) {
                    if ((tm.id == null ? "" : tm.id).equals(tid)) {
                        tm.setState(tstate);
                        if (listener != null) listener.onTurnTrackerChanged();
                        return true;
                    }
                }
            }
            return false;
        }
        if (cmd.startsWith("CLOCK") && chessClock != null) {
            String reply = chessClock.applyClockCommandOnline(cmd, localPlayerSide);
            if (reply != null && !reply.isEmpty() && listener != null) {
                listener.onCustomOnlineCommand(reply);
            }
            if (listener != null) listener.onChessClockChanged();
            return true;
        }
        if (cmd.startsWith("LOS") && cmd.indexOf('\t') >= 0) {
            applyLosCommandString(cmd);
            return true;
        }
        if (cmd.startsWith("FLARE" + (char) 9)) {
            applyRemoteFlare(cmd);
            return false;
        }
        if (cmd.startsWith("LOCATION_HIGHLIGHTER:")) {
            String prefix = "LOCATION_HIGHLIGHTER:";
            String[] p = cmd.substring(prefix.length()).split(",");
            if (p.length >= 2) {
                try {
                    float hx = Float.parseFloat(p[0].trim());
                    float hy = Float.parseFloat(p[1].trim());
                    boolean broadcast = p.length > 2 && "true".equalsIgnoreCase(p[2].trim());
                    VmodModule.MapDef hmd = null;
                    if (module != null) {
                        for (VmodModule.MapDef m : module.maps) {
                            if (m != null && m.locationHighlighter != null) {
                                hmd = m;
                                break;
                            }
                        }
                    }
                    triggerLocationHighlight(hmd != null ? hmd : map, hx, hy, true, broadcast);
                } catch (Exception ignored) {
                }
            }
            return false;
        }
        if (cmd.startsWith("LOOKAT:")) {
            String[] p = cmd.substring(7).split(",");
            if (p.length >= 2) {
                try {
                    float hx = Float.parseFloat(p[0].trim());
                    float hy = Float.parseFloat(p[1].trim());
                    VmodModule.MapDef hmd = null;
                    if (module != null) {
                        for (VmodModule.MapDef m : module.maps) {
                            if (m != null && m.lookAt != null) {
                                hmd = m;
                                break;
                            }
                        }
                    }
                    triggerLookAt(hmd != null ? hmd : map, hx, hy, true);
                } catch (Exception ignored) {
                }
            }
            return false;
        }
        if (cmd.startsWith("SHOW_RESULTS" + (char) 9)) {
            Seq.Decoder sd = new Seq.Decoder(cmd, '\t');
            sd.nextToken(""); // SHOW_RESULTS
            String id = sd.nextToken("");
            List<Integer> rolls = new ArrayList<>();
            while (sd.hasMoreTokens()) {
                String tok = sd.nextToken("");
                try {
                    rolls.add(Integer.parseInt(tok.trim()));
                } catch (Exception ignored) {
                }
            }
            int[] arr = new int[rolls.size()];
            for (int i = 0; i < arr.length; i++) arr[i] = rolls.get(i);
            if (listener != null) listener.onSpecialDiceResults(id, arr);
            return false;
        }
        if (cmd.startsWith("D/")) {
            applyRemoteChange(cmd);
            return true;
        }
        if (cmd.startsWith("M/")) {
            applyRemoteMove(cmd);
            return true;
        }
        if (cmd.startsWith("GlobalProperty" + (char) 9)) {
            Seq.Decoder d = new Seq.Decoder(cmd, ';');
            String tag = d.nextToken("");
            String prop = d.nextToken("");
            String val = d.nextToken("");
            String container = d.nextToken("");
            if (("GlobalProperty" + (char) 9).equals(tag) && !prop.isEmpty()) {
                globalProps.put(prop, val);
                return true;
            }
            return false;
        }
        if (cmd.startsWith("MutableProperty" + (char) 9)) {
            Seq.Decoder d = new Seq.Decoder(cmd, (char) 9);
            d.nextToken();
            String key = d.nextToken("");
            String oldVal = d.nextToken("");
            String nv = d.nextToken("");
            String cid = d.nextToken("");
            if (!key.isEmpty()) {
                globalProps.put(key, nv);
                return true;
            }
            return false;
        }
        if (cmd.startsWith("UNMASK" + (char) 9)) {
            applyUnmaskCommand(cmd);
            return false;
        }
        if (cmd.startsWith("PLAYER" + (char) 9)) {
            String[] p = VassalNetCodec.decodePlayerCommand(cmd);
            if (p != null) {
                onlineRoster.put(p[0], new String[]{p[1], p[2]});
                if (listener != null) {
                    listener.onVassalRosterChanged();
                }
            }
            return false;
        }
        if (cmd.startsWith("PYREMOVE" + (char) 9)) {
            String[] p = VassalNetCodec.decodeRemovePlayerCommand(cmd);
            if (p != null && !p[0].isEmpty()) {
                onlineRoster.remove(p[0]);
                if (listener != null) {
                    listener.onVassalRosterChanged();
                }
            }
            return false;
        }
        if (cmd.startsWith("PRIV_CHAT")) {
            String[] pc = VassalNetCodec.decodePrivateChatCommand(cmd);
            if (pc != null) {
                Map<String, String> props = VassalNetCodec.decodeProps(pc[0]);
                String senderId = props.get("id");
                String senderName = props.get("name");
                String text = VassalNetCodec.htmlToText(pc[1]);
                if (listener != null) {
                    listener.onVassalPrivateChat(senderId == null ? "" : senderId,
                        senderName == null || senderName.isEmpty() ? "玩家" : senderName, text);
                }
            }
            return false;
        }
        if (cmd.startsWith("INVITE" + (char) 9)) {
            String[] inv = VassalNetCodec.decodeInviteCommand(cmd);
            if (inv != null && listener != null) {
                listener.onVassalInvite(inv[0], inv[1], inv[2]);
            }
            return false;
        }
        if (cmd.startsWith("CHAT")) {
            String raw = cmd.substring(4);
            String[] dm = VassalNetCodec.parseDiceMarker(raw);
            if (dm != null) {
                String text = VassalNetCodec.htmlToText(dm[0]);
                if (!text.isEmpty()) addLog(text);
                if (listener != null) {
                    listener.onVassalDiceRoll(dm[1], dm[2], dm[3]);
                }
                return false;
            }
            String text = VassalNetCodec.htmlToText(raw);
            if (!text.isEmpty()) addLog(text);
            return false;
        }
        if (cmd.startsWith("AUDIO" + (char) 9)) {
            String clip = cmd.substring(6);
            if (!clip.isEmpty() && listener != null) listener.playSound(clip);
            return false;
        }
        if (cmd.startsWith("SYNC")) {
            Map<String, String> p = VassalNetCodec.decodeProps(cmd.substring(4));
            String id = p.get("id");
            String name = p.get("name");
            if (id != null && !id.isEmpty() && listener != null) {
                listener.onVassalSyncRequest(id, name == null ? "" : name);
            }
            return false;
        }
        return false;
    }

    /** Apply a desktop UNMASK\tid1\tid2... command (ObscurableOptions.SetAllowed). */
    private void applyUnmaskCommand(String cmd) {
        if (module == null) return;
        String body = cmd.length() > 7 ? cmd.substring(7) : "";
        if (module.nonOwnerUnmaskableMode == null
            || "Use Preferences Setting".equals(module.nonOwnerUnmaskableMode)) {
            module.obscurableOverride = null;
        }
        module.obscurableAllowed.clear();
        if (!body.isEmpty()) {
            for (String id : body.split("\\t", -1)) {
                if (id != null && !id.isEmpty() && !module.obscurableAllowed.contains(id)) {
                    module.obscurableAllowed.add(id);
                }
            }
        }
        addLog("[遮挡] 已更新可揭示玩家列表（" + module.obscurableAllowed.size() + "）");
        invalidate();
    }

    /** Local preference: allow the listed player ids / sides to unmask our obscured pieces. */
    public void setObscurableUnmaskAllowed(java.util.List<String> ids) {
        if (module == null) return;
        if (module.nonOwnerUnmaskableMode == null
            || "Use Preferences Setting".equals(module.nonOwnerUnmaskableMode)) {
            module.obscurableOverride = null;
        }
        module.obscurableAllowed.clear();
        if (ids != null) {
            for (String id : ids) {
                if (id != null && !id.isEmpty() && !module.obscurableAllowed.contains(id)) {
                    module.obscurableAllowed.add(id);
                }
            }
        }
        invalidate();
    }

    public List<String> getObscurableUnmaskAllowed() {
        if (module == null) return new ArrayList<>();
        return new ArrayList<>(module.obscurableAllowed);
    }

    private ContainerInfo parseOnlineContainer(String kind, String state, String type) {
        if (state == null) return null;
        List<String> f = Seq.split(state, ';');
        if (f.size() < 3) return null;
        ContainerInfo c = new ContainerInfo();
        c.map = f.get(0) == null ? "" : f.get(0);
        c.x = parseIntOr(f.get(1), 0);
        c.y = parseIntOr(f.get(2), 0);
        c.deck = "deck".equals(kind);
        if (c.deck) {
            c.deckType = type == null ? "" : type;
            c.faceDown = f.size() > 3 && "true".equals(f.get(3));
            if (f.size() > 4 && f.get(4) != null) {
                for (String s : Seq.split(f.get(4), ',')) {
                    if (s != null && !s.trim().isEmpty()) c.children.add(s.trim());
                }
            }
        } else {
            for (int i = 3; i < f.size(); i++) {
                String s = f.get(i);
                if (s != null && !s.isEmpty() && !s.startsWith("@@")) c.children.add(s);
            }
        }
        return c;
    }

    private void applyRemoteAdd(String cmd) {
        Seq.Decoder d = new Seq.Decoder(cmd.substring(2), '/');
        if (!d.hasMoreTokens()) return;
        String id = d.nextToken();
        if (!d.hasMoreTokens()) return;
        String type = d.nextToken();
        String state = d.hasMoreTokens() ? d.nextToken() : "";
        if (id.isEmpty() || type.isEmpty()) return;
        String kind = PieceDecoder.kindOf(type);
        if ("stack".equals(kind) || "deck".equals(kind)) {
            ContainerInfo c = parseOnlineContainer(kind, state, type);
            if (c != null) {
                restoreContainers.put(id, c);
                onlineContainerDeck.put(id, c.deck);
                if (!c.deck) updateContainer(id, c);
            }
            return;
        }
        List<Trait> traits = PieceDecoder.decodeTypeState(module, type, state);
        if (traits.isEmpty()) return;
        GPiece existing = onlineFindPieceById(id);
        if (existing != null) removeFromAllMaps(existing);
        String defText = "+/" + new Seq.Encoder('/').append(id).append(type).append(state).getValue();
        GPiece p = new GPiece(module, defText, traits, 0, 0);
        p.vassalId = id;
        Trait basic = findBasicTrait(traits);
        String mapName = basic == null ? null : basic.mapName;
        p.entryName = p.getName();
        if (!restoringOnline) {
            Log.d(TAG, "online add id=" + id + " map=" + mapName + " traits=" + traits.size());
        }
        if (mapName != null && !mapName.isEmpty() && !"null".equals(mapName)) {
            VmodModule.MapDef md = module.findMap(mapName);
            if (md != null) {
                p.x = basic.basicX;
                p.y = basic.basicY;
                onlineListForMap(md.name).add(p);
                return;
            }
        }
        if (restoringOnline) {
            PendingAdd pend = new PendingAdd();
            pend.piece = p;
            pend.id = id;
            restorePending.add(pend);
        } else if (!placePieceInContainer(p, id)) {
            onlineOffMap.put(id, p);
        }
    }

    private ContainerInfo findContainerForChild(String pieceId) {
        for (ContainerInfo c : restoreContainers.values()) {
            if (c != null && c.children.contains(pieceId)) return c;
        }
        return null;
    }

    private boolean placePieceInContainer(GPiece p, String pieceId) {
        ContainerInfo c = findContainerForChild(pieceId);
        if (c == null || c.map == null || c.map.isEmpty() || "null".equals(c.map)) return false;
        VmodModule.MapDef md = module.findMap(c.map);
        if (md == null) return false;
        List<GPiece> target = onlineListForMap(md.name);
        if (!target.contains(p)) {
            removeFromAllMaps(p);
            target.add(p);
        }
        p.x = c.x;
        p.y = c.y;
        return true;
    }

    private void updateContainer(String containerId, ContainerInfo c) {
        if (c == null) return;
        restoreContainers.put(containerId, c);
        onlineContainerDeck.put(containerId, c.deck);
        if (c.map == null || c.map.isEmpty() || "null".equals(c.map)) return;
        VmodModule.MapDef md = module.findMap(c.map);
        if (md == null) return;
        List<GPiece> target = onlineListForMap(md.name);
        List<GPiece> ordered = new ArrayList<GPiece>();
        for (String childId : c.children) {
            GPiece p = onlineFindPieceById(childId);
            if (p == null) continue;
            if (!target.contains(p)) {
                removeFromAllMaps(p);
                target.add(p);
            }
            p.x = c.x;
            p.y = c.y;
            ordered.add(p);
        }
        if (ordered.size() > 1) {
            int first = target.size();
            for (GPiece p : ordered) {
                int idx = target.indexOf(p);
                if (idx >= 0 && idx < first) first = idx;
            }
            for (GPiece p : ordered) target.remove(p);
            if (first > target.size()) first = target.size();
            target.addAll(first, ordered);
        }
    }

    private static String encodeContainerState(ContainerInfo c) {
        if (c == null) return "";
        StringBuilder sb = new StringBuilder();
        sb.append(c.map == null ? "" : c.map).append(';')
            .append(Math.round(c.x)).append(';').append(Math.round(c.y)).append(';');
        if (c.deck) {
            sb.append(c.faceDown ? "true" : "false");
            if (!c.children.isEmpty()) {
                Seq.Encoder ch = new Seq.Encoder(',');
                for (String id : c.children) {
                    ch.append(id == null ? "" : id);
                }
                sb.append(';').append(ch.getValue());
            }
        } else {
            for (String id : c.children) {
                sb.append(id == null ? "" : id).append(';');
            }
            sb.append("@@-1");
        }
        return sb.toString();
    }

    private void reorderDeckPieces(ContainerInfo c) {
        if (c == null || c.map == null || c.map.isEmpty() || "null".equals(c.map)) return;
        VmodModule.MapDef md = module.findMap(c.map);
        if (md == null) return;
        List<GPiece> target = onlineListForMap(md.name);
        List<GPiece> ordered = new ArrayList<GPiece>();
        for (String childId : c.children) {
            GPiece p = onlineFindPieceById(childId);
            if (p != null) ordered.add(p);
        }
        if (ordered.size() < 2) return;
        int first = target.size();
        for (GPiece p : ordered) {
            int idx = target.indexOf(p);
            if (idx >= 0 && idx < first) first = idx;
        }
        for (GPiece p : ordered) target.remove(p);
        if (first > target.size()) first = target.size();
        target.addAll(first, ordered);
    }

    /**
     * Keep tracked deck/stack container child lists consistent with local piece
     * positions after moves; deck changes are later emitted as ChangePiece.
     */
    private void syncLocalDeckContainers() {
        if (module == null) return;
        for (Map.Entry<String, ContainerInfo> en : restoreContainers.entrySet()) {
            ContainerInfo c = en.getValue();
            if (c == null || !c.deck || c.map == null || c.map.isEmpty() || "null".equals(c.map)) {
                continue;
            }
            VmodModule.MapDef md = module.findMap(c.map);
            if (md == null) continue;
            VmodModule.DrawPileDef dp = deckConfigFor(c);
            List<GPiece> list = mapPieces.get(md.name);
            List<String> keep = new ArrayList<String>();
            for (String childId : c.children) {
                GPiece p = onlineFindPieceById(childId);
                if (p == null) {
                    keep.add(childId);
                    continue;
                }
                boolean onContainingMap = list != null && list.contains(p);
                if (onContainingMap && Math.abs(p.x - c.x) <= STACK_EPS
                    && Math.abs(p.y - c.y) <= STACK_EPS) {
                    keep.add(childId);
                }
            }
            if (list != null) {
                Set<String> present = new HashSet<String>(keep);
                for (GPiece p : list) {
                    if (p == null || p.vassalId == null || p.vassalId.isEmpty()) {
                        continue;
                    }
                    if (Math.abs(p.x - c.x) <= STACK_EPS && Math.abs(p.y - c.y) <= STACK_EPS
                        && !present.contains(p.vassalId)) {
                        if (!deckMayContain(dp, p)) continue;
                        keep.add(p.vassalId);
                        present.add(p.vassalId);
                    }
                }
            }
            if (keep.size() != c.children.size() || !keep.equals(c.children)) {
                c.children.clear();
                c.children.addAll(keep);
            }
        }
    }

    private static String encodeOnlineAddContainer(String id, String type, String state) {
        return "+/" + new Seq.Encoder('/').append(id).append(type).append(state).getValue();
    }

    /**
     * Keep generic map Stack containers in restoreContainers synchronized with
     * the local bottom-to-top piece list order. VASSAL encodes stack order in
     * the Stack player's state (map;x;y;pieceId...;@@layer); ChangePiece on the
     * stack id is how desktop VASSAL broadcasts Move Up/Down/Top/Bottom.
     */
    private void syncLocalStackContainers() {
        if (module == null) return;
        Set<String> deckChildren = new HashSet<String>();
        for (ContainerInfo c : restoreContainers.values()) {
            if (c != null && c.deck) deckChildren.addAll(c.children);
        }
        List<String> stackIds = new ArrayList<String>();
        List<ContainerInfo> stacks = new ArrayList<ContainerInfo>();
        for (Map.Entry<String, ContainerInfo> en : restoreContainers.entrySet()) {
            ContainerInfo c = en.getValue();
            if (c != null && !c.deck && en.getKey() != null && !en.getKey().isEmpty()) {
                stackIds.add(en.getKey());
                stacks.add(c);
            }
        }
        boolean[] containerUsed = new boolean[stacks.size()];
        for (Map.Entry<String, List<GPiece>> en : mapPieces.entrySet()) {
            String mapName = canonicalMapName(en.getKey());
            List<GPiece> list = en.getValue();
            if (list == null || list.isEmpty()) continue;
            boolean[] used = new boolean[list.size()];
            for (int i = 0; i < list.size(); i++) {
                if (used[i]) continue;
                GPiece seed = list.get(i);
                if (seed == null || seed.vassalId == null || seed.vassalId.isEmpty()
                    || deckChildren.contains(seed.vassalId)) {
                    used[i] = true;
                    continue;
                }
                if ("true".equals(seed.getProperty("NoStack"))) {
                    used[i] = true;
                    continue;
                }
                List<GPiece> group = new ArrayList<GPiece>();
                group.add(seed);
                used[i] = true;
                for (int j = i + 1; j < list.size(); j++) {
                    if (used[j]) continue;
                    GPiece q = list.get(j);
                    if (q == null || q.vassalId == null || q.vassalId.isEmpty()) continue;
                    if (!sameStackPos(seed, q) || deckChildren.contains(q.vassalId)
                        || "true".equals(q.getProperty("NoStack"))) continue;
                    group.add(q);
                    used[j] = true;
                }
                if (group.size() < 2) continue;
                Set<String> groupSet = new HashSet<String>();
                for (GPiece q : group) groupSet.add(q.vassalId);
                int best = -1, bestScore = -1;
                for (int k = 0; k < stacks.size(); k++) {
                    if (containerUsed[k]) continue;
                    ContainerInfo c = stacks.get(k);
                    String cmap = c.map == null ? "" : canonicalMapName(c.map);
                    if (!cmap.equals(mapName)) continue;
                    Set<String> cset = new HashSet<String>(c.children);
                    if (cset.equals(groupSet)) { best = k; bestScore = Integer.MAX_VALUE; break; }
                    int overlap = 0;
                    for (String id : c.children) if (groupSet.contains(id)) overlap++;
                    if (overlap > 0 && overlap > bestScore) { best = k; bestScore = overlap; }
                }
                ContainerInfo target;
                if (best >= 0) {
                    containerUsed[best] = true;
                    target = stacks.get(best);
                } else {
                    String cid = allocStackContainerId();
                    target = new ContainerInfo();
                    target.deck = false;
                    restoreContainers.put(cid, target);
                    onlineContainerDeck.put(cid, false);
                }
                target.map = mapName;
                target.x = Math.round(seed.x);
                target.y = Math.round(seed.y);
                target.children.clear();
                for (GPiece q : group) target.children.add(q.vassalId);
            }
        }
    }

    private String allocStackContainerId() {
        String cid;
        do {
            cid = String.valueOf(nextOnlineId++);
        } while (restoreContainers.containsKey(cid) || onlineFindPieceById(cid) != null || onlineOffMap.containsKey(cid));
        return cid;
    }

    private boolean looksLikeStackState(String state) {
        if (state == null) return false;
        List<String> f = Seq.split(state, ';');
        if (f.size() < 5) return false;
        boolean hasLayer = false;
        int knownIds = 0;
        for (int i = 3; i < f.size(); i++) {
            String s = f.get(i);
            if (s == null || s.isEmpty()) continue;
            if (s.startsWith("@@")) { hasLayer = true; continue; }
            if (onlineFindPieceById(s) != null) knownIds++;
        }
        return hasLayer && knownIds >= 2;
    }

    private void applyAllStackContainerOrders() {
        for (Map.Entry<String, ContainerInfo> en : restoreContainers.entrySet()) {
            ContainerInfo c = en.getValue();
            if (c == null || c.deck || en.getKey() == null || en.getKey().isEmpty()) continue;
            updateContainer(en.getKey(), c);
        }
    }

    public boolean isDeckPiece(GPiece p) {
        return findDeckContainerId(p) != null;
    }

    /**
     * Create deterministic deck containers for every DrawPile on a map, including
     * empty decks (e.g. EAK's initially empty Soviet Draw Pile) so drops, reshuffle
     * targets and deck counts all have a real container to target.
     */
    private void ensureDeckContainers(VmodModule.MapDef md) {
        if (md == null || module == null) return;
        for (VmodModule.DrawPileDef dp : module.drawPiles) {
            if (dp == null || dp.name == null || dp.name.isEmpty()) continue;
            if (dp.mapName != null && !dp.mapName.isEmpty() && !dp.mapName.equals(md.name)) continue;
            String id = "dp:" + md.name + ":" + Math.round(dp.x) + ":" + Math.round(dp.y) + ":" + dp.name;
            ContainerInfo c = restoreContainers.get(id);
            if (c == null) {
                if (findExistingDeckContainer(md, dp) != null) continue;
                float[] bo = boardOriginFor(md, dp.owningBoard);
                c = new ContainerInfo();
                c.map = md.name;
                c.x = dp.x + bo[0];
                c.y = dp.y + bo[1];
                c.deck = true;
                c.faceDown = !"Never".equalsIgnoreCase(dp.faceDown)
                    && !"MenuDefaultUp".equalsIgnoreCase(dp.faceDown);
                c.deckType = dp.deckType();
                restoreContainers.put(id, c);
                onlineContainerDeck.put(id, true);
            } else {
                if (c.deckType == null || c.deckType.isEmpty()) c.deckType = dp.deckType();
                if (c.map == null || c.map.isEmpty() || "null".equals(c.map)) c.map = md.name;
            }
        }
    }

    private ContainerInfo findExistingDeckContainer(VmodModule.MapDef md, VmodModule.DrawPileDef dp) {
        if (md == null || dp == null || dp.name == null) return null;
        for (Map.Entry<String, ContainerInfo> en : restoreContainers.entrySet()) {
            ContainerInfo c = en.getValue();
            if (c == null || !c.deck) continue;
            if (c.map == null || !canonicalMapName(c.map).equals(md.name)) continue;
            VmodModule.DrawPileDef existing = deckConfigFor(c);
            if (existing != null && dp.name.equals(existing.name)) return c;
            String type = dp.deckType();
            if (type != null && !type.isEmpty()
                && (type.equals(c.deckType) || type.equals(en.getKey()))) return c;
        }
        return null;
    }

    /** Load all maps for global key / send-to-counter actions on small/medium modules. */
    private void ensureAllMapsLoadedForActions() {
        if (module == null) return;
        int total = 0;
        for (VmodModule.MapDef md : module.maps) {
            if (md != null && md.setupPieces != null) total += md.setupPieces.size();
        }
        if (module.maps.size() > 160 || total > 8000) return;
        for (VmodModule.MapDef md : module.maps) {
            if (md == null || md.name == null) continue;
            if (!loadedMaps.contains(md.name)) {
                try {
                    piecesForMap(md);
                } catch (Throwable t) {
                    Log.w(TAG, "load map for global action failed: " + md.name, t);
                }
            } else {
                ensureDeckContainers(md);
            }
        }
    }

    private void ensurePieceId(GPiece p) {
        if (p == null) return;
        if (p.vassalId == null || p.vassalId.isEmpty()) {
            ensureOnlineIds();
        }
        if (p.vassalId == null || p.vassalId.isEmpty()) {
            String nid;
            do {
                nid = String.valueOf(nextOnlineId++);
            } while (onlineFindPieceById(nid) != null || restoreContainers.containsKey(nid));
            p.vassalId = nid;
        }
    }

    private boolean removeFromDeck(GPiece p) {
        if (p == null || p.vassalId == null || p.vassalId.isEmpty()) return false;
        boolean removed = false;
        for (ContainerInfo c : restoreContainers.values()) {
            if (c != null && c.deck && c.children.remove(p.vassalId)) {
                removed = true;
            }
        }
        return removed;
    }

    private boolean addPieceToDeck(GPiece p, ContainerInfo target) {
        if (p == null || target == null || !target.deck || module == null) return false;
        ensurePieceId(p);
        if (p.vassalId == null || p.vassalId.isEmpty()) return false;
        VmodModule.MapDef targetMap = target.map == null ? null : module.findMap(target.map);
        if (targetMap == null) return false;
        for (ContainerInfo c : restoreContainers.values()) {
            if (c != null && c.deck && c != target) c.children.remove(p.vassalId);
        }
        List<GPiece> targetList = onlineListForMap(targetMap.name);
        if (!targetList.contains(p)) {
            removeFromAllMaps(p);
            targetList.add(p);
        }
        target.children.remove(p.vassalId);
        target.children.add(p.vassalId);
        p.x = target.x;
        p.y = target.y;
        reorderDeckPieces(target);
        if (map == targetMap && pieces != targetList) pieces = targetList;
        return true;
    }

    private ContainerInfo findDeckAtForSelect(VmodModule.MapDef md, float wx, float wy) {
        if (md == null || module == null) return null;
        ContainerInfo best = null;
        float bestD = Float.MAX_VALUE;
        for (ContainerInfo c : restoreContainers.values()) {
            if (c == null || !c.deck || c.map == null) continue;
            if (!canonicalMapName(c.map).equals(md.name)) continue;
            VmodModule.DrawPileDef dp = deckConfigFor(c);
            RectF r = deckVisualRect(c, dp);
            float margin = Math.max(10f, Math.min(r.width(), r.height()) * 0.08f);
            r.inset(-margin, -margin);
            if (!r.contains(wx, wy)) continue;
            float d = Math.abs(wx - c.x) + Math.abs(wy - c.y);
            if (d < bestD) {
                bestD = d;
                best = c;
            }
        }
        return best;
    }

    private ContainerInfo findDeckAt(VmodModule.MapDef md, float wx, float wy, GPiece moving) {
        if (md == null || module == null) return null;
        ContainerInfo best = null;
        float bestD = Float.MAX_VALUE;
        for (ContainerInfo c : restoreContainers.values()) {
            if (c == null || !c.deck || c.map == null) continue;
            if (!canonicalMapName(c.map).equals(md.name)) continue;
            VmodModule.DrawPileDef dp = deckConfigFor(c);
            if (!deckAccessible(c, dp)) continue;
            if (moving != null && !deckMayContain(dp, moving)) continue;
            RectF r = deckVisualRect(c, dp);
            float margin = Math.max(10f, Math.min(r.width(), r.height()) * 0.08f);
            r.inset(-margin, -margin);
            if (!r.contains(wx, wy)) continue;
            float d = Math.abs(wx - c.x) + Math.abs(wy - c.y);
            if (d < bestD) {
                bestD = d;
                best = c;
            }
        }
        return best;
    }

    /** Merge a moved piece into the deck under it, or detach it from its previous deck. */
    private void settleDeckAfterMove(GPiece p, VmodModule.MapDef md) {
        if (p == null || md == null) return;
        ContainerInfo target = findDeckAt(md, p.x, p.y, p);
        if (target != null) {
            addPieceToDeck(p, target);
        } else {
            removeFromDeck(p);
        }
    }

    public boolean sendDeckToTarget(GPiece p) {
        ContainerInfo c = deckContainer(p);
        if (c == null || module == null || !c.deck) return false;
        VmodModule.DrawPileDef dp = deckConfigFor(c);
        if (dp == null || !dp.reshufflable
            || dp.reshuffleTarget == null || dp.reshuffleTarget.trim().isEmpty()) {
            return false;
        }
        if (!deckAccessible(c, dp)) {
            addLog("[牌堆] 无权访问该牌堆");
            return false;
        }
        if (c.children.isEmpty()) {
            addLog("[牌堆] 牌堆是空的");
            return false;
        }
        String targetName = formatValue(stripOuterBraces(dp.reshuffleTarget), p).trim();
        ContainerInfo target = findDeckContainerByName(targetName);
        if (target == null) {
            ensureAllMapsLoadedForActions();
            target = findDeckContainerByName(targetName);
        }
        if (target == null || target == c) {
            addLog("[牌堆] 找不到目标牌堆「" + targetName + "」");
            return false;
        }
        VmodModule.DrawPileDef targetDp = deckConfigFor(target);
        if (!deckAccessible(target, targetDp)) {
            addLog("[牌堆] 无权访问目标牌堆「" + targetName + "」");
            return false;
        }
        VmodModule.MapDef tmd = target.map == null ? null : module.findMap(target.map);
        if (tmd == null) return false;
        String before = snapshotState();
        List<String> order = new ArrayList<>(c.children);
        List<String> moved = new ArrayList<>();
        for (String id : order) {
            GPiece card = onlineFindPieceById(id);
            if (card == null) continue;
            if (!deckMayContain(targetDp, card)) continue;
            if (!addPieceToDeck(card, target)) continue;
            moved.add(id);
        }
        c.children.clear();
        for (String id : order) {
            if (!moved.contains(id)) c.children.add(id);
        }
        reorderDeckPieces(c);
        reorderDeckPieces(target);
        invalidate();
        commitUndo(before);
        if (listener != null) listener.onSelectionChanged(selected);
        if (moved.isEmpty()) {
            addLog("[牌堆] 没有可送入「" + targetName + "」的牌");
            return false;
        }
        addLog("[牌堆] 已将「" + (dp.name == null ? "" : dp.displayName()) + "」的 " + moved.size()
            + " 张牌送入「" + (targetDp == null ? targetName : targetDp.displayName()) + "」");
        return true;
    }

    private String findDeckContainerId(GPiece p) {
        if (p == null || p.vassalId == null || p.vassalId.isEmpty()) {
            return null;
        }
        for (Map.Entry<String, ContainerInfo> en : restoreContainers.entrySet()) {
            ContainerInfo c = en.getValue();
            if (c != null && c.deck && c.children.contains(p.vassalId)) {
                GPiece q = onlineFindPieceById(p.vassalId);
                if (q != null) {
                    VmodModule.MapDef md = c.map == null ? null : module.findMap(c.map);
                    if (md != null) {
                        return en.getKey();
                    }
                }
            }
        }
        return null;
    }

    private ContainerInfo deckContainer(GPiece p) {
        if (p == null) {
            return hasSelectedDeck() ? selectedDeck : null;
        }
        String id = findDeckContainerId(p);
        return id == null ? null : restoreContainers.get(id);
    }

    private VmodModule.DrawPileDef findDrawPileConfig(String mapName, float x, float y, String deckType) {
        if (module == null) return null;
        String wanted = null;
        if (deckType != null && deckType.startsWith("deck;")) {
            Seq.Decoder d = new Seq.Decoder(deckType.substring(5), ';');
            for (int i = 0; i <= 12 && d.hasMoreTokens(); i++) {
                String tok = d.nextToken("");
                if (i == 12) wanted = tok;
            }
        }
        VmodModule.DrawPileDef byName = null;
        VmodModule.DrawPileDef byPos = null;
        for (VmodModule.DrawPileDef dp : module.drawPiles) {
            boolean sameMap = mapName == null || mapName.isEmpty() || dp.mapName == null
                || dp.mapName.isEmpty() || mapName.equals(dp.mapName);
            if (!sameMap) continue;
            if (wanted != null && wanted.equals(dp.name)) {
                byName = dp;
                if (Math.abs(dp.x - x) <= 3f && Math.abs(dp.y - y) <= 3f) return dp;
            }
            if (byPos == null && Math.abs(dp.x - x) <= 3f && Math.abs(dp.y - y) <= 3f) {
                byPos = dp;
            }
        }
        if (byName != null) return byName;
        return byPos;
    }

    private VmodModule.DrawPileDef deckConfigFor(ContainerInfo c) {
        if (c == null || !c.deck) return null;
        VmodModule.DrawPileDef dp = findDrawPileConfig(c.map, c.x, c.y, c.deckType);
        if (dp == null && c.deckType != null && !c.deckType.isEmpty()) {
            dp = VmodModule.DrawPileDef.fromDeckType(c.deckType);
        }
        return dp;
    }

    public VmodModule.DrawPileDef getDeckConfig(GPiece p) {
        return deckConfigFor(deckContainer(p));
    }

    private boolean deckAccessible(ContainerInfo c, VmodModule.DrawPileDef dp) {
        if (c == null) return false;
        if (dp == null || !dp.restrictAccess) return true;
        String side = localPlayerSide == null ? "" : localPlayerSide;
        if (dp.owners == null) return false;
        for (String o : dp.owners) {
            if (o != null && o.equals(side) && !side.isEmpty()) return true;
        }
        return false;
    }

    public boolean isDeckAccessible(GPiece p) {
        ContainerInfo c = deckContainer(p);
        return c != null && deckAccessible(c, deckConfigFor(c));
    }

    public List<GPiece> deckCardsTopFirst(GPiece p) {
        List<GPiece> out = new ArrayList<GPiece>();
        ContainerInfo c = deckContainer(p);
        if (c == null) return out;
        for (int i = c.children.size() - 1; i >= 0; i--) {
            GPiece q = onlineFindPieceById(c.children.get(i));
            if (q != null) out.add(q);
        }
        return out;
    }

    public String deckCardLabel(GPiece p, GPiece card) {
        if (card == null) return "";
        VmodModule.DrawPileDef dp = getDeckConfig(p);
        String fmt = dp == null ? "$BasicName$" : dp.selectDisplayProperty;
        String s = formatText(fmt, card);
        if (s == null || s.trim().isEmpty()) s = card.getName();
        return s;
    }

    public boolean isDeckFaceDown(GPiece p) {
        ContainerInfo c = deckContainer(p);
        return c != null && c.faceDown;
    }

    public int deckCardCount(GPiece p) {
        ContainerInfo c = deckContainer(p);
        return c == null ? 0 : c.children.size();
    }

    private String encodeDeckChangeCommand(String id, ContainerInfo c) {
        String state = encodeContainerState(c);
        return "D/" + new Seq.Encoder('/').append(id).append(state).getValue();
    }

    public boolean shuffleDeck(GPiece p) {
        ContainerInfo c = deckContainer(p);
        if (c == null || c.children.size() < 2) {
            return false;
        }
        VmodModule.DrawPileDef dp = deckConfigFor(c);
        if (!deckAccessible(c, dp)) {
            addLog("[牌堆] 无权访问该牌堆");
            return false;
        }
        String before = snapshotState();
        java.util.Collections.shuffle(c.children, new java.util.Random());
        reorderDeckPieces(c);
        invalidate();
        commitUndo(before);
        if (listener != null) listener.onSelectionChanged(selected);
        String nm = dp == null ? "" : dp.displayName();
        addLog("[牌堆]" + (nm.isEmpty() ? "" : " " + nm) + " 已洗牌（" + c.children.size() + " 张）");
        return true;
    }

    public boolean reverseDeck(GPiece p) {
        ContainerInfo c = deckContainer(p);
        if (c == null || c.children.size() < 2) return false;
        VmodModule.DrawPileDef dp = deckConfigFor(c);
        if (!deckAccessible(c, dp)) {
            addLog("[牌堆] 无权访问该牌堆");
            return false;
        }
        if (dp != null && !dp.reversible) {
            addLog("[牌堆] 该牌堆未启用倒序");
            return false;
        }
        String before = snapshotState();
        java.util.Collections.reverse(c.children);
        reorderDeckPieces(c);
        invalidate();
        commitUndo(before);
        if (listener != null) listener.onSelectionChanged(selected);
        addLog("[牌堆] 已倒序（" + c.children.size() + " 张）");
        return true;
    }

    public boolean toggleDeckFaceDown(GPiece p) {
        ContainerInfo c = deckContainer(p);
        if (c == null) {
            return false;
        }
        VmodModule.DrawPileDef dp = deckConfigFor(c);
        if (!deckAccessible(c, dp)) {
            addLog("[牌堆] 无权访问该牌堆");
            return false;
        }
        String before = snapshotState();
        c.faceDown = !c.faceDown;
        invalidate();
        commitUndo(before);
        if (listener != null) listener.onSelectionChanged(selected);
        String msg = c.faceDown
            ? (dp == null ? "背面朝上" : dp.faceDownMessage)
            : (dp == null ? "正面朝上" : dp.faceUpMessage);
        addLog("[牌堆] " + msg);
        return true;
    }

    public boolean drawDeckTop(GPiece p) {
        return drawDeckCards(p, 1, null);
    }

    public boolean drawDeckSelected(GPiece p, List<String> ids) {
        return drawDeckCards(p, ids == null ? 0 : ids.size(), ids);
    }

    public boolean drawDeckCards(GPiece p, int count, List<String> specificIds) {
        ContainerInfo c = deckContainer(p);
        if (c == null || c.children.isEmpty()) {
            return false;
        }
        VmodModule.DrawPileDef dp = deckConfigFor(c);
        if (!deckAccessible(c, dp)) {
            addLog("[牌堆] 无权访问该牌堆");
            return false;
        }
        VmodModule.MapDef md = module.findMap(c.map);
        if (md == null) {
            return false;
        }
        List<String> chosen = new ArrayList<String>();
        if (specificIds != null && !specificIds.isEmpty()) {
            for (String id : specificIds) {
                if (id != null && c.children.contains(id) && !chosen.contains(id)) chosen.add(id);
            }
        } else {
            int want = Math.min(Math.max(1, count), c.children.size());
            List<String> pool = new ArrayList<String>(c.children);
            boolean randomDraw = dp != null
                && ("Always".equalsIgnoreCase(dp.shuffleOption) || "Via right-click Menu".equalsIgnoreCase(dp.shuffleOption));
            if (randomDraw) {
                java.util.Collections.shuffle(pool, rng);
                for (int i = 0; i < want && !pool.isEmpty(); i++) {
                    chosen.add(pool.remove(pool.size() - 1));
                }
            } else {
                for (int i = 0; i < want && !pool.isEmpty(); i++) {
                    chosen.add(pool.remove(pool.size() - 1));
                }
            }
        }
        if (chosen.isEmpty()) return false;
        String before = snapshotState();
        List<GPiece> target = onlineListForMap(md.name);
        float drawW = mapW > 0f ? mapW : 1200f;
        float drawH = mapH > 0f ? mapH : 800f;
        GPiece lastDrawn = null;
        StringBuilder names = new StringBuilder();
        int idx = 0;
        for (String childId : chosen) {
            c.children.remove(childId);
            GPiece child = onlineFindPieceById(childId);
            if (child == null) continue;
            float nx = c.x + 85f + idx * 26f;
            float ny = c.y + idx * 22f;
            if (nx > drawW - 30f) nx = c.x - 85f - idx * 26f;
            if (nx < 24f) nx = 24f;
            if (nx > drawW - 24f) nx = Math.max(24f, drawW - 24f);
            if (ny < 24f) ny = 24f;
            if (ny > drawH - 24f) ny = Math.max(24f, drawH - 24f);
            child.x = nx;
            child.y = ny;
            if (c.faceDown && (dp == null || !dp.drawFaceUp)) {
                for (Trait ot : child.findTraits("obs")) {
                    if (ot.obsObscuredBy == null || ot.obsObscuredBy.isEmpty() || "null".equals(ot.obsObscuredBy)) {
                        ot.obsObscuredBy = module.getEffectiveAccessId(ot.obsAccess);
                    }
                    ot.obsOptions = "";
                    ot.obsPeeking = false;
                }
            } else {
                for (Trait ot : child.findTraits("obs")) {
                    ot.obsObscuredBy = "";
                    ot.obsOptions = "";
                    ot.obsPeeking = false;
                }
            }
            if (!target.contains(child)) {
                removeFromAllMaps(child);
                target.add(child);
            }
            target.remove(child);
            target.add(child);
            if (names.length() > 0) names.append("、");
            names.append(child.getDisplayName());
            lastDrawn = child;
            idx++;
        }
        reorderDeckPieces(c);
        invalidate();
        commitUndo(before);
        if (lastDrawn != null) {
            selectedDeck = null;
            selected = lastDrawn;
            if (listener != null) listener.onSelectionChanged(lastDrawn);
            String nm = dp == null || dp.name == null ? "" : dp.displayName();
            addLog("[牌堆]" + (nm.isEmpty() ? "" : " " + nm) + " 抽出(" + idx + ")："
                + (idx == 1 ? lastDrawn.getDisplayName() : names.toString()));
        } else {
            if (listener != null) listener.onSelectionChanged(selected);
            addLog("[牌堆] 抽牌");
        }
        return lastDrawn != null;
    }

    public List<VmodModule.DeckCommandDef> getDeckCommands(GPiece p) {
        VmodModule.DrawPileDef dp = getDeckConfig(p);
        if (dp == null) return new ArrayList<>();
        return dp.deckCommands;
    }

    private ContainerInfo findDeckContainerByName(String name) {
        if (name == null || name.isEmpty()) return null;
        for (ContainerInfo c : restoreContainers.values()) {
            if (c == null || !c.deck) continue;
            VmodModule.DrawPileDef dp = deckConfigFor(c);
            if (dp != null && name.equals(dp.name)) return c;
        }
        return null;
    }

    private boolean evalDeckCondition(String expr, GPiece card, GPiece source) {
        if (expr == null) return false;
        String s = expr.trim();
        if (s.startsWith("{") && s.endsWith("}")) s = s.substring(1, s.length() - 1).trim();
        if (s.isEmpty()) return false;
        String formatted = formatText(s, card);
        if ("true".equalsIgnoreCase(formatted.trim())) return true;
        if ("false".equalsIgnoreCase(formatted.trim())) return false;
        return matchesFilter(card, formatted);
    }

    public boolean executeDeckCommand(GPiece p, VmodModule.DeckCommandDef dc) {
        ContainerInfo c = deckContainer(p);
        if (c == null || dc == null || module == null) return false;
        VmodModule.DrawPileDef dp = deckConfigFor(c);
        if (!deckAccessible(c, dp)) {
            addLog("[牌堆] 无权访问该牌堆");
            return false;
        }
        if ("globalkey".equals(dc.type)) {
            String keyId = PieceDecoder.parseKeyId(dc.hotkey);
            if (keyId.isEmpty()) return false;
            int limit = parseIntOr(formatValue(dc.deckCount == null ? "-1" : dc.deckCount, p), -1);
            List<String> order = new ArrayList<>(c.children);
            java.util.Collections.reverse(order);
            String before = snapshotState();
            int applied = 0;
            for (String id : order) {
                if (limit >= 0 && applied >= limit) break;
                GPiece card = onlineFindPieceById(id);
                if (card == null || !c.children.contains(id)) continue;
                if (dc.filter != null && !dc.filter.trim().isEmpty()
                    && !matchesFilter(card, formatText(dc.filter, p))) continue;
                dispatchKey(card, keyId, 0);
                applied++;
            }
            invalidate();
            commitUndo(before);
            if (listener != null) listener.onSelectionChanged(selected);
            addLog("[牌堆] " + (dc.name == null ? "牌堆命令" : dc.displayName()) + " 作用于 " + applied + " 张牌");
            return applied > 0;
        }
        if ("send".equals(dc.type)) {
            String targetName = dc.variableDeck
                ? formatValue(stripOuterBraces(dc.deckExpression), p) : formatValue(dc.targetDeck, p);
            targetName = targetName == null ? "" : targetName.trim();
            ContainerInfo target = findDeckContainerByName(targetName);
            if (target == null) {
                ensureAllMapsLoadedForActions();
                target = findDeckContainerByName(targetName);
            }
            if (target == null || target == c) {
                addLog("[牌堆] 找不到目标牌堆「" + targetName + "」");
                return false;
            }
            VmodModule.DrawPileDef targetDp = deckConfigFor(target);
            if (!deckAccessible(target, targetDp)) {
                addLog("[牌堆] 无权访问目标牌堆「" + targetName + "」");
                return false;
            }
            VmodModule.MapDef targetMap = module.findMap(target.map);
            if (targetMap == null) return false;
            List<String> order = new ArrayList<>(c.children);
            if (dp != null && "Always".equalsIgnoreCase(dp.shuffleOption)) {
                java.util.Collections.shuffle(order, rng);
            } else {
                java.util.Collections.reverse(order);
            }
            int limit = -1;
            if (dc.limitTotal) {
                limit = parseIntOr(formatValue(stripOuterBraces(dc.limitExpression), p), -1);
            }
            List<String> selected = new ArrayList<>();
            for (String id : order) {
                GPiece card = onlineFindPieceById(id);
                if (card == null) continue;
                if (dc.sendMatching && !evalDeckCondition(dc.matchExpression, card, p)) continue;
                boolean isStop = dc.stop && evalDeckCondition(dc.stopExpression, card, p);
                if (isStop) {
                    if (dc.stopInclude) selected.add(id);
                    break;
                }
                if (!deckMayContain(targetDp, card)) continue;
                selected.add(id);
                if (limit > 0 && selected.size() >= limit) break;
            }
            if (selected.isEmpty()) {
                addLog("[牌堆] " + (dc.displayName().isEmpty() ? "发送牌" : dc.displayName()) + "：没有符合条件的牌");
                return false;
            }
            String before = snapshotState();
            List<GPiece> targetList = onlineListForMap(targetMap.name);
            List<GPiece> movedCards = new ArrayList<>();
            for (String id : selected) {
                c.children.remove(id);
                GPiece card = onlineFindPieceById(id);
                if (card == null) continue;
                removeFromAllMaps(card);
                targetList.add(card);
                card.x = target.x;
                card.y = target.y;
                target.children.add(id);
                movedCards.add(card);
            }
            reorderDeckPieces(c);
            reorderDeckPieces(target);
            if (dc.applyOnMove) applyMapMoveKey(targetMap, movedCards);
            invalidate();
            commitUndo(before);
            if (listener != null) listener.onSelectionChanged(this.selected);
            addLog("[牌堆] 已从「" + (dp == null ? "" : dp.displayName()) + "」发送 " + selected.size()
                + " 张牌到「" + (targetDp == null ? targetName : targetDp.displayName()) + "」");
            return true;
        }
        if ("sort".equals(dc.type)) {
            List<String> tokens = Seq.split(dc.sortParameters == null ? "" : dc.sortParameters, ',');
            final List<String[]> params = new ArrayList<>();
            for (String tok : tokens) {
                if (tok == null || tok.trim().isEmpty()) continue;
                List<String> f = Seq.split(tok, '|');
                if (f.isEmpty()) continue;
                String prop = f.get(0) == null ? "" : f.get(0).trim();
                if (prop.isEmpty()) continue;
                boolean desc = f.size() > 1 && "true".equalsIgnoreCase(f.get(1));
                boolean numeric = f.size() > 2 && "true".equalsIgnoreCase(f.get(2));
                params.add(new String[]{prop, desc ? "1" : "0", numeric ? "1" : "0"});
            }
            if (params.isEmpty()) return false;
            List<String> order = new ArrayList<>(c.children);
            final Map<String, GPiece> byId = new HashMap<>();
            for (String id : order) {
                GPiece card = onlineFindPieceById(id);
                if (card != null) byId.put(id, card);
            }
            order.sort((a, b) -> {
                GPiece pa = byId.get(a), pb = byId.get(b);
                if (pa == null || pb == null) return 0;
                for (String[] prm : params) {
                    String va = pa.getProperty(prm[0]);
                    String vb = pb.getProperty(prm[0]);
                    if (va == null) va = "";
                    if (vb == null) vb = "";
                    int cmp;
                    if ("1".equals(prm[2])) {
                        cmp = Double.compare(parseDoubleOr(va, 0), parseDoubleOr(vb, 0));
                    } else {
                        cmp = va.compareToIgnoreCase(vb);
                    }
                    if ("1".equals(prm[1])) cmp = -cmp;
                    if (cmp != 0) return cmp;
                }
                return 0;
            });
            String before = snapshotState();
            c.children.clear();
            c.children.addAll(order);
            reorderDeckPieces(c);
            invalidate();
            commitUndo(before);
            if (listener != null) listener.onSelectionChanged(selected);
            addLog("[牌堆] 已排序（" + (dc.menuText == null || dc.menuText.isEmpty() ? dc.name : dc.menuText) + "）");
            return true;
        }
        return false;
    }

    private static String stripOuterBraces(String s) {
        if (s == null) return "";
        String t = s.trim();
        if (t.startsWith("{") && t.endsWith("}")) t = t.substring(1, t.length() - 1).trim();
        return t;
    }

    /** Encode this deck as a VASSAL-compatible saved deck command stream ("DECK\\t" + AddPiece leaves). */
    public String encodeDeckForSave(GPiece p) {
        ContainerInfo c = deckContainer(p);
        if (c == null || module == null) return "";
        ensureOnlineIds();
        List<String> leaves = new ArrayList<String>();
        for (String childId : c.children) {
            GPiece card = onlineFindPieceById(childId);
            if (card == null) continue;
            String cid = card.vassalId;
            if (cid == null || cid.isEmpty()) {
                cid = String.valueOf(nextOnlineId++);
                card.vassalId = cid;
            }
            String type = VsavWriter.encodeType(card);
            String state = VsavWriter.encodeState(card, "null", cid);
            leaves.add("+/" + new Seq.Encoder('/').append(cid).append(type).append(state).getValue());
        }
        StringBuilder sb = new StringBuilder("DECK\t");
        for (String leaf : leaves) {
            sb.append((char) 27).append(leaf);
        }
        return sb.toString();
    }

    /** Load a VASSAL saved deck stream into the given deck, replacing its contents. */
    public boolean loadDeckFromText(GPiece p, String text) {
        ContainerInfo c = deckContainer(p);
        if (c == null || module == null || text == null) return false;
        VmodModule.MapDef md = module.findMap(c.map);
        if (md == null) return false;
        List<String> leaves;
        try {
            leaves = VassalNetCodec.splitCommandStream(text);
        } catch (Throwable t) {
            return false;
        }
        if (leaves == null || leaves.isEmpty()) return false;
        String first = leaves.get(0);
        if (first == null || !first.startsWith("DECK\t")) {
            addLog("[牌堆] 不是有效的 VASSAL 牌堆存档");
            return false;
        }
        List<GPiece> loaded = new ArrayList<GPiece>();
        List<String> loadedIds = new ArrayList<String>();
        long now = System.currentTimeMillis() * 1000L;
        if (nextOnlineId < now) nextOnlineId = now;
        for (int i = 1; i < leaves.size(); i++) {
            String leaf = leaves.get(i);
            if (leaf == null || !leaf.startsWith("+/")) continue;
            try {
                PieceDecoder.AddPiece ap = PieceDecoder.parseAdd(leaf);
                if (ap == null) continue;
                List<Trait> traits = PieceDecoder.decodeTypeState(module, ap.type, ap.state);
                if (traits.isEmpty()) continue;
                String nid;
                do {
                    nid = String.valueOf(nextOnlineId++);
                } while (onlineFindPieceById(nid) != null);
                GPiece np = new GPiece(module, leaf, traits, c.x, c.y);
                np.vassalId = nid;
                np.entryName = np.getName();
                loaded.add(np);
                loadedIds.add(nid);
            } catch (Throwable t) {
                Log.w(TAG, "load deck piece failed", t);
            }
        }
        String before = snapshotState();
        List<GPiece> target = onlineListForMap(md.name);
        // Remove previous deck cards from the map, matching desktop LoadDeckCommand semantics
        // (the old deck contents are replaced by the loaded cards).
        Set<String> oldIds = new HashSet<String>(c.children);
        for (GPiece q : new ArrayList<GPiece>(target)) {
            if (q != null && q.vassalId != null && oldIds.contains(q.vassalId)) {
                target.remove(q);
                for (Trait t : q.traits) {
                    if ("attach".equals(t.kind) || "mat".equals(t.kind)) {
                        // References from remaining pieces to removed cards are pruned below.
                    }
                }
            }
        }
        for (String oid : oldIds) {
            pruneTraitRefs(oid);
        }
        c.children.clear();
        for (int i = 0; i < loaded.size(); i++) {
            GPiece np = loaded.get(i);
            target.add(np);
            c.children.add(loadedIds.get(i));
        }
        reorderDeckPieces(c);
        invalidate();
        boolean changed = commitAndCheck(before);
        if (listener != null) {
            listener.onSelectionChanged(null);
        }
        addLog("[牌堆] 已加载牌堆存档（" + loaded.size() + " 张）");
        return true;
    }

    private boolean commitAndCheck(String before) {
        commitUndo(before);
        return true;
    }

    private void applyRemoteChange(String cmd) {
        Seq.Decoder d = new Seq.Decoder(cmd.substring(2), '/');
        if (!d.hasMoreTokens()) return;
        String id = d.nextToken();
        String newState = d.hasMoreTokens() ? d.nextToken() : "";
        GPiece p = onlineFindPieceById(id);
        Log.d(TAG, "online apply change id=" + id + " found=" + (p != null) + " stateLen=" + newState.length());
        if (p == null) {
            ContainerInfo oldC = restoreContainers.get(id);
            Boolean deck = onlineContainerDeck.get(id);
            if (deck != null) {
                ContainerInfo c = parseOnlineContainer(deck ? "deck" : "stack", newState,
                    oldC == null ? "" : oldC.deckType);
                if (c != null) {
                    updateContainer(id, c);
                    Log.d(TAG, "online container updated id=" + id + " deck=" + deck + " children=" + c.children.size());
                }
            } else if (looksLikeStackState(newState)) {
                // Stack ChangePiece whose container id was not previously seen on
                // this client (e.g. Android-created stack or remote reorder).
                ContainerInfo c = parseOnlineContainer("stack", newState, "");
                if (c != null) {
                    restoreContainers.put(id, c);
                    onlineContainerDeck.put(id, false);
                    updateContainer(id, c);
                }
            }
            return;
        }
        PieceDecoder.applyStateTokens(p.traits, newState);
        Trait basic = findBasicTrait(p.traits);
        if (basic != null && basic.mapName != null && !basic.mapName.isEmpty() && !"null".equals(basic.mapName)) {
            VmodModule.MapDef md = module.findMap(basic.mapName);
            if (md != null) {
                String curMap = null;
                for (Map.Entry<String, List<GPiece>> en : mapPieces.entrySet()) {
                    if (en.getValue() != null && en.getValue().contains(p)) {
                        curMap = canonicalMapName(en.getKey());
                        break;
                    }
                }
                if (curMap == null || !curMap.equals(md.name)) {
                    removeFromAllMaps(p);
                    p.x = basic.basicX;
                    p.y = basic.basicY;
                    onlineListForMap(md.name).add(p);
                } else {
                    p.x = basic.basicX;
                    p.y = basic.basicY;
                }
            }
        }
        p.entryName = p.getName();
        if (selected == p && listener != null) listener.onSelectionChanged(p);
    }

    private void applyRemoteMove(String cmd) {
        Seq.Decoder d = new Seq.Decoder(cmd.substring(2), '/');
        if (!d.hasMoreTokens()) return;
        String id = d.nextToken();
        if (!d.hasMoreTokens()) return;
        String newMap = d.nextToken();
        int newX = d.hasMoreTokens() ? d.nextInt(0) : 0;
        int newY = d.hasMoreTokens() ? d.nextInt(0) : 0;
        if (d.hasMoreTokens()) d.nextToken();
        if (d.hasMoreTokens()) d.nextToken();
        if (d.hasMoreTokens()) d.nextInt(0);
        if (d.hasMoreTokens()) d.nextInt(0);
        GPiece p = onlineFindPieceById(id);
        Log.d(TAG, "online apply move id=" + id + " found=" + (p != null) + " map=" + newMap + " x=" + newX + " y=" + newY);
        if (p == null) {
            ContainerInfo c = restoreContainers.get(id);
            if (c != null) {
                c.map = newMap == null ? "null" : newMap;
                c.x = newX;
                c.y = newY;
                updateContainer(id, c);
            }
            return;
        }
        if (newMap == null || newMap.isEmpty() || "null".equals(newMap)) {
            if (placePieceInContainer(p, id)) return;
            removeFromAllMaps(p);
            onlineOffMap.put(id, p);
            return;
        }
        VmodModule.MapDef md = module.findMap(newMap);
        if (md == null) return;
        List<GPiece> target = onlineListForMap(md.name);
        if (!target.contains(p)) {
            removeFromAllMaps(p);
            target.add(p);
        }
        p.x = newX;
        p.y = newY;
        if (map == md && pieces != target) pieces = target;
        if (selected == p && listener != null) listener.onSelectionChanged(p);
    }

    private void applyRemoteRemove(String cmd) {
        String id = cmd.substring(2);
        GPiece p = onlineFindPieceById(id);
        Log.d(TAG, "online apply remove id=" + id + " found=" + (p != null));
        if (p == null) {
            if (restoreContainers.remove(id) != null) {
                onlineContainerDeck.remove(id);
                onlineBaselineContainers.remove(id);
                invalidate();
            }
            return;
        }
        removeFromAllMaps(p);
        if (selected == p) select(null);
    }

    public String exportSyncState() {
        return snapshotState();
    }

    public void applySyncState(String json) {
        if (json == null || json.isEmpty()) {
            return;
        }
        undoStack.clear();
        redoStack.clear();
        restoreSnapshot(json);
    }

    /** Apply module StartupGlobalKeyCommand entries (called when a new game/setup starts). */
    public int runStartupCommands() {
        if (module == null || module.startupCommands.isEmpty()) return 0;
        int applied = 0;
        for (VmodModule.StartupCommandDef sd : module.startupCommands) {
            if (sd == null) continue;
            String raw = "sendHotkey".equalsIgnoreCase(sd.hotkeyOrKeyCommand)
                ? sd.globalHotkey : sd.hotkey;
            String keyId = PieceDecoder.parseKeyId(raw == null ? "" : raw);
            if (keyId.isEmpty()) continue;
            try {
                int n = applyGlobalKey(keyId, sd.filter, sd.target, false);
                if (n > 0) {
                    applied += n;
                    addLog("[启动] 全局按键 " + (sd.name == null || sd.name.isEmpty() ? keyId : sd.name)
                        + " 作用于 " + n + " 枚棋子");
                }
            } catch (Throwable t) {
                Log.w(TAG, "startup command failed: " + sd.name, t);
                addLog("[系统] 启动命令失败，已跳过：" + (sd.name == null ? keyId : sd.name));
            }
        }
        return applied;
    }

    public int applyGlobalKey(String keyId, String filterExpr) {
        return applyGlobalKey(keyId, filterExpr, "");
    }

    public int applyGlobalKeyOnMap(String keyId, String filterExpr, String mapName) {
        return applyGlobalKeyOnMap(keyId, filterExpr, mapName, "");
    }

    public int applyGlobalKeyOnMap(String keyId, String filterExpr, String mapName, String targetSpec) {
        if (module == null || keyId == null || keyId.isEmpty()) return 0;
        ensureAllMapsLoadedForActions();
        String before = snapshotState();
        java.util.List<GPiece> all = new ArrayList<>();
        Set<GPiece> seen = new HashSet<>();
        if (mapName == null || mapName.isEmpty()) {
            for (List<GPiece> list : mapPieces.values()) {
                for (GPiece p : list) if (seen.add(p)) all.add(p);
            }
            for (GPiece p : pieces) if (seen.add(p)) all.add(p);
        } else {
            List<GPiece> list = mapPieces.get(mapName);
            if (list == null && map != null && mapName.equals(map.name)) list = pieces;
            if (list != null) {
                for (GPiece p : list) if (seen.add(p)) all.add(p);
            }
        }
        int count = 0;
        undoBatchDepth++;
        try {
            for (GPiece p : all) {
                if (!matchesFilter(p, filterExpr)) continue;
                if (!globalTargetMatches(targetSpec, p, null)) continue;
                dispatchKey(p, keyId, 0);
                count++;
            }
        } finally {
            undoBatchDepth--;
        }
        invalidate();
        pruneExpandedStack();
        commitUndo(before);
        return count;
    }

    public int applyGlobalKey(String keyId, String filterExpr, String targetSpec) {
        return applyGlobalKey(keyId, filterExpr, targetSpec, true);
    }

    public int applyGlobalKey(String keyId, String filterExpr, String targetSpec, boolean recordUndo) {
        if (module == null || keyId == null || keyId.isEmpty()) {
            return 0;
        }
        ensureAllMapsLoadedForActions();
        String before = recordUndo ? snapshotState() : null;
        java.util.List<GPiece> all = new ArrayList<GPiece>();
        Set<GPiece> seen = new HashSet<>();
        for (List<GPiece> list : mapPieces.values()) {
            for (GPiece p : list) {
                if (seen.add(p)) {
                    all.add(p);
                }
            }
        }
        for (GPiece p : pieces) {
            if (seen.add(p)) {
                all.add(p);
            }
        }
        int count = 0;
        undoBatchDepth++;
        try {
            for (GPiece p : all) {
                if (!matchesFilter(p, filterExpr)) {
                    continue;
                }
                if (!globalTargetMatches(targetSpec, p, null)) {
                    continue;
                }
                dispatchKey(p, keyId, 0);
                count++;
            }
        } finally {
            undoBatchDepth--;
        }
        invalidate();
        pruneExpandedStack();
        commitUndo(before);
        return count;
    }

    // ------------------------------------------------------------------
    // GlobalCommandTarget ("Fast Match") decoding and matching
    // ------------------------------------------------------------------

    private String evalTargetExpr(String expr, GPiece issuer) {
        String s = expr == null ? "" : expr.trim();
        if (s.isEmpty()) return "";
        if (s.startsWith("{") && s.endsWith("}")) {
            String inner = s.substring(1, s.length() - 1).trim();
            try {
                Object v = VASSAL.android.player.ExprEval.eval(inner, issuer,
                    (k, piece) -> lookupTextProperty(k, issuer));
                if (v != null) return VASSAL.android.player.ExprEval.asString(v);
            } catch (Throwable ignored) {
            }
        }
        if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
            return s.substring(1, s.length() - 1);
        }
        if (issuer != null) s = formatText(s, issuer);
        return formatWithGlobals(s);
    }

    private String zoneNameAt(VmodModule.MapDef md, float wx, float wy) {
        if (md == null || module == null) return "";
        float[][] lay = layoutBoards(md, null);
        for (int bi = 0; bi < md.boards.size() && bi < lay.length; bi++) {
            VmodModule.BoardDef bd = md.boards.get(bi);
            float bx = lay[bi][0], by = lay[bi][1];
            float bw = lay[bi][2], bh = lay[bi][3];
            if (bw > 0f && bh > 0f && wx >= bx && wx <= bx + bw && wy >= by && wy <= by + bh) {
                float[] gl = boardWorldToGrid(bd, bx, by, bw, bh, wx, wy);
                for (VmodModule.ZoneInfo zi : bd.zoneInfos) {
                    if (zi != null && zi.path != null && GridSnap.pointInPolygon(zi.path, gl[0], gl[1])) {
                        return zi.name == null ? "" : zi.name;
                    }
                }
                return "";
            }
        }
        return "";
    }

    private String boardNameAt(VmodModule.MapDef md, float wx, float wy) {
        if (md == null || module == null) return "";
        float[][] lay = layoutBoards(md, null);
        for (int bi = 0; bi < md.boards.size() && bi < lay.length; bi++) {
            VmodModule.BoardDef bd = md.boards.get(bi);
            float bx = lay[bi][0], by = lay[bi][1];
            float bw = lay[bi][2], bh = lay[bi][3];
            if (bw > 0f && bh > 0f && wx >= bx && wx <= bx + bw && wy >= by && wy <= by + bh) {
                return bd.name == null ? "" : bd.name;
            }
        }
        return "";
    }

    private String deckNameForPiece(GPiece p) {
        if (p == null) return "";
        String cid = findDeckContainerId(p);
        if (cid == null) return "";
        ContainerInfo c = restoreContainers.get(cid);
        if (c == null) return "";
        VmodModule.DrawPileDef dp = deckConfigFor(c);
        return dp == null || dp.name == null ? "" : dp.name;
    }

    private static boolean compareTargetStrings(String value, String target, String mode) {
        if (mode == null || mode.isEmpty() || "EQUALS".equals(mode)) {
            return target != null && (target.equals(value) || (value == null && target.isEmpty()));
        }
        if ("NOT_EQUALS".equals(mode)) {
            return !compareTargetStrings(value, target, "EQUALS");
        }
        if ("MATCH".equals(mode) || "NOT_MATCH".equals(mode)) {
            boolean m = false;
            try {
                m = value != null && java.util.regex.Pattern.compile(target == null ? "" : target).matcher(value).matches();
            } catch (Throwable ignored) {
            }
            return "MATCH".equals(mode) ? m : !m;
        }
        if (value == null) return false;
        boolean numeric = false;
        double nv = 0, nt = 0;
        try {
            nv = Double.parseDouble(value.trim());
            nt = Double.parseDouble(target == null ? "" : target.trim());
            numeric = true;
        } catch (Throwable ignored) {
        }
        int cmp = numeric ? Double.compare(nv, nt) : value.compareTo(target == null ? "" : target);
        if ("GREATER".equals(mode)) return cmp > 0;
        if ("GREATER_EQUALS".equals(mode)) return cmp >= 0;
        if ("LESS".equals(mode)) return cmp < 0;
        if ("LESS_EQUALS".equals(mode)) return cmp <= 0;
        return false;
    }

    /** Evaluate VASSAL GlobalCommandTarget fast-match spec against a candidate piece. */
    private boolean globalTargetMatches(String spec, GPiece p, GPiece issuer) {
        if (spec == null || spec.trim().isEmpty() || p == null) return true;
        try {
            Seq.Decoder sd = new Seq.Decoder(spec, '|');
            sd.nextToken("MAP"); // gkcType
            boolean fastLoc = sd.nextBoolean(false);
            String targetType = sd.nextToken("MAP");
            String targetMap = sd.nextToken("");
            String targetBoard = sd.nextToken("");
            String targetZone = sd.nextToken("");
            String targetLocation = sd.nextToken("");
            String targetX = sd.nextToken("0");
            String targetY = sd.nextToken("0");
            String targetDeck = sd.nextToken("");
            boolean fastProp = sd.nextBoolean(false);
            String targetProp = sd.nextToken("");
            String targetVal = sd.nextToken("");
            String targetCompare = sd.nextToken("EQUALS");
            String targetAttach = sd.nextToken("");
            String targetAttachId = sd.nextToken("");
            if (!fastLoc && !fastProp) return true;
            VmodModule.MapDef md = ownerMapFor(p);
            VmodModule.MapDef issuerMap = issuer == null ? map : ownerMapFor(issuer);
            if (fastLoc) {
                String tt = targetType == null || targetType.isEmpty() ? "MAP" : targetType.toUpperCase(java.util.Locale.ROOT);
                String evalMap = evalTargetExpr(targetMap, issuer);
                if (evalMap != null) evalMap = evalMap.trim();
                if ("CURSTACK".equals(tt)) {
                    if (issuer == null || !sameStackPos(issuer, p)) return false;
                } else if ("CURMAP".equals(tt)) {
                    if (issuerMap == null || md != issuerMap) return false;
                } else if ("CURZONE".equals(tt)) {
                    if (issuer == null || issuerMap == null || md != issuerMap) return false;
                    if (!zoneNameAt(md, p.x, p.y).equals(zoneNameAt(issuerMap, issuer.x, issuer.y))) return false;
                } else if ("CURLOC".equals(tt)) {
                    if (issuer == null || issuerMap == null || md != issuerMap) return false;
                    if (!counterDetailLocation(md, p.x, p.y).equals(counterDetailLocation(issuerMap, issuer.x, issuer.y))) return false;
                } else if ("CURMAT".equals(tt)) {
                    if (issuer == null) return false;
                    // Desktop semantics: the issuer must itself be a Mat, or must
                    // be MatCargo currently on a Mat. Matching pieces are that
                    // Mat plus all of its cargo; ordinary pieces match nothing.
                    GPiece matPiece = null;
                    if (issuer.findTrait("mat") != null) {
                        matPiece = issuer;
                    } else {
                        Trait imc = issuer.findTrait("matPiece");
                        if (imc != null && imc.mcMatId != null && !imc.mcMatId.isEmpty()) {
                            matPiece = pieceById(imc.mcMatId);
                        }
                    }
                    if (matPiece == null) return false;
                    boolean related = p == matPiece;
                    Trait mt = matPiece.findTrait("mat");
                    if (!related && mt != null && p.vassalId != null && mt.matContents.contains(p.vassalId)) {
                        related = true;
                    }
                    if (!related) return false;
                } else if ("CURATTACH".equals(tt)) {
                    if (issuer != null) {
                        boolean related = false;
                        for (Trait at : issuer.findTraits("attach")) {
                            if (p.vassalId != null && at.attachContents.contains(p.vassalId)) related = true;
                        }
                        for (Trait at : p.findTraits("attach")) {
                            if (issuer.vassalId != null && at.attachContents.contains(issuer.vassalId)) related = true;
                        }
                        if (!related) return false;
                    }
                } else {
                    // Specific map target.
                    if (!evalMap.isEmpty() && (md == null || md.name == null || !evalMap.equals(md.name))) {
                        return false;
                    }
                    if ("ZONE".equals(tt)) {
                        String z = evalTargetExpr(targetZone, issuer);
                        if (!z.isEmpty() && !z.equals(zoneNameAt(md, p.x, p.y))) return false;
                    } else if ("LOCATION".equals(tt)) {
                        String loc = evalTargetExpr(targetLocation, issuer);
                        if (!loc.isEmpty() && !loc.equals(counterDetailLocation(md, p.x, p.y))) return false;
                    } else if ("XY".equals(tt)) {
                        String bn = evalTargetExpr(targetBoard, issuer);
                        if (!bn.isEmpty() && !bn.equals(boardNameAt(md, p.x, p.y))) return false;
                        try {
                            float tx = Float.parseFloat(evalTargetExpr(targetX, issuer).trim());
                            float ty = Float.parseFloat(evalTargetExpr(targetY, issuer).trim());
                            float ox = 0f, oy = 0f;
                            if (md != null && module != null) {
                                float[][] lay = layoutBoards(md, null);
                                for (int bi = 0; bi < md.boards.size() && bi < lay.length; bi++) {
                                    VmodModule.BoardDef bd = md.boards.get(bi);
                                    if (bn.isEmpty() || bn.equals(bd.name)) {
                                        ox = lay[bi][0];
                                        oy = lay[bi][1];
                                        break;
                                    }
                                }
                            }
                            if (Math.abs((p.x - ox) - tx) > 2.5f || Math.abs((p.y - oy) - ty) > 2.5f) return false;
                        } catch (Throwable ignored) {
                        }
                    } else if ("DECK".equals(tt)) {
                        String dn = evalTargetExpr(targetDeck, issuer);
                        if (!dn.isEmpty() && !dn.equals(deckNameForPiece(p))) return false;
                    }
                }
            }
            if (fastProp) {
                String propName = evalTargetExpr(targetProp, issuer);
                if (propName != null && !propName.isEmpty()) {
                    String propVal = p.getProperty(propName);
                    String want = evalTargetExpr(targetVal, issuer);
                    if (!compareTargetStrings(propVal, want, targetCompare)) return false;
                }
            }
            return true;
        } catch (Throwable t) {
            Log.w(TAG, "global target parse failed: " + spec, t);
            return true;
        }
    }

    private boolean matchesFilter(GPiece p, String filter) {
        if (p == null) {
            return false;
        }
        String f = filter == null ? "" : filter.trim();
        if (f.isEmpty() || "true".equalsIgnoreCase(f)) {
            return true;
        }
        if ("false".equalsIgnoreCase(f)) {
            return false;
        }
        if (!f.startsWith("{")) {
            return matchesVassalFilter(p, f);
        }
        try {
            Object v = VASSAL.android.player.ExprEval.eval(f, p, this::lookupTextProperty);
            return VASSAL.android.player.ExprEval.isTrue(v);
        } catch (Throwable t) {
            Log.w(TAG, "expr eval fallback: " + f, t);
        }
        if (f.startsWith("{") && f.endsWith("}")) {
            f = f.substring(1, f.length() - 1).trim();
        }
        if (f.isEmpty()) {
            return true;
        }
        return matchesVassalFilter(p, f);
    }

    /** VASSAL PropertiesPieceFilter-compatible expression (|| lower precedence than &&, =~ regex, $Prop$ expansion). */
    private boolean matchesVassalFilter(GPiece p, String expression) {
        if (p == null) return false;
        String f = expandDollarProps(expression == null ? "" : expression.trim(), p).trim();
        if (f.isEmpty() || "true".equalsIgnoreCase(f)) return true;
        if ("false".equalsIgnoreCase(f)) return false;
        List<String> ors = splitFilterTop(f, "||");
        for (String or : ors) {
            List<String> ands = splitFilterTop(or, "&&");
            boolean all = true;
            for (String a : ands) {
                if (!evalVassalClause(p, a.trim())) { all = false; break; }
            }
            if (all) return true;
        }
        return false;
    }

    private String expandDollarProps(String s, GPiece p) {
        if (s == null || s.indexOf('$') < 0) return s;
        StringBuilder sb = new StringBuilder();
        int i = 0;
        while (i < s.length()) {
            int a = s.indexOf('$', i);
            if (a < 0) { sb.append(s, i, s.length()); break; }
            sb.append(s, i, a);
            int b = s.indexOf('$', a + 1);
            if (b < 0) { sb.append(s, a, s.length()); break; }
            String key = s.substring(a + 1, b);
            if (!key.isEmpty() && key.matches("[A-Za-z0-9_]+")) {
                String v = lookupTextProperty(key, p);
                sb.append(v == null ? "" : v);
            } else {
                sb.append(s, a, b + 1);
            }
            i = b + 1;
        }
        return sb.toString();
    }

    private static List<String> splitFilterTop(String s, String sep) {
        List<String> out = new ArrayList<>();
        if (s == null) return out;
        int depth = 0;
        char quote = 0;
        int start = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (quote != 0) {
                if (c == quote) quote = 0;
                continue;
            }
            if (c == '\'' || c == '"') { quote = c; continue; }
            if (c == '(') { depth++; continue; }
            if (c == ')') { if (depth > 0) depth--; continue; }
            if (depth == 0 && c == sep.charAt(0) && i + 1 < s.length() && s.charAt(i + 1) == sep.charAt(1)) {
                out.add(s.substring(start, i));
                start = i + 2;
                i++;
            }
        }
        out.add(s.substring(start));
        return out;
    }

    private boolean evalVassalClause(GPiece p, String clause) {
        String c = clause == null ? "" : clause.trim();
        if (c.isEmpty()) return true;
        if (c.startsWith("(") && c.endsWith(")") && c.length() > 2) {
            return matchesVassalFilter(p, c.substring(1, c.length() - 1));
        }
        if (c.startsWith("!")) {
            return !matchesVassalFilter(p, c.substring(1));
        }
        String[] opOrder = {"!=", "<=", ">=", "==", "=~", "!~", "=", ">", "<"};
        String op = null;
        int idx = -1;
        boolean quoted = false;
        char quote = 0;
        for (int i = 0; i < c.length(); i++) {
            char ch = c.charAt(i);
            if (quote != 0) { if (ch == quote) quote = 0; continue; }
            if (ch == '\'' || ch == '"') { quote = ch; continue; }
            for (String cand : opOrder) {
                if (c.startsWith(cand, i)) {
                    // Do not mistake the tail of >=/<=/!=/==/=~/!~ for single operators.
                    if (cand.length() == 1 && i > 0) {
                        char prev = c.charAt(i - 1);
                        if (prev == '!' || prev == '<' || prev == '>' || prev == '=') continue;
                    }
                    op = cand; idx = i; break;
                }
            }
            if (op != null) break;
        }
        if (op == null) {
            String key = stripPropExpr(c);
            String v = lookupTextProperty(key, p);
            return v != null && !v.isEmpty() && !"false".equalsIgnoreCase(v) && !"0".equals(v)
                && !"null".equals(v);
        }
        String left = stripPropExpr(c.substring(0, idx).trim());
        String right = c.substring(idx + op.length()).trim();
        String expected = unquote(expandDollarProps(right, p));
        String actual = lookupTextProperty(left, p);
        String a = actual == null ? "null" : actual;
        if ("!=".equals(op)) return !a.equals(expected);
        if ("==".equals(op) || "=".equals(op)) return a.equals(expected);
        if ("=~".equals(op)) {
            try { return java.util.regex.Pattern.matches(expected, a); } catch (Throwable t) { return false; }
        }
        if ("!~".equals(op)) {
            try { return !java.util.regex.Pattern.matches(expected, a); } catch (Throwable t) { return true; }
        }
        double da, db;
        boolean num = false;
        try { da = Double.parseDouble(a.trim()); db = Double.parseDouble(expected.trim()); num = true; }
        catch (Throwable t) { da = 0; db = 0; }
        int cmp = num ? Double.compare(da, db) : a.compareTo(expected);
        if ("<".equals(op)) return cmp < 0;
        if (">".equals(op)) return cmp > 0;
        if ("<=".equals(op)) return cmp <= 0;
        if (">=".equals(op)) return cmp >= 0;
        return false;
    }

    private boolean evalClause(GPiece p, String c) {
        String op = null;
        int idx = c.indexOf("==");
        if (idx >= 0) {
            op = "==";
        } else {
            idx = c.indexOf("!=");
            if (idx >= 0) {
                op = "!=";
            } else {
                idx = c.indexOf('=');
                if (idx >= 0) {
                    op = "=";
                }
            }
        }
        if (idx < 0) {
            String key = stripPropExpr(c);
            String v = lookupTextProperty(key, p);
            return v != null && !v.isEmpty() && !"false".equalsIgnoreCase(v) && !"0".equals(v);
        }
        String left = c.substring(0, idx).trim();
        String right = c.substring(idx + ("=".equals(op) ? 1 : 2)).trim();
        String key = stripPropExpr(left);
        String expected = unquote(right);
        String actual = lookupTextProperty(key, p);
        if (actual == null) {
            actual = "";
        }
        boolean eq = expected.equals(actual);
        return "!=".equals(op) ? !eq : eq;
    }

    private static String stripPropExpr(String s) {
        String t = s.trim();
        int lp = t.indexOf('(');
        int rp = t.lastIndexOf(')');
        if (lp >= 0 && rp > lp && t.substring(0, lp).trim().equalsIgnoreCase("GetProperty")) {
            t = t.substring(lp + 1, rp).trim();
        }
        if (t.length() >= 2 && (t.charAt(0) == '"' || t.charAt(0) == (char) 39) && t.charAt(t.length() - 1) == t.charAt(0)) {
            t = t.substring(1, t.length() - 1);
        }
        return t;
    }

    private static String unquote(String s) {
        String t = s.trim();
        if (t.length() >= 2 && (t.charAt(0) == '"' || t.charAt(0) == (char) 39) && t.charAt(t.length() - 1) == t.charAt(0)) {
            return t.substring(1, t.length() - 1);
        }
        return t;
    }

    public void switchOcsView(VmodModule.MapDef md, int index) {
        if (md == null || md.ocsViews.isEmpty()) return;
        if (index < 0 || index >= md.ocsViews.size()) return;
        if (map == md) {
            if (md.ocsActiveView >= 0 && md.ocsActiveView < md.ocsViews.size()) {
                VmodModule.MapDef.OcsView old = md.ocsViews.get(md.ocsActiveView);
                if (old != null) {
                    old.lastZoom = scale;
                    old.hasLast = true;
                    old.lastX = Math.round(tx);
                    old.lastY = Math.round(ty);
                }
            }
            VmodModule.MapDef.OcsView v = md.ocsViews.get(index);
            md.ocsActiveView = index;
            float z = (float) (v.lastZoom > 0.02 ? v.lastZoom : md.ocsDefaultZoom);
            scale = Math.max(0.05f, Math.min(8f, z));
            fitMode = false;
            if (v.hasLast) {
                tx = v.lastX;
                ty = v.lastY;
            } else if (v.hasHere) {
                tx = getWidth() / 2f - (v.x + v.w / 2f) * scale;
                ty = getHeight() / 2f - (v.y + v.h / 2f) * scale;
            } else if (v.hasInitial) {
                tx = v.initX;
                ty = v.initY;
            }
            invalidate();
        } else {
            md.ocsActiveView = index;
        }
    }

    private void saveOcsViewState(VmodModule.MapDef md) {
        if (md == null || map != md) return;
        if (md.ocsActiveView < 0 || md.ocsActiveView >= md.ocsViews.size()) return;
        VmodModule.MapDef.OcsView v = md.ocsViews.get(md.ocsActiveView);
        if (v == null) return;
        v.lastZoom = scale;
        v.hasLast = true;
        v.lastX = Math.round(tx);
        v.lastY = Math.round(ty);
    }

    private VmodModule.MapDef activeOcsMap() {
        if (map == null) return null;
        return map;
    }

    /** MapOverride "Create a new View here": save current scale/translation as a new view. */
    public void createOcsViewHere(String name) {
        VmodModule.MapDef md = activeOcsMap();
        if (md == null) return;
        md.viewsEnabled = true;
        if (md.ocsViews.isEmpty()) {
            VmodModule.MapDef.OcsView base = new VmodModule.MapDef.OcsView();
            base.name = "Main";
            base.lastZoom = scale;
            base.hasLast = true;
            base.lastX = Math.round(tx);
            base.lastY = Math.round(ty);
            md.ocsViews.add(base);
        }
        saveOcsViewState(md);
        VmodModule.MapDef.OcsView v = new VmodModule.MapDef.OcsView();
        String nm = name == null || name.trim().isEmpty() ? "View " + (md.ocsViews.size() + 1) : name.trim();
        v.name = nm;
        v.hasHere = true;
        v.x = Math.round(screenToWorldX(0));
        v.y = Math.round(screenToWorldY(0));
        v.w = Math.max(1, Math.round(getWidth() / Math.max(0.01f, scale)));
        v.h = Math.max(1, Math.round(getHeight() / Math.max(0.01f, scale)));
        v.lastZoom = scale;
        v.startZoom = scale;
        v.hasLast = true;
        v.lastX = Math.round(tx);
        v.lastY = Math.round(ty);
        md.ocsViews.add(v);
        md.ocsActiveView = md.ocsViews.size() - 1;
        rulesSendOnlineCommand(VASSAL.android.player.OcsRuntime.encodeOcsViewCommand(md, "OCS-new-view", v));
        addLog("[OCS] 已新建视图：" + nm);
        invalidate();
    }

    /** MapOverride "Restrict this view here": clamp the active view rectangle to the current viewport. */
    public void restrictOcsViewHere() {
        VmodModule.MapDef md = activeOcsMap();
        if (md == null || md.ocsViews.isEmpty()) return;
        if (md.ocsActiveView < 0 || md.ocsActiveView >= md.ocsViews.size()) md.ocsActiveView = 0;
        VmodModule.MapDef.OcsView v = md.ocsViews.get(md.ocsActiveView);
        if (v == null) return;
        v.hasHere = true;
        v.x = Math.round(screenToWorldX(0));
        v.y = Math.round(screenToWorldY(0));
        v.w = Math.max(1, Math.round(getWidth() / Math.max(0.01f, scale)));
        v.h = Math.max(1, Math.round(getHeight() / Math.max(0.01f, scale)));
        v.lastZoom = scale;
        v.hasLast = true;
        v.lastX = Math.round(tx);
        v.lastY = Math.round(ty);
        rulesSendOnlineCommand(VASSAL.android.player.OcsRuntime.encodeOcsViewCommand(md, "OCS-views", null));
        addLog("[OCS] 当前视图已限定为当前画面");
        invalidate();
    }

    /** MapOverride MovedRestrict: broadcast the active view's zoom/scroll position. */
    public void saveOcsView() {
        VmodModule.MapDef md = activeOcsMap();
        if (md == null || md.ocsViews.isEmpty()) return;
        saveOcsViewState(md);
        if (md.ocsActiveView >= 0 && md.ocsActiveView < md.ocsViews.size()) {
            rulesSendOnlineCommand(VASSAL.android.player.OcsRuntime.encodeOcsViewCommand(md,
                "OCS-moved-view", md.ocsViews.get(md.ocsActiveView)));
        }
        addLog("[OCS] 已保存当前视图位置/缩放");
    }

    public void makeOcsViewFirst(int index) {
        VmodModule.MapDef md = activeOcsMap();
        if (md == null || index <= 0 || index >= md.ocsViews.size()) return;
        VmodModule.MapDef.OcsView v = md.ocsViews.remove(index);
        md.ocsViews.add(0, v);
        md.ocsActiveView = 0;
        rulesSendOnlineCommand(VASSAL.android.player.OcsRuntime.encodeOcsViewCommand(md, "OCS-views", null));
        addLog("[OCS] 视图 " + v.name + " 设为首个视图");
    }

    public void deleteOcsView(int index) {
        VmodModule.MapDef md = activeOcsMap();
        if (md == null || index < 0 || index >= md.ocsViews.size() || md.ocsViews.size() <= 1) return;
        VmodModule.MapDef.OcsView removed = md.ocsViews.remove(index);
        md.ocsActiveView = Math.max(0, Math.min(md.ocsViews.size() - 1, index));
        if (map == md) switchOcsView(md, md.ocsActiveView);
        rulesSendOnlineCommand(VASSAL.android.player.OcsRuntime.encodeOcsViewCommand(md, "OCS-views", null));
        addLog("[OCS] 已删除视图：" + (removed == null ? "" : removed.name));
    }

    public void setOcsDefaultZoom() {
        VmodModule.MapDef md = activeOcsMap();
        if (md == null) return;
        md.ocsDefaultZoom = scale;
        rulesSendOnlineCommand(VASSAL.android.player.OcsRuntime.encodeOcsViewCommand(md, "OCS-views", null));
        addLog("[OCS] 新视图默认缩放设为 " + String.format(java.util.Locale.ROOT, "%.2f", scale));
    }

    public void resetOcsViewStart() {
        VmodModule.MapDef md = activeOcsMap();
        if (md == null || md.ocsViews.isEmpty()) return;
        if (md.ocsActiveView < 0 || md.ocsActiveView >= md.ocsViews.size()) md.ocsActiveView = 0;
        VmodModule.MapDef.OcsView v = md.ocsViews.get(md.ocsActiveView);
        if (v == null) return;
        v.startZoom = scale;
        v.hasInitial = true;
        v.initX = Math.round(tx);
        v.initY = Math.round(ty);
        rulesSendOnlineCommand(VASSAL.android.player.OcsRuntime.encodeOcsViewCommand(md, "OCS-moved-view", v));
        addLog("[OCS] 已重置视图初始缩放/位置");
    }

    public void performRsrButton(String param, boolean alternate) {
        if (module == null) return;
        // Turn/Offboard boxes hold the RsrGlobal data piece, phase/turn markers,
        // reinforcement boxes and breakdown/buildup pools used by the rules engine.
        for (String nm : new String[]{"Main Map", "Turn", "Offboard"}) {
            VmodModule.MapDef rm = module.findMap(nm);
            if (rm != null && !mapPieces.containsKey(rm.name)) {
                try { piecesForMap(rm); } catch (Throwable ignored) {}
            }
        }
        if (rsrEngine == null) rsrEngine = new VASSAL.android.player.RsrEngine(module);
        String p = param == null ? "" : param;
        Set<Long> shade = new HashSet<>();
        List<String> logs = rsrEngine.performButton(p, alternate, allPiecesUnique(), shade, selected);
        reconcileRsrMaps();
        if (p.endsWith("Supply")) {
            VmodModule.MapDef md = module.findMap("Main Map");
            if (md == null) md = module.getMainMap();
            if (md != null) {
                for (VmodModule.MapShaderDef s : md.mapShaders) {
                    if (s == null || !"rsr.RsrMapShader".equals(s.rulesClass)) continue;
                    if ("SupplyShading".equals(s.name)) {
                        if (p.equals(lastRsrSupplyMode)) {
                            s.rsrHexes = null;
                            lastRsrSupplyMode = "";
                        } else {
                            s.rsrHexes = new HashSet<>(shade);
                            lastRsrSupplyMode = p;
                        }
                    }
                }
            }
        }
        for (String l : logs) addLog(l);
        invalidate();
    }

    private VASSAL.android.player.RsrEngine rsrEngine;
    private String lastRsrSupplyMode = "";

    /** Move pieces whose BasicPiece map changed (Rsr reinforcement/elimination boxes) between map lists. */
    private void reconcileRsrMaps() {
        if (module == null) return;
        Map<String, List<GPiece>> moving = new HashMap<>();
        for (Map.Entry<String, List<GPiece>> en : mapPieces.entrySet()) {
            List<GPiece> list = en.getValue();
            if (list == null) continue;
            java.util.Iterator<GPiece> it = list.iterator();
            while (it.hasNext()) {
                GPiece p = it.next();
                Trait b = p == null ? null : p.basic();
                if (b == null) continue;
                String target = b.mapName == null ? "" : b.mapName;
                if (target.isEmpty() || target.equals(en.getKey())) continue;
                if (!mapPieces.containsKey(target)) continue;
                it.remove();
                List<GPiece> dst = moving.get(target);
                if (dst == null) { dst = new ArrayList<>(); moving.put(target, dst); }
                if (!dst.contains(p)) dst.add(p);
            }
        }
        for (Map.Entry<String, List<GPiece>> en : moving.entrySet()) {
            List<GPiece> dst = mapPieces.get(en.getKey());
            if (dst != null) for (GPiece p : en.getValue()) if (!dst.contains(p)) dst.add(p);
        }
        if (selected != null && map != null) {
            List<GPiece> cur = mapPieces.get(map.name);
            if (cur != null && !cur.contains(selected)) selected = null;
        }
    }

    private Path rsrShaderPath(VmodModule.MapDef md, VmodModule.MapShaderDef s) {
        if (md == null || s == null || s.rsrHexes == null || s.rsrHexes.isEmpty()) return null;
        if (rsrEngine == null) rsrEngine = new VASSAL.android.player.RsrEngine(module);
        VASSAL.android.player.TerrainModel.GridGeom geom = rsrEngine.gridGeom();
        if (geom == null) return null;
        String boardName = rsrEngine.terrainBoardName();
        float[] rect = new float[]{0, 0, 0, 0};
        for (VmodModule.BoardDef bd : md.boards) {
            if (bd != null && boardName.equals(bd.name)) { rect = rulesBoardRect(md, bd); break; }
        }
        Path path = new Path();
        for (long k : s.rsrHexes) {
            int c = VASSAL.android.player.TerrainModel.keyCol(k);
            int r = VASSAL.android.player.TerrainModel.keyRow(k);
            float[] ctr = geom.center(c, r);
            float wx = rect[0] + ctr[0], wy = rect[1] + ctr[1];
            float[] pts = TerrainShaderEngine.hexPolygonPoints(geom, wx, wy);
            path.moveTo(pts[0], pts[1]);
            for (int i = 2; i < pts.length; i += 2) path.lineTo(pts[i], pts[i + 1]);
            path.close();
        }
        return path;
    }

    // ---- Package-private hooks used by TerrainShaderEngine (terrain.* extension) ----

    VmodModule rulesModule() {
        return module;
    }

    List<GPiece> rulesPiecesForMap(String mapName) {
        if (module == null || mapName == null) return new ArrayList<>();
        VmodModule.MapDef md = module.findMap(mapName);
        if (md == null) return new ArrayList<>();
        if (map != null && md.name != null && md.name.equals(map.name) && pieces != null) {
            return pieces;
        }
        return piecesForMap(md);
    }

    boolean rulesMatches(GPiece p, String filter) {
        return matchesFilter(p, filter);
    }

    String rulesTextProperty(GPiece p, String key) {
        String v = lookupTextProperty(key, p);
        if (v == null && p != null) v = p.getProperty(key);
        return v;
    }

    /** World {left, top, width, height} of one board on a map. */
    float[] rulesBoardRect(VmodModule.MapDef md, VmodModule.BoardDef bd) {
        if (md == null || bd == null) return new float[]{0, 0, 0, 0};
        float[][] lay = layoutBoards(md, null);
        for (int i = 0; i < md.boards.size() && i < lay.length; i++) {
            VmodModule.BoardDef cand = md.boards.get(i);
            if (cand == bd || (cand.name != null && cand.name.equals(bd.name))) {
                return new float[]{lay[i][0], lay[i][1], lay[i][2], lay[i][3]};
            }
        }
        return new float[]{0, 0, 0, 0};
    }

    String rulesMapNameForPiece(GPiece p) {
        VmodModule.MapDef md = ownerMapFor(p);
        return md == null ? "" : (md.name == null ? "" : md.name);
    }

    void rulesSendOnlineCommand(String cmd) {
        sendCustomOnlineCommand(cmd);
    }

    /** avl.AvlInventory.generateInventory native equivalent. */
    String buildAvlInventorySummary(VmodModule.InventoryDef inv) {
        if (module == null || inv == null) return "";
        int germanTerrain = avlCount("Main", new String[]{"Type", "Control_Name"},
            new String[]{"Control", "German"}, "VP");
        int sovietTerrain = avlCount("Main", new String[]{"Type", "Control_Name"},
            new String[]{"Control", "Soviet"}, "VP");
        int germanGraveyard = avlCount("Graveyard", new String[]{"Nation"},
            new String[]{"Soviet"}, "VP");
        int sovietGraveyard = avlCount("Graveyard", new String[]{"Nation"},
            new String[]{"German"}, "VP");
        int germanTotal = germanTerrain + germanGraveyard;
        int sovietTotal = sovietTerrain + sovietGraveyard;
        String germanComment = "German: " + germanTotal + " (" + germanTerrain
            + " cities, " + germanGraveyard + " elim)";
        String sovietComment = "Soviet: " + sovietTotal + " (" + sovietTerrain
            + " cities, " + sovietGraveyard + " elim)";
        int lead = Math.abs(germanTotal - sovietTotal);
        String comment;
        if (lead == 0) comment = "Tied";
        else comment = germanTotal > sovietTotal ? "Germans" : "Soviets";
        if (lead > 0) comment = comment + " are leading by " + lead;
        if (lead >= 30) comment = comment + " VICTORY!";
        String name = inv.name == null || inv.name.isEmpty() ? "VPs" : inv.name;
        return name + ": " + comment + " - " + (germanTotal > sovietTotal
            ? germanComment + " " + sovietComment : sovietComment + " " + germanComment);
    }

    private int avlCount(String mapName, String[] matchNames, String[] matchValues,
                         String countPropertyName) {
        if (module == null) return 0;
        VmodModule.MapDef md = module.findMap(mapName);
        if (md == null) return 0;
        int count = 0;
        List<GPiece> list = rulesPiecesForMap(md.name);
        if (list == null) return 0;
        for (GPiece p : list) {
            if (p == null) continue;
            boolean found = true;
            for (int i = 0; i < matchNames.length; i++) {
                String val = lookupTextProperty(matchNames[i], p);
                if (val == null) {
                    found = false;
                    break;
                }
                val = val.trim();
                if (matchValues[i] != null && !val.equals(matchValues[i])) {
                    found = false;
                    break;
                }
            }
            if (!found) continue;
            String vp = lookupTextProperty(countPropertyName, p);
            if (vp == null) continue;
            try {
                count += Integer.parseInt(vp.trim());
            } catch (Exception e) {
                count++;
            }
        }
        return count;
    }
}
