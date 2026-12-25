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
    private volatile String profile = "Visitante";
    private boolean profileReady;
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
        showProfile();
    }

    private void enterVR(String name) {
        profile = name;
        profileReady = true;
        setContentView(glView);
        startCamera();
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.CAMERA}, 1);
    }

    private android.graphics.drawable.GradientDrawable panel(int color, int radius) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setColor(color); d.setCornerRadius(radius); return d;
    }
    private void showProfile() {
        android.widget.LinearLayout root = new android.widget.LinearLayout(this);
        root.setOrientation(0); root.setGravity(android.view.Gravity.CENTER); root.setPadding(24,12,24,12);
        root.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
            new int[]{0xff101c33,0xff253e61,0xff101722}));
        android.widget.LinearLayout left = new android.widget.LinearLayout(this); left.setOrientation(1); left.setGravity(17);
        android.widget.ImageView mark = new android.widget.ImageView(this); mark.setImageBitmap(asset("logo.png"));
        left.addView(mark,new android.widget.LinearLayout.LayoutParams(120,100));
        android.widget.TextView brand = new android.widget.TextView(this); brand.setText("MOBILEFY"); brand.setTextSize(34); brand.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); brand.setTextColor(-1); left.addView(brand);
        android.widget.TextView sub = new android.widget.TextView(this); sub.setText("Seu espaço. Sua realidade."); sub.setTextColor(0xffb7cce8); left.addView(sub);
        root.addView(left,new android.widget.LinearLayout.LayoutParams(0,-1,1));
        android.widget.LinearLayout form = new android.widget.LinearLayout(this); form.setOrientation(1); form.setPadding(24,16,24,16); form.setBackground(panel(0xdd172438,24));
        android.widget.TextView title = new android.widget.TextView(this); title.setText("Bem-vindo ao Mobilefy"); title.setTextSize(24); title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); title.setTextColor(-1); form.addView(title);
        android.widget.TextView hint = new android.widget.TextView(this); hint.setText("Licença offline • vínculo local ao aparelho"); hint.setTextColor(0xffb7cce8); form.addView(hint);
        android.widget.EditText name = new android.widget.EditText(this); name.setSingleLine(true); name.setPadding(18,12,18,12); name.setBackground(panel(0xff293950,14)); name.setTextColor(-1); name.setHintTextColor(0xffb7cce8); name.setHint("Seu nome"); name.setText(getSharedPreferences("mobilefy_profile",MODE_PRIVATE).getString("name","")); form.addView(name);
        android.widget.EditText key = new android.widget.EditText(this); key.setSingleLine(true); key.setPadding(18,12,18,12); key.setBackground(panel(0xff293950,14)); key.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); key.setTextColor(-1); key.setHintTextColor(0xffb7cce8); key.setHint("KEY de ativação"); key.setText(getSharedPreferences("mobilefy_profile",MODE_PRIVATE).getString("key","")); form.addView(key);
        android.widget.Button enter = new android.widget.Button(this); enter.setText("Ativar e entrar"); enter.setTextColor(-1); enter.setMinHeight(52); enter.setAllCaps(false); enter.setBackground(panel(0xff2868d8,18)); form.addView(enter);
        enter.setOnClickListener(v -> { String n=name.getText().toString().trim(); String k=key.getText().toString().trim().toUpperCase(Locale.ROOT); if(n.isEmpty()){name.setError("Informe seu nome");return;} if(k.isEmpty()){key.setError("Informe sua KEY");return;} enter.setEnabled(false); enter.setText("Validando..."); new Thread(() -> { String result=LicenseClient.verify(this,k); runOnUiThread(() -> { if(isFinishing() || isDestroyed()) return; enter.setEnabled(true); enter.setText("Ativar e entrar"); if(result==null){getSharedPreferences("mobilefy_profile",MODE_PRIVATE).edit().putString("name",n).putString("key",k).apply(); enterVR(n);} else key.setError(result); }); }).start(); });
        root.addView(form,new android.widget.LinearLayout.LayoutParams(0,-2,1)); setContentView(root);
    }
    @Override public String profile() { return profile; }

    private void startCamera() {
        if (!profileReady || cameraOn || !resumed || checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return;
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
