// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.browser;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 0.3.6: modalità officina COMUNE a tutte le app MG4 (regola officina comune). Non esiste piu' l'officina propria del
 * browser: c'e' solo quella comune, uguale in tutte le app.
 * <ul>
 * <li>Settings.Global "mg4_officina_fino" = ora di fine in millisecondi UTC, scritta come testo. Vuota, "0", non numerica
 * o gia' passata = officina spenta.</li>
 * <li>Settings.Global "mg4_officina_da" = pacchetto dell'app che l'ha cambiata (solo per i log).</li>
 * <li>Meta-data "mg4.officina_comune" = 1 nel manifest.</li>
 * </ul>
 * Qualunque app MG4 (e lo Store) la accende e la spegne per tutte. In officina il browser: niente aggiornamenti del motore
 * web (ne' in Wi-Fi ne' con i dati), niente novita' ne' altri popup non chiesti, niente elenco anti-pubblicita' del
 * giorno, invii automatici dei log in coda. Alla fine riparte tutto da solo.
 * <p>
 * Settings.Global si puo' leggere anche prima dello sblocco; le preferenze (memoria CE) si leggono solo nel passaggio
 * dalla vecchia officina e nei log dello stato, e il browser non parte mai prima dello sblocco (nessun ricevitore di
 * avvio, non e' directBootAware).
 */
final class Officina {
    static final String CHIAVE_FINO = "mg4_officina_fino";
    static final String CHIAVE_DA = "mg4_officina_da";
    /** Preferenza della vecchia officina propria (0.3.5): si passa alla chiave comune e poi si cancella. */
    static final String VECCHIA_PREF = "officina_fino";
    static final long GIORNO = 24 * 3600_000L;
    static final String STORE_PKG = "com.mg4.store";

    private Officina() {}

    // ---------------------------------------------------------------- regole pure (prove senza Android)

    /** Ora di fine scritta nella chiave: 0 se vuota, "0", non numerica o non positiva. */
    static long fineComune(String v) {
        if (v == null) return 0;
        try {
            long n = Long.parseLong(v.trim());
            return n > 0 ? n : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    static boolean attiva(long now, long fine) {
        return fine > 0 && now < fine;
    }

    /**
     * Passaggio dalla vecchia officina propria: se era ancora attiva e finisce DOPO quella comune gia' scritta, ritorna
     * l'ora da scrivere nella chiave comune; altrimenti 0 (non si scrive niente).
     */
    static long daPassare(long now, long vecchia, long comune) {
        if (!attiva(now, vecchia)) return 0;
        return vecchia > comune ? vecchia : 0;
    }

    /** Testo dello stato per il log: "accesa da X fino al D", "spenta (Termina da X)", "spenta (scaduta)", "spenta". */
    static String stato(long now, String valore, String da) {
        long f = fineComune(valore);
        String chi = da == null || da.trim().isEmpty() ? "?" : da.trim();
        if (attiva(now, f)) return "accesa da " + chi + " fino al " + data(f);
        if (f > 0) return "spenta (scaduta)";
        if (valore != null && "0".equals(valore.trim())) return "spenta (Termina da " + chi + ")";
        return "spenta";
    }

    static String data(long ms) {
        return new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(new Date(ms));
    }

    /** Giorno e ora per le impostazioni ("Attiva fino al <giorno> alle <ora>"), numeri con Locale.US. */
    static String giorno(long ms) {
        return new SimpleDateFormat("dd/MM", Locale.US).format(new Date(ms));
    }

    static String ora(long ms) {
        return new SimpleDateFormat("HH:mm", Locale.US).format(new Date(ms));
    }

    // ---------------------------------------------------------------- stato sull'auto

    static String valore(Context c) {
        try {
            return Settings.Global.getString(c.getContentResolver(), CHIAVE_FINO);
        } catch (Throwable e) {
            return null;
        }
    }

    static String da(Context c) {
        try {
            return Settings.Global.getString(c.getContentResolver(), CHIAVE_DA);
        } catch (Throwable e) {
            return null;
        }
    }

    /** Ora di fine se attiva, altrimenti 0. */
    static long fine(Context c) {
        long f = fineComune(valore(c));
        return attiva(System.currentTimeMillis(), f) ? f : 0;
    }

    static boolean attiva(Context c) {
        return fine(c) > 0;
    }

    /** Il browser puo' scrivere la chiave comune? (WRITE_SECURE_SETTINGS, data dalla firma di piattaforma) */
    static boolean puoScrivere(Context c) {
        try {
            return c.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable e) {
            return false;
        }
    }

    private static boolean scrivi(Context c, String fino, String perche) {
        try {
            boolean a = Settings.Global.putString(c.getContentResolver(), CHIAVE_FINO, fino);
            try {   // chi l'ha cambiata: solo per i log, facoltativa
                Settings.Global.putString(c.getContentResolver(), CHIAVE_DA, c.getPackageName());
            } catch (Throwable ignored) {
            }
            if (a) return true;
            Diag.line("officina.stato", perche + " · NON scritta (Android ha rifiutato la chiave)");
        } catch (Throwable e) {
            Diag.line("officina.stato", perche + " · NON scritta (" + e.getClass().getSimpleName()
                    + ": manca WRITE_SECURE_SETTINGS o la firma di piattaforma)");
        }
        return false;
    }

    /** «Attiva»: scrive la fine per tutte le app MG4. false se non si puo' scrivere. */
    static boolean avvia(Context c, int giorni) {
        long end = System.currentTimeMillis() + giorni * GIORNO;
        return scrivi(c, String.valueOf(end), "Attiva per " + giorni + (giorni == 1 ? " giorno" : " giorni"));
    }

    /** «Termina»: scrive "0" per tutte le app MG4. */
    static boolean termina(Context c) {
        return scrivi(c, "0", "Termina");
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("browser", Context.MODE_PRIVATE);
    }

    /**
     * Passaggio dalla vecchia officina propria (0.3.5): se era attiva, la sua fine va nella chiave comune (solo se piu'
     * lontana di quella gia' scritta); poi il vecchio stato si cancella. Si chiama dall'attivita', a utente sbloccato.
     */
    static void passaggio(Context c) {
        SharedPreferences p = prefs(c);
        if (!p.contains(VECCHIA_PREF)) return;
        long vecchia = p.getLong(VECCHIA_PREF, 0);
        long now = System.currentTimeMillis();
        long scrivere = daPassare(now, vecchia, fineComune(valore(c)));
        String esito;
        if (scrivere > 0) {
            esito = scrivi(c, String.valueOf(scrivere), "passaggio dalla vecchia officina")
                    ? "fine " + data(scrivere) + " scritta nella chiave comune"
                    : "fine " + data(scrivere) + " NON scritta (permesso mancante)";
        } else {
            esito = attiva(now, vecchia) ? "niente da scrivere (la chiave comune finisce dopo)" : "era già spenta";
        }
        p.edit().remove(VECCHIA_PREF).apply();
        Diag.line("officina.passaggio", "vecchia officina del browser tolta · " + esito);
    }

    /**
     * Riga "officina.stato" una volta per cambio; mentre e' attiva al massimo una riga al giorno. La prima volta che il
     * browser la vede spenta non scrive niente (c'e' gia' verifica.officina).
     */
    static void registraStato(Context c) {
        SharedPreferences p = prefs(c);
        long now = System.currentTimeMillis();
        String v = valore(c);
        boolean on = attiva(now, fineComune(v));
        String chiave = on ? "accesa " + fineComune(v) : "spenta";
        String prima = p.getString("officina_stato", null);
        String oggi = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(now));
        if (!chiave.equals(prima)) {
            if (prima != null || on) Diag.line("officina.stato", stato(now, v, da(c)));
            p.edit().putString("officina_stato", chiave).putString("officina_stato_giorno", oggi).apply();
        } else if (on && !oggi.equals(p.getString("officina_stato_giorno", ""))) {
            Diag.line("officina.stato", "ancora " + stato(now, v, da(c)));
            p.edit().putString("officina_stato_giorno", oggi).apply();
        }
    }

    /** Segue dal vivo la chiave comune. Ritorna l'osservatore da togliere con smetti(), o null se non si puo'. */
    static ContentObserver osserva(Context c, Runnable cambio) {
        try {
            ContentObserver o = new ContentObserver(new Handler(Looper.getMainLooper())) {
                @Override
                public void onChange(boolean self) {
                    cambio.run();
                }
            };
            c.getContentResolver().registerContentObserver(Settings.Global.getUriFor(CHIAVE_FINO), false, o);
            return o;
        } catch (Throwable e) {
            Diag.line("officina", "cambi della chiave comune non seguiti (" + e.getClass().getSimpleName() + ")");
            return null;
        }
    }

    static void smetti(Context c, ContentObserver o) {
        if (o == null) return;
        try {
            c.getContentResolver().unregisterContentObserver(o);
        } catch (Throwable ignored) {
        }
    }
}
