package de.tafeltool;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** Benannte Tafelbilder und eingefügte Bilder im privaten Speicher der App. */
final class Library {
    private static final String END = ".txt";
    private final File boards, current;
    final File images;

    Library(File root) {
        boards = new File(root, "tafeln");
        images = new File(root, "bilder");
        current = new File(root, "tafel.txt");
        boards.mkdirs();
        images.mkdirs();
    }

    /** Name ohne Zeilenumbrüche und so gekürzt, dass er als Dateiname passt. */
    static String clean(String name) {
        String s = name.replaceAll("\\s+", " ").trim();
        while (s.length() > 60 || encode(s).length() > 200) s = s.substring(0, s.offsetByCodePoints(s.length(), -1)).trim();
        return s;
    }

    private static String encode(String s) {
        try {
            // * und . sind in Dateinamen heikel, URLEncoder lässt sie stehen
            return URLEncoder.encode(s, "UTF-8").replace("*", "%2A").replace(".", "%2E");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private File file(String name) {
        return new File(boards, encode(name) + END);
    }

    /** Zuletzt bearbeitete zuerst. */
    List<String> names() {
        File[] f = boards.listFiles();
        List<String> out = new ArrayList<>();
        if (f == null) return out;
        Arrays.sort(f, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return Long.compare(b.lastModified(), a.lastModified());
            }
        });
        for (File x : f) {
            String n = x.getName();
            if (!n.endsWith(END)) continue;
            try {
                out.add(URLDecoder.decode(n.substring(0, n.length() - END.length()), "UTF-8"));
            } catch (IOException | IllegalArgumentException ignored) {
                // fremde Datei
            }
        }
        return out;
    }

    boolean has(String name) {
        return file(name).exists();
    }

    /** Hängt bei Bedarf eine Nummer an. */
    String unique(String name) {
        String s = clean(name);
        for (int i = 2; has(s); i++) s = clean(name) + " (" + i + ")";
        return s;
    }

    void save(String name, String text) throws IOException {
        write(file(name), text);
    }

    String open(String name) throws IOException {
        return read(file(name));
    }

    boolean delete(String name) {
        return file(name).delete();
    }

    void saveCurrent(String text) throws IOException {
        write(current, text);
    }

    /** Zuletzt offenes Tafelbild oder null. */
    String openCurrent() throws IOException {
        return current.exists() ? read(current) : null;
    }

    /** Eingefügte Bilder löschen, die in keinem Tafelbild mehr vorkommen. */
    void tidy(long now) throws IOException {
        StringBuilder all = new StringBuilder();
        String c = openCurrent();
        if (c != null) all.append(c);
        File[] f = boards.listFiles(), p = images.listFiles();
        if (f == null || p == null) return;
        for (File x : f) all.append(read(x));
        for (File x : p)
            if (now - x.lastModified() > 86400000L && all.indexOf(" " + x.getName() + " ") < 0) x.delete();
    }

    private static String read(File f) throws IOException {
        try (InputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
            return new String(b.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    /** Erst in eine Nebendatei schreiben, dann umbenennen: Ein Absturz kostet nie das alte Tafelbild. */
    private static void write(File f, String text) throws IOException {
        File tmp = new File(f.getPath() + ".neu");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
            out.getFD().sync();
        }
        if (!tmp.renameTo(f)) throw new IOException("Umbenennen fehlgeschlagen: " + f.getName());
    }
}
