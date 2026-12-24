package com.novaxr;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.SystemClock;
import com.google.mediapipe.framework.image.BitmapImageBuilder;
import com.google.mediapipe.tasks.components.containers.Landmark;
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark;
import com.google.mediapipe.tasks.core.BaseOptions;
import com.google.mediapipe.tasks.vision.core.RunningMode;
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker;
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult;

/** MediaPipe Hand Landmarker no próprio aparelho. */
final class HandTracking {
    static final class Frame {
        final float[][] img = new float[2][], world = new float[2][];
        long time, latency;
    }

    volatile Frame latest;
    private HandLandmarker landmarker;

    HandTracking(Context c) {
        HandLandmarker.HandLandmarkerOptions options = HandLandmarker.HandLandmarkerOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath("hand_landmarker.task").build())
            .setRunningMode(RunningMode.LIVE_STREAM)
            .setNumHands(2)
            .setMinHandDetectionConfidence(0.5f)
            .setMinTrackingConfidence(0.5f)
            .setResultListener((result, input) -> publish(result))
            .setErrorListener(e -> android.util.Log.e("NovaXR", "hand tracking", e))
            .build();
        landmarker = HandLandmarker.createFromOptions(c, options);
    }

    synchronized void submit(Bitmap b, long timeMs) {
        if (landmarker != null) landmarker.detectAsync(new BitmapImageBuilder(b).build(), timeMs);
    }

    private void publish(HandLandmarkerResult r) {
        Frame f = new Frame();
        f.time = SystemClock.uptimeMillis();
        f.latency = f.time - r.timestampMs();
        for (int n = 0; n < r.landmarks().size() && n < 2; n++) {
            // A câmera traseira não é espelhada, então o rótulo vem invertido.
            boolean right = r.handednesses().get(n).get(0).categoryName().equals("Left");
            int slot = right ? 1 : 0;
            if (f.img[slot] != null) slot = 1 - slot;
            float[] img = new float[42], world = new float[63];
            for (int i = 0; i < 21; i++) {
                NormalizedLandmark a = r.landmarks().get(n).get(i);
                Landmark w = r.worldLandmarks().get(n).get(i);
                img[i * 2] = a.x(); img[i * 2 + 1] = a.y();
                world[i * 3] = w.x(); world[i * 3 + 1] = w.y(); world[i * 3 + 2] = w.z();
            }
            f.img[slot] = img;
            f.world[slot] = world;
        }
        latest = f;
    }

    synchronized void close() {
        if (landmarker != null) landmarker.close();
        landmarker = null;
    }
}
