# MG4 Browser — regole del progetto

## Che cos'è
- MG4 Browser (pacchetto `com.mg4.browser`) è un **browser unico** per l'infotainment MG4: SWI68, SWI69, SWI132,
  SWI133 e DBI68 (riconosciuto come SWI68). Il modello si riconosce da solo (`Firmware.java`).
- Al primo avvio aggiorna **Android System WebView** da 66 a 138 (l'ultima per Android 9). La WebView 138 sta **a pezzi
  nel repository Store** (`extra/webview/`, 31 pezzi da 8 MB + `webview.json`) e si scarica dal Worker "store" con la
  chiave dello Store (`tools/app-key.txt`). Non spostarla e non toccare il repository Store.
- In `releases/latest.json`: `version`, `apk` (`releases/MG4Browser-<versione>.apk`), `size`, `sha256`, `notes`.
- `releases/adblock.txt`: elenco del blocco pubblicità (un dominio per riga) che il browser scarica una volta al giorno
  da questo repository (serve il repository pubblico); se non lo trova usa quello dentro l'app (`AdBlock.java`).
- Impostazioni sul modello comune delle app MG4: sei sezioni (Navigazione, Privacy, Video e schermo, Motore web,
  Aspetto e lingua, Sistema), menu a sinistra con la versione in fondo, voci in riquadri, interruttori a destra,
  scelte a bottoni affiancati, Disinstalla in rosso in fondo a Sistema. Voci non supportate nascoste.
- Tema giorno/notte: con MG4 Launcher segue `mg4_tema` (0.3.6), altrimenti la scelta del browser o il sistema.

## Come rispondere
- Rispondere sempre in italiano, in modo semplice e leggibile.
- Se manca qualcosa (un file, un APK, il firmware, uno strumento), fermarsi e chiederlo a Ernesto. Non inventare, niente
  versioni di ripiego.

## Git e GitHub
- Niente va su GitHub (codice, APK, README, `releases/latest.json`) senza l'ok esplicito di Ernesto.
  Prima si consegna l'APK da provare, poi, solo dopo l'ok, commit e push.
- Messaggio di commit sempre `Aggiornamento`. Autore: `ernestomicco2026-cell <ernesto.micco@gmail.com>`.
  I dettagli vanno solo nel changelog del README.
- La Release su GitHub la crea da sola l'azione "Release automatica" (`.github/workflows/release-automatica.yml`)
  quando su main arriva un `releases/latest.json` nuovo: **non crearla a mano**. L'azione controlla `size` e `sha256`.
- Non toccare gli APK vecchi in `releases/` né le Release esistenti: restano tutti.

## File segreti ed esclusi da git
- `tools/android.jar`, `tools/d8.jar`, `tools/apksig.jar`, `tools/app-key.txt`, `tools/log-token.txt`,
  `tools/log-relay.txt` e ogni chiave/token sono esclusi da git (vedi `.gitignore`): mai committarli, mai stamparli,
  mai scriverli in file del repository.
- La chiave dei log (`tools/log-token.txt` o `MG4_LOG_TOKEN`) e l'indirizzo del ponte (`tools/log-relay.txt` o
  `MG4_LOG_RELAY`) servono SOLO a consegnare log al ponte Cloudflare: mai usarli per altro, mai verso api.github.com.
- `keys/platform.p12` (alias `platform`, password `android`) è la chiave di piattaforma comune delle app MG4.
- `keys/platform.p12` **NON sta nel repository** (decisione di Ernesto del 16/12, vale per tutti i progetti MG4): sta solo
  nell'Occorrente. Per compilare si copia da `ProgettiMG4/Launcher/SWI68/Occorrente/segreti/platform.p12` in `keys/`
  (esclusa da git). Mai committarla, mai generarne una nuova: con una firma diversa l'app non si aggiorna più.

## Log
- Cartella nel repository privato `mg4-launcher-logs`: `BROWSER-<modello>/<id>/<aaaa-mm-gg>/<hh-mm-ss>-<motivo>.txt`
  (modello SWI68/SWI69/SWI132/SWI133, UNK00 se non riconosciuto; id 8 esadecimali; motivo crash, render, webview,
  manuale). Date sempre con `Locale.US`.
- Mai nel log: indirizzi, domini, titoli, ricerche, testi scritti, cronologia, preferiti, cookie, dati dei moduli,
  account, messaggi delle eccezioni. Solo dati tecnici e codici di errore.
- Invio automatico al massimo ogni 10 minuti, spegnibile; "Invia log" a mano sempre.

## Testi e grafica
- Tutti i testi in 8 lingue (it, en, es, de, fr, pl, tr, pt) in `tools/i18n.py`: nessun testo scritto nel codice.
- Palette MG4 fissa in `Theme.java` (fonte: Theme.java del launcher SWI68), niente colori nuovi senza chiedere.
  Tema giorno/notte: `mg4_tema` del launcher se c'è (0.3.6), altrimenti scelta del browser o sistema.
- Nessun comando all'auto (solo letture). I video si fermano sopra gli 8 km/h: regola fissa, senza interruttore, anche
  con la voce «Usa il browser in marcia» (0.3.5, spenta di serie, con avviso da confermare: in marcia pagine libere e
  banner FF7A3D alto 40; senza WebView aggiornata pagine ferme come prima, `RegolaMarcia.java`). Velocità dal servizio dell'auto (vehiclecondition), GPS solo di riserva; senza
  nessuna fonte valida l'auto vale in marcia (`DriveGuard.java`).
- MG4Dash e MG4 Control sono GPLv3: solo come spunto, senza copiarne il codice.

## README
- Il README resta corto: in "Versioni" e "Changelog" c'è solo l'ultima versione. A ogni nuova versione la sezione precedente
  si sposta in cima a `CHANGELOG.md` (italiano e inglese), poi si scrive quella nuova.
- Changelog in italiano ("Versioni") e in inglese ("Changelog"), solo numeri di versione, niente date.

## A ogni nuova versione
- Alzare `VERSION_CODE` e `VERSION_NAME` in `version.properties`.
- Copiare l'APK firmato in `releases/MG4Browser-<versione>.apk` e aggiornare `releases/latest.json`
  (`version`, `apk`, `size`, `sha256` calcolati sull'APK finale, `notes` una frase in italiano).
- Aggiornare changelog (IT + EN) e, se cambia la grafica, gli screenshot in `screenshots/`.
- A ogni consegna (anche le prove) preparare `Occorrente-MG4Browser-<versione>.zip` con `Browser/Occorrente/`
  (HANDOFF.md aggiornato, consegne/, sorgenti/, tools/LEGGIMI.txt, prompt/), senza chiavi dentro.

## Prove (0.3.4)
- `tools/prove.sh`: regola dei tentativi dei pezzi della WebView (Java puro, `Tentativi.java`), righe SPDX in tutti i file
  di codice, testi in 8 lingue (`tools/i18n.py --controlla`, 0 problemi).
- `tools/robolectric/screenshot.sh`: screenshot Robolectric (principale, menu, schede, impostazioni, licenza; giorno e
  notte) in `build/screenshot/`, con le righe `verifica.*`. Gira su Android 15: la grafica nativa di Robolectric non
  funziona su Android 9.
- Regole comuni del 19/12: X piccola (cerchio 64, fondo chip, `ic_close` 30 colore text) a destra del titolo in menu,
  pannelli, impostazioni e testo della licenza; nella schermata principale niente X (resta la barra). Icona scura
  `ic_launcher` (android:icon) e chiara `ic_launcher_giorno` (meta-data `mg4.icona_giorno`), da `tools/make_icon.py`.
  Righe `verifica.tasti`, `verifica.licenza`, `verifica.icone`, `verifica.webview`.

## Officina comune e tema dal launcher (0.3.6)
- Modalità officina SOLO comune a tutte le app MG4 (la propria della 0.3.5 non c'è più: alla prima apertura la sua fine
  passa nella chiave comune se più lontana, poi `officina_fino` si cancella). Settings.Global `mg4_officina_fino` (fine
  in ms UTC come testo; vuota, 0, non numerica o passata = spenta) e `mg4_officina_da` (pacchetto, solo per i log),
  seguita con ContentObserver; meta-data `mg4.officina_comune`=1. Voce «Modalità officina (tutte le app MG4)» in
  Sistema: 1/3/7 giorni + «Attiva» con conferma, oppure «Attiva fino al … alle …» + «Termina» (scrive "0"); senza
  WRITE_SECURE_SETTINGS solo stato e «Apri MG4 Store» (`com.mg4.store`). In officina: niente aggiornamenti del motore
  web (neanche a mano: il download si ferma prima del pezzo dopo e prima di installare), niente novità né domande non
  chieste, elenco anti-pubblicità e log automatici rimandati. `Officina.java`, righe `officina.stato`, `verifica.officina`.
- Tema dal launcher: se Settings.Global `mg4_tema` vale `giorno`/`notte` decide MG4 Launcher (ContentObserver, cambio dal
  vivo senza riaprirsi tenendo impostazioni, pannelli, domande, novità e testo nella barra); in Aspetto e lingua la scelta
  si nasconde e c'è «Il tema segue MG4 Launcher» (la scelta resta salvata). Altrimenti come prima. Le pagine web non si
  toccano. `Theme.java` (fonte launcher / scelta dell'app / sistema), righe `tema.cambio`, `verifica.tema`.
- Dopo ogni ridisegno banner e velo della marcia si rimettono subito (`verifica.marcia`).
- «Salta questa versione»: il browser non si aggiorna da solo (lo fa MG4 Store): nel browser niente da fare.
- Novità dopo un aggiornamento: modello `Confirm.notice()` del launcher SWI68 2.0.x, `Novita.java`, `verifica.novita`.
- Nessun codice all'accensione (niente BOOT_COMPLETED / LOCKED_BOOT_COMPLETED, non directBootAware): niente letture CE
  prima dello sblocco (riga in `verifica.officina`).

## Come compilare
```bash
./build.sh
```
- Serve Java 17+ e Python 3, più `zip`, `unzip`, `curl`. La versione viene da `version.properties`.
- Se mancano `tools/android.jar`, `tools/d8.jar`, `tools/apksig.jar`, `tools/androidx-webkit.jar`,
  `tools/androidx-annotation.jar` o `tools/androidx-core-util.jar`, `build.sh` li scarica da Google (platform-28_r06,
  R8 8.5.35, apksig 8.5.2, androidx.webkit 1.12.1, androidx.annotation 1.3.0, Pair e ObjectsCompat da androidx.core
  1.1.0) e controlla lo SHA-256; se non ci riesce si ferma e dice quale file allegare.
- androidx.webkit serve per lo scuro nativo delle pagine e per togliere l'intestazione X-Requested-With: funziona solo
  con la WebView 138; con la 66 si usano i ripieghi (`WebFeatures.java`).
- `tools/app-key.txt` (chiave del Worker store, da `ProgettiMG4/mg4-store-app/tools`) serve per l'APK da consegnare.
  Dalla 0.3.3 senza chiave compila lo stesso (chiave vuota) e avvisa: quell'APK non scarica la WebView 138, è solo
  per prove. Senza chiave o indirizzo del ponte dei log compila lo stesso, ma avvisa che l'APK non invierà i log.
  I sorgenti generati con le chiavi si cancellano subito dopo la compilazione.
- Passaggi: testi (i18n.py) → aapt2 → javac (bytecode 8) → D8 → firma v1+v2 con `keys/platform.p12`.
- L'APK esce in `build/MG4Browser-<versione>.apk`.

## Licenza
- Licenza: GNU GPL-3.0 o successive (file `LICENSE`, paragrafo nel README, voce Licenza in Sistema, riga SPDX in cima
  ai file di codice): non toglierli. Il codice sorgente resta pubblico.
