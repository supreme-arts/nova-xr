package com.novaxr.core;

/** Filtro One Euro: tira o tremor parado sem atrasar movimentos rápidos. */
public final class OneEuro {
    private final float minCutoff, beta;
    private float x, dx;
    private boolean started;

    public OneEuro(float minCutoff, float beta) { this.minCutoff = minCutoff; this.beta = beta; }

    private static float alpha(float cutoff, float dt) {
        float tau = (float) (1 / (2 * Math.PI * cutoff));
        return 1 / (1 + tau / dt);
    }

    public float filter(float value, float dt) {
        if (!started) { started = true; x = value; dx = 0; return value; }
        if (dt <= 0) return x;
        dx += alpha(1, dt) * ((value - x) / dt - dx);
        x += alpha(minCutoff + beta * Math.abs(dx), dt) * (value - x);
        return x;
    }

    public void reset() { started = false; }
}
