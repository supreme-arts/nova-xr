package com.novaxr;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.hardware.*;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.opengl.GLSurfaceView;
import android.os.*;
import android.view.*;
import com.novaxr.core.Head;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class MainActivity extends Activity implements SensorEventListener, VrRenderer.Host, CameraSource.Listener {
    private GLSurfaceView glView;
    private VrRenderer renderer;
    private CameraSource camera;
    private HandTracking tracking;
    private SensorManager sensors;
    private Sensor rotation;
    private ToneGenerator tone;
    private final float[] matrix = new float[9];
    private boolean resumed, cameraOn;
    private WebWindow web; // usado somente na thread principal
    private String lastUrl = "https://www.instagram.com";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        sensors = (SensorManager) getSystemService(SENSOR_SERVICE);
        rotation = sensors.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR);
        if (rotation == null) rotation = sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        tone = new ToneGenerator(AudioManager.STREAM_MUSIC, 60);
        camera = new CameraSource(this, this);
        String problem = "";
        try { tracking = new HandTracking(this); }
        catch (Exception e) { problem = "Hand tracking indisponivel: " + e.getMessage(); }
        renderer = new VrRenderer(this, tracking, camera);
        renderer.error = problem;
        glView = new GLSurfaceView(this);
        glView.setEGLContextClientVersion(2);
        glView.setPreserveEGLContextOnPause(false);
        glView.setRenderer(renderer);
        setContentView(glView);
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.CAMERA}, 1);
    }

    private void startCamera() {
        if (cameraOn || !resumed || checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return;
        cameraOn = true;
        camera.start();
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] result) {
        if (result.length > 0 && result[0] == PackageManager.PERMISSION_GRANTED) startCamera();
        else renderer.error = "Sem permissao da camera: maos desativadas";
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);
        glView.onResume();
        if (rotation != null) sensors.registerListener(this, rotation, SensorManager.SENSOR_DELAY_FASTEST);
        startCamera();
    }

    @Override protected void onPause() {
        resumed = false;
        destroyWeb();
        sensors.unregisterListener(this);
        camera.stop();
        cameraOn = false;
        glView.onPause();
        super.onPause();
    }

    @Override protected void onDestroy() {
        if (tracking != null) tracking.close();
        tone.release();
        super.onDestroy();
    }

    @SuppressWarnings("deprecation")
    @Override public void onSensorChanged(SensorEvent e) {
        boolean flipped = getWindowManager().getDefaultDisplay().getRotation() == Surface.ROTATION_270;
        camera.flipped = flipped;
        SensorManager.getRotationMatrixFromVector(matrix, e.values);
        renderer.setHead(Head.fromSensor(matrix, flipped));
    }

    @Override public void onAccuracyChanged(Sensor s, int a) {}

    @Override public void onTrack(Bitmap small, long timeMs) {
        if (tracking != null) tracking.submit(small, timeMs);
    }

    @Override public void onFrame(Bitmap frame) { renderer.cameraFrame.set(frame); }

    @Override public void onError(String message) { renderer.error = message; }

    /** Botões físicos como alternativa: volume + menu, volume - recentrar, voltar sai. */
    @Override public boolean onKeyDown(int key, KeyEvent e) {
        if (key == KeyEvent.KEYCODE_VOLUME_UP) { renderer.menuToggleRequested = true; return true; }
        if (key == KeyEvent.KEYCODE_VOLUME_DOWN) { renderer.recenterRequested = true; return true; }
        return super.onKeyDown(key, e);
    }

    @Override public void openWeb(String url, Surface surface) {
        runOnUiThread(() -> {
            if (!resumed) return;
            try {
                if (web == null) web = new WebWindow(this, surface);
                web.load(url);
                lastUrl = url;
            } catch (Exception e) {
                renderer.error = "Janela web indisponivel: " + e.getMessage();
            }
        });
    }

    private void destroyWeb() {
        if (web == null) return;
        if (web.url() != null) lastUrl = web.url();
        web.close();
        web = null;
    }

    @Override public void closeWeb() { runOnUiThread(this::destroyWeb); }

    @Override public void webBack() { runOnUiThread(() -> { if (web != null) web.back(); }); }

    @Override public void webTouch(int action, float x, float y) {
        runOnUiThread(() -> { if (web != null) web.touch(action, x, y); });
    }

    @Override public void webType(String key) {
        runOnUiThread(() -> { if (web != null) web.type(key); });
    }

    @Override public void checkField() {
        // post: roda depois do toque que já está na fila da thread principal
        runOnUiThread(() -> { if (web != null) web.whenTextField(() -> renderer.keyboardRequested = true); });
    }

    @Override public boolean launchApp(String pkg) {
        android.content.Intent intent = getPackageManager().getLaunchIntentForPackage(pkg);
        if (intent == null) return false;
        runOnUiThread(() -> startActivity(intent));
        return true;
    }

    @Override public android.graphics.drawable.Drawable appIcon(String pkg) {
        try { return getPackageManager().getApplicationIcon(pkg); }
        catch (PackageManager.NameNotFoundException e) { return null; }
    }

    @Override public float load(String key, float fallback) {
        return getSharedPreferences("nova_settings", MODE_PRIVATE).getFloat(key, fallback);
    }

    @Override public void save(String key, float value) {
        getSharedPreferences("nova_settings", MODE_PRIVATE).edit().putFloat(key, value).apply();
    }

    @Override public void exit() { runOnUiThread(this::finish); }

    @Override public void click() { tone.startTone(ToneGenerator.TONE_PROP_BEEP, 40); }

    @Override public String info() {
        BatteryManager b = (BatteryManager) getSystemService(BATTERY_SERVICE);
        String s = new SimpleDateFormat("HH:mm", Locale.US).format(new Date())
            + "  " + b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) + "%";
        boolean hot = false;
        if (Build.VERSION.SDK_INT >= 29) {
            PowerManager p = (PowerManager) getSystemService(POWER_SERVICE);
            hot = p.getCurrentThermalStatus() >= PowerManager.THERMAL_STATUS_SEVERE;
        }
        camera.minIntervalMs = hot ? 100 : 15; // reduz a carga quando superaquece
        return s + (hot ? "  QUENTE! Pause" : "");
    }

    @Override public Bitmap asset(String name) {
        try (java.io.InputStream in = getAssets().open(name)) {
            return android.graphics.BitmapFactory.decodeStream(in);
        } catch (java.io.IOException e) {
            return null;
        }
    }

    @Override public String sensors() {
        return "Rotacao: " + (rotation != null ? "OK" : "AUSENTE")
            + "   Giroscopio: " + (sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null ? "OK" : "AUSENTE")
            + "   Modelo de maos: " + (tracking != null ? "OK" : "FALHOU");
    }
}
