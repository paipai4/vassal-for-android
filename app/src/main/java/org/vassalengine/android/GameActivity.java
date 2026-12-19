package org.vassalengine.android;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import VASSAL.android.player.GPiece;
import VASSAL.android.player.PieceDecoder;
import VASSAL.android.player.Seq;
import VASSAL.android.player.Trait;
import VASSAL.android.player.TurnTrackerModel;
import VASSAL.android.player.VsavLoader;
import VASSAL.android.player.VlogLoader;
import VASSAL.android.player.VmodModule;
import android.content.Intent;
import android.net.Uri;
import org.w3c.dom.Attr;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import android.widget.ScrollView;

public class GameActivity extends Activity implements BoardView.Listener {
    public static final String EXTRA_PATH = "path";
    public static final String EXTRA_VSAV = "vsavPath";
    private String pendingSavedPath;
    private static final String TAG = "VassalPlayer";
    private static final int COLOR_SYSTEM = 0xFF808080;

    private VmodModule module;
    private BoardView boardView;
    private TextView titleView;
    private LinearLayout menuBar;
    private FlowLayout toolbarRow;
    private MaxHeightScrollView toolbarScroll;
    private Button toolbarMoreBtn;
    private Button markUnmovedBtn;
    private TextView toolbarFoldBar;
    private boolean toolbarExpanded;
    private int toolbarLastWidth = -1;
    private boolean toolbarOverflowing;
    private int moduleInsertIndex;
    private FrameLayout mapArea;
    private MaxHeightScrollView actionScroll;
    private FlowLayout actionBar;
    private Button actionCancelBtn;
    private LinearLayout palettePanel;
    private HorizontalScrollView paletteGroupScroll;
    private LinearLayout paletteGroupRow;
    private GridView paletteGrid;
    private Button paletteButton;
    private String paletteGroup = "";
    private final List<VmodModule.PalettePiece> paletteItems = new ArrayList<>();
    private final Map<String, String[]> paletteInfoCache = new HashMap<>();
    private int paletteGridColumns = 4;
    private int paletteLpWidth = Integer.MIN_VALUE;
    private int paletteLpHeight = Integer.MIN_VALUE;
    private int paletteLpGravity = Integer.MIN_VALUE;
    private boolean chatRefreshQueued;
    private int moduleWindowChartToken;
    private String moduleWindowChartFile = "";
    private LinearLayout chatPanel;
    private LinearLayout chatBody;
    private ScrollView chatScroll;
    private TextView chatText;
    private EditText chatInput;
    private TextView chatToggleBtn;
    private Button chatFab;
    private boolean chatCollapsed;
    private int lastBottomInset;
    private FrameLayout moduleWindowPanel;
    private LinearLayout moduleWindowTabs;
    private ImageView moduleWindowImage;
    private TextView moduleWindowTitle;
    private FrameLayout startOverlay;
    private static final int START_CONTINUE = 0;
    private static final int START_DEFAULT = 1;
    private static final int START_PREDEF = 2;
    private static final int REQ_VSAV = 2001;
    private static final int REQ_EXPORT = 2002;
    private static final int REQ_EXPORT_LOG = 2003;
    private static final int REQ_VLOG = 2004;
    private static final int REQ_DECK_SAVE = 2005;
    private static final int REQ_DECK_LOAD = 2006;
    private static final int REQ_SAVE_MAP_TEXT = 2007;
    private static final int REQ_SAVE_MAP_IMAGE = 2008;
    private static final int REQ_EXPORT_EDITED_VMOD = 2009;
    private org.w3c.dom.Document editorDoc;
    private byte[] pendingEditedBuildFile;
    private String pendingMapText;
    private GPiece deckIoPiece;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Random rng = new Random();
    private android.media.MediaPlayer soundPlayer;
    private LanSession lan;
    private boolean applyingRemote;
    private VassalOnlineClient online;
    private String onlineJoinedRoom = "";
    private FrameLayout onlinePanel;
    private TextView onlineStatusTitle;
    private TextView onlineStatusView;
    private TextView onlineStepHint;
    private TextView onlineRoomsHeader;
    private TextView onlinePlayersHeader;
    private EditText onlineServerEdit;
    private EditText onlineRoomEdit;
    private LinearLayout onlineRoomsList;
    private LinearLayout onlinePlayersList;
    private Button onlineConnectBtn;
    private Button onlineCreateBtn;
    private Button onlineReturnBtn;
    private Button onlineLockBtn;
    private Button onlineInviteBtn;
    private boolean onlineMainWarned;
    private String onlineRosterAnnouncedRoom = "";
    private final List<Button> turnTrackerButtons = new ArrayList<>();
    private VassalDialog turnTrackerDialog;
    private int turnTrackerDialogIndex = -1;
    private TextView turnTrackerDialogText;
    private LinearLayout turnTrackerValuesBox;
    private final List<View> turnTrackerValueInputs = new ArrayList<>();
    private final List<Button> privateMapButtons = new ArrayList<>();
    private final List<VmodModule.MapDef> privateMapButtonDefs = new ArrayList<>();
    private Button chessClockButton;
    private VassalDialog chessClockDialog;
    private final List<Button> chessClockButtons = new ArrayList<>();
    private Runnable chessClockTicker;

    private FrameLayout diceOverlayLayer;
    private LinearLayout diceStack;
    private final List<View> diceCards = new ArrayList<>();
    private static final int DICE_SELF_COLOR = 0xFF1E88E5;
    private static final int[] DICE_OTHER_COLORS = {
        0xFFD9534F, 0xFFE67E22, 0xFF2E8B57, 0xFF8E44AD,
        0xFF00897B, 0xFF8D6E63, 0xFFC2185B, 0xFF546E7A
    };
    private static final long DICE_OVERLAY_DURATION = 4200L;

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private List<File> moduleExtensions() {
        List<File> out = new ArrayList<>();
        File dir = new File(getFilesDir(), "extensions");
        File[] arr = dir.listFiles();
        if (arr != null) {
            for (File f : arr) {
                if (f == null || !f.isFile()) continue;
                String lower = f.getName().toLowerCase(java.util.Locale.ROOT);
                if (lower.endsWith(".vmdx") || lower.endsWith(".jar")) {
                    out.add(f);
                }
            }
        }
        return out;
    }

    /**
     * Warm the module image cache on the loader thread so the first map draw
     * (and toolbar construction) never blocks the UI thread on huge boards or
     * hundreds of counter images.
     */
    private void preloadModuleImages(VmodModule m) {
        if (m == null || m.images == null) return;
        try {
            java.util.LinkedHashSet<String> names = new java.util.LinkedHashSet<>();
            for (VmodModule.MapDef md : m.maps) {
                if (md == null) continue;
                if (md.buttonIcon != null && !md.buttonIcon.isEmpty()) names.add(md.buttonIcon);
                for (VmodModule.BoardDef bd : md.boards) {
                    if (bd.image != null && !bd.image.isEmpty()) {
                        m.images.size(bd.image);
                    }
                }
                for (VmodModule.MapButtonDef mb : md.mapButtons) {
                    if (mb.icon != null && !mb.icon.isEmpty()) names.add(mb.icon);
                }
                for (VmodModule.LosThreadDef lt : md.losThreads) {
                    if (lt.icon != null && !lt.icon.isEmpty()) names.add(lt.icon);
                    if (lt.persistentIcon != null && !lt.persistentIcon.isEmpty()) names.add(lt.persistentIcon);
                }
                for (VmodModule.MapShaderDef ms : md.mapShaders) {
                    if (ms.icon != null && !ms.icon.isEmpty()) names.add(ms.icon);
                    if (ms.image != null && !ms.image.isEmpty()) names.add(ms.image);
                }
                for (VmodModule.LayerControlDef lc : md.layerControls) {
                    if (lc.icon != null && !lc.icon.isEmpty()) names.add(lc.icon);
                }
                if (md.globalMap != null && md.globalMap.icon != null && !md.globalMap.icon.isEmpty()) {
                    names.add(md.globalMap.icon);
                }
            }
            for (VmodModule.ToolbarDef td : m.toolbar) {
                if (td.icon != null && !td.icon.isEmpty()) names.add(td.icon);
            }
            for (VASSAL.android.player.TurnTrackerModel tm : m.turnTrackers) {
                if (tm.icon != null && !tm.icon.isEmpty()) names.add(tm.icon);
            }
            for (VmodModule.InventoryDef inv : m.inventories) {
                if (inv.icon != null && !inv.icon.isEmpty()) names.add(inv.icon);
            }
            for (VmodModule.ModuleWindowDef wd : m.windows) {
                if (wd.icon != null && !wd.icon.isEmpty()) names.add(wd.icon);
            }
            for (VmodModule.PalettePiece pp : m.palette) {
                if (pp == null || pp.pieceDef == null) continue;
                try {
                    List<Trait> traits = PieceDecoder.decode(m, pp.pieceDef);
                    for (Trait t : traits) {
                        if ("piece".equals(t.kind) && t.imageName != null && !t.imageName.isEmpty()) {
                            names.add(t.imageName);
                        } else if ("emb2".equals(t.kind) || "emb1".equals(t.kind)) {
                            if (t.layerImages != null) {
                                for (String s : t.layerImages) if (s != null && !s.isEmpty()) names.add(s);
                            }
                        } else if ("markmoved".equals(t.kind) && t.movedIcon != null && !t.movedIcon.isEmpty()) {
                            names.add(t.movedIcon);
                        } else if ("obs".equals(t.kind) && t.obsImage != null && !t.obsImage.isEmpty()) {
                            names.add(t.obsImage);
                        }
                    }
                } catch (Throwable ignored) {
                }
            }
            int w = getResources().getDisplayMetrics().widthPixels;
            int h = getResources().getDisplayMetrics().heightPixels;
            final long imageBudget = 16L * 1024 * 1024;
            long imageBudgetUsed = 0;
            for (String n : names) {
                if (n == null || n.trim().isEmpty()) continue;
                try {
                    int[] sz = m.images.size(n);
                    long est = sz != null ? (long) sz[0] * sz[1] * 4L : 64L * 1024;
                    if (imageBudgetUsed + est > imageBudget) continue;
                    android.graphics.Bitmap bm = m.images.get(n);
                    if (bm != null) imageBudgetUsed += bm.getByteCount();
                } catch (Throwable ignored) {
                }
            }
            if (m.aboutFile != null && !m.aboutFile.isEmpty()) {
                try {
                    int[] ab = aboutImageBounds();
                    m.images.getScaled(m.aboutFile, ab[0], ab[1]);
                } catch (Throwable ignored) {}
            }
            // Warm the downsampled board bitmaps used when fitting huge boards.
            for (VmodModule.MapDef md : m.maps) {
                if (md == null) continue;
                for (VmodModule.BoardDef bd : md.boards) {
                    if (bd.image == null || bd.image.isEmpty()) continue;
                    try {
                        m.images.getScaled(bd.image, Math.max(1, w), Math.max(1, h));
                    } catch (Throwable ignored) {
                    }
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "preload images failed", t);
        }
    }

    /** Queues Listener callbacks while BoardView is being driven from a worker thread. */
    private class DeferredBoardListener implements BoardView.Listener {
        private final BoardView.Listener target = GameActivity.this;
        private final List<Runnable> queue = new ArrayList<>();
        private boolean deferred = true;

        private synchronized void submit(Runnable r) {
            if (r == null) return;
            if (deferred) queue.add(r);
            else ui.post(r);
        }

        synchronized void flush() {
            deferred = false;
            List<Runnable> copy = new ArrayList<>(queue);
            queue.clear();
            for (Runnable r : copy) ui.post(r);
        }

        @Override public void onSelectionChanged(final GPiece p) {
            submit(() -> target.onSelectionChanged(p));
        }
        @Override public void onRequestMenu(final GPiece p) {
            submit(() -> target.onRequestMenu(p));
        }
        @Override public void onLog(final String message) {
            submit(() -> target.onLog(message));
        }
        @Override public void promptValue(final GPiece p, final Trait t, final String prompt,
                                          final String current, final boolean numeric, final int min,
                                          final int max, final boolean wrap,
                                          final java.util.function.Consumer<String> onResult) {
            submit(() -> target.promptValue(p, t, prompt, current, numeric, min, max, wrap, onResult));
        }
        @Override public void promptChoice(final GPiece p, final Trait t, final String prompt,
                                          final String current, final java.util.List<String> options,
                                          final java.util.function.Consumer<String> onResult) {
            submit(() -> target.promptChoice(p, t, prompt, current, options, onResult));
        }
        @Override public void editLabel(final GPiece p, final Trait t) {
            submit(() -> target.editLabel(p, t));
        }
        @Override public void fireGlobalHotKey(final String keyId) {
            submit(() -> target.fireGlobalHotKey(keyId));
        }
        @Override public void playSound(final String clipName) {
            submit(() -> target.playSound(clipName));
        }
        @Override public void onStateCommitted() {
            submit(target::onStateCommitted);
        }
        @Override public void onVassalSyncRequest(final String requesterId, final String requesterName) {
            submit(() -> target.onVassalSyncRequest(requesterId, requesterName));
        }
        @Override public void onVassalReport(final String text) {
            submit(() -> target.onVassalReport(text));
        }
        @Override public void onVassalDiceRoll(final String rollerId, final String rollerName, final String value) {
            submit(() -> target.onVassalDiceRoll(rollerId, rollerName, value));
        }
        @Override public void onVassalRosterChanged() {
            submit(target::onVassalRosterChanged);
        }
        @Override public void onVassalPrivateChat(final String senderId, final String senderName, final String text) {
            submit(() -> target.onVassalPrivateChat(senderId, senderName, text));
        }
        @Override public void onVassalInvite(final String inviterName, final String inviterId, final String room) {
            submit(() -> target.onVassalInvite(inviterName, inviterId, room));
        }
        @Override public void editTable(final GPiece p, final Trait t) {
            submit(() -> target.editTable(p, t));
        }
        @Override public void editPropertySheet(final GPiece p, final Trait t) {
            submit(() -> target.editPropertySheet(p, t));
        }
        @Override public void onTurnTrackerChanged() {
            submit(target::onTurnTrackerChanged);
        }
        @Override public void onMapSideChanged() {
            submit(target::onMapSideChanged);
        }
        @Override public void onChessClockChanged() {
            submit(target::onChessClockChanged);
        }
        @Override public void onFlareTriggered(final VmodModule.MapDef md, final VmodModule.FlareDef def,
                                               final float wx, final float wy, final String report) {
            submit(() -> target.onFlareTriggered(md, def, wx, wy, report));
        }
        @Override public void onSpecialDiceResults(final String id, final int[] rolls) {
            final int[] copy = rolls == null ? null : rolls.clone();
            submit(() -> target.onSpecialDiceResults(id, copy));
        }
        @Override public void onGameReport(final String report) {
            submit(() -> target.onGameReport(report));
        }
        @Override public void onMapWindowTools(final VmodModule.MapDef md) {
            submit(() -> target.onMapWindowTools(md));
        }
        @Override public void onOpenHtmlChart(final VmodModule.ChartDef chart) {
            submit(() -> target.onOpenHtmlChart(chart));
        }
        @Override public void onCustomOnlineCommand(final String command) {
            submit(() -> target.onCustomOnlineCommand(command));
        }
    }

    private View gameLoadingOverlay;

    private void showGameLoadingOverlay(String message) {
        hideGameLoadingOverlay();
        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(0x99000000);
        overlay.setClickable(true);
        overlay.setFocusable(true);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER);
        panel.setBackground(VassalUi.panelBg());
        panel.setPadding(dp(26), dp(20), dp(26), dp(20));
        android.widget.ProgressBar pb = new android.widget.ProgressBar(this);
        panel.addView(pb, new LinearLayout.LayoutParams(dp(36), dp(36)));
        TextView tv = new TextView(this);
        tv.setText(message == null ? "加载中…" : message);
        tv.setTextColor(VassalUi.TEXT_DARK);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(0, dp(8), 0, 0);
        panel.addView(tv);
        overlay.addView(panel, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        ViewGroup content = findViewById(android.R.id.content);
        if (content != null) {
            content.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        gameLoadingOverlay = overlay;
    }

    private void hideGameLoadingOverlay() {
        if (gameLoadingOverlay != null) {
            ViewGroup p = (ViewGroup) gameLoadingOverlay.getParent();
            if (p != null) p.removeView(gameLoadingOverlay);
            gameLoadingOverlay = null;
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        VassalUi.applyLightSystemBars(this);
        boolean usePortrait = getSharedPreferences("vassal", MODE_PRIVATE).getBoolean("portrait", true);
        setRequestedOrientation(usePortrait
            ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            : ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFF0F0F0);
        buildMenuBar(root);
        buildToolbar(root);
        mapArea = new FrameLayout(this);
        mapArea.setBackgroundColor(VassalUi.BOARD_BACKDROP);
        boardView = new BoardView(this);
        boardView.setListener(this);
        mapArea.addView(boardView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        buildActionBar();
        buildPalettePanel();
        root.addView(mapArea, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        buildChatPanel();
        root.addView(chatPanel, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, chatBaseHeight()));
        buildChatFab();

        final int menuTopBase = menuBar.getPaddingTop();
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int ti = insets.getSystemWindowInsetTop();
            int bi = insets.getSystemWindowInsetBottom();
            lastBottomInset = bi;
            menuBar.setPadding(menuBar.getPaddingLeft(), menuTopBase + ti, menuBar.getPaddingRight(), menuBar.getPaddingBottom());
            updateChatLayout();
            root.post(this::updatePaletteLayout);
            return insets;
        });
        setContentView(root);
        root.post(this::updatePaletteLayout);
        root.post(this::updateChatLayout);

        pendingSavedPath = getIntent().getStringExtra(EXTRA_VSAV);
        String path = getIntent().getStringExtra(EXTRA_PATH);
        if (path == null || !new File(path).isFile()) {
            toast("模块文件不存在");
            finish();
            return;
        }
        final File file = new File(path);
        new Thread(() -> {
            try {
                final VmodModule m = VmodModule.load(file, moduleExtensions());
                preloadModuleImages(m);
                ui.post(() -> onModuleLoaded(m));
            } catch (Throwable t) {
                Log.e(TAG, "load module failed", t);
                ui.post(() -> {
                    Toast.makeText(GameActivity.this, "加载失败: " + t, Toast.LENGTH_LONG).show();
                    finish();
                });
            }
        }).start();
    }

    private void buildMenuBar(LinearLayout root) {
        menuBar = new LinearLayout(this);
        menuBar.setOrientation(LinearLayout.HORIZONTAL);
        menuBar.setGravity(Gravity.CENTER_VERTICAL);
        menuBar.setBackground(VassalUi.menuBarBg());
        menuBar.setPadding(dp(4), dp(1), dp(4), dp(1));
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_vassal16);
        menuBar.addView(icon, new LinearLayout.LayoutParams(dp(14), dp(14)));
        titleView = new TextView(this);
        titleView.setText("VASSAL");
        titleView.setTextColor(VassalUi.TEXT_DARK);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setPadding(dp(4), 0, dp(5), 0);
        menuBar.addView(titleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        menuBar.addView(mkMenuButton("文件", v -> showFileMenu()));
        menuBar.addView(mkMenuButton("工具", v -> showToolsMenu()));
        menuBar.addView(mkMenuButton("帮助", v -> showHelpMenu()));
        root.addView(menuBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private TextView mkMenuButton(String text, View.OnClickListener l) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(VassalUi.TEXT_DARK);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setPadding(dp(8), dp(3), dp(8), dp(3));
        tv.setMinHeight(dp(28));
        tv.setMinimumHeight(dp(28));
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(VassalUi.menuButtonBg());
        tv.setClickable(true);
        tv.setOnClickListener(l);
        return tv;
    }

    @Override
    public void playSound(String clipName) {
        if (module == null || clipName == null || clipName.trim().isEmpty()) {
            return;
        }
        String clip = clipName.trim();
        if (!applyingRemote && online != null && online.isConnected()) {
            online.sendAudio(clip);
        }
        if (soundMuted()) {
            return;
        }
        {
            String lc = clip.toLowerCase(java.util.Locale.ROOT);
            boolean wakeup = lc.contains("wakeup") || lc.contains("wake_up");
            if (wakeup) {
                SharedPreferences sp = getSharedPreferences("vassal", MODE_PRIVATE);
                boolean pref = sp.getBoolean("soundWakeupMute", false);
                if (hybridEnabled(module.soundWakeupMuteMode, pref)) return;
            }
        }
        String[] exts = {"", ".wav", ".mp3", ".ogg", ".aif", ".aiff"};
        String[] prefixes = {"", "sounds/"};
        byte[] data = null;
        String usedExt = "";
        outer:
        for (String prefix : prefixes) {
            for (String ext : exts) {
                String name = prefix + clip + ext;
                byte[] d = module.readBytes(name);
                if (d != null && d.length > 0) {
                    data = d;
                    usedExt = ext;
                    break outer;
                }
            }
        }
        if (data == null) {
            Log.w(TAG, "sound clip not found: " + clip);
            return;
        }
        try {
            File tmp = new File(getCacheDir(), "vmod_sound" + usedExt);
            try (java.io.FileOutputStream fos = new java.io.FileOutputStream(tmp)) {
                fos.write(data);
            }
            if (soundPlayer != null) {
                try {
                    soundPlayer.reset();
                    soundPlayer.release();
                } catch (Throwable ignored) {
                }
                soundPlayer = null;
            }
            final android.media.MediaPlayer mp = new android.media.MediaPlayer();
            mp.setDataSource(tmp.getAbsolutePath());
            mp.setOnCompletionListener(m -> {
                try {
                    m.release();
                } catch (Throwable ignored) {
                }
                if (soundPlayer == m) {
                    soundPlayer = null;
                }
            });
            mp.prepare();
            mp.start();
            soundPlayer = mp;
        } catch (Throwable t) {
            Log.w(TAG, "sound play failed: " + clip, t);
        }
    }

    @Override
    public void promptValue(GPiece p, Trait t, String prompt, String current,
                            boolean numeric, int min, int max, boolean wrap,
                            java.util.function.Consumer<String> onResult) {
        final android.widget.EditText edit = new android.widget.EditText(this);
        edit.setSingleLine(true);
        edit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        edit.setTextColor(VassalUi.TEXT_DARK);
        edit.setBackground(VassalUi.textFieldBg());
        edit.setPadding(dp(8), dp(6), dp(8), dp(6));
        edit.setText(current == null ? "" : current);
        String title = prompt == null || prompt.isEmpty() ? "输入数值" : prompt;
        new VassalDialog.Builder(this)
            .setTitle(title)
            .setView(edit)
            .setPositiveButton("确定", (d, w) -> onResult.accept(edit.getText().toString()))
            .setNegativeButton("取消", (d, w) -> onResult.accept(null))
            .show();
    }

    @Override
    public void promptChoice(GPiece p, Trait t, String prompt, String current,
                             List<String> options,
                             java.util.function.Consumer<String> onResult) {
        if (options == null || options.isEmpty()) {
            promptValue(p, t, prompt, current, false, 0, 0, false, onResult);
            return;
        }
        final String[] arr = options.toArray(new String[0]);
        int checked = 0;
        for (int i = 0; i < arr.length; i++) {
            if (arr[i] != null && arr[i].equals(current)) {
                checked = i;
                break;
            }
        }
        final int[] sel = {checked};
        String title = prompt == null || prompt.isEmpty() ? "选择数值" : prompt;
        new VassalDialog.Builder(this)
            .setTitle(title)
            .setSingleChoiceItems(arr, checked, (d, w) -> sel[0] = w)
            .setPositiveButton("确定", (d, w) -> onResult.accept(arr[sel[0]]))
            .setNegativeButton("取消", (d, w) -> onResult.accept(null))
            .show();
    }

    @Override
    public void editLabel(GPiece p, Trait t) {
        if (p == null || t == null) {
            return;
        }
        final android.widget.EditText edit = new android.widget.EditText(this);
        edit.setSingleLine(true);
        edit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        edit.setTextColor(VassalUi.TEXT_DARK);
        edit.setBackground(VassalUi.textFieldBg());
        edit.setPadding(dp(8), dp(6), dp(8), dp(6));
        edit.setText(t.labelText == null ? "" : t.labelText);
        String title = t.labelMenuCommand == null || t.labelMenuCommand.isEmpty()
            ? "修改标签" : t.labelMenuCommand;
        new VassalDialog.Builder(this)
            .setTitle(title)
            .setView(edit)
            .setPositiveButton("确定", (d, w) -> boardView.applyLabelEdit(p, t, edit.getText().toString()))
            .setNegativeButton("取消", null)
            .show();
    }

    @Override
    public void editTable(GPiece p, Trait t) {
        if (p == null || t == null) {
            return;
        }
        final int rows = Math.max(1, t.tableRows);
        final int cols = Math.max(1, t.tableCols);
        final List<String> vals = Seq.split(t.tableState == null ? "" : t.tableState, ',');
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(10), dp(8), dp(10), dp(8));
        final List<EditText> edits = new ArrayList<>();
        for (int r = 0; r < rows; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < cols; c++) {
                int idx = r * cols + c;
                EditText e = new EditText(this);
                e.setSingleLine(true);
                e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                e.setTextColor(VassalUi.TEXT_DARK);
                e.setBackground(VassalUi.textFieldBg());
                e.setPadding(dp(6), dp(4), dp(6), dp(4));
                e.setText(idx < vals.size() ? vals.get(idx) : "");
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                lp.setMargins(dp(2), dp(2), dp(2), dp(2));
                row.addView(e, lp);
                edits.add(e);
            }
            box.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        String title = t.tableCommand == null || t.tableCommand.isEmpty() ? "表格" : t.tableCommand;
        new VassalDialog.Builder(this)
            .setTitle(title)
            .setView(sv)
            .setPositiveButton("确定", (d, w) -> {
                Seq.Encoder enc = new Seq.Encoder(',');
                for (EditText e : edits) {
                    enc.append(e.getText().toString());
                }
                boardView.applyTableState(p, t, enc.getValue());
            })
            .setNegativeButton("取消", null)
            .show();
    }

    @Override
    public void editPropertySheet(GPiece p, Trait t) {
        if (p == null || t == null) {
            return;
        }
        final List<String> defs = Seq.split(t.psDefinition == null ? "" : t.psDefinition, '~');
        final List<String> vals = Seq.split(t.psState == null ? "" : t.psState, '~');
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(10), dp(8), dp(10), dp(8));
        final List<EditText> edits = new ArrayList<>();
        final List<Integer> fieldTypes = new ArrayList<>();
        for (int i = 0; i < defs.size(); i++) {
            String def = defs.get(i);
            if (def == null || def.isEmpty()) continue;
            int type = def.charAt(0) - '0';
            String name = def.length() > 1 ? def.substring(1) : "";
            String raw = i < vals.size() ? vals.get(i) : "";
            if (!name.isEmpty()) {
                TextView label = new TextView(this);
                label.setText(name);
                label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                label.setTextColor(VassalUi.TEXT_DARK);
                box.addView(label);
            }
            if (type == 2) {
                fieldTypes.add(type);
                edits.add(null);
                continue;
            }
            EditText e = new EditText(this);
            e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            e.setTextColor(VassalUi.TEXT_DARK);
            e.setBackground(VassalUi.textFieldBg());
            e.setPadding(dp(6), dp(4), dp(6), dp(4));
            if (type == 1) {
                e.setSingleLine(false);
                e.setMinLines(2);
                e.setText(raw.replace('|', '\n'));
            } else {
                e.setSingleLine(true);
                if (type == 7) {
                    e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER
                        | android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);
                }
                e.setText(raw);
            }
            box.addView(e, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            edits.add(e);
            fieldTypes.add(type);
        }
        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        String title = t.psMenuName == null || t.psMenuName.isEmpty() ? "属性表" : t.psMenuName;
        new VassalDialog.Builder(this)
            .setTitle(title)
            .setView(sv)
            .setPositiveButton("确定", (d, w) -> {
                Seq.Encoder enc = new Seq.Encoder('~');
                for (int i = 0; i < edits.size(); i++) {
                    EditText e = edits.get(i);
                    if (e == null) {
                        enc.append("");
                        continue;
                    }
                    String v = e.getText().toString();
                    int type = fieldTypes.get(i);
                    if (type == 1) {
                        v = v.replace('\n', '|').replace('\r', '|');
                    }
                    enc.append(v);
                }
                boardView.applyPropertySheetState(p, t, enc.getValue());
            })
            .setNegativeButton("取消", null)
            .show();
    }

    @Override
    public void onTurnTrackerChanged() {
        runOnUiThread(() -> {
            refreshTurnTrackerButtons();
            updateTurnTrackerDialog();
        });
    }

    @Override
    public void onMapSideChanged() {
        runOnUiThread(this::refreshPrivateMapButtons);
    }

    private static int awtKeyCode(int keyCode) {
        if (keyCode >= android.view.KeyEvent.KEYCODE_A && keyCode <= android.view.KeyEvent.KEYCODE_Z) {
            return 'A' + (keyCode - android.view.KeyEvent.KEYCODE_A);
        }
        if (keyCode >= android.view.KeyEvent.KEYCODE_0 && keyCode <= android.view.KeyEvent.KEYCODE_9) {
            return '0' + (keyCode - android.view.KeyEvent.KEYCODE_0);
        }
        if (keyCode == android.view.KeyEvent.KEYCODE_SPACE) return 32;
        if (keyCode == android.view.KeyEvent.KEYCODE_ENTER) return 10;
        if (keyCode == android.view.KeyEvent.KEYCODE_TAB) return 9;
        if (keyCode == android.view.KeyEvent.KEYCODE_DEL) return 8;
        if (keyCode == android.view.KeyEvent.KEYCODE_FORWARD_DEL) return 127;
        if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_LEFT) return 37;
        if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_RIGHT) return 39;
        if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_UP) return 38;
        if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_DOWN) return 40;
        if (keyCode >= android.view.KeyEvent.KEYCODE_F1 && keyCode <= android.view.KeyEvent.KEYCODE_F12) {
            return 112 + (keyCode - android.view.KeyEvent.KEYCODE_F1);
        }
        return -1;
    }

    @Override
    public boolean dispatchKeyEvent(android.view.KeyEvent event) {
        if (event != null && event.getAction() == android.view.KeyEvent.ACTION_DOWN
            && boardView != null && module != null) {
            int meta = event.getMetaState();
            boolean ctrl = (meta & (android.view.KeyEvent.META_CTRL_ON
                | android.view.KeyEvent.META_CTRL_LEFT_ON
                | android.view.KeyEvent.META_CTRL_RIGHT_ON)) != 0;
            boolean shift = (meta & (android.view.KeyEvent.META_SHIFT_ON
                | android.view.KeyEvent.META_SHIFT_LEFT_ON
                | android.view.KeyEvent.META_SHIFT_RIGHT_ON)) != 0;
            if (ctrl) {
                int kc = event.getKeyCode();
                if (kc == android.view.KeyEvent.KEYCODE_Z) {
                    if (shift) boardView.redo(); else boardView.undo();
                    return true;
                }
                if (kc == android.view.KeyEvent.KEYCODE_Y) {
                    boardView.redo();
                    return true;
                }
                if (kc == android.view.KeyEvent.KEYCODE_S) {
                    saveGameToLibrary();
                    return true;
                }
                if (kc == android.view.KeyEvent.KEYCODE_P) {
                    showPreferencesDialog();
                    return true;
                }
            }
            int awt = awtKeyCode(event.getKeyCode());
            if (awt > 0) {
                int mods = 0;
                if (shift) mods |= 64;
                if (ctrl) mods |= 128;
                if ((meta & (android.view.KeyEvent.META_ALT_ON
                    | android.view.KeyEvent.META_ALT_LEFT_ON
                    | android.view.KeyEvent.META_ALT_RIGHT_ON)) != 0) mods |= 512;
                String keyId = "C:" + awt + ":" + mods;
                if (handleModuleHotkey(keyId)) return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    private boolean handleModuleHotkey(String keyId) {
        if (keyId == null || keyId.isEmpty() || module == null || boardView == null) return false;
        for (final VmodModule.ToolbarDef td : module.toolbar) {
            String hk = td.buttonHotkey != null && !td.buttonHotkey.isEmpty() ? td.buttonHotkey : td.hotkey;
            if (hk != null && !hk.isEmpty()
                && keyId.equals(PieceDecoder.parseKeyId(hk))) {
                performToolbarAction(td);
                return true;
            }
        }
        for (final VmodModule.ChangePropertyButtonDef cb : module.changePropertyButtons) {
            if (cb != null && cb.hotkey != null && !cb.hotkey.isEmpty()
                && keyId.equals(PieceDecoder.parseKeyId(cb.hotkey))) {
                boardView.performChangePropertyButton(cb);
                return true;
            }
        }
        if (boardView.handleMapHotkey(keyId)) return true;
        final List<VASSAL.android.player.TurnTrackerModel> trackers = boardView.getTurnTrackers();
        for (int i = 0; i < trackers.size(); i++) {
            VASSAL.android.player.TurnTrackerModel tm = trackers.get(i);
            if (keyId.equals(PieceDecoder.parseKeyId(tm.nextHotkey))) {
                boardView.turnTrackerNext(i);
                return true;
            }
            if (keyId.equals(PieceDecoder.parseKeyId(tm.prevHotkey)) && !tm.fwdOnly) {
                boardView.turnTrackerPrev(i);
                return true;
            }
            if (keyId.equals(PieceDecoder.parseKeyId(tm.hotkey))) {
                showTurnTrackerDialog(i);
                return true;
            }
        }
        for (VmodModule.InventoryDef inv : module.inventories) {
            if (keyId.equals(PieceDecoder.parseKeyId(inv.hotkey))
                || keyId.equals(PieceDecoder.parseKeyId(inv.refreshHotkey))) {
                showInventoryDialog(inv);
                return true;
            }
        }
        for (VmodModule.MapDef md : module.maps) {
            for (VmodModule.MapButtonDef mb : md.mapButtons) {
                if (keyId.equals(PieceDecoder.parseKeyId(mb.hotkey))) {
                    handleMapButton(md, mb);
                    return true;
                }
            }
            for (int li = 0; li < md.losThreads.size(); li++) {
                VmodModule.LosThreadDef lt = md.losThreads.get(li);
                if (keyId.equals(PieceDecoder.parseKeyId(lt.hotkey))) {
                    boardView.toggleLosThread(md, li);
                    return true;
                }
            }
            for (VmodModule.MapShaderDef ms : md.mapShaders) {
                if (ms == null || ms.alwaysOn) continue;
                String hk = PieceDecoder.parseKeyId(ms.hotkey);
                if (!hk.isEmpty() && keyId.equals(hk)) {
                    boardView.toggleMapShader(ms, md);
                    return true;
                }
            }
            for (VmodModule.LayerControlDef lc : md.layerControls) {
                if (lc == null) continue;
                String hk = PieceDecoder.parseKeyId(lc.hotkey);
                if (!hk.isEmpty() && keyId.equals(hk)) {
                    boardView.handleLayerControl(md, lc);
                    return true;
                }
            }
            if (md.globalMap != null) {
                String hk = PieceDecoder.parseKeyId(md.globalMap.hotkey);
                if (!hk.isEmpty() && keyId.equals(hk)) {
                    showGlobalMapDialog(md);
                    return true;
                }
            }
        }
        VASSAL.android.player.ChessClockModel cc = boardView.getChessClock();
        if (cc != null) {
            if (keyId.equals(PieceDecoder.parseKeyId(cc.showHotkey))) {
                showChessClockDialog();
                return true;
            }
            if (keyId.equals(PieceDecoder.parseKeyId(cc.nextHotkey))) {
                boardView.chessClockStartNext();
                return true;
            }
            if (keyId.equals(PieceDecoder.parseKeyId(cc.pauseHotkey))) {
                boardView.chessClockStopAll();
                return true;
            }
            if (keyId.equals(PieceDecoder.parseKeyId(cc.startOpponentHotkey))) {
                boardView.chessClockStartOpponent();
                return true;
            }
            for (int i = 0; i < cc.clocks.size(); i++) {
                VASSAL.android.player.ChessClockModel.Clock k = cc.clocks.get(i);
                if (keyId.equals(PieceDecoder.parseKeyId(k.startHotkey))) {
                    boardView.chessClockStart(i);
                    return true;
                }
                if (keyId.equals(PieceDecoder.parseKeyId(k.stopHotkey))) {
                    boardView.chessClockStop(i);
                    return true;
                }
            }
        }
        int n = boardView.applyGlobalKey(keyId, "");
        return n > 0;
    }

    @Override
    public void onChessClockChanged() {
        runOnUiThread(this::refreshChessClockDialog);
    }

    private void refreshChessClockDialog() {
        if (boardView == null) return;
        VASSAL.android.player.ChessClockModel cc = boardView.getChessClock();
        if (cc == null) return;
        for (int i = 0; i < chessClockButtons.size() && i < cc.clocks.size(); i++) {
            Button b = chessClockButtons.get(i);
            VASSAL.android.player.ChessClockModel.Clock k = cc.clocks.get(i);
            if (b == null || k == null) continue;
            b.setText(cc.formatClock(k));
            if (k.ticking) {
                b.setBackgroundColor(k.tickingBackgroundColor);
                b.setTextColor(k.tockingFontColor);
            } else {
                b.setBackgroundColor(0xFFF0F0F0);
                b.setTextColor(VassalUi.TEXT_DARK);
            }
        }
    }

    private void showClockMenu(final int index) {
        if (boardView == null) return;
        final VASSAL.android.player.ChessClockModel cc = boardView.getChessClock();
        if (cc == null || index < 0 || index >= cc.clocks.size()) return;
        final List<String> items = new ArrayList<>();
        items.add("开始该计时");
        items.add("停止该计时");
        items.add("切换到下一台");
        if (cc.allowReset) items.add("重置计时");
        if (cc.clocks.size() == 2) items.add("开始对手计时");
        String[] arr = items.toArray(new String[0]);
        new VassalDialog.Builder(this)
            .setTitle(cc.clocks.get(index).side == null ? "棋钟" : cc.clocks.get(index).side)
            .setItems(arr, (d, which) -> {
                String act = arr[which];
                if ("开始该计时".equals(act)) boardView.chessClockStart(index);
                else if ("停止该计时".equals(act)) boardView.chessClockStop(index);
                else if ("切换到下一台".equals(act)) boardView.chessClockStartNext();
                else if ("重置计时".equals(act)) boardView.chessClockReset(index);
                else if ("开始对手计时".equals(act)) boardView.chessClockStartOpponent();
                refreshChessClockDialog();
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private void showChessClockDialog() {
        if (boardView == null) return;
        final VASSAL.android.player.ChessClockModel cc = boardView.getChessClock();
        if (cc == null) return;
        if (chessClockDialog != null) {
            chessClockDialog.dismiss();
            chessClockDialog = null;
        }
        chessClockButtons.clear();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(8), dp(14), dp(4));
        if (cc.description != null && !cc.description.isEmpty()) {
            TextView desc = new TextView(this);
            desc.setText(cc.description);
            desc.setTextColor(VassalUi.TEXT_MUTED);
            desc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            desc.setPadding(0, 0, 0, dp(6));
            box.addView(desc);
        }
        for (int i = 0; i < cc.clocks.size(); i++) {
            final int clockIndex = i;
            final VASSAL.android.player.ChessClockModel.Clock k = cc.clocks.get(i);
            Button b = new Button(this);
            VassalUi.styleButton(b, 16, this);
            b.setText(cc.formatClock(k));
            b.setTypeface(Typeface.DEFAULT_BOLD);
            b.setMinHeight(dp(52));
            b.setMinimumHeight(dp(52));
            b.setPadding(dp(10), dp(8), dp(10), dp(8));
            b.setOnClickListener(v -> {
                if (boardView != null) boardView.chessClockClick(clockIndex);
                refreshChessClockDialog();
            });
            b.setOnLongClickListener(v -> {
                showClockMenu(clockIndex);
                return true;
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, dp(3), 0, dp(3));
            box.addView(b, lp);
            chessClockButtons.add(b);
        }
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        Button next = mkToolbarButton(0, "下一台", v -> {
            if (boardView != null) boardView.chessClockStartNext();
            refreshChessClockDialog();
        });
        Button pause = mkToolbarButton(0, "全部暂停", v -> {
            if (boardView != null) boardView.chessClockStopAll();
            refreshChessClockDialog();
        });
        Button opp = mkToolbarButton(0, "对手计时", v -> {
            if (boardView != null) boardView.chessClockStartOpponent();
            refreshChessClockDialog();
        });
        actions.addView(next, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        actions.addView(pause, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        actions.addView(opp, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ap.setMargins(0, dp(6), 0, 0);
        box.addView(actions, ap);
        TextView hint = new TextView(this);
        hint.setText("点击时钟：切换计时 / 下一台；长按时钟：开始、停止、重置或对手计时");
        hint.setTextColor(VassalUi.TEXT_MUTED);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        hint.setPadding(0, dp(6), 0, 0);
        box.addView(hint);
        chessClockDialog = new VassalDialog.Builder(this)
            .setTitle(cc.name == null || cc.name.isEmpty() ? "棋钟" : cc.name)
            .setView(box)
            .setNegativeButton("关闭", null)
            .create();
        chessClockDialog.show();
        refreshChessClockDialog();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (chessClockTicker == null) {
            chessClockTicker = new Runnable() {
                @Override
                public void run() {
                    if (boardView != null) boardView.tickChessClocks(System.currentTimeMillis());
                    ui.postDelayed(this, 100);
                }
            };
        }
        ui.removeCallbacks(chessClockTicker);
        ui.postDelayed(chessClockTicker, 100);
    }

    @Override
    public void fireGlobalHotKey(String keyId) {
        if (module == null || keyId == null || keyId.isEmpty()) {
            return;
        }
        for (VmodModule.ToolbarDef td : module.toolbar) {
            if (td.buttonHotkey != null && !td.buttonHotkey.isEmpty()
                && keyId.equals(PieceDecoder.parseKeyId(td.buttonHotkey))) {
                performToolbarAction(td);
                return;
            }
        }
    }

    @Override
    public void onStateCommitted() {
        if (lan != null && lan.isConnected() && !applyingRemote && boardView != null) {
            lan.sendState(boardView.exportSyncState());
        }
        if (online != null && online.isConnected() && !applyingRemote && boardView != null) {
            String cmds = boardView.buildLocalOnlineCommands(online.getMyId());
            if (cmds != null && !cmds.isEmpty()) {
                String room = online.getCurrentRoom();
                if (room != null && !VassalOnlineClient.DEFAULT_ROOM.equals(room)) {
                    boolean sent = online.sendGameCommands(cmds);
                    Log.i(TAG, "online send diff len=" + cmds.length() + " sent=" + sent);
                }
            }
        }
    }

    @Override
    public void onVassalReport(String text) {
        if (online != null && online.isConnected() && !applyingRemote) {
            online.sendDisplayText(text);
        }
    }

    @Override
    public void onCustomOnlineCommand(String command) {
        if (online != null && online.isConnected()
            && command != null && !command.isEmpty()) {
            online.sendGameCommands(command);
        }
    }

    @Override
    public void onVassalDiceRoll(final String rollerId, final String rollerName, final String value) {
        final boolean self = online != null && online.isConnected()
            && online.getMyId() != null && online.getMyId().equals(rollerId);
        ui.post(() -> showDiceOverlay(rollerId, rollerName, value, self));
    }

    @Override
    public void onVassalRosterChanged() {
        ui.post(this::refreshOnlinePanel);
    }

    @Override
    public void onVassalPrivateChat(final String senderId, final String senderName, final String text) {
        ui.post(() -> {
            if (boardView == null) {
                return;
            }
            String who = senderName == null || senderName.isEmpty() ? senderId : senderName;
            boardView.addMessage("[私聊] " + who + " → 我: " + (text == null ? "" : text));
            refreshChat();
        });
    }

    @Override
    public void onVassalInvite(final String inviterName, final String inviterId, final String room) {
        ui.post(() -> {
            if (online == null || !online.isConnected() || room == null || room.isEmpty()) {
                if (boardView != null) {
                    boardView.addMessage("[系统] 收到 " + inviterName + " 的房间邀请：" + room);
                    refreshChat();
                }
                return;
            }
            final String who = inviterName == null || inviterName.isEmpty() ? inviterId : inviterName;
            new VassalDialog.Builder(this)
                .setTitle("房间邀请")
                .setMessage(who + "（" + inviterId + "）邀请你加入房间「" + room + "」")
                .setPositiveButton("进入房间", (d, w) -> {
                    online.joinRoom(room, inviterId);
                    if (boardView != null) {
                        boardView.addMessage("[系统] 已接受邀请，正在进入房间「" + room + "」…");
                        refreshChat();
                    }
                })
                .setNegativeButton("拒绝", null)
                .show();
        });
    }

    @Override
    public void onVassalSyncRequest(String requesterId, String requesterName) {
        if (online == null || !online.isConnected() || boardView == null || module == null) {
            return;
        }
        final VassalOnlineClient client = online;
        String restore = boardView.buildOnlineRestoreStream(client.getMyId(), currentPlayerName(), currentPlayerSide());
        if (restore == null || restore.isEmpty()) {
            return;
        }
        if (boardView != null) {
            boardView.addMessage("[系统] 正在向 " + (requesterName == null || requesterName.isEmpty() ? requesterId : requesterName)
                + " 发送局面同步（" + restore.length() + " 字节命令流）");
            refreshChat();
        }
        new Thread(() -> {
            try {
                client.sendPrivate(requesterId, restore);
            } catch (Throwable t) {
                Log.w(TAG, "send sync response failed", t);
            }
        }).start();
    }

    private String lanModuleKey() {
        if (module == null) {
            return "";
        }
        return (module.name == null ? "" : module.name) + "|"
            + (module.version == null ? "" : module.version) + "|"
            + (module.file == null ? 0 : module.file.length());
    }

    private String modulePrefKey() {
        return module == null || module.file == null ? "default"
            : Integer.toHexString(module.file.getAbsolutePath().hashCode());
    }

    private String currentPlayerName() {
        String n = getSharedPreferences("vassal", MODE_PRIVATE).getString("playerName", "玩家");
        return n == null || n.trim().isEmpty() ? "玩家" : n.trim();
    }

    private String currentPlayerSide() {
        return getSharedPreferences("vassal", MODE_PRIVATE)
            .getString("side_" + modulePrefKey(), "");
    }

    private void showLanMenu() {
        final boolean connected = lan != null && lan.isConnected();
        String[] items = connected
            ? new String[]{"断开联机（" + lan.getStatusText() + "）"}
            : new String[]{"创建房间（主机）", "加入房间（客户端）…"};
        new VassalDialog.Builder(this).setTitle("局域网联机").setItems(items, (d, which) -> {
            if (connected) {
                disconnectLan();
            } else if (which == 0) {
                startLanHost();
            } else {
                showJoinRoomDialog();
            }
        }).setNegativeButton("取消", null).show();
    }

    private void startLanHost() {
        if (module == null) {
            return;
        }
        if (lan != null) {
            lan.close();
        }
        final LanSession session = new LanSession();
        lan = session;
        session.host(LanSession.DEFAULT_PORT, lanModuleKey(), currentPlayerName(),
            currentPlayerSide(), lanListener());
        java.util.List<String> ips = LanSession.localIps();
        String ipText = ips.isEmpty() ? "请查看本机 WiFi IP" : String.join(", ", ips);
        boardView.addMessage("[系统] 联机房间已创建（端口 " + LanSession.DEFAULT_PORT
            + "），本机地址：" + ipText);
        refreshChat();
        Toast.makeText(this, "房间已创建，端口 " + LanSession.DEFAULT_PORT, Toast.LENGTH_LONG).show();
        ui.postDelayed(() -> {
            if (lan != null && lan.isConnected()) {
                lan.sendState(boardView.exportSyncState());
            }
        }, 250);
    }

    private void showJoinRoomDialog() {
        final android.widget.EditText edit = new android.widget.EditText(this);
        edit.setSingleLine(true);
        edit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        edit.setTextColor(VassalUi.TEXT_DARK);
        edit.setBackground(VassalUi.textFieldBg());
        edit.setPadding(dp(8), dp(6), dp(8), dp(6));
        String last = getSharedPreferences("vassal", MODE_PRIVATE)
            .getString("lanLastAddress", "192.168.1.100:5050");
        edit.setText(last);
        edit.setHint("主机IP:端口（默认 5050）");
        new VassalDialog.Builder(this)
            .setTitle("加入房间")
            .setMessage("输入主机在局域网中的 IP 与端口，例如 192.168.1.20:5050")
            .setView(edit)
            .setPositiveButton("连接", (d, w) -> {
                String raw = edit.getText().toString().trim();
                if (raw.isEmpty()) {
                    toast("请输入主机地址");
                    return;
                }
                getSharedPreferences("vassal", MODE_PRIVATE).edit()
                    .putString("lanLastAddress", raw).apply();
                String addr = raw;
                int port = LanSession.DEFAULT_PORT;
                int colon = raw.lastIndexOf(':');
                if (colon > 0 && colon < raw.length() - 1) {
                    addr = raw.substring(0, colon);
                    try {
                        port = Integer.parseInt(raw.substring(colon + 1).trim());
                    } catch (Exception ignored) {
                    }
                }
                startLanJoin(addr, port);
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private void startLanJoin(String host, int port) {
        if (module == null) {
            return;
        }
        if (lan != null) {
            lan.close();
        }
        LanSession session = new LanSession();
        lan = session;
        Toast.makeText(this, "正在连接 " + host + ":" + port + "…", Toast.LENGTH_SHORT).show();
        session.join(host, port, lanModuleKey(), currentPlayerName(), currentPlayerSide(), lanListener());
    }

    private LanSession.Listener lanListener() {
        return new LanSession.Listener() {
            @Override
            public void onState(final String json) {
                ui.post(() -> {
                    boolean prev = applyingRemote;
                    applyingRemote = true;
                    try {
                        if (boardView != null) {
                            boardView.applySyncState(json);
                            refreshChat();
                        }
                    } catch (Throwable t) {
                        Log.w(TAG, "apply remote state failed", t);
                    } finally {
                        applyingRemote = prev;
                    }
                });
            }

            @Override
            public void onChat(final String from, final String text) {
                ui.post(() -> {
                    if (boardView == null) {
                        return;
                    }
                    String[] dm = VassalNetCodec.parseDiceMarker(text);
                    if (dm != null) {
                        String stripped = VassalNetCodec.htmlToText(dm[0]);
                        if (!stripped.isEmpty()) {
                            boardView.addMessage(from + ": " + stripped);
                        }
                        showDiceOverlay(dm[1], dm[2], dm[3], false);
                        return;
                    }
                    if ("系统".equals(from)) {
                        boardView.addMessage("[系统] " + text);
                    } else {
                        boardView.addMessage(from + ": " + text);
                    }
                });
            }

            @Override
            public void onStatus(final String message, final boolean connected) {
                ui.post(() -> {
                    if (boardView != null) {
                        boardView.addMessage("[系统] 联机：" + message);
                        refreshChat();
                    }
                    toast(message);
                });
            }
        };
    }

    private void disconnectLan() {
        if (lan != null) {
            lan.close();
            lan = null;
        }
    }

    // ================= Original VASSAL Node online UI =================

    private String moduleNodeName() {
        if (module == null) return "";
        if (module.name != null && !module.name.trim().isEmpty()) return module.name.trim();
        return module.file == null ? "module" : module.file.getName();
    }

    private String moduleNodeVersion() {
        return module == null || module.version == null ? "" : module.version;
    }

    private String onlinePlayerId() {
        SharedPreferences prefs = getSharedPreferences("vassal", MODE_PRIVATE);
        String key = "onlinePlayerId_" + modulePrefKey();
        String id = prefs.getString(key, "");
        if (id == null || id.isEmpty()) {
            id = "and" + Long.toHexString(System.currentTimeMillis())
                + Integer.toHexString(new Random().nextInt(0xFFFF));
            prefs.edit().putString(key, id).apply();
        }
        return id;
    }

    private void showVassalOnlinePanel() {
        ensureOnlinePanel();
        if (onlinePanel == null) return;
        if (onlinePanel.getVisibility() == View.VISIBLE) {
            onlinePanel.setVisibility(View.GONE);
            if (boardView != null && boardView.getSelected() != null) {
                onSelectionChanged(boardView.getSelected());
            }
            return;
        }
        if (palettePanel != null) palettePanel.setVisibility(View.GONE);
        if (moduleWindowPanel != null) moduleWindowPanel.setVisibility(View.GONE);
        setActionBarVisible(false);
        onlinePanel.setVisibility(View.VISIBLE);
        layoutOnlinePanel();
        refreshOnlinePanel();
    }

    private void layoutOnlinePanel() {
        if (onlinePanel == null) return;
        int w = getResources().getDisplayMetrics().widthPixels;
        int h = getResources().getDisplayMetrics().heightPixels;
        if (w <= 0 || h <= 0) return;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) onlinePanel.getLayoutParams();
        if (lp == null) return;
        if (isLandscape()) {
            lp.width = Math.min(dp(640), (int) (w * 0.72f));
            lp.height = (int) (h * 0.92f);
        } else {
            lp.width = (int) (w * 0.94f);
            lp.height = (int) (h * 0.78f);
        }
        lp.gravity = Gravity.CENTER;
        lp.setMargins(dp(4), dp(4), dp(4), dp(4));
        onlinePanel.setLayoutParams(lp);
    }

    private TextView onlineSectionLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(VassalUi.TEXT_DARK);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(dp(8), dp(6), dp(8), dp(4));
        tv.setBackgroundColor(0xFFE4E9EF);
        return tv;
    }

    private TextView onlineSmallLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(VassalUi.TEXT_MUTED);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setPadding(0, 0, 0, dp(2));
        return tv;
    }

    private View onlineCardRow(String title, String subtitle, boolean selected, View.OnClickListener l) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setBackground(selected ? VassalUi.tabSelectedBg() : VassalUi.itemBg());
        row.setPadding(dp(10), dp(7), dp(10), dp(7));
        TextView t = new TextView(this);
        t.setText(title == null ? "" : title);
        t.setTextColor(selected ? VassalUi.ACCENT : VassalUi.TEXT_DARK);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView s = new TextView(this);
            s.setText(subtitle);
            s.setTextColor(VassalUi.TEXT_MUTED);
            s.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            s.setPadding(0, dp(2), 0, 0);
            row.addView(s, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        if (l != null) {
            row.setClickable(true);
            row.setOnClickListener(l);
        }
        return row;
    }

    private void addOnlineCard(LinearLayout parent, View card) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(3), dp(2), dp(3), dp(2));
        parent.addView(card, lp);
    }

    private Button onlineActionButton(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        VassalUi.styleButton(b, 12, this);
        b.setPadding(dp(6), dp(5), dp(6), dp(5));
        b.setMinHeight(dp(38));
        b.setMinimumHeight(dp(38));
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(dp(3), dp(2), dp(3), dp(2));
        b.setLayoutParams(lp);
        return b;
    }

    private void setOnlineButtonEnabled(Button b, boolean enabled) {
        if (b == null) return;
        b.setEnabled(enabled);
        b.setAlpha(enabled ? 1f : 0.45f);
    }

    private void hideOnlineKeyboard() {
        try {
            android.view.inputmethod.InputMethodManager imm =
                (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            View focus = getCurrentFocus();
            if (imm != null && focus != null) {
                imm.hideSoftInputFromWindow(focus.getWindowToken(), 0);
            }
        } catch (Throwable ignored) {
        }
    }

    private void createOnlineRoom() {
        if (online == null || !online.isConnected()) {
            toast("请先连接服务器");
            return;
        }
        String r = onlineRoomEdit == null ? "" : onlineRoomEdit.getText().toString().trim();
        if (r.isEmpty()) {
            toast("请输入新房间名");
            return;
        }
        hideOnlineKeyboard();
        online.joinRoom(r);
        if (onlineRoomEdit != null) onlineRoomEdit.setText("");
    }

    private EditText onlineEditText(String hint, String value) {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        e.setTextColor(VassalUi.TEXT_DARK);
        e.setBackground(VassalUi.textFieldBg());
        e.setPadding(dp(8), dp(6), dp(8), dp(6));
        e.setHint(hint);
        e.setHintTextColor(0xFF8A8A8A);
        e.setText(value == null ? "" : value);
        return e;
    }

    private void ensureOnlinePanel() {
        if (onlinePanel != null) return;
        onlinePanel = new FrameLayout(this);
        onlinePanel.setBackground(VassalUi.panelBg());
        onlinePanel.setElevation(dp(8));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(0xFFF3F3F3);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setBackground(VassalUi.tabStripBg());
        head.setPadding(dp(8), dp(2), dp(4), dp(2));
        TextView title = new TextView(this);
        title.setText("VASSAL 联机大厅");
        title.setTextColor(VassalUi.TEXT_DARK);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        title.setPadding(dp(4), dp(6), dp(8), dp(6));
        head.addView(title);
        View sp = new View(this);
        head.addView(sp, new LinearLayout.LayoutParams(0, 1, 1f));
        head.addView(mkSmallLink("关闭", v -> {
            onlinePanel.setVisibility(View.GONE);
            if (boardView != null && boardView.getSelected() != null) {
                onSelectionChanged(boardView.getSelected());
            }
        }));
        box.addView(head, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout statusBox = new LinearLayout(this);
        statusBox.setOrientation(LinearLayout.VERTICAL);
        statusBox.setPadding(dp(10), dp(7), dp(10), dp(7));
        statusBox.setBackgroundColor(0xFFF8FAFC);
        onlineStatusTitle = new TextView(this);
        onlineStatusTitle.setTextColor(VassalUi.TEXT_DARK);
        onlineStatusTitle.setTypeface(Typeface.DEFAULT_BOLD);
        onlineStatusTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        onlineStatusTitle.setText("● 未连接服务器");
        statusBox.addView(onlineStatusTitle, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        onlineStatusView = new TextView(this);
        onlineStatusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        onlineStatusView.setTextColor(VassalUi.TEXT_MUTED);
        onlineStatusView.setPadding(0, dp(3), 0, 0);
        onlineStatusView.setLineSpacing(dp(1), 1f);
        statusBox.addView(onlineStatusView, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(statusBox, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout connBox = new LinearLayout(this);
        connBox.setOrientation(LinearLayout.VERTICAL);
        connBox.setPadding(dp(8), dp(5), dp(8), dp(2));
        connBox.addView(onlineSmallLabel("服务器地址（官方默认 " + VassalOnlineClient.DEFAULT_HOST + ":"
            + VassalOnlineClient.DEFAULT_PORT + "）"), new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout connRow = new LinearLayout(this);
        connRow.setOrientation(LinearLayout.HORIZONTAL);
        connRow.setGravity(Gravity.CENTER_VERTICAL);
        String saved = getSharedPreferences("vassal", MODE_PRIVATE)
            .getString("onlineServer", VassalOnlineClient.DEFAULT_HOST + ":" + VassalOnlineClient.DEFAULT_PORT);
        onlineServerEdit = onlineEditText("服务器 host:port", saved);
        connRow.addView(onlineServerEdit, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        onlineConnectBtn = mkToolbarButton(0, "连接服务器", v -> toggleOnlineConnection());
        onlineConnectBtn.setMinHeight(dp(38));
        onlineConnectBtn.setMinimumHeight(dp(38));
        LinearLayout.LayoutParams connBtnLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        connBtnLp.setMargins(dp(6), 0, 0, 0);
        connRow.addView(onlineConnectBtn, connBtnLp);
        connBox.addView(connRow, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(connBox, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        onlineStepHint = new TextView(this);
        onlineStepHint.setTextColor(0xFF264D73);
        onlineStepHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        onlineStepHint.setBackgroundColor(0xFFEAF2FA);
        onlineStepHint.setPadding(dp(8), dp(5), dp(8), dp(5));
        onlineStepHint.setLineSpacing(dp(1), 1f);
        box.addView(onlineStepHint, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        onlineRoomsHeader = onlineSectionLabel("房间列表");
        box.addView(onlineRoomsHeader, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout newRow = new LinearLayout(this);
        newRow.setOrientation(LinearLayout.HORIZONTAL);
        newRow.setGravity(Gravity.CENTER_VERTICAL);
        newRow.setPadding(dp(6), dp(4), dp(6), dp(3));
        onlineRoomEdit = onlineEditText("新房间名称（例如：我的对局）", "");
        newRow.addView(onlineRoomEdit, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        onlineCreateBtn = mkToolbarButton(0, "创建并进入", v -> createOnlineRoom());
        onlineCreateBtn.setMinHeight(dp(38));
        onlineCreateBtn.setMinimumHeight(dp(38));
        LinearLayout.LayoutParams createLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        createLp.setMargins(dp(6), 0, 0, 0);
        newRow.addView(onlineCreateBtn, createLp);
        box.addView(newRow, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView rs = new ScrollView(this);
        rs.setBackgroundColor(0xFFFFFFFF);
        onlineRoomsList = new LinearLayout(this);
        onlineRoomsList.setOrientation(LinearLayout.VERTICAL);
        onlineRoomsList.setPadding(dp(3), dp(3), dp(3), dp(3));
        rs.addView(onlineRoomsList, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(rs, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 2.1f));

        onlinePlayersHeader = onlineSectionLabel("当前房间成员");
        box.addView(onlinePlayersHeader, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        ScrollView ps = new ScrollView(this);
        ps.setBackgroundColor(0xFFFFFFFF);
        onlinePlayersList = new LinearLayout(this);
        onlinePlayersList.setOrientation(LinearLayout.VERTICAL);
        onlinePlayersList.setPadding(dp(3), dp(3), dp(3), dp(3));
        ps.addView(onlinePlayersList, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(ps, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.3f));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setPadding(dp(4), dp(3), dp(4), dp(4));
        onlineReturnBtn = onlineActionButton("返回主大厅", v -> {
            if (online != null && online.isConnected()) online.joinMainRoom();
            else toast("尚未连接服务器");
        });
        bottom.addView(onlineReturnBtn);
        onlineInviteBtn = onlineActionButton("邀请玩家", v -> showInvitePlayersDialog());
        bottom.addView(onlineInviteBtn);
        onlineLockBtn = onlineActionButton("锁定房间", v -> {
            if (online != null && online.toggleRoomLock()) {
                toast("已发送房间锁定设置");
            } else {
                toast("只有游戏房间房主可以锁定/解锁");
            }
        });
        bottom.addView(onlineLockBtn);
        box.addView(bottom, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        onlinePanel.addView(box, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER);
        lp.setMargins(dp(4), dp(4), dp(4), dp(4));
        ViewGroup content = findViewById(android.R.id.content);
        if (content != null) {
            content.addView(onlinePanel, lp);
        } else {
            mapArea.addView(onlinePanel, lp);
        }
        onlinePanel.setVisibility(View.GONE);
    }

    private void refreshOnlinePanel() {
        if (onlinePanel == null) return;
        boolean conn = online != null && online.isConnected();
        String host = VassalOnlineClient.DEFAULT_HOST;
        int port = VassalOnlineClient.DEFAULT_PORT;
        if (online != null) {
            String h = online.getHost();
            if (h != null && !h.isEmpty()) host = h;
            int p = online.getPort();
            if (p > 0) port = p;
        }
        final String curRoom = conn ? online.getCurrentRoom() : null;
        final boolean inMainRoom = curRoom == null || VassalOnlineClient.DEFAULT_ROOM.equals(curRoom);
        final boolean ownerInGame = conn && curRoom != null && !VassalOnlineClient.DEFAULT_ROOM.equals(curRoom)
            && online.isRoomOwner(curRoom);

        if (onlineConnectBtn != null) {
            onlineConnectBtn.setText(conn ? "断开连接" : "连接服务器");
            onlineConnectBtn.setSelected(conn);
        }
        if (onlineServerEdit != null) {
            onlineServerEdit.setEnabled(!conn);
            onlineServerEdit.setAlpha(conn ? 0.65f : 1f);
        }
        if (onlineStatusTitle != null) {
            String t;
            int c;
            if (!conn) {
                t = "● 未连接服务器";
                c = 0xFF6B7280;
            } else if (curRoom == null) {
                t = "● 已连接 · 等待服务器响应";
                c = VassalUi.ACCENT;
            } else if (inMainRoom) {
                t = "● 已连接 · 主大厅（公共区）";
                c = 0xFF1B7F3A;
            } else {
                t = "● 已连接 · 游戏房间「" + curRoom + "」" + (ownerInGame ? "（你是房主）" : "");
                c = 0xFF1B7F3A;
            }
            onlineStatusTitle.setText(t);
            onlineStatusTitle.setTextColor(c);
        }
        if (onlineStatusView != null) {
            StringBuilder sb = new StringBuilder();
            sb.append("服务器：").append(host).append(":").append(port);
            if (!conn) {
                sb.append("\n尚未连接：点击右侧按钮连接服务器后再进入房间。");
            } else {
                String myName = online.getMyName();
                sb.append("\n我的昵称：").append(myName == null || myName.isEmpty() ? "玩家" : myName);
                if (curRoom != null) {
                    sb.append("  ·  当前房间：").append(inMainRoom ? "主大厅（公共区）" : curRoom);
                    if (!inMainRoom) {
                        String owner = online.getRoomOwnerName(curRoom);
                        if (owner != null && !owner.isEmpty()) sb.append("  ·  房主：").append(owner);
                    }
                }
            }
            onlineStatusView.setText(sb.toString());
        }
        if (onlineStepHint != null) {
            String hint;
            if (!conn) {
                hint = "操作步骤：① 连接服务器   ② 选择已有房间或创建新房间   ③ 进入游戏房间后开始联机对战";
            } else if (curRoom == null) {
                hint = "正在连接服务器，等待房间信息…";
            } else if (inMainRoom) {
                hint = "你正在主大厅：在下方选择已有房间进入，或输入名称创建自己的游戏房间。主大厅仅用于聊天与等待。";
            } else {
                hint = "你正在游戏房间" + (ownerInGame ? "（你是房主，可邀请玩家、锁定房间或踢人）" : "")
                    + "：房间内的棋子移动、抽牌和聊天会自动同步。";
            }
            onlineStepHint.setText(hint);
        }
        setOnlineButtonEnabled(onlineCreateBtn, conn);
        if (onlineRoomEdit != null) {
            onlineRoomEdit.setEnabled(conn);
            onlineRoomEdit.setAlpha(conn ? 1f : 0.6f);
        }
        setOnlineButtonEnabled(onlineReturnBtn, conn && !inMainRoom);
        setOnlineButtonEnabled(onlineInviteBtn, ownerInGame);
        setOnlineButtonEnabled(onlineLockBtn, ownerInGame);
        if (onlineLockBtn != null) {
            onlineLockBtn.setText(ownerInGame && online.isRoomLocked(curRoom) ? "解锁房间" : "锁定房间");
        }

        if (onlineRoomsList != null) {
            onlineRoomsList.removeAllViews();
            if (!conn) {
                if (onlineRoomsHeader != null) onlineRoomsHeader.setText("房间列表");
                addOnlineCard(onlineRoomsList, onlineCardRow("未连接服务器",
                    "连接后会在这里显示服务器上的房间列表。", false, null));
            } else {
                List<String> roomNames = new ArrayList<String>(online.getRoomNames());
                if (curRoom != null && roomNames.remove(curRoom)) roomNames.add(0, curRoom);
                if (onlineRoomsHeader != null) onlineRoomsHeader.setText("房间列表（" + roomNames.size() + "）");
                if (roomNames.isEmpty()) {
                    addOnlineCard(onlineRoomsList, onlineCardRow("还没有房间",
                        "输入上方名称创建第一个游戏房间。", false, null));
                }
                for (final String room : roomNames) {
                    int count = online.getPlayersInRoom(room).size();
                    boolean isCur = room.equals(curRoom);
                    boolean isLobby = VassalOnlineClient.DEFAULT_ROOM.equals(room);
                    String display = isLobby ? "主大厅（公共区）" : room;
                    String title = (isCur ? "● " : "○ ") + display + "  ·  " + count + " 人在线";
                    boolean locked = !isLobby && online.isRoomLocked(room);
                    if (locked) title += "  [已锁定]";
                    StringBuilder sub = new StringBuilder();
                    if (isCur) sub.append("当前所在  ·  ");
                    sub.append(isLobby ? "公共聊天大厅" : "游戏房间");
                    if (!isLobby) {
                        String owner = online.getRoomOwnerName(room);
                        if (owner != null && !owner.isEmpty()) sub.append("  ·  房主：").append(owner);
                        if (locked) sub.append("  ·  进入需房主ID密码");
                    }
                    if (!isCur) sub.append("  ·  点击进入");
                    addOnlineCard(onlineRoomsList, onlineCardRow(title, sub.toString(), isCur, v -> onOnlineRoomClicked(room)));
                }
            }
        }
        if (onlinePlayersList != null) {
            onlinePlayersList.removeAllViews();
            if (!conn) {
                if (onlinePlayersHeader != null) onlinePlayersHeader.setText("当前房间成员");
                addOnlineCard(onlinePlayersList, onlineCardRow("未连接服务器",
                    "连接后显示当前房间内的玩家。", false, null));
            } else if (curRoom == null) {
                if (onlinePlayersHeader != null) onlinePlayersHeader.setText("当前房间成员");
                addOnlineCard(onlinePlayersList, onlineCardRow("等待服务器…",
                    "正在获取当前房间信息。", false, null));
            } else {
                List<VassalNetCodec.NetPlayer> ps = online.getPlayersInRoom(curRoom);
                if (onlinePlayersHeader != null) {
                    onlinePlayersHeader.setText("当前房间成员（" + ps.size() + "）"
                        + (inMainRoom ? " · 主大厅" : ""));
                }
                if (ps.isEmpty()) {
                    addOnlineCard(onlinePlayersList, onlineCardRow("房间里还没有其他玩家",
                        inMainRoom ? "可等待其他玩家连接，或创建游戏房间开始对局。" : "可点击下方「邀请玩家」邀请其他人进入。", false, null));
                }
                String ownerId = online.getRoomOwnerId(curRoom);
                for (final VassalNetCodec.NetPlayer p : ps) {
                    boolean isMe = p.id != null && p.id.equals(online.getMyId());
                    String pname = p.name == null || p.name.isEmpty() ? "玩家" : p.name;
                    String title = pname;
                    if (isMe) title += "（我）";
                    if (!inMainRoom && p.id != null && p.id.equals(ownerId)) title += "  ★ 房主";
                    StringBuilder sub = new StringBuilder();
                    sub.append("阵营：");
                    String[] roster = boardView == null ? null : boardView.getOnlineRosterEntry(p.id);
                    String side = roster != null && roster.length > 1 && roster[1] != null ? roster[1] : "";
                    if (side.isEmpty()) sub.append("未声明");
                    else if ("<observer>".equals(side)) sub.append("观察者");
                    else sub.append(side);
                    if (p.client != null && !p.client.isEmpty()) sub.append("  ·  客户端：").append(p.client);
                    if (p.moduleVersion != null && !p.moduleVersion.isEmpty()) sub.append("  ·  模块 v").append(p.moduleVersion);
                    if (!isMe) sub.append("  ·  点击可私聊/管理");
                    addOnlineCard(onlinePlayersList, onlineCardRow(title, sub.toString(), isMe, v -> showOnlinePlayerActions(p)));
                }
            }
        }
    }

    private void onOnlineRoomClicked(final String room) {
        if (online == null || !online.isConnected()) {
            toast("请先连接服务器");
            return;
        }
        if (room.equals(online.getCurrentRoom())) {
            toast("已在房间：" + room);
            return;
        }
        if (online.isRoomLocked(room)) {
            final EditText edit = onlineEditText("房主玩家ID", online.getRoomOwnerId(room));
            new VassalDialog.Builder(this)
                .setTitle("进入锁定房间")
                .setMessage("房间「" + room + "」已锁定，请输入房主玩家ID作为密码")
                .setView(edit)
                .setPositiveButton("进入", (d, w) -> online.joinRoom(room, edit.getText().toString().trim()))
                .setNegativeButton("取消", null)
                .show();
        } else {
            online.joinRoom(room);
        }
    }

    private void announcePlayerToRoom() {
        if (online == null || !online.isConnected() || boardView == null || module == null) {
            return;
        }
        String room = online.getCurrentRoom();
        if (room == null || VassalOnlineClient.DEFAULT_ROOM.equals(room)) {
            return;
        }
        if (room.equals(onlineRosterAnnouncedRoom)) {
            return;
        }
        String myId = online.getMyId();
        String name = currentPlayerName();
        String side = currentPlayerSide();
        if (side == null || side.trim().isEmpty()) {
            side = "<observer>";
        }
        String cmd = VassalNetCodec.encodePlayerCommand(myId, name, side);
        if (online.sendGameCommands(cmd)) {
            boardView.setOnlineRosterEntry(myId, name, side);
            onlineRosterAnnouncedRoom = room;
        }
    }

    private void promptPrivateMessage(final VassalNetCodec.NetPlayer p) {
        if (p == null || online == null || !online.isConnected()) {
            return;
        }
        final EditText edit = onlineEditText("输入私聊消息", "");
        new VassalDialog.Builder(this)
            .setTitle("私聊给 " + p.name)
            .setView(edit)
            .setPositiveButton("发送", (d, w) -> {
                String text = edit.getText().toString().trim();
                if (text.isEmpty()) {
                    return;
                }
                if (online != null && online.isConnected() && online.sendPrivateChat(p.id, text)) {
                    if (boardView != null) {
                        boardView.addMessage("[私聊] 我 → " + p.name + ": " + text);
                        refreshChat();
                    }
                } else {
                    toast("私聊发送失败");
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private void showInvitePlayersDialog() {
        if (online == null || !online.isConnected()) {
            toast("尚未连接服务器");
            return;
        }
        final String room = online.getCurrentRoom();
        if (room == null || VassalOnlineClient.DEFAULT_ROOM.equals(room) || !online.isRoomOwner(room)) {
            toast("只有游戏房间房主可以邀请玩家");
            return;
        }
        final List<VassalNetCodec.NetPlayer> others = new ArrayList<>();
        for (VassalNetCodec.NetPlayer p : online.getAllPlayers()) {
            if (p == null || p.id == null || p.id.equals(online.getMyId())) {
                continue;
            }
            if (!room.equals(p.room)) {
                others.add(p);
            }
        }
        if (others.isEmpty()) {
            toast("没有其他房间的玩家可邀请");
            return;
        }
        String[] labels = new String[others.size()];
        for (int i = 0; i < others.size(); i++) {
            VassalNetCodec.NetPlayer p = others.get(i);
            labels[i] = p.name + "  (" + p.room + ")";
        }
        new VassalDialog.Builder(this)
            .setTitle("邀请玩家进入「" + room + "」")
            .setItems(labels, (d, which) -> {
                VassalNetCodec.NetPlayer p = others.get(which);
                if (online != null && online.invitePlayer(p.id, room)) {
                    if (boardView != null) {
                        boardView.addMessage("[系统] 已邀请 " + p.name + " 进入房间「" + room + "」");
                        refreshChat();
                    }
                } else {
                    toast("邀请发送失败");
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private void showOnlinePlayerActions(final VassalNetCodec.NetPlayer p) {
        if (p == null || online == null || !online.isConnected()) {
            return;
        }
        if (p.id != null && p.id.equals(online.getMyId())) {
            toast("这是你自己");
            return;
        }
        final String room = online.getCurrentRoom();
        boolean owner = room != null && !VassalOnlineClient.DEFAULT_ROOM.equals(room)
            && online.isRoomOwner(room);
        final List<String> actions = new ArrayList<>();
        actions.add("私聊消息");
        if (owner && room.equals(p.room)) {
            actions.add("踢出房间");
        }
        if (owner && p.room != null && !room.equals(p.room)) {
            actions.add("邀请进入当前房间");
        }
        final String[] arr = actions.toArray(new String[0]);
        new VassalDialog.Builder(this)
            .setTitle(p.name)
            .setItems(arr, (d, which) -> {
                String act = arr[which];
                if ("私聊消息".equals(act)) {
                    promptPrivateMessage(p);
                } else if ("踢出房间".equals(act)) {
                    if (online != null && online.kickPlayer(p.id)) {
                        if (boardView != null) {
                            boardView.addMessage("[系统] 已请求将 " + p.name + " 移出房间");
                            refreshChat();
                        }
                    } else {
                        toast("踢人失败（仅房主可操作）");
                    }
                } else if ("邀请进入当前房间".equals(act)) {
                    if (online != null && room != null && online.invitePlayer(p.id, room)) {
                        if (boardView != null) {
                            boardView.addMessage("[系统] 已邀请 " + p.name + " 进入房间「" + room + "」");
                            refreshChat();
                        }
                    } else {
                        toast("邀请发送失败");
                    }
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private void toggleOnlineConnection() {
        hideOnlineKeyboard();
        if (online != null && online.isConnected()) {
            disconnectVassalOnline();
            return;
        }
        if (module == null) {
            toast("模块尚未载入");
            return;
        }
        if (online != null) {
            online.close();
            online = null;
        }
        String raw = onlineServerEdit == null ? "" : onlineServerEdit.getText().toString().trim();
        if (raw.isEmpty()) {
            raw = VassalOnlineClient.DEFAULT_HOST + ":" + VassalOnlineClient.DEFAULT_PORT;
        }
        getSharedPreferences("vassal", MODE_PRIVATE).edit().putString("onlineServer", raw).apply();
        String host = raw;
        int port = VassalOnlineClient.DEFAULT_PORT;
        int colon = raw.lastIndexOf(':');
        if (colon > 0 && colon < raw.length() - 1) {
            host = raw.substring(0, colon).trim();
            try {
                port = Integer.parseInt(raw.substring(colon + 1).trim());
            } catch (Exception ignored) {
            }
        }
        if (host.isEmpty()) host = VassalOnlineClient.DEFAULT_HOST;
        final VassalOnlineClient client = new VassalOnlineClient();
        online = client;
        onlineRosterAnnouncedRoom = "";
        if (boardView != null) {
            boardView.setLocalPlayerId(onlinePlayerId());
            boardView.setLocalPlayer(currentPlayerName(), currentPlayerSide());
            boardView.prepareOnlineMode();
            boardView.addMessage("[系统] 正在连接 VASSAL 服务器 " + host + ":" + port + "…");
            refreshChat();
        }
        client.connect(host, port, moduleNodeName(), moduleNodeVersion(),
            onlinePlayerId(), currentPlayerName(), currentPlayerSide(), onlineListener(client));
        refreshOnlinePanel();
    }

    private void disconnectVassalOnline() {
        VassalOnlineClient c = online;
        online = null;
        onlineRosterAnnouncedRoom = "";
        if (c != null) c.disconnect();
        if (boardView != null) {
            boardView.setOnlineMode(false);
            boardView.addMessage("[系统] 已断开 VASSAL 联机");
            refreshChat();
        }
        refreshOnlinePanel();
    }

    private VassalOnlineClient.Listener onlineListener(final VassalOnlineClient client) {
        return new VassalOnlineClient.Listener() {
            @Override
            public void onStatus(final String message, final boolean connected) {
                ui.post(() -> {
                    if (online != client) return;
                    if (boardView != null) {
                        boardView.addMessage("[系统] 联机：" + message);
                        if (!connected) {
                            boardView.setOnlineMode(false);
                        } else if (!boardView.isOnlineMode()) {
                            boardView.prepareOnlineMode();
                        }
                        refreshChat();
                    }
                    if (connected) {
                        toast(message);
                    } else {
                        toast(message);
                    }
                    refreshOnlinePanel();
                });
            }

            @Override
            public void onLobbyUpdated() {
                ui.post(() -> {
                    if (online == client) refreshOnlinePanel();
                });
            }

            @Override
            public void onRoomChanged(final String room, final String ownerId, final String ownerName,
                                      final boolean isOwner, final boolean needSync) {
                ui.post(() -> {
                    if (online != client || boardView == null) return;
                    onlineJoinedRoom = room;
                    onlineRosterAnnouncedRoom = "";
                    if (VassalOnlineClient.DEFAULT_ROOM.equals(room)) {
                        if (!boardView.isOnlineMode()) boardView.prepareOnlineMode();
                        boardView.resetOnlineBaseline();
                        boardView.clearOnlineRoster();
                        boardView.addMessage("[系统] 已进入主房间（仅聊天；请点击房间进入同步对局）");
                    } else if (needSync) {
                        boardView.clearForOnlineSync();
                        boardView.addMessage("[系统] 已进入游戏房间「" + room + "」，等待房主 "
                            + (ownerName == null || ownerName.isEmpty() ? ownerId : ownerName) + " 发送局面同步…");
                    } else {
                        if (!boardView.isOnlineMode()) boardView.prepareOnlineMode();
                        else boardView.resetOnlineBaseline();
                        boardView.clearOnlineRoster();
                        boardView.addMessage("[系统] 已进入游戏房间「" + room + "」"
                            + (isOwner ? "（你是房主，其他玩家进入时会同步你的当前局面）" : ""));
                        ui.postDelayed(() -> announcePlayerToRoom(), 350);
                    }
                    refreshChat();
                    refreshOnlinePanel();
                });
            }

            @Override
            public void onCommand(final String stream) {
                ui.post(() -> {
                    if (online != client || boardView == null) return;
                    boolean hadRestore = stream != null
                        && (stream.indexOf("begin_save") >= 0 || stream.indexOf("end_save") >= 0);
                    boolean prev = applyingRemote;
                    applyingRemote = true;
                    try {
                        boardView.applyOnlineStream(stream);
                        refreshChat();
                    } catch (Throwable t) {
                        Log.w(TAG, "apply online command failed", t);
                    } finally {
                        applyingRemote = prev;
                    }
                    if (hadRestore) {
                        onlineRosterAnnouncedRoom = "";
                        ui.postDelayed(() -> announcePlayerToRoom(), 350);
                    }
                    refreshOnlinePanel();
                });
            }
        };
    }

    private void broadcastOnlineReport(String report) {
        if (online != null && online.isConnected() && !applyingRemote && report != null && !report.isEmpty()) {
            online.sendDisplayText(report);
        }
    }

    private int diceColorFor(String rollerId, boolean self) {
        if (self) {
            return DICE_SELF_COLOR;
        }
        int h = rollerId == null ? 0 : rollerId.hashCode();
        return DICE_OTHER_COLORS[(h & 0x7fffffff) % DICE_OTHER_COLORS.length];
    }

    private void ensureDiceOverlay() {
        if (diceOverlayLayer != null || mapArea == null) {
            return;
        }
        diceOverlayLayer = new FrameLayout(this);
        diceOverlayLayer.setClickable(false);
        diceOverlayLayer.setFocusable(false);
        diceOverlayLayer.setElevation(dp(16));
        diceStack = new LinearLayout(this);
        diceStack.setOrientation(LinearLayout.HORIZONTAL);
        diceStack.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams stackLp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        stackLp.topMargin = dp(10);
        diceOverlayLayer.addView(diceStack, stackLp);
        mapArea.addView(diceOverlayLayer,
            new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private View createDiceCard(final String rollerId, String rollerName, String value, boolean self) {
        int color = diceColorFor(rollerId, self);
        final LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(5), dp(3), dp(5), dp(4));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(10));
        bg.setStroke(dp(1), 0x55000000);
        card.setBackground(bg);
        card.setElevation(dp(10));
        card.setClickable(true);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        String who = rollerName == null || rollerName.trim().isEmpty()
            ? (self ? "我" : "对手") : rollerName.trim();
        TextView nameTv = new TextView(this);
        nameTv.setText((self ? "己方 · " : "对方 · ") + who);
        nameTv.setTextColor(0xFFFFFFFF);
        nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
        nameTv.setSingleLine(true);
        nameTv.setEllipsize(TextUtils.TruncateAt.END);
        top.addView(nameTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView close = new TextView(this);
        close.setText("×");
        close.setTextColor(0xFFFFFFFF);
        close.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        close.setGravity(Gravity.CENTER);
        close.setPadding(dp(4), 0, dp(2), 0);
        close.setMinWidth(dp(22));
        close.setMinHeight(dp(22));
        close.setClickable(true);
        close.setOnClickListener(v -> {
            card.animate().cancel();
            removeDiceCardNow(card);
        });
        top.addView(close, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(top, new LinearLayout.LayoutParams(dp(80), ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView num = new TextView(this);
        final String val = value == null || value.isEmpty() ? "?" : value;
        num.setText(val);
        num.setTextColor(0xFFFFFFFF);
        num.setTypeface(Typeface.DEFAULT_BOLD);
        num.setGravity(Gravity.CENTER);
        int len = val.length();
        num.setTextSize(TypedValue.COMPLEX_UNIT_SP, len <= 2 ? 28f : (len <= 4 ? 22f : 16f));
        num.setSingleLine(true);
        card.addView(num, new LinearLayout.LayoutParams(dp(80), dp(38)));

        final Runnable dismiss = new Runnable() {
            @Override
            public void run() {
                if (card.getParent() == null) {
                    return;
                }
                card.animate().alpha(0f).setDuration(250).withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        removeDiceCardNow(card);
                    }
                }).start();
            }
        };
        card.setTag(dismiss);
        ui.postDelayed(dismiss, DICE_OVERLAY_DURATION);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(4), 0, dp(4), 0);
        card.setLayoutParams(lp);
        return card;
    }

    private void removeDiceCardNow(View card) {
        if (card == null) {
            return;
        }
        Object tag = card.getTag();
        if (tag instanceof Runnable) {
            ui.removeCallbacks((Runnable) tag);
        }
        card.setTag(null);
        if (card.getParent() instanceof ViewGroup) {
            ((ViewGroup) card.getParent()).removeView(card);
        }
        diceCards.remove(card);
    }

    private void showDiceOverlay(String rollerId, String rollerName, String value, boolean self) {
        if (mapArea == null) {
            return;
        }
        ensureDiceOverlay();
        if (diceStack == null) {
            return;
        }
        View card = createDiceCard(rollerId, rollerName, value, self);
        diceCards.add(card);
        diceStack.addView(card, 0);
        while (diceCards.size() > 3) {
            View oldest = diceCards.get(0);
            if (oldest != null) {
                oldest.animate().cancel();
                removeDiceCardNow(oldest);
            } else {
                diceCards.remove(0);
            }
        }
        diceOverlayLayer.setVisibility(View.VISIBLE);
        diceOverlayLayer.bringToFront();
    }

    private void broadcastDiceReport(String report, String rollerId, String rollerName, String value) {
        if (report == null) {
            return;
        }
        String marker = VassalNetCodec.encodeDiceMarker(rollerId, rollerName, value);
        if (online != null && online.isConnected() && !applyingRemote) {
            online.sendDisplayText(report + marker);
        }
        if (lan != null && lan.isConnected() && !applyingRemote) {
            lan.sendChat(report + marker);
        }
    }

    private void dismissStartSetup() {
        if (startOverlay != null) {
            StartSetupScreen.dismiss(startOverlay);
            startOverlay = null;
        }
    }

    private void showStartSetupDialog() {
        if (module == null) {
            return;
        }
        dismissStartSetup();
        final SharedPreferences prefs = getSharedPreferences("vassal", MODE_PRIVATE);
        final String moduleKey = module.file == null ? "default"
            : Integer.toHexString(module.file.getAbsolutePath().hashCode());
        final String savedName = prefs.getString("playerName", "玩家");
        final String savedSide = prefs.getString("side_" + moduleKey, "");
        boolean hasAuto = boardView != null && boardView.hasAutosave();
        final FrameLayout overlay = StartSetupScreen.show(this, module, hasAuto, savedName, savedSide,
            new StartSetupScreen.Listener() {
                @Override
                public void onStart(String playerName, String side, int kind,
                                    VmodModule.PredefinedSetupDef setup, String label) {
                    prefs.edit().putString("playerName", playerName)
                        .putString("side_" + moduleKey, side).apply();
                    if (boardView != null) {
                        boardView.setLocalPlayer(playerName, side);
                        boardView.refreshBoardLayout();
                    }
                    dismissStartSetup();
                    String sideLabel = side.isEmpty() ? "" : (module.sideDisplayNames.containsKey(side)
                        ? module.displaySide(side) : StartSetupScreen.sideDisplayName(side));
                    String info = "[系统] 开始游戏：" + label + " · 玩家 " + playerName
                        + (side.isEmpty() ? "" : " · 阵营 " + sideLabel);
                    if (kind == StartSetupScreen.KIND_CONTINUE) {
                        refreshChat();
                        if (boardView != null) {
                            boardView.addMessage("[系统] 继续上次进度 · 玩家 " + playerName
                                + (side.isEmpty() ? "" : " · 阵营 " + sideLabel));
                        }
                        return;
                    }
                    if (kind == StartSetupScreen.KIND_PREDEF && setup != null
                        && setup.file != null && !setup.file.isEmpty() && setup.useFile) {
                        if (boardView != null) {
                            boardView.addMessage(info);
                        }
                        loadVsavFromModule(setup);
                        return;
                    }
                    if (boardView != null) {
                        // Heavy setup (decoding setup stacks and running startup
                        // Global Key Commands with BeanShell) runs off the UI
                        // thread so large modules cannot trigger an ANR.
                        final DeferredBoardListener dl = new DeferredBoardListener();
                        final String startupInfo = info;
                        boardView.setListener(dl);
                        boardView.setSuspendDraw(true);
                        showGameLoadingOverlay("正在初始化游戏…");
                        new Thread(() -> {
                            long t0 = android.os.SystemClock.uptimeMillis();
                            Throwable error = null;
                            try {
                                boardView.resetAll();
                                boardView.runStartupCommands();
                            } catch (Throwable t) {
                                error = t;
                                Log.e(TAG, "start game init failed", t);
                            }
                            final Throwable ferr = error;
                            long t1 = android.os.SystemClock.uptimeMillis();
                            Log.i(TAG, "onStart background init ms=" + (t1 - t0));
                            ui.post(() -> {
                                if (isFinishing() || isDestroyed()) return;
                                boardView.setListener(GameActivity.this);
                                applyGlobalOptionPrefs();
                                dl.flush();
                                boardView.setSuspendDraw(false);
                                hideGameLoadingOverlay();
                                refreshChat();
                                if (ferr != null) {
                                    toast("初始化游戏失败：" + ferr);
                                }
                                boardView.addMessage(startupInfo);
                                onSelectionChanged(boardView.getSelected());
                            });
                        }, "vassal-start-game").start();
                        return;
                    }
                    refreshChat();
                }

                @Override
                public void onLoadFile(String playerName, String side) {
                    prefs.edit().putString("playerName", playerName)
                        .putString("side_" + moduleKey, side).apply();
                    if (boardView != null) {
                        boardView.setLocalPlayer(playerName, side);
                    }
                    pickVsavFile();
                }

                @Override
                public void onCancel() {
                    finish();
                }
            });
        startOverlay = overlay;
        ViewGroup content = findViewById(android.R.id.content);
        if (content != null) {
            content.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
    }

    @Override
    public void onBackPressed() {
        if (onlinePanel != null && onlinePanel.getVisibility() == View.VISIBLE) {
            onlinePanel.setVisibility(View.GONE);
            if (boardView != null && boardView.getSelected() != null) {
                onSelectionChanged(boardView.getSelected());
            }
            return;
        }
        if (startOverlay != null) {
            finish();
            return;
        }
        super.onBackPressed();
    }

    private void showFileMenu() {
        List<String> items = new ArrayList<>();
        items.add("新游戏（重置当前地图棋子）");
        items.add("重置全部存档与全局属性");
        if (module != null && !module.predefinedSetups.isEmpty()) {
            items.add("预置开局…");
        }
        items.add("打开 .vsav 存档…");
        items.add("打开 .vlog 回放…");
        items.add("VASSAL 联机对战（官方服务器）…");
        items.add("局域网联机…");
        if (module != null) {
            items.add("保存到首页存档库");
            items.add("导出 .vsav 存档…");
        }
        items.add("导出日志/聊天记录…");
        items.add("退出");
        final String[] arr = items.toArray(new String[0]);
        new VassalDialog.Builder(this).setTitle("文件").setItems(arr, (d, which) -> {
            String sel = arr[which];
            if (sel.startsWith("新游戏")) {
                boardView.resetCurrentMap();
            } else if (sel.startsWith("重置全部")) {
                boardView.resetAll();
            } else if (sel.equals("预置开局…")) {
                showPredefinedSetups();
            } else if (sel.startsWith("打开 .vlog")) {
                pickVlogFile();
            } else if (sel.startsWith("打开 .vsav")) {
                pickVsavFile();
            } else if (sel.startsWith("VASSAL 联机")) {
                showVassalOnlinePanel();
            } else if (sel.startsWith("局域网联机")) {
                showLanMenu();
            } else if (sel.equals("保存到首页存档库")) {
                saveGameToLibrary();
            } else if (sel.startsWith("导出 .vsav")) {
                pickExportVsav();
            } else if (sel.startsWith("导出日志")) {
                pickExportLog();
            } else {
                finish();
            }
        }).setNegativeButton("取消", null).show();
    }

    private void showPredefinedSetups() {
        if (module == null || module.predefinedSetups.isEmpty()) {
            return;
        }
        List<VmodModule.PredefinedSetupDef> roots = new ArrayList<>();
        for (VmodModule.PredefinedSetupDef ps : module.predefinedSetups) {
            if (ps.name == null || ps.name.isEmpty()) continue;
            if (ps.parent == null) {
                roots.add(ps);
            }
        }
        if (roots.isEmpty()) {
            roots.addAll(module.predefinedSetups);
        }
        if (roots.isEmpty()) {
            toast("没有可用的预置开局");
            return;
        }
        showPredefinedMenu(roots, "预置开局");
    }

    private void showPredefinedMenu(final List<VmodModule.PredefinedSetupDef> items, String title) {
        if (items == null || items.isEmpty()) {
            toast("该菜单没有预置开局");
            return;
        }
        final List<VmodModule.PredefinedSetupDef> list = new ArrayList<>();
        for (VmodModule.PredefinedSetupDef ps : items) {
            if (ps != null && ps.name != null && !ps.name.isEmpty()) list.add(ps);
        }
        if (list.isEmpty()) {
            toast("该菜单没有预置开局");
            return;
        }
        String[] names = new String[list.size()];
        for (int i = 0; i < list.size(); i++) {
            VmodModule.PredefinedSetupDef ps = list.get(i);
            boolean submenu = ps.isMenu || !ps.children.isEmpty();
            if (submenu) {
                names[i] = "▶ " + ps.displayName();
            } else {
                names[i] = ps.displayName() + ((ps.file == null || ps.file.isEmpty()) ? "（初始空局）" : "");
            }
        }
        new VassalDialog.Builder(this).setTitle(title).setItems(names, (d, which) -> {
            VmodModule.PredefinedSetupDef ps = list.get(which);
            if (ps.isMenu || !ps.children.isEmpty()) {
                showPredefinedMenu(ps.children, ps.displayName());
            } else {
                launchPredefinedSetup(ps);
            }
        }).setNegativeButton("取消", null).show();
    }

    private void launchPredefinedSetup(VmodModule.PredefinedSetupDef ps) {
        if (ps == null) return;
        if (ps.file == null || ps.file.isEmpty()) {
            boardView.resetAll();
            refreshChat();
            toast("已重置为：" + ps.displayName());
            if (boardView != null) boardView.addMessage("[系统] 开始预置开局：" + ps.displayName() + "（空局）");
        } else if (!ps.useFile) {
            toast("该预置开局未启用文件：" + ps.file);
        } else {
            loadVsavFromModule(ps);
        }
    }

    private void loadVsavFromModule(final VmodModule.PredefinedSetupDef ps) {
        new Thread(() -> {
            try {
                byte[] data = module.readBytes(ps.file);
                if (data == null) {
                    Log.w(TAG, "predefined setup file missing: " + ps.file);
                    fallbackToDefaultSetup(ps.displayName(), "找不到预置文件：" + ps.file);
                    return;
                }
                final VsavLoader.Result res = VsavLoader.load(module, data);
                ui.post(() -> {
                    try {
                        if (res.loaded && boardView.loadExternalGame(res.piecesByMap, res.containers, res.turnStates, res.clockCommands, ps.displayName()) > 0) {
                            boardView.runStartupCommands();
                            if (res.skipped > 0) {
                                boardView.addLog("[系统] 预置开局中 " + res.skipped + " 个自定义/异常棋子已跳过，游戏可继续");
                            }
                            refreshChat();
                        } else {
                            Log.w(TAG, "predefined setup failed: " + res.error);
                            fallbackToDefaultSetup(ps.displayName(), res.error);
                        }
                    } catch (Throwable t) {
                        Log.e(TAG, "apply predefined setup failed", t);
                        fallbackToDefaultSetup(ps.displayName(), String.valueOf(t));
                    }
                });
            } catch (Throwable t) {
                Log.e(TAG, "read predefined setup failed", t);
                fallbackToDefaultSetup(ps.displayName(), String.valueOf(t));
            }
        }, "vassal-load-predef").start();
    }

    /** Safety net: never leave the player stuck when a custom/predefined setup fails. */
    private void fallbackToDefaultSetup(final String label, final String reason) {
        ui.post(() -> {
            if (isFinishing() || isDestroyed()) return;
            final String nm = label == null || label.isEmpty() ? "预置开局" : label;
            toast("「" + nm + "」加载失败，已回退到模块初始设置");
            boardView.addLog("[系统] 载入「" + nm + "」失败，已回退到模块初始设置"
                + (reason == null || reason.isEmpty() ? "" : "：" + reason));
            dismissStartSetup();
            final DeferredBoardListener dl = new DeferredBoardListener();
            boardView.setListener(dl);
            boardView.setSuspendDraw(true);
            showGameLoadingOverlay("正在载入模块初始设置…");
            new Thread(() -> {
                Throwable err = null;
                try {
                    boardView.resetAll();
                    boardView.runStartupCommands();
                } catch (Throwable t) {
                    err = t;
                    Log.w(TAG, "fallback default setup failed", t);
                }
                final Throwable ferr = err;
                ui.post(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    boardView.setListener(GameActivity.this);
                    applyGlobalOptionPrefs();
                    dl.flush();
                    boardView.setSuspendDraw(false);
                    hideGameLoadingOverlay();
                    refreshChat();
                    if (ferr != null) {
                        boardView.addLog("[系统] 默认初始设置部分失败，已跳过并进入游戏：" + ferr);
                        toast("默认初始设置部分失败，已跳过并进入游戏");
                    }
                    onSelectionChanged(boardView.getSelected());
                });
            }, "vassal-fallback-default").start();
        });
    }

    private void saveGameToLibrary() {
        if (module == null || boardView == null) {
            toast("模块尚未载入");
            return;
        }
        final byte[] bytes = boardView.exportVsav();
        if (bytes == null || bytes.length == 0) {
            toast("保存失败：无法生成存档数据");
            return;
        }
        final String rawName = module.name == null || module.name.isEmpty()
            ? (module.file == null ? "vassal" : module.file.getName()) : module.name;
        final String base = rawName.replaceAll("[\\\\/:*?\"<>|\\s]+", "_");
        final File dir = new File(getFilesDir(), "savedgames");
        if (!dir.exists()) dir.mkdirs();
        final String stamp = new java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US)
            .format(new java.util.Date());
        new Thread(() -> {
            try {
                File out = new File(dir, base + "_" + stamp + ".vsav");
                int n = 1;
                while (out.exists()) {
                    out = new File(dir, base + "_" + stamp + "_" + (n++) + ".vsav");
                }
                try (java.io.FileOutputStream fos = new java.io.FileOutputStream(out)) {
                    fos.write(bytes);
                }
                final String savedName = out.getName();
                ui.post(() -> {
                    toast("已保存到首页存档库：" + savedName);
                    if (boardView != null) {
                        boardView.addLog("[系统] 已保存到首页存档库：" + savedName);
                        refreshChat();
                    }
                });
            } catch (Throwable t) {
                ui.post(() -> toast("保存到存档库失败：" + t));
            }
        }).start();
    }

    private void pickVlogFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try {
            startActivityForResult(i, REQ_VLOG);
        } catch (Exception e) {
            toast("无法打开文件选择器：" + e);
        }
    }

    private void showReplayDialog() {
        final int remain = boardView.replayRemaining();
        final int total = boardView.replayTotal();
        if (remain <= 0) {
            toast("回放已到末尾");
            return;
        }
        new VassalDialog.Builder(this)
            .setTitle("VLOG 回放（剩余 " + remain + " / " + total + "）")
            .setMessage("单步执行下一条记录的命令，或一次播放全部剩余步骤。")
            .setPositiveButton("下一步", (d, w) -> {
                boardView.replayNext();
                refreshChat();
                if (boardView.replayRemaining() > 0) {
                    showReplayDialog();
                } else {
                    toast("回放完成");
                }
            })
            .setNeutralButton("全部播放", (d, w) -> {
                boardView.replayAll();
                refreshChat();
                toast("VLOG 回放完成");
            })
            .setNegativeButton("关闭", null)
            .show();
    }

    private void pickDeckSave(GPiece p) {
        deckIoPiece = p;
        VmodModule.DrawPileDef dp = boardView.getDeckConfig(p);
        String base = dp != null && dp.name != null && !dp.name.isEmpty() ? dp.name : "deck";
        base = base.replaceAll("[\\\\/:*?\"<>|]", "_");
        if (!base.toLowerCase().endsWith(".sav")) base += ".sav";
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TITLE, base);
        try {
            startActivityForResult(i, REQ_DECK_SAVE);
        } catch (Exception e) {
            toast("无法保存牌堆：" + e);
        }
    }

    private void pickDeckLoad(GPiece p) {
        deckIoPiece = p;
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try {
            startActivityForResult(i, REQ_DECK_LOAD);
        } catch (Exception e) {
            toast("无法打开牌堆文件：" + e);
        }
    }

    private void pickVsavFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try {
            startActivityForResult(i, REQ_VSAV);
        } catch (Exception e) {
            toast("无法打开文件选择器：" + e);
        }
    }

    private void pickExportVsav() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/octet-stream");
        String base = module != null && module.name != null && !module.name.isEmpty()
            ? module.name : (module != null && module.file != null ? module.file.getName() : "vassal");
        if (base.toLowerCase().endsWith(".vmod")) {
            base = base.substring(0, base.length() - 5);
        }
        StringBuilder sb = new StringBuilder();
        for (int ci = 0; ci < base.length(); ci++) {
            char ch = base.charAt(ci);
            if (Character.isWhitespace(ch) || "/:*?\"<>|".indexOf(ch) >= 0 || ch == (char) 92) {
                sb.append('_');
            } else {
                sb.append(ch);
            }
        }
        base = sb.toString();
        String stamp = android.text.format.DateFormat.format("yyyyMMdd_HHmm", System.currentTimeMillis()).toString();
        i.putExtra(Intent.EXTRA_TITLE, base + "_" + stamp + ".vsav");
        try {
            startActivityForResult(i, REQ_EXPORT);
        } catch (Exception e) {
            toast("无法打开保存位置选择器：" + e);
        }
    }

    private String safeExportBase() {
        String base = module != null && module.name != null && !module.name.isEmpty()
            ? module.name : (module != null && module.file != null ? module.file.getName() : "vassal");
        if (base.toLowerCase(java.util.Locale.ROOT).endsWith(".vmod")) base = base.substring(0, base.length() - 5);
        return base.replaceAll("[\\\\/:*?\"<>|\\s]+", "_");
    }

    private void handleMapButton(VmodModule.MapDef md, VmodModule.MapButtonDef mb) {
        if (boardView == null || md == null || mb == null) return;
        if ("MassKeyCommand".equals(mb.type)) executeMassKeyCommand(md, mb);
        else if ("TextSaver".equals(mb.type)) pickSaveMapText();
        else if ("ImageSaver".equals(mb.type)) pickSaveMapImage();
        else if ("PieceRecenterer".equals(mb.type)) boardView.recenterPiecesOnMap(md);
        else if ("MoveCameraButton".equals(mb.type)) {
            if (!boardView.moveCameraButton(md, mb)) toast("无法定位视角目标");
        }
    }

    private void executeMassKeyCommand(VmodModule.MapDef md, VmodModule.MapButtonDef mb) {
        if (boardView == null || md == null || mb == null) return;
        String keyId = PieceDecoder.parseKeyId(mb.keyCommand);
        if (keyId.isEmpty()) {
            toast("该地图命令未配置按键");
            return;
        }
        String filter = mb.filter == null ? "" : mb.filter.trim();
        if (mb.property != null && !mb.property.trim().isEmpty()
            && mb.propValue != null && !mb.propValue.trim().isEmpty()) {
            String cond = mb.property.trim() + " == " + mb.propValue.trim();
            filter = filter.isEmpty() ? cond : (filter + " && " + cond);
        }
        if (mb.condition != null && !mb.condition.trim().isEmpty()) {
            filter = filter.isEmpty() ? mb.condition.trim() : (filter + " && " + mb.condition.trim());
        }
        String mapName = mb.singleMap ? md.name : "";
        int count = boardView.applyGlobalKeyOnMap(keyId, filter, mapName, mb.target);
        String fmt = mb.reportFormat == null ? "" : mb.reportFormat;
        if (!fmt.trim().isEmpty()) {
            String report = fmt.replace("$count$", String.valueOf(count))
                .replace("$name$", mb.buttonText == null ? "" : mb.buttonText)
                .replace("$map$", md.name == null ? "" : md.name);
            report = boardView.formatWithGlobals(report);
            if (!report.isEmpty()) boardView.addMessage(report);
        } else if (count == 0) {
            toast("没有符合条件的棋子");
        }
        refreshChat();
    }

    private void pickSaveMapText() {
        if (boardView == null) return;
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TITLE, safeExportBase() + "_map.txt");
        try {
            startActivityForResult(i, REQ_SAVE_MAP_TEXT);
        } catch (Throwable t) {
            toast("无法打开保存位置选择器：" + t);
        }
    }

    private void pickSaveMapImage() {
        if (boardView == null) return;
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/png");
        i.putExtra(Intent.EXTRA_TITLE, safeExportBase() + "_map.png");
        try {
            startActivityForResult(i, REQ_SAVE_MAP_IMAGE);
        } catch (Throwable t) {
            toast("无法打开保存位置选择器：" + t);
        }
    }

    private void pickExportLog() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("text/plain");
        String base = module != null && module.name != null && !module.name.isEmpty()
            ? module.name : (module != null && module.file != null ? module.file.getName() : "vassal");
        if (base.toLowerCase().endsWith(".vmod")) {
            base = base.substring(0, base.length() - 5);
        }
        StringBuilder sb = new StringBuilder();
        for (int ci = 0; ci < base.length(); ci++) {
            char ch = base.charAt(ci);
            if (Character.isWhitespace(ch) || "/:*?\"<>|".indexOf(ch) >= 0 || ch == (char) 92) {
                sb.append('_');
            } else {
                sb.append(ch);
            }
        }
        base = sb.toString();
        String stamp = android.text.format.DateFormat.format("yyyyMMdd_HHmm", System.currentTimeMillis()).toString();
        i.putExtra(Intent.EXTRA_TITLE, base + "_" + stamp + ".txt");
        try {
            startActivityForResult(i, REQ_EXPORT_LOG);
        } catch (Exception e) {
            toast("无法打开保存位置选择器：" + e);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_EXPORT_EDITED_VMOD && resultCode == RESULT_OK && data != null && data.getData() != null) {
            finishEditedModuleExport(data.getData());
            return;
        }
        if (requestCode == REQ_EXPORT && resultCode == RESULT_OK && data != null && data.getData() != null) {
            final Uri uri = data.getData();
            new Thread(() -> {
                try {
                    byte[] bytes = boardView.exportVsav();
                    if (bytes == null || bytes.length == 0) {
                        ui.post(() -> toast("导出失败：无法生成存档数据"));
                        return;
                    }
                    try (java.io.OutputStream out = getContentResolver().openOutputStream(uri)) {
                        if (out == null) {
                            ui.post(() -> toast("无法写入目标文件"));
                            return;
                        }
                        out.write(bytes);
                        out.flush();
                    }
                    final int kb = Math.max(1, bytes.length / 1024);
                    ui.post(() -> toast("已导出 .vsav 存档（" + kb + " KB）"));
                } catch (Throwable t) {
                    ui.post(() -> toast("导出失败：" + t));
                }
            }).start();
        }
        if (requestCode == REQ_SAVE_MAP_TEXT && resultCode == RESULT_OK && data != null && data.getData() != null) {
            final Uri uri = data.getData();
            final String text = boardView == null ? "" : boardView.exportMapAsText();
            new Thread(() -> {
                try (java.io.OutputStream out = getContentResolver().openOutputStream(uri)) {
                    if (out == null) throw new java.io.IOException("无法写入目标文件");
                    out.write(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    out.flush();
                    ui.post(() -> toast("已保存地图文本"));
                } catch (Throwable t) {
                    ui.post(() -> toast("保存地图文本失败：" + t));
                }
            }).start();
            return;
        }
        if (requestCode == REQ_SAVE_MAP_IMAGE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            final Uri uri = data.getData();
            new Thread(() -> {
                try {
                    final Bitmap bmp = boardView == null ? null : boardView.exportMapBitmap();
                    if (bmp == null) throw new java.io.IOException("无法渲染地图");
                    try (java.io.OutputStream out = getContentResolver().openOutputStream(uri)) {
                        if (out == null) throw new java.io.IOException("无法写入目标文件");
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
                        out.flush();
                    }
                    final int w = bmp.getWidth(), h = bmp.getHeight();
                    bmp.recycle();
                    ui.post(() -> toast("已保存地图图片（" + w + "×" + h + "）"));
                } catch (Throwable t) {
                    ui.post(() -> toast("保存地图图片失败：" + t));
                }
            }).start();
            return;
        }
        if (requestCode == REQ_EXPORT_LOG && resultCode == RESULT_OK && data != null && data.getData() != null) {
            final Uri uri = data.getData();
            new Thread(() -> {
                try {
                    List<String> logs = boardView == null ? new ArrayList<String>() : boardView.getLogs();
                    StringBuilder sb = new StringBuilder();
                    for (String line : logs) {
                        sb.append(line == null ? "" : line).append((char) 10);
                    }
                    byte[] bytes = sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
                    try (java.io.OutputStream out = getContentResolver().openOutputStream(uri)) {
                        if (out == null) {
                            ui.post(() -> toast("无法写入日志文件"));
                            return;
                        }
                        out.write(bytes);
                    }
                    final int n = logs.size();
                    ui.post(() -> toast("已导出日志/聊天记录（" + n + " 行）"));
                } catch (Throwable t) {
                    ui.post(() -> toast("导出日志失败：" + t));
                }
            }).start();
        }
        if (requestCode == REQ_DECK_SAVE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            final Uri uri = data.getData();
            final GPiece p = deckIoPiece;
            new Thread(() -> {
                try {
                    String text = boardView.encodeDeckForSave(p);
                    try (java.io.OutputStream out = getContentResolver().openOutputStream(uri)) {
                        if (out == null) {
                            ui.post(() -> toast("无法写入牌堆文件"));
                            return;
                        }
                        out.write(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    }
                    int n = boardView.deckCardCount(p);
                    ui.post(() -> {
                        toast("牌堆已保存（" + n + " 张）");
                        if (boardView != null) boardView.addLog("[牌堆] 已保存牌堆（" + n + " 张）");
                        refreshChat();
                    });
                } catch (Throwable t) {
                    ui.post(() -> toast("保存牌堆失败：" + t));
                }
            }).start();
        }
        if (requestCode == REQ_DECK_LOAD && resultCode == RESULT_OK && data != null && data.getData() != null) {
            final Uri uri = data.getData();
            final GPiece p = deckIoPiece;
            new Thread(() -> {
                try (java.io.InputStream in = getContentResolver().openInputStream(uri)) {
                    if (in == null) {
                        ui.post(() -> toast("无法读取牌堆文件"));
                        return;
                    }
                    java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
                    final String text = new String(bos.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
                    ui.post(() -> {
                        boolean ok = boardView.loadDeckFromText(p, text);
                        if (!ok) toast("加载牌堆失败：不是有效的 VASSAL 牌堆存档");
                        refreshChat();
                    });
                } catch (Throwable t) {
                    ui.post(() -> toast("加载牌堆失败：" + t));
                }
            }).start();
        }
        if (requestCode == REQ_VLOG && resultCode == RESULT_OK && data != null && data.getData() != null) {
            final Uri uri = data.getData();
            new Thread(() -> {
                try (java.io.InputStream in = getContentResolver().openInputStream(uri)) {
                    if (in == null) {
                        ui.post(() -> toast("无法读取 VLOG 文件"));
                        return;
                    }
                    java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        bos.write(buf, 0, n);
                    }
                    final byte[] bytes = bos.toByteArray();
                    final VlogLoader.Result vr = VlogLoader.load(bytes);
                    final VsavLoader.Result res = VsavLoader.load(module, bytes);
                    final String name = uri.getLastPathSegment() == null ? "vlog" : uri.getLastPathSegment();
                    ui.post(() -> {
                        if (!vr.loaded) {
                            toast("读取 VLOG 失败：" + vr.error);
                            return;
                        }
                        dismissStartSetup();
                        if (res.loaded) {
                            boardView.loadExternalGame(res.piecesByMap, res.containers, res.turnStates, res.clockCommands, name);
                        }
                        int count = boardView.startVlogReplay(vr.replayCommands);
                        refreshChat();
                        boardView.addMessage("[系统] 已载入 VLOG 回放：" + name + "（" + count + " 条命令）");
                        refreshChat();
                        if (count > 0) {
                            showReplayDialog();
                        } else {
                            toast("VLOG 没有可回放的命令");
                        }
                    });
                } catch (Throwable t) {
                    ui.post(() -> toast("读取 VLOG 失败：" + t));
                }
            }).start();
        }
        if (requestCode == REQ_VSAV && resultCode == RESULT_OK && data != null && data.getData() != null) {
            final Uri uri = data.getData();
            new Thread(() -> {
                try (java.io.InputStream in = getContentResolver().openInputStream(uri)) {
                    if (in == null) {
                        ui.post(() -> toast("无法读取存档文件"));
                        return;
                    }
                    java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        bos.write(buf, 0, n);
                    }
                    final VsavLoader.Result res = VsavLoader.load(module, bos.toByteArray());
                    final String name = uri.getLastPathSegment() == null ? "vsav" : uri.getLastPathSegment();
                    ui.post(() -> {
                        if (res.loaded && boardView.loadExternalGame(res.piecesByMap, res.containers, res.turnStates, res.clockCommands, name) > 0) {
                            dismissStartSetup();
                            if (res.skipped > 0) {
                                boardView.addLog("[系统] 存档中 " + res.skipped + " 个自定义/异常棋子已跳过，游戏可继续");
                            }
                            refreshChat();
                        } else {
                            fallbackToDefaultSetup(name, res.error.isEmpty() ? "无棋子" : res.error);
                        }
                    });
                } catch (Throwable t) {
                    fallbackToDefaultSetup("存档", String.valueOf(t));
                }
            }).start();
        }
    }

    private void showToolsMenu() {
        boolean allowUnmask = getSharedPreferences("vassal", MODE_PRIVATE)
            .getBoolean("allowOpponentUnmask", false);
        String[] items = {"棋子面板", "适应窗口", "旋转屏幕", "清空聊天/日志",
            "允许对手揭示我的遮挡：" + (allowUnmask ? "开" : "关"), "缩放级别…",
            "偏好设置…", "日志管理器…", "事件日志（EventLog）…",
            "游戏状态（GameState）…", "刷新棋子（GameRefresher）", "模块编辑器（属性树）…"};
        new VassalDialog.Builder(this).setTitle("工具").setItems(items, (d, which) -> {
            if (which == 0) {
                if (palettePanel.getVisibility() != View.VISIBLE) {
                    togglePalette();
                }
            } else if (which == 1) {
                boardView.fitToScreen();
            } else if (which == 2) {
                toggleOrientation();
            } else if (which == 3) {
                boardView.getLogs().clear();
                refreshChat();
            } else if (which == 4) {
                boolean now = !allowUnmask;
                getSharedPreferences("vassal", MODE_PRIVATE).edit()
                    .putBoolean("allowOpponentUnmask", now).apply();
                applyUnmaskPreference(now);
                toast(now ? "已允许对手揭示我的遮挡" : "已禁止对手揭示我的遮挡");
            } else if (which == 5) {
                showZoomLevels();
            } else if (which == 6) {
                showPreferencesDialog();
            } else if (which == 7) {
                showLogManagerDialog();
            } else if (which == 8) {
                showEventLogDialog();
            } else if (which == 9) {
                showGameStateDialog();
            } else if (which == 10) {
                refreshPiecesFromModule();
            } else if (which == 11) {
                showModuleEditorDialog();
            }
        }).setNegativeButton("取消", null).show();
    }

    private void refreshPiecesFromModule() {
        if (boardView == null) {
            toast("模块尚未载入");
            return;
        }
        int[] r = boardView.refreshPiecesFromModule();
        refreshChat();
        toast("GameRefresher 已刷新 " + r[0] + " / " + r[1] + " 枚棋子");
    }

    private void showEventLogDialog() {
        if (boardView == null) return;
        final List<String> logs = new ArrayList<>(boardView.getLogs());
        StringBuilder sb = new StringBuilder();
        long t = System.currentTimeMillis();
        for (int i = 0; i < logs.size(); i++) {
            String line = logs.get(i) == null ? "" : logs.get(i);
            sb.append('[').append(i + 1).append("] ").append(line).append('\n');
        }
        TextView tv = new TextView(this);
        tv.setText(sb.length() == 0 ? "（事件日志为空）" : sb.toString());
        tv.setTextColor(VassalUi.TEXT_DARK);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setPadding(dp(10), dp(8), dp(10), dp(8));
        tv.setTextIsSelectable(true);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(0xFFFFFFFF);
        sv.addView(tv, new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        new VassalDialog.Builder(this)
            .setTitle("事件日志（EventLog · " + logs.size() + " 条）")
            .setView(sv)
            .setPositiveButton("导出日志…", (d, w) -> pickExportLog())
            .setNeutralButton("清空", (d, w) -> {
                boardView.getLogs().clear();
                refreshChat();
            })
            .setNegativeButton("关闭", null)
            .show();
    }

    private void showGameStateDialog() {
        if (module == null || boardView == null) {
            toast("模块尚未载入");
            return;
        }
        char nl = 10;
        StringBuilder sb = new StringBuilder();
        sb.append("模块：").append(module.displayName())
            .append("  v").append(module.version == null ? "" : module.version).append(nl);
        if (!module.displayDescription().isEmpty()) {
            sb.append("说明：").append(module.displayDescription()).append(nl);
        }
        sb.append("地图：").append(module.maps.size()).append("  棋子总数：")
            .append(boardView.allPiecesCount()).append("  容器：")
            .append(boardView.containerCount()).append(nl);
        for (VmodModule.MapDef md : module.maps) {
            sb.append("· ").append(md.displayName()).append("：").append(boardView.pieceCountForMap(md))
                .append(" 枚").append(md.privateMap ? "（私有）" : "").append(nl);
        }
        sb.append(nl).append("全局属性：").append(nl);
        Map<String, String> gp = boardView.getGlobalProperties();
        if (gp.isEmpty()) sb.append("  （无）").append(nl);
        else {
            for (Map.Entry<String, String> en : gp.entrySet()) {
                sb.append("  ").append(en.getKey()).append(" = ").append(en.getValue()).append(nl);
            }
        }
        List<VASSAL.android.player.TurnTrackerModel> tts = boardView.getTurnTrackers();
        if (!tts.isEmpty()) {
            sb.append(nl).append("回合记录器：").append(nl);
            for (VASSAL.android.player.TurnTrackerModel tm : tts) {
                sb.append("  ").append(tm.id == null || tm.id.isEmpty() ? tm.name : tm.id)
                    .append(" = ").append(tm.getTurnString()).append(nl);
            }
        }
        VASSAL.android.player.ChessClockModel cc = boardView.getChessClock();
        if (cc != null) {
            sb.append(nl).append("棋钟：").append(nl);
            for (VASSAL.android.player.ChessClockModel.Clock k : cc.clocks) {
                sb.append("  ").append(k.buttonText == null ? k.side : k.buttonText)
                    .append("：").append(cc.formatClock(k)).append(nl);
            }
        }
        String los = boardView.getLosStateSummary();
        if (los != null && !los.isEmpty()) {
            sb.append(nl).append("LOS：").append(los).append(nl);
        }
        sb.append(nl).append("撤销栈：").append(boardView.undoDepth())
            .append("  重做栈：").append(boardView.redoDepth()).append(nl);
        TextView tv = new TextView(this);
        tv.setText(sb.toString());
        tv.setTextColor(VassalUi.TEXT_DARK);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setPadding(dp(10), dp(8), dp(10), dp(8));
        tv.setTextIsSelectable(true);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(0xFFFFFFFF);
        sv.addView(tv, new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        new VassalDialog.Builder(this)
            .setTitle("游戏状态（GameState）")
            .setView(sv)
            .setPositiveButton("刷新棋子", (d, w) -> refreshPiecesFromModule())
            .setNeutralButton("事件日志", (d, w) -> showEventLogDialog())
            .setNegativeButton("关闭", null)
            .show();
    }

    // ------------------------------------------------------------------
    // Module editor (generic buildFile component tree / attribute editor)
    // ------------------------------------------------------------------

    private void showModuleEditorDialog() {
        if (module == null || module.file == null || !module.file.isFile()) {
            toast("模块尚未载入");
            return;
        }
        if (editorDoc == null) {
            try (java.util.zip.ZipFile z = new java.util.zip.ZipFile(module.file)) {
                java.util.zip.ZipEntry be = null;
                java.util.Enumeration<? extends java.util.zip.ZipEntry> en = z.entries();
                while (en.hasMoreElements()) {
                    java.util.zip.ZipEntry e = en.nextElement();
                    String n = e.getName().toLowerCase(java.util.Locale.ROOT);
                    if (n.equals("buildfile.xml") || n.equals("buildfile")) { be = e; break; }
                }
                if (be == null) {
                    toast("模块缺少 buildFile.xml");
                    return;
                }
                try (java.io.InputStream in = z.getInputStream(be)) {
                    DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
                    f.setExpandEntityReferences(false);
                    editorDoc = f.newDocumentBuilder().parse(in);
                }
            } catch (Throwable t) {
                toast("解析 buildFile 失败：" + t);
                return;
            }
        }
        showEditorElementList();
    }

    private void collectEditorElements(Node node, int depth, List<Element> out, List<String> labels) {
        if (node == null) return;
        if (node.getNodeType() == Node.ELEMENT_NODE) {
            Element el = (Element) node;
            String tag = el.getTagName();
            if (tag.contains("VASSAL.")) {
                String nm = firstEditorName(el);
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < Math.min(depth, 8); i++) sb.append("  ");
                int dot = tag.lastIndexOf('.');
                sb.append(dot >= 0 ? tag.substring(dot + 1) : tag);
                if (!nm.isEmpty()) {
                    if (nm.length() > 28) nm = nm.substring(0, 27) + "…";
                    sb.append(" · ").append(nm);
                }
                out.add(el);
                labels.add(sb.toString());
            }
            for (Node c = node.getFirstChild(); c != null; c = c.getNextSibling()) {
                collectEditorElements(c, depth + 1, out, labels);
            }
        }
    }

    private static String firstEditorName(Element el) {
        String[] attrs = {"mapName", "name", "entryName", "flareName", "chartName", "buttonText", "text", "title"};
        for (String a : attrs) {
            String v = el.getAttribute(a);
            if (v != null && !v.isEmpty()) return v;
        }
        return "";
    }

    private void showEditorElementList() {
        final List<Element> elements = new ArrayList<>();
        final List<String> labels = new ArrayList<>();
        collectEditorElements(editorDoc.getDocumentElement(), 0, elements, labels);
        if (elements.isEmpty()) {
            toast("没有可编辑的组件");
            return;
        }
        new VassalDialog.Builder(this)
            .setTitle("模块编辑器（" + elements.size() + " 个组件）")
            .setItems(labels.toArray(new String[0]), (d, which) -> {
                if (which >= 0 && which < elements.size()) {
                    showEditorAttributeDialog(elements.get(which));
                }
            })
            .setNeutralButton("导出 .vmod…", (d, w) -> exportEditedModule())
            .setNegativeButton("关闭", null)
            .show();
    }

    private void showEditorAttributeDialog(final Element el) {
        String tag = el.getTagName();
        NamedNodeMap attrs = el.getAttributes();
        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(10), dp(8), dp(10), dp(8));
        sv.addView(box);
        TextView header = new TextView(this);
        header.setText(tag);
        header.setTextColor(VassalUi.ACCENT);
        header.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        box.addView(header);
        final List<String> keys = new ArrayList<>();
        final List<EditText> edits = new ArrayList<>();
        for (int i = 0; i < attrs.getLength(); i++) {
            Node n = attrs.item(i);
            if (!(n instanceof Attr)) continue;
            Attr a = (Attr) n;
            String name = a.getName();
            if (name == null || name.startsWith("xmlns")) continue;
            TextView lbl = new TextView(this);
            lbl.setText(name);
            lbl.setTextColor(VassalUi.TEXT_MUTED);
            lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            lbl.setPadding(0, dp(5), 0, 0);
            box.addView(lbl);
            EditText ed = new EditText(this);
            ed.setText(a.getValue() == null ? "" : a.getValue());
            ed.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            ed.setTextColor(VassalUi.TEXT_DARK);
            ed.setBackground(VassalUi.textFieldBg());
            ed.setPadding(dp(6), dp(4), dp(6), dp(4));
            box.addView(ed, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            keys.add(name);
            edits.add(ed);
        }
        if (keys.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("该组件没有可编辑的 XML 属性（文本内容请通过子组件编辑）。");
            empty.setTextColor(VassalUi.TEXT_DARK);
            empty.setPadding(0, dp(8), 0, dp(4));
            box.addView(empty);
        }
        new VassalDialog.Builder(this)
            .setTitle("组件属性 · " + firstEditorName(el))
            .setView(sv)
            .setPositiveButton("应用", (d, w) -> {
                for (int i = 0; i < keys.size(); i++) {
                    el.setAttribute(keys.get(i), edits.get(i).getText().toString());
                }
                toast("属性已修改（导出 .vmod 后生效）");
                showModuleEditorDialog();
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private void exportEditedModule() {
        if (editorDoc == null || module == null || module.file == null) return;
        try {
            TransformerFactory tf = TransformerFactory.newInstance();
            Transformer tr = tf.newTransformer();
            tr.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
            tr.setOutputProperty(OutputKeys.INDENT, "no");
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            tr.transform(new DOMSource(editorDoc), new StreamResult(bos));
            pendingEditedBuildFile = bos.toByteArray();
        } catch (Throwable t) {
            toast("序列化 buildFile 失败：" + t);
            return;
        }
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/octet-stream");
        String base = module.name == null || module.name.isEmpty()
            ? (module.file == null ? "module" : module.file.getName()) : module.name;
        base = base.replaceAll("[\\\\/:*?\"<>|\\s]+", "_");
        if (base.toLowerCase(java.util.Locale.ROOT).endsWith(".vmod")) {
            base = base.substring(0, base.length() - 5);
        }
        i.putExtra(Intent.EXTRA_TITLE, base + "_edited.vmod");
        try {
            startActivityForResult(i, REQ_EXPORT_EDITED_VMOD);
        } catch (Throwable t) {
            toast("无法打开保存位置选择器：" + t);
        }
    }

    private void finishEditedModuleExport(final Uri uri) {
        final File src = module == null ? null : module.file;
        final byte[] build = pendingEditedBuildFile;
        if (src == null || !src.isFile() || build == null) {
            toast("导出失败：没有可写出的修改");
            return;
        }
        toast("正在导出修改后的模块…");
        new Thread(() -> {
            try (java.util.zip.ZipFile z = new java.util.zip.ZipFile(src);
                 java.io.OutputStream out = getContentResolver().openOutputStream(uri)) {
                if (out == null) {
                    ui.post(() -> toast("无法写入目标文件"));
                    return;
                }
                java.util.zip.ZipOutputStream zos = new java.util.zip.ZipOutputStream(out);
                boolean wroteBuild = false;
                java.util.Enumeration<? extends java.util.zip.ZipEntry> en = z.entries();
                byte[] buf = new byte[65536];
                while (en.hasMoreElements()) {
                    java.util.zip.ZipEntry e = en.nextElement();
                    String name = e.getName();
                    String lower = name.toLowerCase(java.util.Locale.ROOT);
                    boolean isBuild = lower.equals("buildfile.xml") || lower.equals("buildfile");
                    if (isBuild) {
                        if (wroteBuild) continue;
                        wroteBuild = true;
                        zos.putNextEntry(new java.util.zip.ZipEntry(name));
                        zos.write(build);
                        zos.closeEntry();
                    } else {
                        zos.putNextEntry(new java.util.zip.ZipEntry(name));
                        if (!e.isDirectory()) {
                            try (java.io.InputStream in = z.getInputStream(e)) {
                                int n;
                                while ((n = in.read(buf)) > 0) zos.write(buf, 0, n);
                            }
                        }
                        zos.closeEntry();
                    }
                }
                if (!wroteBuild) {
                    zos.putNextEntry(new java.util.zip.ZipEntry("buildFile.xml"));
                    zos.write(build);
                    zos.closeEntry();
                }
                zos.finish();
                zos.flush();
                ui.post(() -> toast("已导出修改后的 .vmod"));
            } catch (Throwable t) {
                ui.post(() -> toast("导出修改后的模块失败：" + t));
            }
        }).start();
    }

    private void showPreferencesDialog() {
        if (module == null) {
            toast("模块尚未载入");
            return;
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), dp(4));
        TextView nameLabel = new TextView(this);
        nameLabel.setText("玩家姓名");
        nameLabel.setTextColor(VassalUi.TEXT_MUTED);
        nameLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        box.addView(nameLabel);
        final EditText nameEdit = onlineEditText("玩家姓名", currentPlayerName());
        box.addView(nameEdit, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView sideLabel = new TextView(this);
        String sidesText = "";
        if (module.sides != null && !module.sides.isEmpty()) {
            List<String> sideLabels = new ArrayList<>();
            for (String s : module.sides) sideLabels.add(module.displaySide(s));
            sidesText = "（当前模块阵营：" + TextUtils.join(" / ", sideLabels) + "）";
        }
        sideLabel.setText("当前阵营 " + sidesText);
        sideLabel.setTextColor(VassalUi.TEXT_MUTED);
        sideLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        sideLabel.setPadding(0, dp(6), 0, 0);
        box.addView(sideLabel);
        final EditText sideEdit = onlineEditText("阵营（可选）", currentPlayerSide());
        box.addView(sideEdit, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        final SharedPreferences prefs = getSharedPreferences("vassal", MODE_PRIVATE);
        final android.widget.CheckBox unmaskBox = new android.widget.CheckBox(this);
        VassalUi.styleCheckBox(unmaskBox);
        boolean allow = prefs.getBoolean("allowOpponentUnmask", false);
        unmaskBox.setText("允许对手揭示我的遮挡");
        unmaskBox.setChecked(allow);
        unmaskBox.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        unmaskBox.setTextColor(VassalUi.TEXT_DARK);
        unmaskBox.setPadding(0, dp(6), 0, 0);
        if (!"Use Preferences Setting".equals(module.nonOwnerUnmaskableMode)) {
            unmaskBox.setEnabled(false);
            unmaskBox.setChecked("Always".equals(module.nonOwnerUnmaskableMode));
        }
        box.addView(unmaskBox);

        final android.widget.CheckBox markBox = prefCheckBox("显示移动标记（markMoved）",
            prefs.getBoolean("showMarkMoved", true), module.showMarkMovedMode);
        box.addView(markBox);
        final android.widget.CheckBox autoReportBox = prefCheckBox("自动报告棋子移动",
            prefs.getBoolean("autoReport", true), module.autoReportMode);
        box.addView(autoReportBox);
        final android.widget.CheckBox trailsBox = prefCheckBox("SendToLocation 生成移动轨迹",
            prefs.getBoolean("sendToLocationMoveTrails", false), module.sendToLocationMoveTrailsMode);
        box.addView(trailsBox);
        final android.widget.CheckBox htmlBox = prefCheckBox("聊天/日志支持 HTML",
            prefs.getBoolean("chatterHTML", false), module.chatterHtmlSupportMode);
        box.addView(htmlBox);
        final android.widget.CheckBox soundMuteBox = prefCheckBox("静音全部音效",
            prefs.getBoolean("soundGlobalMute", false), module.soundGlobalMuteMode);
        box.addView(soundMuteBox);
        final android.widget.CheckBox wakeupMuteBox = prefCheckBox("静音 Wakeup 音效",
            prefs.getBoolean("soundWakeupMute", false), module.soundWakeupMuteMode);
        box.addView(wakeupMuteBox);

        // Designer-defined module preferences (VASSAL.preferences.*Preference).
        final List<VmodModule.ModulePrefDef> modPrefs = new ArrayList<>();
        final List<View> modPrefInputs = new ArrayList<>();
        if (!module.modulePrefs.isEmpty()) {
            TextView sec = new TextView(this);
            sec.setText("模块偏好");
            sec.setTextColor(VassalUi.ACCENT);
            sec.setTypeface(Typeface.DEFAULT_BOLD);
            sec.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            sec.setPadding(0, dp(10), 0, dp(2));
            box.addView(sec);
            for (VmodModule.ModulePrefDef p : module.modulePrefs) {
                if (p == null || p.name.isEmpty()) continue;
                String key = "modpref_" + modulePrefKey() + "_" + p.name;
                String cur = module.globalProperties.get(p.name);
                if (cur == null) cur = p.defaultValue == null ? "" : p.defaultValue;
                String stored = prefs.getString(key, null);
                if (stored != null) cur = stored;
                String label = p.desc == null || p.desc.isEmpty() ? p.name : p.desc;
                if (p.tab != null && !p.tab.isEmpty() && !p.tab.equals(module.name)) {
                    label = "[" + p.tab + "] " + label;
                }
                if ("BooleanPreference".equals(p.type)) {
                    android.widget.CheckBox cb = prefCheckBox(label, "true".equalsIgnoreCase(cur),
                        "Use Preferences Setting");
                    box.addView(cb);
                    modPrefInputs.add(cb);
                } else if ("EnumPreference".equals(p.type) && !p.options.isEmpty()) {
                    TextView lbl = new TextView(this);
                    lbl.setText(label);
                    lbl.setTextColor(VassalUi.TEXT_DARK);
                    lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                    lbl.setPadding(0, dp(5), 0, 0);
                    box.addView(lbl);
                    android.widget.Spinner sp = new android.widget.Spinner(this);
                    android.widget.ArrayAdapter<String> ad = new android.widget.ArrayAdapter<>(
                        this, android.R.layout.simple_spinner_item, p.options);
                    ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                    sp.setAdapter(ad);
                    int idx = p.options.indexOf(cur);
                    if (idx >= 0) sp.setSelection(idx);
                    box.addView(sp, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                    modPrefInputs.add(sp);
                } else {
                    TextView lbl = new TextView(this);
                    lbl.setText(label);
                    lbl.setTextColor(VassalUi.TEXT_DARK);
                    lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                    lbl.setPadding(0, dp(5), 0, 0);
                    box.addView(lbl);
                    EditText et = onlineEditText(p.name, cur);
                    if ("IntegerPreference".equals(p.type) || "DoublePreference".equals(p.type)) {
                        et.setInputType(android.text.InputType.TYPE_CLASS_NUMBER
                            | android.text.InputType.TYPE_NUMBER_FLAG_SIGNED
                            | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
                    }
                    box.addView(et, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                    modPrefInputs.add(et);
                }
                modPrefs.add(p);
            }
        }
        ScrollView prefScroll = new ScrollView(this);
        prefScroll.setFillViewport(false);
        prefScroll.addView(box, new ScrollView.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        new VassalDialog.Builder(this)
            .setTitle("偏好设置")
            .setView(prefScroll)
            .setPositiveButton("保存", (d, w) -> {
                String nm = nameEdit.getText().toString().trim();
                if (nm.isEmpty()) nm = "玩家";
                String sd = sideEdit.getText().toString().trim();
                SharedPreferences sp = getSharedPreferences("vassal", MODE_PRIVATE);
                SharedPreferences.Editor ed = sp.edit();
                ed.putString("playerName", nm);
                ed.putString("side_" + modulePrefKey(), sd);
                ed.putBoolean("allowOpponentUnmask", unmaskBox.isChecked());
                ed.putBoolean("showMarkMoved", markBox.isChecked());
                ed.putBoolean("autoReport", autoReportBox.isChecked());
                ed.putBoolean("sendToLocationMoveTrails", trailsBox.isChecked());
                ed.putBoolean("chatterHTML", htmlBox.isChecked());
                ed.putBoolean("soundGlobalMute", soundMuteBox.isChecked());
                ed.putBoolean("soundWakeupMute", wakeupMuteBox.isChecked());
                for (int i = 0; i < modPrefs.size() && i < modPrefInputs.size(); i++) {
                    VmodModule.ModulePrefDef p = modPrefs.get(i);
                    View in = modPrefInputs.get(i);
                    String val;
                    if (in instanceof android.widget.CheckBox) {
                        val = ((android.widget.CheckBox) in).isChecked() ? "true" : "false";
                    } else if (in instanceof android.widget.Spinner) {
                        Object sel = ((android.widget.Spinner) in).getSelectedItem();
                        val = sel == null ? "" : sel.toString();
                    } else if (in instanceof EditText) {
                        val = ((EditText) in).getText().toString();
                    } else {
                        val = "";
                    }
                    ed.putString("modpref_" + modulePrefKey() + "_" + p.name, val);
                    if (boardView != null) boardView.setGlobalPropertyDirect(p.name, val);
                }
                ed.apply();
                if (boardView != null) boardView.setLocalPlayer(nm, sd);
                applyGlobalOptionPrefs();
                refreshPrivateMapButtons();
                refreshChat();
                toast("偏好设置已保存");
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private android.widget.CheckBox prefCheckBox(String text, boolean checked, String moduleMode) {
        android.widget.CheckBox cb = new android.widget.CheckBox(this);
        VassalUi.styleCheckBox(cb);
        cb.setText(text);
        cb.setChecked(checked);
        cb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        cb.setTextColor(VassalUi.TEXT_DARK);
        cb.setPadding(0, dp(2), 0, 0);
        if (!"Use Preferences Setting".equals(moduleMode)) {
            cb.setEnabled(false);
            cb.setChecked("Always".equals(moduleMode));
        }
        return cb;
    }

    private void showLogManagerDialog() {
        if (boardView == null) return;
        final List<String> logs = new ArrayList<>(boardView.getLogs());
        StringBuilder sb = new StringBuilder();
        for (String line : logs) {
            if (line != null) sb.append(line).append('\n');
        }
        TextView view = new TextView(this);
        view.setText(sb.length() == 0 ? "（日志为空）" : sb.toString());
        view.setTextColor(VassalUi.TEXT_DARK);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        view.setPadding(dp(10), dp(8), dp(10), dp(8));
        view.setTextIsSelectable(true);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(0xFFFFFFFF);
        sv.addView(view, new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(280));
        new VassalDialog.Builder(this)
            .setTitle("日志管理器（" + logs.size() + " 条）")
            .setView(sv)
            .setPositiveButton("导出日志…", (d, w) -> pickExportLog())
            .setNeutralButton("清空", (d, w) -> {
                boardView.getLogs().clear();
                refreshChat();
            })
            .setNegativeButton("关闭", null)
            .show();
    }

    private void showZoomLevels() {
        List<Float> levels = module == null ? new ArrayList<Float>() : new ArrayList<Float>(module.zoomLevels);
        if (levels.isEmpty()) {
            for (float f : new float[]{0.25f, 0.5f, 0.75f, 1.0f, 1.5f, 2.0f}) levels.add(f);
        }
        final List<Float> levelList = levels;
        String[] labels = new String[levelList.size() + 1];
        for (int i = 0; i < levelList.size(); i++) {
            labels[i] = Math.round(levelList.get(i) * 100f) + "%";
        }
        labels[levelList.size()] = "适应窗口";
        new VassalDialog.Builder(this).setTitle("缩放级别").setItems(labels, (d, which) -> {
            if (which == levelList.size()) {
                boardView.fitToScreen();
            } else {
                boardView.setZoomLevel(levelList.get(which));
            }
        }).setNegativeButton("取消", null).show();
    }

    private static boolean hybridEnabled(String mode, boolean pref) {
        if ("Always".equals(mode)) return true;
        if ("Never".equals(mode)) return false;
        return pref;
    }

    /** Apply GlobalOptions hybrid modes + player preferences to the board runtime. */
    private void applyOcsModulePref(VmodModule.ModulePrefDef p, String stored) {
        if (module == null || p == null) return;
        String v = stored != null ? stored : (p.defaultValue == null ? "" : p.defaultValue);
        if ("OCS-hiddenoff".equals(p.name)) {
            module.ocs.hiddenMovementOff = "true".equalsIgnoreCase(v);
        } else if ("OCS-userange".equals(p.name)) {
            module.ocs.rangeInUse = "true".equalsIgnoreCase(v);
        } else if ("OCS-useformations".equals(p.name)) {
            module.ocs.useFormations = "true".equalsIgnoreCase(v);
        } else if ("OCS-usehexranges".equals(p.name)) {
            module.ocs.hexRanges = "true".equalsIgnoreCase(v);
        } else if ("OCS-usenearestaep".equals(p.name)) {
            module.ocs.useNearest = "true".equalsIgnoreCase(v);
        } else if ("OCS-zonesecurity".equals(p.name)) {
            module.ocs.zoneSecurity = "Invisible".equalsIgnoreCase(v) ? 0
                : "Masked".equalsIgnoreCase(v) ? 1 : 2;
        }
        module.ocs.bumpCheck();
        if (boardView != null) boardView.invalidate();
    }

    private void promptOcsViewName(String title, String initial, java.util.function.Consumer<String> cb) {
        final EditText edit = new EditText(this);
        edit.setSingleLine(true);
        edit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        edit.setTextColor(VassalUi.TEXT_DARK);
        edit.setBackground(VassalUi.textFieldBg());
        edit.setPadding(dp(8), dp(6), dp(8), dp(6));
        edit.setText(initial == null ? "" : initial);
        new VassalDialog.Builder(this).setTitle(title).setView(edit)
            .setPositiveButton("确定", (d, w) -> cb.accept(edit.getText().toString().trim()))
            .setNegativeButton("取消", null).show();
    }

    /** OCS MapOverride "Views..." menu (desktop allRestricts management). */
    private void showOcsViewsDialog(final VmodModule.MapDef vm) {
        if (boardView == null || vm == null) return;
        if (vm.ocsViews.isEmpty()) {
            VmodModule.MapDef.OcsView main = new VmodModule.MapDef.OcsView();
            main.name = "Main";
            vm.ocsViews.add(main);
        }
        final int firstAction;
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < vm.ocsViews.size(); i++) {
            VmodModule.MapDef.OcsView ov = vm.ocsViews.get(i);
            String nm = ov == null || ov.name == null || ov.name.isEmpty() ? "View" : ov.name;
            labels.add((i == vm.ocsActiveView ? "● " : "○ ") + nm);
        }
        firstAction = labels.size();
        labels.add("＋ 新建视图（当前画面）");
        labels.add("将当前视图限定为当前画面");
        labels.add("保存当前视图位置/缩放");
        labels.add("将当前视图设为首个视图");
        labels.add("重命名当前视图…");
        labels.add("删除当前视图");
        labels.add("将当前缩放设为新视图默认缩放");
        labels.add("重置当前视图起始缩放/位置");
        final String[] items = labels.toArray(new String[0]);
        new VassalDialog.Builder(this).setTitle("Views...")
            .setItems(items, (d, w) -> {
                if (w < firstAction) {
                    boardView.switchOcsView(vm, w);
                    return;
                }
                int act = w - firstAction;
                if (act == 0) {
                    promptOcsViewName("新建视图名称", "View " + (vm.ocsViews.size() + 1),
                        nm -> boardView.createOcsViewHere(nm));
                } else if (act == 1) boardView.restrictOcsViewHere();
                else if (act == 2) boardView.saveOcsView();
                else if (act == 3) boardView.makeOcsViewFirst(vm.ocsActiveView);
                else if (act == 4) {
                    int idx = vm.ocsActiveView;
                    if (idx >= 0 && idx < vm.ocsViews.size()) {
                        VmodModule.MapDef.OcsView ov = vm.ocsViews.get(idx);
                        promptOcsViewName("重命名视图", ov == null ? "" : ov.name, nm -> {
                            if (ov != null && nm != null && !nm.isEmpty()) {
                                ov.name = nm;
                                boardView.saveOcsView();
                            }
                        });
                    }
                } else if (act == 5) boardView.deleteOcsView(vm.ocsActiveView);
                else if (act == 6) boardView.setOcsDefaultZoom();
                else if (act == 7) boardView.resetOcsViewStart();
            })
            .setNegativeButton("关闭", null).show();
    }

    private void showOcsCommandDialog() {        if (module == null || !module.ocs.present || boardView == null) return;
        if (module.ocs.curCommander == null) {
            module.ocs.userIdChanged(currentPlayerName(), "");
        }
        final java.util.List<String> labels = new java.util.ArrayList<>();
        final java.util.List<Runnable> actions = new java.util.ArrayList<>();
        final VASSAL.android.player.OcsRuntime.Commander c = module.ocs.curCommander;
        for (int side = 0; side < 2; side++) {
            final int si = side;
            String sn = module.ocs.sideName(side);
            if (c != null && c.sidesCommanded[side]) {
                labels.add("从 " + sn + " 阵营卸任");
                actions.add(() -> logOcsCommand(c, 0, si, false));
            } else {
                labels.add("指挥 " + sn + " 阵营");
                actions.add(() -> logOcsCommand(c, 0, si, true));
                labels.add("申请加入 " + sn + " 阵营");
                actions.add(() -> logOcsCommand(c, 1, si, true));
            }
            for (final VASSAL.android.player.OcsRuntime.Commander other : module.ocs.commanders) {
                if (other == null || other == c || !other.sidesRequested[side]) continue;
                labels.add("批准 " + other.name + " 加入 " + sn);
                actions.add(() -> logOcsCommand(other, 0, si, true));
                labels.add("拒绝 " + other.name + " 加入 " + sn);
                actions.add(() -> logOcsCommand(other, 1, si, false));
            }
            labels.add((module.ocs.showPZs[side] ? "隐藏 " : "显示 ") + sn + " PZ");
            actions.add(() -> { module.ocs.showPZs[si] = !module.ocs.showPZs[si]; boardView.invalidate(); });
            labels.add((module.ocs.showZOCs[side] ? "隐藏 " : "显示 ") + sn + " ZOC");
            actions.add(() -> { module.ocs.showZOCs[si] = !module.ocs.showZOCs[si]; boardView.invalidate(); });
            labels.add((module.ocs.showHQs[side] ? "隐藏 " : "显示 ") + sn + " HQ");
            actions.add(() -> { module.ocs.showHQs[si] = !module.ocs.showHQs[si]; boardView.invalidate(); });
        }
        if (module.ocs.scenarioInstructions != null && module.ocs.scenarioInstructions.length > 0) {
            labels.add("Scenario Notes");
            actions.add(() -> {
                StringBuilder sb = new StringBuilder();
                for (String s : module.ocs.scenarioInstructions) {
                    if (s != null) sb.append(s).append('\n');
                }
                new VassalDialog.Builder(this).setTitle("Scenario Notes")
                    .setMessage(sb.toString()).setPositiveButton("关闭", null).show();
            });
        }
        new VassalDialog.Builder(this)
            .setTitle("Command...")
            .setItems(labels.toArray(new String[0]), (d, w) -> actions.get(w).run())
            .setNegativeButton("关闭", null)
            .show();
    }

    private void logOcsCommand(VASSAL.android.player.OcsRuntime.Commander c, int command, int side, boolean state) {
        if (module == null || boardView == null) return;
        if (c == null) return;
        module.ocs.doCommand(c, command, side, state);
        String sideName = module.ocs.sideName(side);
        String msg = command == 0
            ? (state ? c.name + " 现在指挥 " + sideName + " 阵营" : c.name + " 已从 " + sideName + " 阵营卸任")
            : (state ? c.name + " 申请加入 " + sideName + " 阵营" : c.name + " 的 " + sideName + " 阵营申请被拒绝");
        boardView.addLog("[OCS] " + msg);
        refreshChat();
        boardView.rulesSendOnlineCommand(module.ocs.encodeCommanderCommand(c, command, side, state));
        boardView.invalidate();
    }

    private void applyGlobalOptionPrefs() {
        if (module == null || boardView == null) return;
        SharedPreferences sp = getSharedPreferences("vassal", MODE_PRIVATE);
        boolean markPref = sp.getBoolean("showMarkMoved", true);
        boolean autoPref = sp.getBoolean("autoReport", true);
        boolean trailsPref = sp.getBoolean("sendToLocationMoveTrails", false);
        boolean htmlPref = sp.getBoolean("chatterHTML", false);
        boardView.setMarkMovedPreference(hybridEnabled(module.showMarkMovedMode, markPref));
        boardView.setAutoReportEnabled(hybridEnabled(module.autoReportMode, autoPref));
        boardView.setSendToLocationMoveTrails(hybridEnabled(module.sendToLocationMoveTrailsMode, trailsPref));
        boardView.inventoryVisibleToAll = hybridEnabled(module.inventoryForAllMode,
            sp.getBoolean("inventoryForAll", true));
        boardView.playerIdFormat = module.playerIdFormat == null ? "" : module.playerIdFormat;
        for (VmodModule.ModulePrefDef p : module.modulePrefs) {
            if (p == null || p.name.isEmpty()) continue;
            String stored = sp.getString("modpref_" + modulePrefKey() + "_" + p.name, null);
            if (stored != null) boardView.setGlobalPropertyDirect(p.name, stored);
            if (module.ocs.present) applyOcsModulePref(p, stored);
        }
        if ("Always".equals(module.nonOwnerUnmaskableMode)) {
            applyUnmaskPreference(true);
            module.obscurableOverride = Boolean.TRUE;
        } else if ("Never".equals(module.nonOwnerUnmaskableMode)) {
            applyUnmaskPreference(false);
            module.obscurableOverride = Boolean.FALSE;
        } else {
            module.obscurableOverride = null;
            applyUnmaskPreference(sp.getBoolean("allowOpponentUnmask", false));
        }
    }

    private boolean soundMuted() {
        if (module == null) return false;
        boolean pref = getSharedPreferences("vassal", MODE_PRIVATE)
            .getBoolean("soundGlobalMute", false);
        return hybridEnabled(module.soundGlobalMuteMode, pref);
    }

    private boolean chatterHtmlEnabled() {
        if (module == null) return false;
        boolean pref = getSharedPreferences("vassal", MODE_PRIVATE)
            .getBoolean("chatterHTML", false);
        return hybridEnabled(module.chatterHtmlSupportMode, pref);
    }

    @Override
    public void onGameReport(String report) {
        if (applyingRemote || report == null || report.isEmpty()) return;
        broadcastOnlineReport(report);
        if (lan != null && lan.isConnected()) {
            lan.sendChat(report);
        }
    }

    @Override
    public void onOpenHtmlChart(final VmodModule.ChartDef cd) {
        if (cd == null) return;
        runOnUiThread(() -> showHtmlChart(cd));
    }

    @Override
    public void onMapWindowTools(final VmodModule.MapDef md) {
        if (md == null || module == null) return;
        final List<String> labels = new ArrayList<>();
        final List<Drawable> toolIcons = new ArrayList<>();
        final List<Runnable> actions = new ArrayList<>();
        Map<VmodModule.ToolbarDef, List<VmodModule.ToolbarDef>> scopeMenus = buildToolbarMenuChildren(md.name);
        final java.util.Set<VmodModule.ToolbarDef> menuHidden =
            java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<VmodModule.ToolbarDef, Boolean>());
        for (List<VmodModule.ToolbarDef> kids : scopeMenus.values()) {
            menuHidden.addAll(kids);
        }
        for (final VmodModule.ToolbarDef td : module.toolbar) {
            if (td == null || td.mapName == null || !td.mapName.equals(md.name)) continue;
            if (menuHidden.contains(td)) continue;
            String label = toolbarButtonLabel(td);
            Drawable icon = toolbarIconFor(td);
            if (label.isEmpty() && icon == null) continue;
            if (label.isEmpty()) label = toolbarDescription(td);
            if (label.isEmpty()) label = td.type == null ? "操作" : td.type;
            labels.add(label);
            toolIcons.add(icon);
            actions.add(() -> performToolbarAction(td));
        }
        if (!"Never".equalsIgnoreCase(md.markMovedOption)) {
            String label = md.markUnmovedText == null || md.markUnmovedText.isEmpty()
                ? "标记全部未移动" : md.markUnmovedText;
            labels.add(label);
            toolIcons.add(toolbarIcon(md.markUnmovedIcon));
            actions.add(() -> {
                if (boardView != null) boardView.applyMapMarkUnmoved(md);
            });
        }
        for (final VmodModule.MapButtonDef mb : md.mapButtons) {
            if (mb == null) continue;
            String label = mb.buttonText == null ? "" : mb.buttonText;
            Drawable icon = toolbarIcon(mb.icon);
            if (label.isEmpty() && icon == null) continue;
            if (label.isEmpty()) label = mb.tooltip == null || mb.tooltip.isEmpty() ? mb.type : mb.tooltip;
            labels.add(label);
            toolIcons.add(icon);
            actions.add(() -> handleMapButton(md, mb));
        }
        for (int i = 0; i < md.losThreads.size(); i++) {
            final int idx = i;
            final VmodModule.LosThreadDef lt = md.losThreads.get(i);
            String label = lt.label == null || lt.label.isEmpty() ? lt.name : lt.label;
            if (label == null || label.isEmpty()) label = "LOS";
            labels.add(label);
            toolIcons.add(toolbarIcon(lt.icon));
            actions.add(() -> {
                if (boardView != null) boardView.toggleLosThread(md, idx);
            });
        }
        for (final VmodModule.MapShaderDef ms : md.mapShaders) {
            if (ms == null || ms.alwaysOn) continue;
            String label = ms.buttonText == null ? "" : ms.buttonText;
            Drawable icon = toolbarIcon(ms.icon);
            if (label.isEmpty() && icon == null) continue;
            if (label.isEmpty()) label = ms.tooltip == null || ms.tooltip.isEmpty() ? ms.name : ms.tooltip;
            if (label == null || label.isEmpty()) label = "地图着色";
            labels.add(label);
            toolIcons.add(icon);
            actions.add(() -> {
                if (boardView != null) boardView.toggleMapShader(ms, md);
            });
        }
        for (final VmodModule.LayerControlDef lc : md.layerControls) {
            if (lc == null) continue;
            String label = lc.buttonText == null ? "" : lc.buttonText;
            Drawable icon = toolbarIcon(lc.icon);
            if (label.isEmpty() && icon == null) continue;
            if (label.isEmpty()) label = lc.tooltip == null || lc.tooltip.isEmpty() ? lc.name : lc.tooltip;
            if (label == null || label.isEmpty()) label = "图层控制";
            labels.add(label);
            toolIcons.add(icon);
            actions.add(() -> {
                if (boardView != null) boardView.handleLayerControl(md, lc);
            });
        }
        if (md.globalMap != null) {
            String label = md.globalMap.buttonText == null ? "" : md.globalMap.buttonText;
            Drawable icon = toolbarIcon(md.globalMap.icon);
            if (!label.isEmpty() || icon != null) {
                if (label.isEmpty()) label = md.globalMap.tooltip == null || md.globalMap.tooltip.isEmpty() ? "总览" : md.globalMap.tooltip;
                labels.add(label);
                toolIcons.add(icon);
                actions.add(() -> showGlobalMapDialog(md));
            }
        }
        if (!md.flares.isEmpty()) {
            labels.add("信号弹");
            toolIcons.add(null);
            actions.add(() -> {
                if (boardView != null) boardView.triggerFlareOnMap(md);
            });
        }
        if (labels.isEmpty()) {
            toast("该地图没有专属工具");
            return;
        }
        String title = md.buttonName == null || md.buttonName.isEmpty() ? md.name : md.buttonName;
        new VassalDialog.Builder(this)
            .setTitle(title + " · 地图工具")
            .setItems(labels.toArray(new String[0]), (d, w) -> actions.get(w).run())
            .setItemIcons(toolIcons.toArray(new Drawable[0]))
            .setNegativeButton("关闭", null)
            .show();
    }

    @Override
    public void onFlareTriggered(VmodModule.MapDef md, VmodModule.FlareDef def,
                                 float wx, float wy, String report) {
        if (applyingRemote || def == null) return;
        if (report != null && !report.isEmpty()) broadcastOnlineReport(report);
        if (online != null && online.isConnected()) {
            String cmd = "FLARE" + (char) 9 + (def.id == null ? "" : def.id)
                + (char) 9 + Math.round(wx) + (char) 9 + Math.round(wy);
            online.sendGameCommands(cmd);
        }
    }

    private void showGlobalMapDialog(final VmodModule.MapDef md) {
        if (module == null || boardView == null || md == null || md.globalMap == null) return;
        final VmodModule.GlobalMapDef gm = md.globalMap;
        final float[] world = boardView.mapWorldSize(md);
        float dens = getResources().getDisplayMetrics().density;
        float sc = (float) Math.max(0.02, gm.scale * dens);
        final int vw = getResources().getDisplayMetrics().widthPixels;
        int vh = getResources().getDisplayMetrics().heightPixels;
        // Fit wide maps to the dialog width so the whole overview is visible.
        float maxW = vw - dp(24);
        float maxH = vh - dp(160);
        float fit = Math.min(maxW / Math.max(1f, world[0]), maxH / Math.max(1f, world[1]));
        if (sc > fit) sc = fit;
        final float overviewScale = sc;
        final int bw = Math.max(1, (int) Math.ceil(world[0] * sc));
        final int bh = Math.max(1, (int) Math.ceil(world[1] * sc));
        final ImageView overview = new ImageView(this);
        overview.setAdjustViewBounds(true);
        overview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        final Runnable render = new Runnable() {
            @Override
            public void run() {
                Bitmap bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
                android.graphics.Canvas c = new android.graphics.Canvas(bmp);
                float[] vp = null;
                if (boardView.getMap() != null && md.name != null && md.name.equals(boardView.getMap().name)) {
                    vp = boardView.mainViewportWorld();
                }
                boardView.drawOverview(c, md, overviewScale, vp);
                overview.setImageBitmap(bmp);
                overview.invalidate();
            }
        };
        render.run();
        overview.setOnTouchListener((v, event) -> {
            if (event.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) {
                float wx = event.getX() / overviewScale;
                float wy = event.getY() / overviewScale;
                if (boardView.getMap() != null && md.name != null && md.name.equals(boardView.getMap().name)) {
                    boardView.centerMapOnWorld(wx, wy);
                    render.run();
                } else {
                    toast("总览仅用于当前主地图导航");
                }
                return true;
            }
            return false;
        });
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(0xFFDDDDDD);
        overview.setMinimumWidth(bw);
        overview.setMinimumHeight(bh);
        sv.addView(overview, new android.widget.ScrollView.LayoutParams(bw, bh));
        new VassalDialog.Builder(this)
            .setTitle(gm.tooltip != null && !gm.tooltip.isEmpty() ? gm.tooltip
                : (gm.buttonText == null || gm.buttonText.isEmpty() ? "地图总览" : gm.buttonText))
            .setView(sv)
            .setNegativeButton("关闭", null)
            .show();
    }

    private void applyUnmaskPreference(boolean allow) {
        if (boardView == null) return;
        List<String> ids = new ArrayList<>();
        if (allow) {
            ids.add(onlinePlayerId());
            String side = currentPlayerSide();
            if (side != null && !side.trim().isEmpty()) ids.add(side.trim());
        }
        boardView.setObscurableUnmaskAllowed(ids);
        if (online != null && online.isConnected() && !applyingRemote) {
            String room = online.getCurrentRoom();
            if (room != null && !VassalOnlineClient.DEFAULT_ROOM.equals(room)) {
                StringBuilder sb = new StringBuilder("UNMASK" + (char) 9);
                for (int i = 0; i < ids.size(); i++) {
                    if (i > 0) sb.append((char) 9);
                    sb.append(ids.get(i));
                }
                online.sendGameCommands(sb.toString());
            }
        }
    }

    private void showHelpMenu() {
        String[] items = {"操作说明", "关于"};
        new VassalDialog.Builder(this).setTitle("帮助").setItems(items, (d, which) -> {
            if (which == 0) {
                showHelpDialog();
            } else {
                showAboutDialog();
            }
        }).setNegativeButton("取消", null).show();
    }

    private void showHelpDialog() {
        final List<String> titles = new ArrayList<>();
        final List<String> files = new ArrayList<>();
        if (module != null) {
            for (String[] h : module.helpFiles) {
                titles.add(h[1] == null || h[1].isEmpty() ? h[0] : h[1]);
                files.add(h[0]);
            }
            for (String[] h : module.pdfFiles) {
                titles.add((h[1] == null || h[1].isEmpty() ? h[0] : h[1]) + "（PDF）");
                files.add("pdf:" + h[0]);
            }
            for (String[] h : module.browserHelpFiles) {
                titles.add((h[1] == null || h[1].isEmpty() ? h[0] : h[1]) + "（网页）");
                files.add("url:" + h[0]);
            }
        }
        titles.add("触屏操作说明");
        files.add("");
        new VassalDialog.Builder(this).setTitle("帮助").setItems(titles.toArray(new String[0]), (d, which) -> {
            String file = files.get(which);
            if (file.isEmpty()) {
                showGestureHelp();
            } else if (file.startsWith("pdf:")) {
                showPdfHelp(file.substring(4), titles.get(which));
            } else if (file.startsWith("url:")) {
                showWebHelp(file.substring(4), titles.get(which));
            } else {
                showHelpText(file, titles.get(which));
            }
        }).setNegativeButton("关闭", null).show();
    }

    private void showWebHelp(final String url, final String title) {
        if (url == null || url.trim().isEmpty()) return;
        try {
            final android.webkit.WebView wv = new android.webkit.WebView(this);
            wv.getSettings().setJavaScriptEnabled(true);
            wv.getSettings().setDomStorageEnabled(true);
            wv.setWebViewClient(new android.webkit.WebViewClient());
            wv.loadUrl(url.trim());
            VassalDialog dlg = new VassalDialog.Builder(this)
                .setTitle(title == null || title.isEmpty() ? "帮助" : title)
                .setView(wv)
                .setPositiveButton("关闭", null)
                .setOnDismissListener(d -> {
                    try { wv.stopLoading(); wv.destroy(); } catch (Throwable ignored) {}
                })
                .show();
        } catch (Throwable t) {
            toast("无法打开网页帮助：" + t);
        }
    }

    private void showPdfHelp(final String fileName, final String title) {
        if (module == null || fileName == null || fileName.isEmpty()) return;
        java.io.InputStream pin = module.openEntry(fileName);
        if (pin == null) {
            int slash = fileName.lastIndexOf('/');
            pin = module.openEntry(slash >= 0 ? fileName.substring(slash + 1) : fileName);
        }
        if (pin == null) {
            toast("找不到 PDF 帮助文件：" + fileName);
            return;
        }
        final File tmp = new File(getCacheDir(), "help_" + Math.abs(fileName.hashCode()) + ".pdf");
        try (java.io.InputStream in = pin; java.io.FileOutputStream fos = new java.io.FileOutputStream(tmp)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
        } catch (Throwable t) {
            toast("无法准备 PDF 文件：" + t);
            return;
        }
        if (tmp.length() <= 0) {
            toast("PDF 文件为空：" + fileName);
            return;
        }
        android.graphics.pdf.PdfRenderer renderer;
        android.os.ParcelFileDescriptor pfd;
        try {
            pfd = android.os.ParcelFileDescriptor.open(tmp, android.os.ParcelFileDescriptor.MODE_READ_ONLY);
            renderer = new android.graphics.pdf.PdfRenderer(pfd);
        } catch (Throwable t) {
            toast("无法打开 PDF：" + t);
            return;
        }
        final android.graphics.pdf.PdfRenderer[] rr = new android.graphics.pdf.PdfRenderer[]{renderer};
        final android.os.ParcelFileDescriptor[] pp = new android.os.ParcelFileDescriptor[]{pfd};
        final int count = renderer.getPageCount();
        if (count <= 0) {
            try { renderer.close(); pfd.close(); } catch (Throwable ignored) {}
            toast("PDF 没有页面");
            return;
        }
        final int[] pageNo = new int[]{0};
        final ImageView iv = new ImageView(this);
        iv.setAdjustViewBounds(true);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setBackgroundColor(0xFFFFFFFF);
        final TextView pageLabel = new TextView(this);
        pageLabel.setTextColor(VassalUi.TEXT_DARK);
        pageLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        pageLabel.setGravity(Gravity.CENTER);
        final Button prev = mkBottomButton("上一页", null);
        final Button next = mkBottomButton("下一页", null);
        final Runnable render = new Runnable() {
            @Override
            public void run() {
                if (rr[0] == null) return;
                try {
                    android.graphics.pdf.PdfRenderer.Page pg = rr[0].openPage(pageNo[0]);
                    int targetW = Math.max(1, getResources().getDisplayMetrics().widthPixels - dp(24));
                    int h = Math.max(1, Math.round(targetW * pg.getHeight() / (float) Math.max(1, pg.getWidth())));
                    Bitmap bmp = Bitmap.createBitmap(targetW, h, Bitmap.Config.ARGB_8888);
                    android.graphics.Canvas c = new android.graphics.Canvas(bmp);
                    c.drawColor(0xFFFFFFFF);
                    android.graphics.Matrix mx = new android.graphics.Matrix();
                    mx.setScale(targetW / (float) Math.max(1, pg.getWidth()), h / (float) Math.max(1, pg.getHeight()));
                    pg.render(bmp, null, mx, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                    pg.close();
                    iv.setImageBitmap(bmp);
                    pageLabel.setText("第 " + (pageNo[0] + 1) + " / " + count + " 页  ·  " + title);
                    prev.setEnabled(pageNo[0] > 0);
                    next.setEnabled(pageNo[0] < count - 1);
                } catch (Throwable t) {
                    pageLabel.setText("渲染 PDF 页面失败：" + t);
                }
            }
        };
        prev.setOnClickListener(v -> {
            if (pageNo[0] > 0) { pageNo[0]--; render.run(); }
        });
        next.setOnClickListener(v -> {
            if (pageNo[0] < count - 1) { pageNo[0]++; render.run(); }
        });
        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(6), dp(4), dp(6), dp(4));
        box.addView(iv, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        row.addView(prev);
        row.addView(next);
        box.addView(row);
        box.addView(pageLabel);
        sv.addView(box);
        render.run();
        VassalDialog dlg = new VassalDialog.Builder(this)
            .setTitle(title == null || title.isEmpty() ? fileName : title)
            .setView(sv)
            .setNegativeButton("关闭", null)
            .create();
        dlg.setOnDismissListener(d -> {
            try { if (rr[0] != null) rr[0].close(); } catch (Throwable ignored) {}
            try { if (pp[0] != null) pp[0].close(); } catch (Throwable ignored) {}
            rr[0] = null;
            pp[0] = null;
            iv.setImageDrawable(null);
        });
        dlg.show();
    }

    private void showGestureHelp() {
        char nl = 10;
        String msg = "触屏操作：" + nl
            + "· 单指拖动棋子；空白处拖动平移棋盘" + nl
            + "· 双指捏合缩放，双击放大/还原" + nl
            + "· 点选棋子出现下方操作条；长按弹出全部命令" + nl
            + "· 右侧/底部滚动条可拖动浏览" + nl
            + "· 堆叠棋子点「叠(N) 下一枚」轮换顶牌；双击堆叠或点「展开堆叠」原地扇开（同原版 StackExpander），再点「收起堆叠」收拢" + nl
            + "· 顶部工具栏：棋子面板/地图切换/适应/旋转" + nl
            + "· 底部聊天区可输入文字回车发送";
        new VassalDialog.Builder(this).setTitle("操作说明").setMessage(msg).setPositiveButton("知道了", null).show();
    }

    private void showHelpText(String fileName, String title) {
        String text = module == null ? null : module.readText(fileName);
        if (text == null) {
            toast("找不到帮助文件：" + fileName);
            return;
        }
        CharSequence content = android.text.Html.fromHtml(text, android.text.Html.FROM_HTML_MODE_LEGACY);
        TextView tv = new TextView(this);
        tv.setText(content);
        tv.setTextColor(VassalUi.TEXT_DARK);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setPadding(dp(12), dp(10), dp(12), dp(10));
        ScrollView sv = new ScrollView(this);
        sv.addView(tv);
        new VassalDialog.Builder(this).setTitle(title).setView(sv).setPositiveButton("关闭", null).show();
    }

    /** Adaptive max bitmap size for an about screen derived from the current display. */
    private int[] aboutImageBounds() {
        int w = getResources().getDisplayMetrics().widthPixels;
        int h = getResources().getDisplayMetrics().heightPixels;
        int maxW = Math.max(dp(120), Math.min(w - dp(32), dp(460)));
        int maxH = Math.max(dp(80), (int) (h * 0.34f));
        return new int[]{maxW, maxH};
    }

    private void showAboutDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(12), dp(16), dp(8));
        String title = "关于";
        if (module != null && module.aboutFile != null && !module.aboutFile.isEmpty()) {
            int[] ab = aboutImageBounds();
            Bitmap bmp = module.images.getScaled(module.aboutFile, ab[0], ab[1]);
            if (bmp != null) {
                ImageView iv = new ImageView(this);
                iv.setImageBitmap(bmp);
                iv.setAdjustViewBounds(true);
                iv.setMaxHeight(ab[1]);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                box.addView(iv, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            if (module.aboutTitle != null && !module.aboutTitle.isEmpty()) {
                title = module.aboutTitle;
            }
        }
        char nl = 10;
        StringBuilder sb = new StringBuilder();
        sb.append("VASSAL for Android 0.1.12").append(nl);
        if (module != null) {
            sb.append("模块：").append(module.displayName()).append(nl);
            sb.append("版本：").append(module.version).append(nl);
            if (!module.displayDescription().isEmpty()) {
                sb.append(module.displayDescription()).append(nl);
            }
            sb.append("地图：").append(module.maps.size()).append("  棋子模板：").append(module.palette.size());
        }
        TextView tv = new TextView(this);
        tv.setText(sb.toString());
        tv.setTextColor(VassalUi.TEXT_DARK);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setPadding(0, dp(8), 0, 0);
        box.addView(tv);
        new VassalDialog.Builder(this).setTitle(title).setView(box).setPositiveButton("确定", null).show();
    }

    private void buildToolbar(LinearLayout root) {
        toolbarRow = new FlowLayout(this);
        toolbarRow.setBackground(VassalUi.toolbarBg());
        toolbarRow.setPadding(dp(2), dp(1), dp(2), dp(1));
        toolbarRow.addView(mkToolbarButton(R.drawable.ic_undo, "撤销", v -> boardView.undo()));
        toolbarRow.addView(mkToolbarButton(R.drawable.ic_step, "步进", v -> boardView.redo()));
        toolbarRow.addView(mkToolbarButton(0, "联机", v -> showVassalOnlinePanel()));
        toolbarRow.addView(makeSeparator());
        // Map-level "Mark all pieces on this map as not moved" (desktop
        // PieceMover toolbar button). Keep it in the fixed prefix so modules
        // with many tools (BCS has 30+) do not bury it behind "更多".
        markUnmovedBtn = mkToolbarButton(0, "标记未移动", v -> {
            if (boardView != null && module != null) {
                VmodModule.MapDef mm = module.getMainMap();
                if (mm != null) boardView.applyMapMarkUnmoved(mm);
            }
        });
        markUnmovedBtn.setVisibility(View.GONE);
        moduleInsertIndex = toolbarRow.getChildCount();
        paletteButton = mkToolbarButton(R.drawable.ic_counter, "棋子", v -> togglePalette());
        toolbarRow.addView(paletteButton);
        toolbarRow.addView(mkToolbarButton(R.drawable.ic_zoom, "适应", v -> boardView.fitToScreen()));
        toolbarRow.addView(mkToolbarButton(R.drawable.ic_recenter, "旋转", v -> toggleOrientation()));
        // Overflow controls stay at the end of the flow and are shown only when the
        // module's tools do not fit in the collapsed row budget.
        toolbarMoreBtn = mkToolbarButton(0, "更多 ▾", v -> {
            toolbarExpanded = true;
            applyToolbarState();
        });
        toolbarMoreBtn.setVisibility(View.GONE);
        toolbarRow.addView(toolbarMoreBtn);
        toolbarScroll = new MaxHeightScrollView(this);
        toolbarScroll.setVerticalScrollBarEnabled(false);
        toolbarScroll.setFillViewport(false);
        toolbarScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        toolbarScroll.addView(toolbarRow, new ScrollView.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(toolbarScroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        // Fixed fold bar outside the scroll area so "收起" stays reachable even when
        // the expanded module toolbar itself has to scroll.
        toolbarFoldBar = new TextView(this);
        toolbarFoldBar.setText("▲ 收起工具");
        toolbarFoldBar.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        toolbarFoldBar.setTextColor(VassalUi.TEXT_DARK);
        toolbarFoldBar.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        toolbarFoldBar.setPadding(dp(10), dp(2), dp(12), dp(2));
        toolbarFoldBar.setBackground(VassalUi.toolbarBg());
        toolbarFoldBar.setClickable(true);
        toolbarFoldBar.setOnClickListener(v -> {
            toolbarExpanded = false;
            applyToolbarState();
            if (toolbarScroll != null) toolbarScroll.scrollTo(0, 0);
        });
        toolbarFoldBar.setVisibility(View.GONE);
        root.addView(toolbarFoldBar, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        toolbarScroll.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int w = r - l;
            if (w > 0 && w != toolbarLastWidth) {
                toolbarLastWidth = w;
                applyToolbarState();
            }
        });
        toolbarScroll.post(this::relayoutToolbar);
    }

    private int collapsedToolbarRows() {
        return isLandscape() ? 1 : 2;
    }

    private int expandedToolbarRows() {
        return isLandscape() ? 4 : 8;
    }

    private void relayoutToolbar() {
        toolbarLastWidth = -1;
        applyToolbarState();
    }

    private int measureToolbarWidth(View v) {
        if (v == null) return 0;
        int spec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        v.measure(spec, spec);
        int margins = 0;
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp instanceof ViewGroup.MarginLayoutParams) {
            margins = ((ViewGroup.MarginLayoutParams) lp).leftMargin
                + ((ViewGroup.MarginLayoutParams) lp).rightMargin;
        }
        return v.getMeasuredWidth() + margins;
    }

    private int measureToolbarHeight(View v) {
        if (v == null) return 0;
        int spec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        v.measure(spec, spec);
        int margins = 0;
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp instanceof ViewGroup.MarginLayoutParams) {
            margins = ((ViewGroup.MarginLayoutParams) lp).topMargin
                + ((ViewGroup.MarginLayoutParams) lp).bottomMargin;
        }
        return v.getMeasuredHeight() + margins;
    }

    private boolean collapsedLayoutFits(List<View> items, int count, int avail, int toggleWidth, int maxRows) {
        int rows = 1;
        int rowW = 0;
        for (int i = 0; i < count; i++) {
            int w = measureToolbarWidth(items.get(i));
            if (rowW > 0 && rowW + w > avail) {
                rows++;
                rowW = 0;
            }
            if (rows > maxRows) return false;
            rowW += w;
        }
        if (rowW > 0 && rowW + toggleWidth > avail) {
            rows++;
            rowW = toggleWidth;
        } else {
            rowW += toggleWidth;
        }
        return rows <= maxRows;
    }

    private int totalToolbarRows(List<View> items, int avail) {
        if (items.isEmpty()) return 1;
        int rows = 1;
        int rowW = 0;
        for (View item : items) {
            int w = measureToolbarWidth(item);
            if (rowW > 0 && rowW + w > avail) {
                rows++;
                rowW = 0;
            }
            rowW += w;
        }
        return rows;
    }

    /**
     * Applies module-aware toolbar sizing: the module's tools wrap across rows,
     * and if they exceed the collapsed budget the remaining tools fold behind a
     * "更多" button instead of being clipped or pushing buttons off-screen.
     */
    private void applyToolbarState() {
        if (toolbarRow == null || toolbarScroll == null) return;
        List<View> items = new ArrayList<>();
        for (int i = 0; i < toolbarRow.getChildCount(); i++) {
            View c = toolbarRow.getChildAt(i);
            if (c == toolbarMoreBtn) continue;
            items.add(c);
        }
        int width = toolbarScroll.getWidth();
        if (width <= 0) width = getResources().getDisplayMetrics().widthPixels;
        int avail = width - toolbarRow.getPaddingLeft() - toolbarRow.getPaddingRight();
        if (avail <= 8) avail = Math.max(8, width - dp(4));
        int collapsedRows = collapsedToolbarRows();
        int expandedRows = expandedToolbarRows();
        // Use the real measured button height instead of assuming a fixed dp row height,
        // and cap expanded rows against the current display height so font scaling /
        // small screens cannot make the toolbar cover the map.
        int rowH = 0;
        for (View item : items) rowH = Math.max(rowH, measureToolbarHeight(item));
        rowH = Math.max(rowH, measureToolbarHeight(toolbarMoreBtn));
        if (rowH <= 0) rowH = dp(31);
        int padV = toolbarRow.getPaddingTop() + toolbarRow.getPaddingBottom();
        int screenH = getResources().getDisplayMetrics().heightPixels;
        int rowsByScreen = Math.max(collapsedRows,
            (int) (screenH * 0.42f / Math.max(1, rowH)));
        int expandedAllowedRows = Math.max(collapsedRows, Math.min(expandedRows, rowsByScreen));
        // Measure the toggle with its widest possible label so the cutoff stays valid
        // after the exact hidden-count text is applied.
        toolbarMoreBtn.setText("更多 " + items.size() + " ▾");
        int moreW = measureToolbarWidth(toolbarMoreBtn);
        int totalRows = totalToolbarRows(items, avail);
        boolean needCollapse = totalRows > collapsedRows;
        toolbarOverflowing = needCollapse;
        int visibleCount;
        if (!needCollapse) {
            visibleCount = items.size();
            toolbarExpanded = false;
            toolbarMoreBtn.setVisibility(View.GONE);
            if (toolbarFoldBar != null) toolbarFoldBar.setVisibility(View.GONE);
        } else if (toolbarExpanded) {
            visibleCount = items.size();
            toolbarMoreBtn.setVisibility(View.GONE);
            if (toolbarFoldBar != null) toolbarFoldBar.setVisibility(View.VISIBLE);
        } else {
            int count = items.size();
            while (count > 1 && !collapsedLayoutFits(items, count, avail, moreW, collapsedRows)) {
                count--;
            }
            if (count >= items.size()) count = Math.max(1, items.size() - 1);
            if (!collapsedLayoutFits(items, count, avail, moreW, collapsedRows) && count > 1) {
                // Fall back to at least the first row's worth of tools plus the toggle.
                count = Math.max(1, count / 2);
            }
            visibleCount = count;
            toolbarMoreBtn.setText("更多 " + Math.max(0, items.size() - count) + " ▾");
            toolbarMoreBtn.setVisibility(View.VISIBLE);
            if (toolbarFoldBar != null) toolbarFoldBar.setVisibility(View.GONE);
        }
        boolean changed = false;
        for (int i = 0; i < items.size(); i++) {
            View v = items.get(i);
            int want = i < visibleCount ? View.VISIBLE : View.GONE;
            if (v.getVisibility() != want) {
                v.setVisibility(want);
                changed = true;
            }
        }
        int maxRows;
        if (!toolbarExpanded) {
            maxRows = collapsedRows;
        } else {
            maxRows = expandedAllowedRows;
        }
        toolbarScroll.setMaxHeight(maxRows * rowH + padV + dp(2));
        if (changed) {
            toolbarRow.requestLayout();
            toolbarScroll.requestLayout();
        }
        toolbarScroll.post(() -> {
            if (toolbarRow == null || toolbarScroll == null) return;
            boolean scrollable = toolbarRow.getHeight() > toolbarScroll.getHeight() + dp(2);
            toolbarScroll.setVerticalScrollBarEnabled(scrollable);
        });
    }

        Drawable moduleIconDrawable(String icon, int sizeDp) {
        if (module == null || icon == null || icon.isEmpty()) {
            return null;
        }
        int sz = dp(sizeDp);
        String n = icon.startsWith("/") ? icon.substring(1) : icon;
        Bitmap bmp = module.images.getScaled(n, sz, sz);
        if (bmp == null) {
            bmp = module.images.getScaled(icon, sz, sz);
        }
        if (bmp == null) {
            return null;
        }
        Drawable d = new android.graphics.drawable.BitmapDrawable(getResources(), bmp);
        d.setBounds(0, 0, sz, sz);
        return d;
    }

    /**
     * Mirror desktop LaunchButton visibility/icon rendering: a button with an
     * empty text and a non-empty icon is shown icon-only; a button with both
     * empty is invisible and should not be added to the toolbar.
     */
    private void applyToolbarIcon(Button b, Drawable icon, String label, String desc) {
        if (b == null) return;
        boolean iconOnly = label == null || label.isEmpty();
        if (icon != null) {
            b.setCompoundDrawables(icon, null, null, null);
            b.setCompoundDrawablePadding(iconOnly ? 0 : dp(3));
        }
        if (iconOnly) {
            b.setPadding(dp(4), dp(2), dp(4), dp(2));
            b.setMinWidth(dp(30));
            b.setMinimumWidth(dp(30));
        }
        if (desc != null && !desc.isEmpty()) {
            b.setContentDescription(desc);
        }
    }

    private Drawable builtinIcon(String iconPath) {
        if (iconPath == null) return null;
        int res = 0;
        if ("/images/map.gif".equals(iconPath)) res = R.drawable.ic_map;
        else if ("/images/camera.gif".equals(iconPath)) res = R.drawable.ic_map;
        else if ("/images/overview.gif".equals(iconPath)) res = R.drawable.ic_map;
        else if ("/images/inventory.gif".equals(iconPath)) res = R.drawable.ic_chart;
        else if ("/images/recenter.gif".equals(iconPath)) res = R.drawable.ic_recenter;
        else if ("/images/shading.gif".equals(iconPath)) res = R.drawable.ic_zoom;
        if (res == 0) return null;
        Drawable d = getResources().getDrawable(res, getTheme());
        if (d != null) d.setBounds(0, 0, dp(16), dp(16));
        return d;
    }

    private Drawable toolbarIcon(String icon) {
        String p = icon == null ? "" : icon;
        Drawable d = moduleIconDrawable(p, 16);
        if (d == null) d = builtinIcon(p);
        return d;
    }

    /** Desktop SpecialDiceButton with resultButton=true is force-visible with a result icon. */
    private Drawable toolbarIconFor(VmodModule.ToolbarDef td) {
        if (td == null) return null;
        Drawable d = toolbarIcon(td.icon);
        if (d == null && "SpecialDiceButton".equals(td.type) && td.reportResultInButton) {
            d = getResources().getDrawable(R.drawable.ic_counter, getTheme());
            if (d != null) d.setBounds(0, 0, dp(16), dp(16));
        }
        return d;
    }

    private void showNotesWindow(VmodModule.ModuleWindowDef wd) {
        final android.content.SharedPreferences prefs = getSharedPreferences("vassal", MODE_PRIVATE);
        final String key = "notes_" + (wd.name == null ? "" : wd.name);
        final android.widget.EditText edit = new android.widget.EditText(this);
        edit.setInputType(android.text.InputType.TYPE_CLASS_TEXT
            | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
            | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        edit.setMinLines(6);
        edit.setGravity(Gravity.TOP | Gravity.START);
        edit.setText(prefs.getString(key, ""));
        edit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        edit.setTextColor(VassalUi.TEXT_DARK);
        edit.setBackground(VassalUi.textAreaBg());
        edit.setPadding(dp(8), dp(6), dp(8), dp(6));
        String title = wd.name == null || wd.name.isEmpty() ? "备注" : wd.displayName();
        new VassalDialog.Builder(this)
            .setTitle(title)
            .setView(edit)
            .setPositiveButton("保存", (d, w) -> {
                prefs.edit().putString(key, edit.getText().toString()).apply();
                toast("备注已保存");
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private Button mkToolbarButton(int iconRes, String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(text);
        b.setTextColor(VassalUi.TEXT_DARK);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        b.setBackground(VassalUi.toolbarButtonBg());
        if (iconRes != 0) {
            Drawable d = getResources().getDrawable(iconRes, getTheme());
            if (d != null) {
                d.setBounds(0, 0, dp(16), dp(16));
                b.setCompoundDrawables(d, null, null, null);
                b.setCompoundDrawablePadding(dp(3));
            }
        }
        b.setPadding(dp(7), dp(2), dp(7), dp(2));
        b.setMinWidth(dp(38));
        b.setMinimumWidth(dp(38));
        b.setMinHeight(dp(31));
        b.setMinimumHeight(dp(31));
        b.setElevation(0f);
        b.setStateListAnimator(null);
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setIncludeFontPadding(false);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(1), 0, dp(1), 0);
        b.setLayoutParams(lp);
        return b;
    }

    private View makeSeparator() {
        View v = new View(this);
        v.setBackgroundColor(0xFFB0B0B0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(1), dp(15));
        lp.setMargins(dp(3), 0, dp(3), 0);
        v.setLayoutParams(lp);
        return v;
    }

    private void buildActionBar() {
        actionScroll = new MaxHeightScrollView(this);
        actionScroll.setVerticalScrollBarEnabled(false);
        actionScroll.setFillViewport(false);
        actionScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        actionScroll.setBackground(VassalUi.toolbarBg());
        actionBar = new FlowLayout(this);
        actionBar.setPadding(dp(4), dp(1), dp(4), dp(1));
        actionScroll.addView(actionBar, new ScrollView.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        lp.rightMargin = dp(54);
        actionScroll.setVisibility(View.GONE);
        mapArea.addView(actionScroll, lp);
        actionCancelBtn = mkBottomButton("取消", v -> boardView.select(null));
        FrameLayout.LayoutParams cancelLp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM | Gravity.END);
        cancelLp.rightMargin = dp(4);
        cancelLp.bottomMargin = dp(3);
        actionCancelBtn.setLayoutParams(cancelLp);
        actionCancelBtn.setVisibility(View.GONE);
        mapArea.addView(actionCancelBtn);
    }

    private int actionBarMaxHeight() {
        int row = dp(31);
        return (isLandscape() ? row * 2 : row * 3) + dp(8);
    }

    private void setActionBarVisible(boolean show) {
        if (actionScroll != null) {
            if (show) actionScroll.setMaxHeight(actionBarMaxHeight());
            actionScroll.setVisibility(show ? View.VISIBLE : View.GONE);
        }
        if (actionCancelBtn != null) {
            actionCancelBtn.setVisibility(show ? View.VISIBLE : View.GONE);
        }
        if (actionScroll != null) actionScroll.post(this::updateChatFabLayout);
    }

    private void buildPalettePanel() {
        palettePanel = new LinearLayout(this);
        palettePanel.setOrientation(LinearLayout.VERTICAL);
        palettePanel.setBackground(VassalUi.panelBg());
        palettePanel.setElevation(dp(4));
        palettePanel.setVisibility(View.GONE);
        LinearLayout phead = new LinearLayout(this);
        phead.setOrientation(LinearLayout.HORIZONTAL);
        phead.setGravity(Gravity.CENTER_VERTICAL);
        phead.setBackground(VassalUi.tabStripBg());
        phead.setPadding(dp(6), dp(4), dp(4), dp(0));
        ImageView picon = new ImageView(this);
        picon.setImageResource(R.drawable.ic_counter);
        phead.addView(picon, new LinearLayout.LayoutParams(dp(16), dp(16)));
        TextView pt = new TextView(this);
        pt.setText(" 棋子");
        pt.setTextColor(VassalUi.TEXT_DARK);
        pt.setTypeface(Typeface.DEFAULT_BOLD);
        pt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        pt.setPadding(dp(2), dp(4), dp(10), dp(4));
        pt.setBackground(VassalUi.tabSelectedBg());
        phead.addView(pt);
        View sp = new View(this);
        phead.addView(sp, new LinearLayout.LayoutParams(0, 1, 1f));
        phead.addView(mkSmallLink("关闭", v -> togglePalette()));
        palettePanel.addView(phead, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        paletteGroupScroll = new HorizontalScrollView(this);
        paletteGroupScroll.setHorizontalScrollBarEnabled(false);
        paletteGroupScroll.setBackgroundColor(0xFFDDDDDD);
        paletteGroupRow = new LinearLayout(this);
        paletteGroupRow.setOrientation(LinearLayout.HORIZONTAL);
        paletteGroupRow.setPadding(dp(3), dp(2), dp(3), dp(2));
        paletteGroupScroll.addView(paletteGroupRow, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        palettePanel.addView(paletteGroupScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        paletteGrid = new GridView(this);
        paletteGrid.setNumColumns(4);
        paletteGrid.setBackgroundColor(0xFFF4F4F4);
        paletteGrid.setVerticalSpacing(dp(2));
        paletteGrid.setHorizontalSpacing(dp(2));
        paletteGrid.setPadding(dp(3), dp(3), dp(3), dp(3));
        paletteGrid.setClipToPadding(false);
        paletteGrid.setSelector(new ColorDrawable(0x00000000));
        palettePanel.addView(paletteGrid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (int) (getResources().getDisplayMetrics().heightPixels * 0.5f), Gravity.BOTTOM);
        mapArea.addView(palettePanel, lp);
    }

    private TextView mkSmallLink(String text, View.OnClickListener l) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(VassalUi.TEXT_DARK);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setPadding(dp(10), dp(6), dp(10), dp(6));
        tv.setMinHeight(dp(34));
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(VassalUi.menuButtonBg());
        tv.setClickable(true);
        tv.setOnClickListener(l);
        return tv;
    }

    private void buildChatPanel() {
        chatPanel = new LinearLayout(this);
        chatPanel.setOrientation(LinearLayout.VERTICAL);
        chatPanel.setBackgroundColor(0xFFF0F0F0);
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setBackground(VassalUi.toolbarBg());
        head.setPadding(dp(8), dp(1), dp(3), dp(1));
        TextView ht = new TextView(this);
        ht.setText("聊天 / 日志");
        ht.setTextColor(VassalUi.TEXT_DARK);
        ht.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        head.addView(ht, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(mkSmallLink("清空", v -> {
            if (boardView != null) {
                boardView.getLogs().clear();
            }
            refreshChat();
        }));
        chatToggleBtn = mkSmallLink("收起", v -> toggleChat());
        head.addView(chatToggleBtn);
        chatPanel.addView(head, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        chatBody = new LinearLayout(this);
        chatBody.setOrientation(LinearLayout.VERTICAL);
        chatBody.setPadding(dp(4), dp(2), dp(4), dp(3));
        chatScroll = new ScrollView(this);
        chatScroll.setBackground(VassalUi.textAreaBg());
        chatScroll.setPadding(dp(4), dp(3), dp(4), dp(3));
        chatText = new TextView(this);
        chatText.setTextColor(Color.BLACK);
        chatText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        chatText.setLineSpacing(0f, 1.05f);
        chatScroll.addView(chatText, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        chatBody.addView(chatScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        chatInput = new EditText(this);
        chatInput.setSingleLine(true);
        chatInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        chatInput.setTextColor(Color.BLACK);
        chatInput.setHintTextColor(0xFF9A9A9A);
        chatInput.setHint("输入消息后回车发送…");
        chatInput.setBackground(VassalUi.textFieldBg());
        chatInput.setPadding(dp(8), dp(6), dp(8), dp(6));
        chatInput.setMinHeight(dp(38));
        chatInput.setImeOptions(EditorInfo.IME_ACTION_SEND);
        chatInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        chatInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND
                || (event != null && event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER
                    && event.getAction() == android.view.KeyEvent.ACTION_DOWN)) {
                sendChat();
                return true;
            }
            return false;
        });
        LinearLayout inputRow = new LinearLayout(this);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);
        inputRow.addView(chatInput, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button sendBtn = new Button(this);
        sendBtn.setText("发送");
        sendBtn.setAllCaps(false);
        VassalUi.styleButton(sendBtn, 12, this);
        sendBtn.setPadding(dp(10), dp(4), dp(10), dp(4));
        sendBtn.setMinHeight(dp(38));
        sendBtn.setMinimumHeight(dp(38));
        sendBtn.setOnClickListener(v -> sendChat());
        LinearLayout.LayoutParams sendLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sendLp.leftMargin = dp(4);
        inputRow.addView(sendBtn, sendLp);
        LinearLayout.LayoutParams inputLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        inputLp.setMargins(0, dp(2), 0, 0);
        chatBody.addView(inputRow, inputLp);
        chatPanel.addView(chatBody, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private int chatBaseHeight() {
        int sh = getResources().getDisplayMetrics().heightPixels;
        if (isLandscape()) {
            return Math.max(dp(104), (int) (sh * 0.22f));
        }
        return Math.max(dp(128), (int) (sh * 0.14f));
    }

    private void buildChatFab() {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText("聊天 ▴");
        VassalUi.styleButton(b, 12, this);
        b.setPadding(dp(12), dp(6), dp(12), dp(6));
        b.setMinHeight(dp(36));
        b.setMinimumHeight(dp(36));
        b.setElevation(dp(4));
        b.setVisibility(View.GONE);
        b.setOnClickListener(v -> toggleChat());
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM | Gravity.END);
        lp.rightMargin = dp(26);
        lp.bottomMargin = dp(24) + lastBottomInset;
        mapArea.addView(b, lp);
        chatFab = b;
    }

    private void updateChatFabLayout() {
        if (chatFab == null) {
            return;
        }
        ViewGroup.LayoutParams p = chatFab.getLayoutParams();
        if (p instanceof FrameLayout.LayoutParams) {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) p;
            boolean actionVisible = actionScroll != null
                && actionScroll.getVisibility() == View.VISIBLE;
            int bottom = dp(24);
            if (actionVisible) {
                int ah = actionScroll.getHeight();
                if (ah <= 0) ah = dp(36);
                bottom = ah + dp(8);
            }
            lp.rightMargin = dp(26);
            lp.bottomMargin = bottom + (chatCollapsed ? 0 : lastBottomInset);
            chatFab.setLayoutParams(lp);
        }
    }

    private void updateChatLayout() {
        if (chatPanel == null) {
            return;
        }
        int h = chatBaseHeight() + lastBottomInset;
        ViewGroup.LayoutParams lp = chatPanel.getLayoutParams();
        if (lp != null) {
            lp.height = h;
            chatPanel.setLayoutParams(lp);
        }
        if (mapArea != null) {
            mapArea.setPadding(0, 0, 0, chatCollapsed ? lastBottomInset : 0);
        }
        if (chatFab != null) {
            chatFab.setVisibility(chatCollapsed ? View.VISIBLE : View.GONE);
            updateChatFabLayout();
        }
    }

    private void refreshChat() {
        if (chatText == null) {
            return;
        }
        if (chatRefreshQueued) {
            return;
        }
        chatRefreshQueued = true;
        chatText.post(() -> {
            chatRefreshQueued = false;
            refreshChatNow();
        });
    }

    private void refreshChatNow() {
        if (chatText == null) {
            return;
        }
        SpannableStringBuilder sb = new SpannableStringBuilder();
        List<String> logs = boardView == null ? new ArrayList<String>() : boardView.getLogs();
        boolean html = chatterHtmlEnabled();
        for (String line : logs) {
            int start = sb.length();
            if (html && line != null && line.indexOf('<') >= 0 && line.indexOf('>') > 0) {
                try {
                    sb.append(android.text.Html.fromHtml(line, android.text.Html.FROM_HTML_MODE_LEGACY));
                } catch (Throwable t) {
                    sb.append(line);
                }
            } else {
                sb.append(line == null ? "" : line);
            }
            sb.append((char) 10);
            if (line != null && (line.startsWith("[系统]") || line.startsWith("[属性]"))) {
                sb.setSpan(new ForegroundColorSpan(COLOR_SYSTEM), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        chatText.setText(sb);
        chatScroll.post(() -> chatScroll.fullScroll(View.FOCUS_DOWN));
    }

    private void sendChat() {
        String msg = chatInput.getText().toString().trim();
        if (msg.isEmpty()) {
            return;
        }
        boardView.addChatMessage(msg);
        if (lan != null && lan.isConnected()) {
            lan.sendChat(msg);
        }
        if (online != null && online.isConnected()) {
            online.sendChat(msg);
        }
        chatInput.setText("");
    }

    private void toggleChat() {
        chatCollapsed = !chatCollapsed;
        if (chatPanel != null) {
            chatPanel.setVisibility(chatCollapsed ? View.GONE : View.VISIBLE);
        }
        if (chatBody != null) {
            chatBody.setVisibility(View.VISIBLE);
        }
        if (chatToggleBtn != null) {
            chatToggleBtn.setText("收起");
        }
        updateChatLayout();
        if (!chatCollapsed) {
            refreshChat();
        }
    }

    private boolean isLandscape() {
        return getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
    }

    private void updatePaletteLayout() {
        if (palettePanel == null) {
            return;
        }
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) palettePanel.getLayoutParams();
        int sw = getResources().getDisplayMetrics().widthPixels;
        int sh = getResources().getDisplayMetrics().heightPixels;
        int wantColumns;
        int wantGravity;
        int wantWidth;
        int wantHeight;
        if (isLandscape()) {
            wantGravity = Gravity.START | Gravity.TOP;
            wantWidth = Math.min(dp(320), (int) (sw * 0.28f));
            wantHeight = ViewGroup.LayoutParams.MATCH_PARENT;
            wantColumns = 3;
        } else {
            wantGravity = Gravity.BOTTOM;
            wantWidth = ViewGroup.LayoutParams.MATCH_PARENT;
            wantHeight = (int) (sh * 0.52f);
            wantColumns = 4;
        }
        if (wantColumns != paletteGridColumns) {
            paletteGridColumns = wantColumns;
            paletteGrid.setNumColumns(wantColumns);
        }
        if (wantGravity != paletteLpGravity || wantWidth != paletteLpWidth || wantHeight != paletteLpHeight) {
            paletteLpGravity = wantGravity;
            paletteLpWidth = wantWidth;
            paletteLpHeight = wantHeight;
            lp.gravity = wantGravity;
            lp.width = wantWidth;
            lp.height = wantHeight;
            palettePanel.setLayoutParams(lp);
        }
    }

    private void toggleOrientation() {
        boolean toPortrait = isLandscape();
        getSharedPreferences("vassal", MODE_PRIVATE).edit().putBoolean("portrait", toPortrait).apply();
        setRequestedOrientation(toPortrait ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT : ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        if (menuBar != null) {
            menuBar.post(() -> {
                updatePaletteLayout();
                updateChatLayout();
                if (toolbarRow != null) toolbarRow.requestLayout();
                relayoutToolbar();
            });
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (menuBar != null) {
            menuBar.post(() -> {
                updatePaletteLayout();
                updateChatLayout();
                if (toolbarRow != null) toolbarRow.requestLayout();
                relayoutToolbar();
                if (menuBar != null) menuBar.requestLayout();
            });
        }
    }

    private void buildPaletteGroups() {
        if (paletteGroupRow == null) {
            return;
        }
        paletteGroupRow.removeAllViews();
        paletteGroup = "";
        if (module == null) {
            return;
        }
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (VmodModule.PalettePiece pp : module.palette) {
            String g = pp.group == null || pp.group.isEmpty() ? "未分组" : pp.group;
            counts.put(g, counts.getOrDefault(g, 0) + 1);
        }
        addPaletteGroupChip("全部(" + module.palette.size() + ")", "");
        for (Map.Entry<String, Integer> en : counts.entrySet()) {
            addPaletteGroupChip(en.getKey() + "(" + en.getValue() + ")", en.getKey());
        }
        paletteGroupScroll.post(() -> paletteGroupScroll.scrollTo(0, 0));
    }

    private void addPaletteGroupChip(String text, final String group) {
        TextView chip = new TextView(this);
        chip.setText(text);
        chip.setTextColor(group.equals(paletteGroup) ? VassalUi.ACCENT : VassalUi.TEXT_DARK);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        chip.setSingleLine(true);
        chip.setPadding(dp(10), dp(6), dp(10), dp(6));
        chip.setMinHeight(dp(34));
        chip.setGravity(Gravity.CENTER);
        chip.setBackground(group.equals(paletteGroup) ? VassalUi.tabSelectedBg() : VassalUi.menuButtonBg());
        chip.setClickable(true);
        chip.setOnClickListener(v -> {
            paletteGroup = group;
            refreshPaletteChips();
            applyPaletteFilter();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(1), 0, dp(1), 0);
        paletteGroupRow.addView(chip, lp);
    }

    private void refreshPaletteChips() {
        if (paletteGroupRow == null) {
            return;
        }
        for (int i = 0; i < paletteGroupRow.getChildCount(); i++) {
            View v = paletteGroupRow.getChildAt(i);
            if (!(v instanceof TextView)) {
                continue;
            }
            TextView tv = (TextView) v;
            CharSequence cs = tv.getText();
            String label = cs == null ? "" : cs.toString();
            int open = label.lastIndexOf('(');
            String name = open > 0 ? label.substring(0, open) : label;
            boolean selected = paletteGroup.isEmpty() ? name.equals("全部") : name.equals(paletteGroup);
            tv.setTextColor(selected ? VassalUi.ACCENT : VassalUi.TEXT_DARK);
            tv.setBackground(selected ? VassalUi.tabSelectedBg() : VassalUi.menuButtonBg());
        }
    }

    private void applyPaletteFilter() {
        paletteItems.clear();
        if (module != null) {
            if (paletteGroup.isEmpty()) {
                paletteItems.addAll(module.palette);
            } else {
                for (VmodModule.PalettePiece pp : module.palette) {
                    String g = pp.group == null || pp.group.isEmpty() ? "未分组" : pp.group;
                    if (paletteGroup.equals(g)) {
                        paletteItems.add(pp);
                    }
                }
            }
        }
        if (paletteGrid != null) {
            paletteGrid.setAdapter(new PaletteAdapter());
            paletteGrid.setSelection(0);
        }
    }

    private void togglePalette() {
        boolean show = palettePanel.getVisibility() != View.VISIBLE;
        if (show) {
            updatePaletteLayout();
            palettePanel.setVisibility(View.VISIBLE);
            setActionBarVisible(false);
        } else {
            palettePanel.setVisibility(View.GONE);
            if (boardView.getSelected() != null) {
                onSelectionChanged(boardView.getSelected());
            }
        }
        if (paletteButton != null) {
            paletteButton.setSelected(show);
        }
        updateChatFabLayout();
    }

    private void onModuleLoaded(VmodModule m) {
        module = m;
        String title = m.name == null || m.name.isEmpty() ? m.file.getName() : m.displayName();
        if (m.version != null && !m.version.isEmpty()) {
            title = title + "  v" + m.version;
        }
        titleView.setText(title);
        Log.i(TAG, "loaded module=" + m.name + " maps=" + m.maps.size() + " palette=" + m.palette.size() + " toolbar=" + m.toolbar.size());
        if (m.i18n.isActive()) {
            Log.i(TAG, "module translation=" + m.i18n.localeTag() + " bundles=" + m.i18n.loadedBundles());
            boardView.addLog("[系统] 已加载模块翻译：" + m.i18n.localeTag()
                + (m.i18n.loadedBundles().isEmpty() ? "" : "（" + TextUtils.join("，", m.i18n.loadedBundles()) + "）"));
        }
        if (!m.modulePlugins.isEmpty() || !m.pluginClassArchives.isEmpty()) {
            Log.i(TAG, "plugin components=" + m.modulePlugins + " classArchives=" + m.pluginClassArchives);
            boardView.addLog("[系统] 已识别模块插件/扩展：XML 与资源组件已并入；Android 原生层不执行 JVM .class 字节码"
                + (m.pluginClassArchives.isEmpty() ? "" : "（" + TextUtils.join("，", m.pluginClassArchives) + "）"));
        }
        if (!m.loadWarnings.isEmpty()) {
            boardView.addLog("[系统] 已跳过 " + m.loadWarnings.size() + " 个无法识别的自定义/异常组件，游戏仍可继续");
        }
        boardView.setSaveDir(new File(getFilesDir(), "saves"));
        VmodModule.MapDef mainMap = m.getMainMap();
        boardView.setModule(m, mainMap);
        boardView.setLocalPlayerId(onlinePlayerId());
        applyGlobalOptionPrefs();
        addModuleToolbarButtons();
        buildPaletteGroups();
        applyPaletteFilter();
        if (mainMap == null) {
            Toast.makeText(this, "模块中没有可用的地图", Toast.LENGTH_LONG).show();
        }
        if (pendingSavedPath != null && !pendingSavedPath.isEmpty()) {
            final String sp = pendingSavedPath;
            pendingSavedPath = null;
            loadSavedGameFromLibrary(new File(sp));
            return;
        }
        showStartSetupDialog();
    }

    /** Launch a saved game chosen on the library home page (skips the start setup wizard). */
    private void loadSavedGameFromLibrary(final File savedFile) {
        if (savedFile == null || !savedFile.isFile()) {
            toast("存档文件不存在");
            showStartSetupDialog();
            return;
        }
        boardView.setLocalPlayerId(onlinePlayerId());
        boardView.setLocalPlayer(currentPlayerName(), currentPlayerSide());
        new Thread(() -> {
            try {
                final byte[] data = java.nio.file.Files.readAllBytes(savedFile.toPath());
                final VsavLoader.Result res = VsavLoader.load(module, data);
                ui.post(() -> {
                    if (res.loaded && boardView.loadExternalGame(res.piecesByMap, res.containers,
                        res.turnStates, res.clockCommands, savedFile.getName()) > 0) {
                        dismissStartSetup();
                        refreshChat();
                        if (res.skipped > 0) {
                            boardView.addLog("[系统] 存档中 " + res.skipped + " 个自定义/异常棋子已跳过，游戏可继续");
                        }
                        boardView.addLog("[系统] 已从存档库载入：" + savedFile.getName());
                        refreshChat();
                    } else {
                        fallbackToDefaultSetup(savedFile.getName(), res.error.isEmpty() ? "无棋子" : res.error);
                    }
                });
            } catch (Throwable t) {
                Log.e(TAG, "read saved game failed", t);
                fallbackToDefaultSetup(savedFile.getName(), String.valueOf(t));
            }
        }).start();
    }

    private void addModuleToolbarButtons() {
        if (module == null) {
            return;
        }
        int added = 0;
        VmodModule.MapDef mainMap = module.getMainMap();
        if (markUnmovedBtn != null) {
            if (mainMap != null && !"Never".equalsIgnoreCase(mainMap.markMovedOption)) {
                Drawable muIcon = toolbarIcon(mainMap.markUnmovedIcon);
                String muText = mainMap.markUnmovedText == null ? "" : mainMap.markUnmovedText;
                if (muText.isEmpty()) muText = "标记未移动";
                markUnmovedBtn.setText(muText);
                applyToolbarIcon(markUnmovedBtn, muIcon, muText,
                    mainMap.markUnmovedTooltip == null || mainMap.markUnmovedTooltip.isEmpty()
                        ? "标记未移动" : mainMap.markUnmovedTooltip);
                markUnmovedBtn.setVisibility(View.VISIBLE);
                toolbarRow.addView(markUnmovedBtn, moduleInsertIndex++);
                added++;
            }
        }
        String mainMapName = mainMap != null && mainMap.name != null ? mainMap.name : "";
        // ToolbarMenu entries fold the referenced sibling buttons into a popup (with
        // nested submenus); those buttons must not also appear on the toolbar itself.
        final java.util.Set<VmodModule.ToolbarDef> menuHidden =
            java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<VmodModule.ToolbarDef, Boolean>());
        for (String scope : new String[]{"", mainMapName}) {
            Map<VmodModule.ToolbarDef, List<VmodModule.ToolbarDef>> children = buildToolbarMenuChildren(scope);
            for (List<VmodModule.ToolbarDef> kids : children.values()) {
                menuHidden.addAll(kids);
            }
        }
        for (final VmodModule.ToolbarDef td : module.toolbar) {
            // Show module-level tools, plus tools that live on the main map's own
            // toolbar. Tools belonging to other maps belong to those map windows.
            if (td.mapName != null && !td.mapName.isEmpty() && !td.mapName.equals(mainMapName)) {
                continue;
            }
            if (menuHidden.contains(td)) {
                continue;
            }
            String label = toolbarButtonLabel(td);
            Drawable tdIcon = toolbarIconFor(td);
            if (label.isEmpty() && tdIcon == null) {
                continue;
            }
            Button b = mkToolbarButton(0, label, v -> performToolbarAction(td));
            applyToolbarIcon(b, tdIcon, label, toolbarDescription(td));
            toolbarRow.addView(b, moduleInsertIndex++);
            added++;
        }
        if (module.ocs.present) {
            Button ocsCmd = mkToolbarButton(0, "Command...", v -> showOcsCommandDialog());
            applyToolbarIcon(ocsCmd, null, "Command...", "Take/Resign command of a side");
            toolbarRow.addView(ocsCmd, moduleInsertIndex++);
            added++;
            final VmodModule.MapDef vm = module.getMainMap();
            if (vm != null && vm.viewsEnabled) {
                Button viewsBtn = mkToolbarButton(0, "Views...", v -> showOcsViewsDialog(vm));
                applyToolbarIcon(viewsBtn, null, "Views...", "Map views");
                toolbarRow.addView(viewsBtn, moduleInsertIndex++);
                added++;
            }
        }
        for (final VmodModule.RsrButtonDef rb : module.rsrButtons) {
            if (rb == null) continue;
            String label = rb.text == null ? "" : rb.text;
            Drawable rbIcon = toolbarIcon(rb.icon);
            if (label.isEmpty() && rbIcon == null) label = rb.name == null ? "Rsr" : rb.name;
            final String param = rb.buttonParam == null ? "" : rb.buttonParam;
            Button btn = mkToolbarButton(0, label, v -> {
                if (boardView != null) boardView.performRsrButton(param, false);
            });
            btn.setOnLongClickListener(v -> {
                if (boardView != null) boardView.performRsrButton(param, true);
                return true;
            });
            String rbDesc = rb.tooltip == null || rb.tooltip.isEmpty() ? rb.name : rb.tooltip;
            applyToolbarIcon(btn, rbIcon, label, rbDesc);
            toolbarRow.addView(btn, moduleInsertIndex++);
            added++;
        }
        for (final VmodModule.ChangePropertyButtonDef cb : module.changePropertyButtons) {
            if (cb == null) continue;
            String label = cb.text == null ? "" : cb.text.trim();
            Drawable cbIcon = toolbarIcon(cb.icon);
            // Desktop ChangePropertyButton is a LaunchButton: empty text + empty
            // icon is invisible (hotkey still works), while empty text + icon is
            // rendered as an icon-only button.
            if (label.isEmpty() && cbIcon == null) continue;
            Button b = mkToolbarButton(0, label, v -> boardView.performChangePropertyButton(cb));
            String desc = cb.tooltip == null ? "" : cb.tooltip;
            if (desc.isEmpty()) desc = cb.description == null ? "" : cb.description;
            if (desc.isEmpty()) desc = cb.propertyName == null ? "" : cb.propertyName;
            applyToolbarIcon(b, cbIcon, label, desc);
            toolbarRow.addView(b, moduleInsertIndex++);
            added++;
        }
        turnTrackerButtons.clear();
        if (boardView != null) {
            final List<TurnTrackerModel> trackers = boardView.getTurnTrackers();
            for (int i = 0; i < trackers.size(); i++) {
                final int trackerIndex = i;
                final TurnTrackerModel tm = trackers.get(i);
                String ttLabel = turnTrackerButtonLabel(tm);
                Button b = mkToolbarButton(0, ttLabel,
                    v -> showTurnTrackerDialog(trackerIndex));
                Drawable ttIcon = toolbarIcon(tm.icon);
                applyToolbarIcon(b, ttIcon, ttLabel, ttLabel);
                turnTrackerButtons.add(b);
                toolbarRow.addView(b, moduleInsertIndex++);
                added++;
            }
        }
        privateMapButtons.clear();
        privateMapButtonDefs.clear();
        for (final VmodModule.MapDef md : module.maps) {
            if (!md.launch) {
                continue;
            }
            String label = md.buttonName == null ? "" : md.buttonName;
            Drawable mapIcon = toolbarIcon(md.buttonIcon);
            if (label.isEmpty() && mapIcon == null) {
                continue;
            }
            Button b = mkToolbarButton(0, label, v -> {
                if (boardView == null) return;
                if (md.privateMap && !boardView.isPrivateMapVisible(md)) {
                    toast("该私有地图仅对指定阵营可见");
                    return;
                }
                boardView.toggleMapWindow(md);
            });
            String mapDesc = md.buttonTooltip == null ? "" : md.buttonTooltip;
            if (mapDesc.isEmpty()) mapDesc = md.buttonName == null || md.buttonName.isEmpty() ? md.displayName() : md.buttonName;
            applyToolbarIcon(b, mapIcon, label, mapDesc);
            if (md.privateMap) {
                privateMapButtons.add(b);
                privateMapButtonDefs.add(md);
            }
            toolbarRow.addView(b, moduleInsertIndex++);
            added++;
        }
        refreshPrivateMapButtons();
        chessClockButton = null;
        if (boardView != null && boardView.getChessClock() != null) {
            final VASSAL.android.player.ChessClockModel cc = boardView.getChessClock();
            String cLabel = cc.buttonText == null || cc.buttonText.isEmpty() ? "棋钟" : cc.buttonText;
            Button cbBtn = mkToolbarButton(0, cLabel, v -> showChessClockDialog());
            chessClockButton = cbBtn;
            Drawable cIcon = toolbarIcon(cc.icon);
            applyToolbarIcon(cbBtn, cIcon, cLabel, cLabel);
            toolbarRow.addView(chessClockButton, moduleInsertIndex++);
            added++;
        }
        if (mainMap != null) {
            final VmodModule.MapDef md = mainMap;
            for (int li = 0; li < md.losThreads.size(); li++) {
                final int losIndex = li;
                final VmodModule.LosThreadDef lt = md.losThreads.get(li);
                String label = lt.label == null || lt.label.isEmpty() ? lt.name : lt.label;
                if (label == null || label.isEmpty()) label = "LOS";
                Button lb = mkToolbarButton(0, label, v -> {
                    if (boardView != null) boardView.toggleLosThread(md, losIndex);
                });
                Drawable losIcon = toolbarIcon(lt.icon);
                applyToolbarIcon(lb, losIcon, label, lt.tooltip == null || lt.tooltip.isEmpty() ? label : lt.tooltip);
                toolbarRow.addView(lb, moduleInsertIndex++);
                added++;
            }
        }
        if (mainMap != null) {
            final VmodModule.MapDef md = mainMap;
            for (final VmodModule.MapButtonDef mb : md.mapButtons) {
                if (mb == null) continue;
                String label = mb.buttonText == null ? "" : mb.buttonText;
                Drawable mbi = toolbarIcon(mb.icon);
                if (label.isEmpty() && mbi == null) continue;
                Button b = mkToolbarButton(0, label, v -> handleMapButton(md, mb));
                String desc = mb.tooltip == null ? "" : mb.tooltip;
                if (desc.isEmpty()) desc = mb.buttonText == null || mb.buttonText.isEmpty() ? mb.type : mb.buttonText;
                applyToolbarIcon(b, mbi, label, desc);
                toolbarRow.addView(b, moduleInsertIndex++);
                added++;
            }
            // MapShader toggle buttons (alwaysOn shaders have no button).
            for (final VmodModule.MapShaderDef ms : md.mapShaders) {
                if (ms == null || ms.alwaysOn) continue;
                String label = ms.buttonText == null ? "" : ms.buttonText;
                Drawable si = toolbarIcon(ms.icon);
                if (label.isEmpty() && si == null) continue;
                final Button sb = mkToolbarButton(0, label, v -> {
                    if (boardView == null) return;
                    boardView.toggleMapShader(ms, md);
                    v.setSelected(ms.visible);
                    v.setAlpha(ms.visible ? 1f : 0.6f);
                });
                String desc = ms.tooltip == null || ms.tooltip.isEmpty() ? (ms.name == null ? "" : ms.name) : ms.tooltip;
                applyToolbarIcon(sb, si, label, desc);
                sb.setSelected(ms.visible);
                sb.setAlpha(ms.visible ? 1f : 0.6f);
                toolbarRow.addView(sb, moduleInsertIndex++);
                added++;
            }
            // LayeredPieceCollection LayerControl buttons.
            for (final VmodModule.LayerControlDef lc : md.layerControls) {
                if (lc == null) continue;
                String label = lc.buttonText == null ? "" : lc.buttonText;
                Drawable li = toolbarIcon(lc.icon);
                if (label.isEmpty() && li == null) continue;
                Button lb = mkToolbarButton(0, label, v -> {
                    if (boardView == null) return;
                    boardView.handleLayerControl(md, lc);
                });
                String desc = lc.tooltip == null || lc.tooltip.isEmpty() ? (lc.name == null ? "" : lc.name) : lc.tooltip;
                applyToolbarIcon(lb, li, label, desc);
                toolbarRow.addView(lb, moduleInsertIndex++);
                added++;
            }
            if (md.globalMap != null) {
                final VmodModule.GlobalMapDef gm = md.globalMap;
                String label = gm.buttonText == null ? "" : gm.buttonText;
                Drawable gi = toolbarIcon(gm.icon);
                if (!label.isEmpty() || gi != null) {
                    Button gb = mkToolbarButton(0, label, v -> showGlobalMapDialog(md));
                    applyToolbarIcon(gb, gi, label, gm.tooltip == null || gm.tooltip.isEmpty() ? "总览" : gm.tooltip);
                    toolbarRow.addView(gb, moduleInsertIndex++);
                    added++;
                }
            }
            // Flares are triggered by Alt+click on desktop; on touch devices we
            // expose a small toolbar entry as well as long-press on empty map.
            if (!md.flares.isEmpty()) {
                Button fb = mkToolbarButton(0, "信号弹", v -> {
                    if (boardView == null) return;
                    float[] vp = boardView.mainViewportWorld();
                    float fx = (vp[0] + vp[2]) / 2f;
                    float fy = (vp[1] + vp[3]) / 2f;
                    boardView.triggerFlare(md, fx, fy);
                });
                toolbarRow.addView(fb, moduleInsertIndex++);
                added++;
            }
        }
        for (final VmodModule.InventoryDef inv : module.inventories) {
            String label = inv.buttonText == null ? "" : inv.buttonText;
            Drawable invIcon = toolbarIcon(inv.icon);
            if (label.isEmpty() && invIcon == null) continue;
            Button ib = mkToolbarButton(0, label, v -> showInventoryDialog(inv));
            String desc = inv.tooltip == null || inv.tooltip.isEmpty() ? inv.name : inv.tooltip;
            applyToolbarIcon(ib, invIcon, label, desc);
            toolbarRow.addView(ib, moduleInsertIndex++);
            added++;
        }
        for (final VmodModule.ModuleWindowDef wd : module.windows) {
            boolean notes = "NotesWindow".equals(wd.type);
            if (!notes && wd.items.isEmpty() && wd.charts.isEmpty()) {
                continue;
            }
            String label = wd.text == null ? "" : wd.text;
            Drawable wdIcon = toolbarIcon(wd.icon);
            if (label.isEmpty() && wdIcon == null) {
                label = wd.displayName();
            }
            if (label.isEmpty() && wdIcon == null) {
                continue;
            }
            Button b = mkToolbarButton(0, label,
                v -> {
                    if ("NotesWindow".equals(wd.type)) {
                        showNotesWindow(wd);
                    } else {
                        showModuleWindow(wd);
                    }
                });
            applyToolbarIcon(b, wdIcon, label, wd.tooltip == null || wd.tooltip.isEmpty() ? wd.displayName() : wd.tooltip);
            toolbarRow.addView(b, moduleInsertIndex++);
            added++;
        }
        if (added > 0) {
            toolbarRow.addView(makeSeparator(), moduleInsertIndex++);
        }
        toolbarRow.requestLayout();
        toolbarScroll.requestLayout();
        relayoutToolbar();
    }

    private static boolean isToolbarMenuType(String type) {
        return "ToolbarMenu".equals(type) || "MultiActionButton".equals(type);
    }

    private String toolbarLabel(VmodModule.ToolbarDef td) {
        if (td == null) return "";
        if (td.text != null && !td.text.isEmpty()) return td.text;
        if (td.buttonText != null && !td.buttonText.isEmpty()) return td.buttonText;
        return "";
    }

    private String toolbarButtonLabel(VmodModule.ToolbarDef td) {
        String label = toolbarLabel(td);
        if ("ToolbarMenu".equals(td.type) && !label.isEmpty()) return label + " ▾";
        return label;
    }

    private String toolbarDescription(VmodModule.ToolbarDef td) {
        if (td == null) return "";
        if (td.tooltip != null && !td.tooltip.isEmpty()) return td.tooltip;
        if (td.displayName() != null && !td.displayName().isEmpty()) return td.displayName();
        if (td.description != null && !td.description.isEmpty()) return td.description;
        return "";
    }

    private boolean toolbarDefMatchesItem(VmodModule.ToolbarDef td, String item) {
        if (td == null || item == null || item.isEmpty()) return false;
        if (item.equals(td.text) || item.equals(td.buttonText) || item.equals(td.name)) return true;
        if (item.equals(toolbarLabel(td))) return true;
        if ("ToolbarMenu".equals(td.type) && ("Menu".equals(item) || "菜单".equals(item))) return true;
        return false;
    }

    /**
     * Build ToolbarMenu child mapping for one toolbar scope ("" = module-level, or a map
     * name), mirroring desktop ToolbarMenu.buildMenu which looks sibling buttons up by text.
     */
    private Map<VmodModule.ToolbarDef, List<VmodModule.ToolbarDef>> buildToolbarMenuChildren(String scopeName) {
        Map<VmodModule.ToolbarDef, List<VmodModule.ToolbarDef>> children = new LinkedHashMap<>();
        if (module == null) return children;
        String scope = scopeName == null ? "" : scopeName;
        List<VmodModule.ToolbarDef> defs = new ArrayList<>();
        for (VmodModule.ToolbarDef td : module.toolbar) {
            if (td == null) continue;
            String tm = td.mapName == null ? "" : td.mapName;
            if (tm.equals(scope)) defs.add(td);
        }
        for (VmodModule.ToolbarDef menu : defs) {
            if (!isToolbarMenuType(menu.type)) continue;
            List<VmodModule.ToolbarDef> kids = new ArrayList<>();
            for (String item : Seq.split(menu.menuItems == null ? "" : menu.menuItems, ',')) {
                if (item == null || item.trim().isEmpty()) continue;
                String want = item.trim();
                for (VmodModule.ToolbarDef cand : defs) {
                    if (cand == menu || kids.contains(cand)) continue;
                    if (toolbarDefMatchesItem(cand, want)) {
                        kids.add(cand);
                        break;
                    }
                }
            }
            children.put(menu, kids);
        }
        return children;
    }

    private void showToolbarMenuTree(final VmodModule.ToolbarDef menu) {
        if (menu == null || module == null) return;
        String scope = menu.mapName == null ? "" : menu.mapName;
        Map<VmodModule.ToolbarDef, List<VmodModule.ToolbarDef>> children = buildToolbarMenuChildren(scope);
        showToolbarMenuDialog(menu, children);
    }

    private void showToolbarMenuDialog(final VmodModule.ToolbarDef menu,
                                       final Map<VmodModule.ToolbarDef, List<VmodModule.ToolbarDef>> model) {
        if (menu == null) return;
        List<VmodModule.ToolbarDef> kids = model == null ? null : model.get(menu);
        String title = toolbarLabel(menu);
        if (title.isEmpty()) title = "菜单";
        if (kids == null || kids.isEmpty()) {
            toast("菜单「" + title + "」没有可执行项");
            return;
        }
        final List<String> labels = new ArrayList<>();
        final Drawable[] icons = new Drawable[kids.size()];
        for (int i = 0; i < kids.size(); i++) {
            VmodModule.ToolbarDef c = kids.get(i);
            String l = toolbarLabel(c);
            if (l.isEmpty()) l = toolbarDescription(c);
            if (l.isEmpty()) l = c.type == null ? "操作" : c.type;
            if ("ToolbarMenu".equals(c.type)) l = l + " ▸";
            labels.add(l);
            Drawable icon = moduleIconDrawable(c.icon, 16);
            icons[i] = icon;
        }
        new VassalDialog.Builder(this)
            .setTitle(title)
            .setItems(labels.toArray(new String[0]), (d, w) -> {
                VmodModule.ToolbarDef c = kids.get(w);
                if (c == null) return;
                if ("ToolbarMenu".equals(c.type)) {
                    showToolbarMenuDialog(c, model);
                } else {
                    performToolbarAction(c);
                }
            })
            .setItemIcons(icons)
            .show();
    }

    private void performToolbarAction(VmodModule.ToolbarDef def) {
        if (def == null) {
            return;
        }
        if ("RandomTextButton".equals(def.type)) {
            rollRandomText(def);
        } else if ("DiceButton".equals(def.type) || "SpecialDiceButton".equals(def.type)
            || "AnimatedDiceButton".equals(def.type) || "InternetDiceButton".equals(def.type)) {
            rollDice(def);
        } else if ("ToolbarMenu".equals(def.type)) {
            showToolbarMenuTree(def);
        } else if ("MultiActionButton".equals(def.type)) {
            runMultiActionButton(def);
        } else if ("DoActionButton".equals(def.type)) {
            executeDoActionButton(def);
        } else if ("HidePiecesButton".equals(def.type)) {
            boolean now = !boardView.isPiecesVisible();
            boardView.setPiecesVisible(now);
            boardView.addLog(now ? "[系统] 已显示棋子" : "[系统] 已隐藏棋子");
            refreshChat();
        } else if ("GlobalKeyCommand".equals(def.type)) {
            applyGlobalKeyCommand(def);
        } else {
            toast("暂不支持该模块工具栏按钮：" + def.type);
        }
    }

    private void refreshPrivateMapButtons() {
        if (boardView == null) return;
        for (int i = 0; i < privateMapButtons.size() && i < privateMapButtonDefs.size(); i++) {
            Button b = privateMapButtons.get(i);
            if (b == null) continue;
            boolean visible = boardView.isPrivateMapVisible(privateMapButtonDefs.get(i));
            b.setEnabled(visible);
            b.setAlpha(visible ? 1f : 0.45f);
        }
    }

    private void showInventoryDialog(final VmodModule.InventoryDef inv) {
        if (inv == null || boardView == null) return;
        if (inv.avlStats) {
            final String summary = boardView.buildAvlInventorySummary(inv);
            TextView view = new TextView(this);
            view.setText(summary);
            view.setTextColor(VassalUi.TEXT_DARK);
            view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            view.setPadding(dp(10), dp(8), dp(10), dp(8));
            view.setTextIsSelectable(true);
            new VassalDialog.Builder(this)
                .setTitle(inv.name == null || inv.name.isEmpty() ? "VPs" : inv.name)
                .setView(view)
                .setPositiveButton("关闭", null)
                .show();
            return;
        }
        final List<String> lines = boardView.buildInventoryLines(inv);
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            if (line != null) sb.append(line).append('\n');
        }
        TextView view = new TextView(this);
        view.setText(sb.length() == 0 ? "（没有符合条件的棋子）" : sb.toString());
        view.setTextColor(VassalUi.TEXT_DARK);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        view.setPadding(dp(10), dp(8), dp(10), dp(8));
        view.setTextIsSelectable(true);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(0xFFFFFFFF);
        sv.addView(view, new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(360));
        new VassalDialog.Builder(this)
            .setTitle(inv.name == null || inv.name.isEmpty() ? "清单" : inv.name)
            .setView(sv)
            .setPositiveButton("刷新", (d, w) -> showInventoryDialog(inv))
            .setNegativeButton("关闭", null)
            .show();
    }

    private String turnTrackerButtonLabel(TurnTrackerModel tm) {
        if (tm == null) return "回合";
        String base = tm.buttonText == null ? "" : tm.buttonText;
        if (base.isEmpty()) base = tm.name == null ? "" : tm.name;
        if (base.isEmpty()) base = "回合";
        String turn = tm.getTurnString();
        if (turn == null || turn.trim().isEmpty()) return base;
        return base + " " + turn.trim();
    }

    private void refreshTurnTrackerButtons() {
        if (boardView == null) return;
        List<TurnTrackerModel> trackers = boardView.getTurnTrackers();
        for (int i = 0; i < turnTrackerButtons.size() && i < trackers.size(); i++) {
            Button b = turnTrackerButtons.get(i);
            if (b != null) b.setText(turnTrackerButtonLabel(trackers.get(i)));
        }
    }

    private void rebuildTurnTrackerValueControls(int index) {
        if (turnTrackerValuesBox == null || boardView == null) return;
        List<TurnTrackerModel> trackers = boardView.getTurnTrackers();
        if (index < 0 || index >= trackers.size()) return;
        TurnTrackerModel tm = trackers.get(index);
        turnTrackerValuesBox.removeAllViews();
        turnTrackerValueInputs.clear();
        List<TurnTrackerModel.Level> chain = tm.getActiveChildLevels();
        for (TurnTrackerModel.Level level : chain) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, dp(3), 0, dp(2));
            TextView label = new TextView(this);
            label.setText((level.name == null || level.name.isEmpty() ? tm.name : level.name));
            label.setTextColor(VassalUi.TEXT_MUTED);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            row.addView(label, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            if (level.counter) {
                EditText edit = onlineEditText("数值", level.getValueString());
                edit.setInputType(android.text.InputType.TYPE_CLASS_NUMBER
                    | android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);
                row.addView(edit, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                turnTrackerValueInputs.add(edit);
            } else {
                android.widget.Spinner spinner = new android.widget.Spinner(this);
                List<String> items = new ArrayList<>();
                for (String s : level.list) items.add(s == null ? "" : s);
                android.widget.ArrayAdapter<String> adapter = new android.widget.ArrayAdapter<>(
                    this, android.R.layout.simple_spinner_item, items);
                adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                spinner.setAdapter(adapter);
                if (level.current >= 0 && level.current < items.size()) {
                    spinner.setSelection(level.current);
                }
                row.addView(spinner, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                turnTrackerValueInputs.add(spinner);
            }
            turnTrackerValuesBox.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
    }

    private void applyTurnTrackerValues(int index) {
        if (boardView == null) return;
        List<String> values = new ArrayList<>();
        for (View v : turnTrackerValueInputs) {
            if (v instanceof EditText) {
                values.add(((EditText) v).getText().toString().trim());
            } else if (v instanceof android.widget.Spinner) {
                Object sel = ((android.widget.Spinner) v).getSelectedItem();
                values.add(sel == null ? "" : String.valueOf(sel));
            }
        }
        boardView.turnTrackerSetValues(index, values);
    }

    private void updateTurnTrackerDialog() {
        if (turnTrackerDialog == null || !turnTrackerDialog.isShowing() || boardView == null) return;
        List<TurnTrackerModel> trackers = boardView.getTurnTrackers();
        if (turnTrackerDialogIndex < 0 || turnTrackerDialogIndex >= trackers.size()) {
            turnTrackerDialog.dismiss();
            return;
        }
        TurnTrackerModel tm = trackers.get(turnTrackerDialogIndex);
        if (turnTrackerDialogText != null) {
            turnTrackerDialogText.setText(tm.getTurnString());
        }
        rebuildTurnTrackerValueControls(turnTrackerDialogIndex);
    }

    private void showTurnTrackerDialog(final int index) {
        if (boardView == null) return;
        final List<TurnTrackerModel> trackers = boardView.getTurnTrackers();
        if (index < 0 || index >= trackers.size()) return;
        if (turnTrackerDialog != null) {
            turnTrackerDialog.dismiss();
            turnTrackerDialog = null;
        }
        turnTrackerDialogIndex = index;
        final TurnTrackerModel tm = trackers.get(index);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), dp(4));

        turnTrackerDialogText = new TextView(this);
        turnTrackerDialogText.setText(tm.getTurnString());
        turnTrackerDialogText.setTextColor(VassalUi.TEXT_DARK);
        turnTrackerDialogText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        turnTrackerDialogText.setTypeface(Typeface.DEFAULT_BOLD);
        turnTrackerDialogText.setGravity(Gravity.CENTER);
        turnTrackerDialogText.setPadding(0, dp(4), 0, dp(10));
        box.addView(turnTrackerDialogText, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (tm.levels.size() > 1) {
            LinearLayout levelRow = new LinearLayout(this);
            levelRow.setOrientation(LinearLayout.HORIZONTAL);
            levelRow.setGravity(Gravity.CENTER_VERTICAL);
            TextView levelLabel = new TextView(this);
            levelLabel.setText("当前层级：");
            levelLabel.setTextColor(VassalUi.TEXT_MUTED);
            levelLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            levelRow.addView(levelLabel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            final android.widget.Spinner levelSpinner = new android.widget.Spinner(this);
            List<String> levelNames = new ArrayList<>();
            for (TurnTrackerModel.Level l : tm.levels) {
                levelNames.add(l.name == null || l.name.isEmpty() ? "层级" : l.name);
            }
            android.widget.ArrayAdapter<String> levelAdapter = new android.widget.ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, levelNames);
            levelAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            levelSpinner.setAdapter(levelAdapter);
            if (tm.currentLevel >= 0 && tm.currentLevel < tm.levels.size()) {
                levelSpinner.setSelection(tm.currentLevel);
            }
            levelSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                    if (boardView == null) return;
                    List<TurnTrackerModel> current = boardView.getTurnTrackers();
                    if (turnTrackerDialogIndex < 0 || turnTrackerDialogIndex >= current.size()) return;
                    if (position != current.get(turnTrackerDialogIndex).currentLevel) {
                        boardView.turnTrackerSetCurrentLevel(turnTrackerDialogIndex, position);
                    }
                }

                @Override
                public void onNothingSelected(android.widget.AdapterView<?> parent) {
                }
            });
            levelRow.addView(levelSpinner, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            box.addView(levelRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setPadding(0, dp(4), 0, dp(4));
        Button prev = mkToolbarButton(0, "◀ 上一", v -> boardView.turnTrackerPrev(index));
        Button next = mkToolbarButton(0, "下一 ▶", v -> boardView.turnTrackerNext(index));
        prev.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        next.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        prev.setMinHeight(dp(42));
        prev.setMinimumHeight(dp(42));
        next.setMinHeight(dp(42));
        next.setMinimumHeight(dp(42));
        if (tm.fwdOnly) {
            prev.setEnabled(false);
            prev.setAlpha(0.45f);
        }
        LinearLayout.LayoutParams lpPrev = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lpPrev.setMargins(dp(2), 0, dp(4), 0);
        LinearLayout.LayoutParams lpNext = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lpNext.setMargins(dp(4), 0, dp(2), 0);
        nav.addView(prev, lpPrev);
        nav.addView(next, lpNext);
        box.addView(nav, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView setLabel = new TextView(this);
        setLabel.setText("直接设置当前层级数值");
        setLabel.setTextColor(VassalUi.TEXT_MUTED);
        setLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        setLabel.setPadding(0, dp(4), 0, dp(2));
        box.addView(setLabel, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView sv = new ScrollView(this);
        turnTrackerValuesBox = new LinearLayout(this);
        turnTrackerValuesBox.setOrientation(LinearLayout.VERTICAL);
        sv.addView(turnTrackerValuesBox, new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(170));
        box.addView(sv, svLp);
        rebuildTurnTrackerValueControls(index);

        Button apply = mkToolbarButton(0, "应用设置", v -> applyTurnTrackerValues(index));
        apply.setMinHeight(dp(40));
        apply.setMinimumHeight(dp(40));
        box.addView(apply, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        turnTrackerDialog = new VassalDialog.Builder(this)
            .setTitle(tm.name == null || tm.name.isEmpty() ? "回合记录" : tm.name)
            .setView(box)
            .setNegativeButton("关闭", null)
            .create();
        turnTrackerDialog.show();
    }

    private void executeDoActionButton(VmodModule.ToolbarDef def) {
        if (def == null || boardView == null) return;
        boolean doLoop = def.doLoop;
        int indexStart = parseIntOr(boardView.formatWithGlobals(def.indexStart == null ? "1" : def.indexStart), 1);
        int indexStep = parseIntOr(boardView.formatWithGlobals(def.indexStep == null ? "1" : def.indexStep), 1);
        int index = indexStart;
        if (doLoop) {
            if (def.hasIndex && def.indexProperty != null && !def.indexProperty.isEmpty()) {
                boardView.setGlobalPropertyDirect(def.indexProperty, String.valueOf(index));
            }
            fireModuleKeyStroke(def.preLoopKey);
        }
        int limit = 1000;
        if (doLoop && "counted".equalsIgnoreCase(def.loopType == null ? "counted" : def.loopType)) {
            limit = parseIntOr(boardView.formatWithGlobals(def.loopCount == null ? "1" : def.loopCount), 1);
        }
        int loops = doLoop ? Math.max(0, Math.min(1000, limit)) : 1;
        if (doLoop && !"counted".equalsIgnoreCase(def.loopType)) loops = 1000;
        int executed = 0;
        for (int i = 0; i < loops; i++) {
            if (doLoop) {
                if ("while".equalsIgnoreCase(def.loopType)) {
                    if (!VASSAL.android.player.ExprEval.isTrue(boardView.evalGlobalExpr(def.whileExpression))) break;
                }
            }
            if (def.doReport) {
                String fmt = def.doReportFormat != null ? def.doReportFormat
                    : (def.reportFormat != null ? def.reportFormat : "");
                String txt = boardView.formatWithGlobals(fmt);
                if (txt != null && !txt.isEmpty()) {
                    boardView.addMessage("* " + txt);
                    broadcastOnlineReport("* " + txt);
                }
            }
            if (def.doSound && def.soundClip != null && !def.soundClip.isEmpty()) {
                playSound(boardView.formatWithGlobals(def.soundClip).trim());
            }
            if (def.doHotkey && def.hotkeys != null && !def.hotkeys.isEmpty()) {
                List<String> keys = Seq.split(def.hotkeys, ',');
                for (String k : keys) {
                    String keyId = PieceDecoder.parseKeyId(k == null ? "" : k.trim());
                    if (!keyId.isEmpty()) boardView.applyGlobalKey(keyId, "");
                }
            }
            executed++;
            if (doLoop) {
                if ("until".equalsIgnoreCase(def.loopType)) {
                    if (VASSAL.android.player.ExprEval.isTrue(boardView.evalGlobalExpr(def.untilExpression))) break;
                }
                index += indexStep;
                if (def.hasIndex && def.indexProperty != null && !def.indexProperty.isEmpty()) {
                    boardView.setGlobalPropertyDirect(def.indexProperty, String.valueOf(index));
                }
            }
        }
        if (doLoop) {
            fireModuleKeyStroke(def.postLoopKey);
        }
        if (executed == 0) {
            toast("没有执行任何动作");
        }
    }

    private void fireModuleKeyStroke(String rawKey) {
        if (rawKey == null || rawKey.trim().isEmpty() || boardView == null) return;
        String keyId = PieceDecoder.parseKeyId(rawKey.trim());
        if (!keyId.isEmpty()) {
            boardView.applyGlobalKey(keyId, "");
        }
    }

    private static int parseIntOr(String s, int def) {
        if (s == null) return def;
        try {
            return (int) Math.round(Double.parseDouble(s.trim()));
        } catch (Exception e) {
            return def;
        }
    }

    private int toolbarActionDepth;

    private void runMultiActionButton(VmodModule.ToolbarDef def) {
        if (def == null || module == null || toolbarActionDepth >= 8) return;
        String[] names = def.menuItems == null ? new String[0] : def.menuItems.split(",");
        toolbarActionDepth++;
        try {
            for (String n : names) {
                String key = n == null ? "" : n.trim();
                if (key.isEmpty()) continue;
                for (VmodModule.ToolbarDef d : module.toolbar) {
                    if (key.equals(d.name) || key.equals(d.text)) {
                        performToolbarAction(d);
                        break;
                    }
                }
            }
        } finally {
            toolbarActionDepth--;
        }
    }

    private void showToolbarMenu(VmodModule.ToolbarDef menu) {
        List<VmodModule.ToolbarDef> refs = new ArrayList<>();
        String[] names = menu.menuItems == null ? new String[0] : menu.menuItems.split(",");
        for (String n : names) {
            String key = n.trim();
            for (VmodModule.ToolbarDef d : module.toolbar) {
                if (key.equals(d.name) || key.equals(d.text)) {
                    refs.add(d);
                    break;
                }
            }
        }
        if (refs.isEmpty()) {
            toast("菜单为空");
            return;
        }
        String[] labels = new String[refs.size()];
        for (int i = 0; i < refs.size(); i++) {
            labels[i] = refs.get(i).text.isEmpty() ? refs.get(i).displayName() : refs.get(i).text;
        }
        new VassalDialog.Builder(this)
            .setTitle(menu.text.isEmpty() ? menu.displayName() : menu.text)
            .setItems(labels, (d, which) -> performToolbarAction(refs.get(which)))
            .setNegativeButton("取消", null)
            .show();
    }

    private void rollRandomText(VmodModule.ToolbarDef def) {
        List<String> faces = Seq.split(def.faces == null ? "" : def.faces, ',');
        if (faces.isEmpty()) {
            toast("该按钮未配置骰面");
            return;
        }
        int n = Math.max(1, def.nDice);
        StringBuilder result = new StringBuilder();
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) {
            String f = faces.get(rng.nextInt(faces.size()));
            if (f == null) {
                f = "";
            }
            if (i > 0) {
                result.append(',');
            }
            result.append(f);
            Integer c = counts.get(f);
            counts.put(f, c == null ? 1 : c + 1);
        }
        StringBuilder summary = new StringBuilder();
        for (Map.Entry<String, Integer> en : counts.entrySet()) {
            if (summary.length() > 0) {
                summary.append("; ");
            }
            summary.append(en.getKey()).append(" x").append(en.getValue());
        }
        String fmt = def.reportFormat == null || def.reportFormat.isEmpty() ? "$name$ = $result$" : def.reportFormat;
        String report = fmt.replace("$name$", def.name == null ? "" : def.name)
            .replace("$result$", result.toString())
            .replace("$total$", result.toString())
            .replace("$summary$", summary.toString());
        report = boardView.formatWithGlobals(report);
        boardView.addMessage(report);
        broadcastOnlineReport(report);
    }

    @Override
    public void onSelectionChanged(GPiece p) {
        actionBar.removeAllViews();
        boolean deckSelected = p == null && boardView.hasSelectedDeck();
        if (p == null && !deckSelected) {
            setActionBarVisible(false);
            updateChatFabLayout();
            return;
        }
        boolean paletteOpen = palettePanel != null && palettePanel.getVisibility() == View.VISIBLE;
        setActionBarVisible(!paletteOpen);
        if (actionScroll != null) actionScroll.scrollTo(0, 0);
        String pn = p != null ? p.getDisplayName() : boardView.getSelectedDeckDisplayName();
        if (pn != null && !pn.isEmpty()) {
            TextView label = new TextView(this);
            label.setText(pn);
            label.setTextColor(VassalUi.ACCENT);
            label.setTypeface(Typeface.DEFAULT_BOLD);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            label.setSingleLine(true);
            label.setEllipsize(TextUtils.TruncateAt.END);
            label.setMaxWidth(Math.min(dp(180), getResources().getDisplayMetrics().widthPixels / 2));
            label.setPadding(dp(4), 0, dp(6), 0);
            label.setGravity(Gravity.CENTER_VERTICAL);
            actionBar.addView(label);
        }
        if (deckSelected || (p != null && boardView.isDeckPiece(p))) {
            int deckCards = boardView.deckCardCount(p);
            VmodModule.DrawPileDef dp = boardView.getDeckConfig(p);
            if (!boardView.isDeckAccessible(p)) {
                Button denied = mkBottomButton("牌堆不可用（无访问权限）", null);
                denied.setEnabled(false);
                actionBar.addView(denied);
            } else {
                if (deckCards > 0) {
                    actionBar.addView(mkBottomButton("抽牌(" + deckCards + ")", v -> boardView.drawDeckTop(p)));
                }
                if (deckCards > 0 && (dp == null || dp.allowMultiple)) {
                    String label = dp == null || dp.drawMultipleMessage == null || dp.drawMultipleMessage.isEmpty()
                        ? "抽多张牌…" : dp.drawMultipleMessage + "…";
                    actionBar.addView(mkBottomButton(label, v -> promptDeckDrawCount(p, deckCards)));
                }
                if (deckCards > 0 && (dp == null || dp.allowSelect)) {
                    String label = dp == null || dp.drawSpecificMessage == null || dp.drawSpecificMessage.isEmpty()
                        ? "抽特定牌…" : dp.drawSpecificMessage + "…";
                    actionBar.addView(mkBottomButton(label, v -> showDeckSelectDialog(p)));
                }
                if (deckCards > 1 && (dp == null || !"Never".equalsIgnoreCase(dp.shuffleOption))) {
                    String label = dp == null || dp.shuffleCommand == null || dp.shuffleCommand.isEmpty()
                        ? "洗牌" : dp.shuffleCommand;
                    actionBar.addView(mkBottomButton(label, v -> boardView.shuffleDeck(p)));
                }
                if (deckCards > 1 && dp != null && dp.reversible) {
                    String label = dp.reverseCommand == null || dp.reverseCommand.isEmpty()
                        ? "倒序" : dp.reverseCommand;
                    actionBar.addView(mkBottomButton(label, v -> boardView.reverseDeck(p)));
                }
                if (dp != null && dp.reshufflable
                    && dp.reshuffleCommand != null && !dp.reshuffleCommand.trim().isEmpty()
                    && dp.reshuffleTarget != null && !dp.reshuffleTarget.trim().isEmpty()) {
                    actionBar.addView(mkBottomButton(dp.reshuffleCommand, v -> {
                        if (boardView.sendDeckToTarget(p)) refreshChat();
                    }));
                }
                boolean fd = boardView.isDeckFaceDown(p);
                String flipLabel;
                if (dp == null) {
                    flipLabel = fd ? "翻正" : "翻面";
                } else if (fd) {
                    flipLabel = dp.faceUpMessage == null || dp.faceUpMessage.isEmpty()
                        ? "翻正" : dp.faceUpMessage;
                } else {
                    flipLabel = dp.faceDownMessage == null || dp.faceDownMessage.isEmpty()
                        ? "翻面" : dp.faceDownMessage;
                }
                actionBar.addView(mkBottomButton(flipLabel, v -> boardView.toggleDeckFaceDown(p)));
                if (dp != null && dp.persistable) {
                    actionBar.addView(mkBottomButton(
                        dp.saveMessage == null || dp.saveMessage.isEmpty() ? "保存牌堆" : dp.saveMessage,
                        v -> pickDeckSave(p)));
                    actionBar.addView(mkBottomButton(
                        dp.loadMessage == null || dp.loadMessage.isEmpty() ? "加载牌堆" : dp.loadMessage,
                        v -> pickDeckLoad(p)));
                }
                for (final VmodModule.DeckCommandDef dc : boardView.getDeckCommands(p)) {
                    if (dc == null) continue;
                    String label = dc.displayName();
                    if (label == null || label.isEmpty()) label = "牌堆命令";
                    actionBar.addView(mkBottomButton(label, v -> {
                        if (boardView.executeDeckCommand(p, dc)) refreshChat();
                    }));
                }
            }
        }
        if (p != null) {
            int stackN = boardView.stackCount(p);
            if (stackN > 1) {
                if (boardView.isStackExpanded(p)) {
                    actionBar.addView(mkBottomButton("收起堆叠", v -> boardView.collapseExpandedStack()));
                } else {
                    actionBar.addView(mkBottomButton("展开堆叠", v -> boardView.toggleStackExpansion(p)));
                    actionBar.addView(mkBottomButton("叠(" + stackN + ") 下一枚", v -> boardView.cycleStack(p)));
                }
                // Desktop VASSAL StackMetrics order controls (Right/Left/Up/Down
                // move-up/down/top/bottom keys) adapted to touch buttons.
                actionBar.addView(mkBottomButton("上移", v -> boardView.moveStackUp(p)));
                actionBar.addView(mkBottomButton("下移", v -> boardView.moveStackDown(p)));
                actionBar.addView(mkBottomButton("置顶", v -> boardView.moveStackTop(p)));
                actionBar.addView(mkBottomButton("置底", v -> boardView.moveStackBottom(p)));
            }
            List<GPiece.Action> actions = p.getActions();
            if (actions.isEmpty()) {
                if (!deckSelected && !boardView.isDeckPiece(p)) {
                    Button none = mkBottomButton("无可用操作", null);
                    none.setEnabled(false);
                    actionBar.addView(none);
                }
            } else {
                for (final GPiece.Action a : actions) {
                    Button ab = mkBottomButton(a.label, v -> {
                        if (!a.children.isEmpty()) {
                            showActionSubmenu(p, a);
                        } else {
                            boardView.applyAction(p, a);
                        }
                    });
                    ab.setEnabled(a.enabled);
                    actionBar.addView(ab);
                }
            }
        }
        updateChatFabLayout();
        if (actionScroll != null) actionScroll.post(this::updateChatFabLayout);
    }

    private void promptDeckDrawCount(final GPiece p, final int max) {
        final EditText edit = new EditText(this);
        edit.setSingleLine(true);
        edit.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        edit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        edit.setTextColor(VassalUi.TEXT_DARK);
        edit.setBackground(VassalUi.textFieldBg());
        edit.setPadding(dp(8), dp(6), dp(8), dp(6));
        edit.setText("1");
        new VassalDialog.Builder(this)
            .setTitle("抽取张数（1–" + max + "）")
            .setView(edit)
            .setPositiveButton("确定", (d, w) -> {
                int n;
                try {
                    n = Integer.parseInt(edit.getText().toString().trim());
                } catch (Exception e) {
                    n = 1;
                }
                n = Math.max(1, Math.min(max, n));
                boardView.drawDeckCards(p, n, null);
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private void showDeckSelectDialog(final GPiece p) {
        final List<GPiece> cards = boardView.deckCardsTopFirst(p);
        if (cards.isEmpty()) {
            toast("牌堆是空的");
            return;
        }
        final String[] labels = new String[cards.size()];
        final boolean[] checked = new boolean[cards.size()];
        for (int i = 0; i < cards.size(); i++) {
            labels[i] = boardView.deckCardLabel(p, cards.get(i));
        }
        new VassalDialog.Builder(this)
            .setTitle("选择要抽取的牌")
            .setMultiChoiceItems(labels, checked, (d, which, isChecked) -> checked[which] = isChecked)
            .setPositiveButton("抽牌", (d, w) -> {
                List<String> ids = new ArrayList<>();
                for (int i = 0; i < cards.size(); i++) {
                    if (checked[i] && cards.get(i).vassalId != null) {
                        ids.add(cards.get(i).vassalId);
                    }
                }
                if (ids.isEmpty()) {
                    toast("未选择任何牌");
                } else {
                    boardView.drawDeckSelected(p, ids);
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private void showActionSubmenu(final GPiece p, final GPiece.Action parent) {
        if (parent == null || parent.children.isEmpty()) return;
        final List<GPiece.Action> items = new ArrayList<>();
        for (GPiece.Action c : parent.children) {
            if (c != null) items.add(c);
        }
        if (items.isEmpty()) return;
        String[] labels = new String[items.size()];
        for (int i = 0; i < items.size(); i++) labels[i] = items.get(i).label;
        new VassalDialog.Builder(this)
            .setTitle(parent.label)
            .setItems(labels, (d, which) -> {
                GPiece.Action child = items.get(which);
                if (child.enabled) boardView.applyAction(p, child);
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private Button mkBottomButton(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        VassalUi.styleButton(b, 11, this);
        b.setAllCaps(false);
        b.setSingleLine(true);
        b.setEllipsize(TextUtils.TruncateAt.END);
        b.setIncludeFontPadding(false);
        b.setPadding(dp(7), dp(2), dp(7), dp(2));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(dp(30));
        b.setMinimumHeight(dp(30));
        int screenW = getResources().getDisplayMetrics().widthPixels;
        b.setMaxWidth(Math.min(dp(270), Math.max(dp(120), screenW / 2)));
        if (l != null) {
            b.setOnClickListener(l);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(2), dp(1), dp(2), dp(1));
        b.setLayoutParams(lp);
        return b;
    }

    @Override
    public void onRequestMenu(final GPiece p) {
        if (p == null) {
            return;
        }
        final List<GPiece.Action> actions = p.getActions();
        if (actions.isEmpty()) {
            toast("该棋子暂无可用操作");
            return;
        }
        String[] labels = new String[actions.size()];
        for (int i = 0; i < actions.size(); i++) {
            labels[i] = actions.get(i).label;
        }
        new VassalDialog.Builder(this)
            .setTitle(p.getName() == null || p.getName().isEmpty() ? "棋子操作" : p.getName())
            .setItems(labels, (d, which) -> boardView.applyAction(p, actions.get(which)))
            .setNegativeButton("关闭", null)
            .show();
    }

    @Override
    public void onLog(String message) {
        if (chatCollapsed) {
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        } else {
            refreshChat();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (chessClockTicker != null) ui.removeCallbacks(chessClockTicker);
        if (boardView != null) {
            boardView.saveAll();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (chessClockTicker != null) ui.removeCallbacks(chessClockTicker);
        if (chessClockDialog != null && chessClockDialog.isShowing()) chessClockDialog.dismiss();
        for (View card : new ArrayList<View>(diceCards)) {
            removeDiceCardNow(card);
        }
        diceCards.clear();
        if (diceOverlayLayer != null && diceOverlayLayer.getParent() instanceof ViewGroup) {
            ((ViewGroup) diceOverlayLayer.getParent()).removeView(diceOverlayLayer);
        }
        diceOverlayLayer = null;
        diceStack = null;
        if (lan != null) {
            lan.close();
            lan = null;
        }
        if (online != null) {
            online.close();
            online = null;
        }
        if (boardView != null) {
            boardView.setOnlineMode(false);
            boardView.saveAll();
        }
        if (soundPlayer != null) {
            try {
                soundPlayer.release();
            } catch (Throwable ignored) {
            }
            soundPlayer = null;
        }
        if (module != null) {
            module.close();
        }
    }


    private static class MultiRollRow {
        android.widget.CheckBox enabled;
        EditText desc;
        EditText nDice;
        EditText nSides;
        EditText plus;
        EditText addTotal;
        android.widget.CheckBox reportTotal;
    }

    private static int parseEditInt(EditText e, int def) {
        if (e == null) return def;
        try {
            return Integer.parseInt(e.getText().toString().trim());
        } catch (Exception ex) {
            return def;
        }
    }

    private void rollDice(final VmodModule.ToolbarDef def) {
        if (def == null) return;
        if ("SpecialDiceButton".equals(def.type)) {
            rollSpecialDice(def);
            return;
        }
        if (def.promptAlways) {
            showDiceMultiRollDialog(def);
            return;
        }
        rollDiceExecute(def, Math.max(1, def.nDice), Math.max(1, def.nSides), def.plus,
            def.addToTotal, def.reportTotal, def.sortDice, null);
    }

    /** Full DiceButton roll (keep dice options, raw counts, result properties and formatted report). */
    private void rollDiceExecute(VmodModule.ToolbarDef def, int nDice, int nSides, int plus,
                                 int addToTotal, boolean reportTotal, boolean sortDice,
                                 String reportName) {
        if (def == null || boardView == null) return;
        nDice = Math.max(1, nDice);
        nSides = Math.max(1, nSides);
        int keepValue = Math.max(0, def.keepCount);
        int[] rawRolls = new int[nDice];
        int[] rawCounts = new int[nSides];
        int[] counts = new int[nSides];
        int[] kept = new int[nDice];
        int keepCount = 0;
        int numericTotal = addToTotal;
        String opt = def.keepOption == null ? ">" : def.keepOption;
        for (int i = 0; i < nDice; i++) {
            int raw = rng.nextInt(nSides) + 1;
            int roll = raw + plus;
            rawRolls[i] = raw;
            if (raw >= 1 && raw <= nSides) rawCounts[raw - 1]++;
            if (def.keepDice) {
                if (">".equals(opt) && roll < keepValue) continue;
                if ("<".equals(opt) && roll > keepValue) continue;
                if ("=".equals(opt) && roll != keepValue) continue;
            }
            kept[keepCount++] = roll;
            numericTotal += roll;
            if (raw >= 1 && raw <= nSides) counts[raw - 1]++;
        }
        if ("l".equals(opt) || "s".equals(opt)) {
            int[] sorted = java.util.Arrays.copyOf(kept, keepCount);
            java.util.Arrays.sort(sorted);
            keepCount = Math.max(0, Math.min(keepValue, sorted.length));
            kept = new int[keepCount];
            if ("s".equals(opt)) {
                System.arraycopy(sorted, 0, kept, 0, keepCount);
            } else {
                System.arraycopy(sorted, sorted.length - keepCount, kept, 0, keepCount);
            }
            numericTotal = addToTotal;
            for (int i = 0; i < keepCount; i++) numericTotal += kept[i];
        } else {
            kept = java.util.Arrays.copyOf(kept, keepCount);
        }
        if (sortDice) java.util.Arrays.sort(kept);
        StringBuilder val = new StringBuilder();
        if (reportTotal) {
            val.append(numericTotal);
        } else {
            for (int i = 0; i < keepCount; i++) {
                if (i > 0) val.append(',');
                val.append(kept[i]);
            }
        }
        // Summary <face> x<count>
        java.util.TreeMap<Integer, Integer> freq = new java.util.TreeMap<>();
        for (int v : kept) freq.merge(v, 1, Integer::sum);
        StringBuilder summary = new StringBuilder();
        for (Map.Entry<Integer, Integer> en : freq.entrySet()) {
            if (summary.length() > 0) summary.append("，");
            summary.append(en.getKey()).append(" x").append(en.getValue());
        }
        String result = val.toString();
        String summaryStr = summary.toString();
        String name = reportName != null && !reportName.isEmpty() ? reportName
            : (def.name == null ? "" : def.name);
        String fmt = def.reportFormat == null || def.reportFormat.isEmpty()
            ? "** $name$ = $result$ ***" : def.reportFormat;
        JavaFormatted fr = new JavaFormatted(fmt);
        fr.put("name", name).put("result", result).put("summary", summaryStr)
            .put("nDice", String.valueOf(nDice)).put("nSides", String.valueOf(nSides))
            .put("plus", String.valueOf(plus)).put("addToTotal", String.valueOf(addToTotal))
            .put("numericalTotal", String.valueOf(numericTotal))
            .put("keepDice", String.valueOf(keepValue))
            .put("keepCount", String.valueOf(keepCount));
        for (int i = 0; i < keepCount; i++) fr.put("result" + (i + 1), String.valueOf(kept[i]));
        StringBuilder rawSb = new StringBuilder();
        for (int i = 0; i < nDice; i++) {
            if (i > 0) rawSb.append(", ");
            rawSb.append(rawRolls[i]);
        }
        fr.put("rawRolls", rawSb.toString());
        for (int i = 0; i < nSides; i++) {
            fr.put("rawCount" + (i + 1), String.valueOf(rawCounts[i]));
            fr.put("count" + (i + 1), String.valueOf(counts[i]));
        }
        String report = fr.format();
        report = boardView.formatWithGlobals(report);
        if (!report.isEmpty()) {
            if (!report.startsWith("*")) report = "* " + report;
            boardView.addMessage(report);
        }
        if (def.name != null && !def.name.isEmpty()) {
            boardView.setGlobalPropertyDirect(def.name + "_result", result);
            boardView.setGlobalPropertyDirect(def.name + "_total", String.valueOf(numericTotal));
            boardView.setGlobalPropertyDirect(def.name + "_keep", String.valueOf(keepCount));
            boardView.setGlobalPropertyDirect(def.name + "_summary", summaryStr);
        }
        String rollerName = boardView.getLocalPlayerName();
        String rollerId = (online != null && online.isConnected())
            ? online.getMyId() : "local:" + rollerName;
        showDiceOverlay(rollerId, rollerName, result, true);
        if (!applyingRemote) {
            broadcastDiceReport(report, rollerId, rollerName, result);
            if (lan != null && lan.isConnected()) lan.sendState(boardView.exportSyncState());
        }
    }

    /** Helper replacing $property$ tokens in a formatted string (all occurrences). */
    private static class JavaFormatted {
        private String fmt;
        private final Map<String, String> props = new HashMap<>();
        JavaFormatted(String f) { fmt = f == null ? "" : f; }
        JavaFormatted put(String k, String v) { props.put(k, v == null ? "" : v); return this; }
        String format() {
            if (fmt == null || fmt.isEmpty()) return "";
            StringBuilder sb = new StringBuilder();
            int i = 0;
            while (i < fmt.length()) {
                char c = fmt.charAt(i);
                if (c == '$') {
                    int j = fmt.indexOf('$', i + 1);
                    if (j > i + 1) {
                        String key = fmt.substring(i + 1, j);
                        String v = props.get(key);
                        if (v != null) {
                            sb.append(v);
                            i = j + 1;
                            continue;
                        }
                    }
                }
                sb.append(c);
                i++;
            }
            return sb.toString();
        }
    }

    private void showDiceMultiRollDialog(final VmodModule.ToolbarDef def) {
        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(8), dp(6), dp(8), dp(6));
        sv.addView(box);
        final List<MultiRollRow> rows = new ArrayList<>();
        int rowCount = 10;
        for (int r = 0; r < rowCount; r++) {
            final MultiRollRow rr = new MultiRollRow();
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(VassalUi.itemBg());
            card.setPadding(dp(6), dp(4), dp(6), dp(4));
            LinearLayout l1 = new LinearLayout(this);
            l1.setOrientation(LinearLayout.HORIZONTAL);
            l1.setGravity(Gravity.CENTER_VERTICAL);
            rr.enabled = new android.widget.CheckBox(this);
            VassalUi.styleCheckBox(rr.enabled);
            rr.enabled.setText((r + 1) + ".");
            rr.enabled.setChecked(r == 0);
            rr.enabled.setTextColor(VassalUi.TEXT_DARK);
            rr.enabled.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            l1.addView(rr.enabled);
            rr.desc = onlineEditText("说明（可选）", "");
            l1.addView(rr.desc, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            card.addView(l1);
            LinearLayout l2 = new LinearLayout(this);
            l2.setOrientation(LinearLayout.HORIZONTAL);
            l2.setGravity(Gravity.CENTER_VERTICAL);
            rr.nDice = smallNumberField("骰数", String.valueOf(Math.max(1, def.nDice)),
                def.promptAlways && def.lockDice);
            l2.addView(rr.nDice, new LinearLayout.LayoutParams(dp(48), ViewGroup.LayoutParams.WRAP_CONTENT));
            rr.nSides = smallNumberField("面数", String.valueOf(Math.max(1, def.nSides)),
                def.promptAlways && def.lockSides);
            l2.addView(rr.nSides, new LinearLayout.LayoutParams(dp(48), ViewGroup.LayoutParams.WRAP_CONTENT));
            rr.plus = smallNumberField("加值", String.valueOf(def.plus),
                def.promptAlways && def.lockPlus);
            l2.addView(rr.plus, new LinearLayout.LayoutParams(dp(46), ViewGroup.LayoutParams.WRAP_CONTENT));
            rr.addTotal = smallNumberField("总加", String.valueOf(def.addToTotal),
                def.promptAlways && def.lockAdd);
            l2.addView(rr.addTotal, new LinearLayout.LayoutParams(dp(46), ViewGroup.LayoutParams.WRAP_CONTENT));
            rr.reportTotal = new android.widget.CheckBox(this);
            VassalUi.styleCheckBox(rr.reportTotal);
            rr.reportTotal.setText("报总数");
            rr.reportTotal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            rr.reportTotal.setTextColor(VassalUi.TEXT_DARK);
            rr.reportTotal.setChecked(def.reportTotal);
            l2.addView(rr.reportTotal);
            card.addView(l2);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, dp(2), 0, dp(2));
            box.addView(card, lp);
            rows.add(rr);
        }
        new VassalDialog.Builder(this)
            .setTitle(def.text == null || def.text.isEmpty() ? "掷骰" : def.text)
            .setView(sv)
            .setPositiveButton("掷骰", (d, w) -> {
                int done = 0;
                for (MultiRollRow rr : rows) {
                    if (rr.enabled == null || !rr.enabled.isChecked()) continue;
                    int nd = Math.max(1, parseEditInt(rr.nDice, def.nDice));
                    int ns = Math.max(1, parseEditInt(rr.nSides, def.nSides));
                    int pl = parseEditInt(rr.plus, def.plus);
                    int at = parseEditInt(rr.addTotal, def.addToTotal);
                    String desc = rr.desc == null ? "" : rr.desc.getText().toString().trim();
                    rollDiceExecute(def, nd, ns, pl, at,
                        rr.reportTotal != null && rr.reportTotal.isChecked(), def.sortDice,
                        desc.isEmpty() ? null : desc);
                    done++;
                }
                if (done == 0) toast("没有选择要掷的骰子");
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private EditText smallNumberField(String hint, String value, boolean locked) {
        EditText e = onlineEditText(hint, value);
        e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        e.setPadding(dp(4), dp(4), dp(4), dp(4));
        e.setEnabled(!locked);
        return e;
    }

    private String specialDieFaceText(VmodModule.SpecialDieDef sd, int face) {
        if (sd == null || face < 0 || face >= sd.faces.size()) return "undefined";
        VmodModule.SpecialDieFaceDef f = sd.faces.get(face);
        String fmt = sd.format == null ? "$result$" : sd.format;
        return fmt.replace("$name$", sd.name == null ? "" : sd.name)
            .replace("$result$", f.text == null ? "" : f.text)
            .replace("$numericalValue$", String.valueOf(f.value));
    }

    private void rollSpecialDice(final VmodModule.ToolbarDef def) {
        if (def == null || boardView == null) return;
        if (def.specialDice.isEmpty()) {
            toast("该特殊骰按钮未定义骰子");
            return;
        }
        int[] rolls = new int[def.specialDice.size()];
        for (int i = 0; i < rolls.length; i++) {
            VmodModule.SpecialDieDef sd = def.specialDice.get(i);
            rolls[i] = sd.faces.isEmpty() ? 0 : rng.nextInt(sd.faces.size());
        }
        showSpecialDiceResults(def, rolls, true, true,
            def.reportResultInWindow || def.reportResultInButton);
        if (online != null && online.isConnected() && !applyingRemote) {
            StringBuilder cmd = new StringBuilder("SHOW_RESULTS");
            cmd.append('\t').append(specialDiceId(def));
            for (int r : rolls) cmd.append('\t').append(r);
            online.sendGameCommands(cmd.toString());
        }
    }

    private String specialDiceId(VmodModule.ToolbarDef def) {
        if (def == null) return "";
        if (def.name != null && !def.name.isEmpty()) return def.name;
        int idx = 0;
        for (VmodModule.ToolbarDef d : module.toolbar) {
            if ("SpecialDiceButton".equals(d.type)) {
                if (d == def) break;
                idx++;
            }
        }
        return "SpecialDiceButton" + idx;
    }

    /**
     * Display/format SpecialDiceButton results.
     * @param local true for the rolling client (reports + property updates)
     * @param broadcast true to send the chat report online
     */
    private void showSpecialDiceResults(VmodModule.ToolbarDef def, int[] rolls, boolean local,
                                        boolean broadcast, boolean showOverlay) {
        if (def == null || boardView == null) return;
        int total = 0;
        StringBuilder values = new StringBuilder();
        for (int i = 0; i < rolls.length; i++) {
            VmodModule.SpecialDieDef sd = i < def.specialDice.size() ? def.specialDice.get(i) : null;
            if (sd == null) continue;
            int face = rolls[i];
            int val = (face >= 0 && face < sd.faces.size()) ? sd.faces.get(face).value : 0;
            total += val;
            if (i > 0) values.append(' ');
            if (face >= 0 && face < sd.faces.size()) {
                String ft = sd.faces.get(face).text;
                values.append(ft == null || ft.isEmpty() ? specialDieFaceText(sd, face) : ft);
            } else {
                values.append('?');
            }
        }
        String name = def.name == null ? "" : def.name;
        if (local) {
            if (def.name != null && !def.name.isEmpty()) {
                boardView.setGlobalPropertyDirect(def.name + "_result", String.valueOf(total));
            }
        }
        if (local && def.reportResultAsText) {
            JavaFormatted fr = new JavaFormatted(def.chatResultFormat == null
                ? "** $name$ = [$result1$] *** &lt;$PlayerName$&gt;" : def.chatResultFormat);
            fr.put("name", name).put("result", values.toString())
                .put("numericalTotal", String.valueOf(total));
            for (int i = 0; i < rolls.length; i++) {
                VmodModule.SpecialDieDef sd = i < def.specialDice.size() ? def.specialDice.get(i) : null;
                fr.put("result" + (i + 1), specialDieFaceText(sd, rolls[i]));
                fr.put("numeric" + (i + 1), String.valueOf(sd != null && rolls[i] >= 0 && rolls[i] < sd.faces.size()
                    ? sd.faces.get(rolls[i]).value : 0));
            }
            String msg = fr.format();
            msg = boardView.formatWithGlobals(msg);
            if (!msg.isEmpty()) {
                if (msg.startsWith("*")) msg = "*" + msg;
                else msg = "* " + msg;
                boardView.addMessage(msg);
                if (broadcast) broadcastOnlineReport(msg);
            }
        }
        if (showOverlay) {
            showSpecialDiceCard(def, rolls, local, values.toString());
        }
    }

    private void showSpecialDiceCard(final VmodModule.ToolbarDef def, int[] rolls, boolean self, String value) {
        if (mapArea == null) return;
        ensureDiceOverlay();
        if (diceStack == null) return;
        final LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(6), dp(4), dp(6), dp(5));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(diceColorFor(online != null && online.isConnected() ? online.getMyId() : "local",
            self));
        bg.setCornerRadius(dp(10));
        bg.setStroke(dp(1), 0x55000000);
        card.setBackground(bg);
        card.setElevation(dp(10));
        TextView title = new TextView(this);
        String titleFmt = def.windowTitleResultFormat == null || def.windowTitleResultFormat.isEmpty()
            ? "$name$" : def.windowTitleResultFormat;
        title.setText(titleFmt.replace("$name$", def.name == null ? "" : def.name)
            .replace("$numericalTotal$", value));
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        title.setSingleLine(true);
        card.addView(title);
        LinearLayout faces = new LinearLayout(this);
        faces.setOrientation(LinearLayout.HORIZONTAL);
        faces.setGravity(Gravity.CENTER);
        for (int i = 0; i < rolls.length; i++) {
            VmodModule.SpecialDieDef sd = i < def.specialDice.size() ? def.specialDice.get(i) : null;
            Bitmap img = null;
            if (sd != null && rolls[i] >= 0 && rolls[i] < sd.faces.size()) {
                VmodModule.SpecialDieFaceDef f = sd.faces.get(rolls[i]);
                String imgName = f.image != null && !f.image.isEmpty() ? f.image : f.icon;
                if (imgName != null && !imgName.isEmpty()) {
                    img = module.images.get(imgName);
                }
            }
            if (img != null) {
                ImageView iv = new ImageView(this);
                iv.setImageBitmap(img);
                iv.setAdjustViewBounds(true);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                faces.addView(iv, new LinearLayout.LayoutParams(dp(42), dp(42)));
            } else {
                TextView tv = new TextView(this);
                String txt = specialDieFaceText(sd, rolls[i]);
                if (txt == null || txt.isEmpty()) txt = "?";
                tv.setText(txt);
                tv.setTextColor(0xFFFFFFFF);
                tv.setTypeface(Typeface.DEFAULT_BOLD);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
                tv.setPadding(dp(5), dp(2), dp(5), dp(2));
                faces.addView(tv);
            }
        }
        card.addView(faces);
        TextView close = new TextView(this);
        close.setText("× 关闭");
        close.setTextColor(0xFFEEEEEE);
        close.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
        close.setGravity(Gravity.CENTER);
        close.setPadding(dp(4), dp(2), dp(4), dp(2));
        close.setOnClickListener(v -> removeDiceCardNow(card));
        card.addView(close);
        final Runnable dismiss = new Runnable() {
            @Override
            public void run() {
                if (card.getParent() == null) return;
                card.animate().alpha(0f).setDuration(250)
                    .withEndAction(() -> removeDiceCardNow(card)).start();
            }
        };
        card.setTag(dismiss);
        ui.postDelayed(dismiss, DICE_OVERLAY_DURATION);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(4), 0, dp(4), 0);
        card.setLayoutParams(lp);
        diceCards.add(card);
        diceStack.addView(card, 0);
        while (diceCards.size() > 3) {
            View oldest = diceCards.get(0);
            if (oldest != null) {
                oldest.animate().cancel();
                removeDiceCardNow(oldest);
            } else {
                diceCards.remove(0);
            }
        }
        diceOverlayLayer.setVisibility(View.VISIBLE);
        diceOverlayLayer.bringToFront();
    }

    @Override
    public void onSpecialDiceResults(String id, int[] rolls) {
        if (module == null || rolls == null) return;
        for (VmodModule.ToolbarDef td : module.toolbar) {
            if (!"SpecialDiceButton".equals(td.type)) continue;
            String ident = td.name == null ? "" : td.name;
            if (!ident.equals(id) && !specialDiceId(td).equals(id)) continue;
            runOnUiThread(() -> showSpecialDiceResults(td, rolls, false, false,
                td.reportResultInWindow || td.reportResultInButton));
            return;
        }
    }

    private void applyGlobalKeyCommand(VmodModule.ToolbarDef def) {
        String keyId = PieceDecoder.parseKeyId(def.hotkey);
        if (keyId.isEmpty()) {
            toast("该全局按钮未配置快捷键");
            return;
        }
        int count = boardView.applyGlobalKey(keyId, def.filter, def.target);
        String fmt = def.reportFormat == null ? "" : def.reportFormat;
        if (!fmt.isEmpty()) {
            String report = boardView.formatWithGlobals(fmt);
            if (!report.isEmpty()) {
                boardView.addMessage(report);
                broadcastOnlineReport(report);
            }
        } else if (count == 0) {
            toast("没有符合条件的棋子");
        } else {
            boardView.addMessage("[系统] 全局命令「" + def.displayName() + "」作用于 " + count + " 枚棋子");
        }
    }

    private void showModuleWindow(final VmodModule.ModuleWindowDef wd) {
        if (boardView == null) return;
        if (boardView.showChartWindow(wd)) {
            if (moduleWindowPanel != null) moduleWindowPanel.setVisibility(View.GONE);
        }
    }

    private void showChart(final VmodModule.ChartDef cd) {
        if (module == null || cd == null || cd.fileName == null) {
            return;
        }
        String lowerChart = cd.fileName.toLowerCase(java.util.Locale.ROOT);
        if (cd.html || lowerChart.endsWith(".html") || lowerChart.endsWith(".htm")) {
            showHtmlChart(cd);
            return;
        }
        final int token = ++moduleWindowChartToken;
        moduleWindowChartFile = cd.fileName;
        // Show the panel immediately; decode large chart bitmaps downsampled off the UI thread.
        if (module.images != null && module.images.isCached(cd.fileName)) {
            moduleWindowImage.setImageBitmap(module.images.get(cd.fileName));
            return;
        }
        new Thread(() -> {
            int chartW = getResources().getDisplayMetrics().widthPixels;
            int chartH = getResources().getDisplayMetrics().heightPixels;
            final Bitmap bmp = module.images == null ? null
                : module.images.getScaled(cd.fileName, Math.max(1, chartW), Math.max(1, chartH));
            ui.post(() -> {
                if (token != moduleWindowChartToken || moduleWindowPanel == null
                    || moduleWindowPanel.getVisibility() != View.VISIBLE) {
                    return;
                }
                if (bmp != null) {
                    moduleWindowImage.setImageBitmap(bmp);
                } else {
                    moduleWindowImage.setImageBitmap(null);
                    toast("找不到图表图片：" + cd.fileName);
                }
            });
        }).start();
    }

    private void showHtmlChart(final VmodModule.ChartDef cd) {
        String html = module == null ? null : module.readText(cd.fileName);
        if (html == null && module != null) html = module.readText("images/" + cd.fileName);
        if (html == null) {
            toast("找不到 HTML 图表：" + cd.fileName);
            return;
        }
        final String embedded = embedModuleImagesInHtml(html);
        android.webkit.WebView wv = new android.webkit.WebView(this);
        wv.getSettings().setJavaScriptEnabled(false);
        wv.getSettings().setBuiltInZoomControls(true);
        wv.getSettings().setDisplayZoomControls(false);
        wv.getSettings().setLoadWithOverviewMode(true);
        wv.getSettings().setUseWideViewPort(true);
        wv.setBackgroundColor(0xFFFFFFFF);
        wv.loadDataWithBaseURL("file:///android_asset/", embedded, "text/html", "UTF-8", null);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.addView(wv, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(420)));
        new VassalDialog.Builder(this)
            .setTitle(cd.chartName == null || cd.chartName.isEmpty() ? cd.fileName : cd.displayName())
            .setView(wrap)
            .setNegativeButton("关闭", null)
            .show();
    }

    private String embedModuleImagesInHtml(String html) {
        if (html == null || module == null) return html;
        try {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile(
                "(?i)(src\\s*=\\s*[\"'])([^\"']+)([\"'])").matcher(html);
            StringBuffer sb = new StringBuffer();
            while (m.find()) {
                String src = m.group(2);
                String low = src.toLowerCase(java.util.Locale.ROOT);
                String repl = src;
                if (!low.startsWith("http://") && !low.startsWith("https://")
                    && !low.startsWith("data:") && !low.startsWith("file:")) {
                    String name = src.startsWith("/") ? src.substring(1) : src;
                    byte[] data = module.readBytes(name);
                    if (data == null) data = module.readBytes("images/" + name);
                    if (data == null) {
                        int slash = name.lastIndexOf('/');
                        data = module.readBytes("images/" + (slash >= 0 ? name.substring(slash + 1) : name));
                    }
                    if (data != null && data.length > 0) {
                        String mime = "image/png";
                        if (low.endsWith(".jpg") || low.endsWith(".jpeg")) mime = "image/jpeg";
                        else if (low.endsWith(".gif")) mime = "image/gif";
                        else if (low.endsWith(".svg")) mime = "image/svg+xml";
                        else if (low.endsWith(".webp")) mime = "image/webp";
                        repl = "data:" + mime + ";base64," + android.util.Base64.encodeToString(data, android.util.Base64.NO_WRAP);
                    }
                }
                m.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(m.group(1) + repl + m.group(3)));
            }
            m.appendTail(sb);
            return sb.toString();
        } catch (Throwable t) {
            return html;
        }
    }

    private void ensureModuleWindowPanel() {
        if (moduleWindowPanel != null) {
            return;
        }
        moduleWindowPanel = new FrameLayout(this);
        moduleWindowPanel.setBackground(VassalUi.panelBg());
        moduleWindowPanel.setElevation(dp(8));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setBackground(VassalUi.tabStripBg());
        head.setPadding(dp(8), dp(4), dp(4), dp(0));
        moduleWindowTitle = new TextView(this);
        moduleWindowTitle.setText("窗口");
        moduleWindowTitle.setTextColor(VassalUi.TEXT_DARK);
        moduleWindowTitle.setTypeface(Typeface.DEFAULT_BOLD);
        moduleWindowTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        moduleWindowTitle.setPadding(dp(2), dp(4), dp(10), dp(4));
        moduleWindowTitle.setBackground(VassalUi.tabSelectedBg());
        head.addView(moduleWindowTitle);
        View sp = new View(this);
        head.addView(sp, new LinearLayout.LayoutParams(0, 1, 1f));
        head.addView(mkSmallLink("关闭", v -> {
            moduleWindowPanel.setVisibility(View.GONE);
            if (boardView.getSelected() != null) {
                onSelectionChanged(boardView.getSelected());
            }
        }));
        box.addView(head, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        HorizontalScrollView tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabScroll.setBackgroundColor(0xFFF0F0F0);
        moduleWindowTabs = new LinearLayout(this);
        moduleWindowTabs.setOrientation(LinearLayout.HORIZONTAL);
        moduleWindowTabs.setPadding(dp(3), dp(2), dp(3), dp(2));
        tabScroll.addView(moduleWindowTabs, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(tabScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(0xFFFFFFFF);
        moduleWindowImage = new ImageView(this);
        moduleWindowImage.setAdjustViewBounds(true);
        moduleWindowImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
        sv.addView(moduleWindowImage);
        box.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        moduleWindowPanel.addView(box, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        lp.setMargins(dp(12), dp(10), dp(12), dp(10));
        lp.gravity = Gravity.CENTER;
        mapArea.addView(moduleWindowPanel, lp);
    }
    private class PaletteAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return paletteItems.size();
        }

        @Override
        public Object getItem(int pos) {
            return paletteItems.get(pos);
        }

        @Override
        public long getItemId(int pos) {
            return pos;
        }

        private String[] info(int pos) {
            VmodModule.PalettePiece pp = paletteItems.get(pos);
            String key = (pp.entryName == null ? "" : pp.entryName) + "\u0000"
                + (pp.pieceDef == null ? "" : pp.pieceDef);
            String[] v = paletteInfoCache.get(key);
            if (v != null) {
                return v;
            }
            v = new String[]{"", ""};
            try {
                List<Trait> ts = PieceDecoder.decode(module, pp.pieceDef);
                for (int i = ts.size() - 1; i >= 0; i--) {
                    Trait t = ts.get(i);
                    if ("piece".equals(t.kind)) {
                        v[1] = t.imageName == null ? "" : t.imageName;
                        break;
                    }
                }
                v[0] = (pp.entryName == null || pp.entryName.isEmpty()) ? v[1] : pp.entryName;
                if (module != null) v[0] = module.i18n.piece(v[0]);
            } catch (Throwable t) {
                Log.w(TAG, "palette decode failed", t);
            }
            paletteInfoCache.put(key, v);
            return v;
        }

        @Override
        public View getView(int pos, View convertView, ViewGroup parent) {
            LinearLayout cell;
            ImageView iv;
            TextView tv;
            if (convertView instanceof LinearLayout && convertView.getTag() instanceof Object[]) {
                cell = (LinearLayout) convertView;
                Object[] holder = (Object[]) convertView.getTag();
                iv = (ImageView) holder[0];
                tv = (TextView) holder[1];
            } else {
                cell = new LinearLayout(GameActivity.this);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER);
                cell.setPadding(dp(3), dp(3), dp(3), dp(3));
                cell.setBackground(VassalUi.itemBg());
                iv = new ImageView(GameActivity.this);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                cell.addView(iv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)));
                tv = new TextView(GameActivity.this);
                tv.setTextColor(VassalUi.TEXT_DARK);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
                tv.setSingleLine(true);
                tv.setEllipsize(TextUtils.TruncateAt.END);
                tv.setGravity(Gravity.CENTER);
                cell.addView(tv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                cell.setTag(new Object[]{iv, tv});
            }
            final String[] v = info(pos);
            Bitmap bmp = null;
            if (module != null && module.images != null && v[1] != null && !v[1].isEmpty()) {
                // Thumbnail size: decode downsampled, never the full-size source image on the UI thread.
                bmp = module.images.getScaled(v[1], dp(132), dp(72));
            }
            iv.setImageBitmap(bmp);
            tv.setText(v[0]);
            cell.setOnClickListener(view -> {
                VmodModule.PalettePiece pp = paletteItems.get(pos);
                GPiece p = boardView.addPieceFromDef(pp.pieceDef, pp.entryName);
                if (p == null) {
                    toast("棋子解析失败");
                } else if (palettePanel.getVisibility() == View.VISIBLE) {
                    togglePalette();
                }
            });
            return cell;
        }
    }
}
