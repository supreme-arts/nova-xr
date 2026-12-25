package com.novaxr.core;

/** Orientação da cabeça. Matrizes 3x3 em ordem de linhas, olho -> mundo (Y para cima). */
public final class Head {
    private Head() {}

    /** r: matriz do sensor (aparelho -> leste/norte/cima). flipped: paisagem invertida. */
    public static float[] fromSensor(float[] r, boolean flipped) {
        float s = flipped ? -1 : 1;
        float[] m = {0, s, 0,  -s, 0, 0,  0, 0, 1};
        float[] c = {1, 0, 0,  0, 0, 1,  0, -1, 0};
        return mul(c, mul(r, m));
    }

    public static float yaw(float[] h) {
        V3 f = rotate(h, new V3(0, 0, -1));
        return (float) Math.atan2(-f.x, -f.z);
    }

    public static float[] recenter(float[] h, float yaw0) {
        float c = (float) Math.cos(-yaw0), s = (float) Math.sin(-yaw0);
        return mul(new float[]{c, 0, s,  0, 1, 0,  -s, 0, c}, h);
    }

    public static float[] mul(float[] a, float[] b) {
        float[] o = new float[9];
        for (int i = 0; i < 3; i++)
            for (int j = 0; j < 3; j++)
                for (int k = 0; k < 3; k++) o[i * 3 + j] += a[i * 3 + k] * b[k * 3 + j];
        return o;
    }

    public static V3 rotate(float[] h, V3 v) {
        return new V3(h[0] * v.x + h[1] * v.y + h[2] * v.z,
                      h[3] * v.x + h[4] * v.y + h[5] * v.z,
                      h[6] * v.x + h[7] * v.y + h[8] * v.z);
    }
}
