// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.browser;

/**
 * Prove senza Android (0.3.5): regola in marcia (RegolaMarcia), modalità officina (Officina, solo le regole pure) e
 * finestra delle novità (Novita). Si lancia con tools/prove.sh; finisce con "TUTTO OK" o esce con errore.
 */
public final class RegoleProva {
    private static int failures;

    public static void main(String[] a) {
        // --- in marcia
        RegolaMarcia.Esito e = RegolaMarcia.decidi(true, false, true);
        check("marcia, voce spenta: pagina ferma", e.pagineFerme && !e.banner && e.videoFermi);
        e = RegolaMarcia.decidi(true, true, true);
        check("marcia, voce accesa: pagina libera, banner sì, video fermi", !e.pagineFerme && e.banner && e.videoFermi);
        e = RegolaMarcia.decidi(true, true, false);
        check("marcia, voce accesa ma motore web vecchio: pagina ferma, video fermi", e.pagineFerme && !e.banner && e.videoFermi);
        e = RegolaMarcia.decidi(false, true, true);
        check("auto ferma, voce accesa: niente blocchi né banner", !e.pagineFerme && !e.banner && !e.videoFermi);
        e = RegolaMarcia.decidi(false, false, false);
        check("auto ferma, voce spenta: niente blocchi", !e.pagineFerme && !e.banner && !e.videoFermi);
        boolean always = true;
        for (boolean v : new boolean[]{false, true})
            for (boolean f : new boolean[]{false, true}) always &= RegolaMarcia.decidi(true, v, f).videoFermi;
        check("in marcia i video sono fermi in tutti i casi", always);

        // --- officina
        long now = 1_800_000_000_000L, h = 3600_000L;
        check("chiave comune vuota o assente = nessuna", Officina.fineComune(null) == 0 && Officina.fineComune("") == 0
                && Officina.fineComune("  ") == 0);
        check("chiave comune 0, negativa o non numerica = nessuna", Officina.fineComune("0") == 0
                && Officina.fineComune("-5") == 0 && Officina.fineComune("domani") == 0);
        check("chiave comune con l'ora di fine", Officina.fineComune(" " + (now + h) + " ") == now + h);
        check("nessuna officina", !Officina.attiva(now, 0, 0) && "spenta".equals(Officina.chi(now, 0, 0)));
        check("solo la sua", Officina.attiva(now, now + h, 0) && "sua".equals(Officina.chi(now, now + h, 0)));
        check("solo quella comune", Officina.attiva(now, 0, now + h) && "comune".equals(Officina.chi(now, 0, now + h)));
        check("tutte e due: vale la fine più lontana", Officina.attiva(now, now + h, now + 5 * h)
                && Officina.fine(now, now + h, now + 5 * h) == now + 5 * h);
        check("comune passata = nessuna", !Officina.attiva(now, 0, now - 1));
        check("sua scaduta = nessuna (anche dopo un riavvio: l'ora è assoluta)", !Officina.attiva(now, now - h, 0));
        check("1/3/7 giorni", Officina.GIORNO * 7 == 7 * 24 * h);

        // --- novità
        check("novità: già vista", "già vista".equals(Novita.decidi(true, 8, 8, false, false, false, true)));
        check("novità: prima installazione = mai", "prima installazione".equals(Novita.decidi(false, 0, 8, false, false, false, true)));
        check("novità: dopo l'aggiornamento si mostra", Novita.MOSTRA.equals(Novita.decidi(true, 7, 8, false, false, false, true)));
        check("novità: dopo l'aggiornamento da una versione senza novità", Novita.MOSTRA.equals(Novita.decidi(true, 0, 8, false, false, false, true)));
        check("novità: rimandata in marcia", Novita.decidi(true, 7, 8, true, false, false, true).startsWith("rimandata: in marcia"));
        check("novità: rimandata in officina", Novita.decidi(true, 7, 8, false, true, false, true).startsWith("rimandata: modalità officina"));
        check("novità: rimandata durante una chiamata", Novita.decidi(true, 7, 8, false, false, true, true).startsWith("rimandata: chiamata"));
        check("novità: rimandata col browser non davanti", Novita.decidi(true, 7, 8, false, false, false, false).startsWith("rimandata: browser"));

        if (failures > 0) {
            System.out.println("PROVE REGOLE 0.3.5: " + failures + " ERRORI");
            System.exit(1);
        }
        System.out.println("PROVE REGOLE 0.3.5: TUTTO OK");
    }

    static void check(String nome, boolean ok) {
        System.out.println((ok ? "  ✓ " : "  ✗ ") + nome);
        if (!ok) failures++;
    }
}
