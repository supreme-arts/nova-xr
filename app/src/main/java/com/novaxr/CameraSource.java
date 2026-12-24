package com.novaxr;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.ImageFormat;
import android.hardware.camera2.*;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.Image;
import android.media.ImageReader;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.util.Range;
import android.util.Size;
import android.util.SizeF;
import java.nio.ByteBuffer;
import java.util.Collections;

/** Câmera traseira via Camera2, com grande angular quando o aparelho oferece. Nada é gravado em disco. */
final class CameraSource {
    interface Listener {
        /** Imagem menor, entregue primeiro para o rastreamento. */
        void onTrack(Bitmap small, long timeMs);
        void onFrame(Bitmap frame);
        void onError(String message);
    }

    volatile int width = 640, height = 480;
    volatile float focalPx = 500, zoomRatio = 1;
    volatile boolean flipped;
    volatile long minIntervalMs = 30;

    private final Context context;
    private final Listener listener;
    private HandlerThread thread;
    private Handler handler;
    private CameraDevice device;
    private ImageReader reader;
    private long last;
    private int[] argb, small;
    private Range<Integer> fpsRange;
    private byte[] yData, uData, vData;

    CameraSource(Context c, Listener l) { context = c; listener = l; }

    @SuppressLint("MissingPermission")
    void start() {
        thread = new HandlerThread("camera", android.os.Process.THREAD_PRIORITY_DISPLAY);
        thread.start();
        handler = new Handler(thread.getLooper());
        try {
            CameraManager m = (CameraManager) context.getSystemService(Context.CAMERA_SERVICE);
            for (String id : m.getCameraIdList()) {
                CameraCharacteristics c = m.getCameraCharacteristics(id);
                Integer facing = c.get(CameraCharacteristics.LENS_FACING);
                if (facing == null || facing != CameraCharacteristics.LENS_FACING_BACK) continue;

                // Maior imagem 4:3 até 960x720, para o passthrough ficar nítido.
                Size best = new Size(640, 480);
                StreamConfigurationMap map = c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
                if (map != null) {
                    for (Size s : map.getOutputSizes(ImageFormat.YUV_420_888))
                        if (s.getWidth() * 3 == s.getHeight() * 4 && s.getWidth() <= 960 && s.getWidth() > best.getWidth())
                            best = s;
                }
                width = best.getWidth();
                height = best.getHeight();

                zoomRatio = 1;
                if (Build.VERSION.SDK_INT >= 30) {
                    Range<Float> range = c.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE);
                    if (range != null && range.getLower() < 1) zoomRatio = range.getLower();
                }
                float[] focal = c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS);
                SizeF size = c.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE);
                float f = focal != null && size != null ? focal[0] / size.getWidth() * width : width * 0.78f;
                focalPx = f * zoomRatio;

                argb = new int[width * height];
                int step = width >= 900 ? 2 : 1;
                small = new int[(width / step) * (height / step)];
                // Mais quadros por segundo significam exposição menor e menos atraso.
                fpsRange = null;
                Range<Integer>[] ranges = c.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES);
                if (ranges != null)
                    for (Range<Integer> r : ranges)
                        if (r.getLower() >= 30 && r.getUpper() <= 60
                                && (fpsRange == null || r.getUpper() > fpsRange.getUpper())) fpsRange = r;
                reader = ImageReader.newInstance(width, height, ImageFormat.YUV_420_888, 3);
                reader.setOnImageAvailableListener(this::onImage, handler);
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
            b.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO);
            if (Build.VERSION.SDK_INT >= 30 && zoomRatio < 1) b.set(CaptureRequest.CONTROL_ZOOM_RATIO, zoomRatio);
            if (fpsRange != null) b.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, fpsRange);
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

    private static byte[] copy(ByteBuffer buffer, byte[] into) {
        int n = buffer.remaining();
        if (into == null || into.length < n) into = new byte[n];
        buffer.get(into, 0, n);
        return into;
    }

    private void onImage(ImageReader r) {
        Image img = r.acquireLatestImage();
        if (img == null) return;
        long now = SystemClock.uptimeMillis();
        try {
            if (now - last < minIntervalMs) return;
            last = now;
            Image.Plane[] p = img.getPlanes();
            // Copiar os planos de uma vez é muito mais rápido que ler byte a byte do buffer.
            yData = copy(p[0].getBuffer(), yData);
            uData = copy(p[1].getBuffer(), uData);
            vData = copy(p[2].getBuffer(), vData);
            int yr = p[0].getRowStride(), cr = p[1].getRowStride(), cp = p[1].getPixelStride();
            int w = width, h = height, step = w >= 900 ? 2 : 1;
            convert(small, step, yr, cr, cp);
            listener.onTrack(Bitmap.createBitmap(small, w / step, h / step, Bitmap.Config.ARGB_8888), now);
            convert(argb, 1, yr, cr, cp);
            listener.onFrame(Bitmap.createBitmap(argb, w, h, Bitmap.Config.ARGB_8888));
        } finally {
            img.close();
        }
    }

    private void convert(int[] to, int step, int yr, int cr, int cp) {
        int w = width / step, h = height / step;
        boolean flip = flipped;
        for (int row = 0; row < h; row++) {
            int yi = row * step * yr, ci = ((row * step) >> 1) * cr, out = row * w;
            for (int col = 0; col < w; col++) {
                int x = col * step;
                int y = yData[yi + x] & 255;
                int c = ci + (x >> 1) * cp;
                int u = (uData[c] & 255) - 128, v = (vData[c] & 255) - 128;
                int red = y + ((1436 * v) >> 10);
                int green = y - ((352 * u + 731 * v) >> 10);
                int blue = y + ((1815 * u) >> 10);
                red = red < 0 ? 0 : red > 255 ? 255 : red;
                green = green < 0 ? 0 : green > 255 ? 255 : green;
                blue = blue < 0 ? 0 : blue > 255 ? 255 : blue;
                to[flip ? w * h - 1 - out - col : out + col] = 0xff000000 | red << 16 | green << 8 | blue;
            }
        }
    }

    void stop() {
        if (thread == null) return;
        thread.quitSafely();
        try { thread.join(500); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
        if (device != null) device.close();
        if (reader != null) reader.close();
        device = null;
        reader = null;
        thread = null;
    }
}
