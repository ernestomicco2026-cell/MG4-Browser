// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.browser;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 0.3.5: modalità officina. Attiva se e' attiva la sua (1/3/7 giorni, da Impostazioni → Sistema) OPPURE quella comune
 * di MG4 Store (Settings.Global "mg4_officina_fino" = ora di fine in millisecondi UTC, testo; vuota, 0 o passata =
 * nessuna). La sua non scrive la chiave comune. In officina: niente download da solo del motore web, niente elenco
 * anti-pubblicita' giornaliero, novita' rimandate, invii automatici dei log in coda. Alla scadenza torna tutto com'era,
 * anche dopo un riavvio (la scadenza e' un'ora assoluta).
 * <p>
 * Il browser non parte prima dello sblocco (niente LOCKED_BOOT_COMPLETED, non e' directBootAware): le preferenze si
 * leggono solo con l'utente sbloccato.
 */
final class Officina {
    static final String CHIAVE_COMUNE = "mg4_officina_fino";
    static final String PREF = "officina_fino";
    static final long GIORNO = 24 * 3600_000L;

    private Officina() {}

    // ---------------------------------------------------------------- regole pure (prove senza Android)

    /** Ora di fine della chiave comune: 0 se vuota, non numerica o non positiva. */
    static long fineComune(String v) {
        if (v == null) return 0;
        try {
            long n = Long.parseLong(v.trim());
            return n > 0 ? n : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    static boolean attiva(long now, long mia, long comune) {
        return (mia > 0 && now < mia) || (comune > 0 && now < comune);
    }

    /** "spenta", "sua", "comune" o "sua e comune". */
    static String chi(long now, long mia, long comune) {
        boolean m = mia > 0 && now < mia, s = comune > 0 && now < comune;
        return m && s ? "sua e comune" : m ? "sua" : s ? "comune" : "spenta";
    }

    /** Ora di fine che vale (la piu' lontana tra le due attive), 0 se spenta. */
    static long fine(long now, long mia, long comune) {
        long f = 0;
        if (mia > 0 && now < mia) f = mia;
        if (comune > 0 && now < comune) f = Math.max(f, comune);
        return f;
    }

    static String data(long ms) {
        return new SimpleDateFormat("dd/MM HH:mm", Locale.US).format(new Date(ms));
    }

    // ---------------------------------------------------------------- stato sull'auto

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("browser", Context.MODE_PRIVATE);
    }

    /** Fine della sua officina; se e' scaduta la toglie e lo scrive nel log. */
    static long mia(Context c) {
        long m = prefs(c).getLong(PREF, 0);
        if (m > 0 && System.currentTimeMillis() >= m) {
            prefs(c).edit().remove(PREF).apply();
            Diag.line("officina", "sua finita da sola alla scadenza (" + data(m) + ")");
            return 0;
        }
        return m;
    }

    static long comune(Context c) {
        try {
            return fineComune(Settings.Global.getString(c.getContentResolver(), CHIAVE_COMUNE));
        } catch (Throwable e) {
            return 0;
        }
    }

    static boolean attiva(Context c) {
        return attiva(System.currentTimeMillis(), mia(c), comune(c));
    }

    static String chi(Context c) {
        return chi(System.currentTimeMillis(), mia(c), comune(c));
    }

    static long fine(Context c) {
        return fine(System.currentTimeMillis(), mia(c), comune(c));
    }

    static void avvia(Context c, int giorni) {
        long end = System.currentTimeMillis() + giorni * GIORNO;
        prefs(c).edit().putLong(PREF, end).apply();
        Diag.line("officina", "sua accesa per " + giorni + (giorni == 1 ? " giorno" : " giorni") + " · fino al " + data(end));
    }

    static void termina(Context c) {
        prefs(c).edit().remove(PREF).apply();
        Diag.line("officina", "sua terminata a mano" + (comune(c) > System.currentTimeMillis() ? " · resta quella comune dello Store" : ""));
    }

    /** Segue i cambi della chiave comune. Ritorna l'osservatore da togliere con smetti(), o null se non si puo'. */
    static ContentObserver osserva(Context c, Runnable cambio) {
        try {
            ContentObserver o = new ContentObserver(new Handler(Looper.getMainLooper())) {
                @Override
                public void onChange(boolean self) {
                    cambio.run();
                }
            };
            c.getContentResolver().registerContentObserver(Settings.Global.getUriFor(CHIAVE_COMUNE), false, o);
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
