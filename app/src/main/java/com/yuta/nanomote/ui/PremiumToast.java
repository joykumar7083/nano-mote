package com.yuta.nanomote.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Obsidian & Champagne Gold styled toast.
 */
public final class PremiumToast {
    public static final int SUCCESS = 0;
    public static final int ERROR = 1;
    public static final int INFO = 2;

    private PremiumToast() {}

    public static void show(Context ctx, String message, int type) {
        Context app = ctx.getApplicationContext();
        float d = app.getResources().getDisplayMetrics().density;
        int accent;
        int border;
        switch (type) {
            case SUCCESS:
                accent = 0xFF34B67A;
                border = 0x4734B67A;
                break;
            case ERROR:
                accent = 0xFFE06262;
                border = 0x47E06262;
                break;
            default:
                accent = 0xFFD6B26E;
                border = 0x47D4AF6A;
                break;
        }

        LinearLayout row = new LinearLayout(app);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(px(d, 16), px(d, 12), px(d, 18), px(d, 12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF111318);
        bg.setCornerRadius(px(d, 14));
        bg.setStroke(px(d, 1), border);
        row.setBackground(bg);
        row.setElevation(px(d, 10));

        View dot = new View(app);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(accent);
        dot.setBackground(dotBg);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(px(d, 8), px(d, 8));
        dotLp.setMarginEnd(px(d, 10));
        row.addView(dot, dotLp);

        TextView text = new TextView(app);
        text.setText(message);
        text.setTextColor(0xFFF5F3EF);
        text.setTextSize(13);
        text.setMaxWidth(px(d, 280));
        row.addView(text);

        Toast toast = new Toast(app);
        toast.setView(row);
        toast.setDuration(Toast.LENGTH_SHORT);
        toast.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0, px(d, 88));
        toast.show();
    }

    private static int px(float density, int dp) {
        return Math.round(dp * density);
    }
}
