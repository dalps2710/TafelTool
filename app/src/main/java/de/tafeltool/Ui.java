package de.tafeltool;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import java.util.ArrayList;
import java.util.List;

/** Werkzeugleiste unten (auch für Kinder erreichbar) und zwei kleine Leisten oben. */
final class Ui {
    static final int INK = 0xFFF2F6F0, BAR = 0xFF1D3B2D, ON = 0xFFFFD23F, DARK = 0xFF16241D;

    static final class Btn {
        final String id, label;
        final float units;
        final RectF r = new RectF();
        boolean on, off;

        Btn(String id, String label, float units) {
            this.id = id;
            this.label = label;
            this.units = units;
        }
    }

    final List<Btn> all = new ArrayList<>();
    private final Btn[][] groups;
    final Btn[] pages, view;
    /** Papierauswahl: obere Reihe mit Karos, untere ohne; Spalten ohne Achsen, I. Quadrant, vier Quadranten. */
    final Btn[] papers = new Btn[6];
    /** Einteilung der Achsen: x kleiner, x größer, y kleiner, y größer. */
    final Btn[] scales = {new Btn("xm", "", 1), new Btn("xp", "", 1), new Btn("ym", "", 1), new Btn("yp", "", 1)};
    boolean panel;
    /** Auswahl der Strichstärke. */
    final Btn[] pens = new Btn[5];
    boolean penPanel;
    int size = 1;
    private final RectF penSheet = new RectF();
    private static final float[] ICON = {1.1f, 2.2f, 4f, 6.2f, 9f};
    private final RectF sheet = new RectF();
    private float headSize;
    private static final String[] HEAD = {"Ohne Achsen", "I. Quadrant", "4 Quadranten"};
    private final RectF bar = new RectF(), left = new RectF(), right = new RectF();
    private float cell;
    float barTop;
    boolean labels;

    Ui() {
        groups = new Btn[][]{
                {b("pen", "Stift"), b("line", "Linie"), b("dot", "Punkt"), b("angle", "Winkel"), b("erase", "Radierer"), b("hand", "Blatt")},
                {c("c0"), c("c1"), c("c2"), c("c3"), c("c4"), b("size", "Dicke"), b("dash", "Gestrichelt")},
                {b("geo", "Geodreieck"), b("ruler", "Lineal"), b("zirkel", "Zirkel")},
                {b("measure", "Maße"), b("snap", "Einrasten"), b("paper", "Papier")},
                {b("undo", "Zurück"), b("redo", "Vor"), b("clear", "Leeren")}};
        pages = new Btn[]{s("prev", 1), s("page", 1.5f), s("next", 1), s("new", 1)};
        for (int i = 0; i < 5; i++) pens[i] = new Btn("s" + i, "", 1);
        for (int i = 0; i < 6; i++) papers[i] = new Btn("p" + (1 - i / 3) + (i % 3), "", 1);
        view = new Btn[]{s("out", 1), s("zoom", 1.7f), s("in", 1), s("menu", 1.8f)};
    }

    private Btn b(String id, String l) {
        return add(new Btn(id, l, 1));
    }

    private Btn c(String id) {
        return add(new Btn(id, "", 0.74f));
    }

    private Btn s(String id, float u) {
        return add(new Btn(id, "", u));
    }

    private Btn add(Btn b) {
        all.add(b);
        return b;
    }

    Btn get(String id) {
        for (Btn b : all) if (b.id.equals(id)) return b;
        throw new IllegalArgumentException(id);
    }

    /** Breite Geräte: Symbole mit Namen. Schmalere: nur Symbole, dafür eine Zeile. Hochformat am Handy: zwei Zeilen. */
    void layout(float w, float h, float d, float density) {
        float gap = 0.2f, total = gap * (groups.length - 1);
        for (Btn[] g : groups) for (Btn b : g) total += b.units;
        float pad = 6 * d, one = (w - 2 * pad) / total, rh;
        labels = one >= 43 * density;
        List<List<Btn[]>> rows = new ArrayList<>();
        if (one >= 29 * density) {
            cell = Math.min(one, labels ? 78 * d : 46 * density);
            rh = labels ? cell * 0.8f : Math.max(cell, 38 * density);
            rows.add(java.util.Arrays.asList(groups));
        } else {
            cell = Math.min(44 * density, (w - 2 * pad) / 11.95f);
            rh = Math.max(cell, 38 * density);
            float max = (w - 2 * pad) / cell, used = 1e9f;
            for (Btn[] g : groups) {
                float gu = 0;
                for (Btn b : g) gu += b.units;
                if (used + gap + gu > max) {
                    rows.add(new ArrayList<Btn[]>());
                    used = -gap;
                }
                rows.get(rows.size() - 1).add(g);
                used += gap + gu;
            }
        }
        float y = h - rows.size() * rh - pad * 0.5f;
        barTop = y - pad * 0.5f;
        bar.set(0, barTop, w, h);
        for (List<Btn[]> row : rows) {
            float rw = gap * (row.size() - 1);
            for (Btn[] g : row) for (Btn b : g) rw += b.units;
            float x = (w - rw * cell) / 2;
            for (Btn[] g : row) {
                for (Btn b : g) {
                    b.r.set(x, y, x + b.units * cell, y + rh);
                    x += b.units * cell;
                }
                x += gap * cell;
            }
            y += rh;
        }
        float k = labels ? Math.max(cell * 0.56f, 36 * density) : 36 * density, m = 8 * d;
        k = Math.min(k, (w - 3 * m) / 10.2f);
        float x = m;
        for (Btn b : pages) {
            b.r.set(x, m, x + b.units * k, m + k);
            x = b.r.right;
        }
        left.set(m, m, x, m + k);
        x = w - m;
        for (int i = view.length - 1; i >= 0; i--) {
            view[i].r.set(x - view[i].units * k, m, x, m + k);
            x = view[i].r.left;
        }
        right.set(x, m, w - m, m + k);

        float t = Math.min(labels ? cell * 1.35f : 84 * density, (w - 6 * m) / 3), g = t * 0.12f;
        headSize = t * 0.155f;
        float pw = 3 * t + 4 * g, row = t * 0.36f, ph = 1.44f * t + 5 * g + headSize * 1.5f + 2 * row;
        RectF a = get("paper").r;
        float px = Math.max(m, Math.min(w - m - pw, a.centerX() - pw / 2)), py = barTop - m - ph;
        sheet.set(px, py, px + pw, py + ph);
        for (int i = 0; i < 6; i++) {
            float l = px + g + (i % 3) * (t + g), o = py + g + headSize * 1.5f + (i / 3) * (0.72f * t + g);
            papers[i].r.set(l, o, l + t, o + 0.72f * t);
        }
        float v = Math.min(labels ? cell : 58 * density, (w - 5 * m) / 5), f = v * 0.14f, sw = 5 * v + 6 * f;
        float vx = Math.max(m, Math.min(w - m - sw, get("size").r.centerX() - sw / 2)), vy = barTop - m - v - 2 * f;
        if (sw > w - 2 * m) vx = (w - sw) / 2;
        penSheet.set(vx, vy, vx + sw, vy + v + 2 * f);
        for (int i = 0; i < 5; i++) {
            float l = vx + f + i * (v + f);
            pens[i].r.set(l, vy + f, l + v, vy + f + v);
        }
        for (int i = 0; i < 4; i++) {
            float o = py + ph - (2 - i / 2) * (row + g), l = px + pw - g - (2 - i % 2) * (row * 1.35f + g * 0.6f) + g * 0.6f;
            scales[i].r.set(l, o, l + row * 1.35f, o + row);
        }
    }

    /** Taste unter dem Finger; "" = Leiste ohne Taste; null = Zeichenfläche. */
    Btn at(float x, float y) {
        for (Btn b : all) if (b.r.contains(x, y)) return b;
        return null;
    }

    boolean onPanel(float x, float y) {
        return panel && sheet.contains(x, y) || penPanel && penSheet.contains(x, y);
    }

    Btn panelAt(float x, float y) {
        if (penPanel) {
            for (Btn b : pens) if (b.r.contains(x, y)) return b;
            return null;
        }
        for (Btn b : papers) if (b.r.contains(x, y)) return b;
        for (Btn b : scales) if (b.r.contains(x, y)) return b;
        return null;
    }

    /** Zeigt jede Stärke so breit, wie sie auf dem Blatt wird. */
    void drawPens(Canvas c, Paint p, Btn down, int color, float[] px) {
        p.setPathEffect(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(BAR);
        float q = penSheet.height() * 0.13f;
        c.drawRoundRect(penSheet, q, q, p);
        for (int i = 0; i < 5; i++) {
            RectF r = pens[i].r;
            float e = r.width() * 0.05f;
            p.setStyle(Paint.Style.FILL);
            if (i == size || pens[i] == down) {
                p.setColor(i == size ? ON : 0xFF6F9484);
                c.drawRoundRect(new RectF(r.left - e, r.top - e, r.right + e, r.bottom + e), q, q, p);
            }
            p.setColor(0xFFFFFFFF);
            c.drawRoundRect(r, q * 0.7f, q * 0.7f, p);
            float s = Math.min(px[i], r.width() * 0.5f), x = r.width() * 0.32f, y = r.height() * 0.2f;
            Path a = new Path();
            a.moveTo(r.centerX() - x + s / 4, r.centerY() + y);
            a.quadTo(r.centerX() - x * 0.4f, r.centerY() - y * 1.8f, r.centerX(), r.centerY());
            a.quadTo(r.centerX() + x * 0.4f, r.centerY() + y * 1.8f, r.centerX() + x - s / 4, r.centerY() - y);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeWidth(s);
            p.setColor(color);
            c.drawPath(a, p);
        }
    }

    void drawPanel(Canvas c, Paint p, Btn down, boolean axes, String sx, String sy) {
        p.setPathEffect(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(BAR);
        float q = headSize;
        c.drawRoundRect(sheet, q, q, p);
        for (int i = 0; i < 4; i++) {
            RectF r = scales[i].r;
            int col = axes ? INK : 0x66F2F6F0;
            p.setStyle(Paint.Style.FILL);
            p.setColor(scales[i] == down ? 0xFF6F9484 : 0xFF35584A);
            c.drawRoundRect(r, q * 0.5f, q * 0.5f, p);
            p.setColor(col);
            if (i % 2 == 0) {
                p.setTextAlign(Paint.Align.LEFT);
                p.setTextSize(headSize);
                c.drawText(i == 0 ? sx : sy, papers[0].r.left, r.centerY() + headSize * 0.36f, p);
            }
            float s = r.height() * 0.24f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(r.height() * 0.08f);
            c.drawLine(r.centerX() - s, r.centerY(), r.centerX() + s, r.centerY(), p);
            if (i % 2 == 1) c.drawLine(r.centerX(), r.centerY() - s, r.centerX(), r.centerY() + s, p);
        }
        p.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < 6; i++) {
            Btn b = papers[i];
            RectF r = b.r;
            float h = r.height(), k = h / 8, cx = r.centerX(), cy = r.centerY();
            p.setStyle(Paint.Style.FILL);
            if (i < 3) {
                p.setTextSize(headSize);
                p.setColor(INK);
                c.drawText(HEAD[i], cx, r.top - headSize * 0.55f, p);
            }
            float e = b.on || b == down ? k * 0.55f : 0;
            if (e > 0) {
                p.setColor(b.on ? ON : 0xFF6F9484);
                c.drawRoundRect(new RectF(r.left - e, r.top - e, r.right + e, r.bottom + e), k, k, p);
            }
            p.setColor(0xFFFFFFFF);
            c.drawRoundRect(r, k * 0.6f, k * 0.6f, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.BUTT);
            if (i < 3) {
                p.setStrokeWidth(Math.max(1, k * 0.09f));
                p.setColor(0xFFA9C4D6);
                for (float x = cx - 5 * k; x <= cx + 5.01f * k; x += k) if (x > r.left && x < r.right) c.drawLine(x, r.top, x, r.bottom, p);
                for (float y = cy - 3 * k; y <= cy + 3.01f * k; y += k) c.drawLine(r.left, y, r.right, y, p);
            }
            if (i % 3 == 0) continue;
            boolean one = i % 3 == 1;
            float ax = one ? cx - 4 * k : cx, ay = one ? cy + 2 * k : cy, s = k * 0.55f;
            Path a = new Path();
            a.moveTo(one ? ax : r.left + s, ay);
            a.lineTo(r.right - s, ay);
            a.moveTo(r.right - 2 * s, ay - s * 0.8f);
            a.lineTo(r.right - s, ay);
            a.lineTo(r.right - 2 * s, ay + s * 0.8f);
            a.moveTo(ax, one ? ay : r.bottom - s);
            a.lineTo(ax, r.top + s);
            a.moveTo(ax - s * 0.8f, r.top + 2 * s);
            a.lineTo(ax, r.top + s);
            a.lineTo(ax + s * 0.8f, r.top + 2 * s);
            p.setStrokeWidth(k * 0.24f);
            p.setColor(DARK);
            c.drawPath(a, p);
        }
    }

    boolean covers(float x, float y) {
        return bar.contains(x, y) || left.contains(x, y) || right.contains(x, y);
    }

    void draw(Canvas c, Paint p, int[] colors, String page, String zoom, Btn down) {
        p.setPathEffect(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(BAR);
        c.drawRect(bar.left, bar.top, bar.right, bar.bottom, p);
        float q = left.height() * 0.24f;
        c.drawRoundRect(left, q, q, p);
        c.drawRoundRect(right, q, q, p);
        for (Btn b : all) {
            boolean small = !labels || b.label.isEmpty();
            float w = b.r.width(), h = b.r.height(), cx = b.r.centerX();
            if (b.id.length() == 2 && b.id.charAt(0) == 'c') {
                int i = b.id.charAt(1) - '0';
                float cy = b.r.centerY(), r = cell * (labels ? 0.21f : 0.25f);
                p.setStyle(Paint.Style.FILL);
                if (b.on) {
                    p.setColor(ON);
                    c.drawCircle(cx, cy, r * 1.42f, p);
                    p.setColor(BAR);
                    c.drawCircle(cx, cy, r * 1.2f, p);
                }
                p.setColor(0xFFFFFFFF);
                c.drawCircle(cx, cy, r, p);
                p.setColor(colors[i]);
                c.drawCircle(cx, cy, r * 0.86f, p);
                continue;
            }
            if (b.on || b == down) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(b.on ? ON : 0xFF35584A);
                float m = h * 0.05f;
                c.drawRoundRect(new RectF(b.r.left + m, b.r.top + m, b.r.right - m, b.r.bottom - m), h * 0.14f, h * 0.14f, p);
            }
            int col = b.on ? DARK : b.off ? 0x66F2F6F0 : INK;
            p.setStyle(Paint.Style.FILL);
            p.setTextAlign(Paint.Align.CENTER);
            p.setColor(col);
            if (b.id.equals("page") || b.id.equals("zoom") || b.id.equals("menu")) {
                p.setTextSize(h * 0.36f);
                c.drawText(b.id.equals("page") ? page : b.id.equals("zoom") ? zoom : "Menü", cx, b.r.centerY() + h * 0.13f, p);
                continue;
            }
            float s = small ? Math.min(w, h) * 0.58f : cell * 0.4f;
            float top = small ? b.r.top + (h - s) / 2 : b.r.top + cell * 0.09f;
            if (b.id.equals("size")) {
                p.setColor(col);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeWidth(ICON[size] * s / 24);
                c.drawLine(cx - s * 0.32f, top + s * 0.72f, cx + s * 0.32f, top + s * 0.28f, p);
            } else {
                icon(c, p, b.id, cx - s / 2, top, s / 24, col);
            }
            if (!small) {
                p.setStyle(Paint.Style.FILL);
                p.setTextSize(cell * 0.178f);
                float fit = w * 0.9f / p.measureText(b.label);
                if (fit < 1) p.setTextSize(cell * 0.178f * fit);
                c.drawText(b.label, cx, b.r.top + cell * 0.68f, p);
            }
        }
    }

    /** Symbole auf einem 24er-Raster. M/L/Z = Pfad, C = Kreis (x y r), A = Bogen (x y r Start Winkel). */
    private static String data(String id) {
        switch (id) {
            case "pen": return "M4 20 L5 15 L16 4 L20 8 L9 19 Z M13 7 L17 11";
            case "line": return "M6 18 L18 6 C4.5 19.5 2 C19.5 4.5 2";
            case "dot": return "M6 10 L14 18 M14 10 L6 18 M16 9 L18.5 2.5 L21 9 M17 7 L20 7";
            case "angle": return "M21 19.5 L3 19.5 L14.5 4 A3 19.5 9.5 -53 53";
            case "erase": return "M9 20 L3.5 14.5 L14 4 L20.5 10.5 L11 20 Z M8.5 9.5 L15 16 M9 20 L21 20";
            case "hand": return "M12 2.5 L12 21.5 M2.5 12 L21.5 12 M9.5 5 L12 2.5 L14.5 5 M9.5 19 L12 21.5 L14.5 19 M5 9.5 L2.5 12 L5 14.5 M19 9.5 L21.5 12 L19 14.5";
            case "dash": return "M2.5 12 L7 12 M10 12 L14.5 12 M17.5 12 L22 12";
            case "geo": return "M1.5 18 L22.5 18 L12 7 Z A12 18 5 180 180 M12 18 L12 15.5";
            case "ruler": return "M2 8 L22 8 L22 16.5 L2 16.5 Z M6 8 L6 11 M10 8 L10 12.5 M14 8 L14 11 M18 8 L18 12.5";
            case "zirkel": return "M12 2 L12 5 C12 7 2 M11 8.8 L6 21 M13 8.8 L18 21 A12 7 9.5 58 64";
            case "measure": return "M3 7 L3 17 M21 7 L21 17 M3 12 L21 12 M6.5 9 L3 12 L6.5 15 M17.5 9 L21 12 L17.5 15";
            case "snap": return "M5 4 L5 12 M10 4 L10 12 A12 12 7 0 180 A12 12 2 0 180 M14 12 L14 4 L19 4 L19 12 M5 4 L10 4 M5 8 L10 8 M14 8 L19 8";
            case "paper": return "M4 4 L20 4 L20 20 L4 20 Z M4 9.3 L20 9.3 M4 14.6 L20 14.6 M9.3 4 L9.3 20 M14.6 4 L14.6 20";
            case "undo": return "M8 4 L3.5 8.5 L8 13 M3.5 8.5 L14 8.5 A14 14 5.5 -90 180 M14 19.5 L7 19.5";
            case "redo": return "M16 4 L20.5 8.5 L16 13 M20.5 8.5 L10 8.5 A10 14 5.5 270 -180 M10 19.5 L17 19.5";
            case "clear": return "M4 6.5 L20 6.5 M9 6.5 L9 3.5 L15 3.5 L15 6.5 M6 6.5 L7 21 L17 21 L18 6.5 M10 10.5 L10 17 M14 10.5 L14 17";
            case "ok": return "M4 12.5 L10 18.5 L20.5 6";
            case "prev": return "M15 5 L8 12 L15 19";
            case "next": return "M9 5 L16 12 L9 19";
            case "new": case "in": return "M12 4 L12 20 M4 12 L20 12";
            case "out": return "M4 12 L20 12";
            default: return "";
        }
    }

    static void icon(Canvas c, Paint p, String id, float x, float y, float k, int col) {
        p.setColor(col);
        Path q = new Path();
        String[] t = data(id).split(" ");
        for (int i = 0; i < t.length; ) {
            if (t[i].isEmpty()) return;
            char o = t[i].charAt(0);
            if (o == 'Z') {
                q.close();
                i++;
                continue;
            }
            float a = x + Float.parseFloat(t[i].substring(1)) * k, b = y + Float.parseFloat(t[i + 1]) * k;
            i += 2;
            if (o == 'M') q.moveTo(a, b);
            else if (o == 'L') q.lineTo(a, b);
            else {
                float r = Float.parseFloat(t[i++]) * k;
                if (o == 'C') q.addCircle(a, b, r, Path.Direction.CW);
                else {
                    q.addArc(new RectF(a - r, b - r, a + r, b + r), Float.parseFloat(t[i]), Float.parseFloat(t[i + 1]));
                    i += 2;
                }
            }
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(1.7f * k);
        c.drawPath(q, p);
    }
}
