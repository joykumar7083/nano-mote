package com.yuta.nanomote.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Obsidian & Champagne Gold styled dialog.
 */
public final class PremiumDialog {
    private PremiumDialog() {}

    public static AlertDialog show(Context ctx, String title, String message,
                                   String positiveText, Runnable onPositive,
                                   String negativeText, Runnable onNegative) {
        final float d = ctx.getResources().getDisplayMetrics().density;

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(px(d, 24), px(d, 24), px(d, 24), px(d, 20));
        GradientDrawable card = new GradientDrawable();
        card.setColor(0xFF08090C);
        card.setCornerRadius(px(d, 22));
        card.setStroke(px(d, 1), 0x26FFFFFF);
        root.setBackground(card);

        TextView titleView = new TextView(ctx);
        titleView.setText(title);
        titleView.setTextColor(0xFFF5F3EF);
        titleView.setTextSize(19);
        titleView.setTypeface(null, Typeface.BOLD);
        root.addView(titleView);

        TextView messageView = new TextView(ctx);
        messageView.setText(message);
        messageView.setTextColor(0xFFA6A39B);
        messageView.setTextSize(14);
        LinearLayout.LayoutParams msgLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        msgLp.topMargin = px(d, 10);
        root.addView(messageView, msgLp);

        LinearLayout actions = new LinearLayout(ctx);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams actionsLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        actionsLp.topMargin = px(d, 22);
        root.addView(actions, actionsLp);

        final AlertDialog[] holder = new AlertDialog[1];

        if (negativeText != null) {
            TextView neg = new TextView(ctx);
            neg.setText(negativeText);
            neg.setTextColor(0xFFA6A39B);
            neg.setTextSize(14);
            neg.setTypeface(null, Typeface.BOLD);
            neg.setPadding(px(d, 16), px(d, 12), px(d, 16), px(d, 12));
            neg.setOnClickListener(v -> {
                holder[0].dismiss();
                if (onNegative != null) onNegative.run();
            });
            actions.addView(neg);
        }

        TextView pos = new TextView(ctx);
        pos.setText(positiveText);
        pos.setTextColor(0xFF000000);
        pos.setTextSize(14);
        pos.setTypeface(null, Typeface.BOLD);
        pos.setPadding(px(d, 20), px(d, 12), px(d, 20), px(d, 12));
        GradientDrawable grad = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFFE2C488, 0xFFD6B26E, 0xFFB89149});
        grad.setCornerRadius(px(d, 12));
        pos.setBackground(grad);
        pos.setOnClickListener(v -> {
            holder[0].dismiss();
            if (onPositive != null) onPositive.run();
        });
        LinearLayout.LayoutParams posLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        posLp.setMarginStart(px(d, 8));
        actions.addView(pos, posLp);

        AlertDialog dialog = new AlertDialog.Builder(ctx)
                .setView(root)
                .setCancelable(true)
                .create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
        holder[0] = dialog;
        dialog.show();
        return dialog;
    }

    private static int px(float density, int dp) {
        return Math.round(dp * density);
    }
}
