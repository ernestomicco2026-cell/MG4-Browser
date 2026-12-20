// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.browser;

import android.app.ActivityManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;

import java.io.File;
import java.io.FileOutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Diagnostica del browser: solo dati tecnici, mai indirizzi, domini, titoli, ricerche, testi scritti, cronologia,
 * preferiti, cookie o account. Le righe hanno la forma "aaaa-mm-gg hh:mm:ss nome: esito" (date con Locale.US) e
 * restano in un file nella memoria dell'app (al massimo circa 300 KB, poi si tiene la parte finale), cosi'
 * sopravvivono a un crash e si inviano al riavvio. Righe uguali di seguito diventano "(ripetuta N volte)".
 */
final class Diag {
    private static final int MAX_FILE = 300 * 1024, KEEP = 200 * 1024;
    private static final Object LOCK = new Object(), FILE_LOCK = new Object();
    private static final SimpleDateFormat TIME = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);

    private static File file;
    private static String last;
    private static int repeat;
    /** Le righe si scrivono su file da un thread a parte, nell'ordine in cui arrivano (niente disco sul thread principale). */
    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "mg4-browser-diag");
        t.setDaemon(true);
        return t;
    });

    private Diag() {}

    static void init(Context c) {
        synchronized (LOCK) {
            if (file == null) file = new File(c.getApplicationContext().getFilesDir(), "diagnostica.txt");
        }
    }

    /** Aggiunge una riga, es. line("webview.pezzo", "3/7 · 40000000 byte · 12 s · sha256 ok"). */
    static void line(String key, String msg) {
        String s = format(key, msg);
        if (s != null) WRITER.execute(() -> append(s));
    }

    /** Come line() ma scrive subito (per il crash: il processo sta per chiudersi). */
    private static void lineNow(String key, String msg) {
        String s = format(key, msg);
        if (s != null) append(s);
    }

    /** Testo da aggiungere al file, o null (riga uguale alla precedente: si conta e basta). */
    private static String format(String key, String msg) {
        String body = key + ": " + msg;
        android.util.Log.i("MG4Browser", body);
        synchronized (LOCK) {
            if (file == null) return null;
            if (body.equals(last)) {
                repeat++;
                if (repeat % 50 != 0) return null;   // ogni 50 si scrive il conteggio: con lo spegnimento non si perde
                return "    (ripetuta " + repeat + " volte finora)\n";
            }
            StringBuilder sb = new StringBuilder();
            if (repeat > 0) sb.append("    (ripetuta ").append(repeat).append(" volte)\n");
            repeat = 0;
            last = body;
            String now;
            synchronized (TIME) {
                now = TIME.format(new Date());
            }
            return sb.append(now).append(' ').append(body).append('\n').toString();
        }
    }

    private static void append(String s) {
        synchronized (FILE_LOCK) {
            try (FileOutputStream o = new FileOutputStream(file, true)) {
                o.write(s.getBytes(StandardCharsets.UTF_8));
            } catch (Exception ignored) {
                return;
            }
            if (file.length() > MAX_FILE) trim();
        }
    }

    /** Tiene solo la parte finale del file (chiamato con FILE_LOCK). */
    private static void trim() {
        try {
            byte[] tail = fromLine(readTail(KEEP));
            File tmp = new File(file.getPath() + ".tmp");
            try (FileOutputStream o = new FileOutputStream(tmp)) {
                o.write(("[parte vecchia tolta]\n").getBytes(StandardCharsets.UTF_8));
                o.write(tail);
            }
            //noinspection ResultOfMethodCallIgnored
            tmp.renameTo(file);
        } catch (Exception ignored) {
        }
    }

    /** Dal primo inizio di riga in poi (niente mezze righe o caratteri UTF-8 spezzati). */
    private static byte[] fromLine(byte[] b) {
        int nl = 0;
        while (nl < b.length && b[nl] != '\n') nl++;
        if (nl >= b.length) return b;
        return java.util.Arrays.copyOfRange(b, nl + 1, b.length);
    }

    private static byte[] readTail(int max) throws Exception {
        try (RandomAccessFile r = new RandomAccessFile(file, "r")) {
            long len = r.length();
            int n = (int) Math.min(len, max);
            byte[] b = new byte[n];
            r.seek(len - n);
            r.readFully(b);
            return b;
        }
    }

    /** Testo da inviare: riepilogo dell'auto e dell'app, poi le righe (al massimo maxBytes, le piu' recenti). Non sul thread principale. */
    static String text(Context c, String why, int maxBytes) {
        try {   // prima si aspettano le righe ancora da scrivere, cosi' il log e' completo
            WRITER.submit(() -> { }).get(3, TimeUnit.SECONDS);
        } catch (Exception ignored) {
        }
        String head = header(c, why);
        String body = "";
        int rep;
        synchronized (LOCK) {
            rep = repeat;
        }
        synchronized (FILE_LOCK) {
            try {
                if (file != null && file.exists()) {
                    int max = Math.max(0, maxBytes - head.getBytes(StandardCharsets.UTF_8).length - 128);
                    long len = file.length();
                    byte[] b = readTail(max);
                    body = new String(len > max ? fromLine(b) : b, StandardCharsets.UTF_8);
                }
            } catch (Exception ignored) {
            }
        }
        if (rep > 0) body += "    (ripetuta " + rep + " volte)\n";
        return head + "\n--- righe ---\n" + body;
    }

    /** Riepilogo tecnico: versioni, modello, motore web, memoria, spazio, lingua, tema. */
    static String header(Context c, String why) {
        StringBuilder sb = new StringBuilder();
        SharedPreferences p = c.getSharedPreferences("browser", Context.MODE_PRIVATE);
        String now;
        synchronized (TIME) {
            now = TIME.format(new Date());
        }
        sb.append("MG4 Browser ").append(BuildInfo.VERSION).append(" (codice ").append(BuildInfo.CODE).append(")\n");
        sb.append("motivo: ").append(why).append(" · ").append(now).append('\n');
        sb.append("modello: ").append(Firmware.logModel(c));
        String sw = Firmware.software();
        if (!sw.isEmpty()) sb.append(" · software ").append(sw);
        sb.append('\n');
        sb.append("android: ").append(Build.VERSION.RELEASE).append(" (SDK ").append(Build.VERSION.SDK_INT).append(") · ")
                .append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append('\n');
        PackageInfo wv = WebViewUpdate.current(c);
        sb.append("webview: ").append(wv == null ? "non trovata" : wv.packageName + " " + wv.versionName + " (" + WebViewUpdate.code(wv) + ")")
                .append('\n');
        try {
            ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            sb.append("ram: libera ").append(mi.availMem / 1048576).append(" MB di ").append(mi.totalMem / 1048576)
                    .append(" MB").append(mi.lowMemory ? " · MEMORIA BASSA" : "").append('\n');
        } catch (Exception ignored) {
        }
        try {
            StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
            sb.append("spazio: libero ").append(fs.getAvailableBytes() / 1048576).append(" MB\n");
        } catch (Exception ignored) {
        }
        sb.append("lingua: ").append(p.getString("lang", L.AUTO)).append(" → ").append(L.resolve(p.getString("lang", L.AUTO)))
                .append(" · tema: ").append(p.getString("theme", Theme.AUTO))
                .append(" → ").append(Theme.resolve(c, p).day ? "giorno" : "notte").append('\n');
        sb.append("impostazioni: log automatici ").append(p.getBoolean("send_logs", true) ? "sì" : "no")
                .append(" · blocco pubblicità ").append(p.getBoolean("adblock", true) ? "sì" : "no")
                .append(" · video in pausa alla guida ").append(p.getBoolean("drive_pause", true) ? "sì" : "no").append('\n');
        return sb.toString();
    }

    // ---------------------------------------------------------------- crash

    /**
     * Gestore delle eccezioni non prese: scrive nel file solo tipi di eccezione e righe di codice (classe, metodo, riga),
     * MAI il messaggio dell'eccezione (potrebbe contenere un indirizzo o un testo), segna l'invio per il prossimo avvio
     * e lascia chiudere l'app come prima.
     */
    static void installCrashHandler(Context ctx) {
        final Context c = ctx.getApplicationContext();
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        if (prev instanceof Crash) return;
        Thread.setDefaultUncaughtExceptionHandler(new Crash(c, prev));
    }

    private static final class Crash implements Thread.UncaughtExceptionHandler {
        private final Context c;
        private final Thread.UncaughtExceptionHandler prev;

        Crash(Context c, Thread.UncaughtExceptionHandler prev) {
            this.c = c;
            this.prev = prev;
        }

        @Override
        public void uncaughtException(Thread t, Throwable e) {
            try {
                lineNow("browser.crash", "thread " + (t == Thread.currentThread() && "main".equals(t.getName()) ? "principale" : "secondario")
                        + "\n" + stack(e));
                c.getSharedPreferences("browser", Context.MODE_PRIVATE).edit().putBoolean("crash_pending", true).commit();
            } catch (Throwable ignored) {
            }
            if (prev != null) prev.uncaughtException(t, e);
        }
    }

    /** Pila senza messaggi: "java.lang.IllegalStateException" + "  at classe.metodo(File.java:12)" (max 25 righe per causa). */
    static String stack(Throwable e) {
        StringBuilder sb = new StringBuilder();
        int depth = 0;
        for (Throwable x = e; x != null && depth < 5; x = x.getCause(), depth++) {
            sb.append(depth == 0 ? "    " : "    causa: ").append(x.getClass().getName()).append('\n');
            StackTraceElement[] st = x.getStackTrace();
            for (int i = 0; i < st.length && i < 25; i++) {
                sb.append("      at ").append(st[i].getClassName()).append('.').append(st[i].getMethodName())
                        .append('(').append(st[i].getFileName()).append(':').append(st[i].getLineNumber()).append(")\n");
            }
        }
        return sb.toString().replaceAll("\\s+$", "");
    }
}
