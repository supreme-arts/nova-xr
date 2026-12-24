package com.novaxr;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.os.SystemClock;
import android.util.Log;
import com.google.mediapipe.framework.image.BitmapImageBuilder;
import com.google.mediapipe.tasks.components.containers.Landmark;
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark;
import com.google.mediapipe.tasks.core.BaseOptions;
import com.google.mediapipe.tasks.core.Delegate;
import com.google.mediapipe.tasks.vision.core.RunningMode;
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker;
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult;

/** MediaPipe Hand Landmarker no próprio aparelho: tenta a GPU e volta para a CPU se falhar. */
final class HandTracking {
    static final class Frame {
        final float[][] img = new float[2][], world = new float[2][];
        long time, latency;
    }

    volatile Frame latest;
    volatile boolean gpu;
    private final Context context;
    private final SharedPreferences prefs;
    private HandLandmarker landmarker;
    private volatile boolean failed;
    private volatile int received;
    private int sent;
    private final float[][] lastWrist = new float[2][];

    HandTracking(Context c) {
        context = c;
        prefs = c.getSharedPreferences("nova_hands", Context.MODE_PRIVATE);
        // Se o app fechou enquanto testava a GPU, não tenta de novo.
        boolean tryGpu = !prefs.getBoolean("gpuPending", false) && !prefs.getBoolean("gpuBad", false);
        if (tryGpu) {
            prefs.edit().putBoolean("gpuPending", true).commit();
            try {
                landmarker = create(Delegate.GPU);
                gpu = true;
            } catch (RuntimeException e) {
                Log.w("NovaXR", "GPU indisponivel", e);
                prefs.edit().putBoolean("gpuPending", false).putBoolean("gpuBad", true).apply();
            }
        }
        if (landmarker == null) landmarker = create(Delegate.CPU);
    }

    private HandLandmarker create(Delegate delegate) {
        HandLandmarker.HandLandmarkerOptions options = HandLandmarker.HandLandmarkerOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath("hand_landmarker.task").setDelegate(delegate).build())
            .setRunningMode(RunningMode.LIVE_STREAM)
            .setNumHands(2)
            .setMinHandDetectionConfidence(0.4f)
            .setMinHandPresenceConfidence(0.4f)
            .setMinTrackingConfidence(0.4f)
            .setResultListener((result, input) -> publish(result))
            .setErrorListener(e -> { Log.e("NovaXR", "hand tracking", e); failed = true; })
            .build();
        return HandLandmarker.createFromOptions(context, options);
    }

    synchronized void submit(Bitmap b, long timeMs) {
        if (landmarker == null) return;
        if (gpu && (failed || (sent > 45 && received == 0))) useCpu();
        // 480 px bastam para o modelo e reduzem o atraso.
        Bitmap small = b.getWidth() > 480 ? Bitmap.createScaledBitmap(b, 480, 480 * b.getHeight() / b.getWidth(), true) : b;
        try {
            sent++;
            landmarker.detectAsync(new BitmapImageBuilder(small).build(), timeMs);
        } catch (RuntimeException e) {
            Log.e("NovaXR", "detectAsync", e);
            failed = true;
        }
    }

    private void useCpu() {
        gpu = false;
        failed = false;
        prefs.edit().putBoolean("gpuPending", false).putBoolean("gpuBad", true).apply();
        try { landmarker.close(); } catch (RuntimeException e) { Log.w("NovaXR", "fechar GPU", e); }
        landmarker = create(Delegate.CPU);
    }

    private void publish(HandLandmarkerResult r) {
        if (received++ == 0) prefs.edit().putBoolean("gpuPending", false).apply();
        Frame f = new Frame();
        f.time = SystemClock.uptimeMillis();
        f.latency = f.time - r.timestampMs();
        int count = Math.min(2, r.landmarks().size());
        for (int n = 0; n < count; n++) {
            float[] img = new float[42], world = new float[63];
            for (int i = 0; i < 21; i++) {
                NormalizedLandmark a = r.landmarks().get(n).get(i);
                Landmark w = r.worldLandmarks().get(n).get(i);
                img[i * 2] = a.x(); img[i * 2 + 1] = a.y();
                world[i * 3] = w.x(); world[i * 3 + 1] = w.y(); world[i * 3 + 2] = w.z();
            }
            // A câmera traseira não é espelhada, então o rótulo vem invertido.
            boolean right = r.handednesses().get(n).get(0).categoryName().equals("Left");
            int slot = right ? 1 : 0;
            // Se o rótulo oscilar, a posição do pulso decide qual mão é qual.
            float same = distance(lastWrist[slot], img), other = distance(lastWrist[1 - slot], img);
            if (other < 0.12f && other < same) slot = 1 - slot;
            if (f.img[slot] != null) slot = 1 - slot;
            f.img[slot] = img;
            f.world[slot] = world;
        }
        for (int h = 0; h < 2; h++) if (f.img[h] != null) lastWrist[h] = new float[]{f.img[h][0], f.img[h][1]};
        latest = f;
    }

    private static float distance(float[] wrist, float[] img) {
        return wrist == null ? 9 : (float) Math.hypot(wrist[0] - img[0], wrist[1] - img[1]);
    }

    synchronized void close() {
        prefs.edit().putBoolean("gpuPending", false).apply();
        try { if (landmarker != null) landmarker.close(); }
        catch (RuntimeException e) { Log.w("NovaXR", "fechar", e); }
        landmarker = null;
    }
}
