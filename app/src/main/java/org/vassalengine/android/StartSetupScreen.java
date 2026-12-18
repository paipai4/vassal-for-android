package org.vassalengine.android;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;
import VASSAL.android.player.VmodModule;

/**
 * Desktop-VASSAL-style startup setup screen shown after a module loads:
 * player name, side/seat selection, predefined setup choice.
 */
public final class StartSetupScreen {
    public static final int KIND_CONTINUE = 0;
    public static final int KIND_DEFAULT = 1;
    public static final int KIND_PREDEF = 2;

    public interface Listener {
        void onStart(String playerName, String side, int kind, VmodModule.PredefinedSetupDef setup, String label);
        void onLoadFile(String playerName, String side);
        void onCancel();
    }

    private StartSetupScreen() {
    }

    public static String sideDisplayName(String side) {
        if (side == null) {
            return "";
        }
        if ("Solo".equalsIgnoreCase(side) || "Solitaire".equalsIgnoreCase(side)) {
            return "单人（" + side + "）";
        }
        if ("Soviet".equalsIgnoreCase(side)) {
            return "苏军（" + side + "）";
        }
        if ("Germany".equalsIgnoreCase(side)) {
            return "德军（" + side + "）";
        }
        if ("Observer".equalsIgnoreCase(side)) {
            return "观察者（" + side + "）";
        }
        return side;
    }

    public static void dismiss(FrameLayout overlay) {
        if (overlay != null) {
            ViewGroup parent = (ViewGroup) overlay.getParent();
            if (parent != null) {
                parent.removeView(overlay);
            }
        }
    }

    private static int dp(Activity a, int v) {
        return (int) (v * a.getResources().getDisplayMetrics().density + 0.5f);
    }

    private static TextView sectionTitle(Activity a, String text) {
        TextView tv = new TextView(a);
        tv.setText(text);
        tv.setTextColor(VassalUi.ACCENT);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setPadding(0, dp(a, 5), 0, dp(a, 2));
        return tv;
    }

    private static View divider(Activity a) {
        View v = new View(a);
        v.setBackgroundColor(0xFFB8B8B8);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 1));
        lp.setMargins(0, dp(a, 6), 0, 0);
        v.setLayoutParams(lp);
        return v;
    }

    private static Button makeButton(Activity a, String text) {
        Button b = new Button(a);
        b.setAllCaps(false);
        b.setText(text);
        b.setTextColor(VassalUi.TEXT_DARK);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        VassalUi.styleButton(b, 12, a);
        b.setPadding(dp(a, 12), dp(a, 6), dp(a, 12), dp(a, 6));
        b.setMinWidth(dp(a, 44));
        b.setMinimumWidth(dp(a, 44));
        b.setMinHeight(dp(a, 40));
        b.setMinimumHeight(dp(a, 40));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(a, 3), 0, dp(a, 3), 0);
        b.setLayoutParams(lp);
        return b;
    }

    private static void addOption(Activity a, RadioGroup group, List<RadioButton> buttons,
                                  List<Integer> kinds, List<VmodModule.PredefinedSetupDef> setups,
                                  String label, int kind, VmodModule.PredefinedSetupDef ps) {
        RadioButton rb = new RadioButton(a);
        VassalUi.styleRadioButton(rb);
        rb.setId(View.generateViewId());
        rb.setText(label);
        rb.setTextColor(VassalUi.TEXT_DARK);
        rb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        rb.setPadding(dp(a, 2), dp(a, 4), dp(a, 2), dp(a, 4));
        rb.setMinHeight(dp(a, 38));
        rb.setLayoutParams(new RadioGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        group.addView(rb);
        buttons.add(rb);
        kinds.add(kind);
        setups.add(ps);
    }

    private static final class BoardChoiceUI {
        final VmodModule.MapDef map;
        final List<VmodModule.BoardDef> possible;
        final List<RadioButton> radios = new ArrayList<>();
        final List<CheckBox> checks = new ArrayList<>();
        CheckBox reverseCheck;

        BoardChoiceUI(VmodModule.MapDef map) {
            this.map = map;
            this.possible = map == null ? new ArrayList<>() : map.possibleBoards;
        }

        List<VmodModule.BoardDef> selected() {
            List<VmodModule.BoardDef> out = new ArrayList<>();
            if (!checks.isEmpty()) {
                for (int i = 0; i < checks.size() && i < possible.size(); i++) {
                    if (checks.get(i).isChecked()) out.add(possible.get(i));
                }
            } else {
                for (int i = 0; i < radios.size() && i < possible.size(); i++) {
                    if (radios.get(i).isChecked()) {
                        out.add(possible.get(i));
                        break;
                    }
                }
            }
            return out;
        }
    }

    private static boolean applyBoardChoices(Activity activity, VmodModule module,
                                             List<BoardChoiceUI> choices) {
        for (BoardChoiceUI ui : choices) {
            List<VmodModule.BoardDef> sel = ui.selected();
            if (sel.isEmpty()) {
                Toast.makeText(activity, "请选择棋盘", Toast.LENGTH_SHORT).show();
                return false;
            }
            module.applyBoardSelection(ui.map, sel,
                ui.reverseCheck != null && ui.reverseCheck.isChecked());
        }
        return true;
    }

    public static FrameLayout show(final Activity activity, final VmodModule module,
                                   boolean hasAutosave, String savedName, String savedSide,
                                   final Listener listener) {
        final int sw = activity.getResources().getDisplayMetrics().widthPixels;
        final int sh = activity.getResources().getDisplayMetrics().heightPixels;
        final int panelW = Math.min(sw - dp(activity, 16), dp(activity, 620));
        final int panelH = Math.min(sh - dp(activity, 16), dp(activity, 560));

        final FrameLayout overlay = new FrameLayout(activity);
        overlay.setBackgroundColor(0x88000000);
        overlay.setClickable(true);
        overlay.setFocusable(true);

        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(VassalUi.panelBg());
        panel.setElevation(dp(activity, 8));
        overlay.addView(panel, new FrameLayout.LayoutParams(panelW, panelH, Gravity.CENTER));
        overlay.addOnLayoutChangeListener((v, left, top, right, bottom,
                                           oldLeft, oldTop, oldRight, oldBottom) -> {
            int avW = right - left;
            int avH = bottom - top;
            if (avW <= 0 || avH <= 0) {
                return;
            }
            int newW = Math.min(avW - dp(activity, 16), dp(activity, 620));
            int newH = Math.min(avH - dp(activity, 16), dp(activity, 560));
            ViewGroup.LayoutParams lp = panel.getLayoutParams();
            if (lp != null && (lp.width != newW || lp.height != newH)) {
                lp.width = newW;
                lp.height = newH;
                panel.setLayoutParams(lp);
            }
        });

        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackground(VassalUi.tabStripBg());
        header.setPadding(dp(activity, 8), dp(activity, 5), dp(activity, 8), dp(activity, 5));
        ImageView hi = new ImageView(activity);
        hi.setImageResource(R.drawable.ic_vassal16);
        header.addView(hi, new LinearLayout.LayoutParams(dp(activity, 18), dp(activity, 18)));
        TextView ht = new TextView(activity);
        ht.setText("开始游戏设置");
        ht.setTextColor(VassalUi.TEXT_DARK);
        ht.setTypeface(Typeface.DEFAULT_BOLD);
        ht.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        ht.setPadding(dp(activity, 6), 0, 0, 0);
        header.addView(ht, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView hmod = new TextView(activity);
        hmod.setText(module.displayName());
        hmod.setTextColor(VassalUi.TEXT_DARK);
        hmod.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        header.addView(hmod);
        panel.addView(header, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = new ScrollView(activity);
        scroll.setBackground(VassalUi.panelBg());
        scroll.setFillViewport(true);
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(activity, 10), dp(activity, 8), dp(activity, 10), dp(activity, 8));
        scroll.addView(body, new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        panel.addView(scroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout summary = new LinearLayout(activity);
        summary.setOrientation(LinearLayout.HORIZONTAL);
        summary.setGravity(Gravity.CENTER_VERTICAL);
        Bitmap coverBmp = null;
        if (module.aboutFile != null && !module.aboutFile.isEmpty() && module.images != null) {
            // Cover is shown only as a ~110x58dp thumbnail; avoid decoding the full-size image here.
            coverBmp = module.images.getScaled(module.aboutFile, dp(activity, 110), dp(activity, 58));
        }
        if (coverBmp != null) {
            ImageView cover = new ImageView(activity);
            cover.setImageBitmap(coverBmp);
            cover.setAdjustViewBounds(true);
            cover.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(activity, 110), dp(activity, 58));
            clp.setMargins(0, 0, dp(activity, 8), 0);
            summary.addView(cover, clp);
        }
        LinearLayout infoCol = new LinearLayout(activity);
        infoCol.setOrientation(LinearLayout.VERTICAL);
        TextView mTitle = new TextView(activity);
        String ver = module.version == null || module.version.isEmpty() ? "" : "  v" + module.version;
        mTitle.setText(module.displayName() + ver);
        mTitle.setTextColor(VassalUi.TEXT_DARK);
        mTitle.setTypeface(Typeface.DEFAULT_BOLD);
        mTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        infoCol.addView(mTitle);
        TextView mDesc = new TextView(activity);
        mDesc.setText(module.displayDescription());
        mDesc.setTextColor(0xFF444444);
        mDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        mDesc.setMaxLines(2);
        infoCol.addView(mDesc);
        summary.addView(infoCol, new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(summary, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        body.addView(divider(activity));
        body.addView(sectionTitle(activity, "玩家 / 座位"));

        LinearLayout nameRow = new LinearLayout(activity);
        nameRow.setOrientation(LinearLayout.HORIZONTAL);
        nameRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView nl = new TextView(activity);
        nl.setText("玩家姓名");
        nl.setTextColor(VassalUi.TEXT_DARK);
        nl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        nl.setWidth(dp(activity, 76));
        nameRow.addView(nl);
        final EditText nameEdit = new EditText(activity);
        nameEdit.setSingleLine(true);
        nameEdit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        nameEdit.setTextColor(VassalUi.TEXT_DARK);
        nameEdit.setBackground(VassalUi.textFieldBg());
        nameEdit.setPadding(dp(activity, 8), dp(activity, 6), dp(activity, 8), dp(activity, 6));
        nameEdit.setMinHeight(dp(activity, 38));
        nameEdit.setText(savedName == null || savedName.trim().isEmpty() ? "玩家" : savedName);
        nameRow.addView(nameEdit, new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(nameRow, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final RadioGroup sideGroup = new RadioGroup(activity);
        sideGroup.setOrientation(module.sides != null && module.sides.size() <= 3
            ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        final List<RadioButton> sideButtons = new ArrayList<>();
        if (module.sides == null || module.sides.isEmpty()) {
            TextView noSide = new TextView(activity);
            noSide.setText("此模块未定义阵营，按单人本地游戏开始。");
            noSide.setTextColor(0xFF555555);
            noSide.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            noSide.setPadding(0, dp(activity, 3), 0, dp(activity, 2));
            body.addView(noSide);
        } else {
            int checkedIdx = 0;
            for (int i = 0; i < module.sides.size(); i++) {
                String raw = module.sides.get(i);
                RadioButton rb = new RadioButton(activity);
                VassalUi.styleRadioButton(rb);
                rb.setId(View.generateViewId());
                rb.setTag(raw);
                rb.setText(module.sideDisplayNames.containsKey(raw) ? module.displaySide(raw) : sideDisplayName(raw));
                rb.setTextColor(VassalUi.TEXT_DARK);
                rb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                rb.setPadding(dp(activity, 4), dp(activity, 4), dp(activity, 10), dp(activity, 4));
                rb.setMinHeight(dp(activity, 38));
                RadioGroup.LayoutParams slp = sideGroup.getOrientation() == LinearLayout.HORIZONTAL
                    ? new RadioGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    : new RadioGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                sideGroup.addView(rb, slp);
                sideButtons.add(rb);
                if (raw.equals(savedSide)) {
                    checkedIdx = i;
                }
            }
            if (!sideButtons.isEmpty()) {
                sideGroup.check(sideButtons.get(checkedIdx).getId());
            }
            body.addView(sideGroup, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        final List<BoardChoiceUI> boardChoices = new ArrayList<>();
        final List<VmodModule.MapDef> selectableBoards = module.boardSelectionMaps();
        if (!selectableBoards.isEmpty()) {
            body.addView(divider(activity));
            body.addView(sectionTitle(activity, selectableBoards.size() > 1 ? "棋盘选择" : "棋盘选择"));
            for (VmodModule.MapDef md : selectableBoards) {
                if (selectableBoards.size() > 1 && md.name != null && !md.name.isEmpty()) {
                    TextView mapLabel = new TextView(activity);
                    mapLabel.setText(md.displayName() + (md.allowMultiple ? "（可多选）" : ""));
                    mapLabel.setTextColor(0xFF444444);
                    mapLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                    mapLabel.setPadding(0, dp(activity, 4), 0, dp(activity, 1));
                    body.addView(mapLabel);
                } else if (md.allowMultiple) {
                    TextView hint = new TextView(activity);
                    hint.setText("可多选，自动按网格拼接（2 张并排、3 张以上自动分行列）");
                    hint.setTextColor(0xFF555555);
                    hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
                    hint.setPadding(0, dp(activity, 2), 0, dp(activity, 2));
                    body.addView(hint);
                }
                BoardChoiceUI ui = new BoardChoiceUI(md);
                boardChoices.add(ui);
                if (md.allowMultiple) {
                    for (int i = 0; i < ui.possible.size(); i++) {
                        VmodModule.BoardDef bd = ui.possible.get(i);
                        CheckBox cb = new CheckBox(activity);
                        VassalUi.styleCheckBox(cb);
                        cb.setText(bd == null || bd.name == null || bd.name.isEmpty()
                            ? ("棋盘 " + (i + 1)) : bd.displayName());
                        cb.setTextColor(VassalUi.TEXT_DARK);
                        cb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                        cb.setPadding(dp(activity, 2), dp(activity, 2), dp(activity, 2), dp(activity, 2));
                        cb.setMinHeight(dp(activity, 34));
                        cb.setChecked(i == 0);
                        ui.checks.add(cb);
                        body.addView(cb, new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                    }
                } else {
                    RadioGroup group = new RadioGroup(activity);
                    group.setOrientation(LinearLayout.VERTICAL);
                    for (int i = 0; i < ui.possible.size(); i++) {
                        VmodModule.BoardDef bd = ui.possible.get(i);
                        RadioButton rb = new RadioButton(activity);
                        VassalUi.styleRadioButton(rb);
                        rb.setId(View.generateViewId());
                        rb.setText(bd == null || bd.name == null || bd.name.isEmpty()
                            ? ("棋盘 " + (i + 1)) : bd.displayName());
                        rb.setTextColor(VassalUi.TEXT_DARK);
                        rb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                        rb.setPadding(dp(activity, 2), dp(activity, 2), dp(activity, 2), dp(activity, 2));
                        rb.setMinHeight(dp(activity, 34));
                        group.addView(rb, new RadioGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                        ui.radios.add(rb);
                        if (i == 0) group.check(rb.getId());
                    }
                    body.addView(group, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                }
                boolean anyReversible = false;
                for (VmodModule.BoardDef bd : ui.possible) {
                    if (bd != null && bd.reversible) { anyReversible = true; break; }
                }
                if (anyReversible) {
                    CheckBox rc = new CheckBox(activity);
                    VassalUi.styleCheckBox(rc);
                    rc.setText("翻转棋盘 180°（可翻转棋盘，按原版反面使用）");
                    rc.setTextColor(VassalUi.TEXT_DARK);
                    rc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                    rc.setPadding(dp(activity, 2), dp(activity, 2), dp(activity, 2), dp(activity, 2));
                    rc.setMinHeight(dp(activity, 34));
                    ui.reverseCheck = rc;
                    body.addView(rc, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                }
            }
        }

        body.addView(sectionTitle(activity, "开局 / 配置"));
        final RadioGroup setupGroup = new RadioGroup(activity);
        setupGroup.setOrientation(LinearLayout.VERTICAL);
        final List<RadioButton> optionButtons = new ArrayList<>();
        final List<Integer> kinds = new ArrayList<>();
        final List<VmodModule.PredefinedSetupDef> setups = new ArrayList<>();
        boolean anyPredefined = false;
        if (module.predefinedSetups != null) {
            for (VmodModule.PredefinedSetupDef ps : module.predefinedSetups) {
                if (!ps.isMenu && ps.name != null && !ps.name.isEmpty()) {
                    anyPredefined = true;
                    break;
                }
            }
        }
        if (anyPredefined) {
            for (VmodModule.PredefinedSetupDef ps : module.predefinedSetups) {
                if (ps.isMenu || ps.name == null || ps.name.isEmpty()) {
                    continue;
                }
                boolean emptyFile = ps.file == null || ps.file.isEmpty();
                String label = ps.displayName().trim() + (emptyFile ? "（初始空局）" : "");
                addOption(activity, setupGroup, optionButtons, kinds, setups,
                    label, KIND_PREDEF, ps);
            }
            addOption(activity, setupGroup, optionButtons, kinds, setups,
                "默认初始设置（模块初始棋子）", KIND_DEFAULT, null);
            if (hasAutosave) {
                addOption(activity, setupGroup, optionButtons, kinds, setups,
                    "继续上次进度（自动存档）", KIND_CONTINUE, null);
            }
            if (!optionButtons.isEmpty()) {
                setupGroup.check(optionButtons.get(0).getId());
            }
        } else {
            if (hasAutosave) {
                addOption(activity, setupGroup, optionButtons, kinds, setups,
                    "继续上次进度（自动存档）", KIND_CONTINUE, null);
            }
            addOption(activity, setupGroup, optionButtons, kinds, setups,
                "默认初始设置（模块初始棋子）", KIND_DEFAULT, null);
            if (!optionButtons.isEmpty()) {
                setupGroup.check(optionButtons.get(0).getId());
            }
        }
        body.addView(setupGroup, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout footer = new LinearLayout(activity);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        footer.setBackground(VassalUi.tabStripBg());
        footer.setPadding(dp(activity, 8), dp(activity, 6), dp(activity, 8), dp(activity, 6));
        Button backBtn = makeButton(activity, "返回");
        backBtn.setOnClickListener(v -> listener.onCancel());
        Button loadBtn = makeButton(activity, "载入 .vsav 存档…");
        loadBtn.setOnClickListener(v -> {
            if (!applyBoardChoices(activity, module, boardChoices)) return;
            String pname = nameEdit.getText().toString().trim();
            if (pname.isEmpty()) {
                pname = "玩家";
            }
            String side = "";
            for (RadioButton rb : sideButtons) {
                if (rb.isChecked() && rb.getTag() instanceof String) {
                    side = (String) rb.getTag();
                    break;
                }
            }
            listener.onLoadFile(pname, side);
        });
        Button startBtn = makeButton(activity, "开始游戏");
        startBtn.setTypeface(Typeface.DEFAULT_BOLD);
        startBtn.setTextColor(VassalUi.ACCENT);
        startBtn.setOnClickListener(v -> {
            if (!applyBoardChoices(activity, module, boardChoices)) return;
            String pname = nameEdit.getText().toString().trim();
            if (pname.isEmpty()) {
                Toast.makeText(activity, "请输入玩家姓名", Toast.LENGTH_SHORT).show();
                return;
            }
            String side = "";
            for (RadioButton rb : sideButtons) {
                if (rb.isChecked() && rb.getTag() instanceof String) {
                    side = (String) rb.getTag();
                    break;
                }
            }
            int optIdx = -1;
            for (int i = 0; i < optionButtons.size(); i++) {
                if (optionButtons.get(i).isChecked()) {
                    optIdx = i;
                    break;
                }
            }
            if (optIdx < 0) {
                optIdx = 0;
            }
            listener.onStart(pname, side, kinds.get(optIdx), setups.get(optIdx),
                optionButtons.get(optIdx).getText().toString());
        });
        footer.addView(backBtn);
        footer.addView(loadBtn);
        footer.addView(startBtn);
        panel.addView(footer, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return overlay;
    }
}
