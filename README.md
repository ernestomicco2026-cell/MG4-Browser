# MG4 Browser

<p align="center"><img src="screenshots/home.png" alt="MG4 Browser, pagina iniziale (simulazione) · MG4 Browser, home page (mock-up)" width="100%"></p>

<p align="center">
<b>Browser per l'infotainment MG4: SWI68, SWI69, SWI132 e SWI133, con il motore web aggiornato</b><br>
<i>Web browser for the MG4 infotainment: SWI68, SWI69, SWI132 and SWI133, with an up-to-date web engine</i>
</p>

<p align="center">
<a href="releases/MG4Browser-0.2.0.apk"><img alt="Scarica / Download 0.2.0" src="https://img.shields.io/badge/Scarica%20%2F%20Download-0.2.0-2ea44f?style=for-the-badge&logo=android&logoColor=white"></a>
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
<td width="50%" valign="top"><img src="screenshots/schede.png" alt="Schede aperte" width="100%"><br>
<sub><b>Schede</b> aperte, tema notte · <i>Open <b>tabs</b>, night theme</i></sub></td>
</tr>
<tr>
<td width="50%" valign="top"><img src="screenshots/impostazioni.png" alt="Impostazioni" width="100%"><br>
<sub><b>Impostazioni</b>: blocco pubblicità, video in pausa alla guida, log · <i><b>Settings</b>: ad blocking, videos paused while driving, logs</i></sub></td>
<td width="50%" valign="top"><img src="screenshots/home.png" alt="Pagina iniziale" width="100%"><br>
<sub><b>Pagina iniziale</b> con i preferiti, tema giorno · <i><b>Home page</b> with bookmarks, day theme</i></sub></td>
</tr>
</table>

<sub>Schermate dall'emulatore 1920×720 con pagine di prova · <i>Screenshots from the 1920×720 emulator with test pages</i></sub>

## Quale versione installare? / Which version?

**Una sola app per tutte le MG4**: SWI68 SAIC 1.0+ (MG4 MY22), SWI69 Color Radio (MG4 MY23), SWI132 (MG4 MY24),
SWI133 (MG4 Luxury MY24) e DBI68 (mercato turco). Il software dell'auto si riconosce da solo.

**One app for every MG4**: SWI68 SAIC 1.0+ (MG4 MY22), SWI69 Color Radio (MG4 MY23), SWI132 (MG4 MY24),
SWI133 (MG4 Luxury MY24) and DBI68 (Turkish market). The car software is detected by itself.

---

## Italiano

### Cosa fa
- **Schede** (fino a 8), **preferiti**, **cronologia** e una **pagina iniziale** con i riquadri dei siti preferiti.
- **Video a schermo intero** e **sito desktop**, per una scheda o per tutte le nuove: utile sullo schermo largo dell'auto.
- **Blocco pubblicità** integrato: meno dati, meno memoria, pagine più veloci.
- **Ricerca a voce**, se sull'auto c'è un riconoscimento vocale.
- **Pulsanti grandi** pensati per lo schermo 1920×720, **schermo intero**, **tema giorno/notte** come il launcher MG4,
  **8 lingue** (italiano, inglese, spagnolo, tedesco, francese, polacco, turco, portoghese).
- **Video in pausa durante la guida**: sopra gli 8 km/h i video si fermano e non vanno a schermo intero.

### Il motore web
Le pagine web sull'auto le disegna **Android System WebView**. Sulla MG4 è la **versione 66, del 2018**, e molti siti oggi
non funzionano più. Al primo avvio MG4 Browser installa la **versione 138**, la più recente che gira su Android 9.

- Il download è di **circa 240 MB** e si fa **una volta sola**. Meglio farlo **ad auto ferma** e con una **buona connessione**.
- Se la rete cade, il download riparte da dove si era fermato.
- Si può rimandare con "Più tardi" e farlo dopo da **Impostazioni → Motore web**.
- Finito l'aggiornamento, il browser si riavvia da solo. **Conviene poi riavviare l'infotainment**: da lì il nuovo motore
  usa anche meno memoria.
- La WebView 138 è firmata con la stessa chiave di quella originale e si installa come aggiornamento di sistema.

### MG4 Store
MG4 Browser si installa e si aggiorna da **[MG4 Store](https://github.com/ernestomicco2026-cell/store)**, l'app che serve
per scaricare tutte le app MG4. Se usi MG4 Launcher, lo Store è già sull'auto.

### Installazione
1. **Da MG4 Store** (consigliato): apri lo Store, cerca MG4 Browser e tocca **Installa**.
2. **Con una chiavetta USB**: copia `MG4Browser-0.2.0.apk` sulla chiavetta e aprilo dal gestore file dell'auto.
3. **Con adb**: `adb install -r -f MG4Browser-0.2.0.apk`

### Aggiornamenti
Gli aggiornamenti arrivano da **MG4 Store**, che avvisa quando c'è una versione nuova. In alternativa scarica l'APK
più recente da questa pagina e installalo sopra quello vecchio: preferiti e cronologia restano.

### Log e privacy
Quando qualcosa va storto, MG4 Browser manda un **log anonimo** che aiuta a correggere il problema.

- **Quando**: dopo un crash (al riavvio), se l'aggiornamento del motore web non riesce, se una pagina si chiude per un
  errore del motore, oppure a mano con **Impostazioni → Invia log**. Al massimo un invio automatico ogni 10 minuti.
- **Cosa contiene**: solo dati tecnici, cioè versione dell'app, modello del software, versione di Android e del
  motore web, memoria e spazio liberi, lingua e tema, i passi dell'aggiornamento e i codici di errore.
- **Cosa non contiene mai**: indirizzi delle pagine, siti visitati, titoli, ricerche, testi scritti, cronologia,
  preferiti, cookie, dati dei moduli, account.
- **Come spegnerli**: **Impostazioni → Invia log anonimi per correggere i problemi**. Il pulsante "Invia log" funziona
  comunque, se vuoi mandarne uno a mano.

### Segnalare un problema
Apri una [issue su GitHub](https://github.com/ernestomicco2026-cell/MG4-Browser/issues) e scrivi:
- il modello o il software dell'auto (es. SWI68 R69);
- cosa stavi facendo e cosa è successo (senza scrivere indirizzi o dati personali);
- se l'hai fatto, l'ora in cui hai toccato **Invia log**: così trovo subito il log giusto.

### Sostieni il progetto
MG4 Browser è e resterà **gratuito**. Se ti è utile e ti va di contribuire alle ore passate a svilupparlo e provarlo
in auto, puoi lasciare un'offerta: è del tutto **volontaria** e **non c'è un importo minimo**.
Anche solo **2 €** sono un aiuto prezioso per continuare a sviluppare e provare in auto le nuove versioni.

[![Offrimi un caffè con PayPal](https://img.shields.io/badge/Offrimi%20un%20caff%C3%A8-PayPal-0070BA?style=for-the-badge&logo=paypal&logoColor=white)](https://paypal.me/ErnestoMicco?locale.x=it_IT&country.x=IT)

### Versioni

#### 0.2.0
- Log automatici in caso di problemi (anonimi, si possono spegnere): crash, aggiornamento del motore web, pagine che si
  chiudono per un errore del motore. Pulsante **Invia log** nelle impostazioni.
- Se il motore che disegna le pagine si chiude, il browser non si chiude più: ricarica la pagina.
- Riconosciuto anche il software DBI68 (mercato turco), come SWI68.

#### 0.1.0
- Prima versione: schede, preferiti, cronologia, video a schermo intero, sito desktop, blocco pubblicità, ricerca a
  voce, aggiornamento del motore web (WebView 66 → 138) al primo avvio.

---

## English

### What it does
- **Tabs** (up to 8), **bookmarks**, **history** and a **home page** with tiles for your favourite sites.
- **Full-screen video** and **desktop site**, for one tab or for every new one: handy on the car's wide screen.
- Built-in **ad blocking**: less data, less memory, faster pages.
- **Voice search**, if the car has speech recognition.
- **Large buttons** made for the 1920×720 screen, **full screen**, **day/night theme** like the MG4 launcher,
  **8 languages** (Italian, English, Spanish, German, French, Polish, Turkish, Portuguese).
- **Videos paused while driving**: above 8 km/h videos stop and cannot go full screen.

### The web engine
Web pages in the car are drawn by **Android System WebView**. On the MG4 it is **version 66, from 2018**, and many
websites no longer work with it. On first launch MG4 Browser installs **version 138**, the newest one that runs on
Android 9.

- The download is **about 240 MB** and happens **only once**. Do it **with the car parked** and a **good connection**.
- If the connection drops, the download resumes where it stopped.
- You can postpone it with "Later" and run it later from **Settings → Web engine**.
- When the update is done, the browser restarts by itself. **Then restart the infotainment**: from then on the new
  engine also uses less memory.
- WebView 138 is signed with the same key as the original one and installs as a system update.

### MG4 Store
MG4 Browser is installed and updated from **[MG4 Store](https://github.com/ernestomicco2026-cell/store)**, the app you
need to download all the MG4 apps. If you use MG4 Launcher, the Store is already in your car.

### Installation
1. **From MG4 Store** (recommended): open the Store, find MG4 Browser and tap **Install**.
2. **With a USB stick**: copy `MG4Browser-0.2.0.apk` to the stick and open it from the car's file manager.
3. **With adb**: `adb install -r -f MG4Browser-0.2.0.apk`

### Updates
Updates come from **MG4 Store**, which tells you when a new version is out. Otherwise download the latest APK from
this page and install it over the old one: bookmarks and history are kept.

### Logs and privacy
When something goes wrong, MG4 Browser sends an **anonymous log** that helps fix the problem.

- **When**: after a crash (on the next start), if the web engine update fails, if a page closes because of an engine
  error, or by hand with **Settings → Send log**. At most one automatic log every 10 minutes.
- **What it contains**: technical data only, i.e. app version, car software model, Android and web engine versions,
  free memory and storage, language and theme, the update steps and the error codes.
- **What it never contains**: page addresses, visited sites, titles, searches, typed text, history, bookmarks,
  cookies, form data, accounts.
- **How to turn them off**: **Settings → Send anonymous logs to fix problems**. The "Send log" button still works if
  you want to send one by hand.

### Reporting a problem
Open an [issue on GitHub](https://github.com/ernestomicco2026-cell/MG4-Browser/issues) and write:
- the car model or software (e.g. SWI68 R69);
- what you were doing and what happened (without writing addresses or personal data);
- if you did it, the time you tapped **Send log**: that way I find the right log straight away.

### Support the project
MG4 Browser is and will stay **free**. If you find it useful and want to contribute to the hours spent developing it
and testing it in the car, you can leave a donation: it is completely **voluntary** and there is **no minimum amount**.
Even just **€2** is a precious help to keep developing and testing new versions in the car.

[![Buy me a coffee with PayPal](https://img.shields.io/badge/Buy%20me%20a%20coffee-PayPal-0070BA?style=for-the-badge&logo=paypal&logoColor=white)](https://paypal.me/ErnestoMicco?locale.x=it_IT&country.x=IT)

### Changelog

#### 0.2.0
- Automatic logs when something goes wrong (anonymous, can be turned off): crashes, web engine update, pages closing
  because of an engine error. **Send log** button in the settings.
- If the engine that draws the pages closes, the browser no longer closes too: it reloads the page.
- DBI68 software (Turkish market) is also recognised, as SWI68.

#### 0.1.0
- First version: tabs, bookmarks, history, full-screen video, desktop site, ad blocking, voice search, web engine
  update (WebView 66 → 138) on first launch.

---

### Compilare / Build
```bash
./build.sh
```
Serve Java 17+ e Python 3. I file di `tools/` che mancano (android.jar, d8.jar, apksig.jar) si scaricano da soli da
Google e si controllano con lo SHA-256. Le chiavi (`tools/app-key.txt`, `tools/log-token.txt`, `tools/log-relay.txt`)
non sono nel repository. · Needs Java 17+ and Python 3. Missing `tools/` files are downloaded from Google and checked
with SHA-256. The keys are not in the repository.
