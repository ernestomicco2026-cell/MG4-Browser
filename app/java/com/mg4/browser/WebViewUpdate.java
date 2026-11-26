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
 * pezzo successivo all'ultimo completato (la sessione resta salvata da Android).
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
    }

    static final class Fail extends Exception {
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
    static void run(Context ctx, Listener l) throws Exception {
        Context c = ctx.getApplicationContext();
        PackageInfo cur = current(c);
        Diag.line("webview.aggiorna", "inizio · attiva " + (cur == null ? "nessuna" : cur.packageName + " " + cur.versionName)
                + " · obiettivo " + TARGET_NAME);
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
        if (info == null || !version.equals(sp.getString("version", "")) || done > parts.length()) {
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
            sp.edit().putInt("session", sid).putInt("parts_done", 0).putString("version", version).apply();
            Diag.line("webview.sessione", "nuova");
        } else {
            Diag.line("webview.sessione", "ripresa dal pezzo " + (done + 1) + "/" + parts.length());
        }

        long offset = 0;
        for (int i = 0; i < done; i++) offset += parts.getJSONObject(i).getLong("dimensione");
        l.progress(offset, total);

        byte[] buf = new byte[64 * 1024];
        for (int i = done; i < parts.length(); i++) {
            JSONObject part = parts.getJSONObject(i);
            long size = part.getLong("dimensione");
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            String which = (i + 1) + "/" + parts.length();
            long t0 = android.os.SystemClock.elapsedRealtime();
            HttpURLConnection conn;
            try {
                conn = api.stream(part.getString("file"));
            } catch (Api.Fail f) {
                Diag.line("webview.pezzo", which + " · errore " + f.code + (f.code == 0 ? " (rete)" : ""));
                throw new Fail(f.code, f.getMessage());
            }
            try (PackageInstaller.Session s = pi.openSession(sid);
                 InputStream in = conn.getInputStream();
                 OutputStream os = s.openWrite("base.apk", offset, size)) {
                long got = 0, lastReport = 0;
                int n;
                while (got < size && (n = in.read(buf, 0, (int) Math.min(buf.length, size - got))) > 0) {
                    os.write(buf, 0, n);
                    md.update(buf, 0, n);
                    got += n;
                    if (got - lastReport > 512 * 1024) {
                        lastReport = got;
                        l.progress(offset + got, total);
                    }
                }
                if (got != size) {
                    Diag.line("webview.pezzo", which + " · incompleto " + got + "/" + size + " byte");
                    throw new Fail(0, "pezzo incompleto");
                }
                if (!hex(md.digest()).equalsIgnoreCase(part.getString("sha256"))) {
                    Diag.line("webview.pezzo", which + " · sha256 NON corrisponde, da riscaricare");
                    throw new Fail(-2, "controllo pezzo");
                }
                s.fsync(os);
                Diag.line("webview.pezzo", which + " · " + size + " byte · "
                        + (android.os.SystemClock.elapsedRealtime() - t0) / 1000 + " s · sha256 ok");
            } catch (Fail f) {
                throw f;
            } catch (java.io.IOException e) {
                Diag.line("webview.pezzo", which + " · errore " + e.getClass().getSimpleName());
                throw new Fail(0, e.getClass().getSimpleName());
            } finally {
                conn.disconnect();
            }
            offset += size;
            sp.edit().putInt("parts_done", i + 1).apply();
            l.progress(offset, total);
        }

        Diag.line("webview.installa", "conferma dell'installazione");
        String result = commit(c, pi, sid);
        sp.edit().clear().apply();
        if (result != null) {
            Diag.line("webview.installa", "NON riuscita · installer " + result);
            throw new Fail(-3, result);
        }
        Diag.line("webview.installa", "riuscita · si riavvia il browser");
        c.getSharedPreferences("browser", Context.MODE_PRIVATE).edit().putBoolean("webview_just_installed", true).commit();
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
