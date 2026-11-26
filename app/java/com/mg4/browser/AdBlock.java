package com.mg4.browser;

import android.net.Uri;
import android.webkit.WebResourceResponse;

import java.io.ByteArrayInputStream;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Blocco pubblicita' leggero: elenco fisso dei domini di pubblicita' e tracciamento piu' diffusi.
 * Si controllano il dominio e i suoi domini superiori (ads.esempio.com -> esempio.com) senza scaricare liste:
 * niente costo in RAM o in dati. Le pagine aperte direttamente non vengono mai bloccate.
 */
final class AdBlock {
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
        return HOSTS.size();
    }

    static boolean blocked(Uri u) {
        String h = u == null ? null : u.getHost();
        if (h == null) return false;
        h = h.toLowerCase();
        while (true) {
            if (HOSTS.contains(h)) return true;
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
