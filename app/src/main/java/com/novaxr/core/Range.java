package com.novaxr.core;

/** Campo de tiro: alvos no espaço, rodada de 45 segundos. */
public final class Range {
    public static final float RADIUS = 0.09f, ROUND = 45;
    public final V3[] targets = new V3[5];
    public int score, shots, best;
    public float left;
    private int seed = 7;

    public void start() {
        score = shots = 0;
        left = ROUND;
        for (int i = 0; i < targets.length; i++) targets[i] = spawn();
    }

    public void step(float dt) {
        if (left <= 0) return;
        left = Math.max(0, left - dt);
        if (left == 0) best = Math.max(best, score);
    }

    /** dir deve ser unitário. Devolve o índice do alvo atingido ou -1. */
    public int shoot(V3 origin, V3 dir) {
        if (left <= 0) return -1;
        shots++;
        int hit = -1;
        float nearest = Float.MAX_VALUE;
        for (int i = 0; i < targets.length; i++) {
            V3 to = targets[i].sub(origin);
            float along = to.x * dir.x + to.y * dir.y + to.z * dir.z;
            float off = (float) Math.sqrt(Math.max(0, to.len() * to.len() - along * along));
            if (along > 0 && off < RADIUS * 1.25f && along < nearest) { nearest = along; hit = i; }
        }
        if (hit >= 0) { score++; targets[hit] = spawn(); }
        return hit;
    }

    private float next() {
        seed = seed * 1103515245 + 12345;
        return ((seed >>> 8) & 1023) / 1023f;
    }

    private V3 spawn() {
        return new V3(-1.1f + 2.2f * next(), -0.35f + 0.9f * next(), -2.2f - next());
    }
}
