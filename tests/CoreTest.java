import com.novaxr.core.*;

/** Testes da lógica pura, sem Android. */
public class CoreTest {
    static int passed, failed;
    static void check(String name, boolean ok) {
        if (ok) passed++; else failed++;
        System.out.println((ok ? "OK    " : "FALHA ") + name);
    }

    /** Mão direita, palma para cima, dedos à frente. curled: dedos recolhidos (1=indicador..4=mínimo). */
    static V3[] hand(int... curled) {
        V3[] p = new V3[21];
        p[0] = new V3(0, 0, 0);
        p[1] = new V3(.025f, 0, -.02f); p[2] = new V3(.045f, 0, -.035f);
        p[3] = new V3(.06f, 0, -.05f); p[4] = new V3(.075f, 0, -.065f);
        float[] x = {.025f, 0, -.02f, -.04f};
        for (int f = 0; f < 4; f++) {
            boolean c = false;
            for (int i : curled) if (i == f + 1) c = true;
            float[] z = c ? new float[]{-.09f, -.11f, -.08f, -.06f} : new float[]{-.09f, -.12f, -.145f, -.17f};
            for (int j = 0; j < 4; j++) p[5 + f * 4 + j] = new V3(x[f], 0, z[j]);
        }
        return p;
    }

    /** Imagem com textura deslocada (dx, dy). */
    static byte[] textured(int w, int h, int dx, int dy) {
        byte[] out = new byte[w * h];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int cx = (x - dx + 1000) / 3, cy = (y - dy + 1000) / 3;
                out[y * w + x] = (byte) (((cx * 73856093) ^ (cy * 19349663)) >>> 3);
            }
        return out;
    }

    public static void main(String[] args) {
        Gestures g = new Gestures();
        g.update(hand(), true, 0);
        check("mao aberta", g.open && !g.fist && !g.pinch);
        check("palma para cima detectada", g.palmUp);
        check("menu nao abre na hora", !g.menuTriggered);
        g.update(hand(), true, 800);
        check("menu abre apos 700 ms", g.menuTriggered);
        g.update(hand(), true, 900);
        check("menu nao repete", !g.menuTriggered);
        g.reset();
        g.update(hand(), false, 0);
        check("mao esquerda com a mesma geometria = palma para baixo", !g.palmUp);

        g.reset();
        g.update(hand(1, 2, 3, 4), true, 0);
        check("punho fechado", g.fist && !g.open);
        g.update(hand(2, 3, 4), true, 10);
        check("apontar", g.point && !g.fist);

        V3[] p = hand();
        p[4] = p[8];
        g.reset();
        g.update(p, true, 0);
        check("pinca exige tempo minimo", !g.pinch);
        g.update(p, true, 70);
        check("pinca confirmada", g.pinch && g.pinchStarted);
        g.update(p, true, 90);
        check("inicio da pinca dispara uma vez", g.pinch && !g.pinchStarted);
        p[4] = p[8].add(new V3(.036f, 0, 0));
        g.update(p, true, 100);
        check("histerese mantem a pinca", g.pinch);
        p[4] = p[8].add(new V3(.08f, 0, 0));
        g.update(p, true, 110);
        check("pinca solta", !g.pinch);

        OneEuro f = new OneEuro(1.5f, 8);
        float min = 9, max = -9;
        for (int i = 0; i < 90; i++) {
            float v = f.filter(0.5f + (i % 2 == 0 ? .003f : -.003f), 1 / 30f);
            if (i > 30) { min = Math.min(min, v); max = Math.max(max, v); }
        }
        check("filtro reduz tremor (" + (max - min) * 1000 + " mm de 6 mm)", max - min < .003f);

        // Mão sintética a 0,40 m, focal 500 px, 640x480.
        float[] world = new float[63], img = new float[42];
        V3[] flat = hand();
        for (int i = 0; i < 21; i++) {
            world[i * 3] = flat[i].x; world[i * 3 + 1] = flat[i].z; world[i * 3 + 2] = 0;
            img[i * 2] = 0.5f + flat[i].x * 500 / .4f / 640;
            img[i * 2 + 1] = 0.5f + flat[i].z * 500 / .4f / 480;
        }
        V3[] cam = HandSpace.toCamera(img, world, 640, 480, 500, 1);
        check("profundidade pinhole = 0,40 m", Math.abs(cam[0].z + .4f) < .005f);
        check("eixo Y invertido corretamente", cam[8].y > cam[0].y);

        // Aparelho em pé em paisagem: tela para o sul (usuário olha para o norte).
        float[] r = {0, 0, 1,  1, 0, 0,  0, 1, 0}; // orientação arbitrária para testar o recentramento
        float[] upright = {0, -1, 0,  0, 0, -1,  1, 0, 0};
        V3 fwd = Head.rotate(Head.fromSensor(upright, false), new V3(0, 0, -1));
        V3 up = Head.rotate(Head.fromSensor(upright, false), new V3(0, 1, 0));
        check("cabeca olha no horizonte", Math.abs(fwd.y) < 1e-5 && Math.abs(fwd.len() - 1) < 1e-5);
        check("cima continua cima", up.y > .999f);
        float[] h = Head.fromSensor(r, false);
        V3 c = Head.rotate(Head.recenter(h, Head.yaw(h)), new V3(0, 0, -1));
        check("recentrar aponta para -Z", Math.abs(c.x) < 1e-5 && c.z < 0);

        Sandbox s = new Sandbox();
        for (int i = 0; i < 120; i++) s.step(1 / 60f);
        Sandbox.Box a = s.boxes.get(0), b = s.boxes.get(1);
        check("caixa repousa na mesa", Math.abs(a.pos.y - (Sandbox.TABLE + .04f)) < .002f);
        b.pos = new V3(a.pos.x, a.pos.y + .2f, a.pos.z);
        for (int i = 0; i < 120; i++) s.step(1 / 60f);
        check("empilhar caixas", Math.abs(b.pos.y - a.pos.y - .08f) < .002f);
        s.positions(b.pos, null);
        s.hand(0, b.pos, true, 1 / 60f);
        check("pegar caixa", s.holding(0));
        for (int i = 1; i <= 10; i++) s.hand(0, new V3(a.pos.x, a.pos.y + .2f, a.pos.z - i * .02f), true, 1 / 60f);
        s.hand(0, b.pos, false, 1 / 60f);
        check("arremesso preserva velocidade", !s.holding(0) && b.vel.z < -.5f);

        s.reset();
        V3 mid = s.boxes.get(0).pos;
        V3 l = mid.add(new V3(-.05f, 0, 0)), rr = mid.add(new V3(.05f, 0, 0));
        s.positions(l, rr);
        s.hand(0, l, true, .016f); s.hand(1, rr, true, .016f); s.hand(0, l, true, .016f);
        l = mid.add(new V3(-.1f, 0, 0)); rr = mid.add(new V3(.1f, 0, 0));
        s.positions(l, rr);
        s.hand(0, l, true, .016f);
        check("duas maos redimensionam", Math.abs(s.boxes.get(0).size - .16f) < .002f);

        HandMotion motion = new HandMotion();
        V3[] one = new V3[21], two = new V3[21];
        for (int i = 0; i < 21; i++) { one[i] = new V3(0, 0, -.4f); two[i] = new V3(.02f, 0, -.4f); }
        motion.observe(one, 0, .1f); motion.sample(0, .016f);
        motion.observe(two, .033f, .1f);
        V3[] shown = null;
        for (int i = 0; i < 12; i++) shown = motion.sample(.033f + i * .0005f, .016f);
        check("movimento projeta a frente da ultima deteccao", shown[0].x > .025f && shown[0].x < .0701f);
        HandMotion still = new HandMotion();
        still.observe(one, 0, .1f); still.observe(one, .033f, .1f);
        check("mao parada nao treme", Math.abs(still.sample(.05f, .016f)[0].x) < 1e-6);

        g.reset();
        V3[] gun = hand(2, 3, 4);
        g.update(gun, true, 0);
        check("gesto de arma armado", g.gun && !g.fired);
        gun[4] = gun[5].add(new V3(.015f, 0, 0));
        g.update(gun, true, 30);
        check("polegar desce e atira", g.fired);
        g.update(gun, true, 60);
        check("um tiro por movimento", !g.fired);

        Range range = new Range();
        range.start();
        V3 aim = range.targets[2].norm();
        check("tiro no alvo", range.shoot(new V3(0, 0, 0), aim) >= 0 && range.score == 1);
        check("tiro para tras erra", range.shoot(new V3(0, 0, 0), new V3(0, 0, 1)) < 0);
        for (int i = 0; i < 3000; i++) range.step(1 / 60f);
        check("rodada termina e guarda recorde", range.left == 0 && range.best == 1);

        float[] xy = new float[44], scale = new float[22], mesh = new float[Silhouette.MAX_FLOATS * 2];
        java.util.Arrays.fill(scale, 2);
        int n = Silhouette.hand(xy, scale, .004f, 1, 0, mesh, 0);
        boolean finite = n > 0 && n < Silhouette.MAX_FLOATS;
        for (int i = 0; i < n; i++) finite &= Float.isFinite(mesh[i]);
        check("contorno valido e dentro do limite (" + n + ")", finite);
        FlowTracker flow = new FlowTracker(160, 120);
        float[][] found = new float[2][];
        found[0] = new float[42];
        for (int i = 0; i < 21; i++) { found[0][i*2] = (60 + (i % 5) * 9) / 160f; found[0][i*2+1] = (45 + (i / 5) * 8) / 120f; }
        for (int k = 0; k <= 4; k++) flow.add(textured(160, 120, k * 6, k * 3), k * 33);
        flow.result(found, 0); // a IA responde atrasada, sobre a primeira imagem
        float[] now = flow.current(0);
        check("fluxo alcanca a imagem atual (dx " + (now[0] - found[0][0]) * 160 + " px)",
            Math.abs((now[0] - found[0][0]) * 160 - 24) < 1.5f && Math.abs((now[1] - found[0][1]) * 120 - 12) < 1.5f);
        flow.add(textured(160, 120, 30, 15), 165);
        check("fluxo segue o proximo quadro", Math.abs((flow.current(0)[0] - found[0][0]) * 160 - 30) < 1.5f);
        flow.add(textured(160, 120, 30, 15), 900);
        check("resultado velho e descartado", flow.current(0) == null);

        System.out.println(passed + " aprovados, " + failed + " falhas");
        if (failed > 0) System.exit(1);
    }
}
