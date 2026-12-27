// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.browser;

/**
 * 0.3.5: cosa succede in marcia (Java puro, si prova con tools/prove.sh).
 * <ul>
 * <li>Voce «Usa il browser in marcia» spenta (di serie): come prima, pagine e iframe fermi, velo «Auto in movimento».</li>
 * <li>Voce accesa: pagine usabili, niente velo, banner «In marcia: attenzione alla guida».</li>
 * <li>I video si fermano sempre in marcia (regola fissa), anche negli iframe di altri siti e a schermo intero. Con la voce
 * accesa i video negli iframe si fermano con uno script in ogni riquadro, che serve la WebView aggiornata
 * (WebMessageListener e script all'avvio del documento): senza, si torna alle pagine ferme.</li>
 * </ul>
 * DriveGuard resta la sola fonte del movimento; qui non si tocca la soglia.
 */
final class RegolaMarcia {
    private RegolaMarcia() {}

    static final class Esito {
        final boolean pagineFerme, banner, videoFermi;
        final String perche;

        Esito(boolean pagineFerme, boolean banner, boolean videoFermi, String perche) {
            this.pagineFerme = pagineFerme;
            this.banner = banner;
            this.videoFermi = videoFermi;
            this.perche = perche;
        }
    }

    /**
     * @param inMarcia     DriveGuard dice che l'auto si muove (o che non c'e' nessuna fonte della velocita')
     * @param voceAccesa   voce «Usa il browser in marcia» accesa e confermata
     * @param videoIframe  la WebView sa fermare i video dentro gli iframe di altri siti senza fermare la pagina
     */
    static Esito decidi(boolean inMarcia, boolean voceAccesa, boolean videoIframe) {
        if (!inMarcia) return new Esito(false, false, false, "auto ferma");
        if (!voceAccesa) return new Esito(true, false, true, "voce spenta");
        if (!videoIframe) return new Esito(true, false, true, "voce accesa ma motore web vecchio: pagine ferme");
        return new Esito(false, true, true, "voce accesa");
    }
}
