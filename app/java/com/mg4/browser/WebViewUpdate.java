// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.browser;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.os.Environment;
import android.os.StatFs;
import android.webkit.WebView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.security.MessageDigest;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Aggiornamento del motore web (Android System WebView) da 66 a 138, l'ultima che funziona su Android 9.
 * <p>
 * L'APK (243 MB) sta nel repository Store diviso in pezzi sotto i 100 MB (limite di GitHub e del Worker), descritti
 * da {@link #MANIFEST}. I pezzi si scrivono direttamente nella sessione di installazione di Android mentre arrivano:
 * niente file temporanei e niente RAM occupata. Ogni pezzo si controlla con lo SHA-256; se la rete cade si riparte dal
 * pezzo successivo all'ultimo completato (la sessione resta salvata da Android). Se la rete e' lenta o cade, o il
 * server da' un errore passeggero (408, 429, 5xx e dalla 0.3.4 anche 403 e 404), lo stesso pezzo si riprova da solo
 * fino a 6 tentativi con le regole di {@link Tentativi}, continuando dal byte a cui era arrivato quando il server
 * accetta le richieste Range.
 * La WebView 138 e' firmata con la stessa chiave dell'originale, quindi si installa come aggiornamento di sistema.
 */
final class WebViewUpdate {
    static final String PKG = "com.android.webview";
    static final String MANIFEST = "extra/webview/webview.json";
    /** versionCode della WebView 138.0.7204.63: sotto questo numero il motore e' da aggiornare. */
    static final long TARGET_CODE = 720406301L;
    static final String TARGET_NAME = "138.0.7204.63";

    interface Listener {
        /** Byte scritti finora e totali. */
        void progress(long done, long total);

        /** Rete lenta o caduta: nuovo tentativo n di max tra secondi. */
        void retrying(int attempt, int max, int seconds);

        /** Tutti i pezzi sono arrivati: sta per partire l'installazione. */
        void installing();
    }

    /** Conteggi dei tentativi dell'ultimo download, per la riga verifica.webview (solo numeri). */
    private static Tentativi.Conti conti = new Tentativi.Conti();

    /** Stato di un pezzo tra un tentativo e l'altro: byte gia' scritti nella sessione e loro SHA-256 parziale. */
    private static final class Part {
        final String file, which;
        final long offset, size;
        final MessageDigest md;
        long got;
        boolean resumed;

        Part(String file, String which, long offset, long size) throws Exception {
            this.file = file;
            this.which = which;
            this.offset = offset;
            this.size = size;
            md = MessageDigest.getInstance("SHA-256");
        }

        /** Si riparte dall'inizio del pezzo (i byte gia' scritti verranno sovrascritti, niente doppioni). */
        void reset() {
            got = 0;
            md.reset();
        }
    }

    static class Fail extends Exception {
        private static final long serialVersionUID = 1L;
        final int code;

        Fail(int code, String msg) {
            super(msg);
            this.code = code;
        }
    }

    private WebViewUpdate() {}

    private static final java.util.concurrent.atomic.AtomicBoolean RUNNING = new java.util.concurrent.atomic.AtomicBoolean();

    /** Un solo download alla volta: false se ce n'e' gia' uno in corso (due thread sulla stessa sessione la rovinerebbero). */
    /**
     * Con la connessione dati serve l'ok prima di scaricare: il download si ferma (o non parte) e chi chiama fa la
     * domanda con i MB che mancano. I pezzi gia' finiti restano nella sessione.
     */
    static final class NeedData extends Fail {
        private static final long serialVersionUID = 1L;
        final long bytes;

        NeedData(long bytes) {
            super(-10, "serve l'ok per i dati");
            this.bytes = bytes;
        }
    }

    /**
     * 0.3.6: modalità officina comune accesa: nessun aggiornamento scaricato o installato. Il download si ferma prima del
     * pezzo successivo (quelli finiti restano nella sessione) e riparte alla fine dell'officina.
     */
    static final class InOfficina extends Fail {
        private static final long serialVersionUID = 1L;

        InOfficina() {
            super(-12, "modalità officina");
        }
    }

    private static void fermoInOfficina(Context c, String dove) throws InOfficina {
        if (!Officina.attiva(c)) return;
        Diag.line("webview.aggiorna", "fermo: modalità officina (" + dove + ") · riprende alla fine");
        throw new InOfficina();
    }

    static boolean start() {
        return RUNNING.compareAndSet(false, true);
    }

    static void end() {
        RUNNING.set(false);
    }

    static boolean running() {
        return RUNNING.get();
    }

    /** Motore web in uso: senza caricarlo (va chiamato prima di creare le WebView). */
    static PackageInfo current(Context c) {
        try {
            PackageInfo p = WebView.getCurrentWebViewPackage();
            if (p != null) return p;
        } catch (Throwable ignored) {
        }
        try {
            return c.getPackageManager().getPackageInfo(PKG, 0);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    /** Serve l'aggiornamento? Solo sull'auto MG4 e solo se il motore e' la WebView AOSP vecchia. */
    static boolean needed(Context c) {
        if (!Firmware.isMg4()) return false;
        PackageInfo p = current(c);
        return p != null && PKG.equals(p.packageName) && code(p) < TARGET_CODE;
    }

    /** Numero di versione (versionCode) senza l'avviso di API deprecata. */
    @SuppressWarnings("deprecation")
    static long code(PackageInfo p) {
        return android.os.Build.VERSION.SDK_INT >= 28 ? p.getLongVersionCode() : p.versionCode;
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("webview_update", Context.MODE_PRIVATE);
    }

    /** Scarica e installa. Gira su un thread in background; ritorna solo se l'installazione e' riuscita. */
    static void run(Context ctx, Listener l, boolean dataOk) throws Exception {
        Context c = ctx.getApplicationContext();
        fermoInOfficina(c, "prima di cominciare");
        PackageInfo cur = current(c);
        Diag.line("webview.aggiorna", "inizio · attiva " + (cur == null ? "nessuna" : cur.packageName + " " + cur.versionName)
                + " · obiettivo " + TARGET_NAME);
        if (AppKey.get().isEmpty()) {   // APK compilato senza tools/app-key.txt: il Worker rifiuterebbe comunque
            Diag.line("webview.aggiorna", "NON possibile: questo APK e' stato compilato senza la chiave dello Store");
            throw new Fail(-11, "chiave dello Store assente");
        }
        Api api = new Api(c);
        try {
            api.register(Firmware.kind(c));
            Diag.line("webview.registra", "ok");
        } catch (Api.Fail f) {
            Diag.line("webview.registra", "esito " + f.code + (f.code == 0 ? " (rete)" : ""));
            if (f.code == 403) throw new Fail(403, f.getMessage());
            if (f.code == 0) throw new Fail(0, f.getMessage());
            // altri errori della registrazione: si prova comunque (l'auto puo' essere gia' registrata dallo Store)
        }
        JSONObject m;
        try {
            m = api.json(MANIFEST);
        } catch (Api.Fail f) {
            Diag.line("webview.elenco", "errore " + f.code + (f.code == 0 ? " (rete)" : ""));
            throw new Fail(f.code, f.getMessage());
        }
        long total = m.getLong("dimensione");
        String version = m.getString("versione");
        JSONArray parts = m.getJSONArray("parti");
        Diag.line("webview.elenco", "ok · versione " + version + " · " + parts.length() + " pezzi · " + total + " byte");

        StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
        long free = fs.getAvailableBytes();
        if (free < total * 2 + 200L * 1024 * 1024) {
            Diag.line("webview.spazio", "insufficiente · libero " + free / 1048576 + " MB");
            throw new Fail(507, "spazio");
        }

        PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        SharedPreferences sp = sp(c);
        int sid = sp.getInt("session", -1);
        int done = sp.getInt("parts_done", 0);
        PackageInstaller.SessionInfo info = sid < 0 ? null : pi.getSessionInfo(sid);
        // la sessione vale solo per lo stesso elenco: stessa versione MA anche stessi pezzi (dal 04/12 i pezzi sono 31
        // da 8 MB invece di 7 da 40 MB, con la stessa versione: ripartire da "pezzo 6" col nuovo elenco romperebbe l'APK)
        String layout = version + "|" + m.optString("pezzi", "") + "|" + parts.length() + "|" + m.optString("sha256", "");
        if (info == null || !layout.equals(sp.getString("layout", "")) || done > parts.length()) {
            if (info != null) {
                try {
                    pi.abandonSession(sid);
                } catch (Exception ignored) {
                }
            }
            PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            p.setAppPackageName(PKG);
            p.setSize(total);
            p.setInstallLocation(PackageInfo.INSTALL_LOCATION_INTERNAL_ONLY);
            try {   // come "adb install -r": INSTALL_REPLACE_EXISTING (0x2) + INSTALL_INTERNAL (0x10)
                java.lang.reflect.Field f = PackageInstaller.SessionParams.class.getField("installFlags");
                f.setInt(p, f.getInt(p) | 0x2 | 0x10);
            } catch (Throwable ignored) {
            }
            sid = pi.createSession(p);
            done = 0;
            sp.edit().putInt("session", sid).putInt("parts_done", 0).putString("version", version)
                    .putString("layout", layout).apply();
            Diag.line("webview.sessione", "nuova" + (info != null ? " (la vecchia era di un altro elenco o versione: tolta)" : ""));
        } else {
            Diag.line("webview.sessione", "ripresa dal pezzo " + (done + 1) + "/" + parts.length());
        }

        long offset = 0;
        for (int i = 0; i < done; i++) offset += parts.getJSONObject(i).getLong("dimensione");
        l.progress(offset, total);
        if (Rete.needsOk(c, dataOk)) throw new NeedData(total - offset);   // connessione dati: prima si chiede

        byte[] buf = new byte[64 * 1024];
        conti = new Tentativi.Conti();
        String esito = "✗ ";
        try {
            downloadParts(c, dataOk, api, pi, sid, parts, done, offset, total, buf, l, sp);
            esito = "✓ ";
        } catch (NeedData nd) {
            esito = "fermo in attesa dell'ok per i dati · ";
            throw nd;
        } catch (InOfficina io) {
            esito = "fermo per la modalità officina · ";
            throw io;
        } finally {
            Diag.line("verifica.webview", esito + conti.testo());
        }

        fermoInOfficina(c, "prima di installare");
        Diag.line("webview.installa", "conferma dell'installazione");
        l.installing();
        // se il browser sta gia' navigando, Android lo chiude quando cambia il motore: al riavvio si scrive l'esito
        c.getSharedPreferences("browser", Context.MODE_PRIVATE).edit().putBoolean("webview_just_installed", true).commit();
        String result = commit(c, pi, sid);
        sp.edit().clear().apply();
        if (result != null) {
            c.getSharedPreferences("browser", Context.MODE_PRIVATE).edit().remove("webview_just_installed").apply();
            Diag.line("webview.installa", "NON riuscita · installer " + result);
            throw new Fail(-3, result);
        }
        Diag.line("webview.installa", "riuscita · si riavvia il browser");
    }

    /** I pezzi da {@code done} in poi, ognuno con i tentativi di {@link Tentativi}. */
    private static void downloadParts(Context c, boolean dataOk, Api api, PackageInstaller pi, int sid, JSONArray parts,
                                      int done, long offset, long total, byte[] buf, Listener l, SharedPreferences sp)
            throws Exception {
        for (int i = done; i < parts.length(); i++) {
            fermoInOfficina(c, "prima del pezzo " + (i + 1) + "/" + parts.length());
            JSONObject jp = parts.getJSONObject(i);
            Part part = new Part(jp.getString("file"), (i + 1) + "/" + parts.length(), offset, jp.getLong("dimensione"));
            String sha = jp.getString("sha256");
            long t0 = android.os.SystemClock.elapsedRealtime();
            int attempts;
            try {
                attempts = Tentativi.esegui(part.which, part.size, () -> {
                    if (Rete.needsOk(c, dataOk)) throw new NeedData(total - part.offset);   // la rete e' passata ai dati
                    fetch(c, dataOk, api, pi, sid, part, buf, l, total);
                    if (!hex(part.md.digest()).equalsIgnoreCase(sha)) {   // digest() azzera: va solo alla fine
                        part.reset();
                        throw new Tentativi.Riprova("sha256 NON corrisponde", -2);
                    }
                }, () -> part.got, (next, max, wait) -> {
                    l.retrying(next, max, wait);
                    try {
                        Thread.sleep(wait * 1000L);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new Fail(0, "interrotto");
                    }
                }, testo -> Diag.line("webview.pezzo", testo), conti);
            } catch (Tentativi.Finiti f) {
                if (f.sempre404) {   // 404 a tutti i tentativi: forse il pezzo manca davvero sul server
                    Diag.line("webview.pezzo", part.which + " · HTTP 404 a tutti i " + Tentativi.massimo()
                            + " tentativi · indirizzo " + Api.BASE + "/scarica · file " + part.file);
                }
                // alla schermata: 403 e 404 col loro messaggio, sha256 a parte, tutto il resto come "rete" (come la 0.3.3)
                throw new Fail(f.http == -2 ? -2 : f.http == 403 || f.http == 404 ? f.http : 0, f.why);
            }
            Diag.line("webview.pezzo", part.which + " · " + part.size + " byte · "
                    + (android.os.SystemClock.elapsedRealtime() - t0) / 1000 + " s · tentativi " + attempts
                    + " · ripresa " + (part.resumed ? "sì" : "no") + " · sha256 ok");
            offset += part.size;
            sp.edit().putInt("parts_done", i + 1).apply();
            l.progress(offset, total);
        }
    }

    /**
     * Un tentativo di scaricare il pezzo dal byte part.got in poi, scrivendolo nella sessione al suo posto.
     * Ritorna a pezzo completo; Riprova se la rete cade o il server da' un errore passeggero (i byte arrivati restano
     * e, se il server accetta Range, il tentativo dopo continua da li'); Fail per gli errori che riprovare non risolve.
     */
    private static void fetch(Context c, boolean dataOk, Api api, PackageInstaller pi, int sid, Part part, byte[] buf,
                              Listener l, long total) throws Fail, Tentativi.Riprova {
        long from = part.got;
        HttpURLConnection conn;
        try {
            conn = api.stream(part.file, from);
        } catch (Api.Fail f) {
            if (f.code == 0) throw new Tentativi.Riprova("rete", 0);
            if (Tentativi.passeggero(f.code)) throw new Tentativi.Riprova("HTTP " + f.code, f.code);
            Diag.line("webview.pezzo", part.which + " · errore HTTP " + f.code);
            throw new Fail(f.code, f.getMessage());
        }
        PackageInstaller.Session s = null;
        OutputStream os = null;
        InputStream in = null;
        String readErr = null;
        try {
            if (from > 0) {
                int code = conn.getResponseCode();
                String range = conn.getHeaderField("Content-Range");
                if (Tentativi.rangeAccettato(from, code, range)) {
                    part.resumed = true;
                } else {   // il server manda il pezzo intero: si riscrive da capo
                    Diag.line("webview.pezzo", part.which + " · ripresa non accettata (HTTP " + code + ") · riparto da zero");
                    part.reset();
                    from = 0;
                }
            }
            in = conn.getInputStream();
        } catch (java.io.IOException e) {
            conn.disconnect();
            throw new Tentativi.Riprova(e.getClass().getSimpleName(), 0);
        }
        try {
            try {
                s = pi.openSession(sid);
                os = s.openWrite("base.apk", part.offset + from, part.size - from);
            } catch (Exception e) {   // sessione sparita o non apribile: riprovare non serve
                Diag.line("webview.sessione", "non apribile · " + e.getClass().getSimpleName());
                throw new Fail(-4, "sessione");
            }
            long lastReport = 0;
            while (part.got < part.size) {
                int n;
                try {
                    n = in.read(buf, 0, (int) Math.min(buf.length, part.size - part.got));
                } catch (java.io.IOException e) {
                    readErr = e.getClass().getSimpleName();
                    break;
                }
                if (n < 0) break;
                os.write(buf, 0, n);
                part.md.update(buf, 0, n);
                part.got += n;
                if (part.got - lastReport > 1024 * 1024) {
                    lastReport = part.got;
                    l.progress(part.offset + part.got, total);
                    // ogni MB: se la rete e' passata dal Wi-Fi ai dati ci si ferma (il pezzo si rifa', e' piccolo)
                    if (Rete.needsOk(c, dataOk)) throw new NeedData(total - part.offset);
                }
            }
            if (part.got == part.size) s.fsync(os);
            os.close();   // aspetta che tutti i byte siano sul disco: solo dopo si possono contare come scritti
            os = null;
        } catch (java.io.IOException e) {   // errore di scrittura: non si sa cosa e' finito sul disco, si rifa' il pezzo
            part.reset();
            throw new Tentativi.Riprova("scrittura " + e.getClass().getSimpleName(), 0);
        } finally {
            closeQuietly(os);
            closeQuietly(in);
            if (s != null) s.close();
            conn.disconnect();
        }
        if (part.got < part.size) throw new Tentativi.Riprova(readErr != null ? readErr : "pezzo incompleto", 0);
    }

    private static void closeQuietly(java.io.Closeable c) {
        if (c == null) return;
        try {
            c.close();
        } catch (Exception ignored) {
        }
    }

    /** Conferma l'installazione e aspetta l'esito: null se riuscita, altrimenti il messaggio di Android. */
    private static String commit(Context c, PackageInstaller pi, int sid) throws Exception {
        final String action = "com.mg4.browser.WEBVIEW_INSTALLED." + sid;
        final CountDownLatch latch = new CountDownLatch(1);
        final String[] out = {"nessuna risposta"};
        BroadcastReceiver r = new BroadcastReceiver() {
            @Override
            public void onReceive(Context x, Intent i) {
                int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
                if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {   // senza firma di piattaforma
                    Intent confirm = i.getParcelableExtra(Intent.EXTRA_INTENT);
                    if (confirm != null) c.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    return;
                }
                out[0] = st == PackageInstaller.STATUS_SUCCESS ? null
                        : st + " " + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
                latch.countDown();
            }
        };
        c.registerReceiver(r, new IntentFilter(action));
        try (PackageInstaller.Session s = pi.openSession(sid)) {
            PendingIntent pend = PendingIntent.getBroadcast(c, sid, new Intent(action).setPackage(c.getPackageName()),
                    PendingIntent.FLAG_UPDATE_CURRENT);
            s.commit(pend.getIntentSender());
            if (!latch.await(10, TimeUnit.MINUTES)) return "tempo scaduto";
            return out[0];
        } finally {
            try {
                c.unregisterReceiver(r);
            } catch (Exception ignored) {
            }
        }
    }

    private static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format(java.util.Locale.US, "%02x", x));
        return sb.toString();
    }
}
