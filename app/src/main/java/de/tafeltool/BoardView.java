package de.tafeltool;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/** Verbindet die Tafel mit Android: Berührungen hinein, Bild heraus. */
final class BoardView extends View implements Board.Host {
    interface Listener {
        void onChanged();

        void onMenu();

        /** Eingefügtes Bild oder null, wenn die Datei fehlt. */
        Bitmap picture(String id);
    }

    final Board board = new Board(this);
    private final Listener listener;
    private final Paint soft = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);

    BoardView(Context c, Listener l) {
        super(c);
        listener = l;
        setContentDescription("Zeichentafel mit Geodreieck, Lineal und Zirkel");
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        board.size(w, h, getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDraw(Canvas c) {
        if (board.u > 0) board.draw(c, true);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int i = e.getActionIndex();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                board.cancel();
                // weiter wie bei zusätzlichem Finger
            case MotionEvent.ACTION_POINTER_DOWN:
                board.down(e.getPointerId(i), e.getX(i), e.getY(i), e.getToolType(i) == MotionEvent.TOOL_TYPE_ERASER, e.getTouchMajor(i), kind(e, i));
                return true;
            case MotionEvent.ACTION_MOVE:
                for (int h = 0; h < e.getHistorySize(); h++)
                    for (int k = 0; k < e.getPointerCount(); k++)
                        board.move(e.getPointerId(k), e.getHistoricalX(k, h), e.getHistoricalY(k, h));
                for (int k = 0; k < e.getPointerCount(); k++)
                    board.move(e.getPointerId(k), e.getX(k), e.getY(k), e.getTouchMajor(k));
                return true;
            case MotionEvent.ACTION_UP:
                performClick();
                lift(e, i);
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                lift(e, i);
                return true;
            case MotionEvent.ACTION_CANCEL:
                board.cancel();
                return true;
            default:
                return super.onTouchEvent(e);
        }
    }

    private void lift(MotionEvent e, int i) {
        if (canceled(e)) board.drop(e.getPointerId(i));
        else board.up(e.getPointerId(i));
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    @Override
    public void redraw() {
        postInvalidateOnAnimation();
    }

    @Override
    public void redrawLater(long ms) {
        postInvalidateDelayed(ms);
    }

    @Override
    public void changed() {
        listener.onChanged();
    }

    @Override
    public void menu() {
        listener.onMenu();
    }

    @Override
    public void image(Canvas c, String id, RectF r) {
        Bitmap b = listener.picture(id);
        if (b != null) {
            c.drawBitmap(b, null, r, soft);
            return;
        }
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        q.setColor(0xFFE3E7EA);
        c.drawRect(r.left, r.top, r.right, r.bottom, q);
        q.setColor(0xFF5B666D);
        q.setTextAlign(Paint.Align.CENTER);
        q.setTextSize(Math.min(r.height() / 4, r.width() / 9));
        c.drawText("Bild fehlt", r.centerX(), r.centerY(), q);
    }

    private static int kind(MotionEvent e, int i) {
        int t = e.getToolType(i);
        if (t == 5) return Board.PALM; // TOOL_TYPE_PALM, von manchen Geräten gemeldet
        return t == MotionEvent.TOOL_TYPE_STYLUS || t == MotionEvent.TOOL_TYPE_ERASER ? Board.STYLUS : Board.FINGER;
    }

    /** Hat Android die Berührung nachträglich verworfen (FLAG_CANCELED, ab Android 13)? */
    private static boolean canceled(MotionEvent e) {
        return (e.getFlags() & 0x20) != 0;
    }

    @Override
    public long now() {
        return SystemClock.uptimeMillis();
    }
}
