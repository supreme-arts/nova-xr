package com.novaxr.core;

import java.util.ArrayList;
import java.util.List;

/** Física simples de cubos alinhados aos eixos: pegar, arremessar, empilhar, redimensionar. */
public final class Sandbox {
    public static final float FLOOR = -1.0f, TABLE = -0.45f;

    public static final class Box {
        public V3 pos, vel = new V3(0, 0, 0);
        public float size;
        public final int color;
        Box(V3 pos, float size, int color) { this.pos = pos; this.size = size; this.color = color; }
    }

    public final List<Box> boxes = new ArrayList<>();
    private final Box[] held = new Box[2];
    private final V3[] offset = new V3[2];
    private float startDist, startSize;

    public Sandbox() { reset(); }

    public void reset() {
        boxes.clear();
        held[0] = held[1] = null;
        for (int i = 0; i < 4; i++)
            boxes.add(new Box(new V3(-0.24f + i * 0.16f, TABLE + 0.04f, -0.5f), 0.08f, i));
    }

    /** Chamar a cada quadro por mão. grip=false solta. */
    public void hand(int h, V3 at, boolean grip, float dt) {
        Box b = held[h];
        int other = 1 - h;
        if (!grip) {
            if (b != null) {
                held[h] = null;
                if (held[other] == b) offset[other] = null;
            }
            return;
        }
        if (b == null) {
            for (Box c : boxes) { // a caixa mais próxima dentro do alcance
                if (c.pos.dist(at) < c.size * 0.9f + 0.03f && (b == null || c.pos.dist(at) < b.pos.dist(at))) b = c;
            }
            if (b == null) return;
            held[h] = b;
            offset[h] = b.pos.sub(at);
            if (held[other] == b) { startDist = -1; startSize = b.size; }
        }
        if (held[other] == b) {
            if (h == 1) return; // a mão 0 calcula o gesto de duas mãos
            V3 o = lastAt[1];
            if (o == null) return;
            float d = at.dist(o);
            if (startDist < 0) startDist = Math.max(d, 0.02f);
            b.size = Math.max(0.04f, Math.min(0.3f, startSize * d / startDist));
            b.pos = at.add(o).mul(0.5f);
            b.vel = new V3(0, 0, 0);
            return;
        }
        if (offset[h] == null) offset[h] = b.pos.sub(at);
        V3 next = at.add(offset[h]);
        if (dt > 0) b.vel = b.vel.mul(0.5f).add(next.sub(b.pos).mul(0.5f / dt));
        b.pos = next;
    }

    private final V3[] lastAt = new V3[2];
    /** Posições das duas mãos no quadro atual, antes de chamar hand(). */
    public void positions(V3 a, V3 b) { lastAt[0] = a; lastAt[1] = b; }

    public boolean holding(int h) { return held[h] != null; }

    public void step(float dt) {
        dt = Math.min(dt, 0.033f);
        for (Box b : boxes) {
            if (b == held[0] || b == held[1]) continue;
            b.vel = new V3(b.vel.x, b.vel.y - 9.8f * dt, b.vel.z);
            b.pos = b.pos.add(b.vel.mul(dt));
            float half = b.size / 2;
            boolean overTable = Math.abs(b.pos.x) < 0.5f && Math.abs(b.pos.z + 0.55f) < 0.25f;
            float ground = overTable && b.pos.y > TABLE - half ? TABLE : FLOOR;
            if (b.pos.y - half < ground) rest(b, ground + half);
            for (Box o : boxes) {
                if (o == b) continue;
                float gap = (b.size + o.size) / 2;
                V3 d = b.pos.sub(o.pos);
                float px = gap - Math.abs(d.x), py = gap - Math.abs(d.y), pz = gap - Math.abs(d.z);
                if (px <= 0 || py <= 0 || pz <= 0) continue;
                if (py <= px && py <= pz) { if (d.y > 0) rest(b, o.pos.y + gap); }
                else if (px <= pz) b.pos = new V3(o.pos.x + Math.copySign(gap, d.x), b.pos.y, b.pos.z);
                else b.pos = new V3(b.pos.x, b.pos.y, o.pos.z + Math.copySign(gap, d.z));
            }
        }
    }

    private static void rest(Box b, float y) {
        b.pos = new V3(b.pos.x, y, b.pos.z);
        b.vel = new V3(b.vel.x * 0.8f, 0, b.vel.z * 0.8f);
    }
}
