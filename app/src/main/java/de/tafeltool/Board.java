package de.tafeltool;

import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Die Tafel: Seiten, Geräte, Bedienung und Darstellung. Jeder Finger/Stift hat seine eigene Aktion. */
final class Board {
    interface Host {
        void redraw();

        void redrawLater(long ms);

        void changed();

        void menu();

        void image(Canvas c, String id, RectF r);

        long now();
    }

    static final int[] COLORS = {0xFF1B1F23, 0xFFC62F24, 0xFF1F5FBF, 0xFF1C8A4B, 0xFFE07A00};
    private static final float THIN = 0.055f;
    /** Strichstärken in Tafel-Zentimetern. */
    static final float[] SIZES = {0.03f, THIN, 0.11f, 0.2f, 0.35f};
    private static final String[] SIZE_NAMES = {"fein", "normal", "kräftig", "dick", "sehr dick"};

    static final class Page {
        final ArrayList<List<El>> hist = new ArrayList<>();
        int pos;
        boolean grid = true;
        /** 0 = keine Achsen, 1 = nur I. Quadrant, 2 = vier Quadranten; Ursprung bei (ax, ay), eine Einheit = 1 cm. */
        int axes;
        double ax, ay;
        /** Wert je Zentimeter (zwei Kästchen) auf x- und y-Achse. */
        double sx = 1, sy = 1;

        Page(List<El> first) {
            hist.add(first);
        }

        Page like(Page o) {
            grid = o.grid;
            axes = o.axes;
            ax = o.ax;
            ay = o.ay;
            sx = o.sx;
            sy = o.sy;
            return this;
        }

        List<El> cur() {
            return hist.get(pos);
        }

        void push(List<El> l) {
            while (hist.size() > pos + 1) hist.remove(hist.size() - 1);
            hist.add(l);
            if (hist.size() > 150) hist.remove(0);
            pos = hist.size() - 1;
        }
    }

    final Host host;
    final Ui ui = new Ui();
    final Inst geo = new Inst(true), ruler = new Inst(false);
    final Zirkel z = new Zirkel();
    final ArrayList<Page> pages = new ArrayList<>();
    int page;
    String tool = "pen";
    int color;
    boolean dash, measure, snap = true;
    /** Handballenschutz */
    boolean palm = true;
    String title = "";

    float w, h, d = 1, density = 1, u, base, ox, oy;
    /** Sichtbarer Bereich zwischen den Leisten; hair = kleinste Strichstärke. */
    private float vt, vb, hair = 1;
    private final Snap keys = new Snap();
    private final Map<Integer, Act> acts = new HashMap<>();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private String hint;
    private long hintEnd;
    private double[] mark;
    private Ui.Btn down;

    Board(Host host) {
        this.host = host;
        pages.add(new Page(new ArrayList<El>()));
        geo.on = true;
        z.on = true;
        geo.x = -5.5;
        geo.y = 5;
        z.x = 6;
        z.y = 3.4;
        z.r = 4;
    }

    void size(float nw, float nh, float dens) {
        if (nw <= 0 || nh <= 0) return;
        double cx = 0, cy = 0;
        float zoom = 1;
        if (u > 0) {
            cx = (w / 2 - ox) / u;
            cy = (ui.barTop / 2 - oy) / u;
            zoom = u / base;
        }
        w = nw;
        h = nh;
        density = dens;
        d = Math.max(Math.min(w / 1240, h / 700), dens * 0.9f);
        ui.layout(w, h, d, dens);
        vb = ui.barTop;
        vt = ui.pages[0].r.bottom;
        base = Math.min(w / 34, ui.barTop / 17.5f);
        u = base * zoom;
        ox = w / 2 - (float) cx * u;
        oy = ui.barTop / 2 - (float) cy * u;
        cancel();
    }

    List<El> cur() {
        return pages.get(page).cur();
    }

    private Page pg() {
        return pages.get(page);
    }

    private List<El> mixSource, mix;
    private String mixKey;

    /** Alles, woran Geräte einrasten: die Zeichnung und, falls vorhanden, die Achsen. */
    private List<El> targets() {
        Page g = pg();
        if (g.axes == 0) return cur();
        String key = g.axes + " " + g.ax + " " + g.ay;
        if (mixSource != cur() || !key.equals(mixKey)) {
            mixSource = cur();
            mixKey = key;
            mix = new ArrayList<>(cur());
            double back = g.axes == 1 ? 0 : 200;
            mix.add(new El.Seg(0, THIN, false, g.ax - back, g.ay, g.ax + 200, g.ay));
            mix.add(new El.Seg(0, THIN, false, g.ax, g.ay + back, g.ax, g.ay - 200));
        }
        return mix;
    }

    private void add(El e) {
        ArrayList<El> l = new ArrayList<>(cur());
        l.add(e);
        push(l);
    }

    private void push(List<El> l) {
        pages.get(page).push(l);
        host.changed();
    }

    private float width() {
        return SIZES[ui.size];
    }

    private double cm(double px) {
        return px / u;
    }

    private void hint(String s) {
        hint(s, 6000);
    }

    private void hint(String s, long ms) {
        hint = s;
        hintEnd = host.now() + ms;
        host.redrawLater(ms + 50);
    }

    /** Ohne Beschriftung in der Leiste nennt ein kurzer Hinweis den Namen der Taste. */
    private void name(String id, String state) {
        if (!ui.labels) hint(ui.get(id).label + state, 1600);
    }

    private double[] find(double x, double y, double tol, boolean curve) {
        if (!snap) return null;
        keys.update(targets());
        double[] k = keys.find(x, y, tol, false);
        Page g = pg();
        if (k == null && g.axes > 0) {
            // ganzzahlige Koordinaten
            double qx = cell(g.sx), qy = cell(g.sy);
            double gx = Math.rint((x - g.ax) / qx) * qx + g.ax, gy = Math.rint((y - g.ay) / qy) * qy + g.ay;
            boolean in = g.axes == 2 || (gx >= g.ax && gy <= g.ay);
            if (in && Math.hypot(gx - x, gy - y) < Math.min(tol, 0.22 * Math.min(1, qx + qy))) k = new double[]{gx, gy};
        }
        if (k == null && curve) k = keys.find(x, y, tol, true);
        if (k != null) mark = k;
        return k;
    }

    /**
     * Platz für einen gesetzten Punkt. Auf Karopapier immer ein Schnittpunkt der Kästchen, außer ein
     * markanter Punkt oder eine gezeichnete Linie liegt deutlich näher. Ohne Karos wie bei den Geräten.
     */
    private double[] spot(double x, double y) {
        if (!snap || !pg().grid) return find(x, y, 0.35, true);
        double q = grid() / u;
        double[] n = {Math.rint(x / q) * q, Math.rint(y / q) * q}, r = n;
        double dn = Math.hypot(n[0] - x, n[1] - y);
        keys.update(targets());
        double[] k = keys.find(x, y, 0.35, false);
        if (k != null && Math.hypot(k[0] - x, k[1] - y) <= dn + 0.05) r = k;
        else {
            k = keys.curve(x, y, 0.21);
            // Auf einer Linie, die selbst auf dem Raster liegt, zählen nur die Schnittpunkte
            boolean along = k != null && keys.curve(n[0], n[1], 0.02) != null
                    && (Math.abs(k[0] - n[0]) < 0.02 || Math.abs(k[1] - n[1]) < 0.02);
            if (k != null && !along && Math.hypot(k[0] - x, k[1] - y) + 0.1 < dn) r = k;
        }
        mark = r;
        return r;
    }

    /** Sichtbare Kästchenbreite in Bildschirmpunkten: 0,5 cm, stark verkleinert das Doppelte, Vierfache … */
    private float grid() {
        float s = u * 0.5f;
        while (s < 7 * d) s *= 2;
        return s;
    }

    /** Bei 1 Kästchen = 1 (oder 10 …) liegen die Rasterpunkte einen halben Zentimeter auseinander. */
    private static double cell(double s) {
        return twos(s) ? 0.5 : 1;
    }

    private static boolean twos(double s) {
        return s == 0.2 || s == 2 || s == 20;
    }

    static String num(double v, int dec) {
        return String.format(Locale.GERMANY, "%." + dec + "f", v);
    }

    // ================================================================ Berührung

    private abstract class Act {
        /** Für den Handballenschutz: Ort, Weg, Größe und Alter der Berührung. */
        float px, py, lx, ly, far, len, size;
        int kind;
        long t0;

        abstract void move(double x, double y);

        void up() {
        }

        /** Verwerfen, ohne etwas zu hinterlassen. */
        void kill() {
        }

        boolean draws() {
            return false;
        }

        /** Frei auf dem Blatt, also ein Kandidat für einen aufliegenden Handballen. */
        boolean free() {
            return false;
        }

        void track(float x, float y, float s) {
            len += Math.hypot(x - lx, y - ly);
            lx = x;
            ly = y;
            far = Math.max(far, (float) Math.hypot(x - px, y - py));
            size = Math.max(size, s);
        }

        /** Vorschau; Zeichenfläche ist auf den Weltursprung verschoben. */
        void draw(Canvas c) {
        }
    }

    private double wx(float x) {
        return (x - ox) / u;
    }

    private double wy(float y) {
        return (y - oy) / u;
    }

    static final int FINGER = 0, STYLUS = 1, PALM = 2;
    private boolean stylus;
    private float typical;

    private final class Dead extends Act {
        void move(double x, double y) {
        }
    }

    private Act drawing() {
        for (Act a : acts.values()) if (a.draws()) return a;
        return null;
    }

    /** Ist die neue Berührung eher der Stift als die bisher zeichnende? */
    private boolean better(Act a, float y, float size, int kind) {
        if (kind != a.kind) return kind == STYLUS;
        if (size > 0 && a.size > 0) {
            if (size < 0.55f * a.size) return true;
            if (size > 1.8f * a.size) return false;
        }
        // Der Ballen liegt unter der Stiftspitze und bewegt sich kaum
        long age = Math.max(1, host.now() - a.t0);
        boolean rests = a.far < 40 * d || (age > 1200 && a.len / age * 1000 < 60 * d);
        return rests && y < a.py - 10 * d;
    }

    /** Gehört die Berührung zum Handballen? */
    private boolean rejected(float y, float size, int kind) {
        if (kind == PALM) return true;
        if (!palm) return false;
        if (kind == STYLUS && !stylus) {
            stylus = true;
            hint("Stift erkannt: Finger zeichnen jetzt nicht mehr, sie bewegen nur noch Geräte und Tasten.");
        }
        if (kind == FINGER && typical > 0 && size > 2.6f * typical) return true;
        Act a = drawing();
        if (a == null) return false;
        if (!a.free() || !better(a, y, size, kind)) return true;
        for (Map.Entry<Integer, Act> e : acts.entrySet())
            if (e.getValue() == a) {
                a.kill();
                e.setValue(new Dead());
            }
        return false;
    }

    void down(int id, float px, float py, boolean eraser) {
        down(id, px, py, eraser, 0, FINGER);
    }

    void down(int id, float px, float py, boolean eraser, float size, int kind) {
        mark = null;
        if (rejected(py, size, kind)) {
            acts.put(id, new Dead());
            host.redraw();
            return;
        }
        begin(id, px, py, eraser, kind);
        Act a = acts.get(id);
        if (a == null) return;
        a.px = a.lx = px;
        a.py = a.ly = py;
        a.size = size;
        a.kind = kind;
        a.t0 = host.now();
        if (palm && a.draws())
            for (List<Hold> l : holds.values()) l.clear();
    }

    private void begin(int id, float px, float py, boolean eraser, int kind) {
        boolean panel = ui.onPanel(px, py);
        if ((ui.panel || ui.penPanel) && !panel) {
            String open = ui.panel ? "paper" : "size";
            // Tippen neben eine offene Auswahl schließt sie nur
            ui.panel = ui.penPanel = false;
            host.redraw();
            Ui.Btn o = ui.covers(px, py) ? ui.at(px, py) : null;
            if (o == null || o.id.equals(open)) return;
        }
        if (panel || ui.covers(px, py)) {
            final Ui.Btn b = panel ? ui.panelAt(px, py) : ui.at(px, py);
            if (b == null) return;
            down = b;
            acts.put(id, new Act() {
                void move(double x, double y) {
                    down = b.r.contains((float) x * u + ox, (float) y * u + oy) ? b : null;
                }

                void up() {
                    if (down == b) press(b.id);
                    down = null;
                }
            });
            host.redraw();
            return;
        }
        double x = wx(px), y = wy(py);
        if (adj != null && !cur().contains(adj)) adj = null;
        if (adj != null) {
            acts.put(id, adjust(px, py, x, y));
            host.redraw();
            return;
        }
        Act a = null;
        boolean handOnly = palm && stylus && kind == FINGER;
        // Mit „Blatt“ bewegt jeder Finger das Blatt, auch wenn er auf einem Gerät liegt
        if (!eraser && !tool.equals("hand")) a = grab(x, y, !handOnly);
        if (a == null && handOnly && !tool.equals("hand")) a = new Dead();
        if (a == null) a = draw(eraser ? "erase" : tool, x, y, px, py);
        acts.put(id, a);
        host.redraw();
    }

    void move(int id, float px, float py) {
        move(id, px, py, 0);
    }

    void move(int id, float px, float py, float size) {
        Act a = acts.get(id);
        if (a == null) return;
        a.track(px, py, size);
        if (palm && a.free() && a.kind == FINGER && typical > 0 && size > 2.6f * typical) {
            // Berührung ist zur Ballengröße angewachsen
            a.kill();
            acts.put(id, new Dead());
            host.redraw();
            return;
        }
        mark = null;
        a.move(wx(px), wy(py));
        host.redraw();
    }

    void up(int id) {
        Act a = acts.remove(id);
        if (a != null) {
            if (a.draws() && a.size > 0 && a.len > 40 * d)
                typical = typical == 0 ? a.size : typical + (a.size - typical) * (a.size < 0.6f * typical ? 0.5f : 0.2f);
            a.up();
        }
        mark = null;
        host.redraw();
    }

    /** Android hat die Berührung selbst als Handballen verworfen. */
    void drop(int id) {
        Act a = acts.remove(id);
        if (a != null) a.kill();
        mark = null;
        host.redraw();
    }

    void cancel() {
        acts.clear();
        pans.clear();
        holds.clear();
        turning.clear();
        zPart = 0;
        down = null;
        mark = null;
        host.redraw();
    }

    /** Geräte unter dem Finger: erst Zirkel, dann Drehgriffe, Zeichenkanten, Flächen. */
    private Act grab(double x, double y, boolean edges) {
        double finger = cm(24 * d);
        if (z.on) {
            int part = z.hit(x, y, finger);
            if (part != Zirkel.NONE) return compass(part, x, y);
        }
        Inst[] is = {geo, ruler};
        for (Inst i : is) if (i.on && i.onGrip(x, y, finger)) return new Turn(i, x, y);
        if (edges && (tool.equals("pen") || tool.equals("line")))
            for (Inst i : is) {
                if (!i.on) continue;
                int e = i.edgeAt(x, y, Math.max(0.45, cm(18 * d)), 0.2);
                if (e >= 0) return new Edge(i, i.edges[e], x, y);
            }
        for (Inst i : is) if (i.on && i.inside(x, y)) return new Hold(i, x, y);
        return null;
    }

    // ---------------------------------------------------------------- Zirkel

    private int zPart;

    private Act compass(final int part, final double sx, final double sy) {
        zPart = part;
        if (part == Zirkel.TIP) return new Swing(sx, sy);
        final double x0 = z.x, y0 = z.y, tx = z.tx(), ty = z.ty();
        return new Act() {
            void move(double x, double y) {
                if (part == Zirkel.LEGP) {
                    double px = tx + x - sx, py = ty + y - sy;
                    double[] k = find(px, py, 0.3, false);
                    if (k != null && Math.hypot(k[0] - z.x, k[1] - z.y) < Zirkel.MIN) {
                        k = null;
                        mark = null;
                    }
                    if (k != null) {
                        px = k[0];
                        py = k[1];
                    }
                    double r = Math.hypot(px - z.x, py - z.y);
                    if (k == null && snap) r = Math.round(r * 10) / 10.0;
                    z.r = Math.max(Zirkel.MIN, Math.min(Zirkel.MAX, r));
                    if (r > 0.05) z.t = Math.atan2(py - z.y, px - z.x);
                } else {
                    z.x = x0 + x - sx;
                    z.y = y0 + y - sy;
                    double[] k = find(z.x, z.y, 0.32, true);
                    if (k != null) {
                        z.x = k[0];
                        z.y = k[1];
                    }
                }
            }

            void up() {
                zPart = 0;
                host.changed();
            }

            void kill() {
                up();
            }
        };
    }

    /** Bogen schlagen: Die Mine folgt dem Finger, der Radius bleibt fest. */
    private final class Swing extends Act {
        final double cx = z.x, cy = z.y, r = z.r, t0 = z.t;
        double last, sum, min, max;

        Swing(double x, double y) {
            last = Math.atan2(y - cy, x - cx);
        }

        void move(double x, double y) {
            if (Math.hypot(x - cx, y - cy) < 0.12) return;
            double a = Math.atan2(y - cy, x - cx), dl = a - last;
            if (dl > Math.PI) dl -= El.TAU;
            if (dl < -Math.PI) dl += El.TAU;
            last = a;
            sum += dl;
            min = Math.min(min, sum);
            max = Math.max(max, sum);
            z.t = t0 + sum;
        }

        El.Arc arc() {
            double s = max - min;
            if (s > El.TAU - 0.03) s = El.TAU;
            return new El.Arc(color, width(), dash, cx, cy, r, t0 + min, s);
        }

        void draw(Canvas c) {
            if (max - min > 0.004) paint(c, arc());
        }

        boolean draws() {
            return true;
        }

        void kill() {
            zPart = 0;
            z.t = El.norm(z.t);
        }

        void up() {
            kill();
            if ((max - min) * r > 0.08) add(arc());
        }
    }

    // ---------------------------------------------------------------- Geodreieck und Lineal

    private final Set<Inst> turning = new HashSet<>();

    /** Drehen um den Nullpunkt. */
    private final class Turn extends Act {
        final Inst i;
        final double off;

        Turn(Inst i, double x, double y) {
            this.i = i;
            off = i.a - Math.atan2(y - i.y, x - i.x);
            turning.add(i);
        }

        void move(double x, double y) {
            i.a = settle(i, Math.atan2(y - i.y, x - i.x) + off);
        }

        void up() {
            turning.remove(i);
            host.changed();
        }

        void kill() {
            up();
        }
    }

    /** Richtung einer Strecke durch den Nullpunkt des Geräts, sonst NaN. */
    private double ref(Inst i) {
        double best = 0.12, a = Double.NaN;
        for (El e : targets()) {
            if (!(e instanceof El.Seg)) continue;
            El.Seg s = (El.Seg) e;
            double[] k = s.nearest(i.x, i.y);
            double q = Math.hypot(k[0] - i.x, k[1] - i.y);
            if (q < best && s.len() > 0.5) {
                best = q;
                a = Math.atan2(s.y2 - s.y1, s.x2 - s.x1);
            }
        }
        return a;
    }

    private static double diff(double a, double b, double mod) {
        double x = (a - b) % mod;
        if (x > mod / 2) x -= mod;
        if (x < -mod / 2) x += mod;
        return x;
    }

    /** Beim Drehen einrasten: an Punkten und Linien, sonst auf ganze Grad zur Bezugslinie. */
    private double settle(Inst i, double a) {
        if (!snap) return a;
        keys.update(targets());
        double best = Math.toRadians(1.4), r = Double.NaN;
        double[] m = null;
        for (double[] k : keys.keys) {
            if (Math.hypot(k[0] - i.x, k[1] - i.y) < 0.6) continue;
            double q = diff(Math.atan2(k[1] - i.y, k[0] - i.x), a, i.geo ? Math.PI / 2 : Math.PI);
            if (Math.abs(q) < best) {
                best = Math.abs(q);
                r = a + q;
                m = k;
            }
        }
        double b = ref(i);
        for (double g = 0; g < 2; g++) {
            double t = g == 0 ? b : 0;
            if (Double.isNaN(t)) continue;
            double q = diff(t, a, Math.PI / 2);
            if (Math.abs(q) < best) {
                best = Math.abs(q);
                r = a + q;
                m = null;
            }
        }
        if (m != null) mark = m;
        if (!Double.isNaN(r)) return r;
        if (Double.isNaN(b)) b = 0;
        return b + Math.toRadians(Math.round(Math.toDegrees(a - b)));
    }

    private final Map<Inst, List<Hold>> holds = new HashMap<>();

    /** Festhalten und Verschieben; mit zwei Fingern auch Drehen. */
    private final class Hold extends Act {
        final Inst i;
        double sx, sy, x, y, x0, y0, a0;
        boolean live;

        Hold(Inst i, double x, double y) {
            this.i = i;
            this.x = x;
            this.y = y;
            if (!holds.containsKey(i)) holds.put(i, new ArrayList<Hold>());
            holds.get(i).add(this);
            for (Hold o : holds.get(i)) o.rebase();
        }

        void rebase() {
            sx = x;
            sy = y;
            x0 = i.x;
            y0 = i.y;
            a0 = i.a;
            live = false;
        }

        void move(double nx, double ny) {
            x = nx;
            y = ny;
            List<Hold> l = holds.get(i);
            if (l == null || !l.contains(this)) return; // beim Zeichnen aufgestützt: Gerät bleibt liegen
            if (drawing() != null) {
                rebase();
                return;
            }
            // kleine Zitterbewegungen beim Festhalten ignorieren
            if (!live && Math.hypot(x - sx, y - sy) < cm(7 * d)) return;
            live = true;
            if (l.size() < 2) {
                i.x = x0 + x - sx;
                i.y = y0 + y - sy;
                double[] k = find(i.x, i.y, 0.3, false);
                if (k != null) {
                    i.x = k[0];
                    i.y = k[1];
                }
                return;
            }
            Hold a = l.get(0), b = l.get(1);
            double t = Math.atan2(b.y - a.y, b.x - a.x) - Math.atan2(b.sy - a.sy, b.sx - a.sx);
            double mx = (a.sx + b.sx) / 2, my = (a.sy + b.sy) / 2, c = Math.cos(t), s = Math.sin(t);
            i.a = a0 + t;
            i.x = (a.x + b.x) / 2 + (x0 - mx) * c - (y0 - my) * s;
            i.y = (a.y + b.y) / 2 + (x0 - mx) * s + (y0 - my) * c;
        }

        void up() {
            List<Hold> l = holds.get(i);
            if (l == null) return;
            l.remove(this);
            for (Hold o : l) o.rebase();
            host.changed();
        }

        void kill() {
            up();
        }
    }

    /** Linie an der Kante eines Geräts; die Kante bleibt für diesen Strich fest. */
    private final class Edge extends Act {
        final double ax, ay, dx, dy, len, zero;
        double min, max, now;

        Edge(Inst i, double[] e, double x, double y) {
            double[] a = i.world(e[0], e[1]), b = i.world(e[2], e[3]);
            len = Math.hypot(b[0] - a[0], b[1] - a[1]);
            ax = a[0];
            ay = a[1];
            dx = (b[0] - ax) / len;
            dy = (b[1] - ay) / len;
            zero = e[4];
            min = max = now = at(x, y);
        }

        double at(double x, double y) {
            double t = Math.max(0, Math.min(len, (x - ax) * dx + (y - ay) * dy));
            if (!snap) return t;
            keys.update(targets());
            double best = 0.22;
            double[] m = null;
            for (double[] k : keys.keys) {
                double s = (k[0] - ax) * dx + (k[1] - ay) * dy;
                if (Math.abs((k[0] - ax) * dy - (k[1] - ay) * dx) > 0.1 || s < 0 || s > len) continue;
                if (Math.abs(s - t) < best) {
                    best = Math.abs(s - t);
                    m = new double[]{k[0], k[1], s};
                }
            }
            if (m != null) {
                mark = m;
                return m[2];
            }
            return zero < 0 ? t : Math.max(0, Math.min(len, Math.round((t - zero) * 10) / 10.0 + zero));
        }

        void move(double x, double y) {
            now = at(x, y);
            min = Math.min(min, now);
            max = Math.max(max, now);
        }

        El.Seg seg() {
            return new El.Seg(color, width(), dash, ax + dx * min, ay + dy * min, ax + dx * max, ay + dy * max);
        }

        void draw(Canvas c) {
            if (max - min > 0.05) paint(c, seg());
        }

        boolean draws() {
            return true;
        }

        void up() {
            if (max - min > 0.08) add(seg());
        }
    }

    // ---------------------------------------------------------------- Stift, Linie, Punkt, Radierer, Blatt

    private final List<Pan> pans = new ArrayList<>();

    private Act draw(String t, double x, double y, float px, float py) {
        switch (t) {
            case "line":
                return new Line(x, y);
            case "dot":
                return new Point(x, y);
            case "angle":
                return new Mark(x, y);
            case "erase":
                return new Erase(x, y);
            case "hand":
                return new Pan(px, py);
            default:
                return new Pen(x, y);
        }
    }

    private abstract class Free extends Act {
        boolean draws() {
            return true;
        }

        boolean free() {
            return true;
        }
    }

    private final class Pen extends Free {
        float[] f = new float[128];
        int n;

        Pen(double x, double y) {
            put(x, y);
        }

        void put(double x, double y) {
            if (n + 2 > f.length) f = Arrays.copyOf(f, f.length * 2);
            f[n++] = (float) x;
            f[n++] = (float) y;
        }

        void move(double x, double y) {
            float lx = f[n - 2], ly = f[n - 1];
            double q = Math.hypot(x - lx, y - ly);
            if (q < 0.03) return;
            int k = (int) Math.ceil(q / 0.15);
            for (int i = 1; i <= k; i++) put(lx + (x - lx) * i / k, ly + (y - ly) * i / k);
        }

        El.Stroke stroke() {
            if (n == 2) put(f[0] + 0.01, f[1] + 0.01);
            return new El.Stroke(color, width(), dash, Arrays.copyOf(f, n));
        }

        void draw(Canvas c) {
            if (n > 2) paint(c, stroke());
        }

        void up() {
            add(stroke());
        }
    }

    private final class Line extends Free {
        double x1, y1, x2, y2;

        Line(double x, double y) {
            double[] k = find(x, y, 0.35, true);
            x1 = x2 = k == null ? x : k[0];
            y1 = y2 = k == null ? y : k[1];
        }

        void move(double x, double y) {
            double[] k = find(x, y, 0.35, true);
            if (k == null && snap) {
                double l = Math.round(Math.hypot(x - x1, y - y1) * 10) / 10.0, a = Math.atan2(y - y1, x - x1);
                double q = diff(0, a, Math.PI / 2);
                if (Math.abs(q) < Math.toRadians(2)) a += q;
                k = new double[]{x1 + l * Math.cos(a), y1 + l * Math.sin(a)};
            }
            x2 = k == null ? x : k[0];
            y2 = k == null ? y : k[1];
        }

        El.Seg seg() {
            return new El.Seg(color, width(), dash, x1, y1, x2, y2);
        }

        void draw(Canvas c) {
            if (seg().len() > 0.08) paint(c, seg());
        }

        void up() {
            if (seg().len() > 0.08) add(seg());
        }
    }

    private final class Point extends Free {
        double x, y;
        final String name = nextName();

        Point(double x, double y) {
            move(x, y);
        }

        void move(double nx, double ny) {
            double[] k = spot(nx, ny);
            x = k == null ? nx : k[0];
            y = k == null ? ny : k[1];
        }

        void draw(Canvas c) {
            paint(c, new El.Dot(color, x, y, name));
        }

        void up() {
            add(new El.Dot(color, x, y, name));
        }
    }

    private String nextName() {
        Set<String> used = new HashSet<>();
        for (El e : cur()) if (e instanceof El.Dot) used.add(((El.Dot) e).name);
        for (int k = 0; ; k++)
            for (char c = 'A'; c <= 'Z'; c++) {
                String s = k == 0 ? "" + c : "" + c + k;
                if (!used.contains(s)) return s;
            }
    }

    /** Wischen radiert Teile, Antippen löscht das ganze Element. */
    private final class Erase extends Free {
        double x, y;
        final double sx, sy, r = Math.max(0.35, cm(14 * d));
        boolean moved;
        List<El> mine;

        Erase(double x, double y) {
            this.x = sx = x;
            this.y = sy = y;
        }

        void wipe(double ex, double ey) {
            List<El> l = cur(), out = new ArrayList<>();
            boolean hit = false;
            for (El e : l) {
                List<El> rest = e.erase(ex, ey, r);
                if (rest == null) out.add(e);
                else {
                    hit = true;
                    out.addAll(rest);
                }
            }
            if (!hit) return;
            set(out);
        }

        void set(List<El> out) {
            Page g = pages.get(page);
            if (mine != null && g.cur() == mine) g.hist.set(g.pos, out);
            else push(out);
            mine = out;
        }

        void kill() {
            Page g = pg();
            if (mine == null || g.cur() != mine || g.pos == 0) return;
            g.hist.remove(g.pos);
            g.pos--;
        }

        void move(double nx, double ny) {
            if (!moved) {
                if (Math.hypot(nx - sx, ny - sy) < cm(8 * d)) return;
                moved = true;
                wipe(sx, sy);
            }
            int k = Math.max(1, (int) Math.ceil(Math.hypot(nx - x, ny - y) / (r * 0.5)));
            double x0 = x, y0 = y;
            for (int i = 1; i <= k; i++) wipe(x0 + (nx - x0) * i / k, y0 + (ny - y0) * i / k);
            x = nx;
            y = ny;
        }

        void draw(Canvas c) {
            p.setPathEffect(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.5f * d);
            p.setColor(0xFF6B757B);
            c.drawCircle((float) x * u, (float) y * u, (float) r * u, p);
        }

        void up() {
            if (moved) {
                host.changed();
                return;
            }
            El best = null;
            double bd = r;
            for (El e : cur()) {
                double[] k = e.nearest(sx, sy);
                double q = Math.hypot(k[0] - sx, k[1] - sy);
                if (q <= bd) {
                    bd = q;
                    best = e;
                }
            }
            if (best == null) return;
            List<El> l = new ArrayList<>(cur());
            l.remove(best);
            push(l);
        }
    }

    /** Blatt verschieben, mit zwei Fingern zoomen. Rechnet in Bildschirmpunkten. */
    private final class Pan extends Act {
        float x, y;

        Pan(float x, float y) {
            this.x = x;
            this.y = y;
            pans.add(this);
        }

        void move(double wx, double wy) {
            float nx = (float) wx * u + ox, ny = (float) wy * u + oy;
            if (pans.size() >= 2) {
                Pan o = pans.get(0) == this ? pans.get(1) : pans.get(0);
                float a = (float) Math.hypot(x - o.x, y - o.y), b = (float) Math.hypot(nx - o.x, ny - o.y);
                if (a > 10 && b > 10) zoom(b / a, (x + o.x) / 2, (y + o.y) / 2);
                // die Mitte zwischen den Fingern nimmt das Blatt mit
                ox += (nx - x) / 2;
                oy += (ny - y) / 2;
            } else {
                ox += nx - x;
                oy += ny - y;
            }
            x = nx;
            y = ny;
        }

        void up() {
            pans.remove(this);
            if (far > 8 * d || !pans.isEmpty()) return;
            // Antippen wählt ein eingefügtes Bild zum Anpassen
            List<El> l = cur();
            for (int i = l.size() - 1; i >= 0; i--)
                if (l.get(i) instanceof El.Img && ((El.Img) l.get(i)).has(wx(x), wy(y))) {
                    choose((El.Img) l.get(i));
                    return;
                }
        }

        void kill() {
            pans.remove(this);
        }
    }

    private void zoom(float f, float x, float y) {
        float n = Math.max(base * 0.4f, Math.min(base * 3f, u * f));
        ox = x - (x - ox) * n / u;
        oy = y - (y - oy) * n / u;
        u = n;
    }

    // ================================================================ Tasten

    private void place(Inst i) {
        i.a = 0;
        i.x = wx(w / 2) - (i.geo ? 3 : 10);
        i.y = wy(ui.barTop / 2) + (i.geo ? 3 : 2);
    }

    void press(String id) {
        Page g = pages.get(page);
        switch (id) {
            case "pen": case "line": case "dot": case "angle": case "erase": case "hand":
                tool = id;
                name(id, "");
                if (id.equals("erase")) hint("Wischen radiert ein Stück, Antippen löscht die ganze Linie.");
                if (id.equals("hand")) hint("Ein Finger verschiebt das Blatt, zwei Finger zoomen. Ein Bild antippen, um es anzupassen.");
                if (id.equals("angle")) hint("In den Winkel tippen. Für zusammengesetzte Winkel von Schenkel zu Schenkel ziehen.");
                if (id.equals("dot")) hint(!snap ? "Antippen setzt einen Punkt. Einrasten ist aus." : g.grid ? "Antippen setzt einen Punkt. Er rastet auf den Schnittpunkten der Kästchen und der Zeichnung ein." : "Antippen setzt einen Punkt. Er rastet auf Schnittpunkten ein.");
                break;
            case "size":
                ui.penPanel = true;
                break;
            case "dash":
                dash = !dash;
                name(id, dash ? " an" : " aus");
                break;
            case "geo": case "ruler": {
                Inst i = id.equals("geo") ? geo : ruler;
                i.on = !i.on;
                if (i.on) {
                    place(i);
                    hint("Fläche: verschieben · runder Griff: um die Null drehen · mit dem Stift an der Kante entlang: Linie");
                }
                break;
            }
            case "zirkel":
                z.on = !z.on;
                if (z.on) {
                    z.x = wx(w / 2);
                    z.y = wy(ui.barTop / 2) + 3;
                    z.t = 0;
                    hint("Minenspitze: zeichnen · Minenschenkel: öffnen · Nadel oder Griff: einstechen und versetzen");
                }
                break;
            case "measure":
                measure = !measure;
                hint(measure ? "Längen, Radius und Winkel werden angezeigt." : "Keine Maße. Die Klasse liest selbst an der Skala ab.");
                break;
            case "snap":
                snap = !snap;
                hint(snap ? "Geräte rasten an Punkten, Linien und Millimetern ein." : "Freies Anlegen ohne Hilfe, wie auf Papier.");
                break;
            case "paper":
                ui.panel = true;
                break;
            case "undo":
                if (g.pos > 0) g.pos--;
                break;
            case "redo":
                if (g.pos < g.hist.size() - 1) g.pos++;
                break;
            case "clear":
                if (!cur().isEmpty()) {
                    push(new ArrayList<El>());
                    hint("Seite geleert. „Zurück“ holt alles wieder.");
                }
                break;
            case "prev":
                go(page - 1);
                break;
            case "next":
                go(page + 1);
                break;
            case "new":
                if (cur().isEmpty()) hint("Diese Seite ist noch leer.");
                else {
                    pages.add(page + 1, new Page(new ArrayList<El>()).like(g));
                    page++;
                }
                break;
            case "in":
                zoom(1.25f, w / 2, ui.barTop / 2);
                break;
            case "out":
                zoom(0.8f, w / 2, ui.barTop / 2);
                break;
            case "zoom":
                u = base;
                ox = w / 2;
                oy = ui.barTop / 2;
                break;
            case "menu":
                host.menu();
                break;
            case "xm": case "xp": case "ym": case "yp":
                if (g.axes == 0) {
                    hint("Bitte zuerst ein Koordinatensystem wählen.");
                    break;
                }
                if (id.charAt(0) == 'x') g.sx = scale(g.sx, id.charAt(1) == 'p' ? 1 : -1);
                else g.sy = scale(g.sy, id.charAt(1) == 'p' ? 1 : -1);
                break;
            default:
                if (id.length() == 3 && id.charAt(0) == 'p') {
                    g.grid = id.charAt(1) == '1';
                    int a = id.charAt(2) - '0';
                    if (a != g.axes) {
                        g.axes = a;
                        // Ursprung auf ganze Zentimeter, passend zum sichtbaren Ausschnitt
                        g.ax = a == 1 ? Math.ceil(wx(0) + 1.2) : Math.rint(wx(w / 2));
                        g.ay = a == 1 ? Math.floor(wy(ui.barTop) - 1.2) : Math.rint(wy(ui.barTop / 2));
                    }
                    ui.panel = false;
                    if (a > 0) hint("Das Papier gilt für diese Seite. Die Einteilung der Achsen ändern Sie ebenfalls unter „Papier“.");
                }
                if (id.length() == 2 && id.charAt(0) == 's') {
                    ui.size = id.charAt(1) - '0';
                    ui.penPanel = false;
                    if (tool.equals("erase") || tool.equals("hand")) tool = "pen";
                    hint("Strichstärke: " + SIZE_NAMES[ui.size] + " – gilt für Stift, Linien und Zirkel.", 2500);
                }
                if (id.length() == 2 && id.charAt(0) == 'c') {
                    color = id.charAt(1) - '0';
                    if (tool.equals("erase") || tool.equals("hand")) tool = "pen";
                }
        }
        host.changed();
        host.redraw();
    }

    private static final double[] SCALES = {0.1, 0.2, 0.5, 1, 2, 5, 10, 20, 50, 100};

    private static double scale(double s, int by) {
        int i = 0;
        while (i < SCALES.length - 1 && SCALES[i] < s) i++;
        return SCALES[Math.max(0, Math.min(SCALES.length - 1, i + by))];
    }

    static String scaleText(char axis, double s) {
        return axis + ": " + (twos(s) ? "1 Kästchen = " + value(s / 2) : "2 Kästchen = " + value(s));
    }

    private void go(int n) {
        if (n < 0 || n >= pages.size()) return;
        adj = null;
        Page old = pages.get(page);
        // unbenutzte leere Seiten beim Verlassen wegräumen
        if (old.cur().isEmpty() && old.hist.size() == 1) {
            pages.remove(page);
            if (n > page) n--;
        }
        page = n;
    }

    // ================================================================ Winkel markieren

    /** Winkel am nächsten Scheitel: {x, y, Startwinkel, Weite, Bogenradius} oder null. */
    private double[] angle(double sx, double sy, double ex, double ey, boolean drag) {
        List<El.Seg> segs = new ArrayList<>();
        List<El> all = targets();
        for (int i = all.size() - 1; i >= 0 && segs.size() < 150; i--) if (all.get(i) instanceof El.Seg) segs.add((El.Seg) all.get(i));
        double best = 5;
        double[] v = null;
        for (int i = 0; i < segs.size(); i++)
            for (int j = i + 1; j < segs.size(); j++) {
                double[] q = meet(segs.get(i), segs.get(j));
                if (q == null) continue;
                double e = Math.hypot(q[0] - sx, q[1] - sy);
                if (e < best) {
                    best = e;
                    v = q;
                }
            }
        if (v == null || best < 0.1) return null;
        List<double[]> rays = new ArrayList<>();
        for (El.Seg s : segs) {
            double[] k = s.nearest(v[0], v[1]);
            if (Math.hypot(k[0] - v[0], k[1] - v[1]) > 0.15) continue;
            for (int i = 0; i < 2; i++) {
                double x = (i == 0 ? s.x1 : s.x2) - v[0], y = (i == 0 ? s.y1 : s.y2) - v[1], l = Math.hypot(x, y);
                if (l < 0.4) continue;
                // Richtung der Strecke, nicht des ungenauen Scheitels
                double t = Math.atan2(s.y2 - s.y1, s.x2 - s.x1);
                if (i == 0) t += Math.PI;
                boolean twin = false;
                for (double[] r : rays) twin |= Math.abs(diff(r[0], t, El.TAU)) < Math.toRadians(0.4);
                if (!twin) rays.add(new double[]{El.norm(t), l});
            }
        }
        if (rays.size() < 2) return null;
        double a = Math.atan2(sy - v[1], sx - v[0]), b = Math.atan2(ey - v[1], ex - v[0]);
        double[] from = null, to = null;
        if (drag) {
            double qa = 9, qb = 9;
            for (double[] r : rays) {
                double e = Math.abs(diff(r[0], a, El.TAU)), f = Math.abs(diff(r[0], b, El.TAU));
                if (e < qa) {
                    qa = e;
                    from = r;
                }
                if (f < qb) {
                    qb = f;
                    to = r;
                }
            }
            if (from == to) return null;
            if (diff(b, a, El.TAU) < 0) {
                double[] h = from;
                from = to;
                to = h;
            }
        } else {
            double qa = 9, qb = 9;
            for (double[] r : rays) {
                double e = El.norm(a - r[0]), f = El.norm(r[0] - a);
                if (e < qa) {
                    qa = e;
                    from = r;
                }
                if (f < qb) {
                    qb = f;
                    to = r;
                }
            }
        }
        double sweep = El.norm(to[0] - from[0]);
        double r = Math.min(sweep < Math.toRadians(32) ? 1.7 : 1.15, 0.85 * Math.min(from[1], to[1]));
        return new double[]{v[0], v[1], from[0], sweep, r};
    }

    /** Schnittpunkt zweier Strecken; kleine Lücken an den Enden sind erlaubt. */
    private static double[] meet(El.Seg a, El.Seg b) {
        double ax = a.x2 - a.x1, ay = a.y2 - a.y1, bx = b.x2 - b.x1, by = b.y2 - b.y1, det = ax * by - ay * bx;
        if (Math.abs(det) < 0.008 * a.len() * b.len()) return null;
        double t = ((b.x1 - a.x1) * by - (b.y1 - a.y1) * bx) / det, s = ((b.x1 - a.x1) * ay - (b.y1 - a.y1) * ax) / det;
        double ea = 0.12 / a.len(), eb = 0.12 / b.len();
        return t < -ea || t > 1 + ea || s < -eb || s > 1 + eb ? null : new double[]{a.x1 + t * ax, a.y1 + t * ay};
    }

    private static final String GREEK = "αβγδεζηθκλμνξρστφχψω";

    private String nextGreek() {
        Set<String> used = new HashSet<>();
        for (El e : cur()) if (e instanceof El.Ang) used.add(((El.Ang) e).name);
        for (int k = 0; ; k++)
            for (int i = 0; i < GREEK.length(); i++) {
                String s = GREEK.charAt(i) + (k == 0 ? "" : "" + k);
                if (!used.contains(s)) return s;
            }
    }

    /** Bogenradius, der sich nicht mit anderen Winkeln am selben Scheitel überschneidet. */
    private double clear(double[] q) {
        double r = q[4];
        for (int again = 0; again < 6; again++)
            for (El e : cur()) {
                if (!(e instanceof El.Ang)) continue;
                El.Ang o = (El.Ang) e;
                if (Math.hypot(o.cx - q[0], o.cy - q[1]) > 0.05 || Math.abs(o.r - r) > 0.5) continue;
                boolean apart = El.norm(o.a0 - q[2]) >= q[3] - 0.01 && El.norm(q[2] - o.a0) >= o.sweep - 0.01;
                if (!apart) r = o.r + 0.6;
            }
        return r;
    }

    private final class Mark extends Free {
        final double sx, sy;
        double x, y;
        El.Ang found;

        Mark(double x, double y) {
            sx = x;
            sy = y;
            move(x, y);
        }

        void move(double nx, double ny) {
            x = nx;
            y = ny;
            double[] q = angle(sx, sy, x, y, Math.hypot(x - sx, y - sy) > 0.5);
            found = q == null ? null : new El.Ang(color, q[0], q[1], clear(q), q[2], q[3], nextGreek());
        }

        void draw(Canvas c) {
            if (found != null) paint(c, found);
        }

        void up() {
            if (found == null) {
                hint("Hier ist kein Winkel. Bitte nahe am Scheitel zwischen zwei geraden Linien tippen.");
                return;
            }
            for (El e : cur())
                if (e instanceof El.Ang) {
                    El.Ang o = (El.Ang) e;
                    if (Math.hypot(o.cx - found.cx, o.cy - found.cy) < 0.05 && Math.abs(diff(o.a0, found.a0, El.TAU)) < 0.01 && Math.abs(o.sweep - found.sweep) < 0.01) {
                        hint("Dieser Winkel ist schon markiert (" + o.name + ").");
                        return;
                    }
                }
            add(found);
        }
    }

    // ================================================================ Eingefügte Bilder

    private El.Img adj, live;

    private void choose(El.Img m) {
        adj = m;
        live = null;
        hint("Bild verschieben oder an den Ecken ziehen. Der Haken legt es fest, der Papierkorb entfernt es.");
    }

    /** Neues Bild einpassen und zum Anpassen auswählen. */
    void addImage(String id, int pw, int ph) {
        cancel();
        double fw = w / u * 0.8, fh = (vb - vt) / u * 0.88, k = Math.min(fw / pw, fh / ph);
        double cx = wx(w / 2), cy = wy((vt + vb) / 2);
        El.Img m = new El.Img(id, cx - pw * k / 2, cy - ph * k / 2, pw * k, ph * k);
        List<El> l = new ArrayList<>();
        for (El e : cur()) if (e instanceof El.Img) l.add(e);
        l.add(m);
        for (El e : cur()) if (!(e instanceof El.Img)) l.add(e);
        push(l);
        choose(m);
        host.redraw();
    }

    /** Knöpfe am ausgewählten Bild: 0 = fertig, 1 = entfernen. */
    private float[] knob(int i) {
        RectF r = frame(live != null ? live : adj);
        float s = 24 * d, x = ox + r.centerX() + (i == 0 ? -1.25f : 1.25f) * s, y = oy + r.top;
        return new float[]{Math.max(3 * s, Math.min(w - 3 * s, x)), Math.max(vt + 1.3f * s, Math.min(vb - 1.3f * s, y)), s};
    }

    private Act adjust(float px, float py, final double sx, final double sy) {
        for (Act a : acts.values()) if (a instanceof Fit) return new Dead();
        for (int i = 0; i < 2; i++) {
            float[] k = knob(i);
            if (Math.hypot(px - k[0], py - k[1]) > k[2] * 1.15f) continue;
            if (i == 1) {
                List<El> l = new ArrayList<>(cur());
                l.remove(adj);
                push(l);
                hint("Bild entfernt. „Zurück“ holt es wieder.");
            }
            adj = null;
            return new Dead();
        }
        double tol = Math.max(0.5, cm(26 * d));
        for (int i = 0; i < 4; i++) {
            double x = adj.x + (i % 2) * adj.w, y = adj.y + (i / 2) * adj.h;
            if (Math.hypot(sx - x, sy - y) < tol) return new Fit(i, sx, sy);
        }
        if (adj.has(sx, sy)) return new Fit(4, sx, sy);
        adj = null;
        return new Dead();
    }

    private final class Fit extends Act {
        final int part;
        final double sx, sy;
        final El.Img o = adj;

        Fit(int part, double sx, double sy) {
            this.part = part;
            this.sx = sx;
            this.sy = sy;
        }

        void move(double x, double y) {
            if (part == 4) {
                live = new El.Img(o.id, o.x + x - sx, o.y + y - sy, o.w, o.h);
                return;
            }
            // gegenüberliegende Ecke bleibt fest, Seitenverhältnis auch
            int gx = part % 2, gy = part / 2;
            double fx = o.x + (1 - gx) * o.w, fy = o.y + (1 - gy) * o.h, dx = (gx * 2 - 1) * o.w, dy = (gy * 2 - 1) * o.h;
            double k = ((x - fx) * dx + (y - fy) * dy) / (dx * dx + dy * dy);
            k = Math.max(1.5 / Math.max(o.w, o.h), Math.min(150 / Math.max(o.w, o.h), k));
            double nw = o.w * k, nh = o.h * k;
            live = new El.Img(o.id, gx == 1 ? fx : fx - nw, gy == 1 ? fy : fy - nh, nw, nh);
        }

        void up() {
            if (live == null || !cur().contains(o)) {
                live = null;
                return;
            }
            List<El> l = new ArrayList<>(cur());
            l.set(l.indexOf(o), live);
            adj = live;
            live = null;
            push(l);
        }

        void kill() {
            live = null;
        }
    }

    private void handles(Canvas c) {
        RectF r = frame(live != null ? live : adj);
        r = new RectF(r.left + ox, r.top + oy, r.right + ox, r.bottom + oy);
        p.setPathEffect(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3 * d);
        p.setColor(0xFFE0A800);
        c.drawRect(r.left, r.top, r.right, r.bottom, p);
        for (int i = 0; i < 4; i++) {
            float x = i % 2 == 0 ? r.left : r.right, y = i / 2 == 0 ? r.top : r.bottom;
            p.setStyle(Paint.Style.FILL);
            p.setColor(Ui.ON);
            c.drawCircle(x, y, 13 * d, p);
            p.setStyle(Paint.Style.STROKE);
            p.setColor(Ui.DARK);
            c.drawCircle(x, y, 13 * d, p);
        }
        for (int i = 0; i < 2; i++) {
            float[] k = knob(i);
            p.setStyle(Paint.Style.FILL);
            p.setColor(i == 0 ? Ui.ON : Ui.BAR);
            c.drawCircle(k[0], k[1], k[2], p);
            Ui.icon(c, p, i == 0 ? "ok" : "clear", k[0] - k[2] * 0.6f, k[1] - k[2] * 0.6f, k[2] * 1.2f / 24, i == 0 ? Ui.DARK : Ui.INK);
        }
    }

    // ================================================================ Tafelbilder

    boolean blank() {
        for (Page g : pages) if (!g.cur().isEmpty()) return false;
        return true;
    }

    /** Neues, leeres Tafelbild; das Papier bleibt. */
    void fresh() {
        cancel();
        adj = null;
        Page n = new Page(new ArrayList<El>()).like(pg());
        pages.clear();
        pages.add(n);
        page = 0;
        title = "";
        host.changed();
        host.redraw();
    }

    void message(String s) {
        hint(s);
        host.redraw();
    }

    // ================================================================ Darstellung

    private RectF frame(El.Img m) {
        return new RectF((float) m.x * u, (float) m.y * u, (float) (m.x + m.w) * u, (float) (m.y + m.h) * u);
    }

    private void paint(Canvas c, El e) {
        if (e instanceof El.Img) {
            host.image(c, ((El.Img) e).id, frame(e == adj && live != null ? live : (El.Img) e));
            return;
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(e.dash ? Paint.Cap.BUTT : Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(Math.max(1.2f * hair, e.width * u));
        p.setPathEffect(e.dash ? new DashPathEffect(new float[]{Math.max(0.34f, e.width * 2.6f) * u, Math.max(0.22f, e.width * 1.5f) * u}, 0) : null);
        p.setColor(COLORS[e.color]);
        e.draw(c, p, u);
        p.setPathEffect(null);
    }

    void draw(Canvas c, boolean controls) {
        content(c);
        if (ruler.on) ruler.draw(c, p, u, ox, oy, turning.contains(ruler));
        if (geo.on) geo.draw(c, p, u, ox, oy, turning.contains(geo));
        if (z.on) z.draw(c, p, u, ox, oy, COLORS[color], controls ? zPart : 0);
        if (measure) live(c);
        if (mark != null) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3 * d);
            p.setColor(0xFFE0218A);
            c.drawCircle(ox + (float) mark[0] * u, oy + (float) mark[1] * u, 0.26f * u, p);
        }
        if (!controls) return;
        if (adj != null && cur().contains(adj)) handles(c);
        state();
        ui.draw(c, p, COLORS, (page + 1) + " / " + pages.size(), Math.round(u / base * 100) + " %", down);
        if (hint != null && host.now() < hintEnd && !ui.panel && !ui.penPanel) hints(c);
        if (ui.penPanel) {
            float[] px = new float[SIZES.length];
            for (int i = 0; i < px.length; i++) px[i] = Math.max(1.2f, SIZES[i] * u);
            ui.drawPens(c, p, down, COLORS[color], px);
        }
        if (ui.panel) ui.drawPanel(c, p, down, pg().axes > 0, scaleText('x', pg().sx), scaleText('y', pg().sy));
    }

    /** Eine Seite ohne Geräte und Leisten auf ein Blatt der Größe pw x ph bringen (für die PDF-Datei). */
    void render(Canvas c, int number, float pw, float ph) {
        cancel();
        double hw = w / base / 2, hh = ui.barTop / base / 2;
        double[] b = {-hw, -hh, hw, hh};
        for (El e : pages.get(number).cur()) {
            double[] q = e.bounds();
            b[0] = Math.min(b[0], q[0] - 0.5);
            b[1] = Math.min(b[1], q[1] - 0.5);
            b[2] = Math.max(b[2], q[2] + 0.5);
            b[3] = Math.max(b[3], q[3] + 0.5);
        }
        float w0 = w, h0 = h, u0 = u, x0 = ox, y0 = oy, d0 = d, vt0 = vt, vb0 = vb;
        int p0 = page;
        try {
            page = number;
            w = pw;
            h = vb = ph;
            vt = 0;
            d = ph / 1100;
            hair = 0.35f;
            u = (float) Math.min(pw / (b[2] - b[0]), ph / (b[3] - b[1]));
            ox = pw / 2 - (float) (b[0] + b[2]) / 2 * u;
            oy = ph / 2 - (float) (b[1] + b[3]) / 2 * u;
            content(c);
        } finally {
            page = p0;
            w = w0;
            h = h0;
            u = u0;
            ox = x0;
            oy = y0;
            d = d0;
            vt = vt0;
            vb = vb0;
            hair = 1;
        }
    }

    /** Papier, Achsen, Zeichnung und Maße. */
    private void content(Canvas c) {
        c.drawColor(0xFFFFFFFF);
        p.setPathEffect(null);
        p.setStyle(Paint.Style.STROKE);
        if (pg().grid) {
            float s = grid();
            p.setStrokeWidth(Math.max(hair, d * 0.8f));
            p.setColor(0xFFCBDCE8);
            float x0 = ox % s, y0 = oy % s;
            int nx = (int) (w / s) + 2, ny = (int) (h / s) + 2, k = 0;
            float[] l = new float[(nx + ny) * 4];
            for (int i = 0; i < nx; i++, k += 4) {
                l[k] = l[k + 2] = x0 + i * s;
                l[k + 3] = h;
            }
            for (int i = 0; i < ny; i++, k += 4) {
                l[k + 1] = l[k + 3] = y0 + i * s;
                l[k + 2] = w;
            }
            c.drawLines(l, p);
        }
        if (pg().axes > 0) axes(c);
        c.save();
        c.translate(ox, oy);
        for (El e : cur()) paint(c, e);
        for (Act a : acts.values()) a.draw(c);
        c.restore();
        if (measure)
            for (El e : cur()) {
                if (e instanceof El.Seg) lengths(c, (El.Seg) e);
                if (e instanceof El.Dot && pg().axes > 0) coordinates(c, (El.Dot) e);
                if (e instanceof El.Ang) degrees(c, (El.Ang) e);
            }
    }

    private void degrees(Canvas c, El.Ang a) {
        double m = a.mid(), q = a.r + (a.roomy() ? 0.55 : 1.15) + 0.35 * Math.abs(Math.cos(m));
        tag(c, value(Math.round(a.degrees() * 10) / 10.0) + "°", ox + (float) (a.cx + q * Math.cos(m)) * u, oy + (float) (a.cy + q * Math.sin(m)) * u, COLORS[a.color]);
    }

    /** Zahl mit höchstens zwei Nachkommastellen, Dezimalkomma und echtem Minuszeichen. */
    static String value(double v) {
        long n = Math.round(Math.abs(v) * 100);
        String s = "" + n / 100;
        if (n % 100 != 0) s += "," + (n % 10 == 0 ? "" + n % 100 / 10 : (n % 100 < 10 ? "0" : "") + n % 100);
        return v < 0 && n > 0 ? "\u2212" + s : s;
    }

    /** Achsen reichen immer bis zum Rand des sichtbaren Ausschnitts. */
    private void axes(Canvas c) {
        Page g = pg();
        boolean one = g.axes == 1;
        float x0 = ox + (float) g.ax * u, y0 = oy + (float) g.ay * u, m = 10 * d, a = 0.2f * u;
        float top = vt + m, right = w - m, left = one ? Math.max(0, x0) : 0, low = one ? Math.min(vb, y0) : vb;
        float t = Math.max(0.42f * u, 11 * d);
        // längste vorkommende Beschriftung bestimmt den Abstand auf der x-Achse
        double wide = Math.max(Math.abs(left - x0), Math.abs(right - x0)) / u;
        float chars = Math.max(value(Math.floor(wide) * g.sx).length(), g.sx < 1 ? value(g.sx * 11).length() : 0) + (one ? 0 : 1);
        int stepX = 1, stepY = 1;
        for (int s : new int[]{2, 5, 10, 20}) {
            if (stepX * u < (0.56f * chars + 0.35f) * t) stepX = s;
            if (stepY * u < 1.5f * t) stepY = s;
        }
        boolean showX = y0 > top && y0 < vb && right > left, showY = x0 > 0 && x0 < right && low > top;
        Path q = new Path(), k = new Path();
        List<String> txt = new ArrayList<>();
        List<float[]> at = new ArrayList<>();
        if (showX) {
            q.moveTo(left, y0);
            q.lineTo(right - a, y0);
            head(k, right, y0, 1, 0, a);
            txt.add("x");
            at.add(new float[]{right - 0.35f * u, y0 - 0.55f * u});
            for (long n = (long) Math.ceil((left - x0) / u / stepX) * stepX; x0 + n * u < right - 0.9f * u; n += stepX) {
                if (n == 0) continue;
                q.moveTo(x0 + n * u, y0 - 0.12f * u);
                q.lineTo(x0 + n * u, y0 + 0.12f * u);
                txt.add(value(n * g.sx));
                at.add(new float[]{x0 + n * u - (n < 0 ? t * 0.15f : 0), y0 + 0.2f * u + t * 0.6f});
            }
        }
        if (showY) {
            q.moveTo(x0, low);
            q.lineTo(x0, top + a);
            head(k, x0, top, 0, -1, a);
            txt.add("y");
            at.add(new float[]{x0 + 0.5f * u, top + 0.3f * u});
            for (long n = (long) Math.ceil((y0 - low) / u / stepY) * stepY; y0 - n * u > top + 0.9f * u; n += stepY) {
                if (n == 0) continue;
                q.moveTo(x0 - 0.12f * u, y0 - n * u);
                q.lineTo(x0 + 0.12f * u, y0 - n * u);
                String v = value(n * g.sy);
                txt.add(v);
                at.add(new float[]{x0 - 0.22f * u - t * 0.28f * v.length(), y0 - n * u});
            }
        }
        if (showX && showY) {
            txt.add("0");
            at.add(new float[]{x0 - 0.2f * u - t * 0.3f, y0 + 0.2f * u + t * 0.6f});
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setStrokeWidth(Math.max(1.5f, 0.045f * u));
        p.setColor(0xFF39444B);
        c.drawPath(q, p);
        p.setStyle(Paint.Style.FILL);
        c.drawPath(k, p);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(t);
        for (int i = 0; i < at.size(); i++) {
            float[] o = at.get(i);
            float b = p.measureText(txt.get(i)) / 2 + t * 0.06f;
            p.setColor(0xD9FFFFFF);
            c.drawRect(o[0] - b, o[1] - t * 0.42f, o[0] + b, o[1] + t * 0.42f, p);
            p.setColor(0xFF39444B);
            c.drawText(txt.get(i), o[0], o[1] + t * 0.36f, p);
        }
    }

    private static void head(Path k, float x, float y, float dx, float dy, float a) {
        k.moveTo(x, y);
        k.lineTo(x - dx * a * 1.5f - dy * a * 0.6f, y - dy * a * 1.5f + dx * a * 0.6f);
        k.lineTo(x - dx * a * 1.5f + dy * a * 0.6f, y - dy * a * 1.5f - dx * a * 0.6f);
        k.close();
    }

    /** Auf Zehntel-Zentimeter genau, umgerechnet auf die Einteilung der Achse. */
    private static String coord(double cm, double s) {
        double q = s / 10 >= 1 ? 1 : s / 10 >= 0.1 ? 0.1 : 0.01;
        return value(Math.round(cm * s / q) * q);
    }

    static String coordText(Page g, El.Dot o) {
        return "(" + coord(o.x - g.ax, g.sx) + " | " + coord(g.ay - o.y, g.sy) + ")";
    }

    private void coordinates(Canvas c, El.Dot o) {
        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(0.62f * u);
        float n = p.measureText(o.name);
        p.setTextSize(0.5f * u);
        p.setColor(COLORS[o.color]);
        c.drawText(coordText(pg(), o), ox + (float) (o.x + 0.26) * u + n, oy + (float) (o.y - 0.24) * u, p);
    }

    private void tag(Canvas c, String s, float x, float y, int col) {
        p.setPathEffect(null);
        p.setTextSize(Math.max(0.5f * u, 15 * d * hair));
        p.setTextAlign(Paint.Align.CENTER);
        float t = p.getTextSize(), m = p.measureText(s) / 2 + t * 0.35f;
        x = Math.max(m, Math.min(w - m, x));
        y = Math.max(t, Math.min(vb - t, y));
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xF2FFFFFF);
        c.drawRoundRect(new RectF(x - m, y - t * 0.68f, x + m, y + t * 0.68f), t * 0.3f, t * 0.3f, p);
        p.setColor(col);
        c.drawText(s, x, y + t * 0.35f, p);
    }

    private void lengths(Canvas c, El.Seg s) {
        double l = s.len();
        if (l < 0.8) return;
        double nx = -(s.y2 - s.y1) / l, ny = (s.x2 - s.x1) / l;
        if (ny > 0) {
            nx = -nx;
            ny = -ny;
        }
        tag(c, num(l, 1) + " cm", ox + (float) (s.x1 + (s.x2 - s.x1) * 0.6 + nx * (0.6 + 0.7 * Math.abs(nx))) * u,
                oy + (float) (s.y1 + (s.y2 - s.y1) * 0.6 + ny * 0.6) * u, COLORS[s.color]);
    }

    private void live(Canvas c) {
        for (Act a : acts.values()) {
            if (a instanceof Edge && ((Edge) a).max > ((Edge) a).min) lengths(c, ((Edge) a).seg());
            if (a instanceof Line && ((Line) a).seg().len() > 0.08) lengths(c, ((Line) a).seg());
        }
        if (z.on) tag(c, "r = " + num(z.r, 1) + " cm", ox + (float) ((z.x + z.tx()) / 2 - 1.5 * z.ux()) * u, oy + (float) ((z.y + z.ty()) / 2 - 1.1 * z.uy()) * u, Ui.DARK);
        for (Inst i : turning) {
            double b = ref(i);
            if (Double.isNaN(b)) b = 0;
            double g = Math.toDegrees(b - i.a) % 180;
            if (g < 0) g += 180;
            long k = Math.round(g) % 180;
            double[] q = i.geo ? i.world(0, 9) : i.world(22, 0);
            tag(c, k == 0 ? "0°" : k + "° / " + (180 - k) + "°", ox + (float) q[0] * u, oy + (float) q[1] * u, Ui.DARK);
        }
    }

    private void state() {
        for (Ui.Btn b : ui.all) b.on = false;
        ui.get(tool).on = true;
        ui.get("c" + color).on = true;
        ui.get("size").on = ui.penPanel;
        ui.get("dash").on = dash;
        ui.get("geo").on = geo.on;
        ui.get("ruler").on = ruler.on;
        ui.get("zirkel").on = z.on;
        ui.get("measure").on = measure;
        ui.get("snap").on = snap;
        ui.get("paper").on = ui.panel;
        Page g = pages.get(page);
        for (Ui.Btn b : ui.papers) b.on = b.id.equals("p" + (g.grid ? 1 : 0) + g.axes);
        ui.get("undo").off = g.pos == 0;
        ui.get("redo").off = g.pos == g.hist.size() - 1;
        ui.get("clear").off = cur().isEmpty();
        ui.get("prev").off = page == 0;
        ui.get("next").off = page == pages.size() - 1;
    }

    private void hints(Canvas c) {
        p.setTextSize(17 * d);
        p.setTextAlign(Paint.Align.CENTER);
        List<String> rows = new ArrayList<>();
        StringBuilder l = new StringBuilder();
        for (String t : hint.split(" ")) {
            if (l.length() > 0 && p.measureText(l + " " + t) > w * 0.86f) {
                rows.add(l.toString());
                l.setLength(0);
            }
            if (l.length() > 0) l.append(' ');
            l.append(t);
        }
        rows.add(l.toString());
        float m = 0, r = 25 * d, y = ui.barTop - 12 * d - rows.size() * r;
        for (String s : rows) m = Math.max(m, p.measureText(s));
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xF016241D);
        c.drawRoundRect(new RectF(w / 2 - m / 2 - 16 * d, y - 8 * d, w / 2 + m / 2 + 16 * d, y + rows.size() * r + 4 * d), 10 * d, 10 * d, p);
        p.setColor(0xFFFFFFFF);
        for (String s : rows) {
            y += r;
            c.drawText(s, w / 2, y - 6 * d, p);
        }
    }

    // ================================================================ Speichern

    private static String inst(String k, boolean on, double x, double y, double a, double r) {
        return "I " + k + " " + (on ? 1 : 0) + " " + El.n(x) + " " + El.n(y) + " " + El.n(a) + " " + El.n(r) + "\n";
    }

    String save() {
        StringBuilder s = new StringBuilder("TAFELTOOL 1\n");
        s.append("O ").append(measure ? 1 : 0).append(' ').append(snap ? 1 : 0).append(' ').append(pg().grid ? 1 : 0).append(' ').append(page).append(' ').append(palm ? 1 : 0).append(' ').append(ui.size).append('\n');
        if (!title.isEmpty()) s.append("T ").append(title).append('\n');
        s.append(inst("geo", geo.on, geo.x, geo.y, geo.a, 0));
        s.append(inst("ruler", ruler.on, ruler.x, ruler.y, ruler.a, 0));
        s.append(inst("zirkel", z.on, z.x, z.y, z.t, z.r));
        for (Page g : pages) {
            s.append("P ").append(g.grid ? 1 : 0).append(' ').append(g.axes).append(' ').append(El.n(g.ax)).append(' ').append(El.n(g.ay)).append(' ').append(g.sx).append(' ').append(g.sy).append('\n');
            for (El e : g.cur()) s.append(e.save()).append('\n');
        }
        return s.toString();
    }

    /** Lädt einen gespeicherten Stand; beschädigte Zeilen werden übersprungen. */
    void load(String text) {
        String[] lines = text.split("\n");
        if (lines.length < 2 || !lines[0].startsWith("TAFELTOOL")) return;
        ArrayList<Page> ps = new ArrayList<>();
        boolean grid = true;
        int open = 0;
        title = "";
        cancel();
        adj = null;
        for (String l : lines) {
            try {
                if (l.equals("P") || l.startsWith("P ")) {
                    Page g = new Page(new ArrayList<El>());
                    g.grid = grid; // bis Version 1.2 galt das Papier für alle Seiten
                    ps.add(g);
                    String[] t = l.split(" ");
                    if (t.length >= 5) {
                        g.ax = Double.parseDouble(t[3]);
                        g.ay = Double.parseDouble(t[4]);
                        g.axes = Math.max(0, Math.min(2, Integer.parseInt(t[2])));
                        g.grid = t[1].equals("1");
                    }
                    if (t.length >= 7) {
                        g.sx = scale(Double.parseDouble(t[5]), 0);
                        g.sy = scale(Double.parseDouble(t[6]), 0);
                    }
                } else if (l.startsWith("O ")) {
                    String[] t = l.split(" ");
                    measure = t[1].equals("1");
                    snap = t[2].equals("1");
                    grid = t[3].equals("1");
                    open = Integer.parseInt(t[4]);
                    if (t.length > 5) palm = t[5].equals("1");
                    if (t.length > 6) ui.size = Math.max(0, Math.min(SIZES.length - 1, Integer.parseInt(t[6])));
                } else if (l.startsWith("T ")) {
                    title = l.substring(2);
                } else if (l.startsWith("I ")) {
                    String[] t = l.split(" ");
                    boolean on = t[2].equals("1");
                    double x = Double.parseDouble(t[3]), y = Double.parseDouble(t[4]), a = Double.parseDouble(t[5]);
                    if (t[1].equals("zirkel")) {
                        z.on = on;
                        z.x = x;
                        z.y = y;
                        z.t = a;
                        z.r = Math.max(Zirkel.MIN, Math.min(Zirkel.MAX, Double.parseDouble(t[6])));
                    } else {
                        Inst i = t[1].equals("geo") ? geo : ruler;
                        i.on = on;
                        i.x = x;
                        i.y = y;
                        i.a = a;
                    }
                } else if (!ps.isEmpty() && !l.isEmpty()) {
                    ps.get(ps.size() - 1).cur().add(El.load(l));
                }
            } catch (RuntimeException ignored) {
                // Zeile überspringen
            }
        }
        if (ps.isEmpty()) return;
        pages.clear();
        pages.addAll(ps);
        page = Math.max(0, Math.min(open, pages.size() - 1));
    }
}
