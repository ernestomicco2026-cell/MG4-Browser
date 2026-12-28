// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.browser;

/**
 * Prove senza Android (0.3.5-0.3.6): regola in marcia (RegolaMarcia), officina comune (Officina, solo le regole pure),
 * tema dal launcher (Theme, solo la scelta della fonte) e finestra delle novità (Novita). Si lancia con tools/prove.sh; finisce con "TUTTO OK" o esce con errore.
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

        // --- officina comune (0.3.6)
        long now = 1_800_000_000_000L, h = 3600_000L;
        check("chiave vuota o assente = spenta", !Officina.attiva(now, Officina.fineComune(null))
                && !Officina.attiva(now, Officina.fineComune("")) && !Officina.attiva(now, Officina.fineComune("  ")));
        check("chiave \"0\" = spenta", !Officina.attiva(now, Officina.fineComune("0")));
        check("chiave non numerica o negativa = spenta", !Officina.attiva(now, Officina.fineComune("domani"))
                && !Officina.attiva(now, Officina.fineComune("-5")));
        check("chiave già passata = spenta", !Officina.attiva(now, Officina.fineComune(String.valueOf(now - 1))));
        check("chiave futura = accesa (anche con spazi)", Officina.attiva(now, Officina.fineComune(" " + (now + h) + " ")));
        check("scadenza: alla fine esatta è spenta", !Officina.attiva(now + h, now + h) && Officina.attiva(now + h - 1, now + h));
        check("passaggio: vecchia attiva, comune assente = si scrive la vecchia", Officina.daPassare(now, now + 5 * h, 0) == now + 5 * h);
        check("passaggio: vecchia più lontana della comune = si scrive la vecchia", Officina.daPassare(now, now + 5 * h, now + h) == now + 5 * h);
        check("passaggio: comune più lontana = non si scrive", Officina.daPassare(now, now + h, now + 5 * h) == 0);
        check("passaggio: vecchia già scaduta = non si scrive", Officina.daPassare(now, now - h, 0) == 0);
        check("passaggio: nessuna vecchia = non si scrive", Officina.daPassare(now, 0, 0) == 0);
        check("stato accesa: chi l'ha accesa e fino a quando", Officina.stato(now, String.valueOf(now + h), "com.mg4.store")
                .startsWith("accesa da com.mg4.store fino al "));
        check("stato «Termina»", "spenta (Termina da com.mg4.clima)".equals(Officina.stato(now, "0", "com.mg4.clima")));
        check("stato scaduta", "spenta (scaduta)".equals(Officina.stato(now, String.valueOf(now - h), "x")));
        check("stato vuota", "spenta".equals(Officina.stato(now, "", null)));
        check("date con Locale.US e cifre normali", Officina.data(0L).matches("\\d\\d/\\d\\d/\\d{4} \\d\\d:\\d\\d"));
        check("1/3/7 giorni", Officina.GIORNO * 7 == 7 * 24 * h);

        // --- tema dal launcher (0.3.6)
        check("tema: giorno dal launcher", Theme.FONTE_LAUNCHER.equals(Theme.fonte("giorno", Theme.NIGHT))
                && Theme.giorno("giorno", Theme.NIGHT, true));
        check("tema: notte dal launcher", Theme.FONTE_LAUNCHER.equals(Theme.fonte("notte", Theme.DAY))
                && !Theme.giorno("notte", Theme.DAY, false));
        check("tema: chiave vuota = scelta del browser", Theme.FONTE_APP.equals(Theme.fonte("", Theme.DAY))
                && Theme.giorno("", Theme.DAY, true));
        check("tema: valore strano = come senza launcher", Theme.FONTE_SISTEMA.equals(Theme.fonte("dark", Theme.AUTO))
                && !Theme.giorno("dark", Theme.AUTO, true) && Theme.giorno("dark", Theme.AUTO, false));
        check("tema: launcher assente + Automatico = sistema", Theme.FONTE_SISTEMA.equals(Theme.fonte(null, Theme.AUTO))
                && !Theme.giorno(null, Theme.AUTO, true));
        check("tema: launcher assente + Notte = scelta del browser", Theme.FONTE_APP.equals(Theme.fonte(null, Theme.NIGHT))
                && !Theme.giorno(null, Theme.NIGHT, false));
        check("tema: spazi intorno alla chiave", Theme.launcherDay(" notte ") == Boolean.FALSE);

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
            System.out.println("PROVE REGOLE 0.3.6: " + failures + " ERRORI");
            System.exit(1);
        }
        System.out.println("PROVE REGOLE 0.3.6: TUTTO OK");
    }

    static void check(String nome, boolean ok) {
        System.out.println((ok ? "  ✓ " : "  ✗ ") + nome);
        if (!ok) failures++;
    }
}
