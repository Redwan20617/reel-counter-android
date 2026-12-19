package com.reelcounter;

import android.content.Context;
import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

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
        return "{\"on\":" + on + ",\"today\":{" + today + "},\"total\":{" + total + "},\"days\":"
                + days(p.getAll(), 60) + "}";
    }

    /** Daily counts, newest first: [{"d":"2026-12-19","fb":3,"yt":1,...},...]. A new date key starts each day at zero. */
    static String days(Map<String, ?> all, int limit) {
        TreeMap<String, int[]> byDay = new TreeMap<>();
        for (Map.Entry<String, ?> en : all.entrySet()) {
            String[] parts = en.getKey().split(":");
            if (parts.length != 2 || !parts[0].matches("\\d{4}-\\d{2}-\\d{2}") || !(en.getValue() instanceof Integer)) continue;
            for (int i = 0; i < PLATS.length; i++)
                if (PLATS[i].equals(parts[1]))
                    byDay.computeIfAbsent(parts[0], k -> new int[PLATS.length])[i] = (Integer) en.getValue();
        }
        StringBuilder out = new StringBuilder("[");
        for (String d : byDay.descendingKeySet()) {
            if (limit-- == 0) break;
            if (out.length() > 1) out.append(',');
            out.append("{\"d\":\"").append(d).append('"');
            int[] n = byDay.get(d);
            for (int i = 0; i < PLATS.length; i++) out.append(",\"").append(PLATS[i]).append("\":").append(n[i]);
            out.append('}');
        }
        return out.append(']').toString();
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
