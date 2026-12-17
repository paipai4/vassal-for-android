package org.vassalengine.android;

import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * VASSAL desktop-style dialog. Replaces the default Material white/teal
 * AlertDialog look with the classic grey window chrome used elsewhere in the
 * app: squared bevel border, gradient title bar, compact list rows with blue
 * selection highlight, and raised bevel buttons.
 */
public class VassalDialog extends Dialog {
    public static final int BUTTON_POSITIVE = DialogInterface.BUTTON_POSITIVE;
    public static final int BUTTON_NEGATIVE = DialogInterface.BUTTON_NEGATIVE;
    public static final int BUTTON_NEUTRAL = DialogInterface.BUTTON_NEUTRAL;

    private VassalDialog(Context context) {
        super(context);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
    }

    private static GradientDrawable rect(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        return g;
    }

    private static GradientDrawable grad(int top, int bottom) {
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bottom});
    }

    /** Raised classic window frame (dark outer line + light bevel + grey gradient). */
    private static Drawable windowBackground(Context c) {
        int r = VassalUi.dp(c, 3);
        GradientDrawable outer = new GradientDrawable();
        outer.setColor(0xFF4F5B66);
        outer.setCornerRadius(r);
        GradientDrawable bevel = new GradientDrawable();
        bevel.setCornerRadius(r);
        bevel.setColor(0xFFFDFDFD);
        bevel.setStroke(1, 0xFF7A8794);
        GradientDrawable body = grad(0xFFF4F3EF, 0xFFE4E2DC);
        body.setStroke(1, 0xFFB4B1A9);
        body.setCornerRadius(r);
        LayerDrawable layer = new LayerDrawable(new Drawable[]{outer, bevel, body});
        int p = VassalUi.dp(c, 2);
        int p2 = VassalUi.dp(c, 1);
        layer.setLayerInset(1, p, p, p, p);
        layer.setLayerInset(2, p + p2, p + p2, p + p2, p + p2);
        return layer;
    }

    private static Drawable listBoxBackground(Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFFFCFCFA);
        g.setStroke(1, 0xFF8E8E8E);
        g.setCornerRadius(0f);
        return g;
    }

    private static Drawable rowBackground(Context c) {
        int r = VassalUi.dp(c, 2);
        StateListDrawable s = new StateListDrawable();
        GradientDrawable sel = grad(0xFFC9DCF1, 0xFFA9C3E0);
        sel.setStroke(1, 0xFF5C7DA6);
        sel.setCornerRadius(r);
        s.addState(new int[]{android.R.attr.state_pressed}, sel);
        s.addState(new int[]{android.R.attr.state_selected}, sel);
        s.addState(new int[]{android.R.attr.state_focused}, sel);
        s.addState(new int[]{}, rect(0x00000000));
        return s;
    }

    private static Drawable titleBackground() {
        return grad(0xFFF8FAFC, 0xFFDCE5EE);
    }

    private static Drawable footerBackground() {
        return grad(0xFFECECEA, 0xFFD6D5D0);
    }

    private void applyWindowSize() {
        Window w = getWindow();
        if (w == null) return;
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        WindowManager.LayoutParams lp = w.getAttributes();
        int sw = getContext().getResources().getDisplayMetrics().widthPixels;
        int panelW = Math.min(sw - VassalUi.dp(getContext(), 28), VassalUi.dp(getContext(), 356));
        lp.width = panelW + VassalUi.dp(getContext(), 16);
        lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        lp.dimAmount = 0.38f;
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        w.setAttributes(lp);
    }

    private void build(final Builder b) {
        final Context c = getContext();
        applyWindowSize();
        android.widget.FrameLayout outer = new android.widget.FrameLayout(c);
        int outerPad = VassalUi.dp(c, 8);
        outer.setPadding(outerPad, outerPad, outerPad, outerPad);
        outer.setClipToPadding(false);
        LinearLayout panel = new LinearLayout(c);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(windowBackground(c));

        // Title bar ------------------------------------------------------
        String title = b.title == null ? "" : b.title.toString();
        if (!title.isEmpty()) {
            LinearLayout bar = new LinearLayout(c);
            bar.setOrientation(LinearLayout.HORIZONTAL);
            bar.setGravity(Gravity.CENTER_VERTICAL);
            bar.setBackground(titleBackground());
            bar.setPadding(VassalUi.dp(c, 8), VassalUi.dp(c, 4), VassalUi.dp(c, 4), VassalUi.dp(c, 4));
            bar.setMinimumHeight(VassalUi.dp(c, 32));
            ImageView icon = new ImageView(c);
            icon.setImageResource(R.drawable.ic_vassal16);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(VassalUi.dp(c, 16), VassalUi.dp(c, 16));
            ilp.rightMargin = VassalUi.dp(c, 6);
            bar.addView(icon, ilp);
            TextView tv = new TextView(c);
            tv.setText(title);
            tv.setTextColor(VassalUi.TEXT_DARK);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setSingleLine(true);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            bar.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView close = new TextView(c);
            close.setText("×");
            close.setTextColor(VassalUi.TEXT_DARK);
            close.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
            close.setGravity(Gravity.CENTER);
            close.setBackground(VassalUi.menuButtonBg());
            close.setClickable(true);
            close.setOnClickListener(v -> dismiss());
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(VassalUi.dp(c, 28), VassalUi.dp(c, 28));
            bar.addView(close, clp);
            panel.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            View line = new View(c);
            line.setBackgroundColor(0xFF8C9AA8);
            panel.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, VassalUi.dp(c, 1)));
        }

        // Body -----------------------------------------------------------
        LinearLayout body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(VassalUi.dp(c, 12), VassalUi.dp(c, 10), VassalUi.dp(c, 12), VassalUi.dp(c, 10));
        final VassalDialog dialog = this;
        boolean hasBody = false;

        if (b.message != null && b.message.length() > 0) {
            TextView msg = new TextView(c);
            msg.setText(b.message);
            msg.setTextColor(VassalUi.TEXT_DARK);
            msg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            msg.setLineSpacing(VassalUi.dp(c, 2), 1f);
            body.addView(msg, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            hasBody = true;
        }

        if (b.view != null) {
            View view = b.view;
            if (body.getChildCount() > 0) {
                LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                vlp.topMargin = VassalUi.dp(c, 8);
                if (view instanceof android.webkit.WebView) {
                    int sw = c.getResources().getDisplayMetrics().widthPixels;
                    int sh = c.getResources().getDisplayMetrics().heightPixels;
                    vlp.height = (int) (sh * 0.62f);
                    body.addView(view, vlp);
                } else if (view instanceof ScrollView || view instanceof android.widget.ListView) {
                    body.addView(view, vlp);
                } else {
                    MaxHeightScrollView sv = new MaxHeightScrollView(c);
                    sv.setFillViewport(false);
                    sv.setMaxHeight((int) (c.getResources().getDisplayMetrics().heightPixels * 0.62f));
                    sv.addView(view, new ScrollView.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                    body.addView(sv, vlp);
                }
            } else {
                LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                if (view instanceof android.webkit.WebView) {
                    vlp.height = (int) (c.getResources().getDisplayMetrics().heightPixels * 0.62f);
                    body.addView(view, vlp);
                } else if (view instanceof ScrollView || view instanceof android.widget.ListView) {
                    body.addView(view, vlp);
                } else {
                    MaxHeightScrollView sv = new MaxHeightScrollView(c);
                    sv.setFillViewport(false);
                    sv.setMaxHeight((int) (c.getResources().getDisplayMetrics().heightPixels * 0.68f));
                    sv.addView(view, new ScrollView.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                    body.addView(sv, vlp);
                }
            }
            hasBody = true;
        }

        // List rows (items / single choice / multi choice) ----------------
        CharSequence[] listItems = b.items != null ? b.items
            : (b.singleItems != null ? b.singleItems : b.multiItems);
        if (listItems != null && listItems.length > 0) {
            final boolean single = b.singleItems != null;
            final boolean multi = b.multiItems != null;
            final boolean[] checked = multi ? b.multiChecked : null;
            final int[] singleSel = {b.singleChecked};
            LinearLayout listBox = new LinearLayout(c);
            listBox.setOrientation(LinearLayout.VERTICAL);
            listBox.setBackground(listBoxBackground(c));
            final int count = listItems.length;
            final TextView[] indicators = new TextView[count];
            final View[] rows = new View[count];
            for (int i = 0; i < count; i++) {
                final int idx = i;
                LinearLayout row = new LinearLayout(c);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setMinimumHeight(VassalUi.dp(c, 36));
                row.setPadding(VassalUi.dp(c, 8), VassalUi.dp(c, 6), VassalUi.dp(c, 8), VassalUi.dp(c, 6));
                row.setBackground(rowBackground(c));
                row.setClickable(true);
                row.setFocusable(true);
                rows[i] = row;
                if (single || multi) {
                    TextView ind = new TextView(c);
                    ind.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
                    ind.setTextColor(VassalUi.ACCENT);
                    ind.setGravity(Gravity.CENTER);
                    LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                        VassalUi.dp(c, 22), ViewGroup.LayoutParams.WRAP_CONTENT);
                    row.addView(ind, ilp);
                    indicators[i] = ind;
                }
                if (b.itemIcons != null && i < b.itemIcons.length && b.itemIcons[i] != null) {
                    ImageView iv = new ImageView(c);
                    iv.setImageDrawable(b.itemIcons[i]);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        VassalUi.dp(c, 16), VassalUi.dp(c, 16));
                    lp.rightMargin = VassalUi.dp(c, 8);
                    row.addView(iv, lp);
                }
                TextView label = new TextView(c);
                CharSequence txt = listItems[i] == null ? "" : listItems[i];
                label.setText(txt);
                label.setTextColor(VassalUi.TEXT_DARK);
                label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
                label.setMaxLines(2);
                label.setEllipsize(TextUtils.TruncateAt.END);
                row.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                row.setOnClickListener(v -> {
                    if (single) {
                        singleSel[0] = idx;
                        refreshChoiceRows(rows, indicators, null, singleSel[0], null);
                        if (b.singleListener != null) b.singleListener.onClick(dialog, idx);
                    } else if (multi) {
                        if (checked != null && idx < checked.length) checked[idx] = !checked[idx];
                        refreshChoiceRows(rows, indicators, checked, -1, null);
                        if (b.multiListener != null) {
                            b.multiListener.onClick(dialog, idx, checked != null && idx < checked.length && checked[idx]);
                        }
                    } else {
                        dialog.dismiss();
                        if (b.itemsListener != null) b.itemsListener.onClick(dialog, idx);
                    }
                });
                listBox.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                if (i < count - 1) {
                    View sep = new View(c);
                    sep.setBackgroundColor(0xFFD5D3CD);
                    listBox.addView(sep, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, VassalUi.dp(c, 1)));
                }
            }
            refreshChoiceRows(rows, indicators, checked, singleSel[0], null);
            // Wrap lists in a height-capped scroll view.
            MaxHeightScrollView sv = new MaxHeightScrollView(c);
            sv.setFillViewport(false);
            sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
            sv.setMaxHeight((int) (c.getResources().getDisplayMetrics().heightPixels * 0.62f));
            sv.addView(listBox, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (hasBody) listLp.topMargin = VassalUi.dp(c, 8);
            body.addView(sv, listLp);
            hasBody = true;
        }
        if (hasBody) {
            panel.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        // Footer buttons --------------------------------------------------
        boolean hasButtons = b.positiveText != null || b.negativeText != null || b.neutralText != null;
        if (hasButtons) {
            View topLine = new View(c);
            topLine.setBackgroundColor(0xFF9A9A9A);
            panel.addView(topLine, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, VassalUi.dp(c, 1)));
            LinearLayout footer = new LinearLayout(c);
            footer.setOrientation(LinearLayout.HORIZONTAL);
            footer.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            footer.setBackground(footerBackground());
            footer.setPadding(VassalUi.dp(c, 8), VassalUi.dp(c, 6), VassalUi.dp(c, 8), VassalUi.dp(c, 6));
            if (b.neutralText != null) {
                footer.addView(makeButton(c, b.neutralText, false, b.neutralListener, BUTTON_NEUTRAL));
            }
            if (b.negativeText != null) {
                footer.addView(makeButton(c, b.negativeText, false, b.negativeListener, BUTTON_NEGATIVE));
            }
            if (b.positiveText != null) {
                footer.addView(makeButton(c, b.positiveText, true, b.positiveListener, BUTTON_POSITIVE));
            }
            panel.addView(footer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        outer.addView(panel, new android.widget.FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(outer);
        setCancelable(b.cancelable);
        setCanceledOnTouchOutside(b.cancelOnTouchOutside);
        if (b.dismissListener != null) {
            setOnDismissListener(b.dismissListener);
        }
    }

    private void refreshChoiceRows(View[] rows, TextView[] indicators, boolean[] multiChecked,
                                   int singleChecked, Object unused) {
        if (rows == null || indicators == null) return;
        for (int i = 0; i < rows.length && i < indicators.length; i++) {
            TextView ind = indicators[i];
            if (ind == null) continue;
            if (multiChecked != null) {
                boolean on = i < multiChecked.length && multiChecked[i];
                ind.setText(on ? "☑" : "☐");
                ind.setTextColor(on ? VassalUi.ACCENT : 0xFF777777);
                if (rows[i] != null) rows[i].setSelected(on);
            } else {
                boolean on = i == singleChecked;
                ind.setText(on ? "●" : "○");
                ind.setTextColor(on ? VassalUi.ACCENT : 0xFF777777);
                if (rows[i] != null) rows[i].setSelected(on);
            }
        }
    }

    private Button makeButton(final Context c, CharSequence text, boolean primary,
                              final DialogInterface.OnClickListener listener, final int which) {
        Button b = new Button(c);
        b.setText(text);
        b.setAllCaps(false);
        VassalUi.styleButton(b, 12, c);
        b.setBackground(VassalUi.buttonBg());
        b.setTextColor(VassalUi.TEXT_DARK);
        if (primary) b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setMinWidth(VassalUi.dp(c, 66));
        b.setMinimumWidth(VassalUi.dp(c, 66));
        b.setPadding(VassalUi.dp(c, 12), VassalUi.dp(c, 4), VassalUi.dp(c, 12), VassalUi.dp(c, 4));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, VassalUi.dp(c, 30));
        lp.leftMargin = VassalUi.dp(c, 5);
        b.setLayoutParams(lp);
        b.setOnClickListener(v -> {
            dismiss();
            if (listener != null) listener.onClick(VassalDialog.this, which);
        });
        return b;
    }

    /** Drop-in builder mirroring the AlertDialog.Builder calls used in the app. */
    public static class Builder {
        private final Context context;
        private CharSequence title;
        private CharSequence message;
        private View view;
        private CharSequence[] items;
        private Drawable[] itemIcons;
        private DialogInterface.OnClickListener itemsListener;
        private CharSequence[] singleItems;
        private int singleChecked;
        private DialogInterface.OnClickListener singleListener;
        private CharSequence[] multiItems;
        private boolean[] multiChecked;
        private DialogInterface.OnMultiChoiceClickListener multiListener;
        private CharSequence positiveText, negativeText, neutralText;
        private DialogInterface.OnClickListener positiveListener, negativeListener, neutralListener;
        private DialogInterface.OnDismissListener dismissListener;
        private boolean cancelable = true;
        private boolean cancelOnTouchOutside = true;

        public Builder(Context c) {
            this.context = c;
        }

        public Builder setTitle(CharSequence t) {
            this.title = t;
            return this;
        }

        public Builder setTitle(int resId) {
            this.title = context.getString(resId);
            return this;
        }

        public Builder setMessage(CharSequence m) {
            this.message = m;
            return this;
        }

        public Builder setMessage(int resId) {
            this.message = context.getString(resId);
            return this;
        }

        public Builder setView(View v) {
            this.view = v;
            return this;
        }

        public Builder setItems(CharSequence[] labels, DialogInterface.OnClickListener l) {
            this.items = labels;
            this.itemsListener = l;
            return this;
        }

        public Builder setItems(int resId, DialogInterface.OnClickListener l) {
            this.items = context.getResources().getTextArray(resId);
            this.itemsListener = l;
            return this;
        }

        public Builder setItemIcons(Drawable[] icons) {
            this.itemIcons = icons;
            return this;
        }

        public Builder setSingleChoiceItems(CharSequence[] labels, int checked, DialogInterface.OnClickListener l) {
            this.singleItems = labels;
            this.singleChecked = checked;
            this.singleListener = l;
            return this;
        }

        public Builder setMultiChoiceItems(CharSequence[] labels, boolean[] checked,
                                           DialogInterface.OnMultiChoiceClickListener l) {
            this.multiItems = labels;
            this.multiChecked = checked;
            this.multiListener = l;
            return this;
        }

        public Builder setPositiveButton(CharSequence text, DialogInterface.OnClickListener l) {
            this.positiveText = text;
            this.positiveListener = l;
            return this;
        }

        public Builder setPositiveButton(int resId, DialogInterface.OnClickListener l) {
            return setPositiveButton(context.getString(resId), l);
        }

        public Builder setNegativeButton(CharSequence text, DialogInterface.OnClickListener l) {
            this.negativeText = text;
            this.negativeListener = l;
            return this;
        }

        public Builder setNegativeButton(int resId, DialogInterface.OnClickListener l) {
            return setNegativeButton(context.getString(resId), l);
        }

        public Builder setNeutralButton(CharSequence text, DialogInterface.OnClickListener l) {
            this.neutralText = text;
            this.neutralListener = l;
            return this;
        }

        public Builder setNeutralButton(int resId, DialogInterface.OnClickListener l) {
            return setNeutralButton(context.getString(resId), l);
        }

        public Builder setOnDismissListener(DialogInterface.OnDismissListener l) {
            this.dismissListener = l;
            return this;
        }

        public Builder setCancelable(boolean v) {
            this.cancelable = v;
            return this;
        }

        public Builder setCanceledOnTouchOutside(boolean v) {
            this.cancelOnTouchOutside = v;
            return this;
        }

        public VassalDialog create() {
            VassalDialog d = new VassalDialog(context);
            d.build(this);
            return d;
        }

        public VassalDialog show() {
            VassalDialog d = create();
            d.show();
            return d;
        }
    }
}
