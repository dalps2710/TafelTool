package de.tafeltool;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ContentValues;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.graphics.pdf.PdfRenderer;
import android.media.ExifInterface;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;
import android.text.InputType;
import android.util.Log;
import android.util.LruCache;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class MainActivity extends Activity implements BoardView.Listener {
    private static final String TAG = "TafelTool";
    private static final int PICK = 7, LONG_SIDE = 2200;

    /** Schreibt eine Datei; getrennt, damit Bild und PDF denselben Weg nehmen. */
    private interface Writer {
        void write(OutputStream out) throws IOException;
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable store = new Runnable() {
        @Override
        public void run() {
            store();
        }
    };
    private final LruCache<String, Bitmap> pictures = new LruCache<>(8);
    private Library library;
    private BoardView view;
    private Runnable afterPermission;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        library = new Library(getFilesDir());
        view = new BoardView(this, this);
        try {
            library.tidy(System.currentTimeMillis());
            String text = library.openCurrent();
            if (text != null) view.board.load(text);
        } catch (IOException e) {
            Log.w(TAG, "Tafelbild nicht lesbar", e);
        }
        setContentView(view);
    }

    @Override
    @SuppressWarnings("deprecation") // läuft so auf allen Versionen ab Android 5
    public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus)
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    @Override
    protected void onPause() {
        super.onPause();
        store();
    }

    /** Sichert den aktuellen Stand und, falls benannt, auch das Tafelbild in der Sammlung. */
    private boolean store() {
        handler.removeCallbacks(store);
        try {
            String text = view.board.save();
            library.saveCurrent(text);
            if (!view.board.title.isEmpty()) library.save(view.board.title, text);
            return true;
        } catch (IOException e) {
            Log.w(TAG, "Tafelbild nicht gespeichert", e);
            view.board.message("Das Tafelbild konnte nicht gespeichert werden. Ist der Speicher voll?");
            return false;
        }
    }

    @Override
    public void onChanged() {
        handler.removeCallbacks(store);
        handler.postDelayed(store, 1500);
    }

    // ================================================================ Menü

    @Override
    public void onMenu() {
        final Board b = view.board;
        String[] items = {
                "Neues Tafelbild",
                "Tafelbild öffnen …",
                b.title.isEmpty() ? "Tafelbild benennen …" : "Tafelbild umbenennen …",
                "Tafelbilder löschen …",
                "Bild oder PDF einfügen …",
                "Diese Seite als Bild sichern",
                "Alle Seiten als PDF sichern",
                b.palm ? "Handballenschutz ausschalten" : "Handballenschutz einschalten"};
        new AlertDialog.Builder(this)
                .setTitle(b.title.isEmpty() ? "Tafelbild ohne Namen" : b.title)
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface x, int i) {
                        choose(i);
                    }
                })
                .setNegativeButton("Schließen", null)
                .show();
    }

    private void choose(int i) {
        Board b = view.board;
        switch (i) {
            case 0:
                if (!keep()) return;
                b.fresh();
                store();
                b.message("Neues Tafelbild");
                break;
            case 1:
                open();
                break;
            case 2:
                rename();
                break;
            case 3:
                remove();
                break;
            case 4:
                pick();
                break;
            case 5:
                permitted(new Runnable() {
                    @Override
                    public void run() {
                        picture();
                    }
                });
                break;
            case 6:
                permitted(new Runnable() {
                    @Override
                    public void run() {
                        pdf();
                    }
                });
                break;
            default:
                b.palm = !b.palm;
                b.message(b.palm ? "Handballenschutz an: Es zeichnet immer nur eine Berührung."
                        : "Handballenschutz aus: Mehrere können gleichzeitig zeichnen.");
                onChanged();
        }
    }

    /** Vor dem Wechsel sichern; ein unbenanntes Tafelbild bekommt einen Namen, damit nichts verloren geht. */
    private boolean keep() {
        Board b = view.board;
        if (b.title.isEmpty() && !b.blank())
            b.title = library.unique("Tafelbild " + new SimpleDateFormat("d.M.yyyy HH-mm", Locale.GERMANY).format(new Date()));
        return store();
    }

    private void open() {
        final List<String> names = library.names();
        if (names.isEmpty()) {
            view.board.message("Noch keine Tafelbilder. Geben Sie dem aktuellen im Menü einen Namen.");
            return;
        }
        new AlertDialog.Builder(this).setTitle("Tafelbild öffnen")
                .setItems(names.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface x, int i) {
                        String n = names.get(i);
                        if (n.equals(view.board.title) || !keep()) return;
                        try {
                            boolean palm = view.board.palm; // gelten für das Gerät, nicht für das Tafelbild
                            int size = view.board.ui.size;
                            view.board.load(library.open(n));
                            view.board.palm = palm;
                            view.board.ui.size = size;
                            view.board.title = n;
                            store();
                            view.board.message(n);
                        } catch (IOException e) {
                            Log.w(TAG, "Tafelbild nicht lesbar", e);
                            view.board.message("„" + n + "“ lässt sich nicht öffnen.");
                        }
                    }
                })
                .setNegativeButton("Abbrechen", null).show();
    }

    private void rename() {
        final EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        field.setHint("z. B. 8b Umkreis");
        field.setText(view.board.title);
        field.setSelectAllOnFocus(true);
        FrameLayout box = new FrameLayout(this);
        int m = Math.round(22 * getResources().getDisplayMetrics().density);
        box.setPadding(m, m / 2, m, 0);
        box.addView(field);
        AlertDialog q = new AlertDialog.Builder(this).setTitle("Name des Tafelbilds").setView(box)
                .setPositiveButton("Speichern", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface x, int i) {
                        rename(Library.clean(field.getText().toString()));
                    }
                })
                .setNegativeButton("Abbrechen", null).create();
        if (q.getWindow() != null) q.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        q.show();
        field.requestFocus();
    }

    private void rename(String name) {
        Board b = view.board;
        String old = b.title;
        if (name.isEmpty() || name.equals(old)) return;
        if (library.has(name)) {
            b.message("„" + name + "“ gibt es schon. Bitte einen anderen Namen wählen.");
            return;
        }
        b.title = name;
        if (!store()) {
            b.title = old;
            return;
        }
        if (!old.isEmpty()) library.delete(old);
        b.message("Gespeichert als „" + name + "“. Änderungen werden ab jetzt von selbst gesichert.");
    }

    private void remove() {
        final List<String> names = library.names();
        if (names.isEmpty()) {
            view.board.message("Es gibt keine benannten Tafelbilder.");
            return;
        }
        final boolean[] on = new boolean[names.size()];
        new AlertDialog.Builder(this).setTitle("Welche Tafelbilder löschen?")
                .setMultiChoiceItems(names.toArray(new String[0]), on, new DialogInterface.OnMultiChoiceClickListener() {
                    @Override
                    public void onClick(DialogInterface x, int i, boolean checked) {
                        on[i] = checked;
                    }
                })
                .setPositiveButton("Endgültig löschen", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface x, int k) {
                        int n = 0;
                        for (int i = 0; i < on.length; i++) {
                            if (!on[i] || !library.delete(names.get(i))) continue;
                            n++;
                            // Das offene Bild bleibt auf der Tafel, nur ohne Namen
                            if (names.get(i).equals(view.board.title)) view.board.title = "";
                        }
                        store();
                        if (n > 0) view.board.message(n == 1 ? "Ein Tafelbild gelöscht." : n + " Tafelbilder gelöscht.");
                    }
                })
                .setNegativeButton("Abbrechen", null).show();
    }

    // ================================================================ Bild oder PDF einfügen

    private void pick() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "application/pdf"});
        try {
            startActivityForResult(i, PICK);
        } catch (ActivityNotFoundException e) {
            view.board.message("Auf diesem Gerät ist keine App zum Auswählen von Dateien vorhanden.");
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != PICK || result != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        view.board.message("Datei wird geladen …");
        // Kopieren und Verkleinern dauert, die Tafel soll dabei bedienbar bleiben
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final File f = new File(getCacheDir(), "einfuegen");
                    copy(uri, f);
                    if (isPdf(f)) {
                        final int n = pdfPages(f);
                        handler.post(new Runnable() {
                            @Override
                            public void run() {
                                if (n == 1) insertPdf(f, 0);
                                else askPage(f, n);
                            }
                        });
                    } else {
                        insert(photo(f));
                    }
                } catch (IOException | RuntimeException | OutOfMemoryError e) {
                    failed(e);
                }
            }
        }).start();
    }

    private void failed(final Throwable e) {
        Log.w(TAG, "Einfügen fehlgeschlagen", e);
        handler.post(new Runnable() {
            @Override
            public void run() {
                view.board.message("Diese Datei lässt sich nicht einfügen. Möglich sind Bilder und PDF ohne Kennwort.");
            }
        });
    }

    private void copy(Uri uri, File to) throws IOException {
        try (InputStream in = getContentResolver().openInputStream(uri); OutputStream out = new FileOutputStream(to)) {
            if (in == null) throw new IOException("Datei nicht lesbar");
            byte[] buf = new byte[65536];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
        }
    }

    private static boolean isPdf(File f) throws IOException {
        try (InputStream in = new FileInputStream(f)) {
            return in.read() == '%' && in.read() == 'P' && in.read() == 'D' && in.read() == 'F';
        }
    }

    private static int pdfPages(File f) throws IOException {
        try (ParcelFileDescriptor d = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
             PdfRenderer r = new PdfRenderer(d)) {
            return r.getPageCount();
        }
    }

    private void askPage(final File f, int n) {
        String[] items = new String[n];
        for (int i = 0; i < n; i++) items[i] = "Seite " + (i + 1);
        new AlertDialog.Builder(this).setTitle("Welche Seite einfügen?")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface x, int i) {
                        insertPdf(f, i);
                    }
                })
                .setNegativeButton("Abbrechen", null).show();
    }

    private void insertPdf(final File f, final int page) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try (ParcelFileDescriptor d = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
                     PdfRenderer r = new PdfRenderer(d);
                     PdfRenderer.Page p = r.openPage(page)) {
                    float k = (float) LONG_SIDE / Math.max(p.getWidth(), p.getHeight());
                    Bitmap b = Bitmap.createBitmap(Math.max(1, Math.round(p.getWidth() * k)), Math.max(1, Math.round(p.getHeight() * k)), Bitmap.Config.ARGB_8888);
                    b.eraseColor(0xFFFFFFFF);
                    p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                    insert(b);
                } catch (IOException | RuntimeException | OutOfMemoryError e) {
                    failed(e);
                }
            }
        }).start();
    }

    /** Foto verkleinert und richtig herum laden. */
    @SuppressWarnings("deprecation")
    private static Bitmap photo(File f) throws IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        int side = Math.max(o.outWidth, o.outHeight);
        if (side <= 0) throw new IOException("Kein Bild");
        o.inJustDecodeBounds = false;
        o.inSampleSize = 1;
        while (side / (o.inSampleSize * 2) >= LONG_SIDE) o.inSampleSize *= 2;
        Bitmap b = BitmapFactory.decodeFile(f.getPath(), o);
        if (b == null) throw new IOException("Kein Bild");
        int turn = 0;
        try {
            switch (new ExifInterface(f.getPath()).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
                case ExifInterface.ORIENTATION_ROTATE_90:
                    turn = 90;
                    break;
                case ExifInterface.ORIENTATION_ROTATE_180:
                    turn = 180;
                    break;
                case ExifInterface.ORIENTATION_ROTATE_270:
                    turn = 270;
                    break;
                default:
            }
        } catch (IOException ignored) {
            // Bild ohne Angaben zur Ausrichtung
        }
        float k = Math.min(1, (float) LONG_SIDE / Math.max(b.getWidth(), b.getHeight()));
        boolean side90 = turn % 180 != 0;
        int w = Math.max(1, Math.round((side90 ? b.getHeight() : b.getWidth()) * k)), h = Math.max(1, Math.round((side90 ? b.getWidth() : b.getHeight()) * k));
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        c.drawColor(0xFFFFFFFF); // durchsichtige Stellen werden weiß
        Matrix m = new Matrix();
        m.postTranslate(-b.getWidth() / 2f, -b.getHeight() / 2f);
        m.postScale(k, k);
        m.postRotate(turn);
        m.postTranslate(w / 2f, h / 2f);
        c.drawBitmap(b, m, new Paint(Paint.FILTER_BITMAP_FLAG));
        b.recycle();
        return out;
    }

    private void insert(Bitmap b) throws IOException {
        final String id = "b" + System.currentTimeMillis() + ".jpg";
        final int w = b.getWidth(), h = b.getHeight();
        try (OutputStream out = new FileOutputStream(new File(library.images, id))) {
            if (!b.compress(Bitmap.CompressFormat.JPEG, 90, out)) throw new IOException("Schreiben fehlgeschlagen");
        }
        b.recycle();
        handler.post(new Runnable() {
            @Override
            public void run() {
                view.board.addImage(id, w, h);
            }
        });
    }

    @Override
    public Bitmap picture(String id) {
        Bitmap b = pictures.get(id);
        if (b == null) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inPreferredConfig = Bitmap.Config.RGB_565; // halber Speicher, für Arbeitsblätter genug
            try {
                b = BitmapFactory.decodeFile(new File(library.images, id).getPath(), o);
            } catch (OutOfMemoryError e) {
                Log.w(TAG, "Zu wenig Speicher für " + id);
            }
            if (b != null) pictures.put(id, b);
        }
        return b;
    }

    // ================================================================ Sichern als Bild und PDF

    private void permitted(Runnable r) {
        if (Build.VERSION.SDK_INT >= 23 && Build.VERSION.SDK_INT < 29
                && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            afterPermission = r;
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 1);
            return;
        }
        r.run();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            if (afterPermission != null) afterPermission.run();
        } else {
            view.board.message("Ohne Speicherrecht kann nichts gesichert werden.");
        }
        afterPermission = null;
    }

    private String stamp(String end) {
        String t = view.board.title.replaceAll("[^\\p{L}\\p{N} _-]", "").trim().replace(' ', '_');
        return (t.isEmpty() ? "Tafel" : t) + "_" + new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.ROOT).format(new Date()) + end;
    }

    private void picture() {
        if (view.getWidth() == 0) return;
        final Bitmap b = Bitmap.createBitmap(view.getWidth(), Math.round(view.board.ui.barTop), Bitmap.Config.ARGB_8888);
        view.board.draw(new Canvas(b), false);
        export(stamp(".png"), "image/png", true, new Writer() {
            @Override
            public void write(OutputStream out) throws IOException {
                if (!b.compress(Bitmap.CompressFormat.PNG, 100, out)) throw new IOException("Schreiben fehlgeschlagen");
            }
        });
        b.recycle();
    }

    /** Jede beschriebene Seite auf ein A4-Blatt quer. */
    private void pdf() {
        final Board b = view.board;
        if (b.blank()) {
            b.message("Alle Seiten sind noch leer.");
            return;
        }
        final PdfDocument doc = new PdfDocument();
        int n = 0;
        for (int i = 0; i < b.pages.size(); i++) {
            if (b.pages.get(i).cur().isEmpty()) continue;
            PdfDocument.Page p = doc.startPage(new PdfDocument.PageInfo.Builder(842, 595, ++n).create());
            b.render(p.getCanvas(), i, 842, 595);
            doc.finishPage(p);
        }
        export(stamp(".pdf"), "application/pdf", false, new Writer() {
            @Override
            public void write(OutputStream out) throws IOException {
                doc.writeTo(out);
            }
        });
        doc.close();
    }

    @SuppressWarnings("deprecation")
    private void export(String name, String type, boolean image, Writer writer) {
        String folder = image ? Environment.DIRECTORY_PICTURES : Environment.DIRECTORY_DOWNLOADS;
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues v = new ContentValues();
                v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                v.put(MediaStore.MediaColumns.MIME_TYPE, type);
                v.put(MediaStore.MediaColumns.RELATIVE_PATH, folder + "/TafelTool");
                Uri uri = getContentResolver().insert(image ? MediaStore.Images.Media.EXTERNAL_CONTENT_URI : MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                if (uri == null) throw new IOException("Ablage nicht möglich");
                try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                    if (out == null) throw new IOException("Schreiben fehlgeschlagen");
                    writer.write(out);
                }
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(folder), "TafelTool");
                if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Ordner fehlt");
                File f = new File(dir, name);
                try (OutputStream out = new FileOutputStream(f)) {
                    writer.write(out);
                }
                MediaScannerConnection.scanFile(this, new String[]{f.getPath()}, null, null);
            }
            view.board.message("Gesichert unter " + (image ? "Bilder" : "Downloads") + "/TafelTool: " + name);
        } catch (IOException | RuntimeException e) {
            Log.w(TAG, "Nicht gesichert: " + name, e);
            view.board.message("Die Datei konnte nicht gesichert werden.");
        }
    }
}
