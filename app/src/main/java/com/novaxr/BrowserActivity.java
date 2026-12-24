package com.novaxr;

import android.app.Activity;
import android.os.Bundle;
import android.webkit.CookieManager;
import android.webkit.WebView;

/** Fora do VR, com teclado normal: para entrar na conta. A sessão fica salva para a janela VR. */
public final class BrowserActivity extends Activity {
    private WebView web;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = WebWindow.create(this);
        setContentView(web);
        String url = getIntent().getStringExtra("url");
        web.loadUrl(url != null && url.startsWith("https://") ? url : "https://www.google.com");
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        if (web.canGoBack()) web.goBack(); else super.onBackPressed();
    }

    @Override protected void onPause() {
        CookieManager.getInstance().flush();
        web.onPause();
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        web.onResume();
    }

    @Override protected void onDestroy() {
        web.destroy();
        super.onDestroy();
    }
}
