package org.vassalengine.android;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Home library: imported .vmod modules and saved games live inside the app's private
 * storage, are shown as cards and can be opened, exported or deleted from here.
 */
public class MainActivity extends Activity {
    private static final int REQ_IMPORT_MODULE = 1001;
    private static final int REQ_IMPORT_SAVE = 1002;
    private static final int REQ_EXPORT = 1003;
    private static final int REQ_IMPORT_EXT = 1004;
    private static final String BUNDLED_TAG = "0.1.2";
    private static final Object BUNDLED_LOCK = new Object();
    private static final String[][] BUNDLED_VMODS = {
        {"alamein.vmod", "阿拉曼战役.vmod"},
        {"kharkov.vmod", "哈尔科夫攻防战.vmod"},
        {"compass.vmod", "罗盘行动.vmod"},
        {"dunkirk.vmod", "敦刻尔克.vmod"}
    };

    private static class ExtMeta {
        File file;
        String moduleName = "";
        String version = "";
        String description = "";
        long size;
        long modified;
    }

    private static class ModuleMeta {
        File file;
        String name = "";
        String version = "";
        String description = "";
        long size;
        long modified;
    }

    private static class SaveMeta {
        File file;
        String moduleName = "";
        String description = "";
        long size;
        long modified;
    }

    private final List<ModuleMeta> modules = new ArrayList<>();
    private final List<SaveMeta> saves = new ArrayList<>();
    private final List<ExtMeta> extensions = new ArrayList<>();
    private final Map<String, ModuleMeta> moduleCache = new HashMap<>();
    private final Map<String, SaveMeta> saveCache = new HashMap<>();
    private final Map<String, ExtMeta> extCache = new HashMap<>();
    private final Handler ui = new Handler(Looper.getMainLooper());

    private LinearLayout moduleList;
    private LinearLayout saveList;
    private LinearLayout extList;
    private TextView moduleEmpty;
    private TextView saveEmpty;
    private TextView extEmpty;
    private TextView moduleTitle;
    private TextView saveTitle;
    private TextView extTitle;
    private TextView summaryHint;
    private EditText searchBox;
    private String query = "";
    private final Map<String, Integer> saveCountByModule = new HashMap<>();
    private File exportSource;
    private int refreshSeq;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        VassalUi.applyLightSystemBars(this);
        if (handlePathIntent(getIntent())) {
            finish();
            return;
        }
        buildLibraryUi();
        refreshLibrary();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (moduleList != null) {
            refreshLibrary();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (handlePathIntent(intent)) {
            finish();
        } else if (moduleList != null) {
            refreshLibrary();
        }
    }

    private boolean handlePathIntent(Intent intent) {
        if (intent == null) return false;
        String path = intent.getStringExtra("path");
        if (path == null) return false;
        File f = new File(path);
        if (!f.isFile() || !f.getName().toLowerCase(Locale.ROOT).endsWith(".vmod")) {
            return false;
        }
        openModule(f);
        return true;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    // ------------------------------------------------------------------
    // Home UI
    // ------------------------------------------------------------------

    private void buildLibraryUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFE9E9E9);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackground(VassalUi.toolbarBg());
        header.setPadding(dp(12), dp(10), dp(12), dp(10));
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_vassal);
        header.addView(icon, new LinearLayout.LayoutParams(dp(34), dp(34)));
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setPadding(dp(10), 0, 0, 0);
        TextView appTitle = new TextView(this);
        appTitle.setText("VASSAL for Android");
        appTitle.setTextColor(VassalUi.TEXT_DARK);
        appTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        appTitle.setTypeface(Typeface.DEFAULT_BOLD);
        titles.addView(appTitle);
        TextView subtitle = new TextView(this);
        subtitle.setText("内置模块与导入的存档保存在本机，点击即可开始或续玩");
        subtitle.setTextColor(VassalUi.TEXT_MUTED);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        titles.addView(subtitle);
        header.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(header, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setPadding(dp(10), dp(8), dp(10), dp(6));
        actions.setBackgroundColor(0xFFF3F3F3);
        Button importModule = new Button(this);
        importModule.setText("＋ 导入 .vmod 模块");
        VassalUi.styleButton(importModule, 13, this);
        importModule.setPadding(dp(8), dp(8), dp(8), dp(8));
        importModule.setOnClickListener(v -> pickFile(false));
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp1.rightMargin = dp(5);
        actions.addView(importModule, lp1);

        Button importSave = new Button(this);
        importSave.setText("＋ 导入 .vsav 存档");
        VassalUi.styleButton(importSave, 13, this);
        importSave.setPadding(dp(8), dp(8), dp(8), dp(8));
        importSave.setOnClickListener(v -> pickFile(true));
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp2.leftMargin = dp(5);
        actions.addView(importSave, lp2);
        root.addView(actions, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout extRow = new LinearLayout(this);
        extRow.setOrientation(LinearLayout.HORIZONTAL);
        extRow.setPadding(dp(10), 0, dp(10), dp(4));
        extRow.setBackgroundColor(0xFFF3F3F3);
        Button importExt = new Button(this);
        importExt.setText("＋ 导入 .vmdx 模块扩展");
        VassalUi.styleButton(importExt, 12, this);
        importExt.setPadding(dp(8), dp(6), dp(8), dp(6));
        importExt.setOnClickListener(v -> pickExtension());
        extRow.addView(importExt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(extRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView hint = new TextView(this);
        hint.setText("导入后直接加入下方资料库；卡片可打开、导出或删除");
        hint.setTextColor(VassalUi.TEXT_MUTED);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        hint.setPadding(dp(12), dp(2), dp(12), dp(2));
        root.addView(hint, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.setPadding(dp(10), dp(4), dp(10), dp(6));
        searchBox = new EditText(this);
        searchBox.setSingleLine(true);
        searchBox.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        searchBox.setTextColor(VassalUi.TEXT_DARK);
        searchBox.setHint("搜索模块或存档（名称 / 文件名 / 描述）");
        searchBox.setHintTextColor(0xFF8A8A8A);
        searchBox.setBackground(VassalUi.textFieldBg());
        searchBox.setPadding(dp(9), dp(7), dp(9), dp(7));
        searchBox.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
            }
            @Override public void afterTextChanged(Editable s) {
                query = s == null ? "" : s.toString().trim().toLowerCase(Locale.ROOT);
                renderLibrary();
            }
        });
        searchRow.addView(searchBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button clearSearch = cardButton("清除", false, v -> searchBox.setText(""));
        LinearLayout.LayoutParams csp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        csp.leftMargin = dp(6);
        searchRow.addView(clearSearch, csp);
        root.addView(searchRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        summaryHint = new TextView(this);
        summaryHint.setTextColor(VassalUi.TEXT_MUTED);
        summaryHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        summaryHint.setPadding(dp(12), dp(0), dp(12), dp(4));
        root.addView(summaryHint, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFFE9E9E9);
        scroll.setFillViewport(true);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(10), dp(6), dp(10), dp(18));
        scroll.addView(body, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        moduleTitle = sectionTitle("已加载模块");
        body.addView(moduleTitle, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        moduleList = new LinearLayout(this);
        moduleList.setOrientation(LinearLayout.VERTICAL);
        body.addView(moduleList, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        moduleEmpty = emptyHint("还没有模块。\n点击上方「导入 .vmod 模块」，选择手机里的模块文件即可加入资料库。");
        body.addView(moduleEmpty, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View gap = new View(this);
        body.addView(gap, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(10)));

        extTitle = sectionTitle("模块扩展");
        body.addView(extTitle, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        extList = new LinearLayout(this);
        extList.setOrientation(LinearLayout.VERTICAL);
        body.addView(extList, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        extEmpty = emptyHint("还没有模块扩展。\n点击上方「导入 .vmdx 模块扩展」加入，游戏载入模块时会自动匹配加载。");
        body.addView(extEmpty, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View gapExt = new View(this);
        body.addView(gapExt, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8)));

        saveTitle = sectionTitle("存档库");
        body.addView(saveTitle, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        saveList = new LinearLayout(this);
        saveList.setOrientation(LinearLayout.VERTICAL);
        body.addView(saveList, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        saveEmpty = emptyHint("还没有存档。\n在游戏里点「文件 → 保存到首页存档库」，或点击上方「导入 .vsav 存档」。");
        body.addView(saveEmpty, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
    }

    private TextView sectionTitle(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(VassalUi.TEXT_DARK);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(dp(4), dp(8), dp(4), dp(6));
        return tv;
    }

    private TextView emptyHint(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(VassalUi.TEXT_MUTED);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setGravity(Gravity.CENTER);
        tv.setLineSpacing(dp(2), 1.15f);
        tv.setPadding(dp(14), dp(18), dp(14), dp(18));
        return tv;
    }

    private Button cardButton(String text, boolean primary, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        VassalUi.styleButton(b, 12, this);
        b.setPadding(dp(11), dp(6), dp(11), dp(6));
        b.setMinHeight(dp(34));
        b.setMinimumHeight(dp(34));
        if (primary) {
            b.setTextColor(VassalUi.ACCENT);
            b.setTypeface(Typeface.DEFAULT_BOLD);
        }
        b.setOnClickListener(l);
        return b;
    }

    private LinearLayout cardShell() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(VassalUi.itemBg());
        card.setPadding(dp(10), dp(9), dp(10), dp(8));
        card.setClickable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        card.setLayoutParams(lp);
        return card;
    }

    private boolean matchesQuery(String... values) {
        if (query == null || query.isEmpty()) return true;
        for (String v : values) {
            if (v != null && v.toLowerCase(Locale.ROOT).contains(query)) return true;
        }
        return false;
    }

    private void renderLibrary() {
        if (moduleList == null) return;
        moduleList.removeAllViews();
        saveList.removeAllViews();
        saveCountByModule.clear();
        for (SaveMeta sm : saves) {
            String key = sm.moduleName == null ? "" : sm.moduleName.trim();
            if (!key.isEmpty()) {
                Integer c = saveCountByModule.get(key);
                saveCountByModule.put(key, c == null ? 1 : c + 1);
            }
        }
        List<ModuleMeta> shownModules = new ArrayList<>();
        for (ModuleMeta m : modules) {
            if (matchesQuery(m.name, m.description, m.version, m.file.getName())) shownModules.add(m);
        }
        List<SaveMeta> shownSaves = new ArrayList<>();
        for (SaveMeta sm : saves) {
            if (matchesQuery(sm.moduleName, sm.description, sm.file.getName())) shownSaves.add(sm);
        }
        moduleTitle.setText("已加载模块（" + shownModules.size() + "）");
        saveTitle.setText("存档库（" + shownSaves.size() + "）");
        extList.removeAllViews();
        List<ExtMeta> shownExts = new ArrayList<>();
        for (ExtMeta em : extensions) {
            if (matchesQuery(em.moduleName, em.description, em.version, em.file.getName())) shownExts.add(em);
        }
        extTitle.setText("模块扩展（" + shownExts.size() + "）");
        extEmpty.setVisibility(shownExts.isEmpty() ? View.VISIBLE : View.GONE);
        for (ExtMeta em : shownExts) extList.addView(buildExtCard(em));
        if (summaryHint != null) {
            String extra = query != null && !query.isEmpty()
                ? " · 当前筛选：" + query : "";
            summaryHint.setText("共 " + modules.size() + " 个模块 · " + extensions.size()
                + " 个扩展 · " + saves.size() + " 个存档" + extra);
        }
        moduleEmpty.setVisibility(shownModules.isEmpty() ? View.VISIBLE : View.GONE);
        saveEmpty.setVisibility(shownSaves.isEmpty() ? View.VISIBLE : View.GONE);
        if (shownModules.isEmpty() && !modules.isEmpty() && query != null && !query.isEmpty()) {
            moduleEmpty.setText("没有匹配的模块，试试其他关键词。");
        } else {
            moduleEmpty.setText("还没有模块。\n点击上方「导入 .vmod 模块」，选择手机里的模块文件即可加入资料库。");
        }
        if (shownSaves.isEmpty() && !saves.isEmpty() && query != null && !query.isEmpty()) {
            saveEmpty.setText("没有匹配的存档，试试其他关键词。");
        } else {
            saveEmpty.setText("还没有存档。\n在游戏里点「文件 → 保存到首页存档库」，或点击上方「导入 .vsav 存档」。");
        }
        for (ModuleMeta m : shownModules) {
            moduleList.addView(buildModuleCard(m));
        }
        for (SaveMeta sm : shownSaves) {
            saveList.addView(buildSaveCard(sm));
        }
    }

    private boolean hasDuplicateModuleName(ModuleMeta target) {
        int count = 0;
        for (ModuleMeta m : modules) {
            if (m != null && target.name != null && target.name.equals(m.name)) {
                if (++count > 1) return true;
            }
        }
        return false;
    }

    private View buildModuleCard(final ModuleMeta m) {
        LinearLayout card = cardShell();
        card.setOnClickListener(v -> openModule(m.file));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_vassal);
        top.addView(icon, new LinearLayout.LayoutParams(dp(34), dp(34)));
        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(10), 0, 0, 0);
        TextView name = new TextView(this);
        name.setText(m.name == null || m.name.isEmpty() ? m.file.getName() : m.name);
        name.setTextColor(VassalUi.TEXT_DARK);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(name, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView meta = new TextView(this);
        StringBuilder sb = new StringBuilder();
        if (!m.version.isEmpty()) sb.append("v").append(m.version).append("  ·  ");
        sb.append(formatSize(m.size)).append("  ·  ").append(formatDate(m.modified));
        if (hasDuplicateModuleName(m)) {
            sb.append("  ·  ").append(m.file.getName());
        }
        Integer sc = saveCountByModule.get(m.name == null ? "" : m.name.trim());
        if (sc != null && sc > 0) {
            sb.append("  ·  存档 ").append(sc).append(" 个");
        }
        meta.setText(sb.toString());
        meta.setTextColor(VassalUi.TEXT_MUTED);
        meta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        info.addView(meta, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (m.description != null && !m.description.trim().isEmpty()) {
            TextView desc = new TextView(this);
            desc.setText(m.description.trim());
            desc.setTextColor(VassalUi.TEXT_MUTED);
            desc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            desc.setMaxLines(2);
            desc.setEllipsize(TextUtils.TruncateAt.END);
            desc.setPadding(0, dp(2), 0, 0);
            info.addView(desc, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        top.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(top, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.END);
        row.setPadding(0, dp(7), 0, 0);
        row.addView(cardButton("开始游戏", true, v -> openModule(m.file)));
        View gap1 = new View(this);
        row.addView(gap1, new LinearLayout.LayoutParams(dp(6), 1));
        row.addView(cardButton("导出", false, v -> beginExport(m.file, safeName(m.name) + ".vmod")));
        View gap2 = new View(this);
        row.addView(gap2, new LinearLayout.LayoutParams(dp(6), 1));
        row.addView(cardButton("删除", false, v -> confirmDelete(m.file, m.name, false)));
        card.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return card;
    }

    private View buildExtCard(final ExtMeta em) {
        LinearLayout card = cardShell();
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_chart);
        top.addView(icon, new LinearLayout.LayoutParams(dp(30), dp(30)));
        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(10), 0, 0, 0);
        TextView name = new TextView(this);
        name.setText((em.moduleName == null || em.moduleName.isEmpty() ? "模块扩展" : em.moduleName + " 扩展"));
        name.setTextColor(VassalUi.TEXT_DARK);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(name, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView meta = new TextView(this);
        StringBuilder sb = new StringBuilder();
        if (em.version != null && !em.version.isEmpty()) sb.append("v").append(em.version).append("  ·  ");
        sb.append(formatSize(em.size)).append("  ·  ").append(formatDate(em.modified)).append("  ·  ").append(em.file.getName());
        meta.setText(sb.toString());
        meta.setTextColor(VassalUi.TEXT_MUTED);
        meta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        info.addView(meta, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (em.description != null && !em.description.trim().isEmpty()) {
            TextView desc = new TextView(this);
            desc.setText(em.description.trim());
            desc.setTextColor(VassalUi.TEXT_MUTED);
            desc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            desc.setMaxLines(2);
            desc.setEllipsize(TextUtils.TruncateAt.END);
            info.addView(desc, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        top.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(top, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.END);
        row.setPadding(0, dp(7), 0, 0);
        row.addView(cardButton("导出", false, v -> beginExport(em.file, em.file.getName())));
        View gap1 = new View(this);
        row.addView(gap1, new LinearLayout.LayoutParams(dp(6), 1));
        row.addView(cardButton("删除", false, v -> confirmDelete(em.file, em.file.getName(), false)));
        card.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return card;
    }

    private View buildSaveCard(final SaveMeta sm) {
        LinearLayout card = cardShell();
        card.setOnClickListener(v -> openSave(sm));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_chart);
        top.addView(icon, new LinearLayout.LayoutParams(dp(30), dp(30)));
        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(10), 0, 0, 0);
        TextView name = new TextView(this);
        String title = sm.moduleName == null || sm.moduleName.isEmpty()
            ? stripExtension(sm.file.getName()) : sm.moduleName;
        name.setText(title);
        name.setTextColor(VassalUi.TEXT_DARK);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(name, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView meta = new TextView(this);
        StringBuilder sb = new StringBuilder();
        sb.append(formatDate(sm.modified)).append("  ·  ").append(formatSize(sm.size));
        sb.append("  ·  ").append(sm.file.getName());
        if (sm.description != null && !sm.description.isEmpty()) {
            sb.append("\n").append(sm.description);
        }
        meta.setText(sb.toString());
        meta.setTextColor(VassalUi.TEXT_MUTED);
        meta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        meta.setMaxLines(2);
        meta.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(meta, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        top.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(top, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.END);
        row.setPadding(0, dp(7), 0, 0);
        row.addView(cardButton("继续游戏", true, v -> openSave(sm)));
        View gap1 = new View(this);
        row.addView(gap1, new LinearLayout.LayoutParams(dp(6), 1));
        row.addView(cardButton("导出", false, v -> beginExport(sm.file, sm.file.getName())));
        View gap2 = new View(this);
        row.addView(gap2, new LinearLayout.LayoutParams(dp(6), 1));
        row.addView(cardButton("删除", false, v -> confirmDelete(sm.file, title, true)));
        card.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return card;
    }

    // ------------------------------------------------------------------
    // Library scan & metadata
    // ------------------------------------------------------------------

    private File modulesDir() {
        File dir = new File(getFilesDir(), "modules");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private File savedGamesDir() {
        File dir = new File(getFilesDir(), "savedgames");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private File extensionsDir() {
        File dir = new File(getFilesDir(), "extensions");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private void refreshLibrary() {
        final int seq = ++refreshSeq;
        final File ext = getExternalFilesDir(null);
        new Thread(() -> {
            final List<ModuleMeta> mods = scanModules(ext);
            final List<ExtMeta> exts = scanExtensions();
            final List<SaveMeta> svs = scanSaves(mods);
            ui.post(() -> {
                if (seq != refreshSeq || isFinishing()) return;
                modules.clear();
                modules.addAll(mods);
                extensions.clear();
                extensions.addAll(exts);
                saves.clear();
                saves.addAll(svs);
                renderLibrary();
            });
        }).start();
    }

    private void ensureBundledVmods() {
        synchronized (BUNDLED_LOCK) {
            File dir = modulesDir();
            android.content.SharedPreferences prefs = getSharedPreferences("vassal", MODE_PRIVATE);
            boolean refresh = !BUNDLED_TAG.equals(prefs.getString("bundledVmodsTag", ""));
            boolean allOk = true;
            for (String[] entry : BUNDLED_VMODS) {
                File dest = new File(dir, entry[1]);
                if (!refresh && dest.isFile() && dest.length() > 0) continue;
                File tmp = new File(dir, ".bundled_" + entry[0] + ".tmp");
                try (InputStream in = getAssets().open("vmods/" + entry[0]);
                     FileOutputStream out = new FileOutputStream(tmp)) {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    out.getFD().sync();
                } catch (Throwable t) {
                    android.util.Log.w("VassalMain", "bundled copy failed " + entry[0], t);
                    try { tmp.delete(); } catch (Throwable ignored) {}
                    allOk = false;
                    continue;
                }
                if (dest.exists()) dest.delete();
                if (!tmp.renameTo(dest)) {
                    try {
                        java.nio.file.Files.move(tmp.toPath(), dest.toPath(),
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    } catch (Throwable t) {
                        android.util.Log.w("VassalMain", "bundled rename failed " + entry[1], t);
                        allOk = false;
                    }
                }
            }
            if (refresh && allOk) {
                prefs.edit().putString("bundledVmodsTag", BUNDLED_TAG).apply();
            }
        }
    }

    private List<ModuleMeta> scanModules(File ext) {
        ensureBundledVmods();
        List<File> files = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        collectFiles(modulesDir(), ".vmod", files, seen);
        if (ext != null) collectFiles(ext, ".vmod", files, seen);
        files.sort(Comparator.comparingLong(File::lastModified).reversed());
        List<ModuleMeta> out = new ArrayList<>();
        for (File f : files) {
            String key = f.getAbsolutePath() + "|" + f.length() + "|" + f.lastModified();
            ModuleMeta meta = moduleCache.get(key);
            if (meta == null) {
                meta = readModuleMeta(f);
                moduleCache.put(key, meta);
            }
            out.add(meta);
        }
        return out;
    }

    private List<ExtMeta> scanExtensions() {
        List<File> files = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        collectFiles(extensionsDir(), ".vmdx", files, seen);
        files.sort(Comparator.comparingLong(File::lastModified).reversed());
        List<ExtMeta> out = new ArrayList<>();
        for (File f : files) {
            String key = f.getAbsolutePath() + "|" + f.length() + "|" + f.lastModified();
            ExtMeta meta = extCache.get(key);
            if (meta == null) {
                meta = readExtMeta(f);
                extCache.put(key, meta);
            }
            out.add(meta);
        }
        return out;
    }

    private ExtMeta readExtMeta(File f) {
        ExtMeta em = new ExtMeta();
        em.file = f;
        em.size = f.length();
        em.modified = f.lastModified();
        try (ZipFile z = new ZipFile(f)) {
            ZipEntry md = findEntry(z, "moduledata");
            if (md != null) {
                String text = readEntryPrefix(z, md, 8192);
                String n = tagText(text, "name");
                if (n.isEmpty()) n = tagText(text, "moduleName");
                em.moduleName = xmlDecode(n).trim();
            }
            ZipEntry ed = findEntry(z, "extensiondata");
            if (ed != null) {
                String text = readEntryPrefix(z, ed, 8192);
                String v = tagText(text, "version");
                em.version = xmlDecode(v).trim();
                String d = tagText(text, "description");
                em.description = xmlDecode(d).trim();
            }
            if (em.moduleName.isEmpty()) {
                ZipEntry bf = findEntry(z, "buildFile.xml");
                if (bf == null) bf = findEntry(z, "buildfile");
                if (bf != null) {
                    String text = readEntryPrefix(z, bf, 8192);
                    Matcher m = Pattern.compile("module\\s*=\\s*\"([^\"]*)\"").matcher(text);
                    if (m.find()) em.moduleName = xmlDecode(m.group(1)).trim();
                }
            }
        } catch (Throwable ignored) {
        }
        return em;
    }

    private List<SaveMeta> scanSaves(List<ModuleMeta> mods) {
        List<File> files = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        collectFiles(savedGamesDir(), ".vsav", files, seen);
        files.sort(Comparator.comparingLong(File::lastModified).reversed());
        List<SaveMeta> out = new ArrayList<>();
        for (File f : files) {
            String key = f.getAbsolutePath() + "|" + f.length() + "|" + f.lastModified();
            SaveMeta meta = saveCache.get(key);
            if (meta == null) {
                meta = readSaveMeta(f, mods);
                saveCache.put(key, meta);
            }
            out.add(meta);
        }
        return out;
    }

    private void collectFiles(File dir, String suffix, List<File> out, Set<String> seen) {
        File[] arr = dir == null ? null : dir.listFiles();
        if (arr == null) return;
        for (File f : arr) {
            if (f.isFile() && f.getName().toLowerCase(Locale.ROOT).endsWith(suffix)) {
                String path = f.getAbsolutePath();
                if (seen.add(path)) out.add(f);
            }
        }
    }

    private ModuleMeta readModuleMeta(File f) {
        ModuleMeta m = new ModuleMeta();
        m.file = f;
        m.size = f.length();
        m.modified = f.lastModified();
        String fallback = stripExtension(f.getName());
        m.name = fallback;
        try (ZipFile z = new ZipFile(f)) {
            ZipEntry e = findEntry(z, "buildFile.xml");
            if (e == null) e = findEntry(z, "buildfile");
            if (e != null) {
                String text = readEntryPrefix(z, e, 16384);
                Matcher mn = Pattern.compile("name\\s*=\\s*\"([^\"]*)\"").matcher(text);
                if (mn.find()) {
                    String n = xmlDecode(mn.group(1)).trim();
                    if (!n.isEmpty()) m.name = n;
                }
                Matcher mv = Pattern.compile("version\\s*=\\s*\"([^\"]*)\"").matcher(text);
                if (mv.find()) m.version = xmlDecode(mv.group(1)).trim();
                Matcher md = Pattern.compile("description\\s*=\\s*\"([^\"]*)\"").matcher(text);
                if (md.find()) {
                    String d = xmlDecode(md.group(1)).trim();
                    if (d.length() > 160) d = d.substring(0, 160) + "…";
                    m.description = d;
                }
            }
        } catch (Throwable ignored) {
        }
        return m;
    }

    private SaveMeta readSaveMeta(File f, List<ModuleMeta> mods) {
        SaveMeta sm = new SaveMeta();
        sm.file = f;
        sm.size = f.length();
        sm.modified = f.lastModified();
        try (ZipFile z = new ZipFile(f)) {
            ZipEntry md = findEntry(z, "moduledata");
            if (md != null) {
                String text = readEntryPrefix(z, md, 8192);
                String n = tagText(text, "name");
                if (n.isEmpty()) n = tagText(text, "moduleName");
                sm.moduleName = xmlDecode(n).trim();
            }
            ZipEntry sd = findEntry(z, "savedata");
            if (sd != null) {
                String text = readEntryPrefix(z, sd, 8192);
                sm.description = xmlDecode(tagText(text, "description")).trim();
                if (sm.moduleName.isEmpty()) {
                    String n = tagText(text, "moduleName");
                    if (n.isEmpty()) n = tagText(text, "name");
                    sm.moduleName = xmlDecode(n).trim();
                }
            }
        } catch (Throwable ignored) {
        }
        if (sm.moduleName.isEmpty() && mods != null) {
            String fname = f.getName();
            for (ModuleMeta m : mods) {
                if (m.name != null && !m.name.isEmpty() && fname.startsWith(safeName(m.name) + "_")) {
                    sm.moduleName = m.name;
                    break;
                }
            }
        }
        return sm;
    }

    private static ZipEntry findEntry(ZipFile z, String name) {
        ZipEntry e = z.getEntry(name);
        if (e != null) return e;
        java.util.Enumeration<? extends ZipEntry> en = z.entries();
        while (en.hasMoreElements()) {
            ZipEntry c = en.nextElement();
            if (c.getName().equalsIgnoreCase(name)) return c;
        }
        return null;
    }

    private static String readEntryPrefix(ZipFile z, ZipEntry e, int maxBytes) {
        try (InputStream in = z.getInputStream(e)) {
            byte[] buf = new byte[4096];
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            int n;
            while (bos.size() < maxBytes && (n = in.read(buf, 0, Math.min(buf.length, maxBytes - bos.size()))) > 0) {
                bos.write(buf, 0, n);
            }
            return new String(bos.toByteArray(), StandardCharsets.UTF_8);
        } catch (Throwable t) {
            return "";
        }
    }

    private static String tagText(String xml, String tag) {
        if (xml == null) return "";
        Matcher m = Pattern.compile("<" + Pattern.quote(tag) + ">([\\s\\S]*?)</" + Pattern.quote(tag) + ">").matcher(xml);
        return m.find() ? m.group(1) : "";
    }

    private static String xmlDecode(String s) {
        if (s == null) return "";
        String out = s.replace("&lt;", "<").replace("&gt;", ">")
            .replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&");
        try {
            Matcher m = Pattern.compile("&#x([0-9a-fA-F]+);").matcher(out);
            StringBuffer sb = new StringBuffer();
            while (m.find()) {
                m.appendReplacement(sb, Matcher.quoteReplacement(
                    String.valueOf((char) Integer.parseInt(m.group(1), 16))));
            }
            m.appendTail(sb);
            out = sb.toString();
            Matcher m2 = Pattern.compile("&#([0-9]+);").matcher(out);
            StringBuilder sb2 = new StringBuilder();
            while (m2.find()) {
                m2.appendReplacement(sb2, Matcher.quoteReplacement(
                    String.valueOf((char) Integer.parseInt(m2.group(1)))));
            }
            m2.appendTail(sb2);
            out = sb2.toString();
        } catch (Throwable ignored) {
        }
        return out;
    }

    // ------------------------------------------------------------------
    // Open / delete / export
    // ------------------------------------------------------------------

    private void openModule(File f) {
        if (f == null || !f.isFile()) {
            toast("模块文件不存在");
            return;
        }
        Intent i = new Intent(this, GameActivity.class);
        i.putExtra(GameActivity.EXTRA_PATH, f.getAbsolutePath());
        startActivity(i);
    }

    private ModuleMeta resolveModuleForSave(SaveMeta sm) {
        if (modules.isEmpty()) return null;
        String target = sm.moduleName == null ? "" : sm.moduleName.trim();
        if (!target.isEmpty()) {
            for (ModuleMeta m : modules) {
                if (m.name != null && m.name.trim().equalsIgnoreCase(target)) return m;
            }
        }
        String fname = sm.file.getName();
        for (ModuleMeta m : modules) {
            if (m.name != null && !m.name.isEmpty() && fname.startsWith(safeName(m.name) + "_")) {
                return m;
            }
        }
        if (modules.size() == 1) return modules.get(0);
        return null;
    }

    private void openSave(final SaveMeta sm) {
        if (sm == null || sm.file == null || !sm.file.isFile()) {
            toast("存档文件不存在");
            return;
        }
        ModuleMeta mod = resolveModuleForSave(sm);
        if (mod != null) {
            launchSave(mod, sm);
            return;
        }
        if (modules.isEmpty()) {
            toast("请先导入对应的 .vmod 模块");
            return;
        }
        final String[] labels = new String[modules.size()];
        for (int i = 0; i < modules.size(); i++) {
            ModuleMeta m = modules.get(i);
            labels[i] = (m.name == null || m.name.isEmpty() ? m.file.getName() : m.name)
                + (m.version.isEmpty() ? "" : "  v" + m.version);
        }
        new VassalDialog.Builder(this)
            .setTitle("选择打开此存档的模块")
            .setItems(labels, (d, which) -> launchSave(modules.get(which), sm))
            .setNegativeButton("取消", null)
            .show();
    }

    private void launchSave(ModuleMeta mod, SaveMeta sm) {
        Intent i = new Intent(this, GameActivity.class);
        i.putExtra(GameActivity.EXTRA_PATH, mod.file.getAbsolutePath());
        i.putExtra(GameActivity.EXTRA_VSAV, sm.file.getAbsolutePath());
        startActivity(i);
    }

    private void confirmDelete(final File file, String label, final boolean save) {
        String name = label == null || label.isEmpty() ? file.getName() : label;
        new VassalDialog.Builder(this)
            .setTitle("删除" + (save ? "存档" : "模块"))
            .setMessage("确定从资料库中删除「" + name + "」吗？\n" +
                (save ? "该存档文件将从应用内删除。" : "只删除模块文件本身，不影响存档库。"))
            .setPositiveButton("删除", (d, w) -> {
                try {
                    if (file.exists() && file.delete()) {
                        toast("已删除：" + name);
                    } else {
                        toast("删除失败");
                    }
                } catch (Throwable t) {
                    toast("删除失败：" + t);
                }
                refreshLibrary();
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private void beginExport(File src, String suggestedName) {
        if (src == null || !src.isFile()) {
            toast("要导出的文件不存在");
            return;
        }
        exportSource = src;
        String name = suggestedName == null || suggestedName.isEmpty() ? src.getName() : suggestedName;
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/octet-stream");
        i.putExtra(Intent.EXTRA_TITLE, name);
        try {
            startActivityForResult(i, REQ_EXPORT);
        } catch (Throwable t) {
            toast("无法打开导出位置选择器：" + t);
        }
    }

    // ------------------------------------------------------------------
    // Import
    // ------------------------------------------------------------------

    private void pickExtension() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try {
            startActivityForResult(i, REQ_IMPORT_EXT);
        } catch (Throwable t) {
            toast("无法打开文件选择器：" + t);
        }
    }

    private void importExtensionUri(final Uri uri) {
        final String picked = displayName(uri, "扩展.vmdx");
        toast("正在导入扩展：" + picked);
        new Thread(() -> {
            File dir = extensionsDir();
            File tmp = new File(dir, ".import_" + System.currentTimeMillis() + ".tmp");
            try (InputStream in = getContentResolver().openInputStream(uri);
                 FileOutputStream fos = new FileOutputStream(tmp)) {
                if (in == null) throw new java.io.IOException("无法打开所选文件");
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
            } catch (Throwable t) {
                tmp.delete();
                ui.post(() -> toast("导入扩展失败：" + t));
                return;
            }
            boolean valid = false;
            try (ZipFile z = new ZipFile(tmp)) {
                valid = findEntry(z, "extensiondata") != null
                    || findEntry(z, "buildFile.xml") != null
                    || findEntry(z, "buildfile") != null;
            } catch (Throwable ignored) {
            }
            if (!valid) {
                tmp.delete();
                ui.post(() -> toast("不是有效的 VASSAL 模块扩展"));
                return;
            }
            String name = picked;
            if (!name.toLowerCase(Locale.ROOT).endsWith(".vmdx")) name += ".vmdx";
            File dest = uniqueFile(dir, name);
            if (!tmp.renameTo(dest)) {
                try {
                    java.nio.file.Files.copy(tmp.toPath(), dest.toPath());
                    tmp.delete();
                } catch (Throwable t) {
                    tmp.delete();
                    ui.post(() -> toast("导入扩展失败：" + t));
                    return;
                }
            }
            final String finalName = dest.getName();
            ui.post(() -> {
                toast("已加入模块扩展：" + finalName);
                refreshLibrary();
            });
        }).start();
    }

    private void pickFile(boolean save) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try {
            startActivityForResult(i, save ? REQ_IMPORT_SAVE : REQ_IMPORT_MODULE);
        } catch (Throwable t) {
            toast("无法打开文件选择器：" + t);
        }
    }

    private String displayName(Uri uri, String def) {
        String name = def;
        Cursor c = null;
        try {
            c = getContentResolver().query(uri, null, null, null, null);
            if (c != null) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0 && c.moveToFirst()) {
                    String n = c.getString(idx);
                    if (!TextUtils.isEmpty(n)) {
                        name = n.replaceAll("[\\\\/:*?\"<>|]", "_");
                    }
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) c.close();
        }
        return name;
    }

    private void importUri(final Uri uri, final boolean save) {
        final String picked = displayName(uri, save ? "存档.vsav" : "模块.vmod");
        toast("正在导入：" + picked);
        new Thread(() -> {
            File dir = save ? savedGamesDir() : modulesDir();
            File tmp = new File(dir, ".import_" + System.currentTimeMillis() + ".tmp");
            try (InputStream in = getContentResolver().openInputStream(uri);
                 FileOutputStream fos = new FileOutputStream(tmp)) {
                if (in == null) throw new java.io.IOException("无法打开所选文件");
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
            } catch (Throwable t) {
                tmp.delete();
                ui.post(() -> toast("导入失败：" + t));
                return;
            }
            String error = validateImport(tmp, save, picked);
            if (error != null) {
                tmp.delete();
                ui.post(() -> toast(error));
                return;
            }
            String name = picked;
            if (save) {
                if (name.toLowerCase(Locale.ROOT).endsWith(".vlog")) {
                    tmp.delete();
                    ui.post(() -> toast("请进入游戏后用「文件 → 打开 .vlog 回放」"));
                    return;
                }
                if (!name.toLowerCase(Locale.ROOT).endsWith(".vsav")) name += ".vsav";
            } else {
                if (!name.toLowerCase(Locale.ROOT).endsWith(".vmod")) name += ".vmod";
            }
            File dest = uniqueFile(dir, name);
            if (!tmp.renameTo(dest)) {
                try {
                    java.nio.file.Files.copy(tmp.toPath(), dest.toPath());
                    tmp.delete();
                } catch (Throwable t) {
                    tmp.delete();
                    ui.post(() -> toast("导入失败：" + t));
                    return;
                }
            }
            final String finalName = dest.getName();
            ui.post(() -> {
                toast((save ? "已加入存档库：" : "已加入模块库：") + finalName);
                refreshLibrary();
            });
        }).start();
    }

    /** Returns null when valid, otherwise a user-facing error message. */
    private String validateImport(File tmp, boolean save, String pickedName) {
        if (save && pickedName != null && pickedName.toLowerCase(Locale.ROOT).endsWith(".vlog")) {
            return "请在游戏内文件菜单导入 .vlog 回放";
        }
        try (ZipFile z = new ZipFile(tmp)) {
            if (save) {
                if (findEntry(z, "savedGame") == null) {
                    return "不是有效的 VASSAL 存档（缺少 savedGame）";
                }
            } else {
                if (findEntry(z, "buildFile.xml") == null && findEntry(z, "buildfile") == null) {
                    return "不是有效的 VASSAL 模块（缺少 buildFile.xml）";
                }
            }
        } catch (Throwable t) {
            return "不是有效的压缩文件：" + t;
        }
        return null;
    }

    private static File uniqueFile(File dir, String name) {
        File f = new File(dir, name);
        if (!f.exists()) return f;
        String base = name;
        String ext = "";
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            base = name.substring(0, dot);
            ext = name.substring(dot);
        }
        for (int i = 2; i < 1000; i++) {
            f = new File(dir, base + " (" + i + ")" + ext);
            if (!f.exists()) return f;
        }
        return new File(dir, base + "_" + System.currentTimeMillis() + ext);
    }

    // ------------------------------------------------------------------
    // Activity results & formatting helpers
    // ------------------------------------------------------------------

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;
        if (requestCode == REQ_IMPORT_MODULE || requestCode == REQ_IMPORT_SAVE) {
            Uri uri = data.getData();
            if (uri != null) {
                importUri(uri, requestCode == REQ_IMPORT_SAVE);
            }
            return;
        }
        if (requestCode == REQ_IMPORT_EXT) {
            Uri uri = data.getData();
            if (uri != null) importExtensionUri(uri);
            return;
        }
        if (requestCode == REQ_EXPORT) {
            final Uri uri = data.getData();
            final File src = exportSource;
            exportSource = null;
            if (uri == null || src == null || !src.isFile()) {
                toast("导出失败：源文件不存在");
                return;
            }
            new Thread(() -> {
                try (InputStream in = new java.io.FileInputStream(src);
                     java.io.OutputStream out = getContentResolver().openOutputStream(uri)) {
                    if (out == null) throw new java.io.IOException("无法写入目标文件");
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    final String name = src.getName();
                    ui.post(() -> toast("已导出：" + name));
                } catch (Throwable t) {
                    ui.post(() -> toast("导出失败：" + t));
                }
            }).start();
        }
    }

    private static String safeName(String name) {
        if (name == null || name.trim().isEmpty()) return "vassal";
        return name.trim().replaceAll("[\\\\/:*?\"<>|\\s]+", "_");
    }

    private static String stripExtension(String name) {
        if (name == null) return "";
        int i = name.lastIndexOf('.');
        return i > 0 ? name.substring(0, i) : name;
    }

    private static String formatSize(long bytes) {
        if (bytes >= 1024L * 1024L) {
            return String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0));
        }
        return Math.max(1L, bytes / 1024L) + " KB";
    }

    private static String formatDate(long time) {
        if (time <= 0) return "";
        return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(new Date(time));
    }
}
