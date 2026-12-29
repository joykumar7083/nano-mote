package com.nanomote.app.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import com.yuta.nanomote.R;

public final class NmToast {

    public enum Type { SUCCESS, ERROR, WARNING, INFO }

    private NmToast() {}

    public static void show(Context context, Type type, String title, String message) {
        if (context == null) return;

        View view = LayoutInflater.from(context).inflate(R.layout.nm_custom_toast, null);
        View root = view.findViewById(R.id.nm_toast_root);
        ImageView icon = view.findViewById(R.id.nm_toast_icon);
        TextView tvTitle = view.findViewById(R.id.nm_toast_title);
        TextView tvMessage = view.findViewById(R.id.nm_toast_message);

        switch (type) {
            case SUCCESS:
                root.setBackgroundResource(R.drawable.bg_nm_toast_success);
                icon.setImageResource(R.drawable.ic_nm_check_circle);
                break;
            case ERROR:
                root.setBackgroundResource(R.drawable.bg_nm_toast_error);
                icon.setImageResource(R.drawable.ic_nm_error_circle);
                break;
            case WARNING:
                root.setBackgroundResource(R.drawable.bg_nm_toast_warning);
                icon.setImageResource(R.drawable.ic_nm_warning);
                break;
            case INFO:
            default:
                root.setBackgroundResource(R.drawable.bg_nm_toast_info);
                icon.setImageResource(R.drawable.ic_nm_info);
                break;
        }

        tvTitle.setText(title);
        tvMessage.setText(message);

        Toast toast = new Toast(context.getApplicationContext());
        toast.setDuration(Toast.LENGTH_SHORT);
        toast.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0, 120);
        toast.setView(view);
        toast.show();
    }

    public static void success(Context ctx, String msg) {
        show(ctx, Type.SUCCESS, "Success", msg);
    }

    public static void error(Context ctx, String msg) {
        show(ctx, Type.ERROR, "Error", msg);
    }

    public static void warning(Context ctx, String msg) {
        show(ctx, Type.WARNING, "Warning", msg);
    }

    public static void info(Context ctx, String msg) {
        show(ctx, Type.INFO, "Notice", msg);
    }
}
