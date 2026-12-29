package com.yuta.nanomote.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Obsidian & Champagne Gold design system for NANO MOTE.
 */
public final class PremiumTheme {
    private PremiumTheme() {}

    public static final int GOLD = 0xFFD6B26E;
    public static final int GOLD_LIGHT = 0xFFE2C488;
    public static final int GOLD_DEEP = 0xFFB89149;
    public static final int GOLD_SOFT = 0x1FD4AF6A;
    public static final int GOLD_INK = 0xFF000000;

    public static final int BG = 0xFF000000;
    public static final int SURFACE = 0xFF08090C;
    public static final int ELEVATED = 0xFF111318;
    public static final int FIELD = 0xFF15171F;
    public static final int LINE = 0x14FFFFFF;

    public static final int INK = 0xFFF5F3EF;
    public static final int SECONDARY = 0xFFA6A39B;
    public static final int MUTED = 0xFF76746E;

    public static final int SUCCESS = 0xFF34B67A;
    public static final int DANGER = 0xFFE06262;
    public static final int WARNING = 0xFFE0A44A;

    public static final int BLUE = GOLD;
    public static final int DEEP = GOLD_DEEP;
    public static final int NAVY = BG;
    public static final int SOFT_BLUE = GOLD_SOFT;

    public static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    public static GradientDrawable rounded(Context c, int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    public static GradientDrawable cardDrawable(Context c, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(SURFACE);
        d.setCornerRadius(dp(c, radiusDp));
        d.setStroke(dp(c, 1), LINE);
        return d;
    }

    public static GradientDrawable gradient(Context c, int from, int to, float radiusDp) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{from, to});
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    public static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static View spacer(Context c, float heightDp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, heightDp)));
        return v;
    }

    public static TextView text(Context c, String value, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(value);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        t.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        return t;
    }

    public static LinearLayout panel(Context c) {
        LinearLayout l = column(c);
        l.setPadding(dp(c, 18), dp(c, 18), dp(c, 18), dp(c, 18));
        l.setBackground(cardDrawable(c, 20));
        return l;
    }

    public static TextView pill(Context c, String s, int fg, int bg) {
        TextView t = text(c, s, 10, fg, true);
        t.setPadding(dp(c, 10), dp(c, 6), dp(c, 10), dp(c, 6));
        t.setBackground(rounded(c, bg, 10));
        return t;
    }

    public static Button button(Context c, String s, boolean primary) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        b.setTextColor(primary ? GOLD_INK : INK);
        if (primary) {
            b.setBackground(gradient(c, GOLD_LIGHT, GOLD_DEEP, 14));
        } else {
            GradientDrawable secondary = new GradientDrawable();
            secondary.setColor(ELEVATED);
            secondary.setCornerRadius(dp(c, 14));
            secondary.setStroke(dp(c, 1), LINE);
            b.setBackground(secondary);
        }
        b.setMinHeight(dp(c, 50));
        b.setPadding(dp(c, 16), 0, dp(c, 16), 0);
        b.setStateListAnimator(null);
        return b;
    }

    public static EditText field(Context c, String hint, int inputType) {
        EditText e = new EditText(c);
        e.setSingleLine(true);
        e.setHint(hint);
        e.setTextSize(14);
        e.setTextColor(INK);
        e.setHintTextColor(MUTED);
        e.setInputType(inputType);
        e.setPadding(dp(c, 15), 0, dp(c, 15), 0);
        e.setBackground(rounded(c, FIELD, 12));
        e.setMinimumHeight(dp(c, 52));
        return e;
    }

    public static void addField(Context c, LinearLayout parent, EditText e) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(c, 52));
        p.bottomMargin = dp(c, 10);
        parent.addView(e, p);
    }

    public static LinearLayout brand(Context c) {
        LinearLayout row = row(c);
        TextView mark = text(c, "N", 22, GOLD_INK, true);
        mark.setGravity(Gravity.CENTER);
        mark.setBackground(gradient(c, GOLD_LIGHT, GOLD_DEEP, 14));
        row.addView(mark, new LinearLayout.LayoutParams(dp(c, 44), dp(c, 44)));
        LinearLayout names = column(c);
        names.addView(text(c, "NANO MOTE", 18, INK, true));
        names.addView(spacer(c, 3));
        names.addView(text(c, "Emote Control Center", 11, MUTED, false));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.leftMargin = dp(c, 12);
        row.addView(names, p);
        return row;
    }

    public static EditText emailField(Context c, String hint) {
        return field(c, hint, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
    }

    public static EditText passwordField(Context c, String hint) {
        return field(c, hint, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
    }

    public static void toast(Context c, String message, int type) {
        PremiumToast.show(c, message, type);
    }
}
