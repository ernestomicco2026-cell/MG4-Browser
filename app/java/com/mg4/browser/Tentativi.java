// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.browser;

import java.util.Map;
import java.util.TreeMap;

/**
 * 0.3.4: regola dei tentativi per i pezzi della WebView, in Java puro (nessuna classe Android) cosi' si prova sul
 * computer con {@code tools/prove.sh}.
 * <p>
 * Ogni pezzo ha 6 tentativi (il primo + 5 con le attese {@link #ATTESE}). Si riprovano la rete caduta e gli errori
 * HTTP passeggeri: 408, 429, 5xx e, dalla 0.3.4, anche 403 e 404 (il 13/12 un 404 passeggero del server ha fermato
 * una SWI69 al pezzo 6, che un'altra auto aveva scaricato bene poco prima). Solo dopo l'ultimo tentativo fallito il
 * pezzo e' "non riuscito". Gli altri codici HTTP fermano subito.
 */
final class Tentativi {
    /** Attese prima dei nuovi tentativi dello stesso pezzo (secondi): 5 tentativi oltre il primo. */
    static final int[] ATTESE = {5, 15, 30, 60, 120};

    private Tentativi() {}

    static int massimo() {
        return ATTESE.length + 1;
    }

    /** Errore che si riprova: 0 = rete, poi 403, 404, 408, 429 e tutti i 5xx. */
    static boolean passeggero(int http) {
        return http == 0 || http == 403 || http == 404 || http == 408 || http == 429 || http / 100 == 5;
    }

    /** Il server ha accettato la ripresa da {@code from}: risposta 206 con Content-Range che parte da li'. */
    static boolean rangeAccettato(long from, int http, String contentRange) {
        return http == 206 && contentRange != null && contentRange.trim().startsWith("bytes " + from + "-");
    }

    /** Un tentativo andato male che si puo' riprovare. {@code http} e' 0 per la rete, -2 per lo SHA-256 sbagliato. */
    static final class Riprova extends Exception {
        private static final long serialVersionUID = 1L;
        final String why;
        final int http;

        Riprova(String why, int http) {
            super(why, null, false, false);
            this.why = why;
            this.http = http;
        }
    }

    /** Tutti i tentativi del pezzo sono andati male. */
    static final class Finiti extends Exception {
        private static final long serialVersionUID = 1L;
        final String why;
        /** Codice dell'ultimo errore: 0 rete, -2 SHA-256, altrimenti HTTP. */
        final int http;
        /** Tutti i tentativi hanno dato HTTP 404: il pezzo forse manca davvero sul server. */
        final boolean sempre404;

        Finiti(String why, int http, boolean sempre404) {
            super(why, null, false, false);
            this.why = why;
            this.http = http;
            this.sempre404 = sempre404;
        }
    }

    /** Un tentativo: ritorna a pezzo completo e controllato; Riprova se va rifatto; ogni altra eccezione ferma. */
    interface Prova {
        void una() throws Riprova, Exception;
    }

    /** Attesa prima del tentativo {@code prossimo} di {@code max} (sul telefono: Thread.sleep e avviso a schermo). */
    interface Attesa {
        void aspetta(int prossimo, int max, int secondi) throws Exception;
    }

    /** Byte del pezzo arrivati finora (per le righe di log). */
    interface Arrivati {
        long byteArrivati();
    }

    /** Riga di log (sul telefono: Diag.line("webview.pezzo", ...)). */
    interface Registro {
        void riga(String testo);
    }

    /**
     * Conteggi per la riga verifica.webview: solo numeri, nessun indirizzo. Un pezzo conta una volta per ogni tipo
     * di errore che ha avuto (es. 2 tentativi falliti per 404 = 1 pezzo con 404).
     */
    static final class Conti {
        int pezziOk, pezziConPiuTentativi, pezziNonRiusciti;
        final Map<String, Integer> perErrore = new TreeMap<>();

        synchronized void pezzo(int tentativi, java.util.Set<String> errori, boolean riuscito) {
            if (riuscito) pezziOk++;
            else pezziNonRiusciti++;
            if (tentativi > 1) pezziConPiuTentativi++;
            for (String e : errori) {
                Integer n = perErrore.get(e);
                perErrore.put(e, n == null ? 1 : n + 1);
            }
        }

        synchronized String testo() {
            StringBuilder sb = new StringBuilder();
            sb.append("pezzi ok ").append(pezziOk).append(" · con più tentativi ").append(pezziConPiuTentativi);
            if (pezziNonRiusciti > 0) sb.append(" · non riusciti ").append(pezziNonRiusciti);
            if (!perErrore.isEmpty()) {
                sb.append(" · errori:");
                boolean first = true;
                for (Map.Entry<String, Integer> e : perErrore.entrySet()) {
                    sb.append(first ? " " : ", ").append(e.getKey()).append(" in ").append(e.getValue())
                            .append(e.getValue() == 1 ? " pezzo" : " pezzi");
                    first = false;
                }
            }
            return sb.toString();
        }
    }

    /** Nome breve dell'errore per i conteggi: "HTTP 404", "rete", "sha256", "SocketTimeoutException"... */
    static String tipo(Riprova r) {
        if (r.http == -2) return "sha256";
        if (r.http > 0) return "HTTP " + r.http;
        return r.why;
    }

    /**
     * Scarica un pezzo con i tentativi della regola. Ritorna quanti tentativi sono serviti; lancia Finiti dopo
     * l'ultimo tentativo fallito. Le righe di log hanno la stessa forma della 0.3.3.
     */
    static int esegui(String which, long size, Prova p, Arrivati arrivati, Attesa a, Registro log, Conti conti)
            throws Finiti, Exception {
        int max = massimo();
        java.util.Set<String> errori = new java.util.TreeSet<>();
        boolean sempre404 = true;
        for (int attempt = 1; ; attempt++) {
            Riprova r;
            try {
                p.una();
                if (conti != null) conti.pezzo(attempt, errori, true);
                return attempt;
            } catch (Riprova x) {
                r = x;
            }
            errori.add(tipo(r));
            if (r.http != 404) sempre404 = false;
            String base = which + " · tentativo " + attempt + "/" + max + " · " + r.why
                    + " · ricevuti " + arrivati.byteArrivati() + "/" + size + " byte";
            if (attempt >= max) {
                log.riga(base + " · tentativi finiti");
                if (conti != null) conti.pezzo(attempt, errori, false);
                throw new Finiti(r.why, r.http, sempre404);
            }
            int wait = ATTESE[attempt - 1];
            log.riga(base + " · riprovo tra " + wait + " s");
            a.aspetta(attempt + 1, max, wait);
        }
    }
}
