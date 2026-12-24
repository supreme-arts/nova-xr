package com.novaxr;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.GLUtils;
import android.opengl.Matrix;
import android.os.SystemClock;
import com.novaxr.core.*;
import java.nio.FloatBuffer;
import java.util.concurrent.atomic.AtomicReference;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** Cena, interação e renderização estereoscópica com correção de lente. */
final class VrRenderer implements GLSurfaceView.Renderer {
    interface Host { void exit(); void click(); String info(); String sensors(); Bitmap asset(String name);
        android.graphics.drawable.Drawable appIcon(String pkg);
        void openWeb(String url, android.view.Surface surface); void closeWeb(); void webBack(); void keyboard();
        void webTouch(int action, float x, float y); boolean launchApp(String pkg);
        float load(String key, float fallback); void save(String key, float value); }

    private static final String VS = "uniform mat4 uM; attribute vec4 aPos; attribute vec2 aUv; varying vec2 v;"
        + "void main(){ v=aUv; gl_Position=uM*aPos; gl_PointSize=10.0; }";
    private static final String FS_COLOR = "precision mediump float; uniform vec4 uC; void main(){ gl_FragColor=uC; }";
    private static final String FS_TEX = "precision mediump float; uniform sampler2D t; uniform float b; uniform float k; varying vec2 v;"
        + "void main(){ vec4 c=texture2D(t,v); gl_FragColor=vec4(((c.rgb-0.5*c.a)*k+0.5*c.a)*b,c.a); }";
    private static final String VS_LIT = "uniform mat4 uM; uniform mat4 uW; uniform vec4 uC; attribute vec4 aPos; attribute vec3 aNormal; varying vec4 c;"
        + "void main(){ vec3 n=normalize((uW*vec4(aNormal,0.0)).xyz); float l=0.45+0.55*max(dot(n,vec3(0.3,0.85,0.43)),0.0);"
        + " float g=pow(max(dot(n,vec3(0.13,0.55,0.82)),0.0),24.0);"
        + " c=vec4(uC.rgb*l+vec3(0.12*g),1.0); gl_Position=uM*aPos; }";
    private static final String FS_LIT = "precision mediump float; varying vec4 c; void main(){ gl_FragColor=c; }";
    private static final String FS_WEB = "#extension GL_OES_EGL_image_external : require\n"
        + "precision mediump float; uniform samplerExternalOES t; uniform mat4 uT; varying vec2 v;"
        + "void main(){ gl_FragColor=texture2D(t,(uT*vec4(v,0.0,1.0)).xy); }";
    private static final String[][] APPS = {{"youtube", "com.google.android.youtube"},
        {"instagram", "com.instagram.android"}, {"netflix", "com.netflix.mediaclient"}};
    private static final String FS_LENS = "precision mediump float; uniform sampler2D t; uniform float k; varying vec2 v;"
        + "void main(){ vec2 p=v*2.0-1.0; float r=dot(p,p); vec2 q=p*(1.0+k*r+k*0.5*r*r)/(1.0+k*0.5);"
        + " vec2 s=q*0.5+0.5; if(s.x<0.0||s.x>1.0||s.y<0.0||s.y>1.0) gl_FragColor=vec4(0,0,0,1);"
        + " else gl_FragColor=texture2D(t,s); }";

    private static final int[][] BONES = {{0,1},{1,2},{2,3},{3,4},{0,5},{5,6},{6,7},{7,8},{5,9},{9,10},{10,11},{11,12},
        {9,13},{13,14},{14,15},{15,16},{13,17},{17,18},{18,19},{19,20},{0,17}};
    private static final float[][] COLORS = {{.09f,.47f,1}, {1,1,1}, {.1f,1,.6f}, {1,.3f,.8f}};
    static final String[] MODES = {"Controles", "Esqueleto", "Invisiveis"};
    private static final float PW = 1.2f, PH = PW * Hud.H / Hud.W;

    private final Host host;
    private final HandTracking tracking;
    private final CameraSource camera;
    final AtomicReference<Bitmap> cameraFrame = new AtomicReference<>();
    private volatile float[] headRaw = {1,0,0, 0,1,0, 0,0,1};
    volatile boolean recenterRequested = true, menuToggleRequested;
    volatile String error = "";

    private final Sandbox sandbox = new Sandbox();
    private final Hud hud = new Hud();
    private final Gestures[] gestures = {new Gestures(), new Gestures()};
    private final OneEuro[][] filters = new OneEuro[2][63];
    private final V3[][] hands = new V3[2][];
    private final V3[][] previous = new V3[2][];
    private int slowSeconds;
    private final long[] seen = new long[2];
    private float zoom = 1.3f, contrast = 1;
    private final V3[] pointer = new V3[2];
    private final boolean[] dragging = new boolean[2];

    private int mode, quality = 2, color;
    private boolean passthrough = true, menu = true, hasCamera, boxes;
    private float light = 1;
    private float ipd = 0.063f, fov = 85, lens = 0.22f, handScale = 1, yaw0;
    private float[] head = headRaw;
    private V3 panel = new V3(0, 0.05f, -1.2f);
    private String hover;
    private int pWeb, webTex, touchHand = -1;
    private float touchX, touchY;
    private android.graphics.SurfaceTexture webTexture;
    private android.view.Surface webSurface;
    private final float[] webMatrix = new float[16];

    private final ControllerModel[] models = {ControllerModel.left(), ControllerModel.right()};
    private final FloatBuffer[][] meshes = new FloatBuffer[2][];
    private int pLit, glyphTex;

    private int pColor, pTex, pLens, camTex, hudTex, fbo, fboTex, depth, width, height, eyeW, eyeH;
    private long lastNanos, start, lastHud, lastFrameTime, fpsSince;
    private int frames, fps;

    private final float[] proj = new float[16], view = new float[16], vp = new float[16], model = new float[16], mvp = new float[16];
    private final float[] identity = new float[16];
    private final FloatBuffer quad = Gl.buffer(-.5f,-.5f,0, .5f,-.5f,0, -.5f,.5f,0, .5f,.5f,0);
    private final FloatBuffer quadUv = Gl.buffer(0,1, 1,1, 0,0, 1,0);
    private final FloatBuffer screen = Gl.buffer(-1,-1,0, 1,-1,0, -1,1,0, 1,1,0);
    private final FloatBuffer screenUv = Gl.buffer(0,0, 1,0, 0,1, 1,1);
    private final FloatBuffer cube = cube();
    private final FloatBuffer flat = Gl.buffer(-.5f,0,-.5f, .5f,0,-.5f, -.5f,0,.5f, .5f,0,.5f);
    private final FloatBuffer glyphUv = Gl.buffer(new float[8]);
    private final FloatBuffer lineBuffer = Gl.buffer(new float[BONES.length * 6]);

    VrRenderer(Host host, HandTracking tracking, CameraSource camera) {
        this.host = host;
        this.tracking = tracking;
        this.camera = camera;
        for (OneEuro[] hand : filters)
            for (int i = 0; i < hand.length; i++) hand[i] = new OneEuro(1.8f, 18f);
        Matrix.setIdentityM(identity, 0);
    }

    void setHead(float[] h) { headRaw = h; }

    @Override public void onSurfaceCreated(GL10 unused, EGLConfig config) {
        pColor = Gl.program(VS, FS_COLOR);
        pTex = Gl.program(VS, FS_TEX);
        pLens = Gl.program(VS, FS_LENS);
        camTex = Gl.texture();
        hudTex = Gl.texture();
        pLit = Gl.program(VS_LIT, FS_LIT);
        pWeb = Gl.program(VS, FS_WEB);
        closeWebWindow(); // o contexto é novo: a textura antiga não vale mais
        webTex = externalTexture();
        webTexture = new android.graphics.SurfaceTexture(webTex);
        webTexture.setDefaultBufferSize(WebWindow.W, WebWindow.H);
        webSurface = new android.view.Surface(webTexture);
        for (String[] app : APPS) {
            android.graphics.drawable.Drawable icon = host.appIcon(app[1]);
            if (icon != null) hud.icons.put(app[0], icon);
        }
        glyphTex = Gl.texture();
        Bitmap atlas = glyphAtlas(host);
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, atlas, 0);
        for (int h = 0; h < 2; h++) {
            meshes[h] = new FloatBuffer[models[h].parts.size()];
            for (int i = 0; i < meshes[h].length; i++) meshes[h][i] = Gl.buffer(models[h].parts.get(i).data);
        }
        hasCamera = false;
        restore();
        fbo = 0; // contexto novo: os IDs antigos não valem mais
        lastHud = 0;
        start = SystemClock.uptimeMillis();
    }

    @Override public void onSurfaceChanged(GL10 unused, int w, int h) {
        width = w;
        height = h;
        createTarget();
    }

    private void createTarget() {
        if (fbo != 0) {
            GLES20.glDeleteFramebuffers(1, new int[]{fbo}, 0);
            GLES20.glDeleteTextures(1, new int[]{fboTex}, 0);
            GLES20.glDeleteRenderbuffers(1, new int[]{depth}, 0);
        }
        float s = new float[]{0.65f, 0.85f, 1.0f, 1.2f}[quality];
        eyeW = (int) (width / 2 * s);
        eyeH = (int) (height * s);
        fboTex = Gl.texture();
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, eyeW, eyeH, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null);
        int[] id = new int[1];
        GLES20.glGenRenderbuffers(1, id, 0);
        depth = id[0];
        GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, depth);
        GLES20.glRenderbufferStorage(GLES20.GL_RENDERBUFFER, GLES20.GL_DEPTH_COMPONENT16, eyeW, eyeH);
        GLES20.glGenFramebuffers(1, id, 0);
        fbo = id[0];
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo);
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, fboTex, 0);
        GLES20.glFramebufferRenderbuffer(GLES20.GL_FRAMEBUFFER, GLES20.GL_DEPTH_ATTACHMENT, GLES20.GL_RENDERBUFFER, depth);
    }

    @Override public void onDrawFrame(GL10 unused) {
        long nanos = System.nanoTime(), now = SystemClock.uptimeMillis();
        float dt = lastNanos == 0 ? 0.016f : Math.min((nanos - lastNanos) / 1e9f, 0.1f);
        lastNanos = nanos;
        frames++;
        if (now - fpsSince >= 1000) {
            fps = frames; frames = 0; fpsSince = now;
            // Resolução dinâmica: 3 segundos abaixo de 45 FPS reduzem um nível.
            slowSeconds = fps < 45 && now - start > 5000 ? slowSeconds + 1 : 0;
            if (slowSeconds >= 3 && quality > 0) { quality--; slowSeconds = 0; createTarget(); }
        }

        if (recenterRequested) { recenterRequested = false; yaw0 = Head.yaw(headRaw); }
        head = Head.recenter(headRaw, yaw0);
        if (menuToggleRequested) { menuToggleRequested = false; menu = !menu; }

        boolean splash = now - start < 3000;
        if (!splash) {
            updateHands(now, dt);
            interact(dt);
            sandbox.step(dt);
        }
        uploadTextures(now, splash);
        if (hud.webPage) {
            webTexture.updateTexImage();
            webTexture.getTransformMatrix(webMatrix);
        }

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo);
        GLES20.glViewport(0, 0, eyeW, eyeH);
        Matrix.perspectiveM(proj, 0, fov, (float) eyeW / eyeH, 0.05f, 30);
        for (int eye = 0; eye < 2; eye++) {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo);
            GLES20.glViewport(0, 0, eyeW, eyeH);
            drawScene(eye == 0 ? ipd / 2 : -ipd / 2, splash);
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
            GLES20.glViewport(eye * width / 2, 0, width / 2, height);
            GLES20.glDisable(GLES20.GL_DEPTH_TEST);
            GLES20.glDisable(GLES20.GL_BLEND);
            GLES20.glUseProgram(pLens);
            GLES20.glUniform1f(GLES20.glGetUniformLocation(pLens, "k"), lens);
            textured(pLens, identity, screen, screenUv, fboTex);
        }
    }

    private void updateHands(long now, float dt) {
        HandTracking.Frame f = tracking == null ? null : tracking.latest;
        boolean fresh = f != null && f.time != lastFrameTime;
        float frameDt = fresh && lastFrameTime != 0 ? (f.time - lastFrameTime) / 1000f : 0.033f;
        if (fresh) lastFrameTime = f.time;
        for (int h = 0; h < 2; h++) {
            if (fresh && f.img[h] != null) seen[h] = now;
            // Uma falha curta de detecção não apaga a mão; depois de 250 ms ela some.
            if (f == null || now - seen[h] > 250) {
                hands[h] = null;
                previous[h] = null;
                gestures[h].reset();
                for (OneEuro o : filters[h]) o.reset();
                continue;
            }
            if (fresh && f.img[h] != null) {
                V3[] raw = HandSpace.toCamera(f.img[h], f.world[h], camera.width, camera.height, camera.focalPx, handScale);
                if (passthrough) // acompanha a ampliação da imagem
                    for (int i = 0; i < 21; i++) raw[i] = new V3(raw[i].x * zoom, raw[i].y * zoom, raw[i].z);
                V3[] out = new V3[21];
                for (int i = 0; i < 21; i++)
                    out[i] = new V3(filters[h][i*3].filter(raw[i].x, frameDt), filters[h][i*3+1].filter(raw[i].y, frameDt),
                                    filters[h][i*3+2].filter(raw[i].z, frameDt));
                hands[h] = Predict.ahead(previous[h], out, frameDt, f.latency / 1000f); // referencial da cabeça
                previous[h] = out;
            }
        }
    }

    private void interact(float dt) {
        V3[] grip = new V3[2];
        V3[][] world = new V3[2][];
        hover = null;
        for (int h = 0; h < 2; h++) {
            pointer[h] = null;
            gestures[h].pinchStarted = false;
            gestures[h].menuTriggered = false;
            if (hands[h] == null) { dragging[h] = false; release(h); continue; }
            world[h] = new V3[21];
            for (int i = 0; i < 21; i++) world[h][i] = Head.rotate(head, hands[h][i]);
            gestures[h].update(world[h], h == 1, SystemClock.uptimeMillis());
            grip[h] = world[h][4].add(world[h][8]).mul(0.5f);
        }
        sandbox.positions(grip[0], grip[1]);
        for (int h = 0; h < 2; h++) {
            Gestures g = gestures[h];
            if (g.menuTriggered) { menu = !menu; host.click(); }
            if (world[h] == null) { sandbox.hand(h, new V3(0, 0, 0), false, dt); continue; }
            boolean onMenu = false;
            if (menu) {
                V3 dir = world[h][5].norm(); // raio da cabeça passando pela base do indicador
                if (dir.z < -0.1f) {
                    float t = panel.z / dir.z;
                    V3 hit = dir.mul(t);
                    float u = (hit.x - panel.x) / PW + 0.5f, v = 0.5f - (hit.y - panel.y) / PH;
                    if (u >= 0 && u <= 1 && v >= 0 && v <= 1) {
                        onMenu = true;
                        pointer[h] = hit;
                        String action = hud.hit(u * Hud.W, v * Hud.H);
                        if (action != null) hover = action;
                        if (hud.webPage) {
                            float x = u * Hud.W - 12, y = v * Hud.H - 64;
                            if (g.pinchStarted && "web".equals(action) && touchHand < 0) {
                                touchHand = h; touchX = x; touchY = y;
                                host.webTouch(0, x, y);
                            } else if (touchHand == h && g.pinch) {
                                touchX = x; touchY = y;
                                host.webTouch(2, x, y);
                            }
                        }
                        if (g.pinchStarted) {
                            if ("web".equals(action)) { /* toque tratado acima */ }
                            else if (action != null) press(action);
                            else if (v * Hud.H < Hud.TITLE) dragging[h] = true;
                        }
                    }
                    if (dragging[h] && g.pinch) panel = new V3(hit.x, hit.y - PH * 0.43f, panel.z);
                }
            }
            if (!g.pinch) { dragging[h] = false; release(h); }
            boolean holding = boxes && !hud.webPage && (g.pinch || g.fist) && !dragging[h] && (!onMenu || sandbox.holding(h));
            sandbox.hand(h, g.fist ? world[h][9] : grip[h], holding, dt);
        }
    }

    private void press(String action) {
        host.click();
        switch (action) {
            case "library": closeWebWindow(); hud.settingsPage = false; break;
            case "youtube": openSite("https://m.youtube.com"); break;
            case "instagram": openSite("https://www.instagram.com"); break;
            case "browser": openSite("https://www.google.com"); break;
            case "netflix": if (!host.launchApp(APPS[2][1])) error = "Netflix nao esta instalado"; break;
            case "back": host.webBack(); break;
            case "keyboard": host.keyboard(); break;
            case "settings": closeWebWindow(); hud.settingsPage = true; break;
            case "boxes": boxes = !boxes; break;
            case "pass": passthrough = !passthrough; break;
            case "hands": mode = (mode + 1) % MODES.length; break;
            case "color": color = (color + 1) % COLORS.length; break;
            case "recenter": recenterRequested = true; break;
            case "reset": sandbox.reset(); boxes = true; break;
            case "close": menu = false; break;
            case "exit": host.exit(); break;
            case "ipd-": ipd = Math.max(0.050f, ipd - 0.002f); break;
            case "ipd+": ipd = Math.min(0.075f, ipd + 0.002f); break;
            case "fov-": fov = Math.max(60, fov - 5); break;
            case "fov+": fov = Math.min(110, fov + 5); break;
            case "lens-": lens = Math.max(0, lens - 0.03f); break;
            case "lens+": lens = Math.min(0.5f, lens + 0.03f); break;
            case "size-": handScale = Math.max(0.7f, handScale - 0.05f); break;
            case "size+": handScale = Math.min(1.4f, handScale + 0.05f); break;
            case "light-": light = Math.max(0.4f, light - 0.1f); break;
            case "light+": light = Math.min(1.8f, light + 0.1f); break;
            case "zoom-": zoom = Math.max(1f, zoom - 0.1f); break;
            case "zoom+": zoom = Math.min(2f, zoom + 0.1f); break;
            case "contrast-": contrast = Math.max(0.6f, contrast - 0.1f); break;
            case "contrast+": contrast = Math.min(1.6f, contrast + 0.1f); break;
            case "quality": quality = (quality + 1) % 4; createTarget(); break;
            default: break;
        }
        store();
    }

    private void restore() {
        passthrough = host.load("pass", 1) > 0;
        mode = (int) host.load("mode", 0) % MODES.length;
        ipd = host.load("ipd", ipd); fov = host.load("fov", fov); lens = host.load("lens", lens);
        handScale = host.load("hand", handScale); light = host.load("light", light);
        zoom = host.load("zoom", zoom); contrast = host.load("contrast", contrast);
    }

    private void store() {
        host.save("pass", passthrough ? 1 : 0); host.save("mode", mode);
        host.save("ipd", ipd); host.save("fov", fov); host.save("lens", lens);
        host.save("hand", handScale); host.save("light", light);
        host.save("zoom", zoom); host.save("contrast", contrast);
    }

    private void openSite(String url) {
        hud.webPage = true;
        host.openWeb(url, webSurface);
    }

    private void closeWebWindow() {
        touchHand = -1;
        if (hud.webPage) host.closeWeb();
        hud.webPage = false;
    }

    private void release(int h) {
        if (touchHand != h) return;
        touchHand = -1;
        host.webTouch(1, touchX, touchY);
    }

    private static int externalTexture() {
        int[] t = new int[1];
        GLES20.glGenTextures(1, t, 0);
        int target = android.opengl.GLES11Ext.GL_TEXTURE_EXTERNAL_OES;
        GLES20.glBindTexture(target, t[0]);
        GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
        GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
        return t[0];
    }

    private void drawWeb() {
        Matrix.setIdentityM(model, 0);
        Matrix.translateM(model, 0, panel.x, panel.y + (0.5f - (64 + WebWindow.H / 2f) / Hud.H) * PH, panel.z + 0.002f);
        Matrix.scaleM(model, 0, PW * WebWindow.W / Hud.W, PH * WebWindow.H / Hud.H, 1);
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);
        GLES20.glUseProgram(pWeb);
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(pWeb, "uM"), 1, false, mvp, 0);
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(pWeb, "uT"), 1, false, webMatrix, 0);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(android.opengl.GLES11Ext.GL_TEXTURE_EXTERNAL_OES, webTex);
        GLES20.glEnableVertexAttribArray(0);
        GLES20.glEnableVertexAttribArray(1);
        GLES20.glVertexAttribPointer(0, 3, GLES20.GL_FLOAT, false, 0, quad);
        GLES20.glVertexAttribPointer(1, 2, GLES20.GL_FLOAT, false, 0, screenUv);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
    }

    private void uploadTextures(long now, boolean splash) {
        Bitmap frame = cameraFrame.getAndSet(null);
        if (frame != null) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, camTex);
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, frame, 0);
            hasCamera = true;
        }
        if (now - lastHud < 100) return;
        lastHud = now;
        if (splash) hud.splash(host.sensors(), (now - start) / 2800f);
        else {
            HandTracking.Frame f = tracking == null ? null : tracking.latest;
            int count = (hands[0] != null ? 1 : 0) + (hands[1] != null ? 1 : 0);
            String status = "Maos " + count + "  " + MODES[mode] + "  FPS " + fps
                + (f == null ? "" : "  " + f.latency + " ms " + (tracking.gpu ? "GPU" : "CPU"));
            String warning = !error.isEmpty() ? error : count == 0 ? "Mostre as maos para a camera" : "";
            if (hud.settingsPage)
                status = String.format("IPD %.0f FOV %.0f Zoom %.1f Cam %.1fx  ", ipd * 1000, fov, zoom, camera.zoomRatio) + status;
            hud.draw(host.info(), status, warning, hover);
        }
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, hudTex);
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, hud.bitmap, 0);
    }

    private void drawScene(float eyeOffset, boolean splash) {
        GLES20.glClearColor(0.005f, 0.008f, 0.025f, 1);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        float[] h = head;
        // view = translação do olho * transposta da orientação (colunas do OpenGL)
        float[] rot = {h[0],h[1],h[2],0,  h[3],h[4],h[5],0,  h[6],h[7],h[8],0,  0,0,0,1};
        Matrix.setIdentityM(model, 0);
        Matrix.translateM(model, 0, eyeOffset, 0, 0);
        Matrix.multiplyMM(view, 0, model, 0, rot, 0);
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0);

        if (passthrough && hasCamera && !splash) {
            GLES20.glDisable(GLES20.GL_DEPTH_TEST);
            float d = 2;
            Matrix.setIdentityM(model, 0);
            Matrix.translateM(model, 0, eyeOffset, 0, -d);
            Matrix.scaleM(model, 0, camera.width / camera.focalPx * d * zoom, camera.height / camera.focalPx * d * zoom, 1);
            Matrix.multiplyMM(mvp, 0, proj, 0, model, 0);
            brightness(light);
            GLES20.glUniform1f(GLES20.glGetUniformLocation(pTex, "k"), contrast);
            textured(pTex, mvp, quad, quadUv, camTex);
        }
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        if (!passthrough && !splash) {
            for (int i = -6; i <= 6; i++) {
                box(new V3(i * 0.5f, Sandbox.FLOOR, 0), .006f, .002f, 6, .05f, .2f, .5f);
                box(new V3(0, Sandbox.FLOOR, i * 0.5f), 6, .002f, .006f, .05f, .2f, .5f);
            }
        }
        if (!splash && boxes) {
            box(new V3(0, Sandbox.TABLE - 0.011f, -0.55f), 1.0f, 0.02f, 0.5f, .12f, .12f, .16f);
            for (Sandbox.Box b : sandbox.boxes) {
                float[] c = COLORS[b.color];
                box(b.pos, b.size, b.size, b.size, c[0] * .8f, c[1] * .8f, c[2] * .8f);
            }
        }
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA); // bitmaps pré-multiplicados
        if (menu || splash) {
            Matrix.setIdentityM(model, 0);
            Matrix.translateM(model, 0, panel.x, panel.y, panel.z);
            Matrix.scaleM(model, 0, PW, PH, 1);
            Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);
            brightness(1);
            textured(pTex, mvp, quad, quadUv, hudTex);
            if (hud.webPage && !splash) drawWeb();
        }
        GLES20.glDisable(GLES20.GL_BLEND);
        if (splash) return;
        GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT); // mãos e ponteiros sempre visíveis
        for (int i = 0; i < 2; i++) {
            if (pointer[i] != null) box(pointer[i], .018f, .018f, .004f, 1, 1, 1);
            if (hands[i] == null) continue;
            if (mode == 0) controller(hands[i], gestures[i], i);
            else if (mode == 1) skeleton(hands[i]);
        }
    }

    private void skeleton(V3[] p) {
        lineBuffer.position(0);
        for (int[] b : BONES)
            for (int i : b) {
                V3 w = Head.rotate(head, p[i]);
                lineBuffer.put(w.x).put(w.y).put(w.z);
            }
        lineBuffer.position(0);
        float[] c = COLORS[color];
        solid(vp, lineBuffer, c[0], c[1], c[2]);
        GLES20.glLineWidth(4);
        GLES20.glDrawArrays(GLES20.GL_LINES, 0, BONES.length * 2);
        GLES20.glDrawArrays(GLES20.GL_POINTS, 0, BONES.length * 2);
    }

    /** Controle 3D preso à orientação da palma. h: 0 = esquerdo, 1 = direito. */
    private void controller(V3[] p, Gestures g, int h) {
        V3 wrist = Head.rotate(head, p[0]), mid = Head.rotate(head, p[9]);
        V3 index = Head.rotate(head, p[5]), little = Head.rotate(head, p[17]);
        V3 f = mid.sub(wrist).norm();
        V3 across = (h == 1 ? little.sub(index) : index.sub(little)).norm();
        V3 u = across.cross(f).norm();
        V3 s = f.cross(u).norm();
        V3 o = wrist.add(mid).mul(0.5f);
        float[] frame = {s.x, s.y, s.z, 0,  u.x, u.y, u.z, 0,  f.x, f.y, f.z, 0,  o.x, o.y, o.z, 1};
        ControllerModel model = models[h];
        for (int i = 0; i < model.parts.size(); i++) {
            ControllerModel.Part part = model.parts.get(i);
            float[] local = frame.clone();
            Matrix.translateM(local, 0, 0, offset(part.id, g, h), 0);
            Matrix.multiplyMM(mvp, 0, vp, 0, local, 0);
            GLES20.glUseProgram(pLit);
            GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(pLit, "uM"), 1, false, mvp, 0);
            GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(pLit, "uW"), 1, false, local, 0);
            GLES20.glUniform4f(GLES20.glGetUniformLocation(pLit, "uC"), part.color[0], part.color[1], part.color[2], 1);
            FloatBuffer data = meshes[h][i];
            GLES20.glDisableVertexAttribArray(1);
            GLES20.glEnableVertexAttribArray(0);
            GLES20.glEnableVertexAttribArray(2);
            data.position(0);
            GLES20.glVertexAttribPointer(0, 3, GLES20.GL_FLOAT, false, 24, data);
            data.position(3);
            GLES20.glVertexAttribPointer(2, 3, GLES20.GL_FLOAT, false, 24, data);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, part.data.length / 6);
            GLES20.glDisableVertexAttribArray(2);
        }
        GLES20.glEnable(GLES20.GL_BLEND);
        brightness(1);
        for (ControllerModel.Label label : model.labels) {
            float[] local = frame.clone();
            Matrix.translateM(local, 0, label.a, label.b + offset(label.id, g, h) + 0.0002f, label.c);
            Matrix.scaleM(local, 0, label.size, 1, label.size);
            Matrix.multiplyMM(mvp, 0, vp, 0, local, 0);
            int cells = ControllerModel.GLYPHS.length;
            float u0 = (float) label.glyph / cells, u1 = (float) (label.glyph + 1) / cells;
            glyphUv.position(0);
            glyphUv.put(u0).put(1).put(u1).put(1).put(u0).put(0).put(u1).put(0).position(0);
            textured(pTex, mvp, flat, glyphUv, glyphTex);
        }
        GLES20.glDisable(GLES20.GL_BLEND);
    }

    private static float offset(int id, Gestures g, int h) {
        boolean down;
        switch (id) {
            case ControllerModel.TRIGGER: return g.pinch ? 0.006f : 0;
            case ControllerModel.GRIP: down = g.fist; break;
            case ControllerModel.A: down = g.middle; break;
            case ControllerModel.B: down = g.ring; break;
            case ControllerModel.STICK: case ControllerModel.PAD: down = g.little; break;
            case ControllerModel.MENU: down = g.palmUp; break;
            case ControllerModel.SYSTEM: down = h == 0 && g.middle; break;
            default: down = false;
        }
        return down ? -0.0025f : 0;
    }

    private void brightness(float value) {
        GLES20.glUseProgram(pTex);
        GLES20.glUniform1f(GLES20.glGetUniformLocation(pTex, "b"), value);
        GLES20.glUniform1f(GLES20.glGetUniformLocation(pTex, "k"), 1);
    }

    private static Bitmap glyphAtlas(Host host) {
        int cells = ControllerModel.GLYPHS.length;
        Bitmap b = Bitmap.createBitmap(128 * cells, 128, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        p.setColor(Color.WHITE);
        p.setFakeBoldText(true);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(96);
        for (int i = 0; i < cells; i++) {
            String glyph = ControllerModel.GLYPHS[i];
            if (!glyph.endsWith(".png")) { c.drawText(glyph, 128 * i + 64, 98, p); continue; }
            Bitmap logo = host.asset(glyph);
            if (logo == null) continue;
            float h = 128f * logo.getHeight() / logo.getWidth();
            c.drawBitmap(logo, null, new RectF(128 * i, 64 - h / 2, 128 * (i + 1), 64 + h / 2), p);
        }
        return b;
    }

    private void box(V3 p, float sx, float sy, float sz, float r, float g, float b) {
        float[] m = {sx,0,0,0,  0,sy,0,0,  0,0,sz,0,  p.x,p.y,p.z,1};
        drawCube(m, r, g, b);
    }

    private void drawCube(float[] m, float r, float g, float b) {
        Matrix.multiplyMM(mvp, 0, vp, 0, m, 0);
        for (int face = 0; face < 6; face++) {
            float shade = new float[]{.75f, .75f, 1, .45f, .9f, .6f}[face];
            solid(mvp, cube, r * shade, g * shade, b * shade);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, face * 6, 6);
        }
    }

    private void solid(float[] m, FloatBuffer vertices, float r, float g, float b) {
        GLES20.glUseProgram(pColor);
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(pColor, "uM"), 1, false, m, 0);
        GLES20.glUniform4f(GLES20.glGetUniformLocation(pColor, "uC"), r, g, b, 1);
        GLES20.glDisableVertexAttribArray(1);
        GLES20.glEnableVertexAttribArray(0);
        GLES20.glVertexAttribPointer(0, 3, GLES20.GL_FLOAT, false, 0, vertices);
    }

    private void textured(int program, float[] m, FloatBuffer vertices, FloatBuffer uv, int texture) {
        GLES20.glUseProgram(program);
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program, "uM"), 1, false, m, 0);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture);
        GLES20.glEnableVertexAttribArray(0);
        GLES20.glEnableVertexAttribArray(1);
        GLES20.glVertexAttribPointer(0, 3, GLES20.GL_FLOAT, false, 0, vertices);
        GLES20.glVertexAttribPointer(1, 2, GLES20.GL_FLOAT, false, 0, uv);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
    }

    private static FloatBuffer cube() {
        float[] v = new float[108];
        int n = 0;
        int[][] corners = {{-1,-1},{1,-1},{1,1},{-1,-1},{1,1},{-1,1}};
        for (int face = 0; face < 6; face++) {
            int axis = face / 2;
            float sign = face % 2 == 0 ? 0.5f : -0.5f;
            for (int[] c : corners) {
                float[] p = new float[3];
                p[axis] = sign;
                p[(axis + 1) % 3] = c[0] * 0.5f;
                p[(axis + 2) % 3] = c[1] * 0.5f;
                for (float x : p) v[n++] = x;
            }
        }
        return Gl.buffer(v);
    }
}
