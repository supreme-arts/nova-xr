package com.novaxr.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Controles NOVA traçados sobre a imagem de referência do autor (coordenadas em pixels).
 * Eixos locais: a = direita, b = para quem olha a face, c = frente (metros).
 * Direito: branco com aro. Esquerdo: preto com coroa e touchpad.
 */
public final class ControllerModel {
    public static final int BODY = 0, TRIGGER = 1, GRIP = 2, A = 3, B = 4, STICK = 5, MENU = 6, PAD = 7, SYSTEM = 8;
    /** Células do atlas; as duas últimas são os logotipos (assets). */
    public static final String[] GLYPHS = {"X", "Y", "A", "B", "N", "\u2261", "\u2302", "o", "logo_right.png", "logo_left.png"};
    private static final float K = 0.00025f; // metros por pixel da referência

    public static final class Part {
        public final float[] data; // por vértice: posição (3) + normal (3)
        public final float[] color;
        public final int id;
        Part(List<Float> v, float[] color, int id) {
            data = new float[v.size()];
            for (int i = 0; i < data.length; i++) data[i] = v.get(i);
            this.color = color;
            this.id = id;
        }
    }

    public static final class Label {
        public final int glyph, id;
        public final float a, b, c, size;
        Label(int glyph, float a, float b, float c, float size, int id) {
            this.glyph = glyph; this.a = a; this.b = b; this.c = c; this.size = size; this.id = id;
        }
    }

    public final List<Part> parts = new ArrayList<>();
    public final List<Label> labels = new ArrayList<>();
    private final float cx, cy;

    private ControllerModel(float cx, float cy) { this.cx = cx; this.cy = cy; }

    private float a(float px) { return (px - cx) * K; }
    private float c(float py) { return (cy - py) * K; }

    private static final float[] WHITE = {.61f, .65f, .78f}, FACE = {.055f, .065f, .10f}, BLACK = {.04f, .04f, .05f},
        HOLE = {.004f, .004f, .006f}, KNOB = {.115f, .125f, .17f}, PADC = {.14f, .14f, .165f}, RING = {.07f, .08f, .12f};

    public static ControllerModel right() {
        ControllerModel m = new ControllerModel(790, 530);
        // Aro: faixa branca por fora e faixa escura por dentro, atrás da face.
        float[][] outer = {{634,322},{621,268},{632,228},{662,190},{718,166},{776,155},{840,158},{900,174},{940,205},{956,248},{955,305}};
        float[][] middle = {{646,318},{640,268},{650,238},{682,213},{732,198},{794,193},{852,198},{906,213},{934,236},{944,268},{941,312}};
        float[][] inner = {{660,312},{656,272},{668,252},{698,229},{742,214},{798,208},{850,213},{896,229},{922,248},{930,274},{926,316}};
        outer = smooth(outer, false); middle = smooth(middle, false); inner = smooth(inner, false);
        m.band(outer, middle, -.004f, .008f, WHITE);
        m.band(middle, inner, -.004f, .005f, RING);
        // Corpo e punho.
        m.loft(new float[][]{{430,690,890,.30f},{470,708,880,.38f},{500,711,882,.44f},{560,713,881,.46f},{600,716,880,.47f},
            {660,724,879,.47f},{700,736,873,.46f},{735,750,858,.44f},{758,776,842,.38f},{772,802,822,.25f}}, -.004f, WHITE, BODY);
        float[][] shell = {{631,335},{641,304},{668,278},{718,263},{800,258},{878,269},{935,298},{954,345},{944,388},{919,432},
            {890,466},{862,492},{712,492},{690,452},{656,408},{636,372}};
        m.prism(smooth(shell, true), -.004f, .006f, WHITE, BODY);
        float[][] face = {{633,326},{660,290},{712,265},{790,258},{868,269},{924,296},{948,330},{938,380},{906,428},{862,458},
            {805,467},{740,458},{690,426},{652,382},{635,345}};
        m.prism(smooth(face, true), .006f, .0095f, FACE, BODY);
        // Analógico: base, haste e topo côncavo.
        m.disc(715, 332, 49, 45, .0095f, .0115f, HOLE, BODY);
        m.disc(716, 326, 27, 26, .0115f, .019f, FACE, STICK);
        m.disc(716, 308, 41, 34, .019f, .024f, KNOB, STICK);
        m.disc(716, 308, 31, 25, .024f, .0245f, FACE, STICK);
        int[][] at = {{810,340},{858,304},{864,375},{912,338},{813,432},{728,398}};
        int[] ids = {BODY, BODY, A, B, SYSTEM, MENU};
        for (int i = 0; i < 6; i++) {
            m.disc(at[i][0], at[i][1], 22, 19, .0095f, .013f, RING, ids[i]);
            m.label(i, at[i][0], at[i][1], .0132f, 26, ids[i]);
        }
        m.label(8, 819, 648, .0062f, 106, BODY);
        m.disc(792, 300, 34, 48, -.022f, -.012f, KNOB, TRIGGER); // gatilho, por trás
        m.disc(716, 560, 14, 55, -.012f, -.004f, KNOB, GRIP);
        return m;
    }

    public static ControllerModel left() {
        ControllerModel m = new ControllerModel(398, 580);
        // Silhueta da coroa alargada e do cabo afilado.
        m.loft(new float[][]{{268,340,455,.20f},{284,321,480,.22f},{310,304,497,.24f},{343,286,514,.24f},{357,290,510,.26f},
            {380,309,478,.34f},{410,320,463,.40f},{450,326,456,.44f},{560,330,453,.46f},{650,336,447,.46f},{720,345,439,.46f},
            {770,358,428,.44f},{800,370,418,.40f},{813,388,403,.30f}}, 0, BLACK, BODY);
        m.disc(398, 301, 80, 35, .006f, .0125f, BLACK, BODY);   // borda da abertura
        m.disc(398, 299, 69, 27, .0125f, .0128f, HOLE, BODY);   // abertura
        m.disc(386, 409, 22, 22, .010f, .019f, KNOB, MENU);
        m.label(6, 386, 409, .0192f, 26, MENU);
        m.disc(388, 498, 59, 57, .010f, .0185f, HOLE, BODY);    // rebaixo do touchpad
        m.disc(388, 498, 53, 51, .0185f, .0195f, PADC, PAD);
        m.disc(387, 590, 21, 20, .010f, .019f, KNOB, SYSTEM);
        m.label(7, 387, 590, .0192f, 27, SYSTEM);
        m.label(9, 390, 685, .0147f, 64, BODY);
        m.disc(398, 420, 28, 45, -.026f, -.014f, KNOB, TRIGGER);
        m.disc(334, 560, 10, 50, -.010f, 0, KNOB, GRIP);
        return m;
    }

    private static float[][] smooth(float[][] p, boolean closed) {
        int n = p.length, steps = 4, segments = closed ? n : n - 1;
        float[][] out = new float[segments * steps + (closed ? 0 : 1)][];
        for (int i = 0; i < segments; i++) {
            float[] p0 = p[closed ? (i + n - 1) % n : Math.max(0, i - 1)], p1 = p[i];
            float[] p2 = p[(i + 1) % n], p3 = p[closed ? (i + 2) % n : Math.min(n - 1, i + 2)];
            for (int s = 0; s < steps; s++) {
                float t = (float) s / steps, t2 = t * t, t3 = t2 * t;
                float[] q = new float[2];
                for (int k = 0; k < 2; k++)
                    q[k] = 0.5f * (2 * p1[k] + (p2[k] - p0[k]) * t + (2 * p0[k] - 5 * p1[k] + 4 * p2[k] - p3[k]) * t2
                        + (3 * p1[k] - p0[k] - 3 * p2[k] + p3[k]) * t3);
                out[i * steps + s] = q;
            }
        }
        if (!closed) out[out.length - 1] = p[n - 1];
        return out;
    }

    private void label(int glyph, float px, float py, float b, float sizePx, int id) {
        labels.add(new Label(glyph, a(px), b, c(py), sizePx * K, id));
    }

    private static void vertex(List<Float> v, float a, float b, float c, float na, float nb, float nc) {
        float l = (float) Math.sqrt(na * na + nb * nb + nc * nc);
        if (l < 1e-6f) { nb = 1; l = 1; }
        v.add(a); v.add(b); v.add(c); v.add(na / l); v.add(nb / l); v.add(nc / l);
    }

    /** Linhas {py, esquerda, direita, achatamento}: seções elípticas seguindo a silhueta. */
    private void loft(float[][] rows, float base, float[] color, int id) {
        List<Float> v = new ArrayList<>();
        int n = 32;
        int[][] quad = {{0,0}, {1,0}, {1,1}, {0,0}, {1,1}, {0,1}};
        for (int i = 0; i + 1 < rows.length; i++)
            for (int k = 0; k < n; k++)
                for (int[] q : quad) {
                    float[] r = rows[i + q[1]];
                    double t = 2 * Math.PI * (k + q[0]) / n;
                    float half = (r[2] - r[1]) / 2 * K, deep = Math.min(half * r[3] * 1.4f, .014f);
                    float cos = (float) Math.cos(t), sin = (float) Math.sin(t);
                    vertex(v, a((r[1] + r[2]) / 2) + cos * half, base + sin * deep, c(r[0]), cos * deep, sin * half, 0);
                }
        for (int end = 0; end < 2; end++) {
            float[] r = rows[end == 0 ? 0 : rows.length - 1];
            float half = (r[2] - r[1]) / 2 * K, deep = Math.min(half * r[3] * 1.4f, .014f), mid = a((r[1] + r[2]) / 2);
            float nc = end == 0 ? 1 : -1;
            for (int k = 0; k < n; k++) {
                vertex(v, mid, base, c(r[0]), 0, 0, nc);
                for (int j = 0; j < 2; j++) {
                    double t = 2 * Math.PI * (k + j) / n;
                    vertex(v, mid + (float) Math.cos(t) * half, base + (float) Math.sin(t) * deep, c(r[0]), 0, 0, nc);
                }
            }
        }
        parts.add(new Part(v, color, id));
    }

    /** Polígono convexo extrudado de b0 a b1. */
    private void prism(float[][] p, float b0, float b1, float[] color, int id) {
        List<Float> v = new ArrayList<>();
        float mx = 0, my = 0;
        for (float[] q : p) { mx += q[0] / p.length; my += q[1] / p.length; }
        for (int i = 0; i < p.length; i++) {
            float x0 = a(p[i][0]), z0 = c(p[i][1]), x1 = a(p[(i + 1) % p.length][0]), z1 = c(p[(i + 1) % p.length][1]);
            float nx = x0 + x1 - 2 * a(mx), nz = z0 + z1 - 2 * c(my);
            vertex(v, a(mx), b1, c(my), 0, 1, 0); vertex(v, x0, b1, z0, 0, 1, 0); vertex(v, x1, b1, z1, 0, 1, 0);
            vertex(v, x0, b0, z0, nx, 0, nz); vertex(v, x1, b0, z1, nx, 0, nz); vertex(v, x1, b1, z1, nx, 0, nz);
            vertex(v, x0, b0, z0, nx, 0, nz); vertex(v, x1, b1, z1, nx, 0, nz); vertex(v, x0, b1, z0, nx, 0, nz);
        }
        parts.add(new Part(v, color, id));
    }

    /** Disco elíptico (raios em pixels) entre as alturas b0 e b1. */
    private void disc(float px, float py, float rx, float ry, float b0, float b1, float[] color, int id) {
        float[][] p = new float[32][];
        for (int i = 0; i < 32; i++)
            p[i] = new float[]{px + rx * (float) Math.cos(2 * Math.PI * i / 32), py + ry * (float) Math.sin(2 * Math.PI * i / 32)};
        prism(p, b0, b1, color, id);
    }

    /** Faixa sólida entre duas linhas com o mesmo número de pontos. */
    private void band(float[][] o, float[][] in, float b0, float b1, float[] color) {
        List<Float> v = new ArrayList<>();
        for (int i = 0; i + 1 < o.length; i++) {
            float[][] q = {o[i], o[i + 1], in[i + 1], in[i]};
            int[] tri = {0, 1, 2, 0, 2, 3};
            for (int k : tri) vertex(v, a(q[k][0]), b1, c(q[k][1]), 0, 1, 0);
            for (float[][] side : new float[][][]{{o[i], o[i + 1]}, {in[i + 1], in[i]}}) {
                float x0 = a(side[0][0]), z0 = c(side[0][1]), x1 = a(side[1][0]), z1 = c(side[1][1]);
                float nx = z0 - z1, nz = x1 - x0;
                vertex(v, x0, b0, z0, nx, 0, nz); vertex(v, x1, b0, z1, nx, 0, nz); vertex(v, x1, b1, z1, nx, 0, nz);
                vertex(v, x0, b0, z0, nx, 0, nz); vertex(v, x1, b1, z1, nx, 0, nz); vertex(v, x0, b1, z0, nx, 0, nz);
            }
        }
        parts.add(new Part(v, color, BODY));
    }
}
