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

    /** Digita no campo focado da página. key: texto, SPACE, DEL ou ENTER. */
    void type(String key) {
        String js;
        if (key.equals("DEL")) js = "document.execCommand('delete')";
        else if (key.equals("ENTER"))
            js = "(function(){var e=document.activeElement;if(!e)return;"
               + "var o={key:'Enter',code:'Enter',keyCode:13,which:13,bubbles:true};"
               + "var go=e.dispatchEvent(new KeyboardEvent('keydown',o));e.dispatchEvent(new KeyboardEvent('keyup',o));"
               + "if(go&&e.form){e.form.requestSubmit?e.form.requestSubmit():e.form.submit();}})()";
        else js = "document.execCommand('insertText',false," + org.json.JSONObject.quote(key.equals("SPACE") ? " " : key) + ")";
        web.evaluateJavascript(js, null);
    }

    /** Chama a ação se, logo após o toque, um campo de texto estiver focado. */
    void whenTextField(Runnable action) {
        web.postDelayed(() -> web.evaluateJavascript(
            "(function(){var e=document.activeElement;return !!e&&(e.tagName==='TEXTAREA'||e.isContentEditable"
            + "||(e.tagName==='INPUT'&&!/^(button|submit|checkbox|radio|range|file|image)$/.test(e.type)))})()",
            value -> { if ("true".equals(value)) action.run(); }), 350);
    }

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
