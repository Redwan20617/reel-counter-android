package com.reelcounter;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;

public class MainActivity extends Activity {
    private WebView web;

    /** Called from the page as window.Android. */
    class Bridge {
        @JavascriptInterface public String counts() { return Counts.json(MainActivity.this, serviceOn()); }
        @JavascriptInterface public String log() { return Counts.log(MainActivity.this); }
        @JavascriptInterface public void reset() { Counts.reset(MainActivity.this); }
        @JavascriptInterface public void openSettings() {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        }
    }

    boolean serviceOn() {
        String on = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        String me = new ComponentName(this, ReelService.class).flattenToString();
        return on != null && on.contains(me);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true); // the page saves counts in localStorage
        web.addJavascriptInterface(new Bridge(), "Android"); // only our own bundled page is loaded
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                Uri uri = req.getUrl();
                if ("file".equals(uri.getScheme())) return false;
                // Reel links open in the Facebook/YouTube/Instagram app or the browser.
                try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); } catch (Exception ignored) { }
                return true;
            }
        });
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Show counts made while the user was in Facebook, and the service's on/off state.
        web.evaluateJavascript("window.onAuto&&onAuto()", null);
    }
}
