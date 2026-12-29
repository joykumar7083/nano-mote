package com.yuta.nanomote;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.DisplayMetrics;
import android.util.LruCache;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashSet;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * NANO MOTE 2.1 — Pure Black OLED Floating Overlay
 * Fixes:
 *   - Compact 42dp draggable bubble
 *   - Single inner ScrollView (no nested ScrollView touch conflicts!)
 *   - Renders ALL emotes (no 90 cap) with 4 columns in landscape / 3 in portrait
 *   - Real-time SharedPreferences persistence (Team Code & UIDs NEVER wipe on tab switch)
 *   - Built-in 5 Player Group tab
 *   - One-tap emote image play
 */
public class OverlayService extends Service {
    private static final String PREF_NAME = "nano_overlay_prefs";

    private static final int PURE_BLACK  = 0xFF000000;
    private static final int SURFACE     = 0xFF08090C;
    private static final int ELEVATED    = 0xFF111318;
    private static final int FIELD       = 0xFF161820;
    private static final int BORDER      = 0x22FFFFFF;
    private static final int BORDER_HI   = 0x38FFFFFF;
    private static final int INK         = 0xFFF6F4EF;
    private static final int SECONDARY   = 0xFFA6A39B;
    private static final int MUTED       = 0xFF706D67;
    private static final int GOLD        = 0xFFD6B26E;
    private static final int GOLD_LIGHT  = 0xFFE8CE95;
    private static final int GOLD_DEEP   = 0xFFB08A45;
    private static final int GOLD_SOFT   = 0x24D6B26E;
    private static final int GOLD_INK    = 0xFF000000;
    private static final int DANGER      = 0xFFE36464;
    private static final int DANGER_SOFT = 0x22E36464;
    private static final int SUCCESS     = 0xFF34B87E;

    // 0 = Emotes, 1 = 5 Player, 2 = Setup
    private int activeTab = 0;

    private WindowManager wm;
    private View bubble;
    private View panel;
    private boolean expanded = false;
    private boolean loadingEmotes = false;
    private boolean executing = false;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newFixedThreadPool(4);
    private final LruCache<String, Bitmap> imageCache = new LruCache<>(80);

    private JSONArray emotes = new JSONArray();
    private String lastEmoteId = "";
    private String searchQuery = "";

    private String savedTeamCode = "";
    private String savedUid1 = "";
    private String savedUid2 = "";
    private String savedUid3 = "";
    private String savedUid4 = "";
    private String savedFiveUid = "";

    private TextView statusTextRef;
    private TextView targetSubtitleRef;

    private int dp(float n) {
        return Math.round(n * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable bg(int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private GradientDrawable strokeBg(int fill, int stroke, float strokeDp, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(radiusDp));
        d.setStroke(Math.max(1, dp(strokeDp)), stroke);
        return d;
    }

    private GradientDrawable goldGrad(float radiusDp) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{GOLD_LIGHT, GOLD, GOLD_DEEP}
        );
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private void loadPrefs() {
        SharedPreferences sp = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        savedTeamCode = sp.getString("teamcode", savedTeamCode);
        savedUid1 = sp.getString("uid1", savedUid1);
        savedUid2 = sp.getString("uid2", savedUid2);
        savedUid3 = sp.getString("uid3", savedUid3);
        savedUid4 = sp.getString("uid4", savedUid4);
        savedFiveUid = sp.getString("five_uid", savedFiveUid.isEmpty() ? savedUid1 : savedFiveUid);
    }

    private void savePrefs() {
        getSharedPreferences(PREF_NAME, MODE_PRIVATE).edit()
                .putString("teamcode", savedTeamCode)
                .putString("uid1", savedUid1)
                .putString("uid2", savedUid2)
                .putString("uid3", savedUid3)
                .putString("uid4", savedUid4)
                .putString("five_uid", savedFiveUid)
                .apply();
        if (targetSubtitleRef != null) {
            targetSubtitleRef.setText(targetSummary());
        }
    }

    private String targetSummary() {
        if (savedTeamCode.trim().isEmpty() || savedUid1.trim().isEmpty()) {
            return "Set Team & UID in Setup tab";
        }
        return "Team " + savedTeamCode.trim() + "  ·  UID " + savedUid1.trim();
    }

    private WindowManager.LayoutParams params(int w, int h, int flags) {
        int type = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        return new WindowManager.LayoutParams(w, h, type, flags, PixelFormat.TRANSLUCENT);
    }

    private Notification notification() {
        String id = "nano_mote_overlay";
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(
                    id, "NANO MOTE floating control", NotificationManager.IMPORTANCE_LOW);
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(ch);
        }
        return new Notification.Builder(this, id)
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .setContentTitle("NANO MOTE overlay active")
                .setContentText("Tap the small N button for emotes & 5-player controls.")
                .setOngoing(true)
                .build();
    }

    @Override
    public void onCreate() {
        super.onCreate();
        startForeground(45, notification());
        loadPrefs();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);

        // Compact 42dp pure-black bubble with thin champagne gold border
        int size = dp(42);
        TextView b = new TextView(this);
        b.setText("N");
        b.setTextSize(15);
        b.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        b.setTextColor(GOLD);
        b.setGravity(Gravity.CENTER);
        b.setBackground(strokeBg(0xF0000000, GOLD, 1.5f, 21));
        b.setElevation(dp(8));
        bubble = b;

        final WindowManager.LayoutParams p = params(
                size, size, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        p.gravity = Gravity.TOP | Gravity.END;
        p.x = dp(10);
        p.y = dp(120);
        wm.addView(b, p);

        b.setOnTouchListener(new View.OnTouchListener() {
            float sx, sy;
            int ox, oy;
            boolean moved;
            long down;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    sx = e.getRawX();
                    sy = e.getRawY();
                    ox = p.x;
                    oy = p.y;
                    moved = false;
                    down = System.currentTimeMillis();
                    return true;
                }
                if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    float dx = e.getRawX() - sx;
                    float dy = e.getRawY() - sy;
                    if (Math.abs(dx) > dp(4) || Math.abs(dy) > dp(4)) moved = true;
                    DisplayMetrics dm = getResources().getDisplayMetrics();
                    int maxX = Math.max(0, dm.widthPixels - size);
                    int maxY = Math.max(0, dm.heightPixels - size);
                    p.x = Math.max(0, Math.min(ox - (int) dx, maxX));
                    p.y = Math.max(0, Math.min(oy + (int) dy, maxY));
                    wm.updateViewLayout(b, p);
                    return true;
                }
                if (e.getAction() == MotionEvent.ACTION_UP) {
                    if (!moved) {
                        if (System.currentTimeMillis() - down > 650) {
                            Toast.makeText(OverlayService.this, "Floating control turned off", Toast.LENGTH_SHORT).show();
                            stopSelf();
                        } else {
                            togglePanel();
                        }
                    }
                    return true;
                }
                return true;
            }
        });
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

    private EditText input(String hint, String value, boolean numeric) {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setHint(hint);
        e.setText(value);
        e.setTextSize(12.5f);
        e.setTextColor(INK);
        e.setHintTextColor(MUTED);
        e.setPadding(dp(12), 0, dp(12), 0);
        e.setBackground(strokeBg(FIELD, BORDER, 1, 11));
        e.setMinimumHeight(dp(40));
        if (numeric) e.setInputType(InputType.TYPE_CLASS_NUMBER);
        return e;
    }

    private void watchSave(EditText e, final int slot) {
        e.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {
                String v = s.toString();
                if (slot == 0) savedTeamCode = v;
                else if (slot == 1) savedUid1 = v;
                else if (slot == 2) savedUid2 = v;
                else if (slot == 3) savedUid3 = v;
                else if (slot == 4) savedUid4 = v;
                else if (slot == 5) savedFiveUid = v;
                savePrefs();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    private void togglePanel() {
        if (expanded) {
            removePanel();
            return;
        }
        loadPrefs();
        buildPanel();
    }

    private void removePanel() {
        try {
            if (panel != null) wm.removeView(panel);
        } catch (Exception ignored) {
        }
        panel = null;
        statusTextRef = null;
        targetSubtitleRef = null;
        expanded = false;
    }

    private void setStatus(String msg, int color) {
        if (statusTextRef != null) {
            statusTextRef.setTextColor(color);
            statusTextRef.setText(msg);
        }
    }

    private void loadThumb(final ImageView target, final String url) {
        target.setTag(url);
        if (url == null || url.isEmpty()) {
            target.setImageDrawable(null);
            return;
        }
        Bitmap cached = imageCache.get(url);
        if (cached != null) {
            target.setImageBitmap(cached);
            return;
        }
        target.setImageDrawable(null);
        io.execute(() -> {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(10000);
                conn.setDoInput(true);
                conn.connect();
                try (InputStream is = conn.getInputStream()) {
                    Bitmap bmp = BitmapFactory.decodeStream(is);
                    if (bmp != null) {
                        imageCache.put(url, bmp);
                        main.post(() -> {
                            if (url.equals(target.getTag())) {
                                target.setImageBitmap(bmp);
                            }
                        });
                    }
                }
            } catch (Exception ignored) {
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    private void fetchEmotes(final LinearLayout gridHost, final int cols, final boolean force) {
        if (loadingEmotes) return;
        if (!force && emotes.length() > 0) {
            renderGrid(gridHost, cols);
            return;
        }
        loadingEmotes = true;
        setStatus("Loading all emotes…", SECONDARY);
        io.execute(() -> {
            JSONArray combined = new JSONArray();
            HashSet<String> seen = new HashSet<>();
            String err = "";
            try {
                ApiClient.setToken(SessionStore.read(this));
                for (int page = 1; page <= 40; page++) {
                    JSONObject res = ApiClient.call("emotes.php?page=" + page, null, "GET");
                    if (!res.optBoolean("ok")) {
                        if (page == 1) err = ApiClient.error(res);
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
                        if (seen.add(key)) {
                            combined.put(item);
                            added++;
                        }
                    }
                    if (added == 0) break;
                }
            } catch (Exception ex) {
                err = ex.getMessage() == null ? "Network error" : ex.getMessage();
            }
            final JSONArray finalList = combined;
            final String finalErr = err;
            main.post(() -> {
                loadingEmotes = false;
                if (finalList.length() > 0) {
                    emotes = finalList;
                    setStatus(emotes.length() + " emotes · Tap any image to play", SECONDARY);
                    if (expanded && activeTab == 0) renderGrid(gridHost, cols);
                } else {
                    setStatus(finalErr.isEmpty() ? "No emotes returned." : finalErr, DANGER);
                }
            });
        });
    }

    private void executeEmoteNow(final String emoteId, final String emoteName) {
        if (savedTeamCode.trim().isEmpty() || savedUid1.trim().isEmpty()) {
            activeTab = 2;
            removePanel();
            buildPanel();
            Toast.makeText(this, "Enter Team Code & UID 1 first", Toast.LENGTH_SHORT).show();
            return;
        }
        if (executing) return;
        executing = true;
        lastEmoteId = emoteId;
        setStatus("Playing " + emoteName + "…", GOLD);

        io.execute(() -> {
            try {
                ApiClient.setToken(SessionStore.read(this));
                JSONObject payload = ApiClient.json(
                        "teamcode", savedTeamCode.trim(),
                        "emoteid", emoteId,
                        "uid1", savedUid1.trim(),
                        "uid2", savedUid2.trim(),
                        "uid3", savedUid3.trim(),
                        "uid4", savedUid4.trim()
                );
                JSONObject result = ApiClient.call("execute/emote", payload, "POST");
                main.post(() -> {
                    executing = false;
                    if (result.optBoolean("ok")) {
                        setStatus("Played: " + emoteName, SUCCESS);
                    } else {
                        setStatus(ApiClient.error(result), DANGER);
                    }
                });
            } catch (Exception ex) {
                main.post(() -> {
                    executing = false;
                    setStatus(ex.getMessage() == null ? "Network error" : ex.getMessage(), DANGER);
                });
            }
        });
    }

    private void sendFivePlayerNow(final String uid, final Button btn) {
        String clean = uid == null ? "" : uid.trim();
        if (clean.isEmpty()) {
            setStatus("Enter a Player UID for 5-player request.", DANGER);
            return;
        }
        if (executing) return;
        executing = true;
        savedFiveUid = clean;
        savePrefs();
        btn.setEnabled(false);
        btn.setText("Sending…");
        setStatus("Sending 5-player request…", GOLD);

        io.execute(() -> {
            try {
                ApiClient.setToken(SessionStore.read(this));
                JSONObject res = ApiClient.call("execute/five-player", ApiClient.json("uid", clean), "POST");
                main.post(() -> {
                    executing = false;
                    btn.setEnabled(true);
                    btn.setText("Send 5 player request");
                    if (res.optBoolean("ok")) {
                        setStatus("5-player accepted: " + clean, SUCCESS);
                    } else {
                        setStatus(ApiClient.error(res), DANGER);
                    }
                });
            } catch (Exception ex) {
                main.post(() -> {
                    executing = false;
                    btn.setEnabled(true);
                    btn.setText("Send 5 player request");
                    setStatus(ex.getMessage() == null ? "Network error" : ex.getMessage(), DANGER);
                });
            }
        });
    }

    private void renderGrid(final LinearLayout gridHost, final int cols) {
        if (gridHost == null) return;
        gridHost.removeAllViews();
        String q = searchQuery == null ? "" : searchQuery.trim().toLowerCase(Locale.ROOT);

        LinearLayout row = null;
        int col = 0;
        int shown = 0;

        for (int i = 0; i < emotes.length(); i++) {
            JSONObject item = emotes.optJSONObject(i);
            if (item == null) continue;
            final String id = item.optString("id", item.optString("itemID", ""));
            final String name = item.optString("description", item.optString("name", "Emote " + id));
            final String img = item.optString("img", "");

            if (!q.isEmpty()) {
                String hay = (name + " " + id).toLowerCase(Locale.ROOT);
                if (!hay.contains(q)) continue;
            }

            if (col == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
                rlp.bottomMargin = dp(6);
                gridHost.addView(row, rlp);
            }

            boolean isSelected = id.equals(lastEmoteId);
            LinearLayout tile = new LinearLayout(this);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER_HORIZONTAL);
            tile.setPadding(dp(4), dp(4), dp(4), dp(5));
            tile.setBackground(strokeBg(isSelected ? GOLD_SOFT : SURFACE, isSelected ? GOLD : BORDER, 1, 10));

            ImageView thumb = new ImageView(this);
            thumb.setScaleType(ImageView.ScaleType.FIT_CENTER);
            thumb.setBackground(bg(ELEVATED, 7));
            thumb.setPadding(dp(2), dp(2), dp(2), dp(2));
            tile.addView(thumb, new LinearLayout.LayoutParams(-1, cols >= 4 ? dp(52) : dp(62)));
            loadThumb(thumb, img);

            TextView label = txt(name, 9f, INK, true);
            label.setMaxLines(1);
            label.setEllipsize(TextUtils.TruncateAt.END);
            label.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-1, -2);
            llp.topMargin = dp(3);
            tile.addView(label, llp);

            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (col < cols - 1) tlp.rightMargin = dp(6);
            row.addView(tile, tlp);

            tile.setOnClickListener(v -> {
                v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(75).withEndAction(() ->
                        v.animate().scaleX(1f).scaleY(1f).setDuration(90).start()).start();
                executeEmoteNow(id, name);
            });

            col = (col + 1) % cols;
            shown++;
        }

        if (row != null && col > 0) {
            while (col < cols) {
                LinearLayout.LayoutParams filler = new LinearLayout.LayoutParams(0, 1, 1f);
                if (col < cols - 1) filler.rightMargin = dp(6);
                row.addView(new View(this), filler);
                col++;
            }
        }

        if (shown == 0) {
            TextView empty = txt("No matching emotes. Tap ↻ to reload.", 11.5f, MUTED, false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(12), dp(20), dp(12), dp(20));
            gridHost.addView(empty, new LinearLayout.LayoutParams(-1, -2));
        } else {
            setStatus(shown + " emotes · Scroll & tap to play", SECONDARY);
        }
    }

    private void buildPanel() {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        final boolean landscape = dm.widthPixels > dm.heightPixels;
        final int cols = landscape ? 4 : 3;

        int width = Math.min(dm.widthPixels - dp(28), landscape ? dp(520) : dp(390));
        int height = Math.min(dm.heightPixels - dp(24), landscape ? dp(330) : dp(540));

        // SINGLE outer LinearLayout — FIXED header, tabs, footer + ONE scrollable middle body!
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(strokeBg(PURE_BLACK, BORDER_HI, 1, 20));
        card.setPadding(dp(12), dp(10), dp(12), dp(10));

        // ── Fixed Header ──
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.VERTICAL);
        brand.addView(txt("NANO MOTE", 14.5f, INK, true));
        targetSubtitleRef = txt(targetSummary(), 9.5f, savedTeamCode.isEmpty() ? MUTED : GOLD, false);
        brand.addView(targetSubtitleRef);
        header.addView(brand, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView refreshBtn = txt("↻", 16, GOLD, true);
        refreshBtn.setGravity(Gravity.CENTER);
        refreshBtn.setBackground(strokeBg(ELEVATED, BORDER, 1, 9));
        LinearLayout.LayoutParams reflp = new LinearLayout.LayoutParams(dp(32), dp(32));
        reflp.rightMargin = dp(6);
        header.addView(refreshBtn, reflp);

        TextView closeBtn = txt("×", 20, SECONDARY, false);
        closeBtn.setGravity(Gravity.CENTER);
        closeBtn.setBackground(bg(ELEVATED, 9));
        header.addView(closeBtn, new LinearLayout.LayoutParams(dp(32), dp(32)));
        closeBtn.setOnClickListener(v -> removePanel());
        card.addView(header);

        // ── Fixed 3-Tab Segmented Switch: Emotes | 5 Player | Setup ──
        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setPadding(dp(3), dp(3), dp(3), dp(3));
        tabs.setBackground(bg(SURFACE, 10));
        LinearLayout.LayoutParams tabslp = new LinearLayout.LayoutParams(-1, dp(34));
        tabslp.topMargin = dp(8);
        card.addView(tabs, tabslp);

        String[] tabNames = {"Emotes", "5 Player", "Setup"};
        for (int i = 0; i < 3; i++) {
            final int ti = i;
            boolean on = (activeTab == i);
            TextView t = txt(tabNames[i], 11f, on ? GOLD : MUTED, on);
            t.setGravity(Gravity.CENTER);
            if (on) t.setBackground(bg(ELEVATED, 8));
            t.setOnClickListener(v -> {
                activeTab = ti;
                removePanel();
                buildPanel();
            });
            tabs.addView(t, new LinearLayout.LayoutParams(0, -1, 1f));
        }

        // ── Middle Scrollable Area (weight = 1 — ONLY ScrollView!) ──
        final LinearLayout gridHost = new LinearLayout(this);
        gridHost.setOrientation(LinearLayout.VERTICAL);

        if (activeTab == 0) {
            EditText search = input("Search emote name or ID", searchQuery, false);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, dp(36));
            slp.topMargin = dp(8);
            slp.bottomMargin = dp(7);
            card.addView(search, slp);

            ScrollView scroll = new ScrollView(this);
            scroll.setFillViewport(false);
            scroll.setVerticalScrollBarEnabled(true);
            scroll.addView(gridHost);
            card.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

            search.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
                @Override public void onTextChanged(CharSequence s, int st, int b, int c) {
                    searchQuery = s.toString();
                    renderGrid(gridHost, cols);
                }
                @Override public void afterTextChanged(Editable e) {}
            });

            fetchEmotes(gridHost, cols, false);
        } else if (activeTab == 1) {
            ScrollView scroll = new ScrollView(this);
            scroll.setFillViewport(true);
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(0, dp(10), 0, dp(8));

            box.addView(txt("5 Player Group Request", 13.5f, INK, true));
            TextView helper = txt("Enter one Player UID to send a 5-player request over the game.", 11, SECONDARY, false);
            LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, -2);
            hlp.topMargin = dp(4);
            hlp.bottomMargin = dp(10);
            box.addView(helper, hlp);

            EditText fiveField = input("Enter Player UID", savedFiveUid, true);
            fiveField.setTextSize(15);
            fiveField.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
            watchSave(fiveField, 5);
            box.addView(fiveField, new LinearLayout.LayoutParams(-1, dp(46)));

            Button sendFive = new Button(this);
            sendFive.setText("Send 5 player request");
            sendFive.setAllCaps(false);
            sendFive.setTextColor(GOLD_INK);
            sendFive.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            sendFive.setBackground(goldGrad(11));
            sendFive.setStateListAnimator(null);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, dp(44));
            blp.topMargin = dp(10);
            box.addView(sendFive, blp);
            sendFive.setOnClickListener(v -> sendFivePlayerNow(fiveField.getText().toString(), sendFive));

            scroll.addView(box);
            card.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        } else {
            ScrollView scroll = new ScrollView(this);
            scroll.setFillViewport(true);
            LinearLayout form = new LinearLayout(this);
            form.setOrientation(LinearLayout.VERTICAL);
            form.setPadding(0, dp(8), 0, dp(8));

            EditText tc = input("Team Code", savedTeamCode, false);
            EditText u1 = input("Player UID 1 (required)", savedUid1, true);
            EditText u2 = input("Player UID 2 (optional)", savedUid2, true);
            EditText u3 = input("Player UID 3 (optional)", savedUid3, true);
            EditText u4 = input("Player UID 4 (optional)", savedUid4, true);
            watchSave(tc, 0);
            watchSave(u1, 1);
            watchSave(u2, 2);
            watchSave(u3, 3);
            watchSave(u4, 4);

            EditText[] fields = {tc, u1, u2, u3, u4};
            for (EditText f : fields) {
                LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(-1, dp(40));
                flp.bottomMargin = dp(7);
                form.addView(f, flp);
            }

            TextView savedHint = txt("Auto-saved as you type. Switch to Emotes tab anytime.", 10.5f, SUCCESS, false);
            form.addView(savedHint);

            scroll.addView(form);
            card.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        }

        // ── Fixed Footer ──
        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams footLp = new LinearLayout.LayoutParams(-1, dp(36));
        footLp.topMargin = dp(8);
        card.addView(footer, footLp);

        statusTextRef = txt(
                activeTab == 0 ? "Tap any emote image to play" : "Changes auto-save automatically",
                10.5f, SECONDARY, false);
        statusTextRef.setSingleLine(true);
        statusTextRef.setEllipsize(TextUtils.TruncateAt.END);
        footer.addView(statusTextRef, new LinearLayout.LayoutParams(0, -2, 1f));

        Button off = new Button(this);
        off.setText("Off");
        off.setAllCaps(false);
        off.setTextSize(11);
        off.setTextColor(DANGER);
        off.setPadding(0, 0, 0, 0);
        off.setBackground(strokeBg(DANGER_SOFT, 0x44E36464, 1, 9));
        off.setStateListAnimator(null);
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(dp(50), dp(30));
        olp.leftMargin = dp(8);
        footer.addView(off, olp);
        off.setOnClickListener(v -> stopSelf());

        refreshBtn.setOnClickListener(v -> {
            if (activeTab == 0) {
                fetchEmotes(gridHost, cols, true);
            } else {
                activeTab = 0;
                removePanel();
                buildPanel();
            }
        });

        panel = card;
        WindowManager.LayoutParams p = params(width, height, 0);
        p.gravity = Gravity.CENTER;
        p.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN;
        p.flags |= WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
        try {
            wm.addView(panel, p);
            expanded = true;
        } catch (Exception e) {
            panel = null;
            expanded = false;
        }
    }

    @Override
    public int onStartCommand(Intent i, int f, int id) {
        loadPrefs();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        removePanel();
        io.shutdownNow();
        try {
            if (bubble != null) wm.removeView(bubble);
        } catch (Exception ignored) {
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }
}
