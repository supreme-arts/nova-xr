package com.novaxr;

import android.graphics.*;

/** Janela flutuante do sistema, desenhada em um bitmap 1024x640. */
final class Hud {
    static final int W = 1024, H = 640, BAR = 110;
    static final String[] BUTTONS = {
        "Maos", "Passthrough", "Recentrar", "Reiniciar caixas",
        "IPD -", "IPD +", "FOV -", "FOV +",
        "Lente -", "Lente +", "Mao -", "Mao +",
        "Qualidade", "Cor", "Fechar menu", "Sair"
    };
    final Bitmap bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
    private final Canvas canvas = new Canvas(bitmap);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    /** Índice do botão sob (x,y), ou -1. */
    int hit(float x, float y) {
        if (y < 200 || x < 0 || x >= W) return -1;
        int i = (int) (x / 256) + 4 * (int) ((y - 200) / 108);
        return i < BUTTONS.length ? i : -1;
    }

    void draw(String status, String info, String warning, int hover) {
        bitmap.eraseColor(Color.TRANSPARENT);
        paint.setColor(0xd9080a12);
        canvas.drawRoundRect(0, 0, W, H, 36, 36, paint);
        paint.setColor(0xff1677ff);
        canvas.drawRect(40, BAR, W - 40, BAR + 4, paint);
        text("NOVA XR", 40, 75, 56, Color.WHITE);
        text(status, 360, 70, 30, Color.WHITE);
        text(info, 40, 155, 28, 0xffb8c7e0);
        text(warning, 40, 190, 28, 0xffffb020);
        for (int i = 0; i < BUTTONS.length; i++) {
            float x = (i % 4) * 256 + 10, y = 200 + (i / 4) * 108 + 8;
            paint.setColor(i == hover ? 0xff1677ff : 0x40ffffff);
            canvas.drawRoundRect(x, y, x + 236, y + 92, 24, 24, paint);
            text(BUTTONS[i], x + 18, y + 56, 27, Color.WHITE);
        }
    }

    void splash(String sensors, float t) {
        bitmap.eraseColor(Color.TRANSPARENT);
        paint.setColor(0xff000000);
        canvas.drawRoundRect(0, 0, W, H, 36, 36, paint);
        text("NOVA XR", 290, 270, 100, Color.WHITE);
        text("Virtual Reality. Beyond Limits.", 270, 350, 36, 0xff6aa8ff);
        paint.setColor(0xff1677ff);
        canvas.drawRect(270, 390, 270 + 484 * Math.min(1, t), 398, paint);
        text(sensors, 60, 520, 28, Color.WHITE);
        text("Fique sentado ou em area livre. Voltar = sair.", 60, 580, 28, 0xffffb020);
    }

    private void text(String s, float x, float y, float size, int color) {
        paint.setTextSize(size);
        paint.setColor(color);
        canvas.drawText(s, x, y, paint);
    }
}
