package com.novaxr;

import android.graphics.*;
import java.util.ArrayList;
import java.util.List;

/** Janela flutuante com biblioteca, ajustes e barra inferior (bitmap 1024x720). */
final class Hud {
    static final int W = 1024, H = 720, TITLE = 90;

    static final class Item {
        final RectF rect; final String action, label, icon; final int color;
        Item(float x, float y, float w, float h, String action, String label, String icon, int color) {
            rect = new RectF(x, y, x + w, y + h);
            this.action = action; this.label = label; this.icon = icon; this.color = color;
        }
    }

    final Bitmap bitmap = Bitmap.createBitmap(W * 3 / 2, H * 3 / 2, Bitmap.Config.ARGB_8888);
    private final Canvas canvas = new Canvas(bitmap);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Item> library = new ArrayList<>(), settings = new ArrayList<>(), dock = new ArrayList<>();
    boolean settingsPage, webPage;
    Bitmap logo;
    private final List<Item> webDock = new ArrayList<>();
    /** Ícones dos apps instalados, fornecidos pelo próprio Android. */
    final java.util.Map<String, android.graphics.drawable.Drawable> icons = new java.util.HashMap<>();

    Hud() {
        canvas.scale(1.5f, 1.5f);
        String[][] apps = {{"youtube", "YouTube", "\u25B6"}, {"instagram", "Instagram", "Ig"}, {"netflix", "Netflix", "N"},
            {"browser", "Navegador", "\u25CD"}, {"boxes", "Sandbox", "\u25A6"}, {"pass", "Passthrough", "\u25C9"},
            {"hands", "Maos", "\u2726"}, {"env", "Ambiente", "\u2600"}, {"range", "Tiro ao alvo", "\u25CE"},
            {"reset", "Reiniciar", "\u21BB"}, {"settings", "Ajustes", "\u2699"}, {"exit", "Sair", "\u2715"}};
        int[] colors = {0xffd32f2f, 0xffb5368c, 0xff20242e, 0xff1677ff, 0xff7b4dff, 0xff12a878,
            0xffe0458a, 0xff0f93c9, 0xffd9860f, 0xff3f7f8c, 0xff58627a, 0xffc23b3b};
        for (int i = 0; i < apps.length; i++)
            library.add(new Item(48 + (i % 4) * 238, 100 + (i / 4) * 158, 214, 112,
                apps[i][0], apps[i][1], apps[i][2], colors[i]));
        String[][] keys = {{"ipd-", "IPD -"}, {"ipd+", "IPD +"}, {"fov-", "FOV -"}, {"fov+", "FOV +"},
            {"lens-", "Lente -"}, {"lens+", "Lente +"}, {"size-", "Mao -"}, {"size+", "Mao +"},
            {"quality", "Qualidade"}, {"color", "Cor"}, {"light-", "Brilho -"}, {"light+", "Brilho +"},
            {"zoom-", "Zoom -"}, {"zoom+", "Zoom +"}, {"contrast-", "Contraste -"}, {"contrast+", "Contraste +"}};
        for (int i = 0; i < keys.length; i++)
            settings.add(new Item(48 + (i % 4) * 238, 110 + (i / 4) * 120, 214, 100,
                keys[i][0], keys[i][1], "", 0x40ffffff));
        String[][] bar = {{"library", "\u25A6"}, {"settings", "\u2699"}, {"pass", "\u25C9"}, {"recenter", "\u25CE"}, {"close", "\u2715"}};
        for (int i = 0; i < bar.length; i++)
            dock.add(new Item(480 + i * 90, 628, 74, 74, bar[i][0], "", bar[i][1], 0x40ffffff));
        String[][] webBar = {{"library", "\u25A6"}, {"back", "\u2190"}, {"keyboard", "Aa"}, {"recenter", "\u25CE"}, {"close", "\u2715"}};
        for (int i = 0; i < webBar.length; i++)
            webDock.add(new Item(480 + i * 90, 628, 74, 74, webBar[i][0], "", webBar[i][1], 0x40ffffff));
    }

    private List<Item> page() {
        if (webPage) return java.util.Collections.emptyList();
        return settingsPage ? settings : library;
    }

    private List<Item> bar() { return webPage ? webDock : dock; }

    /** Ação sob (x,y), ou null. "web" é a área do site. */
    String hit(float x, float y) {
        if (webPage && x >= 12 && x < 12 + WebWindow.W && y >= 64 && y < 64 + WebWindow.H) return "web";
        for (Item i : page()) if (i.rect.contains(x, y)) return i.action;
        for (Item i : bar()) if (i.rect.contains(x, y)) return i.action;
        return null;
    }

    void draw(String clock, String status, String warning, String hover) {
        bitmap.eraseColor(Color.TRANSPARENT);
        box(0, 0, W, 600, 40, 0x59ffffff); // borda de vidro
        box(5, 5, W - 5, 595, 36, 0xe61c2233);
        box(40, 615, W - 40, H - 5, 48, 0xf0151a28);
        text(webPage ? "Web" : settingsPage ? "Ajustes" : "Biblioteca de aplicativos", 48, 50, 32, Color.WHITE, Paint.Align.LEFT);
        text(status, W - 48, 48, 24, 0xffb8c7e0, Paint.Align.RIGHT);
        text(warning, 48, 88, 24, 0xffffb020, Paint.Align.LEFT);
        text(clock, 80, 675, 27, Color.WHITE, Paint.Align.LEFT);
        for (Item i : page()) {
            RectF r = i.rect;
            box(r.left, r.top, r.right, r.bottom, 20, i.color);
            if (i.action.equals(hover)) outline(r, 20);
            if (settingsPage) text(i.label, r.centerX(), r.centerY() + 10, 30, Color.WHITE, Paint.Align.CENTER);
            else {
                android.graphics.drawable.Drawable d = icons.get(i.action);
                if (d == null) text(i.icon, r.centerX(), r.centerY() + 20, 56, Color.WHITE, Paint.Align.CENTER);
                else {
                    int x = (int) r.centerX(), y = (int) r.centerY();
                    d.setBounds(x - 42, y - 42, x + 42, y + 42);
                    d.draw(canvas);
                }
                text(i.label, r.centerX(), r.bottom + 28, 22, Color.WHITE, Paint.Align.CENTER);
            }
        }
        for (Item i : bar()) {
            RectF r = i.rect;
            box(r.left, r.top, r.right, r.bottom, 22, i.color);
            if (i.action.equals(hover)) outline(r, 22);
            text(i.icon, r.centerX(), r.centerY() + 14, 40, Color.WHITE, Paint.Align.CENTER);
        }
    }

    void splash(String sensors, float t) {
        bitmap.eraseColor(Color.TRANSPARENT);
        box(0, 0, W, 600, 34, 0xff000000);
        text("MOBILEFY VR", W / 2f, 250, 100, Color.WHITE, Paint.Align.CENTER);
        if (logo != null) canvas.drawBitmap(logo, null, new RectF(W / 2f - 90, 20, W / 2f + 90, 200), paint);
        text("Virtual Reality. Beyond Limits.", W / 2f, 325, 36, 0xff6aa8ff, Paint.Align.CENTER);
        box(270, 370, 270 + 484 * Math.max(.02f, Math.min(1, t)), 378, 4, 0xff1677ff);
        text(sensors, W / 2f, 490, 27, Color.WHITE, Paint.Align.CENTER);
        text("Fique sentado ou em area livre. Voltar = sair.", W / 2f, 550, 26, 0xffffb020, Paint.Align.CENTER);
    }

    private void box(float l, float t, float r, float b, float radius, int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        canvas.drawRoundRect(l, t, r, b, radius, radius, paint);
    }

    private void outline(RectF r, float radius) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(6);
        paint.setColor(Color.WHITE);
        canvas.drawRoundRect(r, radius, radius, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void text(String s, float x, float y, float size, int color, Paint.Align align) {
        paint.setTextAlign(align);
        paint.setTextSize(size);
        paint.setColor(color);
        canvas.drawText(s, x, y, paint);
    }
}
