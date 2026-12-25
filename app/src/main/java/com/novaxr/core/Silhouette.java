package com.novaxr.core;

/** Triângulos (x,y,z em coordenadas de tela) da silhueta da mão e do cursor em gota. */
public final class Silhouette {
    private Silhouette() {}

    /** {ponto A, ponto B, raio em metros}. O ponto 21 é o antebraço. */
    private static final float[][] LIMBS = {
        {21,0,.028f}, {0,1,.019f}, {1,2,.0145f}, {2,3,.012f}, {3,4,.0105f},
        {0,5,.019f}, {5,6,.0108f}, {6,7,.0098f}, {7,8,.0088f},
        {0,9,.020f}, {9,10,.0112f}, {10,11,.010f}, {11,12,.009f},
        {0,13,.019f}, {13,14,.0105f}, {14,15,.0095f}, {15,16,.0085f},
        {0,17,.016f}, {17,18,.0095f}, {18,19,.0085f}, {19,20,.0078f},
        {5,9,.013f}, {9,13,.013f}, {13,17,.012f}, {1,5,.011f}};
    private static final int[] PALM = {0, 1, 5, 9, 13, 17};
    private static final int SEG = 14;
    public static final int MAX_FLOATS = 30000;

    /**
     * xy: 22 pontos em unidades verticais de tela; scale: metros -> tela por ponto;
     * grow: folga do contorno em metros. Devolve quantos floats escreveu a partir de n.
     */
    public static int hand(float[] xy, float[] scale, float grow, float aspect, float z, float[] out, int n) {
        for (float[] limb : LIMBS) {
            int a = (int) limb[0], b = (int) limb[1];
            n = capsule(xy[a*2], xy[a*2+1], (limb[2] + grow) * scale[a],
                        xy[b*2], xy[b*2+1], (limb[2] + grow) * scale[b], aspect, z, out, n);
        }
        for (int i = 1; i + 1 < PALM.length; i++)
            for (int k : new int[]{PALM[0], PALM[i], PALM[i + 1]})
                n = put(out, n, xy[k*2], xy[k*2+1], aspect, z);
        return n;
    }

    public static int capsule(float ax, float ay, float ar, float bx, float by, float br,
                              float aspect, float z, float[] out, int n) {
        float dx = bx - ax, dy = by - ay, l = Math.max((float) Math.hypot(dx, dy), 1e-6f);
        float px = -dy / l, py = dx / l;
        n = put(out, n, ax + px*ar, ay + py*ar, aspect, z);
        n = put(out, n, ax - px*ar, ay - py*ar, aspect, z);
        n = put(out, n, bx - px*br, by - py*br, aspect, z);
        n = put(out, n, ax + px*ar, ay + py*ar, aspect, z);
        n = put(out, n, bx - px*br, by - py*br, aspect, z);
        n = put(out, n, bx + px*br, by + py*br, aspect, z);
        n = circle(ax, ay, ar, aspect, z, out, n);
        return circle(bx, by, br, aspect, z, out, n);
    }

    public static int circle(float x, float y, float r, float aspect, float z, float[] out, int n) {
        for (int i = 0; i < SEG; i++) {
            double t0 = 2 * Math.PI * i / SEG, t1 = 2 * Math.PI * (i + 1) / SEG;
            n = put(out, n, x, y, aspect, z);
            n = put(out, n, x + r * (float) Math.cos(t0), y + r * (float) Math.sin(t0), aspect, z);
            n = put(out, n, x + r * (float) Math.cos(t1), y + r * (float) Math.sin(t1), aspect, z);
        }
        return n;
    }

    /** Gota: círculo embaixo e ponta para cima. */
    public static int drop(float x, float y, float r, float aspect, float z, float[] out, int n) {
        n = circle(x, y, r, aspect, z, out, n);
        n = put(out, n, x - r * .87f, y + r * .5f, aspect, z);
        n = put(out, n, x + r * .87f, y + r * .5f, aspect, z);
        return put(out, n, x, y + r * 2.2f, aspect, z);
    }

    private static int put(float[] out, int n, float x, float y, float aspect, float z) {
        out[n] = x / aspect; out[n+1] = y; out[n+2] = z;
        return n + 3;
    }
}
