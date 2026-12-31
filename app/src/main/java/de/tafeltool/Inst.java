package de.tafeltool;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Geodreieck oder Lineal. Lokale Koordinaten in cm: x längs der Skala ab der Null, y nach oben. */
final class Inst {
    final boolean geo;
    boolean on;
    double x, y, a; // Lage des Nullpunkts, Drehung im Uhrzeigersinn

    private final double[][] poly;
    /** Zeichenkanten: ax, ay, bx, by, Abstand der Null vom Anfang (oder -1), Außennormale. */
    final double[][] edges;
    final double gx, gy;
    static final double GRIP = 0.42;

    Inst(boolean geo) {
        this.geo = geo;
        double n = Math.sqrt(0.5);
        if (geo) {
            poly = new double[][]{{-8, 0}, {8, 0}, {0, 8}};
            edges = new double[][]{{-8, 0, 8, 0, 8, 0, -1}, {8, 0, 0, 8, -1, n, n}, {-8, 0, 0, 8, -1, -n, n}};
            gx = 0;
            gy = 6.15;
        } else {
            poly = new double[][]{{-0.5, 0}, {20.5, 0}, {20.5, -3}, {-0.5, -3}};
            edges = new double[][]{{-0.5, 0, 20.5, 0, 0.5, 0, 1}, {-0.5, -3, 20.5, -3, 0.5, 0, -1}};
            gx = 19;
            gy = -1.75;
        }
    }

    double[] world(double lx, double ly) {
        double c = Math.cos(a), s = Math.sin(a);
        return new double[]{x + lx * c + ly * s, y + lx * s - ly * c};
    }

    double[] local(double wx, double wy) {
        double c = Math.cos(a), s = Math.sin(a), dx = wx - x, dy = wy - y;
        return new double[]{dx * c + dy * s, dx * s - dy * c};
    }

    boolean inside(double wx, double wy) {
        double[] p = local(wx, wy);
        if (geo) return p[1] >= 0 && Math.abs(p[0]) + p[1] <= 8;
        return p[0] >= -0.5 && p[0] <= 20.5 && p[1] <= 0 && p[1] >= -3;
    }

    boolean onGrip(double wx, double wy, double tol) {
        double[] p = local(wx, wy);
        return Math.hypot(p[0] - gx, p[1] - gy) < Math.max(GRIP * 1.3, tol);
    }

    /** Kante, an der der Stift liegt, oder -1. */
    int edgeAt(double wx, double wy, double out, double in) {
        double[] p = local(wx, wy);
        int best = -1;
        double bd = 1e9;
        for (int i = 0; i < edges.length; i++) {
            double[] e = edges[i];
            double l = Math.hypot(e[2] - e[0], e[3] - e[1]);
            double t = ((p[0] - e[0]) * (e[2] - e[0]) + (p[1] - e[1]) * (e[3] - e[1])) / l;
            double s = (p[0] - e[0]) * e[5] + (p[1] - e[1]) * e[6];
            if (t < -0.3 || t > l + 0.3 || s > out || s < -in) continue;
            if (Math.abs(s) < bd) {
                bd = Math.abs(s);
                best = i;
            }
        }
        return best;
    }

    // ---------------------------------------------------------------- Zeichnen

    private float cu = -1;
    private Path body;
    private float[] ticks, red, rules;

    private static void put(java.util.ArrayList<Float> l, double x1, double y1, double x2, double y2, float u) {
        l.add((float) x1 * u);
        l.add((float) -y1 * u);
        l.add((float) x2 * u);
        l.add((float) -y2 * u);
    }

    private static float[] arr(java.util.ArrayList<Float> l) {
        float[] f = new float[l.size()];
        for (int i = 0; i < f.length; i++) f[i] = l.get(i);
        return f;
    }

    private static double rho(double t) {
        return 8 / (Math.abs(Math.cos(t)) + Math.sin(t));
    }

    private void build(float u) {
        cu = u;
        body = new Path();
        for (int i = 0; i < poly.length; i++) {
            if (i == 0) body.moveTo((float) poly[i][0] * u, (float) -poly[i][1] * u);
            else body.lineTo((float) poly[i][0] * u, (float) -poly[i][1] * u);
        }
        body.close();
        java.util.ArrayList<Float> t = new java.util.ArrayList<>(), r = new java.util.ArrayList<>(), g = new java.util.ArrayList<>();
        int from = geo ? -70 : 0, to = geo ? 70 : 200;
        double dir = geo ? 1 : -1;
        for (int i = from; i <= to; i++) {
            double h = i % 10 == 0 ? 0.4 : i % 5 == 0 ? 0.3 : 0.18;
            put(t, i / 10.0, 0, i / 10.0, dir * h, u);
        }
        if (geo) {
            for (int d = 9; d <= 171; d++) {
                double w = Math.toRadians(d), c = Math.cos(w), s = Math.sin(w), o = rho(w);
                double h = d % 10 == 0 ? 0.4 : d % 5 == 0 ? 0.28 : 0.15;
                put(t, c * o, s * o, c * (o - h), s * (o - h), u);
                double q = d % 10 == 0 ? 0.26 : d % 5 == 0 ? 0.18 : 0.1;
                if (d >= 15 && d <= 165) put(r, c * 4.2, s * 4.2, c * (4.2 - q), s * (4.2 - q), u);
            }
            put(g, 0, 0, 0, gy - GRIP, u);
            put(g, 0, gy + GRIP, 0, 7.05, u);
            for (int i = 2; i <= 7; i++) put(g, -2.6, i / 2.0, 2.6, i / 2.0, u);
        }
        ticks = arr(t);
        red = arr(r);
        rules = arr(g);
    }

    private static void mid(Canvas c, Paint p, String s, float x, float y) {
        c.drawText(s, x, y + p.getTextSize() * 0.36f, p);
    }

    /** ox, oy: Bildschirmlage des Weltursprungs. */
    void draw(Canvas c, Paint p, float u, float ox, float oy, boolean busy) {
        if (cu != u) build(u);
        c.save();
        c.translate(ox + (float) x * u, oy + (float) y * u);
        c.rotate((float) Math.toDegrees(a));
        p.setPathEffect(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(geo ? 0x2A1F9D78 : 0x70FFD978);
        c.drawPath(body, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setStrokeWidth(Math.max(1.5f, 0.03f * u));
        int dark = geo ? 0xFF0E4A38 : 0xFF4A3300;
        p.setColor(dark);
        c.drawPath(body, p);
        p.setStrokeWidth(Math.max(1f, 0.02f * u));
        c.drawLines(ticks, p);
        if (geo) {
            p.setColor(0xFFB3261E);
            c.drawLines(red, p);
            p.setColor(0x990E4A38);
            c.drawLines(rules, p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(dark);
        p.setTextSize(0.4f * u);
        for (int i = geo ? -7 : 0; i <= (geo ? 7 : 20); i++)
            mid(c, p, String.valueOf(Math.abs(i)), i * u, geo ? -0.62f * u : 0.68f * u);
        if (geo) {
            p.setTextSize(0.28f * u);
            for (int i = 1; i <= 3; i++) {
                c.drawText(String.valueOf(i), 0.2f * u, -(i + 0.07f) * u, p);
            }
            for (int d = 10; d <= 170; d += 10) {
                double w = Math.toRadians(d);
                c.save();
                c.rotate(90 - d);
                p.setColor(dark);
                p.setTextSize(0.34f * u);
                mid(c, p, String.valueOf(d), 0, (float) -(rho(w) - 0.62) * u);
                p.setColor(0xFFB3261E);
                p.setTextSize(0.31f * u);
                if (d > 10 && d < 170) mid(c, p, String.valueOf(180 - d), 0, -4.46f * u);
                c.restore();
            }
        } else {
            p.setTextSize(0.36f * u);
            p.setTextAlign(Paint.Align.LEFT);
            c.drawText("cm", 0, 1.5f * u, p);
        }
        // Drehgriff
        float px = (float) gx * u, py = (float) -gy * u, g = (float) GRIP * u;
        p.setColor(busy ? 0xFFFFD23F : dark);
        c.drawCircle(px, py, g, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(g * 0.17f);
        p.setColor(busy ? 0xFF16241D : 0xFFFFFFFF);
        c.drawArc(new android.graphics.RectF(px - g * .52f, py - g * .52f, px + g * .52f, py + g * .52f), -30, 270, false, p);
        Path h = new Path();
        h.moveTo(px - g * .2f, py - g * .84f);
        h.lineTo(px + g * .28f, py - g * .5f);
        h.lineTo(px - g * .2f, py - g * .18f);
        h.close();
        p.setStyle(Paint.Style.FILL);
        c.drawPath(h, p);
        c.restore();
    }
}
