package es.katr.timer;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowInsets;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import org.json.JSONObject;

/*
 * Shows timer.katr.es in a WebView. The page reports its timer through
 * window.AndroidTimer, and the app turns that into an ongoing notification
 * that counts down on its own (and, on Android 16 and later, a status bar
 * chip). The page is always the live site, so web changes reach the app
 * without a new APK.
 */
public class MainActivity extends Activity {

    static final String HOST = "timer.katr.es";
    static final String URL = "https://" + HOST + "/";

    static MainActivity current;

    private final Handler main = new Handler(Looper.getMainLooper());
    private FrameLayout frame;
    private WebView web;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        current = this;

        frame = new FrameLayout(this);
        frame.setBackgroundColor(Color.BLACK);

        web = new WebView(this);
        web.setBackgroundColor(Color.BLACK);
        frame.addView(web, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(frame);

        // Keep the page clear of the status bar and navigation bar.
        if (Build.VERSION.SDK_INT >= 30) {
            frame.setOnApplyWindowInsetsListener((View v, WindowInsets insets) -> {
                Insets bars = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return WindowInsets.CONSUMED;
            });
        }

        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);

        web.addJavascriptInterface(new Bridge(), "AndroidTimer");
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                Uri page = Uri.parse(url);
                if (HOST.equals(page.getHost())) view.evaluateJavascript(bridge(), null);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (!request.isForMainFrame()) return false;

                Uri url = request.getUrl();
                if (HOST.equals(url.getHost())) return false;

                // Anything else opens in the browser.
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, url));
                } catch (Exception ignored) {
                }
                return true;
            }
        });

        if (saved != null) web.restoreState(saved);
        else web.loadUrl(URL);

        if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        } else {
            TimerNotifier.askForChip(this);
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        TimerNotifier.askForChip(this);
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        web.saveState(state);
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (current == this) {
            current = null;
            TimerNotifier.stop(this);
        }
        web.destroy();
        super.onDestroy();
    }

    private String bridgeScript;

    // Script that lets the app read the timer on any version of the page.
    private String bridge() {
        if (bridgeScript != null) return bridgeScript;

        try (java.io.InputStream in = getAssets().open("bridge.js")) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int n;
            while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
            bridgeScript = out.toString("UTF-8");
        } catch (Exception e) {
            bridgeScript = "";
        }

        return bridgeScript;
    }

    // Runs window.timerNative[name]() on the page.
    void run(String name) {
        main.post(() -> {
            if (web != null) {
                web.evaluateJavascript(
                        "window.timerNative && window.timerNative." + name + " && window.timerNative." + name + "()",
                        null);
            }
        });
    }

    private class Bridge {
        // Called by the page with the timer's state, or "" when nothing runs.
        @JavascriptInterface
        public void update(String json) {
            main.post(() -> {
                if (json == null || json.isEmpty()) {
                    TimerNotifier.stop(MainActivity.this);
                    return;
                }

                try {
                    TimerNotifier.show(MainActivity.this, new JSONObject(json));
                } catch (Exception ignored) {
                }
            });
        }

        // Matches the area behind the status bar to the page's theme.
        @JavascriptInterface
        public void theme(String name) {
            main.post(() -> {
                int color = "light".equals(name) ? Color.WHITE : Color.BLACK;
                frame.setBackgroundColor(color);
                web.setBackgroundColor(color);

                if (Build.VERSION.SDK_INT >= 30 && getWindow().getInsetsController() != null) {
                    int light = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                            | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    getWindow().getInsetsController().setSystemBarsAppearance(
                            "light".equals(name) ? light : 0, light);
                }
            });
        }
    }
}
