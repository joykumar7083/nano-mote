package com.yuta.nanomote;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.Patterns;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.bumptech.glide.Glide;
import com.yuta.nanomote.ui.PremiumDialog;
import com.yuta.nanomote.ui.PremiumToast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * NANO MOTE 2.0 — Completely rebuilt Obsidian & Champagne Gold architecture.
 * Features:
 *   - Floating capsule bottom dock with vector icons
 *   - Bento Home dashboard with 4-cell live countdown clock
 *   - Collapsible target setup bar in Emotes so image grid dominates screen
 *   - Rarity filter chips (All / Orange / Purple / Blue / Green)
 *   - Focused 5-Player console with live session request history
 *   - Brushed-metal VIP Membership Pass + plan cards
 *   - Grouped hairline settings list in Account
 *   - SwipeRefreshLayout pull-to-refresh on every screen
 *   - Shared preferences synced directly with OverlayService one-tap play
 */
public class MainActivity extends AppCompatActivity {
    // Design System: Obsidian Charcoal & Champagne Gold
    private static final int BG          = 0xFF000000;
    private static final int SURFACE     = 0xFF08090C;
    private static final int ELEVATED    = 0xFF111318;
    private static final int FIELD       = 0xFF14161E;
    private static final int DOCK_BG     = 0xF507080B;
    private static final int BORDER      = 0x1FFFFFFF;
    private static final int BORDER_HI   = 0x2BFFFFFF;
    private static final int GOLD        = 0xFFD6B26E;
    private static final int GOLD_LIGHT  = 0xFFE8CE95;
    private static final int GOLD_DEEP   = 0xFFB08A45;
    private static final int GOLD_SOFT   = 0x1FD6B26E;
    private static final int GOLD_RING   = 0x4DD6B26E;
    private static final int GOLD_INK    = 0xFF000000;
    private static final int INK         = 0xFFF4F1EB;
    private static final int SECONDARY   = 0xFFABA79E;
    private static final int MUTED       = 0xFF6E6B65;
    private static final int SUCCESS     = 0xFF34B87E;
    private static final int SUCCESS_BG  = 0x1F34B87E;
    private static final int ERROR       = 0xFFE36464;
    private static final int ERROR_BG    = 0x1FE36464;
    private static final int WARNING     = 0xFFE2A748;
    private static final int WARNING_BG  = 0x1FE2A748;

    private static final String PREF_OVERLAY = "nano_overlay_prefs";
    private static final String PREF_PAY = "nano_payment";

    private final ExecutorService io = Executors.newFixedThreadPool(3);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final DecimalFormat money = new DecimalFormat("0.##");

    private FrameLayout shell;
    private LinearLayout content;
    private TextView lastSyncView;

    private JSONObject user = new JSONObject();
    private JSONObject access = new JSONObject();
    private JSONArray emotes = new JSONArray();
    private JSONArray plans = new JSONArray();
    private JSONArray announcements = new JSONArray();
    private final ArrayList<String[]> fiveHistory = new ArrayList<>();

    private int page = 0;
    private boolean busy = false;
    private String authMode = "login";
    private String selectedRarity = "ALL";
    private String searchQuery = "";
    private String lastExecutedEmoteId = "";
    private boolean setupExpanded = false;
    private String lastSyncLabel = "Just synced";

    // Saved targets shared with OverlayService
    private String savedTeamCode = "";
    private final String[] savedUids = new String[]{"", "", "", ""};
    private int visibleUidCount = 1;

    // Live countdown & payment polling
    private Runnable countdownRunnable;
    private Runnable paymentPollRunnable;
    private boolean paymentPending = false;
    private boolean paymentCheckRunning = false;
    private int paymentPollAttempts = 0;

    // Auth field references
    private EditText loginEmail, loginPassword, regName, regEmail, regPassword, regConfirm;

    // Emote screen field references
    private EditText teamCodeInput, emoteIdInput;
    private final ArrayList<EditText> uidInputs = new ArrayList<>();
    private LinearLayout emoteGridContainer;
    private TextView emoteStatusText;

    // ─── Tiny Design Helpers ──────────────────────────────────────────
    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w < 0 ? w : dp(w), h < 0 ? h : dp(h));
    }

    private LinearLayout col() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private void gap(LinearLayout parent, int hDp) {
        View v = new View(this);
        parent.addView(v, new LinearLayout.LayoutParams(1, dp(hDp)));
    }

    private void hGap(LinearLayout parent, int wDp) {
        View v = new View(this);
        parent.addView(v, new LinearLayout.LayoutParams(dp(wDp), 1));
    }

    private View hairline() {
        View v = new View(this);
        v.setBackgroundColor(BORDER);
        return v;
    }

    private GradientDrawable fill(int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private GradientDrawable bordered(int color, int stroke, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        d.setStroke(dp(1), stroke);
        return d;
    }

    private GradientDrawable grad(int c1, int c2, int c3, float radiusDp) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                c3 == 0 ? new int[]{c1, c2} : new int[]{c1, c2, c3}
        );
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private GradientDrawable goldGrad(float radiusDp) {
        return grad(GOLD_LIGHT, GOLD, GOLD_DEEP, radiusDp);
    }

    private TextView txt(String value, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        t.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        return t;
    }

    private TextView mono(String value, float sp, int color, boolean bold) {
        TextView t = txt(value, sp, color, bold);
        t.setTypeface(Typeface.create(Typeface.MONOSPACE, bold ? Typeface.BOLD : Typeface.NORMAL));
        return t;
    }

    private ImageView icon(int resId, int tint, int sizeDp) {
        ImageView iv = new ImageView(this);
        iv.setImageResource(resId);
        iv.setColorFilter(tint);
        iv.setLayoutParams(lp(sizeDp, sizeDp));
        return iv;
    }

    private TextView badge(String label, int fg, int bg) {
        TextView t = txt(label, 9.5f, fg, true);
        t.setPadding(dp(9), dp(5), dp(9), dp(5));
        t.setBackground(fill(bg, 8));
        return t;
    }

    private LinearLayout card(int padDp) {
        LinearLayout l = col();
        l.setPadding(dp(padDp), dp(padDp), dp(padDp), dp(padDp));
        l.setBackground(bordered(SURFACE, BORDER, 20));
        return l;
    }

    private Button primaryBtn(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        b.setTextColor(GOLD_INK);
        b.setBackground(goldGrad(14));
        b.setStateListAnimator(null);
        b.setMinHeight(dp(50));
        b.setPadding(dp(18), 0, dp(18), 0);
        return b;
    }

    private Button ghostBtn(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(13.5f);
        b.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        b.setTextColor(INK);
        b.setBackground(bordered(ELEVATED, BORDER_HI, 14));
        b.setStateListAnimator(null);
        b.setMinHeight(dp(48));
        b.setPadding(dp(16), 0, dp(16), 0);
        return b;
    }

    private EditText inputField(String hint, String value, int inputType) {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setHint(hint);
        e.setText(value);
        e.setTextSize(14);
        e.setTextColor(INK);
        e.setHintTextColor(MUTED);
        e.setInputType(inputType);
        e.setPadding(dp(14), 0, dp(14), 0);
        e.setBackground(bordered(FIELD, BORDER, 13));
        e.setMinimumHeight(dp(48));
        return e;
    }

    private LinearLayout labeledInput(String label, EditText edit) {
        LinearLayout wrap = col();
        wrap.addView(txt(label, 11.5f, SECONDARY, true));
        gap(wrap, 6);
        wrap.addView(edit, lp(-1, 50));
        return wrap;
    }

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null && shell != null) imm.hideSoftInputFromWindow(shell.getWindowToken(), 0);
        } catch (Exception ignored) {
        }
    }

    private void toast(String msg) {
        PremiumToast.show(this, msg, PremiumToast.INFO);
    }

    private String initials(String s) {
        String[] parts = s.trim().split("\\s+");
        if (parts.length == 0 || parts[0].isEmpty()) return "NM";
        return ("" + parts[0].charAt(0) + (parts.length > 1 ? parts[parts.length - 1].charAt(0) : ""))
                .toUpperCase(Locale.ROOT);
    }

    private void markSynced() {
        lastSyncLabel = "Updated " + new SimpleDateFormat("hh:mm a", Locale.getDefault()).format(new Date());
        if (lastSyncView != null) lastSyncView.setText(lastSyncLabel);
    }

    // ─── Shared Preferences for Overlay Sync ──────────────────────────
    private void loadOverlayPrefs() {
        SharedPreferences sp = getSharedPreferences(PREF_OVERLAY, MODE_PRIVATE);
        savedTeamCode = sp.getString("teamcode", "");
        savedUids[0] = sp.getString("uid1", "");
        savedUids[1] = sp.getString("uid2", "");
        savedUids[2] = sp.getString("uid3", "");
        savedUids[3] = sp.getString("uid4", "");
        visibleUidCount = 1;
        for (int i = 3; i >= 1; i--) {
            if (!savedUids[i].isEmpty()) {
                visibleUidCount = i + 1;
                break;
            }
        }
    }

    private void saveOverlayPrefs() {
        getSharedPreferences(PREF_OVERLAY, MODE_PRIVATE).edit()
                .putString("teamcode", savedTeamCode)
                .putString("uid1", savedUids[0])
                .putString("uid2", savedUids[1])
                .putString("uid3", savedUids[2])
                .putString("uid4", savedUids[3])
                .apply();
    }

    private int activeUidCount() {
        int c = 0;
        for (String u : savedUids) if (u != null && !u.trim().isEmpty()) c++;
        return c;
    }

    // ─── Lifecycle ────────────────────────────────────────────────────
    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(0);

        loadOverlayPrefs();
        paymentPending = getSharedPreferences(PREF_PAY, MODE_PRIVATE).getBoolean("pending", false);
        ApiClient.setToken(SessionStore.read(this));

        if (Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, 91);
        }

        if (ApiClient.token().isEmpty()) {
            showAuth();
        } else {
            verifySession(true);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (paymentPending) startPaymentAutoCheck();
    }

    @Override
    protected void onDestroy() {
        if (countdownRunnable != null) mainHandler.removeCallbacks(countdownRunnable);
        if (paymentPollRunnable != null) mainHandler.removeCallbacks(paymentPollRunnable);
        super.onDestroy();
        io.shutdownNow();
    }

    // ─── Frame Shell + Top App Bar + Floating Capsule Bottom Dock ─────
    private void buildShell(boolean withChrome, String screenTitle, boolean scrollBody) {
        if (countdownRunnable != null) mainHandler.removeCallbacks(countdownRunnable);
        lastSyncView = null;

        shell = new FrameLayout(this);
        shell.setBackgroundColor(BG);

        LinearLayout stack = col();
        if (withChrome) {
            stack.addView(buildTopBar(screenTitle), lp(-1, 60));
            stack.addView(hairline(), lp(-1, 1));
        }

        content = col();
        int bottomPad = withChrome ? 104 : 28;
        content.setPadding(dp(18), dp(14), dp(18), dp(bottomPad));

        if (scrollBody) {
            ScrollView scroll = new ScrollView(this);
            scroll.setFillViewport(true);
            scroll.setClipToPadding(false);
            scroll.setVerticalScrollBarEnabled(false);
            scroll.addView(content);

            SwipeRefreshLayout swipe = new SwipeRefreshLayout(this);
            swipe.setColorSchemeColors(GOLD, GOLD_LIGHT);
            swipe.setProgressBackgroundColorSchemeColor(ELEVATED);
            swipe.setOnRefreshListener(() -> {
                refreshActivePage();
                swipe.postDelayed(() -> swipe.setRefreshing(false), 1100);
            });
            swipe.addView(scroll);
            stack.addView(swipe, new LinearLayout.LayoutParams(-1, 0, 1f));
        } else {
            stack.addView(content, new LinearLayout.LayoutParams(-1, 0, 1f));
        }

        shell.addView(stack, new FrameLayout.LayoutParams(-1, -1));

        if (withChrome) {
            FrameLayout.LayoutParams dockLp = new FrameLayout.LayoutParams(-1, dp(64), Gravity.BOTTOM);
            dockLp.setMargins(dp(14), 0, dp(14), dp(14));
            shell.addView(buildFloatingDock(), dockLp);
        }

        setContentView(shell);
        content.setAlpha(0f);
        content.setTranslationY(dp(10));
        content.animate().alpha(1f).translationY(0).setDuration(220).start();
    }

    private LinearLayout buildTopBar(String title) {
        LinearLayout bar = row();
        bar.setBackgroundColor(BG);
        bar.setPadding(dp(18), 0, dp(16), 0);

        // Minimal monogram crest
        TextView mark = txt("N", 16, GOLD_INK, true);
        mark.setGravity(Gravity.CENTER);
        mark.setBackground(goldGrad(10));
        bar.addView(mark, lp(34, 34));
        hGap(bar, 11);

        LinearLayout titles = col();
        titles.addView(txt(title, 16.5f, INK, true));
        lastSyncView = txt(lastSyncLabel, 10, MUTED, false);
        gap(titles, 2);
        titles.addView(lastSyncView);
        bar.addView(titles, new LinearLayout.LayoutParams(0, -2, 1f));

        // Refresh icon button
        FrameLayout refWrap = new FrameLayout(this);
        refWrap.setBackground(bordered(SURFACE, BORDER, 11));
        ImageView refIcon = icon(R.drawable.ic_nm_refresh, GOLD, 18);
        FrameLayout.LayoutParams riLp = new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER);
        refWrap.addView(refIcon, riLp);
        refWrap.setOnClickListener(v -> {
            refIcon.animate().rotationBy(360f).setDuration(420).start();
            refreshActivePage();
        });
        bar.addView(refWrap, lp(38, 38));
        hGap(bar, 8);

        // Avatar button
        TextView avatar = txt(initials(user.optString("name", "NM")), 12, GOLD, true);
        avatar.setGravity(Gravity.CENTER);
        avatar.setBackground(bordered(GOLD_SOFT, GOLD_RING, 11));
        avatar.setOnClickListener(v -> navigate(4));
        bar.addView(avatar, lp(38, 38));

        return bar;
    }

    private LinearLayout buildFloatingDock() {
        LinearLayout dock = row();
        dock.setBackground(bordered(DOCK_BG, BORDER_HI, 26));
        dock.setPadding(dp(8), dp(6), dp(8), dp(6));
        dock.setElevation(dp(14));

        String[] labels = {"Home", "Emotes", "Group", "Pass", "Account"};
        int[] icons = {
                R.drawable.ic_nm_home,
                R.drawable.ic_nm_emotes,
                R.drawable.ic_nm_group,
                R.drawable.ic_nm_plans,
                R.drawable.ic_nm_account
        };

        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            boolean active = (i == page);

            LinearLayout item = col();
            item.setGravity(Gravity.CENTER);
            if (active) {
                item.setBackground(fill(GOLD_SOFT, 18));
            }
            ImageView iv = icon(icons[i], active ? GOLD : MUTED, 20);
            LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(dp(20), dp(20));
            ivLp.gravity = Gravity.CENTER_HORIZONTAL;
            item.addView(iv, ivLp);
            gap(item, 3);
            TextView tv = txt(labels[i], 9.5f, active ? GOLD : MUTED, active);
            tv.setSingleLine(true);
            tv.setGravity(Gravity.CENTER);
            tv.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            LinearLayout.LayoutParams tvLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            tvLp.gravity = Gravity.CENTER_HORIZONTAL;
            item.addView(tv, tvLp);

            item.setOnClickListener(v -> navigate(idx));
            dock.addView(item, new LinearLayout.LayoutParams(0, -1, 1f));
        }

        return dock;
    }

    private void navigate(int target) {
        page = target;
        switch (target) {
            case 0: showHome(); break;
            case 1: showLibrary(); break;
            case 2: showFivePlayerPage(); break;
            case 3: showPremium(); break;
            default: showAccount(); break;
        }
    }

    private void refreshActivePage() {
        toast("Refreshing…");
        if (page == 0) {
            verifySession(false);
            loadAnnouncements();
        } else if (page == 1) {
            fetchEmotes(true);
        } else if (page == 3) {
            fetchPlans();
            if (paymentPending) checkPaymentStatus();
        } else {
            verifySession(false);
        }
    }

    // ─── Network Helpers ──────────────────────────────────────────────
    private void verifySession(boolean navigateHome) {
        io.execute(() -> {
            try {
                JSONObject r = ApiClient.call("me", null, "GET");
                if (r.optBoolean("ok")) {
                    user = r.optJSONObject("user") == null ? new JSONObject() : r.optJSONObject("user");
                    access = r.optJSONObject("access") == null ? new JSONObject() : r.optJSONObject("access");
                    runOnUiThread(() -> {
                        markSynced();
                        if (navigateHome || page == 0) showHome();
                        else if (page == 4) showAccount();
                    });
                } else {
                    SessionStore.clear(this);
                    ApiClient.setToken("");
                    runOnUiThread(this::showAuth);
                }
            } catch (Exception e) {
                runOnUiThread(() -> {
                    PremiumToast.show(this, "Could not reach server. Pull to retry.", PremiumToast.ERROR);
                    if (navigateHome) showAuth();
                });
            }
        });
    }

    private void loadAnnouncements() {
        io.execute(() -> {
            try {
                JSONObject r = ApiClient.call("announcements", null, "GET");
                JSONArray a = r.optJSONArray("announcements");
                announcements = a == null ? new JSONArray() : a;
                runOnUiThread(() -> {
                    markSynced();
                    if (page == 0) {
                        LinearLayout host = content.findViewWithTag("ann_host");
                        if (host != null) renderAnnouncements(host);
                    }
                });
            } catch (Exception ignored) {
            }
        });
    }

    // ─── SCREEN 1: AUTH (Minimal Editorial + Segmented Switch) ────────
    private void showAuth() {
        buildShell(false, "", true);
        gap(content, 24);

        // Centered crest & wordmark
        LinearLayout crest = col();
        crest.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView mark = txt("N", 28, GOLD_INK, true);
        mark.setGravity(Gravity.CENTER);
        mark.setBackground(goldGrad(20));
        crest.addView(mark, lp(62, 62));
        gap(crest, 16);
        crest.addView(txt("NANO MOTE", 13, GOLD, true));
        gap(crest, 10);
        TextView headline = txt(
                authMode.equals("login") ? "Welcome back." : "Create account.",
                30, INK, true);
        headline.setGravity(Gravity.CENTER);
        crest.addView(headline);
        gap(crest, 6);
        TextView sub = txt(
                authMode.equals("login")
                        ? "Sign in to open your emote control deck."
                        : "Start with a 30-minute free trial on us.",
                13.5f, SECONDARY, false);
        sub.setGravity(Gravity.CENTER);
        crest.addView(sub);
        content.addView(crest);

        gap(content, 26);

        // Segmented Track Switcher
        LinearLayout track = row();
        track.setBackground(bordered(SURFACE, BORDER, 14));
        track.setPadding(dp(4), dp(4), dp(4), dp(4));

        TextView tabLogin = txt("Sign In", 13, authMode.equals("login") ? GOLD : MUTED, true);
        tabLogin.setGravity(Gravity.CENTER);
        if (authMode.equals("login")) tabLogin.setBackground(fill(ELEVATED, 10));
        tabLogin.setOnClickListener(v -> { authMode = "login"; showAuth(); });
        track.addView(tabLogin, new LinearLayout.LayoutParams(0, dp(42), 1f));

        TextView tabReg = txt("Register", 13, authMode.equals("register") ? GOLD : MUTED, true);
        tabReg.setGravity(Gravity.CENTER);
        if (authMode.equals("register")) tabReg.setBackground(fill(ELEVATED, 10));
        tabReg.setOnClickListener(v -> { authMode = "register"; showAuth(); });
        track.addView(tabReg, new LinearLayout.LayoutParams(0, dp(42), 1f));
        content.addView(track);

        gap(content, 18);

        // Form Surface
        LinearLayout box = card(20);
        if (authMode.equals("register")) {
            regName = inputField("Your full name", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
            regEmail = inputField("you@example.com", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
            regPassword = inputField("At least 12 characters", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            regConfirm = inputField("Repeat password", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

            box.addView(labeledInput("Name", regName)); gap(box, 12);
            box.addView(labeledInput("Email address", regEmail)); gap(box, 12);
            box.addView(labeledInput("Password", regPassword)); gap(box, 12);
            box.addView(labeledInput("Confirm password", regConfirm));
        } else {
            loginEmail = inputField("you@example.com", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
            loginPassword = inputField("Enter password", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

            box.addView(labeledInput("Email address", loginEmail)); gap(box, 14);
            box.addView(labeledInput("Password", loginPassword));
        }

        TextView err = txt("", 12, ERROR, false);
        gap(box, 10);
        box.addView(err);
        gap(box, 10);

        Button submit = primaryBtn(authMode.equals("login") ? "Sign in securely" : "Create my account");
        submit.setOnClickListener(v -> submitAuth(err, submit));
        box.addView(submit, lp(-1, 52));
        content.addView(box);

        gap(content, 20);
        TextView foot = txt("30-minute free trial per account · No reinstall reset", 11.5f, MUTED, false);
        foot.setGravity(Gravity.CENTER);
        content.addView(foot, lp(-1, -2));
    }

    private void submitAuth(TextView error, Button go) {
        if (busy) return;
        String name = "", email, password;
        boolean registering = authMode.equals("register");
        if (registering) {
            name = regName.getText().toString().trim();
            email = regEmail.getText().toString().trim();
            password = regPassword.getText().toString();
            if (name.length() < 2) { error.setText("Enter your name."); return; }
            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) { error.setText("Enter a valid email address."); return; }
            if (password.length() < 12) { error.setText("Password must be at least 12 characters."); return; }
            if (!password.equals(regConfirm.getText().toString())) { error.setText("Passwords do not match."); return; }
        } else {
            email = loginEmail.getText().toString().trim();
            password = loginPassword.getText().toString();
            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches() || password.isEmpty()) {
                error.setText("Enter your email and password.");
                return;
            }
        }

        busy = true;
        go.setEnabled(false);
        go.setText("Please wait…");
        final String fn = name, fe = email, fp = password;
        io.execute(() -> {
            try {
                JSONObject payload = registering
                        ? ApiClient.json("name", fn, "email", fe, "password", fp)
                        : ApiClient.json("email", fe, "password", fp);
                JSONObject res = ApiClient.call(registering ? "register" : "login", payload, "POST");
                boolean ok = res.optBoolean("ok") && res.optString("token", "").length() > 20;
                if (ok) {
                    String token = res.getString("token");
                    ApiClient.setToken(token);
                    SessionStore.save(this, token);
                    user = res.optJSONObject("user") == null ? new JSONObject() : res.optJSONObject("user");
                    access = res.optJSONObject("access") == null ? new JSONObject() : res.optJSONObject("access");
                    runOnUiThread(() -> {
                        busy = false;
                        hideKeyboard();
                        markSynced();
                        page = 0;
                        showHome();
                        PremiumToast.show(this, "Welcome to NANO MOTE", PremiumToast.SUCCESS);
                    });
                } else {
                    String msg = ApiClient.error(res);
                    runOnUiThread(() -> {
                        busy = false;
                        go.setEnabled(true);
                        go.setText(registering ? "Create my account" : "Sign in securely");
                        error.setText(msg);
                    });
                }
            } catch (Exception ex) {
                runOnUiThread(() -> {
                    busy = false;
                    go.setEnabled(true);
                    go.setText(registering ? "Create my account" : "Sign in securely");
                    error.setText(ex.getMessage() == null ? "Network failed" : ex.getMessage());
                });
            }
        });
    }

    // ─── SCREEN 2: HOME (Bento Deck + 4-Cell Countdown Clock) ─────────
    private void showHome() {
        page = 0;
        buildShell(true, "NANO MOTE", true);

        // Greeting line
        TextView greet = txt("Hello, " + user.optString("name", "Player"), 24, INK, true);
        content.addView(greet);
        gap(content, 4);
        boolean allowed = access.optBoolean("allowed");
        String typeLabel = access.optString("type", "trial").replace('_', ' ').toUpperCase(Locale.ROOT);
        content.addView(txt(typeLabel + " · " + accessShortLabel(), 12.5f, SECONDARY, false));
        gap(content, 16);

        // 4-Cell Digital Countdown Strip (brand new visual element!)
        LinearLayout clockCard = card(16);
        clockCard.setBackground(bordered(SURFACE, allowed ? GOLD_RING : BORDER, 20));
        LinearLayout clockHead = row();
        clockHead.addView(txt("SESSION REMAINING", 9.5f, MUTED, true), new LinearLayout.LayoutParams(0, -2, 1f));
        clockHead.addView(badge(allowed ? "ACTIVE" : "UPGRADE", allowed ? SUCCESS : WARNING, allowed ? SUCCESS_BG : WARNING_BG));
        clockCard.addView(clockHead);
        gap(clockCard, 12);

        LinearLayout clockRow = row();
        TextView[] cells = new TextView[4];
        String[] units = {"DAYS", "HRS", "MIN", "SEC"};
        for (int i = 0; i < 4; i++) {
            LinearLayout cell = col();
            cell.setGravity(Gravity.CENTER);
            cell.setBackground(fill(ELEVATED, 13));
            cell.setPadding(0, dp(11), 0, dp(10));
            cells[i] = mono("00", 20, allowed ? GOLD : MUTED, true);
            cell.addView(cells[i]);
            gap(cell, 3);
            cell.addView(txt(units[i], 8.5f, MUTED, true));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i < 3) clp.rightMargin = dp(7);
            clockRow.addView(cell, clp);
        }
        clockCard.addView(clockRow);
        startClockTicker(cells);
        content.addView(clockCard);

        gap(content, 14);

        // Asymmetric Bento Action Deck (tall left card + 2 stacked right cards)
        LinearLayout bento = row();
        bento.setGravity(Gravity.TOP);

        // Left featured tile: Emotes
        LinearLayout leftTile = col();
        leftTile.setPadding(dp(16), dp(16), dp(16), dp(16));
        GradientDrawable lStroke = grad(0xFF120F09, 0xFF07080B, 0, 22);
        lStroke.setStroke(dp(1), GOLD_RING);
        leftTile.setBackground(lStroke);
        FrameLayout eIconBox = new FrameLayout(this);
        eIconBox.setBackground(fill(GOLD_SOFT, 12));
        eIconBox.addView(icon(R.drawable.ic_nm_emotes, GOLD, 22), new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        leftTile.addView(eIconBox, lp(44, 44));
        gap(leftTile, 28);
        leftTile.addView(txt("Emote\nLibrary", 20, INK, true));
        gap(leftTile, 6);
        leftTile.addView(txt(emotes.length() > 0 ? emotes.length() + " ready to tap" : "Browse & play", 11.5f, GOLD, false));
        gap(leftTile, 16);
        LinearLayout openRow = row();
        openRow.addView(txt("Open deck", 11.5f, SECONDARY, true));
        hGap(openRow, 4);
        openRow.addView(icon(R.drawable.ic_nm_chevron, GOLD, 14));
        leftTile.addView(openRow);
        leftTile.setOnClickListener(v -> navigate(1));

        LinearLayout.LayoutParams ltLp = new LinearLayout.LayoutParams(0, dp(196), 1.05f);
        ltLp.rightMargin = dp(10);
        bento.addView(leftTile, ltLp);

        // Right stacked column
        LinearLayout rightCol = col();

        LinearLayout groupTile = col();
        groupTile.setPadding(dp(14), dp(14), dp(14), dp(14));
        groupTile.setBackground(bordered(SURFACE, BORDER, 20));
        LinearLayout gtTop = row();
        gtTop.addView(icon(R.drawable.ic_nm_group, GOLD, 18));
        gtTop.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        gtTop.addView(icon(R.drawable.ic_nm_chevron, MUTED, 14));
        groupTile.addView(gtTop);
        gap(groupTile, 16);
        groupTile.addView(txt("5 Player", 15, INK, true));
        gap(groupTile, 2);
        groupTile.addView(txt("Group request", 11, MUTED, false));
        groupTile.setOnClickListener(v -> navigate(2));
        rightCol.addView(groupTile, lp(-1, 93));

        gap(rightCol, 10);

        LinearLayout overlayTile = col();
        overlayTile.setPadding(dp(14), dp(14), dp(14), dp(14));
        overlayTile.setBackground(bordered(SURFACE, BORDER, 20));
        LinearLayout otTop = row();
        otTop.addView(icon(R.drawable.ic_nm_overlay, GOLD, 18));
        otTop.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        otTop.addView(txt("LAUNCH", 9, GOLD, true));
        overlayTile.addView(otTop);
        gap(overlayTile, 16);
        overlayTile.addView(txt("Floating Bar", 15, INK, true));
        gap(overlayTile, 2);
        overlayTile.addView(txt("1-tap image play", 11, MUTED, false));
        overlayTile.setOnClickListener(v -> enableOverlay());
        rightCol.addView(overlayTile, lp(-1, 93));

        bento.addView(rightCol, new LinearLayout.LayoutParams(0, dp(196), 1f));
        content.addView(bento);

        gap(content, 14);

        // Sleek Target Summary Strip
        LinearLayout targetStrip = row();
        targetStrip.setBackground(bordered(SURFACE, BORDER, 16));
        targetStrip.setPadding(dp(16), dp(14), dp(14), dp(14));
        LinearLayout tsText = col();
        String tc = savedTeamCode.isEmpty() ? "No team code set" : "Team " + savedTeamCode;
        int uc = activeUidCount();
        tsText.addView(txt(tc, 13.5f, INK, true));
        gap(tsText, 2);
        tsText.addView(txt(uc == 0 ? "Tap to configure player UIDs" : uc + " player UID" + (uc > 1 ? "s" : "") + " saved for overlay", 11, MUTED, false));
        targetStrip.addView(tsText, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView editTarget = txt("Edit", 12, GOLD, true);
        editTarget.setPadding(dp(12), dp(7), dp(12), dp(7));
        editTarget.setBackground(fill(GOLD_SOFT, 10));
        targetStrip.addView(editTarget);
        targetStrip.setOnClickListener(v -> { setupExpanded = true; navigate(1); });
        content.addView(targetStrip);

        gap(content, 20);

        // Editorial Announcements Feed
        LinearLayout annHead = row();
        annHead.addView(txt("Updates", 16, INK, true), new LinearLayout.LayoutParams(0, -2, 1f));
        annHead.addView(txt("Pull down to refresh", 10.5f, MUTED, false));
        content.addView(annHead);
        gap(content, 8);

        LinearLayout annHost = col();
        annHost.setTag("ann_host");
        content.addView(annHost);
        renderAnnouncements(annHost);
        loadAnnouncements();
    }

    private void renderAnnouncements(LinearLayout host) {
        host.removeAllViews();
        if (announcements.length() == 0) {
            TextView empty = txt("No new announcements right now.", 12.5f, MUTED, false);
            empty.setPadding(0, dp(8), 0, dp(8));
            host.addView(empty);
            return;
        }
        LinearLayout box = card(4);
        for (int i = 0; i < Math.min(announcements.length(), 4); i++) {
            JSONObject item = announcements.optJSONObject(i);
            if (item == null) continue;
            if (i > 0) box.addView(hairline(), lp(-1, 1));
            LinearLayout rowBox = col();
            rowBox.setPadding(dp(14), dp(12), dp(14), dp(12));
            rowBox.addView(txt(item.optString("title", "Update"), 13.5f, INK, true));
            gap(rowBox, 3);
            rowBox.addView(txt(item.optString("body", ""), 12, SECONDARY, false));
            box.addView(rowBox);
        }
        host.addView(box);
    }

    private void startClockTicker(TextView[] cells) {
        if (countdownRunnable != null) mainHandler.removeCallbacks(countdownRunnable);
        countdownRunnable = new Runnable() {
            @Override
            public void run() {
                String expiry = access.optString("expires_at", "");
                if (expiry.isEmpty() || expiry.equals("null")) {
                    String def = access.optBoolean("allowed") ? "∞" : "--";
                    for (TextView c : cells) c.setText(def);
                    return;
                }
                try {
                    SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
                    f.setLenient(false);
                    Date end = f.parse(expiry);
                    long left = end == null ? 0 : end.getTime() - System.currentTimeMillis();
                    if (left <= 0) {
                        for (TextView c : cells) c.setText("00");
                        return;
                    }
                    long sec = left / 1000;
                    cells[0].setText(String.format(Locale.US, "%02d", sec / 86400));
                    cells[1].setText(String.format(Locale.US, "%02d", (sec % 86400) / 3600));
                    cells[2].setText(String.format(Locale.US, "%02d", (sec % 3600) / 60));
                    cells[3].setText(String.format(Locale.US, "%02d", sec % 60));
                    mainHandler.postDelayed(this, 1000);
                } catch (Exception ignored) {
                }
            }
        };
        mainHandler.post(countdownRunnable);
    }

    private String accessShortLabel() {
        String expiry = access.optString("expires_at", "");
        if (expiry.isEmpty() || expiry.equals("null")) {
            return access.optBoolean("allowed") ? "Active membership" : "No active plan";
        }
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
            Date d = f.parse(expiry);
            if (d == null) return expiry;
            return "Until " + new SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(d);
        } catch (Exception e) {
            return expiry;
        }
    }

    // ─── SCREEN 3: EMOTES (Collapsible Target Bar + Rarity Chips + Grid) ─
    private void showLibrary() {
        page = 1;
        buildShell(true, "Emote Library", false);

        // 1. Collapsible Target Setup Bar (saves massive space!)
        LinearLayout targetBar = row();
        targetBar.setBackground(bordered(SURFACE, setupExpanded ? GOLD_RING : BORDER, 15));
        targetBar.setPadding(dp(14), dp(10), dp(10), dp(10));
        LinearLayout tbMeta = col();
        String tcLabel = savedTeamCode.isEmpty() ? "Set Team Code & UIDs" : "Team " + savedTeamCode;
        int uidCnt = activeUidCount();
        tbMeta.addView(txt(tcLabel, 13, INK, true));
        tbMeta.addView(txt(uidCnt == 0 ? "Required before playing emotes" : uidCnt + "/4 UIDs ready · Synced to overlay", 10.5f, MUTED, false));
        targetBar.addView(tbMeta, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView toggleLabel = txt(setupExpanded ? "Done" : "Edit", 11.5f, GOLD, true);
        toggleLabel.setPadding(dp(12), dp(7), dp(12), dp(7));
        toggleLabel.setBackground(fill(GOLD_SOFT, 9));
        targetBar.addView(toggleLabel);
        content.addView(targetBar);

        LinearLayout drawer = col();
        drawer.setVisibility(setupExpanded ? View.VISIBLE : View.GONE);
        gap(drawer, 10);
        LinearLayout drawerCard = card(14);
        teamCodeInput = inputField("Team Code", savedTeamCode, InputType.TYPE_CLASS_TEXT);
        teamCodeInput.addTextChangedListener(new SimpleWatcher(s -> { savedTeamCode = s.trim(); saveOverlayPrefs(); }));
        drawerCard.addView(teamCodeInput, lp(-1, 46));
        gap(drawerCard, 8);

        uidInputs.clear();
        LinearLayout uidBox = col();
        drawerCard.addView(uidBox);
        rebuildUidRows(uidBox);

        TextView addUidBtn = txt(visibleUidCount < 4 ? "+ Add Player UID (" + visibleUidCount + "/4)" : "Max 4 UIDs", 11.5f, GOLD, true);
        addUidBtn.setPadding(dp(4), dp(6), dp(4), dp(2));
        addUidBtn.setOnClickListener(v -> {
            if (visibleUidCount < 4) {
                visibleUidCount++;
                rebuildUidRows(uidBox);
                addUidBtn.setText(visibleUidCount < 4 ? "+ Add Player UID (" + visibleUidCount + "/4)" : "Max 4 UIDs");
            }
        });
        drawerCard.addView(addUidBtn);
        drawer.addView(drawerCard);
        content.addView(drawer);

        targetBar.setOnClickListener(v -> {
            setupExpanded = !setupExpanded;
            saveOverlayPrefs();
            showLibrary();
        });

        gap(content, 10);

        // 2. Search Bar + Refresh
        LinearLayout searchRow = row();
        LinearLayout searchBox = row();
        searchBox.setBackground(bordered(SURFACE, BORDER, 14));
        searchBox.setPadding(dp(12), 0, dp(8), 0);
        searchBox.addView(icon(R.drawable.ic_nm_search, MUTED, 16));
        EditText q = new EditText(this);
        q.setSingleLine(true);
        q.setHint("Search name or emote ID");
        q.setText(searchQuery);
        q.setTextSize(13);
        q.setTextColor(INK);
        q.setHintTextColor(MUTED);
        q.setBackgroundColor(Color.TRANSPARENT);
        q.setPadding(dp(9), 0, dp(6), 0);
        searchBox.addView(q, new LinearLayout.LayoutParams(0, dp(44), 1f));
        searchRow.addView(searchBox, new LinearLayout.LayoutParams(0, dp(44), 1f));
        hGap(searchRow, 8);

        FrameLayout reloadBtn = new FrameLayout(this);
        reloadBtn.setBackground(goldGrad(13));
        reloadBtn.addView(icon(R.drawable.ic_nm_refresh, GOLD_INK, 18), new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER));
        reloadBtn.setOnClickListener(v -> fetchEmotes(true));
        searchRow.addView(reloadBtn, lp(44, 44));
        content.addView(searchRow);

        gap(content, 10);

        // 3. Rarity Filter Chip Row
        HorizontalScrollView chipScroll = new HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chipRow = row();
        String[] rarities = {"ALL", "ORANGE", "PURPLE", "BLUE", "GREEN"};
        for (int i = 0; i < rarities.length; i++) {
            final String rKey = rarities[i];
            boolean on = rKey.equals(selectedRarity);
            String label = rKey.equals("ALL") ? "All" : rKey.charAt(0) + rKey.substring(1).toLowerCase(Locale.ROOT);
            TextView chip = txt(label, 11.5f, on ? GOLD_INK : SECONDARY, true);
            chip.setPadding(dp(14), dp(8), dp(14), dp(8));
            chip.setBackground(on ? goldGrad(12) : bordered(SURFACE, BORDER, 12));
            chip.setOnClickListener(v -> {
                selectedRarity = rKey;
                showLibrary();
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-2, -2);
            if (i < rarities.length - 1) clp.rightMargin = dp(7);
            chipRow.addView(chip, clp);
        }
        chipScroll.addView(chipRow);
        content.addView(chipScroll);

        gap(content, 8);

        // Status line
        emoteStatusText = txt(emotes.length() > 0 ? emotes.length() + " emotes · Tap to play" : "Loading emotes…", 11, MUTED, false);
        content.addView(emoteStatusText);
        gap(content, 6);

        // 4. Emote Image Grid inside SwipeRefreshLayout (takes dominant viewport!)
        ScrollView gridScroll = new ScrollView(this);
        gridScroll.setVerticalScrollBarEnabled(false);
        emoteGridContainer = col();
        gridScroll.addView(emoteGridContainer);

        SwipeRefreshLayout swipe = new SwipeRefreshLayout(this);
        swipe.setColorSchemeColors(GOLD, GOLD_LIGHT);
        swipe.setProgressBackgroundColorSchemeColor(ELEVATED);
        swipe.setOnRefreshListener(() -> {
            fetchEmotes(true);
            swipe.postDelayed(() -> swipe.setRefreshing(false), 1100);
        });
        swipe.addView(gridScroll);
        content.addView(swipe, new LinearLayout.LayoutParams(-1, 0, 1f));

        gap(content, 8);

        // 5. Compact Manual ID Quick-Play Strip
        LinearLayout quickBar = row();
        quickBar.setBackground(bordered(SURFACE, BORDER, 14));
        quickBar.setPadding(dp(12), dp(5), dp(6), dp(5));
        emoteIdInput = new EditText(this);
        emoteIdInput.setSingleLine(true);
        emoteIdInput.setHint("Or type Emote ID…");
        emoteIdInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        emoteIdInput.setTextSize(13);
        emoteIdInput.setTextColor(INK);
        emoteIdInput.setHintTextColor(MUTED);
        emoteIdInput.setBackgroundColor(Color.TRANSPARENT);
        quickBar.addView(emoteIdInput, new LinearLayout.LayoutParams(0, dp(38), 1f));

        FrameLayout playBtn = new FrameLayout(this);
        playBtn.setBackground(goldGrad(10));
        playBtn.addView(icon(R.drawable.ic_nm_play, GOLD_INK, 18), new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER));
        playBtn.setOnClickListener(v -> {
            String manual = emoteIdInput.getText().toString().trim();
            if (manual.isEmpty()) toast("Enter an Emote ID or tap an image above.");
            else executeEmote(manual, "Emote " + manual);
        });
        quickBar.addView(playBtn, lp(38, 38));
        content.addView(quickBar);

        q.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {
                searchQuery = s.toString();
                renderEmotes();
            }
            @Override public void afterTextChanged(Editable e) {}
        });

        if (emotes.length() > 0) renderEmotes();
        else fetchEmotes(false);
    }

    private void rebuildUidRows(LinearLayout uidBox) {
        uidBox.removeAllViews();
        uidInputs.clear();
        for (int i = 0; i < visibleUidCount; i++) {
            final int slot = i;
            EditText u = inputField(i == 0 ? "Player UID 1 (required)" : "Player UID " + (i + 1) + " (optional)",
                    savedUids[i], InputType.TYPE_CLASS_NUMBER);
            u.addTextChangedListener(new SimpleWatcher(s -> { savedUids[slot] = s.trim(); saveOverlayPrefs(); }));
            uidInputs.add(u);
            uidBox.addView(u, lp(-1, 46));
            gap(uidBox, 7);
        }
    }

    private void fetchEmotes(boolean force) {
        if (force) {
            emotes = new JSONArray();
            if (emoteGridContainer != null) emoteGridContainer.removeAllViews();
            if (emoteStatusText != null) emoteStatusText.setText("Refreshing all emotes…");
        }
        io.execute(() -> {
            JSONArray combined = new JSONArray();
            HashSet<String> seen = new HashSet<>();
            boolean failed = false;
            String err = "";
            try {
                for (int p = 1; p <= 40; p++) {
                    JSONObject res = ApiClient.call("emotes.php?page=" + p, null, "GET");
                    if (!res.optBoolean("ok")) {
                        if (p == 1) { failed = true; err = ApiClient.error(res); }
                        break;
                    }
                    JSONArray items = res.optJSONArray("items");
                    if (items == null || items.length() == 0) break;
                    int added = 0;
                    for (int i = 0; i < items.length(); i++) {
                        JSONObject item = items.optJSONObject(i);
                        if (item == null) continue;
                        String id = item.optString("id", item.optString("itemID", ""));
                        String key = id.isEmpty() ? item.toString() : id;
                        if (seen.add(key)) { combined.put(item); added++; }
                    }
                    int countNow = combined.length();
                    runOnUiThread(() -> {
                        if (page == 1 && emoteStatusText != null) {
                            emoteStatusText.setText("Syncing… " + countNow + " loaded");
                        }
                    });
                    if (added == 0) break;
                }
            } catch (Exception ex) {
                failed = combined.length() == 0;
                err = ex.getMessage() == null ? "Network error" : ex.getMessage();
            }

            final JSONArray out = combined;
            final boolean isFail = failed;
            final String msg = err;
            runOnUiThread(() -> {
                markSynced();
                if (page != 1) return;
                if (isFail) {
                    if (emoteStatusText != null) emoteStatusText.setText("Failed to load emotes");
                    PremiumToast.show(this, msg, PremiumToast.ERROR);
                    return;
                }
                emotes = out;
                renderEmotes();
            });
        });
    }

    private void renderEmotes() {
        if (emoteGridContainer == null) return;
        emoteGridContainer.removeAllViews();
        String q = searchQuery.trim().toLowerCase(Locale.ROOT);
        LinearLayout row = null;
        int col = 0;
        int shown = 0;

        for (int i = 0; i < emotes.length(); i++) {
            JSONObject item = emotes.optJSONObject(i);
            if (item == null) continue;
            final String id = item.optString("id", item.optString("itemID", ""));
            final String name = item.optString("description", item.optString("name", "Emote " + id));
            String rare = item.optString("rare", "").toUpperCase(Locale.ROOT);
            String img = item.optString("img", "");

            if (!selectedRarity.equals("ALL") && !rare.equals(selectedRarity)) continue;
            if (!q.isEmpty() && !(name + " " + id + " " + item.optString("coll", "")).toLowerCase(Locale.ROOT).contains(q)) continue;

            if (col == 0) {
                row = row();
                row.setGravity(Gravity.TOP);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
                rlp.bottomMargin = dp(8);
                emoteGridContainer.addView(row, rlp);
            }

            boolean active = id.equals(lastExecutedEmoteId);
            LinearLayout tile = col();
            tile.setPadding(dp(6), dp(6), dp(6), dp(8));
            tile.setBackground(bordered(active ? GOLD_SOFT : SURFACE, active ? GOLD : BORDER, 15));

            ImageView thumb = new ImageView(this);
            thumb.setScaleType(ImageView.ScaleType.FIT_CENTER);
            thumb.setBackground(fill(ELEVATED, 10));
            thumb.setPadding(dp(4), dp(4), dp(4), dp(4));
            thumb.setClipToOutline(true);
            tile.addView(thumb, new LinearLayout.LayoutParams(-1, dp(88)));
            if (!img.isEmpty()) {
                Glide.with(this).load(img).fitCenter().into(thumb);
            }

            TextView label = txt(name, 10.5f, INK, true);
            label.setMaxLines(1);
            label.setEllipsize(TextUtils.TruncateAt.END);
            label.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams nlp = lp(-1, -2);
            nlp.topMargin = dp(6);
            tile.addView(label, nlp);

            TextView sub = mono(id, 8.5f, active ? GOLD : MUTED, false);
            sub.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams slp = lp(-1, -2);
            slp.topMargin = dp(2);
            tile.addView(sub, slp);

            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (col < 2) tlp.rightMargin = dp(8);
            row.addView(tile, tlp);

            tile.setOnClickListener(v -> {
                v.animate().scaleX(0.94f).scaleY(0.94f).setDuration(80).withEndAction(() ->
                        v.animate().scaleX(1f).scaleY(1f).setDuration(100).start()).start();
                executeEmote(id, name);
            });

            col = (col + 1) % 3;
            shown++;
        }

        if (row != null && col > 0) {
            while (col < 3) {
                LinearLayout.LayoutParams f = new LinearLayout.LayoutParams(0, 1, 1f);
                if (col < 2) f.rightMargin = dp(8);
                row.addView(new View(this), f);
                col++;
            }
        }

        if (emoteStatusText != null) {
            emoteStatusText.setText(shown + " shown · " + emotes.length() + " total · Tap any image to play");
        }
    }

    private void executeEmote(String id, String name) {
        if (!access.optBoolean("allowed")) {
            PremiumToast.show(this, "Trial ended. Choose a Pass plan to continue.", PremiumToast.ERROR);
            navigate(3);
            return;
        }
        if (savedTeamCode.trim().isEmpty() || savedUids[0].trim().isEmpty()) {
            setupExpanded = true;
            toast("Set Team Code & Player UID 1 first.");
            showLibrary();
            return;
        }
        saveOverlayPrefs();
        lastExecutedEmoteId = id;
        if (emoteIdInput != null) emoteIdInput.setText(id);
        toast("Playing " + name + "…");

        io.execute(() -> {
            try {
                JSONObject payload = ApiClient.json(
                        "teamcode", savedTeamCode.trim(),
                        "emoteid", id,
                        "uid1", savedUids[0].trim(),
                        "uid2", savedUids[1].trim(),
                        "uid3", savedUids[2].trim(),
                        "uid4", savedUids[3].trim()
                );
                JSONObject r = ApiClient.call("execute/emote", payload, "POST");
                runOnUiThread(() -> {
                    if (r.optBoolean("ok")) {
                        PremiumToast.show(this, "Accepted: " + name, PremiumToast.SUCCESS);
                        if (page == 1) renderEmotes();
                    } else {
                        PremiumDialog.show(this, "Request failed", ApiClient.error(r), "OK", null, null, null);
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> PremiumToast.show(this, "Network error", PremiumToast.ERROR));
            }
        });
    }

    // ─── SCREEN 4: 5 PLAYER GROUP (Console + Session History) ─────────
    private void showFivePlayerPage() {
        page = 2;
        buildShell(true, "5 Player Group", true);

        LinearLayout header = col();
        header.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout crest = new FrameLayout(this);
        crest.setBackground(bordered(GOLD_SOFT, GOLD_RING, 18));
        crest.addView(icon(R.drawable.ic_nm_group, GOLD, 24), new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
        header.addView(crest, lp(56, 56));
        gap(header, 14);
        header.addView(txt("Group Request", 24, INK, true));
        gap(header, 4);
        TextView sub = txt("Send a 5-player request using one player UID.", 12.5f, SECONDARY, false);
        sub.setGravity(Gravity.CENTER);
        header.addView(sub);
        content.addView(header);

        gap(content, 20);

        LinearLayout form = card(20);
        form.addView(txt("TARGET PLAYER UID", 9.5f, MUTED, true));
        gap(form, 10);
        EditText uidField = inputField("0000000000", savedUids[0], InputType.TYPE_CLASS_NUMBER);
        uidField.setTextSize(19);
        uidField.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        form.addView(uidField, lp(-1, 56));
        gap(form, 8);
        TextView note = txt("Used only for this request. Not stored on the server.", 11, MUTED, false);
        form.addView(note);
        gap(form, 16);

        Button send = primaryBtn("Send group request");
        form.addView(send, lp(-1, 52));
        content.addView(form);

        gap(content, 20);
        content.addView(txt("Recent requests", 15, INK, true));
        gap(content, 8);
        LinearLayout histHost = col();
        content.addView(histHost);
        renderFiveHistory(histHost);

        send.setOnClickListener(v -> {
            String value = uidField.getText().toString().trim();
            if (value.isEmpty()) {
                note.setTextColor(ERROR);
                note.setText("Enter a valid Player UID first.");
                return;
            }
            send.setEnabled(false);
            send.setText("Sending…");
            io.execute(() -> {
                try {
                    JSONObject r = ApiClient.call("execute/five-player", ApiClient.json("uid", value), "POST");
                    boolean ok = r.optBoolean("ok");
                    String msg = ok ? "Accepted by API" : ApiClient.error(r);
                    String now = new SimpleDateFormat("hh:mm a", Locale.getDefault()).format(new Date());
                    fiveHistory.add(0, new String[]{value, ok ? "OK" : "ERR", msg, now});
                    runOnUiThread(() -> {
                        send.setEnabled(true);
                        send.setText("Send group request");
                        renderFiveHistory(histHost);
                        if (ok) {
                            PremiumDialog.show(this, "Request accepted",
                                    "The 5 Player Group request for UID " + value + " was accepted.", "Done", null, null, null);
                        } else {
                            PremiumDialog.show(this, "Request not completed", msg, "OK", null, null, null);
                        }
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> {
                        send.setEnabled(true);
                        send.setText("Send group request");
                        PremiumToast.show(this, "Network error", PremiumToast.ERROR);
                    });
                }
            });
        });
    }

    private void renderFiveHistory(LinearLayout host) {
        host.removeAllViews();
        if (fiveHistory.isEmpty()) {
            host.addView(txt("Requests sent in this session appear here.", 12, MUTED, false));
            return;
        }
        LinearLayout box = card(4);
        for (int i = 0; i < Math.min(fiveHistory.size(), 6); i++) {
            String[] entry = fiveHistory.get(i);
            if (i > 0) box.addView(hairline(), lp(-1, 1));
            LinearLayout r = row();
            r.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout l = col();
            l.addView(mono("UID " + entry[0], 13, INK, true));
            l.addView(txt(entry[2] + " · " + entry[3], 10.5f, MUTED, false));
            r.addView(l, new LinearLayout.LayoutParams(0, -2, 1f));
            boolean ok = "OK".equals(entry[1]);
            r.addView(badge(ok ? "OK" : "FAIL", ok ? SUCCESS : ERROR, ok ? SUCCESS_BG : ERROR_BG));
            box.addView(r);
        }
        host.addView(box);
    }

    // ─── SCREEN 5: PREMIUM (Brushed Metal VIP Pass + Plan Selector) ───
    private void showPremium() {
        page = 3;
        buildShell(true, "Member Pass", true);

        // Brushed Metal VIP Pass Card
        LinearLayout pass = col();
        pass.setPadding(dp(22), dp(22), dp(22), dp(22));
        GradientDrawable passBg = grad(0xFF13100A, 0xFF060709, 0xFF0F0D09, 24);
        passBg.setStroke(dp(1), GOLD_RING);
        pass.setBackground(passBg);

        LinearLayout pTop = row();
        pTop.addView(txt("NANO MOTE PASS", 10.5f, GOLD, true), new LinearLayout.LayoutParams(0, -2, 1f));
        pTop.addView(badge(access.optBoolean("allowed") ? "ACTIVE" : "LOCKED",
                access.optBoolean("allowed") ? SUCCESS : GOLD,
                access.optBoolean("allowed") ? SUCCESS_BG : GOLD_SOFT));
        pass.addView(pTop);
        gap(pass, 18);
        pass.addView(txt("Play without limits.", 26, INK, true));
        gap(pass, 6);
        pass.addView(txt("Full emote deck, 4-UID sync & one-tap floating overlay.", 12.5f, SECONDARY, false));
        gap(pass, 16);
        pass.addView(hairline(), lp(-1, 1));
        gap(pass, 12);
        String[] perks = {"Unlimited emote execution", "Up to 4 synchronized player UIDs", "Instant activation after checkout"};
        for (String pk : perks) {
            LinearLayout pr = row();
            pr.addView(txt("—", 12, GOLD, true));
            hGap(pr, 8);
            pr.addView(txt(pk, 12, INK, false));
            pass.addView(pr);
            gap(pass, 5);
        }
        content.addView(pass);

        gap(content, 20);
        LinearLayout pHead = row();
        pHead.addView(txt("Available plans", 16, INK, true), new LinearLayout.LayoutParams(0, -2, 1f));
        TextView refPlans = txt("Refresh", 12, GOLD, true);
        refPlans.setOnClickListener(v -> fetchPlans());
        pHead.addView(refPlans);
        content.addView(pHead);
        gap(content, 10);

        if (paymentPending) {
            LinearLayout pend = card(14);
            pend.setBackground(bordered(SURFACE, GOLD_RING, 16));
            LinearLayout pr = row();
            pr.addView(txt("Verifying recent payment…", 13, INK, true), new LinearLayout.LayoutParams(0, -2, 1f));
            TextView chk = txt("Check now", 11.5f, GOLD, true);
            chk.setPadding(dp(12), dp(6), dp(12), dp(6));
            chk.setBackground(fill(GOLD_SOFT, 8));
            chk.setOnClickListener(v -> checkPaymentStatus());
            pr.addView(chk);
            pend.addView(pr);
            content.addView(pend);
            gap(content, 10);
        }

        LinearLayout list = col();
        list.setTag("plans_list");
        content.addView(list);
        if (plans.length() > 0) renderPlans(list);
        else list.addView(txt("Loading plans…", 12.5f, MUTED, false));
        fetchPlans();
    }

    private void fetchPlans() {
        io.execute(() -> {
            try {
                JSONObject r = ApiClient.call("plans", null, "GET");
                JSONArray a = r.optJSONArray("plans");
                plans = a == null ? new JSONArray() : a;
                runOnUiThread(() -> {
                    markSynced();
                    if (page == 3) {
                        LinearLayout list = content.findViewWithTag("plans_list");
                        if (list != null) renderPlans(list);
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> PremiumToast.show(this, "Could not load plans.", PremiumToast.ERROR));
            }
        });
    }

    private void renderPlans(LinearLayout list) {
        list.removeAllViews();
        if (plans.length() == 0) {
            list.addView(txt("No active plans available right now.", 13, MUTED, false));
            return;
        }
        for (int i = 0; i < plans.length(); i++) {
            JSONObject p = plans.optJSONObject(i);
            if (p == null) continue;
            final int id = p.optInt("id");
            String name = p.optString("name", "Premium");
            String days = p.optString("duration_days", "30");
            String price = "৳" + money.format(p.optDouble("price_bdt", 0));

            LinearLayout c = card(18);
            LinearLayout top = row();
            LinearLayout meta = col();
            meta.addView(txt(name, 17, INK, true));
            meta.addView(txt(days + " days full access", 11.5f, MUTED, false));
            top.addView(meta, new LinearLayout.LayoutParams(0, -2, 1f));
            top.addView(mono(price, 26, GOLD, true));
            c.addView(top);
            gap(c, 16);
            Button buy = primaryBtn("Continue to checkout");
            buy.setOnClickListener(v -> promptPaymentMobile(id));
            c.addView(buy, lp(-1, 48));
            list.addView(c, new LinearLayout.LayoutParams(-1, -2));
            gap(list, 12);
        }
    }

    private void promptPaymentMobile(int planId) {
        EditText phone = inputField("01XXXXXXXXX", user.optString("mobile_number", ""), InputType.TYPE_CLASS_PHONE);
        LinearLayout box = col();
        box.setPadding(dp(18), dp(14), dp(18), dp(8));
        box.addView(txt("Enter Bangladesh mobile number for checkout.", 12.5f, SECONDARY, false));
        gap(box, 10);
        box.addView(phone, lp(-1, 50));

        AlertDialog d = new AlertDialog.Builder(this)
                .setTitle("Payment details")
                .setView(box)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Continue", null)
                .create();
        d.setOnShowListener(v -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(btn -> {
            String mobile = phone.getText().toString().replaceAll("[\\s-]", "").trim();
            if (!mobile.matches("^(?:\\+?8801|01)[3-9][0-9]{8}$")) {
                phone.setError("Enter a valid Bangladesh mobile number");
                return;
            }
            d.dismiss();
            createPayment(planId, mobile);
        }));
        d.show();
    }

    private void createPayment(int planId, String mobile) {
        if (busy) return;
        busy = true;
        io.execute(() -> {
            try {
                JSONObject payload = ApiClient.json(
                        "plan_id", String.valueOf(planId),
                        "full_name", user.optString("name", "NANO MOTE User"),
                        "email_address", user.optString("email", ""),
                        "mobile_number", mobile
                );
                JSONObject r = ApiClient.call("profess0rpay-create.php", payload, "POST");
                busy = false;
                if (r.optBoolean("status") && r.optString("checkout_url", "").startsWith("https://")) {
                    final String url = r.optString("checkout_url");
                    runOnUiThread(() -> {
                        paymentPending = true;
                        getSharedPreferences(PREF_PAY, MODE_PRIVATE).edit().putBoolean("pending", true).apply();
                        PremiumDialog.show(this, "Complete payment",
                                "Open the secure checkout page. Return here after payment and your pass will activate.",
                                "Open checkout", () -> {
                                    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                    startActivity(intent);
                                }, "Cancel", null);
                    });
                } else {
                    String err = ApiClient.error(r);
                    runOnUiThread(() -> PremiumDialog.show(this, "Checkout failed", err, "OK", null, null, null));
                }
            } catch (Exception e) {
                busy = false;
                runOnUiThread(() -> PremiumDialog.show(this, "Connection error",
                        e.getMessage() == null ? "Please try again." : e.getMessage(), "OK", null, null, null));
            }
        });
    }

    private void startPaymentAutoCheck() {
        if (!paymentPending || paymentCheckRunning) return;
        paymentCheckRunning = true;
        paymentPollAttempts = 0;
        checkPaymentStatus();
    }

    private void checkPaymentStatus() {
        if (!paymentPending) { paymentCheckRunning = false; return; }
        paymentPollAttempts++;
        io.execute(() -> {
            try {
                JSONObject r = ApiClient.call("me", null, "GET");
                if (r.optBoolean("ok")) {
                    JSONObject na = r.optJSONObject("access");
                    if (na != null) access = na;
                    String type = access.optString("type", "trial");
                    boolean paid = access.optBoolean("allowed")
                            && !type.equalsIgnoreCase("trial")
                            && !type.equalsIgnoreCase("none");
                    runOnUiThread(() -> {
                        if (paid) {
                            paymentPending = false;
                            paymentCheckRunning = false;
                            getSharedPreferences(PREF_PAY, MODE_PRIVATE).edit().putBoolean("pending", false).apply();
                            toast("Payment confirmed! Pass activated.");
                            showHome();
                        } else if (paymentPollAttempts < 30) {
                            if (paymentPollRunnable != null) mainHandler.removeCallbacks(paymentPollRunnable);
                            paymentPollRunnable = this::checkPaymentStatus;
                            mainHandler.postDelayed(paymentPollRunnable, 5000);
                        } else {
                            paymentCheckRunning = false;
                        }
                    });
                }
            } catch (Exception ignored) {
                paymentCheckRunning = false;
            }
        });
    }

    // ─── SCREEN 6: ACCOUNT (Compact Profile + Hairline Settings Table) ─
    private void showAccount() {
        page = 4;
        buildShell(true, "Account", true);

        // Compact profile row (NOT a bulky card hero!)
        LinearLayout profile = card(16);
        LinearLayout pr = row();
        TextView av = txt(initials(user.optString("name", "NM")), 19, GOLD_INK, true);
        av.setGravity(Gravity.CENTER);
        av.setBackground(goldGrad(16));
        pr.addView(av, lp(56, 56));
        hGap(pr, 14);
        LinearLayout pm = col();
        pm.addView(txt(user.optString("name", "Player"), 18, INK, true));
        gap(pm, 2);
        pm.addView(txt(user.optString("email", ""), 12, SECONDARY, false));
        gap(pm, 6);
        pm.addView(badge(user.optString("status", "active").toUpperCase(Locale.ROOT), SUCCESS, SUCCESS_BG));
        pr.addView(pm, new LinearLayout.LayoutParams(0, -2, 1f));
        profile.addView(pr);
        content.addView(profile);

        gap(content, 16);
        content.addView(txt("Preferences", 13.5f, MUTED, true));
        gap(content, 8);

        // Clean grouped settings list separated by 1dp hairlines
        LinearLayout list = card(0);
        list.addView(settingsRow(R.drawable.ic_nm_overlay, "Floating emote panel", "One-tap image play over games", GOLD, v -> enableOverlay()));
        list.addView(hairline(), lp(-1, 1));
        list.addView(settingsRow(R.drawable.ic_nm_plans, "Member pass & plans", accessShortLabel(), GOLD, v -> navigate(3)));
        list.addView(hairline(), lp(-1, 1));
        list.addView(settingsRow(R.drawable.ic_nm_refresh, "Refresh account & catalog", "Sync latest status and emotes", INK, v -> {
            verifySession(false);
            emotes = new JSONArray();
            toast("Refreshing account & emote cache…");
        }));
        list.addView(hairline(), lp(-1, 1));
        list.addView(settingsRow(R.drawable.ic_nm_account, "Sign out", "End this session securely", ERROR, v -> logout()));
        content.addView(list);

        gap(content, 24);
        TextView ver = txt("NANO MOTE · Black Edition 2.1", 11, MUTED, false);
        ver.setGravity(Gravity.CENTER);
        content.addView(ver, lp(-1, -2));
    }

    private LinearLayout settingsRow(int iconRes, String title, String subtitle, int titleColor, View.OnClickListener click) {
        LinearLayout r = row();
        r.setPadding(dp(16), dp(15), dp(14), dp(15));
        FrameLayout ic = new FrameLayout(this);
        ic.setBackground(fill(ELEVATED, 10));
        ic.addView(icon(iconRes, titleColor == ERROR ? ERROR : GOLD, 17), new FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER));
        r.addView(ic, lp(38, 38));
        hGap(r, 12);
        LinearLayout m = col();
        m.addView(txt(title, 14, titleColor, true));
        gap(m, 2);
        m.addView(txt(subtitle, 11, MUTED, false));
        r.addView(m, new LinearLayout.LayoutParams(0, -2, 1f));
        r.addView(icon(R.drawable.ic_nm_chevron, MUTED, 16));
        r.setOnClickListener(click);
        return r;
    }

    private void enableOverlay() {
        saveOverlayPrefs();
        if (!Settings.canDrawOverlays(this)) {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
            toast("Allow Display over other apps, then tap Floating Bar again.");
            return;
        }
        ContextCompat.startForegroundService(this, new Intent(this, OverlayService.class));
        PremiumToast.show(this, "Floating panel active! Tap any image to play.", PremiumToast.SUCCESS);
    }

    private void logout() {
        io.execute(() -> {
            try { ApiClient.call("logout", new JSONObject(), "POST"); } catch (Exception ignored) {}
            SessionStore.clear(this);
            ApiClient.setToken("");
            user = new JSONObject();
            access = new JSONObject();
            runOnUiThread(() -> { authMode = "login"; showAuth(); });
        });
    }

    private static class SimpleWatcher implements TextWatcher {
        interface OnChange { void apply(String value); }
        private final OnChange cb;
        SimpleWatcher(OnChange cb) { this.cb = cb; }
        @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
        @Override public void onTextChanged(CharSequence s, int st, int b, int c) { cb.apply(s.toString()); }
        @Override public void afterTextChanged(Editable e) {}
    }
}
