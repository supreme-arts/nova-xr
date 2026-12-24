package com.novaxr.core;

/** Faz a mão se mover a cada quadro da tela, projetando o movimento entre as detecções da câmera. */
public final class HandMotion {
    private V3[] last, shown;
    private final V3[] velocity = new V3[21];
    private float time, latency;

    /** Nova detecção. t = instante (s) em que chegou; delay = idade da imagem (s). */
    public void observe(V3[] points, float t, float delay) {
        float dt = t - time;
        for (int i = 0; i < 21; i++) {
            V3 v = last == null || dt <= 0 || dt > 0.2f ? new V3(0, 0, 0) : points[i].sub(last[i]).mul(1 / dt);
            velocity[i] = velocity[i] == null || last == null ? v : velocity[i].mul(0.35f).add(v.mul(0.65f));
        }
        last = points.clone();
        time = t;
        latency = delay;
    }

    /** Posição a desenhar agora. dt = tempo desde o quadro anterior da tela. */
    public V3[] sample(float now, float dt) {
        if (last == null) return null;
        float lead = Math.max(0, Math.min(now - time + latency, 0.11f));
        float blend = 1 - (float) Math.exp(-dt / 0.012f);
        V3[] out = new V3[21];
        for (int i = 0; i < 21; i++) {
            V3 step = velocity[i].mul(lead);
            float speed = velocity[i].len();
            // Parado: não projeta, para não amplificar tremor.
            if (speed < 0.06f) step = step.mul(speed / 0.06f);
            float length = step.len();
            if (length > 0.05f) step = step.mul(0.05f / length);
            V3 target = last[i].add(step);
            out[i] = shown == null ? target : shown[i].add(target.sub(shown[i]).mul(blend));
        }
        shown = out;
        return out;
    }

    public void reset() { last = null; shown = null; }
}
