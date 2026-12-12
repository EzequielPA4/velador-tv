package io.github.ezequielpa4.ambienttv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Galería local copiada al dispositivo por ADB (sin Internet):
 *   files/art/*.jpg + files/art/index.json  → salvapantallas (1920×1080)
 *   files/bg/*.jpg                           → fondo desenfocado del launcher (480×270)
 */
final class Gallery {

    static final class Item {
        final File file;
        final String title, artist, year, source, category;

        Item(File file, String title, String artist, String year, String source, String category) {
            this.file = file;
            this.title = title;
            this.artist = artist;
            this.year = year;
            this.source = source;
            this.category = category;
        }
    }

    private Gallery() {
    }

    private static File dir(Context ctx, String name) {
        File base = ctx.getExternalFilesDir(null);
        return base == null ? null : new File(base, name);
    }

    /** Obras con su ficha, en orden aleatorio. */
    static List<Item> artworks(Context ctx) {
        List<Item> out = new ArrayList<>();
        File art = dir(ctx, "art");
        if (art == null || !art.isDirectory()) return out;
        Map<String, JSONObject> meta = new HashMap<>();
        try {
            File idx = new File(art, "index.json");
            if (idx.isFile()) {
                JSONArray a = new JSONArray(new String(Files.readAllBytes(idx.toPath()), StandardCharsets.UTF_8));
                for (int i = 0; i < a.length(); i++) {
                    JSONObject o = a.getJSONObject(i);
                    meta.put(o.optString("file"), o);
                }
            }
        } catch (Exception ignored) {
        }
        File[] files = art.listFiles((d, n) -> n.toLowerCase().endsWith(".jpg"));
        if (files == null) return out;
        for (File f : files) {
            JSONObject o = meta.get(f.getName());
            out.add(new Item(f,
                    o == null ? "" : o.optString("title"),
                    o == null ? "" : o.optString("artist"),
                    o == null ? "" : o.optString("year"),
                    o == null ? "" : o.optString("source"),
                    o == null ? "arte" : o.optString("category", "NASA".equals(o.optString("source")) ? "espacio" : "arte")));
        }
        Collections.shuffle(out);
        return out;
    }

    /** Fondo del launcher: cambia cada hora, recorriendo la galería. */
    static Bitmap backdropForNow(Context ctx) {
        File bg = dir(ctx, "bg");
        if (bg == null) return null;
        File[] files = bg.listFiles((d, n) -> n.toLowerCase().endsWith(".jpg"));
        if (files == null || files.length == 0) return null;
        java.util.Arrays.sort(files);
        long hour = System.currentTimeMillis() / 3_600_000L;
        File f = files[(int) (hour % files.length)];
        return BitmapFactory.decodeFile(f.getAbsolutePath());
    }

    /** Obra para el fondo del launcher: cambia cada hora, recorriendo la galería en orden fijo. */
    static Item backdropItemForNow(Context ctx) {
        List<Item> all = artworks(ctx);
        if (all.isEmpty()) return null;
        Collections.sort(all, (a, b) -> a.file.getName().compareTo(b.file.getName()));
        long hour = System.currentTimeMillis() / 3_600_000L;
        // Salto primo para que dos horas seguidas no muestren obras parecidas (mismo museo/serie).
        return all.get((int) ((hour * 37) % all.size()));
    }

    /** Decodifica en RGB_565 (mitad de memoria): para el fondo del launcher basta. */
    static Bitmap decodeBackdrop(File f, int w, int h) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getAbsolutePath(), o);
        int sample = 1;
        while (o.outWidth / (sample * 2) >= w && o.outHeight / (sample * 2) >= h) sample *= 2;
        o = new BitmapFactory.Options();
        o.inSampleSize = sample;
        o.inPreferredConfig = Bitmap.Config.RGB_565;
        return BitmapFactory.decodeFile(f.getAbsolutePath(), o);
    }

    /** Orden de las colecciones en el salvapantallas: una de cada una, por turnos. */
    private static final String[] ORDER = {"arte", "argentina", "espacio", "tecnologia", "naturaleza",
            "aviacion", "ciudades", "submarino", "arquitectura", "ciencia"};

    /**
     * Lista de reproducción del salvapantallas: alterna colecciones (arte, Argentina, espacio, informática…)
     * y no repite ninguna imagen hasta haber mostrado TODAS. El orden sale de una semilla guardada, así que
     * es el mismo tras apagar y prender: se retoma desde la imagen siguiente a la última vista.
     */
    static List<Item> playlist(Context ctx, long seed) {
        List<Item> all = artworks(ctx);
        Map<String, List<Item>> byCat = new HashMap<>();
        for (Item it : all) {
            List<Item> l = byCat.get(it.category);
            if (l == null) byCat.put(it.category, l = new ArrayList<>());
            l.add(it);
        }
        List<String> cats = new ArrayList<>(java.util.Arrays.asList(ORDER));
        List<String> extra = new ArrayList<>(byCat.keySet());
        Collections.sort(extra);
        for (String c : extra) if (!cats.contains(c)) cats.add(c);
        List<List<Item>> queues = new ArrayList<>();
        for (String c : cats) {
            List<Item> l = byCat.get(c);
            if (l == null || l.isEmpty()) continue;
            Collections.sort(l, (a, b) -> a.file.getName().compareTo(b.file.getName()));
            Collections.shuffle(l, new java.util.Random(seed * 31 + c.hashCode()));
            queues.add(l);
        }
        List<Item> out = new ArrayList<>(all.size());
        for (int round = 0; out.size() < all.size(); round++) {
            for (List<Item> q : queues) if (round < q.size()) out.add(q.get(round));
        }
        return out;
    }

    /** Decodifica una obra al tamaño de la pantalla, sin pasarse de memoria. */
    static Bitmap decodeForScreen(File f, int w, int h) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getAbsolutePath(), o);
        int sample = 1;
        while (o.outWidth / (sample * 2) >= w && o.outHeight / (sample * 2) >= h) sample *= 2;
        o = new BitmapFactory.Options();
        o.inSampleSize = sample;
        return BitmapFactory.decodeFile(f.getAbsolutePath(), o);
    }
}
