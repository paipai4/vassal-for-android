package org.vassalengine.android;

import android.app.Activity;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsetsController;
import android.widget.Button;

/** VASSAL-classic (light gray metal) UI styling helpers. */
public final class VassalUi {
    public static final int TEXT_DARK = 0xFF1F2328;
    public static final int TEXT_MUTED = 0xFF555B62;
    public static final int ACCENT = 0xFF2F5D8A;
    public static final int CHROME = 0xFFE8E8E8;
    public static final int BOARD_BACKDROP = 0xFFE9E9E9;

    private VassalUi() {
    }

    public static int dp(Context c, int v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    private static GradientDrawable rounded(int top, int bottom, int stroke) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bottom});
        g.setStroke(dp0(), stroke);
        g.setCornerRadius(dp0() * 2f);
        return g;
    }

    private static int dp0() {
        return 1;
    }

    /** Toolbar / panel header: light vertical gradient with a 1px bevel border. */
    public static Drawable toolbarBg() {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xFFFCFCFC, 0xFFE9E9E9, 0xFFD8D8D8, 0xFFCFCFCF});
        g.setStroke(1, 0xFF8E8E8E);
        g.setCornerRadius(0f);
        return g;
    }

    /** Panel body background. */
    public static Drawable panelBg() {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xFFF3F3F3, 0xFFE7E7E7});
        g.setStroke(1, 0xFF9A9A9A);
        g.setCornerRadius(0f);
        return g;
    }

    /** Raised bevel button (normal / pressed / selected / disabled). */
    public static Drawable buttonBg() {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{-android.R.attr.state_enabled}, rounded(0xFFF1F1F1, 0xFFE4E4E4, 0xFFB4B4B4));
        s.addState(new int[]{android.R.attr.state_pressed}, rounded(0xFFBEBEBE, 0xFFAEAEAE, 0xFF626262));
        s.addState(new int[]{android.R.attr.state_selected}, rounded(0xFFC6D6E6, 0xFFA6BDD4, 0xFF4F6C88));
        s.addState(new int[]{android.R.attr.state_focused}, rounded(0xFFFDFDFD, 0xFFE6E6E6, 0xFF7C7C7C));
        s.addState(new int[]{}, rounded(0xFFFFFFFF, 0xFFDADADA, 0xFF7C7C7C));
        return s;
    }

    /** White tile used for items inside palettes. */
    public static Drawable itemBg() {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed}, rounded(0xFFD6E3F0, 0xFFC1D3E5, 0xFF6E8AA5));
        s.addState(new int[]{}, rounded(0xFFFFFFFF, 0xFFF3F3F3, 0xFFBDBDBD));
        return s;
    }

    public static void styleButton(Button b, int textSizeSp, Context c) {
        b.setAllCaps(false);
        b.setTextColor(TEXT_DARK);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp);
        b.setBackground(buttonBg());
        b.setPadding(dp(c, 10), dp(c, 5), dp(c, 10), dp(c, 5));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setElevation(0f);
        b.setStateListAnimator(null);
        b.setGravity(Gravity.CENTER);
        b.setIncludeFontPadding(false);
    }

    /** Replace default Material teal controls with classic desktop blue checks. */
    public static void styleCheckBox(android.widget.CheckBox cb) {
        if (cb == null) return;
        cb.setTextColor(TEXT_DARK);
        cb.setButtonTintList(new android.content.res.ColorStateList(
            new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
            new int[]{ACCENT, 0xFF737373}));
    }

    public static void styleRadioButton(android.widget.RadioButton rb) {
        if (rb == null) return;
        rb.setTextColor(TEXT_DARK);
        rb.setButtonTintList(new android.content.res.ColorStateList(
            new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
            new int[]{ACCENT, 0xFF737373}));
    }

    /** Light chrome + dark status/navigation icons, matching the classic desktop window. */
    public static void applyLightSystemBars(Activity a) {
        Window w = a.getWindow();
        w.setStatusBarColor(CHROME);
        w.setNavigationBarColor(CHROME);
        View d = w.getDecorView();
        if (d == null) {
            return;
        }
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = d.getWindowInsetsController();
            if (c != null) {
                int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                c.setSystemBarsAppearance(mask, mask);
            }
        } else {
            int flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            d.setSystemUiVisibility(flags);
        }
    }

    private static GradientDrawable flat(int color, int strokeW, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        if (strokeW > 0) {
            g.setStroke(strokeW, stroke);
        }
        return g;
    }

    public static Drawable menuBarBg() {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xFFF7F7F7, 0xFFECECEC});
        g.setStroke(1, 0xFFC4C4C4);
        return g;
    }

    public static Drawable menuButtonBg() {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed}, rounded(0xFFD7E6F5, 0xFFB9D1E8, 0xFF6E8FB0));
        s.addState(new int[]{}, flat(0x00000000, 0, 0));
        return s;
    }

    public static Drawable toolbarButtonBg() {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_selected}, rounded(0xFFD7E6F5, 0xFFB9D1E8, 0xFF6E8FB0));
        s.addState(new int[]{android.R.attr.state_pressed}, rounded(0xFFD7E6F5, 0xFFB9D1E8, 0xFF6E8FB0));
        s.addState(new int[]{}, flat(0x00000000, 0, 0));
        return s;
    }

    public static Drawable tabStripBg() {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xFFEAEAEA, 0xFFD8D8D8});
        g.setStroke(1, 0xFFA6A6A6);
        return g;
    }

    public static Drawable tabSelectedBg() {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xFFFFFFFF, 0xFFF1F1F1});
        g.setStroke(1, 0xFF8E8E8E);
        g.setCornerRadii(new float[]{3, 3, 3, 3, 0, 0, 0, 0});
        return g;
    }

    public static Drawable textAreaBg() {
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFFFFFFFF);
        g.setStroke(1, 0xFF8C9DB0);
        return g;
    }

    public static Drawable textFieldBg() {
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFFFFFFFF);
        g.setStroke(1, 0xFF7F9DB9);
        return g;
    }
}
