package com.novaxr.core;

/** Converte os landmarks do MediaPipe para metros no referencial da câmera (GL: -Z à frente). */
public final class HandSpace {
    private HandSpace() {}

    /**
     * img: 21 x {u,v} normalizados; world: 21 x {x,y,z} em metros (relativos à mão);
     * f: distância focal em pixels; scale: calibração do tamanho da mão.
     */
    public static V3[] toCamera(float[] img, float[] world, int w, int h, float f, float scale) {
        // Profundidade pelo modelo pinhole, somando vários ossos da palma.
        int[][] bones = {{0, 5}, {0, 9}, {0, 17}, {5, 17}};
        float metres = 0, pixels = 0;
        for (int[] b : bones) {
            float wx = world[b[0] * 3] - world[b[1] * 3], wy = world[b[0] * 3 + 1] - world[b[1] * 3 + 1];
            float px = (img[b[0] * 2] - img[b[1] * 2]) * w, py = (img[b[0] * 2 + 1] - img[b[1] * 2 + 1]) * h;
            metres += Math.hypot(wx, wy);
            pixels += Math.hypot(px, py);
        }
        float depth = Math.max(0.15f, Math.min(1.5f, f * metres * scale / Math.max(pixels, 1f)));
        V3[] out = new V3[21];
        for (int i = 0; i < 21; i++) {
            float z = Math.max(0.1f, depth + (world[i * 3 + 2] - world[2]) * scale);
            out[i] = new V3((img[i * 2] - 0.5f) * w * z / f, -(img[i * 2 + 1] - 0.5f) * h * z / f, -z);
        }
        return out;
    }
}
