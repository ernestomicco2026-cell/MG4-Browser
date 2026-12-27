// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.browser;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.webkit.WebResourceResponse;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Blocco pubblicita' leggero: domini di pubblicita' e tracciamento. Si controllano il dominio e i suoi domini superiori
 * (ads.esempio.com -> esempio.com). Le pagine aperte direttamente non vengono mai bloccate.
 * <p>
 * L'elenco dentro l'app resta sempre. In piu', una volta al giorno, si scarica {@link #LIST_URL} dal repository
 * MG4-Browser (un dominio per riga, "#" per i commenti): cosi' l'elenco si aggiorna senza una versione nuova.
 * Se il download non riesce (repository privato, rete assente) si usa l'ultimo elenco scaricato o solo quello dell'app.
 */
final class AdBlock {
    static final String LIST_URL = "https://raw.githubusercontent.com/ernestomicco2026-cell/MG4-Browser/main/releases/adblock.txt";
    private static final long DAY_MS = 24 * 3600_000L;
    private static final int MAX_LIST_BYTES = 2 * 1024 * 1024, MAX_DOMAINS = 50_000;
    private static final Pattern DOMAIN = Pattern.compile("^(?=.{4,253}$)([a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,63}$");
    /** Domini scaricati dal repository (insieme sostituito per intero: si legge senza blocchi da piu' thread). */
    private static volatile Set<String> remote = Collections.emptySet();

    private static final Set<String> HOSTS = new HashSet<>(Arrays.asList(
            "doubleclick.net", "googlesyndication.com", "googleadservices.com", "google-analytics.com",
            "googletagservices.com", "googletagmanager.com", "adservice.google.com", "adservice.google.it",
            "pagead2.googlesyndication.com", "tpc.googlesyndication.com", "imasdk.googleapis.com",
            "admob.com", "app-measurement.com", "2mdn.net", "adsense.com",
            "facebook.net", "connect.facebook.net", "an.facebook.com", "pixel.facebook.com",
            "amazon-adsystem.com", "aax.amazon-adsystem.com", "adnxs.com", "adsrvr.org", "advertising.com",
            "criteo.com", "criteo.net", "outbrain.com", "outbrainimg.com", "taboola.com", "taboolasyndication.com",
            "scorecardresearch.com", "quantserve.com", "quantcount.com", "moatads.com", "moatpixel.com",
            "pubmatic.com", "rubiconproject.com", "openx.net", "openx.com", "casalemedia.com", "indexww.com",
            "smartadserver.com", "teads.tv", "teads.com", "yieldlab.net", "adform.net", "adformdsp.net",
            "serving-sys.com", "sizmek.com", "media.net", "contextweb.com", "33across.com", "sharethrough.com",
            "triplelift.com", "3lift.com", "bidswitch.net", "sonobi.com", "spotxchange.com", "spotx.tv",
            "springserve.com", "lijit.com", "sovrn.com", "gumgum.com", "undertone.com", "yieldmo.com",
            "zemanta.com", "revcontent.com", "mgid.com", "adblade.com", "content.ad", "nativo.com",
            "adroll.com", "perfectaudience.com", "bluekai.com", "demdex.net", "omtrdc.net", "everesttech.net",
            "krxd.net", "exelator.com", "agkn.com", "rlcdn.com", "tapad.com", "mathtag.com", "turn.com",
            "eyeota.net", "lotame.com", "crwdcntrl.net", "adsymptotic.com", "mookie1.com", "simpli.fi",
            "hotjar.com", "mouseflow.com", "crazyegg.com", "fullstory.com", "luckyorange.com", "clarity.ms",
            "chartbeat.com", "chartbeat.net", "parsely.com", "newrelic.com", "nr-data.net",
            "segment.io", "segment.com", "mixpanel.com", "amplitude.com", "branch.io", "appsflyer.com",
            "adjust.com", "kochava.com", "onesignal.com", "pushwoosh.com", "pushcrew.com",
            "popads.net", "popcash.net", "propellerads.com", "propellerclick.com", "adsterra.com",
            "exoclick.com", "juicyads.com", "trafficjunky.net", "trafficstars.com", "hilltopads.net",
            "adcash.com", "clickadu.com", "admaven.com", "onclickads.net", "zeropark.com",
            "yandexadexchange.net", "an.yandex.ru", "mc.yandex.ru", "ads.yahoo.com", "analytics.yahoo.com",
            "ads.twitter.com", "ads-api.twitter.com", "static.ads-twitter.com", "analytics.twitter.com",
            "ads.linkedin.com", "px.ads.linkedin.com", "snap.licdn.com", "ads.tiktok.com", "analytics.tiktok.com",
            "bat.bing.com", "ads.microsoft.com", "adsafeprotected.com", "doubleverify.com",
            "iasds01.com", "permutive.com", "permutive.app", "id5-sync.com", "liadm.com", "adsco.re",
            "ad.360yield.com", "360yield.com", "improvedigital.com", "adhese.com", "adition.com",
            "seedtag.com", "ogury.com", "ogury.io", "inmobi.com", "unityads.unity3d.com", "applovin.com",
            "vungle.com", "chartboost.com", "ironsrc.com", "supersonicads.com", "mopub.com",
            "evidon.com", "cookielaw.org", "trustarc.com", "consensu.org", "quantcast.com",
            "webtrekk.net", "matomo.cloud", "statcounter.com", "histats.com", "addthis.com", "sharethis.com",
            "zergnet.com", "adkernel.com", "adtelligent.com", "e-planning.net", "adyoulike.com",
            "richaudience.com", "rtbhouse.com", "creativecdn.com", "cxense.com", "piano.io", "tinypass.com",
            "ad4m.at", "ad4mat.net", "adspirit.de", "adtech.de", "adition.net", "ligatus.com",
            "plista.com", "smartclip.net", "stroeer.io", "yieldlove.com", "yieldlove-ad-serving.net",
            "4wnet.com", "4wnetwork.com", "mediamond.it", "rcsobjects.it", "adkaora.space"));

    private AdBlock() {}

    static int size() {
        Set<String> r = remote;
        int n = HOSTS.size();
        for (String h : r) if (!HOSTS.contains(h)) n++;
        return n;
    }

    /** Quanti domini vengono dal repository (0 = solo l'elenco dell'app). */
    static int remoteSize() {
        return remote.size();
    }

    private static File file(Context c) {
        return new File(c.getFilesDir(), "adblock.txt");
    }

    /** All'avvio: carica l'ultimo elenco scaricato (in background) e, se e' passato un giorno, lo riscarica. */
    static void start(Context ctx) {
        final Context c = ctx.getApplicationContext();
        Thread th = new Thread(() -> {
            try {
                File f = file(c);
                if (f.exists()) remote = parse(read(new FileInputStream(f), MAX_LIST_BYTES));
                SharedPreferences p = c.getSharedPreferences("browser", Context.MODE_PRIVATE);
                long last = p.getLong("adblock_at", 0), now = System.currentTimeMillis();
                if (now >= last && now - last < DAY_MS) return;
                if (Officina.attiva(c)) {   // 0.3.5: in officina niente elenco giornaliero, resta quello che c'e'
                    Diag.line("adblock.elenco", "non scaricato: modalità officina");
                    return;
                }
                // il giorno si conta solo se il repository ha risposto: senza rete si riprova al prossimo avvio
                if (download(c)) p.edit().putLong("adblock_at", now).apply();
            } catch (Throwable e) {
                Diag.line("adblock.elenco", "errore " + e.getClass().getSimpleName() + " · resta l'elenco dell'app");
            }
        }, "mg4-browser-adblock");
        th.setDaemon(true);
        th.start();
    }

    /** true se il repository ha risposto (anche con un errore HTTP), false se manca la rete. */
    private static boolean download(Context c) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(LIST_URL).openConnection();
        try {
            h.setConnectTimeout(15000);
            h.setReadTimeout(30000);
            h.setRequestProperty("User-Agent", "MG4Browser/" + BuildInfo.VERSION);
            int code;
            try {
                code = h.getResponseCode();
            } catch (Exception e) {
                // senza rete si riprova a ogni avvio, ma nel log basta una riga al giorno
                SharedPreferences p = c.getSharedPreferences("browser", Context.MODE_PRIVATE);
                String today = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new java.util.Date());
                if (!today.equals(p.getString("adblock_net_log", ""))) {
                    p.edit().putString("adblock_net_log", today).apply();
                    Diag.line("adblock.elenco", "non scaricato (rete) · " + (remote.isEmpty() ? "solo l'elenco dell'app" : "uso l'ultimo scaricato")
                            + " · riprovo ai prossimi avvii");
                }
                return false;
            }
            if (code != 200) {
                Diag.line("adblock.elenco", "non scaricato (HTTP " + code + ") · " + (remote.isEmpty() ? "solo l'elenco dell'app" : "uso l'ultimo scaricato"));
                return true;
            }
            byte[] data;
            try (InputStream in = h.getInputStream()) {
                data = read(in, MAX_LIST_BYTES);
            }
            Set<String> got = parse(data);
            if (got.isEmpty()) {
                Diag.line("adblock.elenco", "scaricato ma vuoto o non valido · non lo uso");
                return true;
            }
            File f = file(c), tmp = new File(f.getPath() + ".tmp");
            try (FileOutputStream o = new FileOutputStream(tmp)) {
                o.write(data);
            }
            //noinspection ResultOfMethodCallIgnored
            tmp.renameTo(f);
            remote = got;
            Diag.line("adblock.elenco", "aggiornato dal repository · " + got.size() + " domini · totale " + size());
            return true;
        } finally {
            h.disconnect();
        }
    }

    /** Un dominio per riga; si scartano commenti, righe non valide, IP; massimo MAX_DOMAINS. */
    static Set<String> parse(byte[] data) {
        Set<String> out = new HashSet<>();
        for (String line : new String(data, StandardCharsets.UTF_8).split("\\r?\\n")) {
            String d = line;
            int hash = d.indexOf('#');
            if (hash >= 0) d = d.substring(0, hash);
            d = d.trim().toLowerCase(Locale.ROOT);
            if (d.startsWith("0.0.0.0 ") || d.startsWith("127.0.0.1 ")) d = d.substring(d.indexOf(' ') + 1).trim();   // formato hosts
            if (d.startsWith("www.")) d = d.substring(4);
            if (!DOMAIN.matcher(d).matches()) continue;
            out.add(d);
            if (out.size() >= MAX_DOMAINS) break;
        }
        return out;
    }

    private static byte[] read(InputStream in, int max) throws Exception {
        try (InputStream i = in) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = i.read(buf)) > 0) {
                bo.write(buf, 0, n);
                if (bo.size() > max) throw new IllegalStateException("elenco troppo grande");
            }
            return bo.toByteArray();
        }
    }

    static boolean blocked(Uri u) {
        String h = u == null ? null : u.getHost();
        if (h == null) return false;
        h = h.toLowerCase(Locale.ROOT);   // non la lingua del telefono: in turco "I" diventerebbe "ı"
        while (true) {
            if (HOSTS.contains(h) || remote.contains(h)) return true;
            int dot = h.indexOf('.');
            if (dot < 0 || h.indexOf('.', dot + 1) < 0) return false;   // fermo al dominio di secondo livello
            h = h.substring(dot + 1);
        }
    }

    /** Risposta vuota da dare al posto della risorsa bloccata. */
    static WebResourceResponse empty() {
        return new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
    }
}
