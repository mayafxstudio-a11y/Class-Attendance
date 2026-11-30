package com.mayafx.classattendance;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Bundle;
import android.view.WindowManager;
import android.webkit.GeolocationPermissions;
import android.webkit.PermissionRequest;
import android.webkit.SslErrorHandler;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/**
 * Shows the Class Attendance web app from GitHub Pages.
 * Updating the site on GitHub updates this app; no reinstall needed.
 *
 * Security:
 *  - Only the app's own HTTPS address may load inside the app. Anything else
 *    opens in the phone's browser (https only) or is blocked.
 *  - No bridge from the page to Android code (no addJavascriptInterface),
 *    so a web page cannot call into the phone.
 *  - No access to phone files or content providers; photos come only from
 *    the system picker the user opens.
 *  - Camera, microphone and location requests are always refused.
 *  - Certificate errors stop loading; never ignored.
 *  - No backup of app data to the cloud or other devices.
 */
public class MainActivity extends Activity {

    static final String HOST = "mayafxstudio-a11y.github.io";
    static final String PATH = "/Class-Attendance/";
    static final String HOME = "https://" + HOST + PATH;
    static final int PICK = 41;

    private WebView web;
    private ValueCallback<Uri[]> pending;

    static boolean isOurs(Uri u) {
        return u != null
                && "https".equals(u.getScheme())
                && HOST.equalsIgnoreCase(u.getHost())
                && (u.getPort() == -1 || u.getPort() == 443)
                && u.getPath() != null
                && (u.getPath().startsWith(PATH) || u.getPath().equals(PATH.substring(0, PATH.length() - 1)));
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE); // no screenshots in recent apps
        WebView.setWebContentsDebuggingEnabled(false);

        web = new WebView(this);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setAllowFileAccessFromFileURLs(false);
        s.setAllowUniversalAccessFromFileURLs(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setGeolocationEnabled(false);
        s.setSupportMultipleWindows(false);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setMediaPlaybackRequiresUserGesture(true);
        s.setSaveFormData(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        if (android.os.Build.VERSION.SDK_INT >= 26) s.setSafeBrowsingEnabled(true);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if (isOurs(u)) return false;
                openOutside(u);
                return true;
            }

            @Override
            public void onPageStarted(WebView v, String url, Bitmap fav) {
                // Stop if anything other than our page (or the offline note) starts loading.
                if (url != null && !url.startsWith("about:") && !url.startsWith("data:") && !isOurs(Uri.parse(url))) {
                    v.stopLoading();
                    v.loadUrl(HOME);
                }
            }

            @Override
            public void onReceivedSslError(WebView v, SslErrorHandler h, SslError e) {
                h.cancel();
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (r.isForMainFrame()) showOffline();
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(PermissionRequest r) { r.deny(); }

            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback cb) {
                cb.invoke(origin, false, false);
            }

            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (pending != null) pending.onReceiveValue(null);
                pending = cb;
                Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("image/*");
                try {
                    startActivityForResult(Intent.createChooser(i, "Choose photo"), PICK);
                } catch (ActivityNotFoundException e) {
                    pending = null;
                    return false;
                }
                return true;
            }
        });

        if (saved != null) web.restoreState(saved);
        else web.loadUrl(HOME);
    }

    private void openOutside(Uri u) {
        // Only plain https links go to the browser. intent:, file:, content:, tel: etc. are dropped.
        if (u == null || !"https".equals(u.getScheme())) return;
        Intent i = new Intent(Intent.ACTION_VIEW, u);
        i.addCategory(Intent.CATEGORY_BROWSABLE);
        i.setSelector(null);
        try { startActivity(i); } catch (ActivityNotFoundException ignored) { }
    }

    private void showOffline() {
        String html = "<!DOCTYPE html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<style>body{margin:0;height:100vh;display:grid;place-items:center;background:#2A2733;color:#F4F2F8;font:16px system-ui;text-align:center;padding:24px;box-sizing:border-box}"
                + "a{display:inline-block;margin-top:18px;background:#6D28D9;color:#fff;padding:12px 22px;border-radius:12px;text-decoration:none;font-weight:600}</style></head>"
                + "<body><div><b>No internet</b><p>Connect once to load the app. After that it also works offline.</p>"
                + "<a href='" + HOME + "'>Try again</a></div></body></html>";
        web.loadDataWithBaseURL(null, html, "text/html", "utf-8", null);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        if (req != PICK || pending == null) { super.onActivityResult(req, res, data); return; }
        Uri[] result = null;
        if (res == RESULT_OK && data != null && data.getData() != null) result = new Uri[]{data.getData()};
        pending.onReceiveValue(result);
        pending = null;
    }

    @Override
    public void onBackPressed() {
        // Ask the page to close a form or go back one screen; leave the app only from the home screen.
        web.evaluateJavascript("(window.appBack&&window.appBack())?'1':'0'", v -> {
            if (!"\"1\"".equals(v)) {
                if (web.canGoBack()) web.goBack();
                else MainActivity.super.onBackPressed();
            }
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }

    @Override
    protected void onDestroy() {
        if (web != null) { web.destroy(); web = null; }
        super.onDestroy();
    }
}
