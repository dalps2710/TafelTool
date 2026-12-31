package de.tafeltool;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Zirkel. Das Gelenk liegt auf der Mittelsenkrechten von Nadel und Mine, beide Schenkel sind also immer gleich lang. */
final class Zirkel {
    static final double LEG = 8, MAX = 14, MIN = 0.3;
    static final int NONE = 0, NEEDLE = 1, TIP = 2, LEGP = 3, BODY = 4;
    boolean on;
    double x, y, r = 3, t; // Nadel, Radius, Winkel zur Mine

    double tx() {
        return x + r * Math.cos(t);
    }

    double ty() {
        return y + r * Math.sin(t);
    }

    /** Einheitsvektor von der Mitte zwischen den Spitzen zum Gelenk; dreht sich mit dem Zirkel. */
    double ux() {
        return Math.sin(t);
    }

    double uy() {
        return -Math.cos(t);
    }

    private double height() {
        return Math.sqrt(LEG * LEG - r * r / 4);
    }

    double hx() {
        return (x + tx()) / 2 + ux() * height();
    }

    double hy() {
        return (y + ty()) / 2 + uy() * height();
    }

    private static double dist(double px, double py, double ax, double ay, double bx, double by) {
        double dx = bx - ax, dy = by - ay, k = ((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy);
        k = Math.max(0, Math.min(1, k));
        return Math.hypot(px - ax - k * dx, py - ay - k * dy);
    }

    /** Welcher Teil liegt unter dem Finger? tol = Fingergröße in cm. */
    int hit(double px, double py, double tol) {
        double g = Math.max(0.6, tol), n = Math.hypot(px - x, py - y), m = Math.hypot(px - tx(), py - ty());
        if (Math.min(n, m) < g) return m <= n ? TIP : NEEDLE;
        double hx = hx(), hy = hy(), w = Math.max(0.45, tol * 0.6);
        if (dist(px, py, hx - 0.3 * ux(), hy - 0.3 * uy(), hx + 1.7 * ux(), hy + 1.7 * uy()) < Math.max(0.6, tol)) return BODY;
        double a = dist(px, py, hx, hy, tx(), ty()), b = dist(px, py, hx, hy, x, y);
        if (Math.min(a, b) < w) return a <= b ? LEGP : BODY;
        return NONE;
    }

    private static void bar(Canvas c, Paint p, float x1, float y1, float x2, float y2, double a, double b, float w, int col) {
        p.setStrokeWidth(w);
        p.setColor(col);
        float dx = x2 - x1, dy = y2 - y1;
        c.drawLine(x1 + dx * (float) a, y1 + dy * (float) a, x1 + dx * (float) b, y1 + dy * (float) b, p);
    }

    void draw(Canvas c, Paint p, float u, float ox, float oy, int ink, int active) {
        float nx = ox + (float) x * u, ny = oy + (float) y * u, mx = ox + (float) tx() * u, my = oy + (float) ty() * u;
        float hx = ox + (float) hx() * u, hy = oy + (float) hy() * u;
        p.setPathEffect(null);
        p.setStyle(Paint.Style.STROKE);
        // Griffe an Nadel und Mine
        ring(c, p, nx, ny, u, active == NEEDLE);
        ring(c, p, mx, my, u, active == TIP);
        p.setStrokeCap(Paint.Cap.BUTT);
        needle(c, p, hx, hy, nx, ny, u);
        pencil(c, p, hx, hy, mx, my, u, ink, active == LEGP);
        // Gelenk und Griff
        float ex = (float) ux() * u, ey = (float) uy() * u;
        bar(c, p, hx, hy, hx + 1.7f * ex, hy + 1.7f * ey, 0.2, 1, 0.34f * u, 0xFF22282C);
        for (int i = 0; i < 5; i++) {
            float k = 0.75f + i * 0.19f, gx = hx + k * ex, gy = hy + k * ey;
            p.setStrokeWidth(0.05f * u);
            p.setColor(0xFF8D989F);
            c.drawLine(gx + 0.17f * ey, gy - 0.17f * ex, gx - 0.17f * ey, gy + 0.17f * ex, p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF22282C);
        c.drawCircle(hx, hy, 0.52f * u, p);
        p.setColor(0xFFC62F24);
        c.drawCircle(hx, hy, 0.36f * u, p);
        p.setColor(0xFFF4D9D6);
        c.drawCircle(hx, hy, 0.09f * u, p);
    }

    private static void ring(Canvas c, Paint p, float x, float y, float u, boolean on) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(on ? 0x88FFD23F : 0x40FFD23F);
        c.drawCircle(x, y, 0.55f * u, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(0.05f * u);
        p.setColor(0xCC8A6A00);
        c.drawCircle(x, y, 0.55f * u, p);
    }

    private static void leg(Canvas c, Paint p, float hx, float hy, float x, float y, float u, double end) {
        bar(c, p, hx, hy, x, y, 0, end, 0.4f * u, 0xFF56626A);
        bar(c, p, hx, hy, x, y, 0, end, 0.3f * u, 0xFFC3CCD1);
        bar(c, p, hx, hy, x, y, 0.1, end - 0.02, 0.06f * u, 0xFFF3F6F7);
    }

    private static void needle(Canvas c, Paint p, float hx, float hy, float x, float y, float u) {
        bar(c, p, hx, hy, x, y, 0.8, 0.995, 0.08f * u, 0xFF56626A);
        leg(c, p, hx, hy, x, y, u, 0.72);
        bar(c, p, hx, hy, x, y, 0.68, 0.86, 0.44f * u, 0xFF22282C);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF22282C);
        c.drawCircle(x, y, 0.07f * u, p);
        p.setStyle(Paint.Style.STROKE);
    }

    private static void pencil(Canvas c, Paint p, float hx, float hy, float x, float y, float u, int ink, boolean on) {
        leg(c, p, hx, hy, x, y, u, 0.72);
        bar(c, p, hx, hy, x, y, 0.62, 0.89, 0.34f * u, ink);
        bar(c, p, hx, hy, x, y, 0.66, 0.78, 0.5f * u, on ? 0xFFFFD23F : 0xFF22282C);
        // angespitzte Mine
        float dx = x - hx, dy = y - hy, l = (float) Math.hypot(dx, dy), qx = -dy / l * 0.17f * u, qy = dx / l * 0.17f * u;
        float bx = hx + dx * 0.89f, by = hy + dy * 0.89f, kx = hx + dx * 0.965f, ky = hy + dy * 0.965f;
        p.setStyle(Paint.Style.FILL);
        Path w = new Path();
        w.moveTo(bx + qx, by + qy);
        w.lineTo(bx - qx, by - qy);
        w.lineTo(x, y);
        w.close();
        p.setColor(0xFFE7C28D);
        c.drawPath(w, p);
        Path m = new Path();
        m.moveTo(kx + qx * 0.33f, ky + qy * 0.33f);
        m.lineTo(kx - qx * 0.33f, ky - qy * 0.33f);
        m.lineTo(x, y);
        m.close();
        p.setColor(ink);
        c.drawPath(m, p);
        p.setStyle(Paint.Style.STROKE);
    }
}
