package com.yuta.nanomote;
import android.content.Context;
public final class SessionStore {
    private static final String PREF = "nano_secure_session";
    public static void save(Context c, String token) { c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("token", token).apply(); }
    public static String read(Context c) { return c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("token", ""); }
    public static void clear(Context c) { c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().clear().apply(); }
}
