package com.novaxr.core;

/** Gestos de UMA mão, com histerese e tempo mínimo contra acionamentos acidentais. */
public final class Gestures {
    public boolean pinch, fist, open, point, palmUp;
    public boolean pinchStarted, menuTriggered;
    /** Pinça do polegar com médio, anelar e mínimo (botões dos controles). */
    public boolean middle, ring, little;
    /** Mão em forma de arma: indicador esticado, outros recolhidos. fired = polegar acabou de descer. */
    public boolean gun, fired;
    private boolean cocked;

    private long pinchSince = -1, palmSince = -1;
    private boolean menuLatched;

    private static boolean extended(V3[] p, int tip, int pip) {
        return p[tip].dist(p[0]) > p[pip].dist(p[0]) * 1.15f;
    }

    /** p: 21 pontos no referencial do mundo; right: mão direita; now em ms. */
    public void update(V3[] p, boolean right, long now) {
        float palm = Math.max(p[0].dist(p[9]), 0.01f);
        boolean i = extended(p, 8, 6), m = extended(p, 12, 10), r = extended(p, 16, 14), l = extended(p, 20, 18);
        fist = !i && !m && !r && !l && p[8].dist(p[0]) < palm * 1.1f;
        open = i && m && r && l;
        point = i && !m && !r && !l;

        float d = p[4].dist(p[8]) / palm;
        boolean raw = !fist && d < (pinch ? 0.50f : 0.32f);
        pinchStarted = false;
        if (!raw) { pinch = false; pinchSince = -1; }
        else if (!pinch) {
            if (pinchSince < 0) pinchSince = now;
            if (now - pinchSince >= 60) { pinch = true; pinchStarted = true; }
        }
        middle = !fist && !pinch && p[4].dist(p[12]) / palm < 0.32f;
        ring = !fist && !pinch && p[4].dist(p[16]) / palm < 0.32f;
        little = !fist && !pinch && p[4].dist(p[20]) / palm < 0.32f;

        gun = i && !m && !r && !l;
        float thumb = p[4].dist(p[5]) / palm;
        fired = false;
        if (!gun) cocked = false;
        else if (thumb > 0.55f) cocked = true;
        else if (cocked && thumb < 0.38f) { fired = true; cocked = false; }

        V3 n = p[5].sub(p[0]).cross(p[17].sub(p[0])).norm();
        palmUp = open && (right ? n.y : -n.y) > 0.7f;
        menuTriggered = false;
        if (!palmUp) { palmSince = -1; menuLatched = false; }
        else {
            if (palmSince < 0) palmSince = now;
            if (!menuLatched && now - palmSince >= 700) { menuTriggered = true; menuLatched = true; }
        }
    }

    public void reset() {
        pinch = fist = open = point = palmUp = pinchStarted = menuTriggered = middle = ring = little = false;
        pinchSince = palmSince = -1;
        menuLatched = false;
        gun = fired = cocked = false;
    }
}
