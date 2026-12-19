package com.reelcounter;

import android.accessibilityservice.AccessibilityService;
import android.os.Build;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;
import java.util.HashMap;
import java.util.Map;

/**
 * Counts a reel each time a full-screen video pager in Facebook, Instagram or YouTube
 * settles on a new item. It reads only scroll positions, never what is on screen.
 * shortcut: heuristic, not an official API; a feed post that fills the whole screen can
 * count as a reel, and an app update can change the views it relies on.
 */
public class ReelService extends AccessibilityService {
    private final Map<String, Integer> lastIndex = new HashMap<>();
    private long lastCount;

    static String platform(String pkg) {
        switch (pkg) {
            case "com.facebook.katana":
            case "com.facebook.lite": return "fb";
            case "com.instagram.android": return "ig";
            case "com.google.android.youtube": return "yt";
            default: return null;
        }
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getPackageName() == null) return;
        String plat = platform(e.getPackageName().toString());
        if (plat == null) return;
        if (e.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            lastIndex.remove(plat); // new screen: start tracking afresh
            return;
        }
        if (e.getEventType() != AccessibilityEvent.TYPE_VIEW_SCROLLED) return;

        int from = e.getFromIndex(), to = e.getToIndex();
        boolean newReel;
        if (from >= 0 && to >= 0) {
            if (from != to) return; // several items visible: a feed, or a swipe still moving
            Integer prev = lastIndex.put(plat, from);
            newReel = prev == null || prev != from;
        } else if (Build.VERSION.SDK_INT >= 28) {
            // No item positions reported: treat a scroll of over half the screen as a swipe.
            int h = getResources().getDisplayMetrics().heightPixels;
            newReel = Math.abs(e.getScrollDeltaY()) > h / 2;
        } else {
            return;
        }
        long now = SystemClock.elapsedRealtime();
        if (!newReel || now - lastCount < 600) return; // one swipe sends several events
        lastCount = now;
        Counts.add(this, plat);
    }

    @Override
    public void onInterrupt() { }
}
