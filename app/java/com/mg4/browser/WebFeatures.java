// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.browser;

import android.webkit.WebSettings;

import androidx.webkit.WebSettingsCompat;
import androidx.webkit.WebViewFeature;

import java.util.Collections;

/**
 * Funzioni del motore web che Android 9 non ha da solo e che arrivano con la WebView 138, tramite la libreria Google
 * androidx.webkit. Con la WebView 66 non ci sono: si controlla prima e, se mancano, si usa il ripiego.
 * Va chiamata solo dopo aver creato una WebView (il controllo carica il motore).
 */
final class WebFeatures {
    private WebFeatures() {}

    private static Boolean dark, requestedWith, frames;

    /**
     * 0.3.5: la WebView sa mettere uno script in OGNI riquadro (anche gli iframe di altri siti) e parlarci
     * (WebMessageListener + script all'avvio del documento). Serve per fermare i video negli iframe con la pagina
     * libera, quando la voce «Usa il browser in marcia» e' accesa. La WebView 66 non lo sa fare.
     */
    static boolean frameScripts() {
        if (frames == null) {
            try {
                frames = WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)
                        && WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT);
            } catch (Throwable t) {
                frames = false;
            }
        }
        return frames;
    }

    /** Scuro vero del motore (FORCE_DARK): i siti con un tema scuro usano il loro, gli altri vengono scuriti dal motore. */
    static boolean nativeDark() {
        if (dark == null) {
            try {
                dark = WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK);
            } catch (Throwable t) {
                dark = false;
            }
        }
        return dark;
    }

    /** Si puo' togliere l'intestazione X-Requested-With (con cui alcuni siti, es. l'accesso a Google, riconoscono un'app)? */
    static boolean canHideRequestedWith() {
        if (requestedWith == null) {
            try {
                requestedWith = WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST);
            } catch (Throwable t) {
                requestedWith = false;
            }
        }
        return requestedWith;
    }

    /** Scuro nativo acceso o spento; true se applicato, false se serve il ripiego (CSS). */
    @SuppressWarnings("deprecation")   // FORCE_DARK: con targetSdk 28 e' il metodo giusto (l'altro vale solo da Android 13)
    static boolean setDark(WebSettings s, boolean on) {
        if (!nativeDark()) return false;
        try {
            WebSettingsCompat.setForceDark(s, on ? WebSettingsCompat.FORCE_DARK_ON : WebSettingsCompat.FORCE_DARK_OFF);
            if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK_STRATEGY)) {
                WebSettingsCompat.setForceDarkStrategy(s, WebSettingsCompat.DARK_STRATEGY_PREFER_WEB_THEME_OVER_USER_AGENT_DARKENING);
            }
            return true;
        } catch (Throwable t) {
            dark = false;
            return false;
        }
    }

    /** Non manda l'intestazione X-Requested-With (col nome dell'app) a nessun sito. */
    static boolean hideRequestedWith(WebSettings s) {
        if (!canHideRequestedWith()) return false;
        try {
            WebSettingsCompat.setRequestedWithHeaderOriginAllowList(s, Collections.<String>emptySet());
            return true;
        } catch (Throwable t) {
            requestedWith = false;
            return false;
        }
    }
}
