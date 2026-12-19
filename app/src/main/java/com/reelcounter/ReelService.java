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
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Toast;
import android.widget.TextView;
import java.util.HashMap;
import java.util.Map;

/**
 * Counts a reel each time a full-screen video pager in Facebook, Instagram or YouTube
 * settles on a new item, and shows today's count in a floating bubble over that app.
 * It reads scroll positions and which app is in front, not the text or pictures on screen.
 * shortcut: heuristic, not an official API; a feed post that fills the whole screen can
 * count as a reel, and an app update can change the views it relies on.
 */
public class ReelService extends AccessibilityService {
    private final Map<String, Integer> lastIndex = new HashMap<>();
    private long lastCount;
    private WindowManager wm;
    private WindowManager.LayoutParams lp;
    private TextView bubble;
    private String visible; // platform the bubble is showing, or null; used only to log changes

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

        int type = e.getEventType();
        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || type == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            if (plat != null && type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) lastIndex.remove(plat); // new screen
            // Events come from pop-ups and system parts too, so ask which app the user is actually in.
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root == null || root.getPackageName() == null) return; // unknown for a moment: leave the bubble as it is
            String front = platform(root.getPackageName().toString());
            if (front != null) show(front); else hide();
            return;
        }
        if (plat == null || type != AccessibilityEvent.TYPE_VIEW_SCROLLED) return;

        int from = e.getFromIndex(), to = e.getToIndex();
        boolean newReel = false;
        if (from >= 0 && to >= 0) {
            if (from == to) { // one item fills the view: a reel; several visible means a feed
                Integer prev = lastIndex.put(plat, from);
                newReel = prev == null || prev != from;
            }
        } else if (Build.VERSION.SDK_INT >= 28) {
            // No item positions reported: treat a scroll of over half the screen as a swipe.
            int h = getResources().getDisplayMetrics().heightPixels;
            newReel = Math.abs(e.getScrollDeltaY()) > h / 2;
        }
        long now = SystemClock.elapsedRealtime();
        boolean count = newReel && now - lastCount >= 600; // one swipe sends several events
        if (Build.VERSION.SDK_INT >= 28)
            Counts.log(this, plat + " scroll " + e.getClassName() + " from=" + from + " to=" + to
                    + " items=" + e.getItemCount() + " dy=" + e.getScrollDeltaY() + (count ? " COUNTED" : ""));
        if (!count) return;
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
            try {
                wm.addView(bubble, lp);
            } catch (RuntimeException ex) {
                Counts.log(this, "bubble failed: " + ex);
                bubble = null;
                return;
            }
        }
        bubble.setText(name(plat) + " reels today: " + Counts.today(this, plat));
        bubble.setVisibility(View.VISIBLE);
        if (!plat.equals(visible)) Counts.log(this, "bubble shown over " + name(plat));
        visible = plat;
    }

    private void hide() {
        if (bubble != null) bubble.setVisibility(View.GONE);
        if (visible != null) Counts.log(this, "bubble hidden");
        visible = null;
    }

    @Override
    protected void onServiceConnected() {
        Counts.log(this, "service started");
        Toast.makeText(this, "Reel counter is running", Toast.LENGTH_SHORT).show();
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
