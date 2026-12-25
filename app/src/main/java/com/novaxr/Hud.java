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
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final List<Item> library = new ArrayList<>(), settings = new ArrayList<>(), dock = new ArrayList<>();
    private final List<Item> webDock = new ArrayList<>();
    private final Item search = new Item(740, 23, 250, 52, "search", "Pesquisar", "", 0x26ffffff);
    boolean settingsPage, webPage;
    String category = "all";
    private final List<Item> categories = new ArrayList<>();
    private List<Item> visibleApps() {
        List<Item> out = new ArrayList<>();
        for (Item i : library) {
            boolean game = i.action.equals("range") || i.action.equals("boxes");
            boolean app = i.action.equals("youtube") || i.action.equals("instagram") || i.action.equals("netflix") || i.action.equals("browser");
            if (!category.equals("all") && !(category.equals("apps") && app) && !(category.equals("games") && game) && !(category.equals("tools") && !app && !game)) continue;
            int n = out.size();
            out.add(new Item(215 + n % 5 * 156, 145 + n / 5 * 148, 146, 136, i.action, i.label, i.icon, i.color));
        }
        return out;
    }
    String profile = "Visitante";
    Bitmap logo;
    /** Ícones dos apps instalados, fornecidos pelo próprio Android. */
    final java.util.Map<String, android.graphics.drawable.Drawable> icons = new java.util.HashMap<>();

    Hud() {
        canvas.scale(1.5f, 1.5f);
        String[][] cats = {{"all","Todos"},{"apps","Aplicativos"},{"games","Jogos"},{"tools","Ferramentas"}};
        for(int n=0;n<cats.length;n++) categories.add(new Item(22, 155+n*60, 178, 48, "cat:"+cats[n][0], cats[n][1], "", 0));
        String[][] apps = {{"youtube", "YouTube", "\u25B6"}, {"instagram", "Instagram", "Ig"}, {"netflix", "Netflix", "N"},
            {"browser", "Navegador", "\u25CD"}, {"range", "Tiro ao alvo", "\u25CE"}, {"boxes", "Sandbox", "\u25A6"},
            {"env", "Ambientes", "\u2600"}, {"pass", "Passthrough", "\u25C9"}, {"hands", "M\u00E3os", "\u2726"},
            {"reset", "Reiniciar", "\u21BB"}, {"settings", "Configura\u00E7\u00F5es", "\u2699"}, {"exit", "Sair", "\u2715"}};
        int[] colors = {0xffe53935, 0xffc13584, 0xff141414, 0xff1a73e8, 0xffef6c00, 0xff7b4dff,
            0xff0097a7, 0xff2e7d5b, 0xffd81b60, 0xff5d6b82, 0xff455066, 0xff8e2f3c};
        for (int i = 0; i < apps.length; i++)
            library.add(new Item(32 + (i % 4) * 243, 102 + (i / 4) * 164, 230, 152,
                apps[i][0], apps[i][1], apps[i][2], colors[i]));
        String[][] keys = {{"ipd-", "IPD -"}, {"ipd+", "IPD +"}, {"fov-", "FOV -"}, {"fov+", "FOV +"},
            {"lens-", "Lente -"}, {"lens+", "Lente +"}, {"size-", "M\u00E3o -"}, {"size+", "M\u00E3o +"},
            {"quality", "Qualidade"}, {"fast", "Modo r\u00E1pido"}, {"light-", "Brilho -"}, {"light+", "Brilho +"},
            {"zoom-", "Zoom -"}, {"zoom+", "Zoom +"}, {"contrast-", "Contraste -"}, {"contrast+", "Contraste +"}};
        for (int i = 0; i < keys.length; i++)
            settings.add(new Item(32 + (i % 4) * 243, 108 + (i / 4) * 120, 230, 104,
                keys[i][0], keys[i][1], "", 0x22ffffff));
        String[][] bar = {{"library", "\u25A6"}, {"youtube", "\u25B6"}, {"instagram", "Ig"}, {"netflix", "N"},
            {"browser", "\u25CD"}, {"pass", "\u25C9"}, {"settings", "\u2699"}, {"recenter", "\u25CE"}, {"close", "\u2715"}};
        for (int i = 0; i < bar.length; i++)
            dock.add(new Item(236 + i * 84, 628, 74, 74, bar[i][0], "", bar[i][1], 0x2effffff));
        String[][] webBar = {{"library", "\u25A6"}, {"back", "\u2190"}, {"keyboard", "Aa"}, {"youtube", "\u25B6"},
            {"instagram", "Ig"}, {"browser", "\u25CD"}, {"recenter", "\u25CE"}, {"close", "\u2715"}};
        for (int i = 0; i < webBar.length; i++)
            webDock.add(new Item(278 + i * 88, 628, 74, 74, webBar[i][0], "", webBar[i][1], 0x2effffff));
    }

    private List<Item> page() {
        if (webPage) return java.util.Collections.emptyList();
        return settingsPage ? settings : visibleApps();
    }

    private List<Item> bar() { return webPage ? webDock : dock; }

    /** Ação sob (x,y), ou null. "web" é a área do site. */
    String hit(float x, float y) {
        if (webPage && x >= 12 && x < 12 + WebWindow.W && y >= 64 && y < 64 + WebWindow.H) return "web";
        if (!webPage && !settingsPage && search.rect.contains(x,y)) return "search";
        if (!webPage && !settingsPage) { for (Item i : categories) if (i.rect.contains(x,y)) return i.action; }
        for (Item i : page()) if (i.rect.contains(x, y)) return i.action;
        for (Item i : bar()) if (i.rect.contains(x, y)) return i.action;
        return null;
    }

    void draw(String clock, String status, String warning, String hover) {
        bitmap.eraseColor(Color.TRANSPARENT);
        if (!webPage && !settingsPage) { drawLibrary(clock, status, warning, hover); return; }
        box(0, 0, W, 600, 40, 0x4dffffff); // borda de vidro
        paint.setShader(new LinearGradient(0, 0, 0, 600, 0xe52b405c, 0xf0141e30, Shader.TileMode.CLAMP));
        box(3, 3, W - 3, 597, 38, 0xe51b2638);
        paint.setShader(null);
        text(webPage ? "Web" : settingsPage ? "Configura\u00E7\u00F5es" : "Mobilefy  /  Apps", 36, 52, 32, Color.WHITE, Paint.Align.LEFT);
        if (!webPage && !settingsPage) {
            RectF r = search.rect;
            box(r.left, r.top, r.right, r.bottom, 26, "search".equals(hover) ? 0x55ffffff : search.color);
            text(search.label, r.left + 24, r.top + 35, 23, 0xffb9c0d0, Paint.Align.LEFT);
        }
        // Na página web a linha de cima é a única livre.
        float line = webPage ? 44 : 90;
        text(status, W - 36, line, 18, 0xff9aa3b8, Paint.Align.RIGHT);
        boolean tip = warning.isEmpty();
        text(tip ? "Mire com a gota e junte polegar + indicador para clicar" : warning,
            webPage ? 130 : 36, line, 19, tip ? 0xff7fb0ff : 0xffffb020, Paint.Align.LEFT);
        for (Item i : page()) {
            boolean on = i.action.equals(hover);
            float grow = on ? 5 : 0;
            RectF r = new RectF(i.rect.left - grow, i.rect.top - grow, i.rect.right + grow, i.rect.bottom + grow);
            if (on) box(r.left - 4, r.top - 4, r.right + 4, r.bottom + 4, 26, 0xffffffff);
            if (settingsPage) {
                box(r.left, r.top, r.right, r.bottom, 22, on ? 0xff1877f2 : 0xff2b303d);
                text(i.label, r.centerX(), r.centerY() + 10, 28, Color.WHITE, Paint.Align.CENTER);
                continue;
            }
            paint.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom, 0x99506480, 0xd5223045, Shader.TileMode.CLAMP));
            box(r.left, r.top, r.right, r.bottom, 28, 0xd5223045);
            paint.setShader(null);
            if (!icons.containsKey(i.action)) box(r.centerX() - 46, r.top + 16, r.centerX() + 46, r.top + 108, 26, i.color);
            icon(i, r.centerX(), r.top + 62, 44, 54);
            text(i.label, r.centerX(), r.bottom - 16, 21, Color.WHITE, Paint.Align.CENTER);
        }
        box(24, 615, W - 24, 715, 50, 0xed26364e);
        int space = clock.indexOf(' ');
        text(space > 0 ? clock.substring(0, space) : clock, 62, 662, 30, Color.WHITE, Paint.Align.LEFT);
        text(space > 0 ? clock.substring(space).trim() : "", 62, 690, 19, 0xffb7cce8, Paint.Align.LEFT);
        text(profile.length()>12 ? profile.substring(0,12) : profile, 145, 690, 16, 0xffb7cce8, Paint.Align.CENTER);
        for (Item i : bar()) {
            RectF r = i.rect;
            box(r.left, r.top, r.right, r.bottom, 37, i.action.equals(hover) ? 0xff1877f2 : i.color);
            icon(i, r.centerX(), r.centerY(), 27, 32);
        }
    }

    private void drawLibrary(String clock, String status, String warning, String hover) {
        box(4, 4, W-4, 604, 34, 0x557b9bc5);
        paint.setShader(new LinearGradient(0,0,W,600,0xf022344e,0xfa101722,Shader.TileMode.CLAMP));
        box(7,7,W-7,601,32,0xff182536); paint.setShader(null);
        box(18,132,204,565,25,0x40101929);
        box(740,23,990,75,24,"search".equals(hover)?0xff397af5:0xff304159);
        text("Pesquisar na web",865,56,20,Color.WHITE,Paint.Align.CENTER);
        text("Biblioteca", W/2f, 55, 34, Color.WHITE, Paint.Align.CENTER);
        text("MOBILEFY", 32, 55, 20, 0xffdbe5ef, Paint.Align.LEFT);
        text("Todos os recursos", W/2f, 91, 19, 0xffe1e7ef, Paint.Align.CENTER);
        for (Item i : categories) {
            RectF r=i.rect; boolean selected=i.action.equals("cat:"+category);
            box(r.left,r.top,r.right,r.bottom,24,selected?0xfff0f2f5:i.action.equals(hover)?0x66ffffff:0x18000000);
            text(i.label,r.left+15,r.centerY()+7,21,selected?0xff15202d:Color.WHITE,Paint.Align.LEFT);
        }
        for (Item i : visibleApps()) {
            RectF r=i.rect; float x=r.centerX(), y=r.top+51; boolean on=i.action.equals(hover);
            box(r.left,r.top,r.right,r.bottom,20,on?0xff385c91:0x263f5879);
            if(on) { paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(3); paint.setColor(0xff91c4ff); canvas.drawRoundRect(r,20,20,paint); paint.setStyle(Paint.Style.FILL); }
            if(!icons.containsKey(i.action)) {
                paint.setShader(new LinearGradient(x-45,y-45,x+45,y+45,i.color,darker(i.color),Shader.TileMode.CLAMP));
                box(x-45,y-45,x+45,y+45,23,i.color); paint.setShader(null);
            }
            icon(i,x,y,45,48);
            text(i.label,x,r.top+120,19,Color.WHITE,Paint.Align.CENTER);
        }
        text(warning.isEmpty()?"Aponte e junte polegar + indicador  •  "+status:warning, W/2f, 586, 17, warning.isEmpty()?0xffdbe5ef:0xffffd080, Paint.Align.CENTER);
        box(24,615,W-24,715,48,0xf0202d40);
        text(clock,38,657,21,Color.WHITE,Paint.Align.LEFT);
        text(profile.length()>15?profile.substring(0,15):profile,38,688,17,0xffdbe5ef,Paint.Align.LEFT);
        for(Item i: dock) {
            RectF r=i.rect; boolean active=i.action.equals("library")||i.action.equals(hover);
            box(r.left,r.top,r.right,r.bottom,37,active?0xff397af5:0x25ffffff);
            icon(i,r.centerX(),r.centerY(),27,32);
        }
    }

    private void icon(Item i, float x, float y, int half, float size) {
        android.graphics.drawable.Drawable d = icons.get(i.action);
        if (d == null) {
            if (!Icons.draw(canvas, paint, i.action, x, y, size)) text(i.icon, x, y + size * .36f, size, Color.WHITE, Paint.Align.CENTER);
        } else {
            d.setBounds((int) x - half, (int) y - half, (int) x + half, (int) y + half);
            d.draw(canvas);
        }
    }

    private static int darker(int c) {
        return Color.argb(255, Color.red(c) * 11 / 20, Color.green(c) * 11 / 20, Color.blue(c) * 11 / 20);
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
