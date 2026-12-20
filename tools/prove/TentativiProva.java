// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.browser;

import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Prova senza Android della regola dei tentativi (0.3.4). Usa la classe vera {@link Tentativi} con un server finto
 * che risponde con i codici scelti. Si lancia con tools/prove.sh; finisce con "TUTTO OK" o esce con errore.
 */
public final class TentativiProva {
    private static int failures;

    /** Server finto: una risposta per tentativo ("200", "206", "404", "500", "rete", "meta" = metà pezzo poi cade). */
    static final class Server {
        final byte[] file;
        final List<String> risposte;
        final List<Long> richiesteDa = new ArrayList<>();
        int n;

        Server(byte[] file, String... risposte) {
            this.file = file;
            this.risposte = new ArrayList<>(Arrays.asList(risposte));
        }
    }

    /** Pezzo in arrivo, come Part di WebViewUpdate: byte scritti al loro posto e SHA-256 parziale. */
    static final class Pezzo {
        final byte[] scritto;
        final MessageDigest md;
        long got;
        long scrittiInTutto;   // per controllare che una ripresa non riscarichi tutto

        Pezzo(int size) throws Exception {
            scritto = new byte[size];
            md = MessageDigest.getInstance("SHA-256");
        }

        void reset() {
            got = 0;
            md.reset();
        }
    }

    /** Un tentativo, con la stessa logica di WebViewUpdate.fetch (Range, 206/200, errori passeggeri). */
    static void fetch(Server s, Pezzo p) throws Tentativi.Riprova {
        String r = s.risposte.get(Math.min(s.n, s.risposte.size() - 1));
        s.n++;
        long from = p.got;
        s.richiesteDa.add(from);
        if (r.equals("rete")) throw new Tentativi.Riprova("rete", 0);
        if (!r.equals("200") && !r.equals("206") && !r.equals("meta")) {
            int code = Integer.parseInt(r);
            if (Tentativi.passeggero(code)) throw new Tentativi.Riprova("HTTP " + code, code);
            throw new IllegalStateException("HTTP " + code + " non passeggero");
        }
        int code = r.equals("206") && from > 0 ? 206 : 200;
        String range = code == 206 ? "bytes " + from + "-" + (s.file.length - 1) + "/" + s.file.length : null;
        long start = 0;
        if (from > 0) {
            if (Tentativi.rangeAccettato(from, code, range)) start = from;
            else p.reset();
        }
        long end = r.equals("meta") ? s.file.length / 2 : s.file.length;
        for (long i = start == 0 ? p.got : start; i < end; i++) {
            p.scritto[(int) i] = s.file[(int) i];
            p.md.update(s.file[(int) i]);
            p.got++;
            p.scrittiInTutto++;
        }
        if (p.got < s.file.length) throw new Tentativi.Riprova("ProtocolException", 0);
    }

    static final class Risultato {
        int tentativi = -1;
        Tentativi.Finiti finiti;
        final List<Integer> attese = new ArrayList<>();
        final List<String> righe = new ArrayList<>();
        Pezzo pezzo;
        Server server;
        Tentativi.Conti conti = new Tentativi.Conti();
    }

    static Risultato scarica(String... risposte) throws Exception {
        byte[] file = new byte[1000];
        for (int i = 0; i < file.length; i++) file[i] = (byte) (i * 7 + 3);
        String sha = hex(MessageDigest.getInstance("SHA-256").digest(file));
        Risultato out = new Risultato();
        Server s = new Server(file, risposte);
        Pezzo p = new Pezzo(file.length);
        out.pezzo = p;
        out.server = s;
        try {
            out.tentativi = Tentativi.esegui("6/31", file.length, () -> {
                fetch(s, p);
                if (!hex(p.md.digest()).equalsIgnoreCase(sha)) {
                    p.reset();
                    throw new Tentativi.Riprova("sha256 NON corrisponde", -2);
                }
            }, () -> p.got, (next, max, wait) -> out.attese.add(wait), out.righe::add, out.conti);
        } catch (Tentativi.Finiti f) {
            out.finiti = f;
        }
        if (out.finiti == null && !Arrays.equals(p.scritto, file)) fail("il pezzo scritto non è uguale al file");
        return out;
    }

    public static void main(String[] a) throws Exception {
        // 1. 404 poi 200: riesce al secondo tentativo
        Risultato r = scarica("404", "200");
        check("404 poi 200: riesce", r.finiti == null && r.tentativi == 2);
        check("404 poi 200: un'attesa di 5 s", r.attese.equals(Arrays.asList(5)));
        check("404 poi 200: riga di log come la 0.3.3",
                r.righe.get(0).equals("6/31 · tentativo 1/6 · HTTP 404 · ricevuti 0/1000 byte · riprovo tra 5 s"));

        // 2. 404 per 6 volte: non riesce, 6 tentativi, "sempre 404"
        r = scarica("404", "404", "404", "404", "404", "404", "200");
        check("404 ×6: non riesce", r.finiti != null && r.finiti.http == 404 && r.finiti.sempre404);
        check("404 ×6: 6 tentativi fatti", r.server.n == 6);
        check("404 ×6: attese 5, 15, 30, 60, 120", r.attese.equals(Arrays.asList(5, 15, 30, 60, 120)));
        check("404 ×6: ultima riga 'tentativi finiti'", r.righe.get(r.righe.size() - 1).endsWith("tentativi finiti")
                && r.righe.get(r.righe.size() - 1).startsWith("6/31 · tentativo 6/6 · HTTP 404"));
        check("404 ×6: conteggi", r.conti.testo().equals("pezzi ok 0 · con più tentativi 1 · non riusciti 1 · errori: HTTP 404 in 1 pezzo"));

        // 3. 200 subito: un tentativo, nessuna attesa
        r = scarica("200");
        check("200 subito: riesce al primo", r.finiti == null && r.tentativi == 1 && r.attese.isEmpty());
        check("200 subito: conteggi", r.conti.testo().equals("pezzi ok 1 · con più tentativi 0"));

        // 4. 500 poi 200
        r = scarica("500", "200");
        check("500 poi 200: riesce", r.finiti == null && r.tentativi == 2);

        // 5. ripresa di un pezzo a metà: il server accetta Range (206) e si continua da dove si era arrivati
        r = scarica("meta", "206");
        check("ripresa a metà: riesce", r.finiti == null && r.tentativi == 2);
        check("ripresa a metà: seconda richiesta dal byte 500", r.server.richiesteDa.equals(Arrays.asList(0L, 500L)));
        check("ripresa a metà: nessun byte riscaricato", r.pezzo.scrittiInTutto == 1000);

        // 5b. stessa cosa ma il server risponde 200 (come oggi il Worker): si riparte da zero e il pezzo è giusto
        r = scarica("meta", "200");
        check("ripresa non accettata: riesce ripartendo da zero", r.finiti == null && r.pezzo.scrittiInTutto == 1500);

        // altre regole
        r = scarica("403", "rete", "429", "503", "200");
        check("403, rete, 429, 503 poi 200: riesce al quinto", r.finiti == null && r.tentativi == 5);
        check("403, rete, 429, 503: conteggi per errore", r.conti.testo().equals(
                "pezzi ok 1 · con più tentativi 1 · errori: HTTP 403 in 1 pezzo, HTTP 429 in 1 pezzo, HTTP 503 in 1 pezzo, rete in 1 pezzo"));
        r = scarica("404", "404", "500", "404", "404", "404");
        check("404 misti a 500: non riesce ma non è 'sempre 404'", r.finiti != null && !r.finiti.sempre404);
        boolean stop = false;
        try {
            scarica("401");
        } catch (IllegalStateException e) {
            stop = true;
        }
        check("401 non si riprova: ferma subito", stop);
        check("codici passeggeri", Tentativi.passeggero(0) && Tentativi.passeggero(403) && Tentativi.passeggero(404)
                && Tentativi.passeggero(408) && Tentativi.passeggero(429) && Tentativi.passeggero(500)
                && Tentativi.passeggero(599) && !Tentativi.passeggero(400) && !Tentativi.passeggero(401)
                && !Tentativi.passeggero(410) && !Tentativi.passeggero(200));
        check("Range: 206 giusto", Tentativi.rangeAccettato(500, 206, "bytes 500-999/1000"));
        check("Range: 206 da un altro byte", !Tentativi.rangeAccettato(500, 206, "bytes 0-999/1000"));
        check("Range: 200", !Tentativi.rangeAccettato(500, 200, null));

        if (failures > 0) {
            System.out.println("PROVE TENTATIVI: " + failures + " ERRORI");
            System.exit(1);
        }
        System.out.println("PROVE TENTATIVI: TUTTO OK");
    }

    static void check(String nome, boolean ok) {
        System.out.println((ok ? "  ✓ " : "  ✗ ") + nome);
        if (!ok) failures++;
    }

    static void fail(String why) {
        System.out.println("  ✗ " + why);
        failures++;
    }

    static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format(java.util.Locale.US, "%02x", x));
        return sb.toString();
    }
}
