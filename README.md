# MG4 Browser

<!-- AVVISO-INIZIO (nota temporanea, da rimuovere entro il 2026-12-30) -->
> **Due parole da chi fa queste app** 🙂
>
> Queste app MG4 le faccio nel tempo libero, per passione e senza guadagnarci niente: non sono un programmatore di mestiere, e anzi ci metto anche dei soldi miei. In queste settimane ci ho messo tante ore, tolte al riposo e alle mie cose.
>
> Un chiarimento sul codice, perché voglio essere trasparente. Una parte legata all'avvio del launcher era partita dal progetto di Skittle (MG4Dash): l'avevo riadattata, ma veniva dal suo. Lavorando con l'AI mi sono fidato in buona fede e non me ne sono accorto. È stato un mio errore e mi sono scusato con lui. Skittle è stato corretto e disponibile: appena me l'ha fatto notare ho tolto e riscritto quella parte, e ho messo tutte le app sotto licenza GPL-3.0 con il suo credito, d'accordo con lui. Una cosa ci tengo a dirla: lui non mi ha mai attaccato. Le accuse sono arrivate da qualche utente, ed è soprattutto questo che mi ha amareggiato.
>
> Quel codice era nel launcher, dalle versioni di fine ottobre (SWI68 0.9.6, SWI69 0.3.9, SWI132 0.2.6, SWI133 0.2.6) fino alle ultime prima dell'aggiornamento della licenza (SWI68 1.4.5, SWI69 0.7.5, SWI132 0.6.5, SWI133 0.6.4). Nelle versioni attuali non c'è più: SWI68 2.0.0 e SWI69/SWI132/SWI133 1.0.0. Chi è aggiornato è a posto.
>
> Dietro queste app ci sono io e basta, non un'azienda. Quando sbaglio lo ammetto e correggo subito, come ho fatto stavolta. Vado avanti volentieri, perché ci tengo. Le app restano gratuite e libere (GPL-3.0), e nessuno è obbligato a usarle: chi le installa lo fa a proprio rischio. Grazie di cuore a chi capisce com'è nata questa cosa.
>
> ---
>
> **A word from the person behind these apps** 🙂
>
> I make these MG4 apps in my free time, out of passion and without earning anything from it: I'm not a professional developer, and I actually spend my own money on it. These past weeks I've put in a lot of hours, taken from my rest and my own things.
>
> A note about the code, because I want to be transparent. A part tied to the launcher's startup had come from Skittle's project (MG4Dash): I had reworked it, but it came from his. Working with AI I trusted it in good faith and didn't notice. It was my mistake, and I apologised to him. Skittle was fair and helpful: as soon as he pointed it out, I removed and rewrote that part, and I moved all the apps to the GPL-3.0 licence with credit to him, in agreement with him. One thing I want to make clear: he never attacked me. The accusations came from a few users, and that's mostly what upset me.
>
> That code was in the launcher, from the late-October versions (SWI68 0.9.6, SWI69 0.3.9, SWI132 0.2.6, SWI133 0.2.6) up to the last ones before the licence update (SWI68 1.4.5, SWI69 0.7.5, SWI132 0.6.5, SWI133 0.6.4). It's no longer in the current versions: SWI68 2.0.0 and SWI69/SWI132/SWI133 1.0.0. If you're updated, you're fine.
>
> Behind these apps there's just me, not a company. When I make a mistake I admit it and fix it right away, as I did this time. I'll keep going gladly, because I care about it. The apps stay free and open (GPL-3.0), and no one is required to use them: anyone who installs them does so at their own risk. Thank you to everyone who understands the spirit of this.
<!-- AVVISO-FINE -->

<p align="center"><img src="screenshots/hero.png" alt="MG4 Browser per l'infotainment MG4, tema notte e giorno (simulazione) · MG4 Browser for the MG4 infotainment, night and day theme (mock-up)" width="100%"></p>

<p align="center">
<b>Browser per l'infotainment MG4: SWI68, SWI69, SWI132 e SWI133, con il motore web aggiornato</b><br>
<i>Web browser for the MG4 infotainment: SWI68, SWI69, SWI132 and SWI133, with an up-to-date web engine</i>
</p>

<p align="center">
<a href="releases/MG4Browser-0.3.3.apk"><img alt="Scarica / Download 0.3.3" src="https://img.shields.io/badge/Scarica%20%2F%20Download-0.3.3-2ea44f?style=for-the-badge&logo=android&logoColor=white"></a>
<a href="https://paypal.me/ErnestoMicco?locale.x=it_IT&country.x=IT"><img alt="Sostieni il progetto con PayPal · Support the project with PayPal" src="https://img.shields.io/badge/Sostieni%20%2F%20Support-PayPal-0070BA?style=for-the-badge&logo=paypal&logoColor=white"></a>
</p>

<p align="center">
🇮🇹 <a href="#italiano">Italiano</a> · 🇬🇧 <a href="#english">English</a> ·
<a href="#quale-versione-installare--which-version">Quale versione? / Which version?</a> ·
<a href="#versioni">Versioni</a> / <a href="#changelog">Changelog</a>
</p>

> [!CAUTION]
> **Progetto amatoriale, sperimentale e non ufficiale**: non è affiliato né approvato da MG Motor o SAIC Motor.
> Aggiorna un componente di sistema dell'infotainment (Android System WebView): installalo e usalo **a tuo rischio**.
> **Il browser va usato ad auto ferma.** I nomi MG / MG4 servono solo a indicare l'auto compatibile.
>
> **Hobby project, experimental and not official**: not affiliated with or endorsed by MG Motor or SAIC Motor. It
> updates a system component of the infotainment (Android System WebView): install and use it **at your own risk**.
> **Use the browser only with the car stopped.** The MG / MG4 names only identify the compatible car.

---

## Schermate / Screenshots

<table>
<tr>
<td width="50%" valign="top"><img src="screenshots/aggiornamento.png" alt="Aggiornamento del motore web" width="100%"><br>
<sub>Al primo avvio: <b>aggiornamento del motore web</b> (WebView 66 → 138) · <i>First launch: <b>web engine update</b> (WebView 66 → 138)</i></sub></td>
<td width="50%" valign="top"><img src="screenshots/dati-notte.png" alt="Domanda prima di scaricare con i dati" width="100%"><br>
<sub>Con i <b>dati dell'auto</b> chiede prima di scaricare, tema notte · <i>On the <b>car's data</b> it asks before downloading, night theme</i></sub></td>
</tr>
<tr>
<td width="50%" valign="top"><img src="screenshots/dati-giorno.png" alt="Domanda prima di scaricare con i dati" width="100%"><br>
<sub>La stessa domanda, tema giorno · <i>The same question, day theme</i></sub></td>
<td width="50%" valign="top"><img src="screenshots/schede.png" alt="Schede aperte" width="100%"><br>
<sub><b>Schede</b> aperte, tema notte · <i>Open <b>tabs</b>, night theme</i></sub></td>
</tr>
<tr>
<td width="50%" valign="top"><img src="screenshots/impostazioni.png" alt="Impostazioni" width="100%"><br>
<sub><b>Impostazioni</b> in sei sezioni, come tutte le app MG4, con la X a destra del titolo · <i><b>Settings</b> in six sections, like every MG4 app, with the X next to the title</i></sub></td>
<td width="50%" valign="top"><img src="screenshots/home.png" alt="Pagina iniziale" width="100%"><br>
<sub><b>Pagina iniziale</b> con i preferiti, tema giorno · <i><b>Home page</b> with bookmarks, day theme</i></sub></td>
</tr>
<tr>
<td width="50%" valign="top"><img src="screenshots/guida-notte.png" alt="Auto in movimento: pagina e video in pausa" width="100%"><br>
<sub><b>In marcia</b> (di serie): pagina e video fermi, anche quelli di altri siti · <i><b>Driving</b> (default): page and videos paused, embedded ones too</i></sub></td>
<td width="50%" valign="top"><img src="screenshots/impostazioni-video.png" alt="Video e schermo" width="100%"><br>
<sub><b>Video e schermo</b>: regola dei video fissa e voce «Usa il browser in marcia», spenta di serie · <i><b>Video and screen</b>: fixed video rule and the «Use the browser while driving» option, off by default</i></sub></td>
</tr>
<tr>
<td width="50%" valign="top"><img src="screenshots/conferma-marcia.png" alt="Conferma per l'uso in marcia" width="100%"><br>
<sub>Accendendo la voce compare un avviso; <b>Annulla</b> è la scelta di serie · <i>Turning the option on shows a notice; <b>Cancel</b> is the default</i></sub></td>
<td width="50%" valign="top"><img src="screenshots/marcia-banner.png" alt="Banner in marcia" width="100%"><br>
<sub>Con la voce accesa, in marcia: pagina usabile e banner in alto; i video restano fermi · <i>With the option on, while driving: page usable, banner at the top; videos still stop</i></sub></td>
</tr>
<tr>
<td width="50%" valign="top"><img src="screenshots/officina.png" alt="Modalità officina" width="100%"><br>
<sub><b>Modalità officina</b> in Sistema: 1, 3 o 7 giorni · <i><b>Service mode</b> in System: 1, 3 or 7 days</i></sub></td>
<td width="50%" valign="top"><img src="screenshots/novita.png" alt="Novità" width="100%"><br>
<sub><b>Novità</b> dopo un aggiornamento, una volta per versione · <i><b>What's new</b> after an update, once per version</i></sub></td>
</tr>
<tr>
<td width="50%" valign="top"><img src="screenshots/menu-notte.png" alt="Menu" width="100%"><br>
<sub><b>Menu</b> con la X tonda come le altre app MG4, tema notte · <i><b>Menu</b> with the round X like the other MG4 apps, night theme</i></sub></td>
<td width="50%" valign="top"><img src="screenshots/licenza.png" alt="Licenza" width="100%"><br>
<sub><b>Licenza</b> in Sistema: GPL-3.0 o successive, testi leggibili senza internet · <i><b>Licence</b> in System: GPL-3.0 or later, texts readable offline</i></sub></td>
</tr>
</table>

<sub>Schermate dall'emulatore e da Robolectric, 1920×720 · <i>Screenshots from the emulator and Robolectric, 1920×720</i></sub>

## Quale versione installare? / Which version?

**Una sola app per tutte le MG4**: SWI68 SAIC 1.0+ (MG4 MY22), SWI69 Color Radio (MG4 MY23), SWI132 (MG4 MY24),
SWI133 (MG4 Luxury MY24) e DBI68 (mercato turco). Il software dell'auto si riconosce da solo.

**One app for every MG4**: SWI68 SAIC 1.0+ (MG4 MY22), SWI69 Color Radio (MG4 MY23), SWI132 (MG4 MY24),
SWI133 (MG4 Luxury MY24) and DBI68 (Turkish market). The car software is detected by itself.

---

## Italiano

### Cosa fa
- **Schede** (fino a 8), **preferiti**, **cronologia** e una **pagina iniziale** con i riquadri dei siti preferiti:
  con **Aggiungi** metti un sito a mano, con una pressione lunga lo rinomini, lo sposti o lo togli.
- **Video a schermo intero** e **sito desktop**, per una scheda o per tutte le nuove: utile sullo schermo largo dell'auto.
- **Blocco pubblicità** integrato: meno dati, meno memoria, pagine più veloci. L'elenco dei domini si aggiorna da
  solo una volta al giorno da questo repository (`releases/adblock.txt`), senza aspettare una versione nuova.
- **Ricerca a voce**, se sull'auto c'è un riconoscimento vocale.
- **Pulsanti grandi** pensati per lo schermo 1920×720, **schermo intero**, **tema giorno/notte** come il launcher MG4,
  **8 lingue** (italiano, inglese, spagnolo, tedesco, francese, polacco, turco, portoghese).
- **Video fermi durante la guida** (regola fissa, senza interruttore): sopra gli 8 km/h i video si fermano, anche quelli
  dentro le pagine di altri siti, lo schermo intero si chiude e sopra la pagina compare «Auto in movimento». Ad auto
  ferma ripartono. La velocità arriva dall'auto (il GPS serve solo di riserva); se non arriva da nessuna parte, il
  browser considera l'auto in marcia.
- **Usa il browser in marcia** (Impostazioni → Video e schermo), **spenta di serie** anche per chi aggiorna. Accendendola
  compare un avviso: usare il browser mentre guidi può distrarti ed è vietato dal Codice della strada a chi è alla
  guida, e la responsabilità è tua (Annulla è la scelta di serie). Con la voce accesa, in marcia la pagina resta
  usabile e in alto c'è un banner arancione «In marcia: attenzione alla guida», che sparisce da fermi. **I video restano
  fermi** comunque, anche quelli dentro le pagine di altri siti, e lo schermo intero si chiude. Serve il motore web
  aggiornato: con quello vecchio, in marcia la pagina resta ferma anche con la voce accesa.
- **Modalità officina** (Impostazioni → Sistema): per 1, 3 o 7 giorni niente download automatici del motore web e
  dell'elenco anti-pubblicità, niente finestra delle novità e niente invio automatico dei log (restano in coda). Alla
  scadenza torna tutto come prima, anche dopo un riavvio. Il browser segue anche la modalità officina di MG4 Store.
- **Novità** dopo un aggiornamento: un riquadro al centro, una volta per versione, mai in marcia.
- **Pagine scure di notte** con lo scuro vero del motore web: i siti che hanno un tema scuro usano il loro.
- **Impostazioni** in sei sezioni (Navigazione, Privacy, Video e schermo, Motore web, Aspetto e lingua, Sistema),
  come in tutte le app MG4.

### Il motore web
Le pagine web sull'auto le disegna **Android System WebView**. Sulla MG4 è la **versione 66, del 2018**, e molti siti oggi
non funzionano più. Al primo avvio MG4 Browser installa la **versione 138**, la più recente che gira su Android 9.

- Il download è di **circa 240 MB** e si fa **una volta sola**. **In Wi-Fi parte da solo.** Con la **connessione dati
  dell'auto**, che ha pochi MB, il browser **chiede prima** quanti MB servono ("Più tardi" o "Scarica"); se la rete passa
  dal Wi-Fi ai dati a metà, si ferma e chiede, e quando torna il Wi-Fi riprende da dove era. Intanto il browser funziona
  col motore vecchio. La domanda si può spegnere in **Impostazioni → Motore web**.
- Se la rete è lenta o cade, o il server dà un errore passeggero, il browser **riprova da solo** lo stesso pezzo (fino a
  6 tentativi, aspettando un po' di più ogni volta) e intanto puoi **continuare a navigare**. Se proprio non va, con "Riprova" il download riparte dal pezzo
  a cui era arrivato.
- Si può rimandare con "Più tardi" e farlo dopo da **Impostazioni → Motore web**.
- Finito l'aggiornamento, il browser si riavvia da solo. **Conviene poi riavviare l'infotainment**: da lì il nuovo motore
  usa anche meno memoria.
- La WebView 138 è firmata con la stessa chiave di quella originale e si installa come aggiornamento di sistema.
- Con la WebView 138 il browser non manda ai siti il nome dell'app (l'intestazione X-Requested-With): alcuni siti,
  come l'accesso a Google, rifiutano chi si presenta come un'app.

### MG4 Store
MG4 Browser si installa e si aggiorna da **[MG4 Store](https://github.com/ernestomicco2026-cell/store)**, l'app che serve
per scaricare tutte le app MG4. Se usi MG4 Launcher, lo Store è già sull'auto.

### Installazione
1. **Da MG4 Store** (consigliato): apri lo Store, cerca MG4 Browser e tocca **Installa**.
2. **Con una chiavetta USB**: copia `MG4Browser-0.3.3.apk` sulla chiavetta e aprilo dal gestore file dell'auto.
3. **Con adb**: `adb install -r -f MG4Browser-0.3.3.apk`

### Aggiornamenti
Gli aggiornamenti arrivano da **MG4 Store**, che avvisa quando c'è una versione nuova. In alternativa scarica l'APK
più recente da questa pagina e installalo sopra quello vecchio: preferiti e cronologia restano.

### Log e privacy
Quando qualcosa va storto, MG4 Browser manda un **log anonimo** che aiuta a correggere il problema.

- **Quando**: dopo un crash (al riavvio), se l'aggiornamento del motore web non riesce, se una pagina si chiude per un
  errore del motore, oppure a mano con **Impostazioni → Sistema → Invia log**. Al massimo un invio automatico ogni 10 minuti.
- **Cosa contiene**: solo dati tecnici, cioè versione dell'app, modello del software, versione di Android e del
  motore web, memoria e spazio liberi, lingua e tema, i passi dell'aggiornamento e i codici di errore.
- **Cosa non contiene mai**: indirizzi delle pagine, siti visitati, titoli, ricerche, testi scritti, cronologia,
  preferiti, cookie, dati dei moduli, account.
- **Come spegnerli**: **Impostazioni → Sistema → Invia log anonimi per correggere i problemi**. Il pulsante "Invia log" funziona
  comunque, se vuoi mandarne uno a mano.

### Segnalare un problema
Apri una [issue su GitHub](https://github.com/ernestomicco2026-cell/MG4-Browser/issues) e scrivi:
- il modello o il software dell'auto (es. SWI68 R69);
- cosa stavi facendo e cosa è successo (senza scrivere indirizzi o dati personali);
- se l'hai fatto, l'ora in cui hai toccato **Invia log**: così trovo subito il log giusto.

### Crediti e licenze
- **Motore web:** la WebView 138 è basata su **[Chromium](https://www.chromium.org/Home/)**, © The Chromium Authors, distribuito con licenza BSD a
  3 clausole. Il testo è in [`licenses/Chromium-BSD-3-Clause.txt`](licenses/Chromium-BSD-3-Clause.txt). Chromium contiene
  componenti di altri autori, con le rispettive licenze.
- **Librerie AndroidX** (WebKit, Annotation, parte di Core), © The Android Open Source Project, con licenza Apache 2.0: il
  testo è in [`licenses/Apache-2.0.txt`](licenses/Apache-2.0.txt).
- MG4 Browser è un progetto indipendente, non collegato a Google né al progetto Chromium.

### Sostieni il progetto
MG4 Browser è e resterà **gratuito**. Se ti è utile e ti va di contribuire alle ore passate a svilupparlo e provarlo
in auto, puoi lasciare un'offerta: è del tutto **volontaria** e **non c'è un importo minimo**.
Anche solo **2 €** sono un aiuto prezioso per continuare a sviluppare e provare in auto le nuove versioni.

[![Offrimi un caffè con PayPal](https://img.shields.io/badge/Offrimi%20un%20caff%C3%A8-PayPal-0070BA?style=for-the-badge&logo=paypal&logoColor=white)](https://paypal.me/ErnestoMicco?locale.x=it_IT&country.x=IT)

### Versioni

#### 0.3.5
- Nuova voce **Usa il browser in marcia** in Video e schermo, spenta di serie: con un avviso da confermare, in marcia la
  pagina resta usabile con un banner in alto. I video in marcia restano fermi.
- **Modalità officina** in Sistema (1, 3 o 7 giorni), anche insieme a quella di MG4 Store.
- Finestra delle **novità** dopo un aggiornamento.

Le versioni precedenti sono in [`CHANGELOG.md`](CHANGELOG.md).

---

## English

### What it does
- **Tabs** (up to 8), **bookmarks**, **history** and a **home page** with tiles for your favourite sites:
  **Add** puts a site there by hand, a long press renames, moves or removes it.
- **Full-screen video** and **desktop site**, for one tab or for every new one: handy on the car's wide screen.
- Built-in **ad blocking**: less data, less memory, faster pages. The domain list updates itself once a day from
  this repository (`releases/adblock.txt`), without waiting for a new version.
- **Voice search**, if the car has speech recognition.
- **Large buttons** made for the 1920×720 screen, **full screen**, **day/night theme** like the MG4 launcher,
  **8 languages** (Italian, English, Spanish, German, French, Polish, Turkish, Portuguese).
- **Videos stop while driving** (fixed rule, no switch): above 8 km/h videos stop, including those embedded from other
  sites, full screen closes and «Car in motion» appears over the page. They resume when the car is stopped. The speed
  comes from the car (GPS is only a backup); if no speed is available at all, the browser treats the car as moving.
- **Use the browser while driving** (Settings → Video and screen), **off by default**, also for those who update.
  Turning it on shows a notice: using the browser while you drive can distract you, traffic law forbids it for whoever
  is driving, and you are responsible (Cancel is the default). With the option on, while driving the page stays usable
  and an orange «Driving: keep your attention on the road» banner sits at the top, gone when the car stops. **Videos
  still stop**, including those embedded from other sites, and full screen closes. It needs the updated web engine:
  with the old one, while driving the page stays stopped even with the option on.
- **Service mode** (Settings → System): for 1, 3 or 7 days no automatic downloads of the web engine and of the ad-block
  list, no what's new window and no automatic log sending (logs wait in the queue). When it ends everything goes back
  to normal, even after a restart. The browser also follows MG4 Store's service mode.
- **What's new** after an update: a box in the middle, once per version, never while driving.
- **Dark pages at night** with the web engine's real dark mode: sites that have a dark theme use their own.
- **Settings** in six sections (Browsing, Privacy, Video and screen, Web engine, Appearance and language, System),
  like every MG4 app.

### The web engine
Web pages in the car are drawn by **Android System WebView**. On the MG4 it is **version 66, from 2018**, and many
websites no longer work with it. On first launch MG4 Browser installs **version 138**, the newest one that runs on
Android 9.

- The download is **about 240 MB** and happens **only once**. **On Wi-Fi it starts by itself.** On the **car's data
  connection**, which has only a few MB, the browser **asks first** how many MB are needed ("Later" or "Download"); if
  the network switches from Wi-Fi to data halfway, it pauses and asks, and when Wi-Fi comes back it resumes where it
  was. Meanwhile the browser works with the old engine. The question can be turned off in **Settings → Web engine**.
- If the network is slow or drops, or the server gives a temporary error, the browser **retries the same piece by
  itself** (up to 6 attempts, waiting a bit longer each time) and meanwhile you can **keep browsing**. If it still fails, "Try again" resumes from the piece it
  had reached.
- You can postpone it with "Later" and run it later from **Settings → Web engine**.
- When the update is done, the browser restarts by itself. **Then restart the infotainment**: from then on the new
  engine also uses less memory.
- WebView 138 is signed with the same key as the original one and installs as a system update.
- With WebView 138 the browser does not send the app name to websites (the X-Requested-With header): some sites,
  such as Google sign-in, refuse anything that presents itself as an app.

### MG4 Store
MG4 Browser is installed and updated from **[MG4 Store](https://github.com/ernestomicco2026-cell/store)**, the app you
need to download all the MG4 apps. If you use MG4 Launcher, the Store is already in your car.

### Installation
1. **From MG4 Store** (recommended): open the Store, find MG4 Browser and tap **Install**.
2. **With a USB stick**: copy `MG4Browser-0.3.3.apk` to the stick and open it from the car's file manager.
3. **With adb**: `adb install -r -f MG4Browser-0.3.3.apk`

### Updates
Updates come from **MG4 Store**, which tells you when a new version is out. Otherwise download the latest APK from
this page and install it over the old one: bookmarks and history are kept.

### Logs and privacy
When something goes wrong, MG4 Browser sends an **anonymous log** that helps fix the problem.

- **When**: after a crash (on the next start), if the web engine update fails, if a page closes because of an engine
  error, or by hand with **Settings → System → Send log**. At most one automatic log every 10 minutes.
- **What it contains**: technical data only, i.e. app version, car software model, Android and web engine versions,
  free memory and storage, language and theme, the update steps and the error codes.
- **What it never contains**: page addresses, visited sites, titles, searches, typed text, history, bookmarks,
  cookies, form data, accounts.
- **How to turn them off**: **Settings → System → Send anonymous logs to fix problems**. The "Send log" button still works if
  you want to send one by hand.

### Reporting a problem
Open an [issue on GitHub](https://github.com/ernestomicco2026-cell/MG4-Browser/issues) and write:
- the car model or software (e.g. SWI68 R69);
- what you were doing and what happened (without writing addresses or personal data);
- if you did it, the time you tapped **Send log**: that way I find the right log straight away.

### Credits and licences
- **Web engine:** WebView 138 is based on **[Chromium](https://www.chromium.org/Home/)**, © The Chromium Authors, released under the 3-clause BSD
  licence. The text is in [`licenses/Chromium-BSD-3-Clause.txt`](licenses/Chromium-BSD-3-Clause.txt). Chromium includes
  components by other authors, under their own licences.
- **AndroidX libraries** (WebKit, Annotation, part of Core), © The Android Open Source Project, under the Apache 2.0
  licence: the text is in [`licenses/Apache-2.0.txt`](licenses/Apache-2.0.txt).
- MG4 Browser is an independent project, not affiliated with Google or the Chromium project.

### Support the project
MG4 Browser is and will stay **free**. If you find it useful and want to contribute to the hours spent developing it
and testing it in the car, you can leave a donation: it is completely **voluntary** and there is **no minimum amount**.
Even just **€2** is a precious help to keep developing and testing new versions in the car.

[![Buy me a coffee with PayPal](https://img.shields.io/badge/Buy%20me%20a%20coffee-PayPal-0070BA?style=for-the-badge&logo=paypal&logoColor=white)](https://paypal.me/ErnestoMicco?locale.x=it_IT&country.x=IT)

### Changelog

#### 0.3.5
- New **Use the browser while driving** option in Video and screen, off by default: after a notice to confirm, while
  driving the page stays usable with a banner at the top. Videos still stop while driving.
- **Service mode** in System (1, 3 or 7 days), also together with MG4 Store's one.
- **What's new** window after an update.

Earlier versions are in [`CHANGELOG.md`](CHANGELOG.md).

---

### Compilare / Build
```bash
./build.sh
```
Serve Java 17+ e Python 3. I file di `tools/` che mancano (android.jar, d8.jar, apksig.jar) si scaricano da soli da
Google e si controllano con lo SHA-256. Le chiavi (`tools/app-key.txt`, `tools/log-token.txt`, `tools/log-relay.txt`)
non sono nel repository: senza chiavi l'APK si compila lo stesso, ma non scarica la WebView 138 e non manda log.
· Needs Java 17+ and Python 3. Missing `tools/` files are downloaded from Google and checked with SHA-256. The keys are
not in the repository: without them the APK still builds, but it cannot download WebView 138 or send logs.

---

## Licenza / License

**IT:** MG4 Browser è software libero: il codice di questo repository è pubblicato con licenza [GNU GPL-3.0 o successive (GPL-3.0-or-later)](LICENSE). Puoi usarlo, studiarlo, modificarlo e ridistribuirlo, a condizione di mantenere la stessa licenza, i crediti e il codice sorgente pubblico. È fornito senza alcuna garanzia. Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi. Marchi, loghi, file e materiali di terzi (compresi quelli di MG e SAIC) restano dei rispettivi proprietari. La WebView inclusa, basata su Chromium, resta con la sua licenza.

**EN:** MG4 Browser is free software: the code in this repository is released under the [GNU GPL-3.0 or later (GPL-3.0-or-later)](LICENSE) license. You may use, study, modify and redistribute it, provided you keep the same license, the credits and the source code public. It comes with no warranty. Copyright © 2026 ernestomicco2026-cell and the authors of the contributions. Third-party trademarks, logos, files and materials (including those of MG and SAIC) belong to their owners. The bundled WebView, based on Chromium, keeps its own license.
