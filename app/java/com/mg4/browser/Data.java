// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.browser;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Preferiti, cronologia e schede aperte, salvati in piccoli file JSON nella memoria dell'app. */
final class Data {
    static final class Entry {
        final String title, url;
        final long time;

        Entry(String title, String url, long time) {
            this.title = title == null || title.isEmpty() ? url : title;
            this.url = url;
            this.time = time;
        }
    }

    private static final int HISTORY_MAX = 400;

    /** Riquadri della pagina iniziale quando non ci sono ancora preferiti. */
    static final String[][] DEFAULT_SITES = {
            {"Google", "https://www.google.com/"},
            {"YouTube", "https://m.youtube.com/"},
            {"Wikipedia", "https://www.wikipedia.org/"},
            {"Google Maps", "https://www.google.com/maps"},
            {"Meteo", "https://www.meteoblue.com/"},
            {"News", "https://news.google.com/"},
    };

    private final File dir;
    final List<Entry> bookmarks = new ArrayList<>();
    final List<Entry> history = new ArrayList<>();

    Data(Context c) {
        dir = c.getFilesDir();
        read("preferiti.json", bookmarks);
        read("cronologia.json", history);
        if (bookmarks.isEmpty() && !new File(dir, "preferiti.json").exists()) {
            for (String[] s : DEFAULT_SITES) bookmarks.add(new Entry(s[0], s[1], 0));
            save("preferiti.json", bookmarks);
        }
    }

    boolean isBookmark(String url) {
        return indexOf(bookmarks, url) >= 0;
    }

    /** Aggiunge o toglie il preferito; true se adesso e' tra i preferiti. */
    boolean toggleBookmark(String title, String url) {
        int i = indexOf(bookmarks, url);
        if (i >= 0) bookmarks.remove(i);
        else bookmarks.add(new Entry(title, url, System.currentTimeMillis()));
        save("preferiti.json", bookmarks);
        return i < 0;
    }

    /** Rinomina un riquadro della pagina iniziale (stesso indirizzo, stessa posizione). */
    void renameBookmark(Entry e, String title) {
        int i = bookmarks.indexOf(e);
        if (i < 0) return;
        bookmarks.set(i, new Entry(title.trim(), e.url, e.time));
        save("preferiti.json", bookmarks);
    }

    /** Sposta un riquadro di una posizione (delta -1 a sinistra, +1 a destra). */
    void moveBookmark(Entry e, int delta) {
        int i = bookmarks.indexOf(e), j = i + delta;
        if (i < 0 || j < 0 || j >= bookmarks.size()) return;
        bookmarks.remove(i);
        bookmarks.add(j, e);
        save("preferiti.json", bookmarks);
    }

    /** Aggiunge un riquadro scritto a mano; false se l'indirizzo c'e' gia'. */
    boolean addBookmark(String title, String url) {
        if (indexOf(bookmarks, url) >= 0) return false;
        bookmarks.add(new Entry(title.trim(), url, System.currentTimeMillis()));
        save("preferiti.json", bookmarks);
        return true;
    }

    void removeBookmark(Entry e) {
        bookmarks.remove(e);
        save("preferiti.json", bookmarks);
    }

    void visit(String title, String url) {
        if (url == null || !url.startsWith("http")) return;
        int i = indexOf(history, url);
        if (i >= 0) history.remove(i);
        history.add(0, new Entry(title, url, System.currentTimeMillis()));
        while (history.size() > HISTORY_MAX) history.remove(history.size() - 1);
        save("cronologia.json", history);
    }

    void clearHistory() {
        history.clear();
        save("cronologia.json", history);
    }

    /** Suggerimenti mentre si scrive: preferiti e cronologia che contengono il testo. */
    List<Entry> suggest(String q, int max) {
        List<Entry> out = new ArrayList<>();
        String s = q.trim().toLowerCase(Locale.ROOT);
        if (s.isEmpty()) return out;
        List<Entry> all = new ArrayList<>(bookmarks);
        all.addAll(history);
        for (Entry e : all) {
            if (out.size() >= max) return out;
            if ((e.url.toLowerCase(Locale.ROOT).contains(s) || e.title.toLowerCase(Locale.ROOT).contains(s)) && indexOf(out, e.url) < 0) out.add(e);
        }
        return out;
    }

    void saveTabs(List<String> urls, int current) {
        try {
            JSONObject o = new JSONObject();
            o.put("current", current);
            o.put("urls", new JSONArray(urls));
            write("schede.json", o.toString());
        } catch (Exception ignored) {
        }
    }

    /** Schede dell'ultima volta: {indice corrente, url...}. */
    List<String> loadTabs(int[] current) {
        List<String> out = new ArrayList<>();
        try {
            JSONObject o = new JSONObject(readText("schede.json"));
            JSONArray a = o.getJSONArray("urls");
            for (int i = 0; i < a.length(); i++) out.add(a.getString(i));
            current[0] = o.optInt("current", 0);
        } catch (Exception ignored) {
        }
        return out;
    }

    private static int indexOf(List<Entry> l, String url) {
        for (int i = 0; i < l.size(); i++) if (l.get(i).url.equals(url)) return i;
        return -1;
    }

    private void read(String name, List<Entry> into) {
        try {
            JSONArray a = new JSONArray(readText(name));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                into.add(new Entry(o.optString("t"), o.getString("u"), o.optLong("d")));
            }
        } catch (Exception ignored) {
        }
    }

    private void save(String name, List<Entry> list) {
        try {
            JSONArray a = new JSONArray();
            for (Entry e : list) a.put(new JSONObject().put("t", e.title).put("u", e.url).put("d", e.time));
            write(name, a.toString());
        } catch (Exception ignored) {
        }
    }

    private String readText(String name) throws Exception {
        File f = new File(dir, name);
        byte[] b = new byte[(int) f.length()];
        try (FileInputStream in = new FileInputStream(f)) {
            int n = 0;
            while (n < b.length) {
                int r = in.read(b, n, b.length - n);
                if (r < 0) break;
                n += r;
            }
        }
        return new String(b, StandardCharsets.UTF_8);
    }

    private void write(String name, String s) throws Exception {
        File tmp = new File(dir, name + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(s.getBytes(StandardCharsets.UTF_8));
        }
        if (!tmp.renameTo(new File(dir, name))) throw new Exception("rename");
    }
}
