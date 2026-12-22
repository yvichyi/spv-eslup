package io.pulse.vpsmonitor;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ProgressBar;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

public class MainActivity extends Activity {
    private FrameLayout root;
    private SwipeRefreshLayout swipeRefresh;
    private WebView webView;
    private ProgressBar progressBar;

    public final class PulseBridge {
        @JavascriptInterface
        public void setTheme(final boolean isLight) {
            runOnUiThread(() -> applySystemBars(isLight ? 0xFFECECE8 : 0xFF191919, isLight));
        }

        @JavascriptInterface
        public void setThemeColor(final String hex, final boolean isLight) {
            int parsed = isLight ? 0xFFECECE8 : 0xFF191919;
            if (hex != null && !hex.isEmpty()) {
                try {
                    parsed = Color.parseColor(hex.trim());
                } catch (IllegalArgumentException ignored) {
                }
            }
            final int bg = parsed;
            runOnUiThread(() -> applySystemBars(bg, isLight));
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Window window = getWindow();
        WindowCompat.setDecorFitsSystemWindows(window, false);

        root = new FrameLayout(this);
        root.setBackgroundColor(0xFF191919);

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        swipeRefresh = new SwipeRefreshLayout(this);
        swipeRefresh.setColorSchemeColors(0xFF12B5F5, 0xFFF02A3E);
        swipeRefresh.setProgressBackgroundColorSchemeColor(0xFF2B2B2D);

        webView = new WebView(this);
        webView.setBackgroundColor(0xFF191919);
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);

        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setCacheMode(WebSettings.LOAD_DEFAULT);
        ws.setUseWideViewPort(true);
        ws.setLoadWithOverviewMode(true);
        ws.setSupportZoom(false);
        ws.setBuiltInZoomControls(false);
        ws.setDisplayZoomControls(false);
        ws.setTextZoom(100);

        webView.addJavascriptInterface(new PulseBridge(), "AndroidPulse");

        swipeRefresh.setOnChildScrollUpCallback((parent, child) -> webView.getScrollY() > 0);
        swipeRefresh.setOnRefreshListener(() -> webView.reload());

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.getProgressDrawable().setColorFilter(0xFF12B5F5, PorterDuff.Mode.SRC_IN);

        FrameLayout.LayoutParams pbParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(3), Gravity.TOP);

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progressBar.setProgress(newProgress);
                if (newProgress >= 100) {
                    progressBar.setVisibility(View.GONE);
                    swipeRefresh.setRefreshing(false);
                } else {
                    progressBar.setVisibility(View.VISIBLE);
                }
            }
        });

        webView.setWebViewClient(new WebViewClient() {
            @SuppressWarnings("deprecation")
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                if (url != null) {
                    Uri uri = Uri.parse(url);
                    if ("23.238.13.133".equals(uri.getHost())) {
                        return false;
                    }
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, uri));
                    } catch (Exception ignored) {
                    }
                }
                return true;
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request != null && request.isForMainFrame()) {
                    swipeRefresh.setRefreshing(false);
                    showOfflinePage();
                }
            }
        });

        swipeRefresh.addView(webView, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(swipeRefresh, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(progressBar, pbParams);
        setContentView(root);

        applySystemBars(0xFF191919, false);

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState);
        } else {
            webView.loadUrl(PulseApiClient.INDEX_URL);
        }
    }

    private void applySystemBars(int bg, boolean isLight) {
        int r = Color.red(bg);
        int g = Color.green(bg);
        int b = Color.blue(bg);
        int tile = isLight
                ? Color.rgb(Math.min(255, r + 14), Math.min(255, g + 14), Math.min(255, b + 14))
                : Color.rgb(Math.min(255, r + 22), Math.min(255, g + 22), Math.min(255, b + 24));
        root.setBackgroundColor(bg);
        webView.setBackgroundColor(bg);
        swipeRefresh.setProgressBackgroundColorSchemeColor(tile);

        Window window = getWindow();
        window.setStatusBarColor(bg);
        window.setNavigationBarColor(bg);
        WindowInsetsControllerCompat ctrl = WindowCompat.getInsetsController(window, root);
        if (ctrl != null) {
            ctrl.setAppearanceLightStatusBars(isLight);
            ctrl.setAppearanceLightNavigationBars(isLight);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (WidgetUpdater.hasAnyWidgets(this)) {
            WidgetUpdater.ensureLiveServiceOrFallback(this);
            WidgetUpdater.refreshNowAsync(this, null);
        }
    }

    private void showOfflinePage() {
        PulseApiClient.Snapshot cached = PulseApiClient.getCachedSnapshot(this);
        String cacheBlock = "";
        if (cached != null && !"--:--".equals(cached.timeStr)) {
            String rttTxt = cached.rttMs >= 0 ? PulseApiClient.fmtMs(cached.rttMs) : "--";
            cacheBlock = "<div class='cache'>"
                    + "<div class='ch'>上次快照 · " + cached.timeStr + "</div>"
                    + "<div class='cg'>"
                    + "<div><span>CPU</span><b>" + Math.round(cached.cpuPercent) + "%</b></div>"
                    + "<div><span>RAM</span><b>" + Math.round(cached.memPercent) + "%</b></div>"
                    + "<div><span>ICMP</span><b>" + rttTxt + "</b></div>"
                    + "</div></div>";
        }
        String html = "<!doctype html><html><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<style>body{margin:0;background:#191919;color:#fff;font-family:sans-serif;"
                + "display:flex;align-items:center;justify-content:center;min-height:100vh;padding:20px;box-sizing:border-box}"
                + ".card{background:#2B2B2D;border-radius:24px;padding:24px;max-width:348px;width:100%;box-sizing:border-box}"
                + ".k{font-family:monospace;font-size:11px;letter-spacing:1px;color:#A8A8AC;text-transform:uppercase}"
                + "h2{margin:8px 0 10px;font-size:21px}p{color:#A8A8AC;font-size:13px;line-height:1.55;margin:0 0 14px}"
                + ".tip{background:#222224;border-radius:12px;padding:10px 12px;font-size:12px;color:#C4C4C9;line-height:1.5;margin-bottom:14px}"
                + ".cache{background:#1F1F21;border-radius:12px;padding:10px 12px;margin-bottom:16px}"
                + ".ch{font-family:monospace;font-size:10px;color:#8E8E93;margin-bottom:8px;letter-spacing:.6px}"
                + ".cg{display:flex;justify-content:space-between;font-family:monospace}"
                + ".cg span{display:block;font-size:10px;color:#8E8E93}.cg b{font-size:16px;color:#fff}"
                + "button{width:100%;height:46px;border:0;border-radius:9999px;background:#fff;color:#191919;"
                + "font-weight:700;font-size:14px;cursor:pointer}</style></head><body>"
                + "<div class='card'><div class='k'>VPS PULSE · OFFLINE</div>"
                + "<h2>无法连接监控服务</h2>"
                + "<p>请确认节点 23.238.13.133:8443 在线，或检查当前网络路由。</p>"
                + "<div class='tip'>提示：若联通移动网络暂时无法直连，可尝试切换 Wi-Fi / 校园网后重试。</div>"
                + cacheBlock
                + "<button onclick=\"location.replace('" + PulseApiClient.INDEX_URL + "')\">重试连接</button>"
                + "</div></body></html>";
        webView.loadDataWithBaseURL(null, html, "text/html", "utf-8", null);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        webView.saveState(outState);
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.destroy();
        }
        super.onDestroy();
    }
}
