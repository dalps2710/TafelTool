package de.tafeltool;

import java.util.ArrayList;
import java.util.List;

/** Markante Punkte (Endpunkte, Mittelpunkte, Schnittpunkte) zum Einrasten. */
final class Snap {
    private static final int MAX = 220;
    private List<El> source;
    final List<double[]> keys = new ArrayList<>();

    void update(List<El> els) {
        if (els == source) return;
        source = els;
        keys.clear();
        List<El> g = new ArrayList<>();
        for (int i = els.size() - 1; i >= 0 && g.size() < MAX; i--) {
            El e = els.get(i);
            if (e instanceof El.Dot) {
                add(((El.Dot) e).x, ((El.Dot) e).y);
            } else if (e instanceof El.Seg) {
                El.Seg s = (El.Seg) e;
                add(s.x1, s.y1);
                add(s.x2, s.y2);
                g.add(e);
            } else if (e instanceof El.Arc) {
                El.Arc a = (El.Arc) e;
                add(a.cx, a.cy);
                if (!a.full()) {
                    add(a.cx + a.r * Math.cos(a.a0), a.cy + a.r * Math.sin(a.a0));
                    add(a.cx + a.r * Math.cos(a.a0 + a.sweep), a.cy + a.r * Math.sin(a.a0 + a.sweep));
                }
                g.add(e);
            }
        }
        for (int i = 0; i < g.size(); i++) for (int j = i + 1; j < g.size(); j++) cross(g.get(i), g.get(j));
    }

    private void add(double x, double y) {
        keys.add(new double[]{x, y});
    }

    private void cross(El a, El b) {
        if (a instanceof El.Seg && b instanceof El.Seg) segSeg((El.Seg) a, (El.Seg) b);
        else if (a instanceof El.Seg) segArc((El.Seg) a, (El.Arc) b);
        else if (b instanceof El.Seg) segArc((El.Seg) b, (El.Arc) a);
        else arcArc((El.Arc) a, (El.Arc) b);
    }

    private void segSeg(El.Seg a, El.Seg b) {
        double ax = a.x2 - a.x1, ay = a.y2 - a.y1, bx = b.x2 - b.x1, by = b.y2 - b.y1;
        double det = ax * by - ay * bx;
        if (Math.abs(det) < 1e-6 * a.len() * b.len()) return;
        double t = ((b.x1 - a.x1) * by - (b.y1 - a.y1) * bx) / det;
        double s = ((b.x1 - a.x1) * ay - (b.y1 - a.y1) * ax) / det;
        double ea = 0.03 / a.len(), eb = 0.03 / b.len();
        if (t >= -ea && t <= 1 + ea && s >= -eb && s <= 1 + eb) add(a.x1 + t * ax, a.y1 + t * ay);
    }

    private void segArc(El.Seg s, El.Arc c) {
        double l = s.len(), dx = (s.x2 - s.x1) / l, dy = (s.y2 - s.y1) / l;
        double t = (c.cx - s.x1) * dx + (c.cy - s.y1) * dy;
        double h2 = sq(s.x1 + t * dx - c.cx) + sq(s.y1 + t * dy - c.cy), q = c.r * c.r - h2;
        if (q < -0.002) return;
        double k = Math.sqrt(Math.max(0, q));
        for (int i = -1; i <= 1; i += 2) {
            double u = t + i * k, x = s.x1 + u * dx, y = s.y1 + u * dy;
            if (u >= -0.03 && u <= l + 0.03 && c.has(Math.atan2(y - c.cy, x - c.cx))) add(x, y);
        }
    }

    private void arcArc(El.Arc a, El.Arc b) {
        double dx = b.cx - a.cx, dy = b.cy - a.cy, d = Math.hypot(dx, dy);
        if (d < 1e-6 || d > a.r + b.r + 1e-3 || d < Math.abs(a.r - b.r) - 1e-3) return;
        double t = (a.r * a.r - b.r * b.r + d * d) / (2 * d), h = Math.sqrt(Math.max(0, a.r * a.r - t * t));
        for (int i = -1; i <= 1; i += 2) {
            double x = a.cx + (t * dx - i * h * dy) / d, y = a.cy + (t * dy + i * h * dx) / d;
            if (a.has(Math.atan2(y - a.cy, x - a.cx)) && b.has(Math.atan2(y - b.cy, x - b.cx))) add(x, y);
        }
    }

    private static double sq(double v) {
        return v * v;
    }

    /** Nächster markanter Punkt, sonst (falls erlaubt) nächster Punkt auf einer Linie; null = nichts in Reichweite. */
    double[] find(double x, double y, double tol, boolean onCurve) {
        double best = tol;
        double[] r = null;
        for (double[] k : keys) {
            double d = Math.hypot(k[0] - x, k[1] - y);
            if (d < best) {
                best = d;
                r = k;
            }
        }
        return r != null || !onCurve ? r : curve(x, y, tol * 0.6);
    }

    /** Nächster Punkt auf einer gezeichneten Linie oder einem Bogen; null = nichts in Reichweite. */
    double[] curve(double x, double y, double tol) {
        double best = tol;
        double[] r = null;
        for (El e : source) {
            if (e instanceof El.Stroke || e instanceof El.Ang || e instanceof El.Img) continue;
            double[] k = e.nearest(x, y);
            double d = Math.hypot(k[0] - x, k[1] - y);
            if (d < best) {
                best = d;
                r = k;
            }
        }
        return r;
    }
}
