package com.novaxr;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import java.util.ArrayList;
import java.util.List;

/** Teclado flutuante usado com a pinça. */
final class Keyboard {
    static final int W = 1024, H = 360;
    final Bitmap bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
    private final Canvas canvas = new Canvas(bitmap);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<RectF> rects = new ArrayList<>();
    private final List<String> keys = new ArrayList<>();
    private boolean upper, digits, accents;
    private String pressed;
    private long pressedAt;
    private String hovered;

    Keyboard() { layout(); }

    private void layout() {
        rects.clear();
        keys.clear();
        String[] rows = accents ? new String[]{"áàâãéêíóôõ", "úüçÁÀÂÃÉÊÍ", "ÓÔÕÚÜÇ.,?"} : digits ? new String[]{"1234567890", "@#$_&-+()/", "*\"':;!?=%"}
            : new String[]{"qwertyuiop", "asdfghjkl\u00E7", "zxcvbnm,.?"};
        for (int r = 0; r < rows.length; r++)
            for (int i = 0; i < rows[r].length(); i++) {
                String k = rows[r].substring(i, i + 1);
                add(upper ? k.toUpperCase() : k, 12 + i * 100 + (10 - rows[r].length()) * 50, 12 + r * 86, 94);
            }
        add("SHIFT", 12, 270, 140);
        add("123", 158, 270, 120);
        add("ACC", 284, 270, 100);
        add("SPACE", 390, 270, 254);
        add("DEL", 650, 270, 120);
        add("ENTER", 776, 270, 140);
        add("HIDE", 922, 270, 90);
    }

    private void add(String key, float x, float y, float w) {
        keys.add(key);
        rects.add(new RectF(x, y, x + w, y + 80));
    }

    void shift() { upper = !upper; layout(); }

    void numbers() { digits = !digits; accents = false; layout(); }
    void accents() { accents = !accents; digits = false; layout(); }
    void pressed(String key) { pressed = key; pressedAt = android.os.SystemClock.uptimeMillis(); }

    void hover(String key) { hovered = key; }

    String hit(float x, float y) {
        for (int i = 0; i < rects.size(); i++) if (rects.get(i).contains(x, y)) return keys.get(i);
        return null;
    }

    void draw() {
        bitmap.eraseColor(Color.TRANSPARENT);
        paint.setColor(0xfa101827);
        canvas.drawRoundRect(0, 0, W, H, 30, 30, paint);
        paint.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < rects.size(); i++) {
            RectF r = rects.get(i);
            String k = keys.get(i);
            paint.setColor(k.equals(pressed) && android.os.SystemClock.uptimeMillis()-pressedAt < 180 ? 0xff19b99a : k.equals(hovered) ? 0xff397af5 : 0xff28364b);
            canvas.drawRoundRect(r, 16, 16, paint);
            paint.setColor(Color.WHITE);
            paint.setTextSize(k.length() == 1 ? 40 : 26);
            String label = k.equals("SPACE") ? "espaço" : k.equals("DEL") ? "⌫" : k.equals("ENTER") ? "↵"
                : k.equals("HIDE") ? "\u2715" : k.equals("SHIFT") ? "\u21E7" : k.equals("ACC") ? "áé" : k.equals("123") && digits ? "ABC" : k;
            canvas.drawText(label, r.centerX(), r.centerY() + 13, paint);
        }
    }
}
