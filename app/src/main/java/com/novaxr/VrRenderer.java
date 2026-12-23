package com.novaxr;

import android.graphics.Bitmap;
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
    interface Host { void exit(); void click(); String info(); String sensors(); }

    private static final String VS = "uniform mat4 uM; attribute vec4 aPos; attribute vec2 aUv; varying vec2 v;"
        + "void main(){ v=aUv; gl_Position=uM*aPos; gl_PointSize=10.0; }";
    private static final String FS_COLOR = "precision mediump float; uniform vec4 uC; void main(){ gl_FragColor=uC; }";
    private static final String FS_TEX = "precision mediump float; uniform sampler2D t; varying vec2 v;"
        + "void main(){ gl_FragColor=texture2D(t,v); }";
    private static final String FS_LENS = "precision mediump float; uniform sampler2D t; uniform float k; varying vec2 v;"
        + "void main(){ vec2 p=v*2.0-1.0; float r=dot(p,p); vec2 q=p*(1.0+k*r+k*0.5*r*r)/(1.0+k*0.5);"
        + " vec2 s=q*0.5+0.5; if(s.x<0.0||s.x>1.0||s.y<0.0||s.y>1.0) gl_FragColor=vec4(0,0,0,1);"
        + " else gl_FragColor=texture2D(t,s); }";

    private static final int[][] BONES = {{0,1},{1,2},{2,3},{3,4},{0,5},{5,6},{6,7},{7,8},{5,9},{9,10},{10,11},{11,12},
        {9,13},{13,14},{14,15},{15,16},{13,17},{17,18},{18,19},{19,20},{0,17}};
    private static final float[][] COLORS = {{.09f,.47f,1}, {1,1,1}, {.1f,1,.6f}, {1,.3f,.8f}};
    static final String[] MODES = {"Esqueleto", "Controles", "Invisiveis"};
    private static final float PW = 1.2f, PH = 0.75f;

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
    private final V3[] pointer = new V3[2];
    private final boolean[] dragging = new boolean[2];

    private int mode, quality = 1, color;
    private boolean passthrough, menu = true, hasCamera;
    private float ipd = 0.063f, fov = 85, lens = 0.22f, handScale = 1, yaw0;
    private float[] head = headRaw;
    private V3 panel = new V3(0, 0.05f, -1.2f);
    private int hover = -1;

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
    private final FloatBuffer lineBuffer = Gl.buffer(new float[BONES.length * 6]);

    VrRenderer(Host host, HandTracking tracking, CameraSource camera) {
        this.host = host;
        this.tracking = tracking;
        this.camera = camera;
        for (OneEuro[] hand : filters)
            for (int i = 0; i < hand.length; i++) hand[i] = new OneEuro(1.5f, 8f);
        Matrix.setIdentityM(identity, 0);
    }

    void setHead(float[] h) { headRaw = h; }

    @Override public void onSurfaceCreated(GL10 unused, EGLConfig config) {
        pColor = Gl.program(VS, FS_COLOR);
        pTex = Gl.program(VS, FS_TEX);
        pLens = Gl.program(VS, FS_LENS);
        camTex = Gl.texture();
        hudTex = Gl.texture();
        hasCamera = false;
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
        if (now - fpsSince >= 1000) { fps = frames; frames = 0; fpsSince = now; }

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
            if (f == null || now - f.time > 300 || (fresh && f.img[h] == null)) {
                hands[h] = null;
                gestures[h].reset();
                for (OneEuro o : filters[h]) o.reset();
                continue;
            }
            if (fresh) {
                V3[] raw = HandSpace.toCamera(f.img[h], f.world[h], CameraSource.W, CameraSource.H, camera.focalPx, handScale);
                V3[] out = new V3[21];
                for (int i = 0; i < 21; i++)
                    out[i] = new V3(filters[h][i*3].filter(raw[i].x, frameDt), filters[h][i*3+1].filter(raw[i].y, frameDt),
                                    filters[h][i*3+2].filter(raw[i].z, frameDt));
                hands[h] = out; // referencial da cabeça
            }
        }
    }

    private void interact(float dt) {
        V3[] grip = new V3[2];
        V3[][] world = new V3[2][];
        hover = -1;
        for (int h = 0; h < 2; h++) {
            pointer[h] = null;
            gestures[h].pinchStarted = false;
            gestures[h].menuTriggered = false;
            if (hands[h] == null) { dragging[h] = false; continue; }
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
                        int button = hud.hit(u * Hud.W, v * Hud.H);
                        if (button >= 0) hover = button;
                        if (g.pinchStarted) {
                            if (button >= 0) press(button);
                            else if (v * Hud.H < Hud.BAR) dragging[h] = true;
                        }
                    }
                    if (dragging[h] && g.pinch) panel = new V3(hit.x, hit.y - PH * 0.4f, panel.z);
                }
            }
            if (!g.pinch) dragging[h] = false;
            boolean holding = (g.pinch || g.fist) && !dragging[h] && (!onMenu || sandbox.holding(h));
            sandbox.hand(h, g.fist ? world[h][9] : grip[h], holding, dt);
        }
    }

    private void press(int button) {
        host.click();
        switch (Hud.BUTTONS[button]) {
            case "Maos": mode = (mode + 1) % MODES.length; break;
            case "Passthrough": passthrough = !passthrough; break;
            case "Recentrar": recenterRequested = true; break;
            case "Reiniciar caixas": sandbox.reset(); break;
            case "IPD -": ipd = Math.max(0.050f, ipd - 0.002f); break;
            case "IPD +": ipd = Math.min(0.075f, ipd + 0.002f); break;
            case "FOV -": fov = Math.max(60, fov - 5); break;
            case "FOV +": fov = Math.min(110, fov + 5); break;
            case "Lente -": lens = Math.max(0, lens - 0.03f); break;
            case "Lente +": lens = Math.min(0.5f, lens + 0.03f); break;
            case "Mao -": handScale = Math.max(0.7f, handScale - 0.05f); break;
            case "Mao +": handScale = Math.min(1.4f, handScale + 0.05f); break;
            case "Qualidade": quality = (quality + 1) % 4; createTarget(); break;
            case "Cor": color = (color + 1) % COLORS.length; break;
            case "Fechar menu": menu = false; break;
            default: host.exit();
        }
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
            String status = "Maos: " + count + "  " + MODES[mode] + "  FPS " + fps
                + (f == null ? "" : "  " + f.latency + " ms");
            String info = host.info() + String.format("  IPD %.0f  FOV %.0f  Mao %.2f  Q%d",
                ipd * 1000, fov, handScale, quality + 1);
            String warning = !error.isEmpty() ? error : count == 0 ? "Rastreamento das maos perdido: mostre as maos a camera" : "";
            hud.draw(status, info, warning, hover);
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
            Matrix.scaleM(model, 0, CameraSource.W / camera.focalPx * d, CameraSource.H / camera.focalPx * d, 1);
            Matrix.multiplyMM(mvp, 0, proj, 0, model, 0);
            textured(pTex, mvp, quad, quadUv, camTex);
        }
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        if (!passthrough && !splash) {
            for (int i = -6; i <= 6; i++) {
                box(new V3(i * 0.5f, Sandbox.FLOOR, 0), .006f, .002f, 6, .05f, .2f, .5f);
                box(new V3(0, Sandbox.FLOOR, i * 0.5f), 6, .002f, .006f, .05f, .2f, .5f);
            }
        }
        if (!splash) {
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
            textured(pTex, mvp, quad, quadUv, hudTex);
        }
        GLES20.glDisable(GLES20.GL_BLEND);
        if (splash) return;
        GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT); // mãos e ponteiros sempre visíveis
        for (int i = 0; i < 2; i++) {
            if (pointer[i] != null) box(pointer[i], .018f, .018f, .004f, 1, 1, 1);
            if (hands[i] == null) continue;
            if (mode == 0) skeleton(hands[i]);
            else if (mode == 1) controller(hands[i], gestures[i], i == 1);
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

    /** Controle original montado com blocos, preso à orientação da palma. */
    private void controller(V3[] p, Gestures g, boolean right) {
        V3 wrist = Head.rotate(head, p[0]), mid = Head.rotate(head, p[9]);
        V3 index = Head.rotate(head, p[5]), little = Head.rotate(head, p[17]);
        V3 fwd = mid.sub(wrist).norm();
        V3 side = (right ? little.sub(index) : index.sub(little)).norm();
        V3 up = side.cross(fwd).norm();
        side = fwd.cross(up).norm();
        V3 o = wrist.add(mid).mul(0.5f);
        part(o, side, up, fwd, 0, 0, -0.02f, .035f, .03f, .11f, .85f, .85f, .9f);               // punho
        part(o, side, up, fwd, 0, .012f, .045f, .065f, .018f, .055f, .1f, .1f, .14f);          // topo
        part(o, side, up, fwd, -.015f, g.middle ? .022f : .028f, .055f, .014f, .012f, .014f, .1f, .5f, 1); // A / X
        part(o, side, up, fwd, -.015f, g.ring ? .022f : .028f, .035f, .014f, .012f, .014f, 1, 1, 1);       // B / Y
        part(o, side, up, fwd, .016f, .031f, g.little ? .058f : .048f, .012f, .022f, .012f, .4f, .4f, .45f); // analógico
        part(o, side, up, fwd, 0, g.pinch ? -.006f : -.016f, .055f, .022f, .014f, .03f, .1f, .5f, 1);       // gatilho
        part(o, side, up, fwd, 0, -.004f, -.01f, g.fist ? .038f : .048f, .018f, .03f, .3f, .3f, .35f);      // grip
        part(o, side, up, fwd, 0, .022f, .014f, .01f, .006f, .01f, g.palmUp ? 0 : .6f, .6f, .7f);           // menu
    }

    private void part(V3 o, V3 s, V3 u, V3 f, float a, float b, float c, float sx, float sy, float sz,
                      float r, float g, float bl) {
        V3 at = o.add(s.mul(a)).add(u.mul(b)).add(f.mul(c));
        float[] m = {s.x*sx, s.y*sx, s.z*sx, 0,  u.x*sy, u.y*sy, u.z*sy, 0,  f.x*sz, f.y*sz, f.z*sz, 0,  at.x, at.y, at.z, 1};
        drawCube(m, r, g, bl);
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
