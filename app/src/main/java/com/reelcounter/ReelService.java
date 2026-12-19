package com.reelcounter;

import android.accessibilityservice.AccessibilityService;
import android.annotation.SuppressLint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.util.DisplayMetrics;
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
import java.util.regex.Pattern;

/**
 * Counts a reel each time a full-screen video pager in Facebook, Instagram, YouTube or TikTok
 * settles on a new item, and shows today's count in a floating bubble over that app.
 * It reads scroll positions and which app is in front, not the text or pictures on screen.
 * shortcut: heuristic, not an official API; a feed post that fills the whole screen can
 * count as a reel, and an app update can change the views it relies on.
 */
public class ReelService extends AccessibilityService {
    private final Map<String, Integer> lastIndex = new HashMap<>();
    private final Map<String, Integer> scrolledY = new HashMap<>(); // swipe distance not yet counted
    // Internal names of the short-video players: YouTube calls Shorts "reel", Instagram calls Reels "clips".
    private static final Pattern REEL_ID = Pattern.compile("reel|clips|shorts", Pattern.CASE_INSENSITIVE);
    private long lastCount;
    private WindowManager wm;
    private WindowManager.LayoutParams lp;
    private TextView bubble;
    private String visible; // platform the bubble is showing, or null; used only to log changes

    static String platform(String pkg) {
        switch (pkg) {
            case "com.facebook.katana":
            case "com.facebook.lite": return "fb";
            case "com.instagram.android":
            case "com.instagram.lite": return "ig";
            case "com.google.android.youtube": return "yt";
            case "com.zhiliaoapp.musically":
            case "com.ss.android.ugc.trill":
            case "com.zhiliaoapp.musically.go": return "tt";
            default: return null;
        }
    }

    private static String name(String plat) {
        switch (plat) {
            case "fb": return "Facebook";
            case "ig": return "Instagram";
            case "tt": return "TikTok";
            default: return "YouTube";
        }
    }

    /** Is the scrolled view a full-screen short-video player rather than a feed? */
    static boolean reelView(String plat, String viewId, int viewH, int screenH) {
        if (plat.equals("tt")) return true; // TikTok's main screens are all short videos
        if (viewId != null && REEL_ID.matcher(viewId).find()) return true;
        return viewH >= screenH * 0.9; // feeds sit between a top bar and the bottom tabs
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getPackageName() == null) return;
        String pkg = e.getPackageName().toString();
        String plat = platform(pkg);

        int type = e.getEventType();
        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || type == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            if (plat != null && type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) { // new screen
                lastIndex.keySet().removeIf(k -> k.startsWith(plat + "|"));
                scrolledY.remove(plat);
            }
            // Events come from pop-ups and system parts too, so ask which app the user is actually in.
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root == null || root.getPackageName() == null) return; // unknown for a moment: leave the bubble as it is
            String front = platform(root.getPackageName().toString());
            if (front != null) show(front); else hide();
            return;
        }
        if (plat == null || type != AccessibilityEvent.TYPE_VIEW_SCROLLED) return;

        AccessibilityNodeInfo src = e.getSource();
        String viewId = src == null ? null : src.getViewIdResourceName();
        Rect box = new Rect();
        if (src != null) src.getBoundsInScreen(box);
        DisplayMetrics real = new DisplayMetrics();
        ((WindowManager) getSystemService(WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(real);
        boolean reel = reelView(plat, viewId, box.height(), real.heightPixels);

        int from = e.getFromIndex(), to = e.getToIndex();
        // Now that hidden views report too, skip sideways carousels (stories, chips).
        if (Build.VERSION.SDK_INT >= 28) {
            int dx = e.getScrollDeltaX(), dy0 = e.getScrollDeltaY();
            if (dx != -1 && Math.abs(dx) > Math.abs(dy0)) return;
        }
        // Each scrolling view keeps its own position, so a small list can't look like a reel change.
        String viewKey = plat + "|" + e.getClassName() + "|" + viewId + "|" + box.top + "|" + box.height();
        boolean newReel = false;
        if (from >= 0 && to >= 0) {
            // One item filling the view is a reel (Facebook). Video players keep the next video
            // loaded just off screen, so there the first visible item changing means a new reel.
            if (from == to || reel) {
                Integer prev = lastIndex.put(viewKey, from);
                newReel = prev == null ? reel : prev != from;
            }
        } else if (Build.VERSION.SDK_INT >= 28) {
            int dy = e.getScrollDeltaY();
            if (plat.equals("fb")) {
                // Unchanged from the version that works on Facebook.
                newReel = Math.abs(dy) > getResources().getDisplayMetrics().heightPixels / 2;
            } else if (reel) {
                // Add up the swipe; a swipe that springs back cancels itself out.
                int h = real.heightPixels, sum = scrolledY.containsKey(plat) ? scrolledY.get(plat) + dy : dy;
                if (Math.abs(sum) >= h * 0.6) { newReel = true; sum -= Integer.signum(sum) * h; }
                scrolledY.put(plat, sum);
            }
        }
        long now = SystemClock.elapsedRealtime();
        boolean count = newReel && now - lastCount >= 600; // one swipe sends several events
        if (Build.VERSION.SDK_INT >= 28)
            Counts.log(this, plat + " scroll " + e.getClassName() + " from=" + from + " to=" + to
                    + " items=" + e.getItemCount() + " dy=" + e.getScrollDeltaY() + " id=" + viewId
                    + " h=" + (100 * box.height() / Math.max(1, real.heightPixels)) + "%" + (count ? " COUNTED" : ""));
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
            bg.setColor(0xF21877F2);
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
