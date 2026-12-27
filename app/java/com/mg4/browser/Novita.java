// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.browser;

/**
 * 0.3.5, regola comune del 20/12: finestra delle novita' dopo un aggiornamento (riquadro al centro, modello
 * Confirm.notice() del launcher SWI68 2.0.x). Compare una volta per versione, solo dopo un aggiornamento (mai alla prima
 * installazione), mai in marcia, in officina, durante una chiamata o con il browser non davanti: allora si rimanda.
 * Java puro: si prova con tools/prove.sh.
 */
final class Novita {
    private Novita() {}

    static final String MOSTRA = "mostrata";

    /**
     * @param aggiornata l'app e' stata aggiornata (non solo installata)
     * @param vista      codice della versione di cui si sono gia' viste le novita' (0 = mai)
     * @param codice     codice della versione installata
     * @return MOSTRA, oppure il motivo per cui non si mostra ("già vista", "prima installazione", "rimandata: ...")
     */
    static String decidi(boolean aggiornata, int vista, int codice, boolean inMarcia, boolean officina,
                         boolean chiamata, boolean davanti) {
        if (vista >= codice) return "già vista";
        if (!aggiornata) return "prima installazione";
        if (inMarcia) return "rimandata: in marcia";
        if (officina) return "rimandata: modalità officina";
        if (chiamata) return "rimandata: chiamata in corso";
        if (!davanti) return "rimandata: browser non davanti";
        return MOSTRA;
    }
}
