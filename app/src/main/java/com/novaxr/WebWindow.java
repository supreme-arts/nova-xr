package com.novaxr;

import android.app.Activity;
import android.app.Presentation;
import android.content.Context;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.WindowManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/** Site oficial dentro de uma tela virtual que vira textura na cena. Usar só na thread principal. */
final class WebWindow {
    static final int W = 1000, H = 530;

    private final VirtualDisplay display;
    private final Presentation presentation;
    private final WebView web;
    private long downTime;

    WebWindow(Activity activity, Surface surface) {
        DisplayManager dm = (DisplayManager) activity.getSystemService(Context.DISPLAY_SERVICE);
        display = dm.createVirtualDisplay("nova-web", W, H, 160, surface,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY);
        presentation = new Presentation(activity, display.getDisplay());
        // Sem foco: os botões voltar e volume continuam com a tela de VR.
        presentation.getWindow().addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        web = create(presentation.getContext());
        presentation.setContentView(web);
        presentation.show();
    }

    static WebView create(Context context) {
        WebView w = new WebView(context);
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        w.setWebChromeClient(new WebChromeClient());
        w.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return !"https".equals(r.getUrl().getScheme()); // ignora links que abririam outros apps
            }
        });
        return w;
    }

    void load(String url) { web.loadUrl(url); }

    String url() { return web.getUrl(); }

    void back() { if (web.canGoBack()) web.goBack(); }

    void touch(int action, float x, float y) {
        long now = SystemClock.uptimeMillis();
        if (action == MotionEvent.ACTION_DOWN) downTime = now;
        MotionEvent e = MotionEvent.obtain(downTime, now, action, x, y, 0);
        web.dispatchTouchEvent(e);
        e.recycle();
    }

    void close() {
        presentation.dismiss();
        web.destroy();
        display.release();
    }
}
