package com.reelcounter;

import android.accessibilityservice.AccessibilityService;
import android.annotation.SuppressLint;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.TextView;
import java.util.HashMap;
import java.util.Map;

/**
 * Counts a reel each time a full-screen video pager in Facebook, Instagram or YouTube
 * settles on a new item, and shows today's count in a floating bubble over that app.
 * It reads only scroll positions and which app is in front, never what is on screen.
 * shortcut: heuristic, not an official API; a feed post that fills the whole screen can
 * count as a reel, and an app update can change the views it relies on.
 */
public class ReelService extends AccessibilityService {
    private final Map<String, Integer> lastIndex = new HashMap<>();
    private long lastCount;
    private WindowManager wm;
    private WindowManager.LayoutParams lp;
    private TextView bubble;

    static String platform(String pkg) {
        switch (pkg) {
            case "com.facebook.katana":
            case "com.facebook.lite": return "fb";
            case "com.instagram.android": return "ig";
            case "com.google.android.youtube": return "yt";
            default: return null;
        }
    }

    private static String name(String plat) {
        return plat.equals("fb") ? "Facebook" : plat.equals("ig") ? "Instagram" : "YouTube";
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getPackageName() == null) return;
        String pkg = e.getPackageName().toString();
        String plat = platform(pkg);

        if (e.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            if (plat != null) {
                lastIndex.remove(plat); // new screen: start tracking afresh
                show(plat);
            } else if (!pkg.equals(getPackageName()) && !pkg.equals("com.android.systemui")
                    && !pkg.contains("inputmethod") && !pkg.contains("keyboard")) {
                // shortcut: guesses "left the app" from the package name; a pop-up from another app also hides it.
                hide();
            }
            return;
        }
        if (plat == null || e.getEventType() != AccessibilityEvent.TYPE_VIEW_SCROLLED) return;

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
        show(plat);
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    @SuppressLint("ClickableViewAccessibility")
    private void show(String plat) {
        if (bubble == null) {
            wm = (WindowManager) getSystemService(WINDOW_SERVICE);
            bubble = new TextView(this);
            bubble.setTextColor(0xFFFFFFFF);
            bubble.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            bubble.setPadding(dp(14), dp(8), dp(14), dp(8));
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0xE6FF4F00);
            bg.setCornerRadius(dp(20));
            bubble.setBackground(bg);
            lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.START;
            lp.x = dp(12);
            lp.y = dp(120);
            // Drag the bubble anywhere so it doesn't cover the app's buttons.
            bubble.setOnTouchListener(new View.OnTouchListener() {
                float sx, sy; int ox, oy;
                @Override public boolean onTouch(View v, MotionEvent m) {
                    if (m.getAction() == MotionEvent.ACTION_DOWN) {
                        sx = m.getRawX(); sy = m.getRawY(); ox = lp.x; oy = lp.y;
                    } else if (m.getAction() == MotionEvent.ACTION_MOVE) {
                        lp.x = ox + (int) (m.getRawX() - sx);
                        lp.y = oy + (int) (m.getRawY() - sy);
                        wm.updateViewLayout(bubble, lp);
                    }
                    return true;
                }
            });
            wm.addView(bubble, lp);
        }
        bubble.setText(name(plat) + " reels today: " + Counts.today(this, plat));
        bubble.setVisibility(View.VISIBLE);
    }

    private void hide() {
        if (bubble != null) bubble.setVisibility(View.GONE);
    }

    @Override
    public void onInterrupt() { }

    @Override
    public void onDestroy() {
        if (bubble != null) wm.removeView(bubble);
        bubble = null;
        super.onDestroy();
    }
}
