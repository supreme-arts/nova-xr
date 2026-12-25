package com.novaxr;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** Ícones próprios em traço, desenhados numa grade de -10 a 10. */
final class Icons {
    private Icons() {}

    /** Desenha o ícone e devolve true; false se não houver desenho para o nome. */
    static boolean draw(Canvas c, Paint p, String name, float x, float y, float size) {
        float u = size / 20;
        p.setColor(0xffffffff);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.8f * u);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        boolean found = true;
        switch (name) {
            case "browser":
                c.drawCircle(x, y, 9 * u, p);
                c.drawLine(x - 9 * u, y, x + 9 * u, y, p);
                c.drawArc(new RectF(x - 4.5f * u, y - 9 * u, x + 4.5f * u, y + 9 * u), 0, 360, false, p);
                break;
            case "range":
                c.drawCircle(x, y, 9 * u, p);
                c.drawCircle(x, y, 5 * u, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(x, y, 1.8f * u, p);
                break;
            case "boxes":
                box(c, p, x - 5 * u, y + 4 * u, u);
                box(c, p, x + 5 * u, y + 4 * u, u);
                box(c, p, x, y - 5 * u, u);
                break;
            case "library":
                for (int i = -1; i <= 1; i += 2)
                    for (int j = -1; j <= 1; j += 2)
                        c.drawRoundRect(new RectF(x + i * 5 * u - 3.5f * u, y + j * 5 * u - 3.5f * u,
                            x + i * 5 * u + 3.5f * u, y + j * 5 * u + 3.5f * u), 1.5f * u, 1.5f * u, p);
                break;
            case "env":
                c.drawCircle(x + 4 * u, y - 5 * u, 2.6f * u, p);
                path(c, p, x, y, u, false, -10, 8, -3, -2, 2, 5, 5, 1, 10, 8, -10, 8);
                break;
            case "pass":
                path(c, p, x, y, u, false, -10, 0, -5, -5, 0, -6.5f, 5, -5, 10, 0, 5, 5, 0, 6.5f, -5, 5, -10, 0);
                c.drawCircle(x, y, 3 * u, p);
                break;
            case "hands":
                for (int i = 0; i < 4; i++) c.drawLine(x + (-4.5f + i * 3) * u, y, x + (-4.5f + i * 3) * u,
                    y + (i == 1 || i == 2 ? -9 : -7) * u, p);
                path(c, p, x, y, u, false, -4.5f, 0, -4.5f, 5, -1, 9, 3, 9, 4.5f, 5, 4.5f, 0);
                c.drawLine(x - 4.5f * u, y + 4 * u, x - 9 * u, y - 1 * u, p);
                break;
            case "reset":
                c.drawArc(new RectF(x - 8 * u, y - 8 * u, x + 8 * u, y + 8 * u), -30, 290, false, p);
                path(c, p, x, y, u, false, 2, -10, 7, -5.5f, 1, -3);
                break;
            case "settings":
                c.drawCircle(x, y, 3 * u, p);
                c.drawCircle(x, y, 6.8f * u, p);
                for (int i = 0; i < 8; i++) {
                    float cos = (float) Math.cos(i * Math.PI / 4), sin = (float) Math.sin(i * Math.PI / 4);
                    c.drawLine(x + cos * 7 * u, y + sin * 7 * u, x + cos * 9.5f * u, y + sin * 9.5f * u, p);
                }
                break;
            case "exit":
                c.drawArc(new RectF(x - 8 * u, y - 7 * u, x + 8 * u, y + 9 * u), -55, 290, false, p);
                c.drawLine(x, y - 10 * u, x, y, p);
                break;
            case "recenter":
                c.drawCircle(x, y, 6 * u, p);
                for (int i = -1; i <= 1; i += 2) {
                    c.drawLine(x + i * 6 * u, y, x + i * 10 * u, y, p);
                    c.drawLine(x, y + i * 6 * u, x, y + i * 10 * u, p);
                }
                break;
            case "close":
                c.drawLine(x - 6 * u, y - 6 * u, x + 6 * u, y + 6 * u, p);
                c.drawLine(x + 6 * u, y - 6 * u, x - 6 * u, y + 6 * u, p);
                break;
            case "back":
                c.drawLine(x - 8 * u, y, x + 8 * u, y, p);
                path(c, p, x, y, u, false, -2, -6, -8, 0, -2, 6);
                break;
            default:
                found = false;
        }
        p.setStyle(Paint.Style.FILL);
        return found;
    }

    private static void box(Canvas c, Paint p, float x, float y, float u) {
        c.drawRoundRect(new RectF(x - 4 * u, y - 4 * u, x + 4 * u, y + 4 * u), u, u, p);
    }

    private static void path(Canvas c, Paint p, float x, float y, float u, boolean close, float... pts) {
        Path path = new Path();
        path.moveTo(x + pts[0] * u, y + pts[1] * u);
        for (int i = 2; i < pts.length; i += 2) path.lineTo(x + pts[i] * u, y + pts[i + 1] * u);
        if (close) path.close();
        c.drawPath(path, p);
    }
}
