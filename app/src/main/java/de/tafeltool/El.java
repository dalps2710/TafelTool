package de.tafeltool;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Ein gezeichnetes Element. Unveränderlich, Koordinaten in Tafel-Zentimetern (y nach unten). */
abstract class El {
    static final double TAU = Math.PI * 2;
    final int color;
    final float width;
    final boolean dash;
    private Path path;
    private float pathU;

    El(int color, float width, boolean dash) {
        this.color = color;
        this.width = width;
        this.dash = dash;
    }

    abstract Path build(float u);

    /** Rest nach dem Radieren mit einem Kreis; null = nicht getroffen. */
    abstract List<El> erase(double ex, double ey, double er);

    /** Nächster Punkt auf dem Element oder null. */
    abstract double[] nearest(double x, double y);

    abstract String save();

    /** Umgebendes Rechteck {links, oben, rechts, unten}. */
    abstract double[] bounds();

    /** Pfad in Pixeln, je Zoomstufe zwischengespeichert (skalierte Pfade wären auf altem Android unscharf). */
    final Path path(float u) {
        if (path == null || pathU != u) {
            path = build(u);
            pathU = u;
        }
        return path;
    }

    void draw(Canvas c, Paint p, float u) {
        c.drawPath(path(u), p);
    }

    static String n(double v) {
        return String.format(Locale.ROOT, "%.4f", v);
    }

    String head(String k) {
        return k + " " + color + " " + n(width) + " " + (dash ? 1 : 0);
    }

    /** Teilstücke von [0,len], die nach dem Ausschneiden von [a,b] übrig bleiben. */
    static List<double[]> cut(List<double[]> in, double a, double b) {
        List<double[]> out = new ArrayList<>();
        for (double[] i : in) {
            if (b <= i[0] || a >= i[1]) {
                out.add(i);
                continue;
            }
            if (a > i[0]) out.add(new double[]{i[0], a});
            if (b < i[1]) out.add(new double[]{b, i[1]});
        }
        return out;
    }

    static double norm(double a) {
        a %= TAU;
        return a < 0 ? a + TAU : a;
    }

    static El load(String line) {
        String[] t = line.split(" ");
        int c = Integer.parseInt(t[1]);
        float w = Float.parseFloat(t[2]);
        boolean d = t[3].equals("1");
        double[] v = new double[t.length - 4];
        if (t[0].equals("B"))
            return new Img(t[4], Double.parseDouble(t[5]), Double.parseDouble(t[6]), Double.parseDouble(t[7]), Double.parseDouble(t[8]));
        if (t[0].equals("W"))
            return new Ang(c, Double.parseDouble(t[4]), Double.parseDouble(t[5]), Double.parseDouble(t[6]), Double.parseDouble(t[7]), Double.parseDouble(t[8]), t[9]);
        if (!t[0].equals("D")) for (int i = 0; i < v.length; i++) v[i] = Double.parseDouble(t[i + 4]);
        switch (t[0]) {
            case "S":
                return new Seg(c, w, d, v[0], v[1], v[2], v[3]);
            case "A":
                return new Arc(c, w, d, v[0], v[1], v[2], v[3], v[4]);
            case "F": {
                float[] f = new float[v.length];
                for (int i = 0; i < f.length; i++) f[i] = (float) v[i];
                return new Stroke(c, w, d, f);
            }
            case "D":
                return new Dot(c, Double.parseDouble(t[4]), Double.parseDouble(t[5]), t[6]);
            default:
                throw new IllegalArgumentException(line);
        }
    }

    /** Gerade Strecke. */
    static final class Seg extends El {
        final double x1, y1, x2, y2;

        Seg(int c, float w, boolean d, double x1, double y1, double x2, double y2) {
            super(c, w, d);
            this.x1 = x1;
            this.y1 = y1;
            this.x2 = x2;
            this.y2 = y2;
        }

        double len() {
            return Math.hypot(x2 - x1, y2 - y1);
        }

        @Override
        Path build(float u) {
            Path p = new Path();
            p.moveTo((float) (x1 * u), (float) (y1 * u));
            p.lineTo((float) (x2 * u), (float) (y2 * u));
            return p;
        }

        @Override
        List<El> erase(double ex, double ey, double er) {
            double l = len(), dx = (x2 - x1) / l, dy = (y2 - y1) / l;
            double t = (ex - x1) * dx + (ey - y1) * dy, h = Math.abs((ex - x1) * dy - (ey - y1) * dx);
            if (h >= er) return null;
            double s = Math.sqrt(er * er - h * h);
            if (t + s <= 0 || t - s >= l) return null;
            List<El> out = new ArrayList<>();
            for (double[] i : cut(Collections.singletonList(new double[]{0, l}), t - s, t + s))
                if (i[1] - i[0] > 0.04)
                    out.add(new Seg(color, width, dash, x1 + dx * i[0], y1 + dy * i[0], x1 + dx * i[1], y1 + dy * i[1]));
            return out;
        }

        @Override
        double[] nearest(double x, double y) {
            double l = len();
            double t = ((x - x1) * (x2 - x1) + (y - y1) * (y2 - y1)) / (l * l);
            t = Math.max(0, Math.min(1, t));
            return new double[]{x1 + t * (x2 - x1), y1 + t * (y2 - y1)};
        }

        @Override
        double[] bounds() {
            return new double[]{Math.min(x1, x2), Math.min(y1, y2), Math.max(x1, x2), Math.max(y1, y2)};
        }

        @Override
        String save() {
            return head("S") + " " + n(x1) + " " + n(y1) + " " + n(x2) + " " + n(y2);
        }
    }

    /** Kreisbogen; Winkel im Bogenmaß, im Uhrzeigersinn (Bildschirm), sweep immer positiv. */
    static final class Arc extends El {
        final double cx, cy, r, a0, sweep;

        Arc(int c, float w, boolean d, double cx, double cy, double r, double a0, double sweep) {
            super(c, w, d);
            this.cx = cx;
            this.cy = cy;
            this.r = r;
            this.a0 = norm(a0);
            this.sweep = Math.min(TAU, sweep);
        }

        boolean full() {
            return sweep > TAU - 1e-4;
        }

        boolean has(double a) {
            double d = norm(a - a0);
            return full() || d <= sweep + 1e-3 || d >= TAU - 1e-3;
        }

        @Override
        Path build(float u) {
            Path p = new Path();
            float x = (float) (cx * u), y = (float) (cy * u), q = (float) (r * u);
            if (full()) p.addCircle(x, y, q, Path.Direction.CW);
            else p.addArc(new RectF(x - q, y - q, x + q, y + q), (float) Math.toDegrees(a0), (float) Math.toDegrees(sweep));
            return p;
        }

        @Override
        List<El> erase(double ex, double ey, double er) {
            double d = Math.hypot(ex - cx, ey - cy);
            if (Math.abs(d - r) >= er) return null;
            if (d < 1e-6 || r + d <= er) return new ArrayList<>();
            double half = Math.acos(Math.max(-1, Math.min(1, (r * r + d * d - er * er) / (2 * r * d))));
            double mid = Math.atan2(ey - cy, ex - cx);
            List<El> out = new ArrayList<>();
            if (full()) {
                out.add(new Arc(color, width, dash, cx, cy, r, mid + half, TAU - 2 * half));
                return out;
            }
            double s = norm(mid - half - a0);
            if (s >= sweep && s + 2 * half - TAU <= 0) return null;
            List<double[]> in = cut(Collections.singletonList(new double[]{0, sweep}), s, s + 2 * half);
            for (double[] i : cut(in, s - TAU, s + 2 * half - TAU))
                if ((i[1] - i[0]) * r > 0.04)
                    out.add(new Arc(color, width, dash, cx, cy, r, a0 + i[0], i[1] - i[0]));
            return out;
        }

        @Override
        double[] nearest(double x, double y) {
            double a = Math.atan2(y - cy, x - cx);
            if (!has(a)) {
                double d = norm(a - a0);
                a = d - sweep < TAU - d ? a0 + sweep : a0;
            }
            return new double[]{cx + r * Math.cos(a), cy + r * Math.sin(a)};
        }

        @Override
        double[] bounds() {
            double[] b = {1e9, 1e9, -1e9, -1e9};
            for (int i = 0; i <= 48; i++) {
                double a = a0 + sweep * i / 48, x = cx + r * Math.cos(a), y = cy + r * Math.sin(a);
                b[0] = Math.min(b[0], x);
                b[1] = Math.min(b[1], y);
                b[2] = Math.max(b[2], x);
                b[3] = Math.max(b[3], y);
            }
            return b;
        }

        @Override
        String save() {
            return head("A") + " " + n(cx) + " " + n(cy) + " " + n(r) + " " + n(a0) + " " + String.format(Locale.ROOT, "%.6f", sweep);
        }
    }

    /** Freihandstrich. */
    static final class Stroke extends El {
        final float[] pts;

        Stroke(int c, float w, boolean d, float[] pts) {
            super(c, w, d);
            this.pts = pts;
        }

        @Override
        Path build(float u) {
            Path p = new Path();
            p.moveTo(pts[0] * u, pts[1] * u);
            int k = pts.length;
            for (int i = 2; i < k - 2; i += 2)
                p.quadTo(pts[i] * u, pts[i + 1] * u, (pts[i] + pts[i + 2]) / 2 * u, (pts[i + 1] + pts[i + 3]) / 2 * u);
            p.lineTo(pts[k - 2] * u, pts[k - 1] * u);
            return p;
        }

        @Override
        List<El> erase(double ex, double ey, double er) {
            boolean hit = false;
            List<El> out = new ArrayList<>();
            int from = -1;
            for (int i = 0; i <= pts.length; i += 2) {
                boolean in = i < pts.length && Math.hypot(pts[i] - ex, pts[i + 1] - ey) >= er;
                if (i < pts.length && !in) hit = true;
                if (in && from < 0) from = i;
                if (!in && from >= 0) {
                    if (i - from >= 4) out.add(new Stroke(color, width, dash, java.util.Arrays.copyOfRange(pts, from, i)));
                    from = -1;
                }
            }
            return hit ? out : null;
        }

        @Override
        double[] nearest(double x, double y) {
            double best = 1e9;
            double[] b = null;
            for (int i = 0; i < pts.length; i += 2) {
                double d = Math.hypot(pts[i] - x, pts[i + 1] - y);
                if (d < best) {
                    best = d;
                    b = new double[]{pts[i], pts[i + 1]};
                }
            }
            return b;
        }

        @Override
        double[] bounds() {
            double[] b = {1e9, 1e9, -1e9, -1e9};
            for (int i = 0; i < pts.length; i += 2) {
                b[0] = Math.min(b[0], pts[i]);
                b[1] = Math.min(b[1], pts[i + 1]);
                b[2] = Math.max(b[2], pts[i]);
                b[3] = Math.max(b[3], pts[i + 1]);
            }
            return b;
        }

        @Override
        String save() {
            StringBuilder s = new StringBuilder(head("F"));
            for (float f : pts) s.append(' ').append(n(f));
            return s.toString();
        }
    }

    /** Benannter Punkt. */
    static final class Dot extends El {
        final double x, y;
        final String name;

        Dot(int c, double x, double y, String name) {
            super(c, 0.06f, false);
            this.x = x;
            this.y = y;
            this.name = name;
        }

        @Override
        Path build(float u) {
            Path p = new Path();
            float a = (float) (x * u), b = (float) (y * u), s = 0.16f * u;
            p.moveTo(a - s, b - s);
            p.lineTo(a + s, b + s);
            p.moveTo(a - s, b + s);
            p.lineTo(a + s, b - s);
            return p;
        }

        @Override
        void draw(Canvas c, Paint p, float u) {
            super.draw(c, p, u);
            Paint.Style st = p.getStyle();
            p.setStyle(Paint.Style.FILL);
            p.setTextSize(0.62f * u);
            p.setTextAlign(Paint.Align.LEFT);
            c.drawText(name, (float) (x + 0.2) * u, (float) (y - 0.24) * u, p);
            p.setStyle(st);
        }

        @Override
        List<El> erase(double ex, double ey, double er) {
            return Math.hypot(x - ex, y - ey) < er + 0.1 ? new ArrayList<El>() : null;
        }

        @Override
        double[] nearest(double px, double py) {
            return new double[]{x, y};
        }

        @Override
        double[] bounds() {
            return new double[]{x - 0.3, y - 0.9, x + 0.9, y + 0.3};
        }

        @Override
        String save() {
            return head("D") + " " + n(x) + " " + n(y) + " " + name;
        }
    }

    /** Winkelmarkierung: Bogen von a0 aus um sweep im Uhrzeigersinn, mit griechischem Namen. */
    static final class Ang extends El {
        final double cx, cy, r, a0, sweep;
        final String name;

        Ang(int c, double cx, double cy, double r, double a0, double sweep, String name) {
            super(c, 0.055f, false);
            this.cx = cx;
            this.cy = cy;
            this.r = r;
            this.a0 = norm(a0);
            this.sweep = sweep;
            this.name = name;
        }

        double degrees() {
            return Math.toDegrees(sweep);
        }

        boolean right() {
            return Math.abs(degrees() - 90) < 0.25;
        }

        double mid() {
            return a0 + sweep / 2;
        }

        /** Passt der Name in den Bogen? */
        boolean roomy() {
            return !right() && degrees() > 48;
        }

        @Override
        Path build(float u) {
            Path p = new Path();
            float x = (float) (cx * u), y = (float) (cy * u), q = (float) (r * u);
            p.addArc(new RectF(x - q, y - q, x + q, y + q), (float) Math.toDegrees(a0), (float) degrees());
            return p;
        }

        @Override
        void draw(Canvas c, Paint p, float u) {
            Path f = new Path();
            int n = Math.max(6, (int) (degrees() / 5));
            f.moveTo((float) cx * u, (float) cy * u);
            for (int i = 0; i <= n; i++) {
                double a = a0 + sweep * i / n;
                f.lineTo((float) (cx + r * Math.cos(a)) * u, (float) (cy + r * Math.sin(a)) * u);
            }
            f.close();
            int col = p.getColor();
            p.setStyle(Paint.Style.FILL);
            p.setColor(col & 0xFFFFFF | 0x24000000);
            c.drawPath(f, p);
            p.setColor(col);
            double m = mid();
            if (right()) c.drawCircle((float) (cx + r * 0.55 * Math.cos(m)) * u, (float) (cy + r * 0.55 * Math.sin(m)) * u, 0.09f * u, p);
            double q = roomy() ? r * 0.62 : r + 0.38;
            p.setTextSize(0.58f * u);
            p.setTextAlign(Paint.Align.CENTER);
            c.drawText(name, (float) (cx + q * Math.cos(m)) * u, (float) (cy + q * Math.sin(m) + 0.17) * u, p);
            p.setStyle(Paint.Style.STROKE);
            super.draw(c, p, u);
        }

        private boolean in(double x, double y) {
            return norm(Math.atan2(y - cy, x - cx) - a0) <= sweep;
        }

        @Override
        List<El> erase(double ex, double ey, double er) {
            return Math.abs(Math.hypot(ex - cx, ey - cy) - r) < er && in(ex, ey) ? new ArrayList<El>() : null;
        }

        @Override
        double[] nearest(double x, double y) {
            double d = Math.hypot(x - cx, y - cy);
            return in(x, y) && d < r + 0.1 && d > 0.3 ? new double[]{x, y} : new double[]{1e9, 1e9};
        }

        @Override
        double[] bounds() {
            return new double[]{cx - r, cy - r, cx + r, cy + r};
        }

        @Override
        String save() {
            return head("W") + " " + n(cx) + " " + n(cy) + " " + n(r) + " " + String.format(Locale.ROOT, "%.6f %.6f", a0, sweep) + " " + name;
        }
    }

    /** Eingefügtes Bild. Liegt immer unter der Zeichnung, der Radierer lässt es in Ruhe. */
    static final class Img extends El {
        final String id;
        final double x, y, w, h;

        Img(String id, double x, double y, double w, double h) {
            super(0, 0, false);
            this.id = id;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        boolean has(double px, double py) {
            return px >= x && px <= x + w && py >= y && py <= y + h;
        }

        @Override
        Path build(float u) {
            return new Path();
        }

        @Override
        List<El> erase(double ex, double ey, double er) {
            return null;
        }

        @Override
        double[] nearest(double px, double py) {
            return new double[]{1e9, 1e9};
        }

        @Override
        double[] bounds() {
            return new double[]{x, y, x + w, y + h};
        }

        @Override
        String save() {
            return head("B") + " " + id + " " + n(x) + " " + n(y) + " " + n(w) + " " + n(h);
        }
    }
}
