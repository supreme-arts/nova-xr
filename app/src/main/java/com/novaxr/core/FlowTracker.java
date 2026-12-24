package com.novaxr.core;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Iterator;

/**
 * Fluxo óptico por blocos: a IA entrega a mão de uma imagem antiga; aqui ela é levada
 * até a imagem mais nova da câmera, medindo quanto a palma se deslocou.
 */
public final class FlowTracker {
    private static final int KEEP = 20, PATCH = 4, SEARCH = 12, STALE_MS = 450;
    private static final int[] PALM = {0, 1, 5, 9, 13, 17};

    private static final class Gray {
        final byte[] px; final long time;
        Gray(byte[] px, long time) { this.px = px; this.time = time; }
    }

    private final int w, h;
    private final ArrayDeque<Gray> frames = new ArrayDeque<>();
    private final float[][] base = new float[2][];
    private final float[][] shift = new float[2][2];
    private long baseTime = -1;

    public FlowTracker(int w, int h) { this.w = w; this.h = h; }

    /** Nova imagem da câmera (cinza, w x h). */
    public synchronized void add(byte[] gray, long time) {
        Gray previous = frames.peekLast(), now = new Gray(gray, time);
        frames.addLast(now);
        if (frames.size() > KEEP) frames.removeFirst();
        if (previous != null)
            for (int hand = 0; hand < 2; hand++)
                if (base[hand] != null) advance(hand, previous, now);
    }

    /** Resultado da IA para a imagem do instante "time". img: 21 x {u,v} normalizados, ou null. */
    public synchronized void result(float[][] img, long time) {
        baseTime = time;
        for (int hand = 0; hand < 2; hand++) {
            base[hand] = img[hand] == null ? null : img[hand].clone();
            shift[hand][0] = shift[hand][1] = 0;
            if (base[hand] == null) continue;
            Gray previous = null;
            for (Iterator<Gray> it = frames.iterator(); it.hasNext(); ) {
                Gray g = it.next();
                if (g.time < time) continue;
                if (previous != null) advance(hand, previous, g);
                previous = g;
            }
        }
    }

    /** Landmarks levados até a imagem mais nova; null se a mão não existe ou o resultado envelheceu. */
    public synchronized float[] current(int hand) {
        Gray last = frames.peekLast();
        if (base[hand] == null || last == null || last.time - baseTime > STALE_MS) return null;
        float[] out = base[hand].clone();
        for (int i = 0; i < 21; i++) {
            out[i * 2] += shift[hand][0] / w;
            out[i * 2 + 1] += shift[hand][1] / h;
        }
        return out;
    }

    private void advance(int hand, Gray from, Gray to) {
        float[] dx = new float[PALM.length], dy = new float[PALM.length];
        int n = 0;
        for (int i : PALM) {
            int x = Math.round(base[hand][i * 2] * w + shift[hand][0]);
            int y = Math.round(base[hand][i * 2 + 1] * h + shift[hand][1]);
            int[] d = match(from.px, to.px, x, y);
            if (d != null) { dx[n] = d[0]; dy[n] = d[1]; n++; }
        }
        if (n < 3) return; // poucos pontos com textura: não arrisca
        Arrays.sort(dx, 0, n);
        Arrays.sort(dy, 0, n);
        shift[hand][0] += (dx[(n - 1) / 2] + dx[n / 2]) / 2;
        shift[hand][1] += (dy[(n - 1) / 2] + dy[n / 2]) / 2;
    }

    private int[] match(byte[] a, byte[] b, int x, int y) {
        int m = PATCH + SEARCH;
        if (x < m || y < m || x >= w - m || y >= h - m) return null;
        int min = 255, max = 0;
        for (int j = -PATCH; j <= PATCH; j++)
            for (int i = -PATCH; i <= PATCH; i++) {
                int v = a[(y + j) * w + x + i] & 255;
                min = Math.min(min, v);
                max = Math.max(max, v);
            }
        if (max - min < 18) return null; // área lisa
        int best = Integer.MAX_VALUE, bx = 0, by = 0;
        for (int sy = -SEARCH; sy <= SEARCH; sy++)
            for (int sx = -SEARCH; sx <= SEARCH; sx++) {
                int sum = (Math.abs(sx) + Math.abs(sy)) * 8; // desempata a favor do menor movimento
                for (int j = -PATCH; j <= PATCH && sum < best; j++) {
                    int ra = (y + j) * w + x, rb = (y + j + sy) * w + x + sx;
                    for (int i = -PATCH; i <= PATCH; i++) sum += Math.abs((a[ra + i] & 255) - (b[rb + i] & 255));
                }
                if (sum < best) { best = sum; bx = sx; by = sy; }
            }
        return new int[]{bx, by};
    }
}
