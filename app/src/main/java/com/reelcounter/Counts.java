package com.reelcounter;

import android.content.Context;
import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Automatic reel counts per platform, kept as "total:fb" and "2026-12-19:fb" keys. */
final class Counts {
    static final String[] PLATS = {"fb", "yt", "ig", "tt"};

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("auto_counts", Context.MODE_PRIVATE);
    }

    private static String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    static synchronized void add(Context c, String plat) {
        SharedPreferences p = prefs(c);
        String day = today() + ":" + plat, total = "total:" + plat;
        p.edit().putInt(day, p.getInt(day, 0) + 1).putInt(total, p.getInt(total, 0) + 1).apply();
    }

    static int today(Context c, String plat) {
        return prefs(c).getInt(today() + ":" + plat, 0);
    }

    static String json(Context c, boolean on) {
        SharedPreferences p = prefs(c);
        String d = today();
        StringBuilder today = new StringBuilder(), total = new StringBuilder();
        for (String k : PLATS) {
            if (today.length() > 0) { today.append(','); total.append(','); }
            today.append('"').append(k).append("\":").append(p.getInt(d + ":" + k, 0));
            total.append('"').append(k).append("\":").append(p.getInt("total:" + k, 0));
        }
        return "{\"on\":" + on + ",\"today\":{" + today + "},\"total\":{" + total + "}}";
    }

    /** Keeps the last 40 lines of what the service saw, for the diagnostics box in the app. */
    static synchronized void log(Context c, String line) {
        String old = prefs(c).getString("log", "");
        String t = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
        String all = t + " " + line + "\n" + old;
        int cut = 0;
        for (int i = 0; i < 40 && cut >= 0; i++) cut = all.indexOf('\n', cut + 1);
        prefs(c).edit().putString("log", cut > 0 ? all.substring(0, cut + 1) : all).apply();
    }

    static String log(Context c) {
        return prefs(c).getString("log", "");
    }

    static void reset(Context c) {
        prefs(c).edit().clear().apply();
    }
}
