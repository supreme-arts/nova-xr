package com.novaxr;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.ImageFormat;
import android.hardware.camera2.*;
import android.media.Image;
import android.media.ImageReader;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.util.SizeF;
import java.nio.ByteBuffer;
import java.util.Collections;

/** Câmera traseira via Camera2, 640x480. Nada é gravado em disco. */
final class CameraSource {
    interface Listener { void onFrame(Bitmap frame, long timeMs); void onError(String message); }

    static final int W = 640, H = 480;
    volatile float focalPx = 500;
    volatile boolean flipped;
    volatile long minIntervalMs = 33;

    private final Context context;
    private final Listener listener;
    private HandlerThread thread;
    private Handler handler;
    private CameraDevice device;
    private ImageReader reader;
    private long last;
    private final int[] argb = new int[W * H];

    CameraSource(Context c, Listener l) { context = c; listener = l; }

    @SuppressLint("MissingPermission")
    void start() {
        thread = new HandlerThread("camera");
        thread.start();
        handler = new Handler(thread.getLooper());
        reader = ImageReader.newInstance(W, H, ImageFormat.YUV_420_888, 2);
        reader.setOnImageAvailableListener(this::onImage, handler);
        try {
            CameraManager m = (CameraManager) context.getSystemService(Context.CAMERA_SERVICE);
            for (String id : m.getCameraIdList()) {
                CameraCharacteristics c = m.getCameraCharacteristics(id);
                Integer facing = c.get(CameraCharacteristics.LENS_FACING);
                if (facing == null || facing != CameraCharacteristics.LENS_FACING_BACK) continue;
                float[] focal = c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS);
                SizeF size = c.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE);
                if (focal != null && size != null) focalPx = focal[0] / size.getWidth() * W;
                m.openCamera(id, new CameraDevice.StateCallback() {
                    @Override public void onOpened(CameraDevice d) { device = d; session(); }
                    @Override public void onDisconnected(CameraDevice d) { d.close(); listener.onError("Camera desconectada"); }
                    @Override public void onError(CameraDevice d, int e) { d.close(); listener.onError("Erro de camera " + e); }
                }, handler);
                return;
            }
            listener.onError("Sem camera traseira");
        } catch (Exception e) {
            listener.onError("Camera: " + e.getMessage());
        }
    }

    @SuppressWarnings("deprecation")
    private void session() {
        try {
            CaptureRequest.Builder b = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            b.addTarget(reader.getSurface());
            device.createCaptureSession(Collections.singletonList(reader.getSurface()),
                new CameraCaptureSession.StateCallback() {
                    @Override public void onConfigured(CameraCaptureSession s) {
                        try { s.setRepeatingRequest(b.build(), null, handler); }
                        catch (Exception e) { listener.onError("Camera: " + e.getMessage()); }
                    }
                    @Override public void onConfigureFailed(CameraCaptureSession s) { listener.onError("Camera nao configurada"); }
                }, handler);
        } catch (Exception e) {
            listener.onError("Camera: " + e.getMessage());
        }
    }

    private void onImage(ImageReader r) {
        Image img = r.acquireLatestImage();
        if (img == null) return;
        long now = SystemClock.uptimeMillis();
        try {
            if (now - last < minIntervalMs) return;
            last = now;
            Image.Plane[] p = img.getPlanes();
            ByteBuffer yb = p[0].getBuffer(), ub = p[1].getBuffer(), vb = p[2].getBuffer();
            int yr = p[0].getRowStride(), cr = p[1].getRowStride(), cp = p[1].getPixelStride();
            for (int row = 0; row < H; row++) {
                for (int col = 0; col < W; col++) {
                    int y = yb.get(row * yr + col) & 255;
                    int c = (row >> 1) * cr + (col >> 1) * cp;
                    int u = (ub.get(c) & 255) - 128, v = (vb.get(c) & 255) - 128;
                    int red = clamp(y + ((1436 * v) >> 10));
                    int green = clamp(y - ((352 * u + 731 * v) >> 10));
                    int blue = clamp(y + ((1815 * u) >> 10));
                    int i = row * W + col;
                    argb[flipped ? W * H - 1 - i : i] = 0xff000000 | red << 16 | green << 8 | blue;
                }
            }
            listener.onFrame(Bitmap.createBitmap(argb, W, H, Bitmap.Config.ARGB_8888), now);
        } finally {
            img.close();
        }
    }

    private static int clamp(int v) { return v < 0 ? 0 : v > 255 ? 255 : v; }

    void stop() {
        if (thread == null) return;
        thread.quitSafely();
        try { thread.join(500); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
        if (device != null) device.close();
        if (reader != null) reader.close();
        device = null;
        thread = null;
    }
}
