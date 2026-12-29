package com.nanomote.app.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import com.yuta.nanomote.R;

public final class NmPopup {

    public interface OnConfirmListener {
        void onConfirm();
    }

    private NmPopup() {}

    public static void showConfirm(
            Context context,
            String title,
            String subtitle,
            String message,
            String confirmText,
            String cancelText,
            int iconRes,
            OnConfirmListener listener
    ) {
        Dialog dialog = new Dialog(context, R.style.NmDialogTheme);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        View view = LayoutInflater.from(context).inflate(R.layout.nm_custom_popup, null);
        TextView tvTitle = view.findViewById(R.id.nm_popup_title);
        TextView tvSubtitle = view.findViewById(R.id.nm_popup_subtitle);
        TextView tvMessage = view.findViewById(R.id.nm_popup_message);
        ImageView ivIcon = view.findViewById(R.id.nm_popup_icon);
        Button btnConfirm = view.findViewById(R.id.nm_popup_btn_confirm);
        Button btnCancel = view.findViewById(R.id.nm_popup_btn_cancel);

        tvTitle.setText(title);
        tvSubtitle.setText(subtitle != null ? subtitle : "NANO MOTE");
        tvMessage.setText(message);
        btnConfirm.setText(confirmText != null ? confirmText : "Confirm");
        btnCancel.setText(cancelText != null ? cancelText : "Cancel");
        if (iconRes != 0) {
            ivIcon.setImageResource(iconRes);
        }

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnConfirm.setOnClickListener(v -> {
            dialog.dismiss();
            if (listener != null) listener.onConfirm();
        });

        dialog.setContentView(view);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }
}
