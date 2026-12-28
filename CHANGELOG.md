# MG4 Browser — versioni / changelog

[Italiano](#italiano) · [English](#english)

## Italiano

#### 0.3.6
- **Modalità officina comune** a tutte le app MG4, in Sistema: si accende e si spegne da qualunque app MG4. In officina
  il browser non aggiorna il motore web e non mostra finestre. Al posto della vecchia officina del browser.
- **Tema dal launcher**: con MG4 Launcher il browser passa da giorno a notte insieme al launcher; in Aspetto e lingua
  c'è la riga «Il tema segue MG4 Launcher». Le pagine web non cambiano.
- Il banner «In marcia» e il velo «Auto in movimento» restano visibili anche dopo un cambio di tema o di lingua.

#### 0.3.5
- Nuova voce **Usa il browser in marcia** in Video e schermo, spenta di serie: con un avviso da confermare, in marcia la
  pagina resta usabile con un banner in alto. I video in marcia restano fermi.
- **Modalità officina** in Sistema (1, 3 o 7 giorni), anche insieme a quella di MG4 Store.
- Finestra delle **novità** dopo un aggiornamento.

#### 0.3.4
- Il download del motore web riprova da solo anche gli errori 403 e 404 del server, fino a 6 tentativi per pezzo.
- X per chiudere menu, pannelli e impostazioni uguale a tutte le app MG4; nelle impostazioni la X sta a destra del titolo.
- Voce **Licenza** in Sistema: GPL-3.0 o successive, con il testo completo e le parti di terzi, anche senza internet.
- Icona chiara per il tema giorno, letta da launcher, Store e Task Manager.

#### 0.3.3
- La velocità per fermare i video arriva dall'auto, con il GPS solo di riserva; senza velocità l'auto vale in marcia.
- In marcia si fermano anche i video dentro le pagine (iframe) e sopra la pagina compare «Auto in movimento».
- La regola dei video non si può più spegnere.

#### 0.3.2
- La WebView e gli aggiornamenti si scaricano da soli solo in Wi-Fi; con i dati dell'auto chiede prima.
- Icona nuova come le altre app MG4.

#### 0.3.1
- Aggiornamento del motore web più robusto sulle reti lente: ogni pezzo si riprova da solo fino a 5 volte, riprendendo
  dal punto in cui si era fermato quando il server lo permette; intanto si può continuare a navigare.
- Elenco del blocco pubblicità: senza rete una sola riga di log al giorno.

#### 0.3.0
- **Impostazioni** nuove, come in tutte le app MG4: sei sezioni a sinistra (Navigazione, Privacy, Video e schermo,
  Motore web, Aspetto e lingua, Sistema), voci in riquadri, scelte a bottoni, **Disinstalla** in fondo a Sistema.
- **Pagine scure vere** di notte con la WebView 138 (con la WebView 66 resta il filtro di prima).
- Il browser non manda più ai siti il nome dell'app (intestazione X-Requested-With), con la WebView 138.
- **Blocco pubblicità aggiornabile**: l'elenco si scarica una volta al giorno dal repository.
- **Pagina iniziale modificabile**: riquadro **Aggiungi**, e con una pressione lunga rinomina, sposta a sinistra o a
  destra, togli.
- Domande di conferma nei colori MG4; con la WebView 66 le pagine scure di notte non lasciano più parti bianche;
  cambiando tema dalla pagina iniziale si resta sulla pagina iniziale.

#### 0.2.0
- Log automatici in caso di problemi (anonimi, si possono spegnere): crash, aggiornamento del motore web, pagine che si
  chiudono per un errore del motore. Pulsante **Invia log** nelle impostazioni.
- Se il motore che disegna le pagine si chiude, il browser non si chiude più: ricarica la pagina.
- Riconosciuto anche il software DBI68 (mercato turco), come SWI68.

#### 0.1.0
- Prima versione: schede, preferiti, cronologia, video a schermo intero, sito desktop, blocco pubblicità, ricerca a
  voce, aggiornamento del motore web (WebView 66 → 138) al primo avvio.

## English

#### 0.3.6
- **Service mode shared by all MG4 apps**, in System: it can be turned on and off from any MG4 app. In service mode the
  browser does not update the web engine and shows no windows. It replaces the browser's old service mode.
- **Theme from the launcher**: with MG4 Launcher the browser switches between day and night together with the
  launcher; Appearance and language shows «The theme follows MG4 Launcher». Web pages do not change.
- The «Driving» banner and the «Car in motion» veil stay visible after a theme or language change.

#### 0.3.5
- New **Use the browser while driving** option in Video and screen, off by default: after a notice to confirm, while
  driving the page stays usable with a banner at the top. Videos still stop while driving.
- **Service mode** in System (1, 3 or 7 days), also together with MG4 Store's one.
- **What's new** window after an update.

#### 0.3.4
- The web engine download now retries server errors 403 and 404 too, up to 6 attempts per piece.
- The X that closes the menu, panels and settings is the same as in every MG4 app; in settings it sits next to the title.
- **Licence** entry in System: GPL-3.0 or later, with the full text and third-party components, offline too.
- Light icon for the day theme, read by the launcher, Store and Task Manager.

#### 0.3.3
- The speed used to stop videos comes from the car, with GPS only as a backup; with no speed the car counts as moving.
- While driving, videos embedded in pages (iframes) stop too and «Car in motion» appears over the page.
- The video rule can no longer be switched off.

#### 0.3.2
- The WebView and updates download by themselves only on Wi-Fi; on the car's data it asks first.
- New icon like the other MG4 apps.

#### 0.3.1
- More robust web engine update on slow networks: each piece is retried automatically up to 5 times, resuming from
  where it stopped when the server allows it; meanwhile you can keep browsing.
- Ad-blocking list: without network, only one log line per day.


#### 0.3.0
- New **settings**, like every MG4 app: six sections on the left (Browsing, Privacy, Video and screen, Web engine,
  Appearance and language, System), items in boxes, choices as buttons, **Uninstall** at the bottom of System.
- **Real dark pages** at night with WebView 138 (with WebView 66 the previous filter stays).
- The browser no longer sends the app name to websites (X-Requested-With header), with WebView 138.
- **Updatable ad blocking**: the list is downloaded once a day from the repository.
- **Editable home page**: **Add** tile, and a long press renames, moves left or right, removes.
- Confirmation questions in the MG4 colours; with WebView 66 dark pages at night no longer leave white areas;
  changing theme from the home page now stays on the home page.

#### 0.2.0
- Automatic logs when something goes wrong (anonymous, can be turned off): crashes, web engine update, pages closing
  because of an engine error. **Send log** button in the settings.
- If the engine that draws the pages closes, the browser no longer closes too: it reloads the page.
- DBI68 software (Turkish market) is also recognised, as SWI68.

#### 0.1.0
- First version: tabs, bookmarks, history, full-screen video, desktop site, ad blocking, voice search, web engine
  update (WebView 66 → 138) on first launch.
