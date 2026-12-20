// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.browser;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

/**
 * Regola delle app MG4 per gli scaricamenti grossi: in Wi-Fi da soli, con la connessione dati dell'auto solo dopo
 * l'ok. Wi-Fi = rete senza limiti (NOT_METERED) o trasporto Wi-Fi; tutto il resto, e i casi che non si capiscono,
 * valgono come dati. I file piccoli (elenco della WebView, blocco pubblicita', log) si scaricano sempre.
 */
final class Rete {
    private Rete() {}

    static final int NESSUNA = 0, WIFI = 1, DATI = 2;

    /** Preferenza "Con la connessione dati: chiedi prima" (accesa di serie). */
    static final String PREF_ASK = "data_ask";

    /** Tipo di rete adesso: WIFI, DATI o NESSUNA. Se non si riesce a capirlo vale DATI. */
    static int now(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return DATI;
            Network n = cm.getActiveNetwork();
            if (n == null) return NESSUNA;
            NetworkCapabilities nc = cm.getNetworkCapabilities(n);
            if (nc == null) return DATI;
            if (!nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return NESSUNA;
            if (nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
                    || nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return WIFI;
            return DATI;
        } catch (Throwable t) {
            return DATI;
        }
    }

    /** Come si e' riconosciuta la rete, per il log (solo dati tecnici). */
    static String how(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return "ConnectivityManager assente";
            Network n = cm.getActiveNetwork();
            if (n == null) return "nessuna rete attiva";
            NetworkCapabilities nc = cm.getNetworkCapabilities(n);
            if (nc == null) return "capacità non leggibili";
            return (nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) ? "NOT_METERED" : "a consumo")
                    + (nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ? " · TRANSPORT_WIFI"
                    : nc.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ? " · TRANSPORT_CELLULAR"
                    : nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ? " · TRANSPORT_ETHERNET" : " · altro");
        } catch (Throwable t) {
            return "errore " + t.getClass().getSimpleName();
        }
    }

    static String name(int type) {
        return type == WIFI ? "wifi" : type == DATI ? "dati" : "nessuna rete";
    }

    static boolean askOnData(Context c) {
        return prefs(c).getBoolean(PREF_ASK, true);
    }

    /**
     * Serve l'ok prima di scaricare qualcosa di grosso? Si' solo con la connessione dati, senza l'ok gia' dato e con la
     * domanda accesa. Senza rete no: li' decidono i nuovi tentativi del download.
     */
    static boolean needsOk(Context c, boolean dataOk) {
        return !dataOk && now(c) == DATI && askOnData(c);
    }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("browser", Context.MODE_PRIVATE);
    }
}
