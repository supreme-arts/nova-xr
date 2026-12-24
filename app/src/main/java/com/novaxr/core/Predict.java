package com.novaxr.core;

/** Compensa o atraso da câmera projetando cada ponto um pouco à frente. */
public final class Predict {
    private Predict() {}

    /** dt: tempo entre os dois quadros; lead: atraso a compensar (segundos). */
    public static V3[] ahead(V3[] previous, V3[] current, float dt, float lead) {
        if (previous == null || dt <= 0 || dt > 0.15f) return current;
        lead = Math.max(0, Math.min(lead, 0.06f));
        V3[] out = new V3[current.length];
        for (int i = 0; i < current.length; i++) {
            V3 step = current[i].sub(previous[i]).mul(lead / dt);
            float length = step.len();
            if (length > 0.03f) step = step.mul(0.03f / length); // limita saltos a 3 cm
            out[i] = current[i].add(step);
        }
        return out;
    }
}
