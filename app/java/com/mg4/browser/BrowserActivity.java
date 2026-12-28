// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.browser;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.Dialog;
import android.app.DownloadManager;
import android.app.PendingIntent;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.Patterns;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.GeolocationPermissions;
import android.webkit.PermissionRequest;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * MG4 Browser: schede, preferiti, cronologia, pagina iniziale a riquadri, video a schermo intero, sito desktop,
 * blocco pubblicita', ricerca a voce. Pensato per lo schermo 1920x720 dell'auto: pulsanti grandi, schermo intero,
 * palette MG4 giorno/notte, 8 lingue. Al primo avvio aggiorna il motore web (WebView 66 -> 138).
 */
public class BrowserActivity extends Activity {
    private static final int IMMERSIVE = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN
            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
    private static final int MAX_TABS = 8, MAX_LIVE = 3;
    private static final int REQ_VOICE = 11, REQ_FILE = 12, REQ_PERM = 13;
    private static final String[] PERMS = {Manifest.permission.RECORD_AUDIO, Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.WRITE_EXTERNAL_STORAGE,
            "android.car.permission.CAR_SPEED"};   // 0.3.3: velocita' per i video in marcia (SWI69/SWI132)
    private static final String[][] ENGINES = {
            {"Google", "https://www.google.com/search?q="},
            {"DuckDuckGo", "https://duckduckgo.com/?q="},
            {"Bing", "https://www.bing.com/search?q="},
            {"Ecosia", "https://www.ecosia.org/search?q="},
    };
    private static final int[] TEXT_ZOOM = {100, 115, 130, 150};

    /** Una scheda: la WebView c'e' solo per le ultime usate, le altre ricordano solo l'indirizzo (meno RAM). */
    private static final class Tab {
        WebView web;
        String url = "", title = "";
        boolean desktop, loading;
        /** Indirizzo a cui il browser ha aggiunto https:// da solo: se il sito non lo regge si riprova in http. */
        String autoHttps;
        /** La pagina principale non si e' caricata: non va in cronologia. */
        boolean failed;
        /** Ultima volta che il rendering di questa scheda e' morto (per non ricaricare a ripetizione). */
        long renderGoneAt;
        int progress;
        Tab parent;
        long used;
        int blocked;
        /** 0.3.5: riquadri della pagina (anche iframe di altri siti) che ricevono l'ordine di fermare i video. */
        final List<androidx.webkit.JavaScriptReplyProxy> frames = new ArrayList<>();
    }

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService net = Executors.newSingleThreadExecutor();
    private final List<Tab> tabs = new ArrayList<>();
    private Tab tab;
    private long lastRenderGone;
    private boolean featuresLogged;

    private SharedPreferences prefs;
    private Theme t;
    private Data data;
    private DriveGuard drive;
    /** Stato di marcia applicato alle pagine (0.3.3): pagine ferme, timer fermi, velo sopra la pagina. */
    private boolean guardOn, timersPaused;
    private FrameLayout veil;
    /** 0.3.5: banner «In marcia: attenzione alla guida» (voce «Usa il browser in marcia» accesa). */
    private LinearLayout driveBanner;
    private String lastMarcia;
    /** 0.3.6: modalità officina comune a tutte le app MG4 (Settings.Global mg4_officina_fino). */
    private boolean officinaOn;
    private android.database.ContentObserver officinaObs;
    private int officinaDays = 3;
    /** 0.3.6: tema dal launcher (Settings.Global mg4_tema), seguito dal vivo. */
    private android.database.ContentObserver themeObs;
    /** Ora (elapsedRealtime) dell'ultimo cambio della chiave mg4_tema, per il log "ms dopo il cambio". */
    private long themeKeyAt;
    /** Il tema nuovo aspetta la fine di un video a schermo intero o di un pannello con campi da scrivere. */
    private boolean themePending;
    private static final int[] OFFICINA_DAYS = {1, 3, 7};
    static final String PREF_DRIVE_USE = "drive_use";
    private boolean webReady;
    /** Stato dell'aggiornamento del motore web in corso (per le impostazioni mentre si naviga). */
    private volatile String updState;
    /** Rete vista l'ultima volta (Rete.WIFI / DATI / NESSUNA) e il suo osservatore. */
    private int netType;
    private ConnectivityManager.NetworkCallback netCallback;
    /** "Più tardi" alla domanda dei dati in questa apertura: niente altre domande da sole fino al Wi-Fi. */
    private boolean dataRefused;
    private long lastUpdateFail;
    private Dialog dataDialog;
    /** Viste della schermata del motore web (null quando non c'e'). */
    private View setupRoot;
    private TextView setupBody, setupStatus, setupGo, setupLater, setupBrowse;
    private ProgressBar setupBar;
    private boolean setupAsking;
    private String setupBodyText;
    /** Il browser e' davanti (tra onResume e onPause): solo allora si riapre da solo dopo l'aggiornamento. */
    private boolean foreground;

    private FrameLayout root, content, fullscreen, sheet;
    private LinearLayout column;
    private boolean keyboardWatch;
    private LinearLayout bar, sheetBody, suggestBox;
    private EditText address;
    private ImageView siteIcon, star, reload, back, forward;
    private TextView tabCount, banner;
    private ProgressBar progress;
    private ScrollView home;
    private View customView;
    private WebChromeClient.CustomViewCallback customCallback;
    private ValueCallback<Uri[]> fileCallback;
    private SpeechRecognizer recognizer;
    private Runnable afterPermission;

    // ---------------------------------------------------------------- ciclo di vita

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("browser", MODE_PRIVATE);
        Ui.density = getResources().getDisplayMetrics().density;
        L.init(this, prefs.getString("lang", L.AUTO));
        Diag.init(this);
        Diag.installCrashHandler(this);
        grantOwnPermissions();
        startupLog();
        data = new Data(this);
        drive = new DriveGuard(this, this::onMoving);
        if (prefs.contains("drive_pause")) prefs.edit().remove("drive_pause").apply();   // 0.3.3: la regola non si spegne piu'
        t = Theme.resolve(this, prefs);
        themeObs = observeThemeKey();
        checkTheme();
        Officina.passaggio(this);   // 0.3.6: la vecchia officina del browser passa a quella comune
        officinaOn = Officina.attiva(this);
        officinaObs = Officina.osserva(this, this::onOfficinaChange);
        checkOfficina();
        Officina.registraStato(this);
        scheduleOfficinaEnd();

        netType = Rete.now(this);
        watchNetwork();
        boolean needed = WebViewUpdate.needed(this);
        boolean now = prefs.getBoolean("setup_now", false);
        prefs.edit().remove("setup_now").apply();
        if (needed && officinaOn) {   // 0.3.6: in officina il motore web non si aggiorna (riprende alla fine)
            Diag.line("officina", "motore web non aggiornato: modalità officina · riprende alla fine");
            startBrowser(getIntent());
        } else if (needed && (now || !prefs.getBoolean("setup_later", false))) {
            // schermata del motore web: in Wi-Fi il download parte da solo, con i dati si chiede (dopo aver letto
            // l'elenco, pochi kB, per dire quanti MB servono)
            showSetup();
            beginUpdate(false, now ? "da Impostazioni" : "primo avvio");
        } else {
            startBrowser(getIntent());
            // rimandato con "Più tardi": in Wi-Fi si scarica comunque da solo, in sottofondo
            if (needed && netType == Rete.WIFI && !officinaOn) beginUpdate(false, "wifi all'avvio");
        }
    }

    /** Segue i cambi di rete: Wi-Fi tornato = il download riparte da solo; Wi-Fi perso = il download si ferma da se'. */
    private void watchNetwork() {
        String ok;
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            if (cm == null) {
                Diag.line("verifica.rete", "non disponibile su questa auto (ConnectivityManager assente) · si tratta tutto come dati");
                return;
            }
            netCallback = new ConnectivityManager.NetworkCallback() {
                @Override
                public void onAvailable(Network n) {
                    main.post(BrowserActivity.this::onNetChange);
                }

                @Override
                public void onCapabilitiesChanged(Network n, NetworkCapabilities nc) {
                    main.post(BrowserActivity.this::onNetChange);
                }

                @Override
                public void onLost(Network n) {
                    main.post(BrowserActivity.this::onNetChange);
                }
            };
            cm.registerDefaultNetworkCallback(netCallback);
            ok = "✓";
        } catch (Throwable e) {
            netCallback = null;
            ok = "✗ controllo del cambio rete non attivo (" + e.getClass().getSimpleName() + ")";
        }
        Diag.line("verifica.rete", ok + " rete adesso: " + Rete.name(netType) + " (" + Rete.how(this) + ")"
                + " · domanda coi dati " + (Rete.askOnData(this) ? "accesa" : "spenta")
                + (ok.equals("✓") ? " · controllo del cambio rete attivo" : ""));
    }

    private void onNetChange() {
        int n = Rete.now(this);
        if (n == netType) return;   // le reti avvisano spesso: conta solo il cambio di tipo
        int was = netType;
        netType = n;
        Diag.line("aggiornamento.rete", "rete cambiata: " + Rete.name(was) + " → " + Rete.name(n)
                + (WebViewUpdate.running() ? " · download in corso" : ""));
        if (isDestroyed() || WebViewUpdate.running() || !WebViewUpdate.needed(this)) return;
        if (n == Rete.WIFI) {
            // in Wi-Fi il motore si scarica da solo; dopo un errore si aspetta un po' prima di riprovare da soli
            // (0.3.5: in officina solo se la schermata del motore e' aperta, cioe' l'ha chiesto l'utente)
            if (setupVisible() || (!officinaOn && System.currentTimeMillis() - lastUpdateFail > 10 * 60_000L)) beginUpdate(false, "wifi tornato");
        } else if (n == Rete.DATI && setupVisible() && !setupAsking && !dataRefused) {
            beginUpdate(false, "rete dati sulla schermata del motore");   // fara' la domanda con i MB
        }
    }

    /** Righe di avvio e invii in sospeso (crash della volta prima, coda dei log). Niente dati di navigazione. */
    private void startupLog() {
        PackageInfo wv = WebViewUpdate.current(this);
        String wvTxt = wv == null ? "non trovata" : wv.packageName + " " + wv.versionName;
        AdBlock.start(this);
        checkLicense();
        Diag.line("browser.avvio", BuildInfo.VERSION + " · " + Firmware.logModel(this) + " · webview " + wvTxt
                + " · blocco pubblicità " + AdBlock.size() + " domini");
        if (prefs.getBoolean("webview_just_installed", false)) {
            Diag.line("webview.dopo", "attiva " + wvTxt
                    + (wv != null && WebViewUpdate.code(wv) >= WebViewUpdate.TARGET_CODE ? " · ok" : " · NON aggiornata"));
            prefs.edit().remove("webview_just_installed").apply();
        }
        if (prefs.getBoolean("crash_pending", false)) {
            prefs.edit().remove("crash_pending").apply();
            LogSend.auto(this, LogSend.CRASH);
        } else {
            LogSend.flushLater(this);
        }
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (!webReady) return;
        String u = urlFrom(i);
        if (u != null) newTab(u, null);
    }

    @Override
    protected void onResume() {
        super.onResume();
        foreground = true;
        goFullscreen();
        applyTheme("ritorno al browser");
        if (!webReady) return;
        drive.start();
        guardOn = drive.moving();
        applyGuard(false);
        main.removeCallbacks(themeCheck);
        main.postDelayed(themeCheck, 60_000);
        onOfficinaChange();   // l'officina puo' essere finita (o cambiata) mentre il browser era chiuso
        main.postDelayed(() -> maybeNovita("ritorno al browser"), 1500);
    }

    /**
     * Senza la chiave del launcher (launcher vecchi, Automatico) il sistema e l'ora cambiano giorno/notte senza avvisare:
     * si ricontrolla ogni minuto mentre il browser e' aperto. Con mg4_tema ci pensa l'osservatore, subito.
     */
    private final Runnable themeCheck = new Runnable() {
        @Override
        public void run() {
            if (!webReady || isFinishing()) return;
            applyTheme("controllo di ogni minuto");
            main.postDelayed(this, 60_000);
        }
    };

    // ---------------------------------------------------------------- 0.3.6: tema dal launcher

    /** Applica il tema poco dopo il cambio della chiave (i launcher scrivono una volta sola: basta un attimo). */
    private final Runnable themeApply = () -> applyTheme("chiave mg4_tema");

    /** Segue dal vivo Settings.Global mg4_tema (MG4 Launcher la scrive a ogni cambio di giorno/notte). */
    private android.database.ContentObserver observeThemeKey() {
        try {
            android.database.ContentObserver o = new android.database.ContentObserver(main) {
                @Override
                public void onChange(boolean self) {
                    themeKeyAt = android.os.SystemClock.elapsedRealtime();
                    main.removeCallbacks(themeApply);
                    main.postDelayed(themeApply, 50);
                }
            };
            getContentResolver().registerContentObserver(android.provider.Settings.Global.getUriFor(Theme.KEY_LAUNCHER), false, o);
            return o;
        } catch (Throwable e) {
            Diag.line("tema", "chiave mg4_tema non seguita (" + e.getClass().getSimpleName() + ")");
            return null;
        }
    }

    /** Riga verifica.tema all'avvio: valore della chiave, uiMode del sistema, tema in uso, fonte, osservatore. */
    private void checkTheme() {
        String key = Theme.launcherKey(this);
        int ui = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        int sys = Theme.systemNight(this);
        Diag.line("verifica.tema", (themeObs != null ? "✓ " : "✗ ")
                + "mg4_tema=" + (key == null ? "assente" : key.isEmpty() ? "vuota" : key)
                + " · uiMode del sistema " + (ui == Configuration.UI_MODE_NIGHT_YES ? "notte" : ui == Configuration.UI_MODE_NIGHT_NO ? "giorno" : "non detto")
                + " · tema del sistema " + (sys == 1 ? "notte" : sys == 0 ? "giorno" : "non detto (ora del giorno)")
                + " · tema in uso " + (t.day ? "giorno" : "notte") + " · fonte " + t.fonte
                + " · scelta del browser " + prefs.getString("theme", Theme.AUTO)
                + (Theme.FONTE_LAUNCHER.equals(t.fonte) ? " (salvata, nascosta)" : "")
                + " · osservatore " + (themeObs != null ? "registrato" : "NON registrato"));
    }

    /**
     * Cambia il tema dal vivo, senza riaprirsi e senza lampi: si ridisegna tutto nello stesso fotogramma tenendo quello
     * che era aperto (impostazioni con lo scorrimento, pannello, domanda, novità, testo nella barra, licenza). Aspetta
     * solo la fine di un video a schermo intero (fondo nero fisso) o di un pannello con campi da scrivere. Le pagine web
     * non si toccano (resta solo la voce «pagine scure» com'era).
     */
    private void applyTheme(String why) {
        Theme now = Theme.resolve(this, prefs);
        boolean dayChanged = now.day != t.day, sourceChanged = !now.fonte.equals(t.fonte);
        if (!dayChanged) {
            themePending = false;
            if (sourceChanged) {
                t = now;
                logTheme(why);
                if (settingsOpen()) refreshSettings();   // compare o sparisce la riga «Il tema segue MG4 Launcher»
            } else {
                themeKeyAt = 0;   // chiave riscritta con lo stesso valore: niente da fare
            }
            return;
        }
        if (!webReady) {   // schermata del motore web
            t = now;
            if (setupVisible()) rethemeSetup();
            logTheme(why);
            return;
        }
        if (customView != null || (sheet.getVisibility() == View.VISIBLE && sheetReopen == null)) {
            if (!themePending) Diag.line("tema", "cambio rimandato: " + (customView != null ? "video a schermo intero" : "pannello con campi aperti"));
            themePending = true;
            return;
        }
        themePending = false;
        // quello che e' aperto adesso
        Runnable reopen = sheet.getVisibility() == View.VISIBLE ? sheetReopen : null;
        boolean novita = novitaView != null && novitaView.getParent() != null;
        Runnable redo = openConfirmRedo;
        boolean typing = address != null && address.hasFocus();
        String typed = typing ? address.getText().toString() : null;
        int selA = typing ? address.getSelectionStart() : 0, selB = typing ? address.getSelectionEnd() : 0;
        int scrollY = settingsOpen() && settingsScroll != null ? settingsScroll.getScrollY() : -1;

        t = now;
        build();   // impostazioni e licenza si riaprono da sole
        for (Tab x : tabs) applyDark(x);
        if (reopen != null) reopen.run();
        if (novita && novitaItems != null) showNovita(novitaVersion, novitaItems);
        if (redo != null) redo.run();
        if (scrollY >= 0 && settingsScroll != null) {
            final int y = scrollY;
            settingsScroll.post(() -> settingsScroll.scrollTo(0, y));
        }
        if (typing) {
            address.requestFocus();
            address.setText(typed);
            address.setSelection(Math.min(selA, typed.length()), Math.min(selB, typed.length()));
        }
        logTheme(why);
    }

    /** Log "tema.cambio" solo quando cambia (tema o fonte), con i ms dal cambio della chiave del launcher. */
    private void logTheme(String why) {
        String dopo = themeKeyAt > 0 ? (android.os.SystemClock.elapsedRealtime() - themeKeyAt) + " ms dopo il cambio della chiave" : why;
        themeKeyAt = 0;
        Diag.line("tema.cambio", (t.day ? "giorno" : "notte") + " · fonte " + t.fonte + " · " + dopo);
    }

    /** Schermata del motore web ridisegnata col tema nuovo, con lo stesso stato (testi, barra, tasti). */
    private void rethemeSetup() {
        CharSequence body = setupBody.getText(), status = setupStatus.getText(), go = setupGo.getText(), later = setupLater.getText();
        int prog = setupBar.getProgress(), vBar = setupBar.getVisibility(), vGo = setupGo.getVisibility(),
                vLater = setupLater.getVisibility(), vBrowse = setupBrowse.getVisibility();
        boolean asking = setupAsking;
        showSetup();
        setupBody.setText(body);
        setupStatus.setText(status);
        setupGo.setText(go);
        setupLater.setText(later);
        setupBar.setProgress(prog);
        setupBar.setVisibility(vBar);
        setupGo.setVisibility(vGo);
        setupLater.setVisibility(vLater);
        setupBrowse.setVisibility(vBrowse);
        setupAsking = asking;
    }

    @Override
    protected void onPause() {
        super.onPause();
        foreground = false;
        main.removeCallbacks(themeCheck);
        drive.stop();
        if (tab != null && tab.web != null) tab.web.onPause();
        if (webReady) CookieManager.getInstance().flush();
        saveTabs();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        drive.destroy();
        Officina.smetti(this, officinaObs);
        Officina.smetti(this, themeObs);
        main.removeCallbacks(officinaTick);
        main.removeCallbacks(themeApply);
        if (recognizer != null) recognizer.destroy();
        for (Tab x : tabs) if (x.web != null) x.web.destroy();
        net.shutdown();   // senza interrompere: un aggiornamento del motore in corso deve poter finire
        if (netCallback != null) {
            try {
                ((ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE)).unregisterNetworkCallback(netCallback);
            } catch (Exception ignored) {
            }
            netCallback = null;
        }
        if (dataDialog != null) dataDialog.dismiss();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) goFullscreen();
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        String before = L.s(R.string.address_hint);
        L.init(this, prefs.getString("lang", L.AUTO));
        boolean langChanged = !before.equals(L.s(R.string.address_hint));
        if (!langChanged || !webReady) {
            applyTheme("cambio di configurazione (uiMode)");
            return;
        }
        if (customView != null || sheet.getVisibility() == View.VISIBLE || settingsOpen() || address.hasFocus()) return;
        t = Theme.resolve(this, prefs);
        build();
        for (Tab x : tabs) applyDark(x);
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level == TRIM_MEMORY_UI_HIDDEN) return;   // succede a ogni uscita dall'app: non e' un problema
        int live = 0;
        for (Tab x : tabs) if (x.web != null) live++;
        Diag.line("browser.memoria", "livello " + level + " · RAM libera " + freeRamMb() + " MB · schede vive " + live);
        if (level >= TRIM_MEMORY_RUNNING_LOW) for (Tab x : tabs) if (x != tab) sleep(x);
    }

    private long freeRamMb() {
        try {
            android.app.ActivityManager am = (android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE);
            android.app.ActivityManager.MemoryInfo mi = new android.app.ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            return mi.availMem / 1048576;
        } catch (Exception e) {
            return -1;
        }
    }

    @Override
    public void onBackPressed() {
        if (!webReady) {
            if (WebViewUpdate.running()) moveTaskToBack(true);   // il download continua, non si chiude
            else super.onBackPressed();
            return;
        }
        if (customView != null) {
            exitFullscreen();
        } else if (licenseOpen()) {
            closeLicenseText();
        } else if (sheet.getVisibility() == View.VISIBLE) {
            closeSheet();
        } else if (settingsOpen()) {
            settingsBack();
        } else if (address.hasFocus()) {
            unfocus();
        } else if (tab.web != null && home.getVisibility() != View.VISIBLE && tab.web.canGoBack()) {
            tab.web.goBack();
        } else if (tab.parent != null && tabs.contains(tab.parent)) {
            Tab p = tab.parent, popup = tab;
            select(p);
            closeTab(popup);
        } else if (home.getVisibility() != View.VISIBLE) {
            showHome();
        } else {
            moveTaskToBack(true);
        }
    }

    private void goFullscreen() {
        View d = getWindow().getDecorView();
        if (d.getSystemUiVisibility() != IMMERSIVE) d.setSystemUiVisibility(IMMERSIVE);
    }

    /** Microfono, posizione e download: con la firma di piattaforma l'app se li da' da se', come MG4 Clima. */
    private void grantOwnPermissions() {
        PackageManager pm = getPackageManager();
        for (String p : PERMS) {
            if (checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED) continue;
            try {
                pm.getClass().getMethod("grantRuntimePermission", String.class, String.class, android.os.UserHandle.class)
                        .invoke(pm, getPackageName(), p, android.os.Process.myUserHandle());
            } catch (Throwable ignored) {
            }
        }
    }

    private boolean has(String perm) {
        return checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED;
    }

    private void withPermission(String perm, Runnable r) {
        if (has(perm)) {
            r.run();
            return;
        }
        afterPermission = r;
        requestPermissions(new String[]{perm}, REQ_PERM);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] p, int[] res) {
        if (code == REQ_PERM && res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED && afterPermission != null) {
            afterPermission.run();
        }
        afterPermission = null;
    }

    // ---------------------------------------------------------------- aggiornamento del motore web

    /** Schermata del motore web: va mostrata prima di creare qualunque WebView (il motore vecchio non si carica). */
    private void showSetup() {
        PackageInfo cur = WebViewUpdate.current(this);
        String curName = cur == null ? "?" : cur.versionName;

        FrameLayout r = new FrameLayout(this);
        r.setBackgroundColor(t.bg);
        LinearLayout card = Ui.column(this);
        card.setBackground(Ui.round(t.panel, 28));
        card.setPadding(Ui.dp(48), Ui.dp(40), Ui.dp(48), Ui.dp(40));
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(Ui.dp(820), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        r.addView(card, clp);

        ImageView ic = Ui.icon(this, R.drawable.ic_globe, t.text, 56);
        card.addView(ic);
        TextView title = Ui.text(this, L.s(R.string.setup_title), 28, t.text, true);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, Ui.dp(18), 0, Ui.dp(14));
        card.addView(title);
        setupBodyText = L.f(R.string.setup_body, curName, WebViewUpdate.TARGET_NAME);
        setupBody = Ui.text(this, setupBodyText, 19, t.sub, false);
        setupBody.setGravity(Gravity.CENTER);
        setupBody.setLineSpacing(0, 1.25f);
        card.addView(setupBody);

        setupBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        setupBar.setMax(1000);
        setupBar.setProgressTintList(ColorStateList.valueOf(t.text));
        setupBar.setProgressBackgroundTintList(ColorStateList.valueOf(t.track));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(10));
        blp.topMargin = Ui.dp(30);
        card.addView(setupBar, blp);
        setupStatus = Ui.text(this, L.s(R.string.setup_connecting), 17, t.sub, false);
        setupStatus.setGravity(Gravity.CENTER);
        setupStatus.setPadding(0, Ui.dp(12), 0, 0);
        card.addView(setupStatus);

        LinearLayout buttons = Ui.row(this);
        buttons.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams btlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btlp.topMargin = Ui.dp(30);
        card.addView(buttons, btlp);
        setupLater = button(L.s(R.string.setup_later), true);   // "Più tardi" e' la scelta di serie
        setupBrowse = button(L.s(R.string.setup_browse), false);
        setupGo = button(L.s(R.string.data_download), false);
        buttons.addView(setupLater);
        buttons.addView(setupBrowse);
        View gap = new View(this);
        buttons.addView(gap, new LinearLayout.LayoutParams(Ui.dp(20), 1));
        buttons.addView(setupGo);

        setupLater.setOnClickListener(v -> {
            if (setupAsking) {
                dataRefused = true;
                Diag.line("aggiornamento.rete", Rete.name(netType) + " · webview · rifiutato (Più tardi) · si aspetta il Wi-Fi");
            } else {
                Diag.line("webview.aggiorna", "rimandato dall'utente (Più tardi)");
            }
            prefs.edit().putBoolean("setup_later", true).apply();
            startBrowser(getIntent());
        });
        setupBrowse.setOnClickListener(v -> {
            Diag.line("webview.aggiorna", "si continua a navigare durante il download");
            startBrowser(getIntent());
        });
        setupGo.setOnClickListener(v -> {
            if (setupAsking) Diag.line("aggiornamento.rete", Rete.name(netType) + " · webview · accettato (Scarica)");
            beginUpdate(setupAsking, setupAsking ? "ok per i dati" : "Riprova");
        });
        setupRoot = r;
        setupProgress();
        setContentView(r);
    }

    private boolean setupVisible() {
        return setupRoot != null && !webReady;
    }

    /** Schermata in modo "download": barra, stato e solo "Continua a navigare". */
    private void setupProgress() {
        if (!setupVisible()) return;
        setupAsking = false;
        setupBody.setText(setupBodyText);
        setupBar.setVisibility(View.VISIBLE);
        setupStatus.setText(L.s(R.string.setup_connecting));
        setupLater.setVisibility(View.GONE);
        setupGo.setVisibility(View.GONE);
        setupBrowse.setVisibility(View.VISIBLE);
    }

    /** Schermata in modo "domanda dei dati": testo con i MB, "Più tardi" (di serie) e "Scarica". */
    private void setupAsk(String text) {
        if (!setupVisible()) return;
        setupAsking = true;
        setupBody.setText(text);
        setupBar.setVisibility(View.GONE);
        setupStatus.setText("");
        setupBrowse.setVisibility(View.GONE);
        setupLater.setVisibility(View.VISIBLE);
        setupGo.setText(L.s(R.string.data_download));
        setupGo.setVisibility(View.VISIBLE);
    }

    /** Schermata dopo un errore: messaggio, "Più tardi" e "Riprova". */
    private void setupFailed(String err) {
        if (!setupVisible()) return;
        setupAsking = false;
        setupStatus.setText(err);
        setupBrowse.setVisibility(View.GONE);
        setupLater.setVisibility(View.VISIBLE);
        setupGo.setText(L.s(R.string.retry));
        setupGo.setVisibility(View.VISIBLE);
    }

    /**
     * Avvia (o riprende) l'aggiornamento del motore web. dataOk = l'utente ha detto "Scarica" con i dati.
     * Con i dati senza ok il download non parte: WebViewUpdate legge l'elenco (pochi kB) e torna con i MB da chiedere.
     */
    private void beginUpdate(boolean dataOk, String why) {
        if (WebViewUpdate.running()) return;
        if (Officina.attiva(this)) {   // 0.3.6: in officina nessun aggiornamento, nemmeno con l'ok
            Diag.line("webview.aggiorna", "non partito: modalità officina (" + why + ") · riprende alla fine");
            if (setupVisible()) setupFailed(L.s(R.string.officina_engine_wait));
            return;
        }
        if (dataOk) dataRefused = false;
        setupProgress();
        final int type = netType;
        if (!dataOk && type == Rete.WIFI) {
            Diag.line("aggiornamento.rete", "wifi · webview · scarica da solo (" + why + ")");
            if (webReady) showBanner(L.s(R.string.update_wifi_bg), 6000);
        } else if (dataOk) {
            Diag.line("aggiornamento.rete", "dati · webview · scarica con l'ok (" + why + ")");
        } else if (type == Rete.DATI && !Rete.askOnData(this)) {
            Diag.line("aggiornamento.rete", "dati · webview · scarica senza chiedere (domanda spenta) (" + why + ")");
        }
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        net.execute(() -> {
            String err = null;
            long needMb = -1;
            boolean inOfficina = false;
            if (!WebViewUpdate.start()) {   // un download e' gia' in corso: continua quello
                main.post(() -> getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON));
                return;
            }
            try {
                WebViewUpdate.run(this, updateListener(), dataOk);
            } catch (WebViewUpdate.NeedData nd) {
                needMb = Math.max(1, nd.bytes / 1_000_000);   // MB come nello Store (243 MB)
            } catch (WebViewUpdate.InOfficina io) {
                inOfficina = true;   // non e' un errore: riprende alla fine dell'officina
            } catch (WebViewUpdate.Fail f) {
                err = f.code == 0 ? L.s(R.string.err_offline)
                        : f.code == 403 ? L.s(R.string.err_not_car)
                        : f.code == 404 ? L.s(R.string.err_not_found)
                        : f.code == 507 ? L.s(R.string.err_space)
                        : L.f(R.string.err_generic, String.valueOf(f.code));   // i dettagli tecnici solo nel log
            } catch (Exception e) {
                Diag.line("webview.aggiorna", "errore inatteso " + e.getClass().getSimpleName());
                err = L.f(R.string.err_generic, e.getClass().getSimpleName());
            } finally {
                WebViewUpdate.end();
            }
            final String fe = err;
            final long mb = needMb;
            final boolean fermo = inOfficina;
            if (fe != null) {
                Diag.line("webview.aggiorna", "NON riuscito");
                LogSend.auto(this, LogSend.WEBVIEW);
            }
            main.post(() -> {
                getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                updState = null;
                if (fermo) {   // 0.3.6: officina accesa durante il download, niente finestre
                    if (webReady) cancelRelaunch();
                    else if (setupVisible()) setupFailed(L.s(R.string.officina_engine_wait));
                    return;
                }
                if (mb > 0) {
                    if (Officina.attiva(this)) return;   // niente domanda in officina
                    askData(mb);
                    return;
                }
                if (fe != null) lastUpdateFail = System.currentTimeMillis();
                if (webReady) {   // si stava navigando: niente schermata, solo un avviso
                    if (fe == null) {
                        prefs.edit().remove("setup_later").apply();
                        showBanner(L.s(R.string.setup_done), 0);
                        main.postDelayed(this::restart, 1500);
                    } else {
                        cancelRelaunch();
                        showBanner(L.s(R.string.update_failed_bg), 8000);
                    }
                    return;
                }
                if (fe == null) {
                    setupStatus.setText(L.s(R.string.setup_done));
                    setupBar.setProgress(1000);
                    setupBrowse.setVisibility(View.GONE);
                    prefs.edit().remove("setup_later").apply();
                    main.postDelayed(this::restart, 1500);
                } else {
                    setupFailed(fe);
                }
            });
        });
    }

    /**
     * Connessione dati: si chiede prima di scaricare (anche se il motore va aggiornato per forza). Sulla schermata del
     * motore la domanda e' nella schermata stessa; mentre si naviga e' una finestra. "Più tardi" non scarica niente:
     * col Wi-Fi il download riparte da solo dal pezzo a cui era arrivato.
     */
    private void askData(long mb) {
        boolean firstTime = setupVisible() && setupBar.getProgress() == 0;
        Diag.line("aggiornamento.rete", "dati · webview · " + mb + " MB · chiesto");
        if (setupVisible()) {
            setupAsk(firstTime ? L.f(R.string.data_webview_body, (int) mb) : L.f(R.string.data_ask, (int) mb));
            return;
        }
        if (isDestroyed() || dataDialog != null) return;
        dataDialog = confirm(L.f(R.string.data_ask, (int) mb), L.s(R.string.data_download), L.s(R.string.setup_later),
                false, true, ok -> {
                    dataDialog = null;
                    if (ok) {
                        Diag.line("aggiornamento.rete", "dati · webview · accettato (Scarica)");
                        beginUpdate(true, "ok per i dati");
                    } else {
                        dataRefused = true;
                        Diag.line("aggiornamento.rete", "dati · webview · rifiutato (Più tardi) · si aspetta il Wi-Fi");
                        showBanner(L.s(R.string.data_wait_wifi), 6000);
                    }
                });
    }

    private WebViewUpdate.Listener updateListener() {
        return new WebViewUpdate.Listener() {
            @Override
            public void progress(long done, long total) {
                main.post(() -> {
                    String txt = done >= total ? L.s(R.string.setup_installing)
                            : L.f(R.string.setup_progress, done / 1_000_000, total / 1_000_000);
                    updState = txt;
                    if (!setupVisible() || setupAsking) return;
                    setupBar.setProgress((int) (done * 1000 / Math.max(1, total)));
                    setupStatus.setText(txt);
                });
            }

            @Override
            public void retrying(int attempt, int max, int seconds) {
                main.post(() -> {
                    String txt = L.f(R.string.update_retry, seconds, attempt, max);
                    updState = txt;
                    if (webReady) showBanner(L.f(R.string.update_retry_bg, seconds), 6000);
                    else if (setupVisible()) setupStatus.setText(txt);
                });
            }

            @Override
            public void installing() {
                // si sta navigando col motore vecchio: Android chiudera' il browser quando cambia il motore,
                // quindi prima si salvano le schede e si prenota la riapertura
                CountDownLatch saved = new CountDownLatch(1);
                main.post(() -> {
                    updState = L.s(R.string.setup_installing);
                    if (webReady) {
                        if (!isDestroyed()) saveTabs();
                        if (foreground) relaunchLater(90_000);   // mai sopra un'altra app (es. navigatore)
                        showBanner(L.s(R.string.update_installing_bg), 0);
                    } else if (setupVisible()) {
                        setupBrowse.setVisibility(View.GONE);
                        setupStatus.setText(updState);
                    }
                    saved.countDown();
                });
                try {
                    saved.await(3, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        };
    }

    /** Riavvia l'app: dopo il cambio di motore web la WebView va caricata da zero. */
    private void restart() {
        if (foreground) relaunchLater(500);   // se si e' passati a un'altra app, il browser non le compare sopra
        finishAffinity();
        android.os.Process.killProcess(android.os.Process.myPid());
    }

    /** Riapre il browser tra ms millisecondi, anche se nel frattempo il processo viene chiuso. */
    private void relaunchLater(long ms) {
        ((AlarmManager) getSystemService(ALARM_SERVICE)).set(AlarmManager.RTC, System.currentTimeMillis() + ms, relaunchIntent());
    }

    private void cancelRelaunch() {
        ((AlarmManager) getSystemService(ALARM_SERVICE)).cancel(relaunchIntent());
    }

    private PendingIntent relaunchIntent() {
        Intent i = getPackageManager().getLaunchIntentForPackage(getPackageName());
        return PendingIntent.getActivity(this, 1, i, PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** Da Impostazioni: salva le schede e riparte dalla schermata di aggiornamento, prima di caricare il motore. */
    private void updateEngineNow() {
        saveTabs();
        prefs.edit().putBoolean("setup_now", true).commit();
        restart();
    }

    // ---------------------------------------------------------------- avvio del browser

    private void startBrowser(Intent i) {
        webReady = true;
        build();
        int[] cur = {0};
        for (String u : data.loadTabs(cur)) {
            Tab x = new Tab();
            x.url = u;
            tabs.add(x);
        }
        String start = urlFrom(i);
        if (start != null) newTab(start, null);
        else if (tabs.isEmpty()) newTab(null, null);
        else select(tabs.get(Math.max(0, Math.min(cur[0], tabs.size() - 1))));
        drive.start();
        guardOn = drive.moving();
        applyGuard(false);
        main.removeCallbacks(themeCheck);
        main.postDelayed(themeCheck, 60_000);
        main.postDelayed(() -> maybeNovita("apertura"), 1500);   // dopo il primo giro di layout
    }

    private String urlFrom(Intent i) {
        if (i == null) return null;
        if (Intent.ACTION_VIEW.equals(i.getAction()) && i.getData() != null) return i.getData().toString();
        if (Intent.ACTION_WEB_SEARCH.equals(i.getAction())) {
            String q = i.getStringExtra("query");
            if (q != null) return toUrl(q);
        }
        return null;
    }

    // ---------------------------------------------------------------- interfaccia

    private void build() {
        Window w = getWindow();
        w.setStatusBarColor(0);
        w.setNavigationBarColor(0);
        w.getDecorView().setOnSystemUiVisibilityChangeListener(vis -> {
            if ((vis & View.SYSTEM_UI_FLAG_FULLSCREEN) == 0) main.postDelayed(this::goFullscreen, 2500);
        });
        goFullscreen();
        // ricostruzione: se la scheda mostrava la pagina iniziale, deve restare li' (non tornare al sito aperto prima)
        final boolean wasHome = home != null && home.getVisibility() == View.VISIBLE;
        final boolean rebuilt = content != null;
        if (content != null) {   // ricostruzione (tema o lingua): le WebView restano, si spostano nel nuovo contenitore
            for (Tab x : tabs) if (x.web != null && x.web.getParent() != null) ((ViewGroup) x.web.getParent()).removeView(x.web);
            if (customView != null) exitFullscreen();
        }

        root = new FrameLayout(this);
        root.setBackgroundColor(t.bg);
        // senza questo Android ridarebbe il fuoco alla barra dell'indirizzo (primo campo della finestra)
        root.setFocusable(true);
        root.setFocusableInTouchMode(true);
        LinearLayout col = Ui.column(this);
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));

        // barra in alto
        bar = Ui.row(this);
        bar.setBackgroundColor(t.panel);
        bar.setPadding(Ui.dp(12), 0, Ui.dp(12), 0);
        col.addView(bar, new LinearLayout.LayoutParams(-1, Ui.dp(84)));
        back = Ui.iconButton(this, R.drawable.ic_back, t, v -> {
            if (home.getVisibility() == View.VISIBLE && tab.web != null && !TextUtils.isEmpty(tab.url)) showWeb();
            else if (tab.web != null && tab.web.canGoBack()) tab.web.goBack();
            else onBackPressed();
        });
        forward = Ui.iconButton(this, R.drawable.ic_forward, t, v -> {
            if (tab.web != null && tab.web.canGoForward()) tab.web.goForward();
        });
        reload = Ui.iconButton(this, R.drawable.ic_refresh, t, v -> {
            if (tab.web == null) return;
            if (tab.loading) tab.web.stopLoading();
            else tab.web.reload();
        });
        bar.addView(back);
        bar.addView(forward);
        bar.addView(reload);
        bar.addView(Ui.iconButton(this, R.drawable.ic_home, t, v -> showHome()));

        LinearLayout pill = Ui.row(this);
        pill.setBackground(Ui.round(t.chip, 26));
        pill.setPadding(Ui.dp(18), 0, Ui.dp(6), 0);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0, Ui.dp(58), 1);
        plp.leftMargin = Ui.dp(10);
        plp.rightMargin = Ui.dp(10);
        bar.addView(pill, plp);
        siteIcon = Ui.icon(this, R.drawable.ic_search, t.sub, 26);
        pill.addView(siteIcon);
        address = new EditText(this);
        address.setBackground(null);
        address.setSingleLine(true);
        address.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
        address.setTextColor(t.text);
        address.setHintTextColor(t.sub);
        address.setHint(L.s(R.string.address_hint));
        address.setSelectAllOnFocus(true);
        address.setImeOptions(EditorInfo.IME_ACTION_GO | EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN);
        address.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        address.setPadding(Ui.dp(14), 0, Ui.dp(8), 0);
        address.setOnEditorActionListener((v, id, ev) -> {
            if (id == EditorInfo.IME_ACTION_GO || (ev != null && ev.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                go(address.getText().toString());
                return true;
            }
            return false;
        });
        address.setOnFocusChangeListener((v, f) -> {
            if (!f) {
                hideKeyboard();
                suggestBox.setVisibility(View.GONE);
                showAddress();
            } else {
                if (!TextUtils.isEmpty(tab.url)) address.setText(tab.url);
                address.selectAll();
            }
        });
        address.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable e) {
                if (address.hasFocus()) suggest(e.toString());
            }
        });
        pill.addView(address, new LinearLayout.LayoutParams(0, -1, 1));
        star = Ui.iconButton(this, R.drawable.ic_star, t, v -> {
            if (tab.web == null || TextUtils.isEmpty(tab.url)) return;
            boolean on = data.toggleBookmark(tab.title, tab.url);
            toast(L.s(on ? R.string.bookmark_added : R.string.bookmark_removed));
            showAddress();
        });
        star.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(52), Ui.dp(52)));
        star.setPadding(Ui.dp(13), Ui.dp(13), Ui.dp(13), Ui.dp(13));
        pill.addView(star);

        bar.addView(Ui.iconButton(this, R.drawable.ic_mic, t, v -> voice()));
        FrameLayout tabsBtn = new FrameLayout(this);
        tabsBtn.setBackground(Ui.touch(0, t.track, 32));
        tabCount = Ui.text(this, "1", 17, t.text, true);
        tabCount.setGravity(Gravity.CENTER);
        tabCount.setBackground(Ui.stroke(0, t.text, 7));
        tabsBtn.addView(tabCount, new FrameLayout.LayoutParams(Ui.dp(32), Ui.dp(32), Gravity.CENTER));
        tabsBtn.setOnClickListener(v -> showTabs());
        bar.addView(tabsBtn, new LinearLayout.LayoutParams(Ui.dp(64), Ui.dp(64)));
        ImageView menuBtn = Ui.iconButton(this, R.drawable.ic_menu, t, v -> showMenu());
        menuBtn.setContentDescription(L.s(R.string.menu));   // lo trova anche MG4 Collaudo
        bar.addView(menuBtn);
        checkMainScreen();

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgressTintList(ColorStateList.valueOf(t.text));
        progress.setProgressBackgroundTintList(ColorStateList.valueOf(t.panel));
        progress.setVisibility(View.INVISIBLE);
        LinearLayout.LayoutParams prlp = new LinearLayout.LayoutParams(-1, Ui.dp(4));
        prlp.topMargin = -Ui.dp(2);
        prlp.bottomMargin = -Ui.dp(2);
        col.addView(progress, prlp);

        driveBanner = buildDriveBanner();   // 0.3.5: sopra la pagina, la spinge giu' (non copre i comandi del sito)
        col.addView(driveBanner, new LinearLayout.LayoutParams(-1, Ui.dp(DRIVE_BANNER_H)));
        content = new FrameLayout(this);
        content.setBackgroundColor(t.bg);
        col.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        home = new ScrollView(this);
        home.setFillViewport(true);
        content.addView(home, new FrameLayout.LayoutParams(-1, -1));
        veil = buildVeil();
        content.addView(veil, new FrameLayout.LayoutParams(-1, -1));

        // suggerimenti sotto la barra
        suggestBox = Ui.column(this);
        suggestBox.setBackground(Ui.round(t.panel, 18));
        suggestBox.setElevation(Ui.dp(10));
        suggestBox.setVisibility(View.GONE);
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(Ui.dp(900), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        slp.topMargin = Ui.dp(88);
        root.addView(suggestBox, slp);

        banner = Ui.text(this, "", 18, t.onText, true);
        banner.setBackground(Ui.round(t.text, 24));
        banner.setPadding(Ui.dp(26), Ui.dp(14), Ui.dp(26), Ui.dp(14));
        banner.setVisibility(View.GONE);
        FrameLayout.LayoutParams bnlp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        bnlp.bottomMargin = Ui.dp(26);
        root.addView(banner, bnlp);

        sheet = new FrameLayout(this);
        sheet.setBackgroundColor(t.scrim);
        sheet.setVisibility(View.GONE);
        sheet.setOnClickListener(v -> closeSheet());
        root.addView(sheet, new FrameLayout.LayoutParams(-1, -1));

        fullscreen = new FrameLayout(this);
        fullscreen.setBackgroundColor(Theme.VIDEO_BG);
        fullscreen.setVisibility(View.GONE);
        root.addView(fullscreen, new FrameLayout.LayoutParams(-1, -1));

        setContentView(root);
        column = col;
        if (!keyboardWatch) {   // una volta sola: la finestra resta la stessa anche quando si ricostruisce
            keyboardWatch = true;
            getWindow().getDecorView().getViewTreeObserver().addOnGlobalLayoutListener(() -> {
                if (column == null) return;
                android.graphics.Rect r = new android.graphics.Rect();
                View d = getWindow().getDecorView();
                d.getWindowVisibleDisplayFrame(r);
                int kb = d.getRootView().getHeight() - r.bottom;
                int pad = kb > Ui.dp(120) ? kb : 0;
                if (column.getPaddingBottom() != pad) column.setPadding(0, 0, 0, pad);
            });
        }
        for (Tab x : tabs) if (x.web != null) x.web.setBackgroundColor(t.bg);
        if (tab != null) {
            select(tab);
            if (wasHome) showHome();
        }
        if (settingsSection >= 0) {
            settings = null;
            buildSettings(settingsSection, settingsSub);
        }
        if (licenseAsset != null) {   // testo della licenza aperto: si ridisegna col tema nuovo
            String a = licenseAsset, ti = licenseTitle;
            licenseView = null;
            showLicenseText(a, ti);
        }
        // 0.3.6: banner di rischio e velo della marcia nascono nascosti: dopo un ridisegno (tema, lingua) si rimettono
        // subito come prima, senza aspettare il prossimo cambio di velocita'
        updateVeil();
        updateDriveBanner(marcia());
        if (rebuilt) Diag.line("verifica.marcia", "dopo il ridisegno: banner " + (driveBanner.getVisibility() == View.VISIBLE ? "visibile" : "nascosto")
                + " · velo " + (veil.getVisibility() == View.VISIBLE ? "visibile" : "nascosto")
                + " · " + (guardOn ? "in marcia" : "auto ferma") + " · voce " + (driveUse() ? "accesa" : "spenta"));
    }

    private TextView button(String label, boolean primary) {
        TextView b = Ui.text(this, label, 20, primary ? t.onText : t.text, true);
        b.setGravity(Gravity.CENTER);
        b.setMinWidth(Ui.dp(220));
        b.setPadding(Ui.dp(32), Ui.dp(18), Ui.dp(32), Ui.dp(18));
        b.setBackground(Ui.touch(primary ? t.text : t.chip, t.track, 30));
        return b;
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private void showBanner(String s, long ms) {
        banner.setText(s);
        banner.setVisibility(View.VISIBLE);
        banner.bringToFront();   // sopra i pannelli laterali (es. "Log inviato" dalle impostazioni)
        main.removeCallbacks(hideBanner);
        if (ms > 0) main.postDelayed(hideBanner, ms);
    }

    private final Runnable hideBanner = () -> {
        if (banner != null) banner.setVisibility(View.GONE);
    };

    private void unfocus() {
        if (address != null && address.hasFocus()) {
            address.clearFocus();
            root.requestFocus();
        }
    }

    private void hideKeyboard() {
        InputMethodManager im = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (im != null && address != null) im.hideSoftInputFromWindow(address.getWindowToken(), 0);
    }

    // ---------------------------------------------------------------- indirizzi e ricerca

    private String toUrl(String s) {
        s = s.trim();
        if (s.isEmpty()) return null;
        if (s.matches("(?i)^(https?|file|about|data|javascript):.*")) return s;
        if (!s.contains(" ") && (Patterns.WEB_URL.matcher(s).matches() || s.matches("^[\\w.-]+(:\\d+)?(/.*)?$") && s.contains("."))) {
            return "https://" + s;
        }
        int e = Math.max(0, Math.min(ENGINES.length - 1, prefs.getInt("engine", 0)));
        try {
            return ENGINES[e][1] + URLEncoder.encode(s, "UTF-8");
        } catch (Exception ex) {
            return ENGINES[e][1] + s;
        }
    }

    private void go(String text) {
        String u = toUrl(text);
        unfocus();
        if (u == null) return;
        tab.autoHttps = u.startsWith("https://") && !text.trim().toLowerCase(java.util.Locale.ROOT).startsWith("https://")
                && !u.startsWith(ENGINES[Math.max(0, Math.min(ENGINES.length - 1, prefs.getInt("engine", 0)))][1]) ? u : null;
        load(tab, u);
    }

    /** La pagina scritta senza http/https non risponde in https: si riprova in http (come Chrome). */
    private boolean httpFallback(Tab x, String failed) {
        if (x.autoHttps == null || failed == null || !failed.startsWith("https://")) return false;
        String host = Uri.parse(failed).getHost(), want = Uri.parse(x.autoHttps).getHost();
        if (host == null || !host.equals(want)) return false;
        x.autoHttps = null;
        x.web.loadUrl("http://" + failed.substring("https://".length()));
        return true;
    }

    private void suggest(String q) {
        suggestBox.removeAllViews();
        List<Data.Entry> list = data.suggest(q, 6);
        if (list.isEmpty()) {
            suggestBox.setVisibility(View.GONE);
            return;
        }
        for (Data.Entry e : list) {
            LinearLayout r = listRow(R.drawable.ic_history, e.title, e.url, null);
            r.setOnClickListener(v -> {
                unfocus();
                load(tab, e.url);
            });
            suggestBox.addView(r);
        }
        suggestBox.setVisibility(View.VISIBLE);
    }

    private void showAddress() {
        if (address == null || tab == null || address.hasFocus()) return;
        boolean isHome = home.getVisibility() == View.VISIBLE || TextUtils.isEmpty(tab.url);
        address.setText(isHome ? "" : displayUrl(tab.url));
        siteIcon.setImageResource(isHome ? R.drawable.ic_search
                : tab.url.startsWith("https:") ? R.drawable.ic_lock : R.drawable.ic_globe);
        boolean fav = !isHome && data.isBookmark(tab.url);
        star.setImageResource(fav ? R.drawable.ic_star_fill : R.drawable.ic_star);
        star.setVisibility(isHome ? View.GONE : View.VISIBLE);
        reload.setImageResource(tab.loading ? R.drawable.ic_close : R.drawable.ic_refresh);
        back.setAlpha(isHome && (tab.web == null || TextUtils.isEmpty(tab.url)) ? 0.35f : 1f);
        forward.setAlpha(tab.web != null && tab.web.canGoForward() && !isHome ? 1f : 0.35f);
        tabCount.setText(String.valueOf(tabs.size()));
        progress.setVisibility(tab.loading && !isHome ? View.VISIBLE : View.INVISIBLE);
        progress.setProgress(tab.progress);
    }

    private static String displayUrl(String u) {
        String s = u.replaceFirst("^https?://(www\\.)?", "");
        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }

    // ---------------------------------------------------------------- schede

    /** Al massimo MAX_TABS schede: si chiude quella usata meno di recente. */
    private void makeRoom() {
        if (tabs.size() < MAX_TABS) return;
        Tab old = null;
        for (Tab x : tabs) if (x != tab && (old == null || x.used < old.used)) old = x;
        if (old != null) closeTab(old);
    }

    private Tab newTab(String url, Tab parent) {
        makeRoom();
        Tab x = new Tab();
        x.parent = parent;
        x.desktop = prefs.getBoolean("desktop_default", false);
        tabs.add(x);
        select(x);
        if (url != null) load(x, url);
        else showHome();
        return x;
    }

    private void select(Tab x) {
        if (tab != null && tab != x && tab.web != null) {
            tab.web.onPause();
            if (tab.web.getParent() != null) content.removeView(tab.web);
        }
        tab = x;
        x.used = System.currentTimeMillis();
        if (x.web == null && !TextUtils.isEmpty(x.url)) {
            makeWeb(x);
            x.web.loadUrl(x.url);
        }
        if (x.web != null) {
            if (x.web.getParent() != null) ((ViewGroup) x.web.getParent()).removeView(x.web);
            content.addView(x.web, 0, new FrameLayout.LayoutParams(-1, -1));
            if (marcia().pagineFerme) guardWeb(x);
            else {
                x.web.onResume();
                if (guardOn) pauseVideos(x, true);   // voce accesa: pagina libera, video fermi
            }
        }
        if (TextUtils.isEmpty(x.url)) showHome();
        else showWeb();
        limitLive();
        updateVeil();
    }

    /** Tiene vive al massimo MAX_LIVE WebView: le schede piu' vecchie si ricaricano quando si riaprono. */
    private void limitLive() {
        List<Tab> live = new ArrayList<>();
        for (Tab x : tabs) if (x.web != null && x != tab) live.add(x);
        while (live.size() > MAX_LIVE - 1) {
            Tab old = live.get(0);
            for (Tab x : live) if (x.used < old.used) old = x;
            live.remove(old);
            sleep(old);
        }
    }

    private void sleep(Tab x) {
        if (x.web == null) return;
        if (x.web.getUrl() != null) x.url = x.web.getUrl();
        if (x.web.getParent() != null) ((ViewGroup) x.web.getParent()).removeView(x.web);
        x.web.destroy();
        x.web = null;
    }

    private void closeTab(Tab x) {
        int i = tabs.indexOf(x);
        if (i < 0) return;
        tabs.remove(x);
        for (Tab o : tabs) if (o.parent == x) o.parent = null;
        sleep(x);
        if (x == tab) {
            tab = null;
            if (tabs.isEmpty()) newTab(null, null);
            else select(tabs.get(Math.max(0, i - 1)));
        } else {
            showAddress();
        }
    }

    private void saveTabs() {
        if (!webReady) return;
        List<String> urls = new ArrayList<>();
        int cur = 0;
        for (Tab x : tabs) {
            String u = x.web != null && x.web.getUrl() != null ? x.web.getUrl() : x.url;
            if (TextUtils.isEmpty(u) || !u.startsWith("http")) continue;
            if (x == tab) cur = urls.size();
            urls.add(u);
        }
        data.saveTabs(urls, cur);
    }

    private void showHome() {
        if (tab != null && tab.web != null) tab.web.setVisibility(View.INVISIBLE);
        fillHome();
        home.setVisibility(View.VISIBLE);
        home.scrollTo(0, 0);
        showAddress();
        updateVeil();
    }

    private void showWeb() {
        home.setVisibility(View.GONE);
        if (tab.web != null) tab.web.setVisibility(View.VISIBLE);
        showAddress();
        updateVeil();
    }

    private void load(Tab x, String url) {
        if (x.web == null) makeWeb(x);
        if (x == tab) {
            if (x.web.getParent() == null) content.addView(x.web, 0, new FrameLayout.LayoutParams(-1, -1));
            x.url = url;
            showWeb();
        }
        x.url = url;
        x.web.loadUrl(url);
    }

    // ---------------------------------------------------------------- pagina iniziale

    private void fillHome() {
        LinearLayout box = Ui.column(this);
        box.setPadding(Ui.dp(60), Ui.dp(34), Ui.dp(60), Ui.dp(34));
        home.removeAllViews();
        home.addView(box);

        box.addView(sectionTitle(L.s(R.string.bookmarks)));
        LinearLayout grid = null;
        float widthDp = getResources().getDisplayMetrics().widthPixels / Ui.density;
        int perRow = Math.max(3, Math.min(8, (int) ((widthDp - 120) / 246))), n = 0;
        List<Data.Entry> marks = data.bookmarks;
        for (Data.Entry e : marks) {
            if (n % perRow == 0) {
                grid = Ui.row(this);
                grid.setGravity(Gravity.START);
                box.addView(grid);
            }
            grid.addView(tile(e));
            n++;
        }
        if (n % perRow == 0) {   // riquadro "Aggiungi" in fondo
            grid = Ui.row(this);
            grid.setGravity(Gravity.START);
            box.addView(grid);
        }
        grid.addView(addTile());
        if (marks.isEmpty()) box.addView(Ui.text(this, L.s(R.string.no_bookmarks), 18, t.sub, false));

        if (!data.history.isEmpty()) {
            TextView h = sectionTitle(L.s(R.string.recent));
            h.setPadding(0, Ui.dp(30), 0, Ui.dp(14));
            box.addView(h);
            LinearLayout list = Ui.column(this);
            list.setBackground(Ui.round(t.panel, 22));
            box.addView(list);
            for (int i = 0; i < Math.min(5, data.history.size()); i++) {
                Data.Entry e = data.history.get(i);
                LinearLayout r = listRow(R.drawable.ic_history, e.title, displayUrl(e.url), null);
                r.setOnClickListener(v -> load(tab, e.url));
                list.addView(r);
            }
        }
    }

    private TextView sectionTitle(String s) {
        TextView v = Ui.text(this, s, 20, t.sub, true);
        v.setPadding(0, 0, 0, Ui.dp(14));
        return v;
    }

    private View tile(Data.Entry e) {
        LinearLayout c = Ui.column(this);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(Ui.dp(8), Ui.dp(18), Ui.dp(8), Ui.dp(14));
        c.setBackground(Ui.touch(t.panel, t.track, 22));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(232), Ui.dp(158));
        lp.rightMargin = Ui.dp(14);
        lp.bottomMargin = Ui.dp(14);
        c.setLayoutParams(lp);

        FrameLayout badge = new FrameLayout(this);
        badge.setBackground(Ui.round(t.chip, 34));
        Bitmap icon = favicon(e.url);
        if (icon != null) {
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(icon);
            badge.addView(iv, new FrameLayout.LayoutParams(Ui.dp(40), Ui.dp(40), Gravity.CENTER));
        } else {
            String letter = e.title.isEmpty() ? "?" : e.title.substring(0, 1).toUpperCase();
            TextView lt = Ui.text(this, letter, 28, t.text, true);
            lt.setGravity(Gravity.CENTER);
            badge.addView(lt, new FrameLayout.LayoutParams(-1, -1));
        }
        c.addView(badge, new LinearLayout.LayoutParams(Ui.dp(68), Ui.dp(68)));
        TextView name = Ui.text(this, e.title, 17, t.text, false);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setGravity(Gravity.CENTER);
        name.setPadding(0, Ui.dp(14), 0, 0);
        c.addView(name, new LinearLayout.LayoutParams(-1, -2));
        c.setOnClickListener(v -> load(tab, e.url));
        c.setOnLongClickListener(v -> {
            editTile(e);
            return true;
        });
        return c;
    }

    /** Riquadro "Aggiungi": un sito scritto a mano nella pagina iniziale. */
    private View addTile() {
        LinearLayout c = Ui.column(this);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(Ui.dp(8), Ui.dp(18), Ui.dp(8), Ui.dp(14));
        c.setBackground(Ui.touch(t.bg, t.track, 22));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(232), Ui.dp(158));
        lp.rightMargin = Ui.dp(14);
        lp.bottomMargin = Ui.dp(14);
        c.setLayoutParams(lp);
        FrameLayout badge = new FrameLayout(this);
        badge.setBackground(Ui.stroke(0, t.sub, 34));
        ImageView plus = Ui.icon(this, R.drawable.ic_plus, t.sub, 30);
        badge.addView(plus, new FrameLayout.LayoutParams(Ui.dp(30), Ui.dp(30), Gravity.CENTER));
        c.addView(badge, new LinearLayout.LayoutParams(Ui.dp(68), Ui.dp(68)));
        TextView name = Ui.text(this, L.s(R.string.tile_add), 17, t.sub, false);
        name.setGravity(Gravity.CENTER);
        name.setPadding(0, Ui.dp(14), 0, 0);
        c.addView(name, new LinearLayout.LayoutParams(-1, -2));
        c.setOnClickListener(v -> tileForm(null));
        return c;
    }

    /** Pressione lunga su un riquadro: rinomina, sposta, elimina. */
    private void editTile(Data.Entry e) {
        openSheet(e.title, null);
        int i = data.bookmarks.indexOf(e), last = data.bookmarks.size() - 1;
        action(R.drawable.ic_text, L.s(R.string.tile_rename), displayUrl(e.url), () -> tileForm(e));
        if (i > 0) action(R.drawable.ic_back, L.s(R.string.tile_left), null, () -> {
            data.moveBookmark(e, -1);
            closeSheet();
            fillHome();
        });
        if (i >= 0 && i < last) action(R.drawable.ic_forward, L.s(R.string.tile_right), null, () -> {
            data.moveBookmark(e, 1);
            closeSheet();
            fillHome();
        });
        LinearLayout del = listRow(R.drawable.ic_trash, L.s(R.string.tile_delete), null, null);
        ((ImageView) del.getChildAt(0)).setColorFilter(Theme.DANGER);
        ((TextView) ((LinearLayout) del.getChildAt(1)).getChildAt(0)).setTextColor(Theme.DANGER);
        del.setOnClickListener(v -> {
            data.removeBookmark(e);
            closeSheet();
            fillHome();
        });
        sheetBody.addView(del);
    }

    /** Modulo nome + indirizzo: e == null aggiunge un riquadro, altrimenti lo rinomina. */
    private void tileForm(Data.Entry e) {
        openSheet(L.s(e == null ? R.string.tile_add_title : R.string.tile_rename), e == null ? null : () -> editTile(e));
        final EditText name = field(L.s(R.string.tile_name), e == null ? "" : e.title, false);
        final EditText addr = e == null ? field(L.s(R.string.tile_address), "", true) : null;
        TextView save = button(L.s(R.string.save), true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = Ui.dp(22);
        lp.leftMargin = Ui.dp(8);
        sheetBody.addView(save, lp);
        save.setOnClickListener(v -> {
            String n = name.getText().toString().trim();
            if (e != null) {
                if (!n.isEmpty()) data.renameBookmark(e, n);
            } else {
                String u = siteUrl(addr.getText().toString());
                if (u == null) {
                    toast(L.s(R.string.tile_bad_address));
                    return;
                }
                if (n.isEmpty()) {
                    String host = Uri.parse(u).getHost();
                    n = host == null ? u : host.replaceFirst("^www\\.", "");
                }
                if (!data.addBookmark(n, u)) toast(L.s(R.string.tile_exists));
            }
            hideKeyboardOf(name);
            closeSheet();
            fillHome();
        });
        name.requestFocus();
    }

    /** Indirizzo di un sito scritto a mano (non una ricerca): null se non sembra un indirizzo. */
    private static String siteUrl(String s) {
        s = s.trim();
        if (s.isEmpty() || s.contains(" ")) return null;
        if (!s.matches("(?i)^https?://.*")) s = "https://" + s;
        Uri u = Uri.parse(s);
        return u.getHost() != null && u.getHost().contains(".") ? s : null;
    }

    private EditText field(String hint, String value, boolean uri) {
        TextView label = Ui.text(this, hint, 16, t.sub, false);
        label.setPadding(Ui.dp(10), Ui.dp(16), 0, Ui.dp(8));
        sheetBody.addView(label);
        EditText f = new EditText(this);
        f.setSingleLine(true);
        f.setText(value);
        f.setSelectAllOnFocus(true);
        f.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        f.setTextColor(t.text);
        f.setHintTextColor(t.sub);
        f.setBackground(Ui.round(t.chip, 16));
        f.setPadding(Ui.dp(18), Ui.dp(14), Ui.dp(18), Ui.dp(14));
        f.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN | EditorInfo.IME_ACTION_DONE);
        if (uri) f.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        sheetBody.addView(f, new LinearLayout.LayoutParams(-1, -2));
        return f;
    }

    private void hideKeyboardOf(View v) {
        InputMethodManager im = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (im != null) im.hideSoftInputFromWindow(v.getWindowToken(), 0);
    }

    private File favFile(String url) {
        String h = Uri.parse(url).getHost();
        if (h == null) return null;
        File d = new File(getFilesDir(), "icone");
        if (!d.isDirectory() && !d.mkdirs()) return null;
        return new File(d, h.replaceFirst("^www\\.", "").replaceAll("[^A-Za-z0-9.-]", "_") + ".png");
    }

    private Bitmap favicon(String url) {
        File f = favFile(url);
        return f != null && f.exists() ? BitmapFactory.decodeFile(f.getPath()) : null;
    }

    private void saveFavicon(String url, Bitmap b) {
        File f = favFile(url);
        if (f == null || b == null || b.getWidth() < 16) return;
        try (FileOutputStream out = new FileOutputStream(f)) {
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
        } catch (Exception ignored) {
        }
    }

    // ---------------------------------------------------------------- WebView

    private String chromeVersion() {
        String ua = WebSettings.getDefaultUserAgent(this);
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("Chrome/([\\d.]+)").matcher(ua);
        return m.find() ? m.group(1) : "138.0.0.0";
    }

    /** Agente come Chrome per Android (senza "wv"), cosi' i siti non danno la versione ridotta per le app. */
    private String userAgent(boolean desktop) {
        if (desktop) {
            return "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/" + chromeVersion()
                    + " Safari/537.36";
        }
        return WebSettings.getDefaultUserAgent(this).replace("; wv)", ")").replace(" Version/4.0", "");
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void makeWeb(final Tab x) {
        WebView w = new WebView(this);
        x.web = w;
        w.setBackgroundColor(t.bg);
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setGeolocationEnabled(true);
        s.setSupportMultipleWindows(true);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setMediaPlaybackRequiresUserGesture(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setSupportZoom(true);
        s.setAllowFileAccess(false);
        s.setTextZoom(prefs.getInt("text_zoom", 115));
        applyDesktop(x);
        boolean hidden = WebFeatures.hideRequestedWith(s);   // l'accesso a Google rifiuta le app che si presentano come tali
        if (!featuresLogged) {
            featuresLogged = true;
            Diag.line("browser.motore", "scuro nativo " + (WebFeatures.nativeDark() ? "sì" : "no (ripiego CSS)")
                    + " · intestazione X-Requested-With " + (hidden ? "tolta" : "non si può togliere"));
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(w, true);
        applyDark(x);   // prima del caricamento: niente lampo bianco di notte
        w.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, true);
        installFrameGuard(x);   // 0.3.5: ferma i video anche negli iframe di altri siti, con la pagina libera
        if (marcia().pagineFerme) guardWeb(x);   // scheda nuova in marcia: ferma da subito

        w.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                String sc = u.getScheme() == null ? "" : u.getScheme();
                if (sc.equals("http") || sc.equals("https") || sc.equals("about") || sc.equals("data")
                        || sc.equals("blob") || sc.equals("javascript")) return false;
                try {   // tel:, mailto:, geo:, intent: ... ad altre app, se ci sono
                    Intent i = sc.equals("intent") ? Intent.parseUri(u.toString(), Intent.URI_INTENT_SCHEME)
                            : new Intent(Intent.ACTION_VIEW, u);
                    i.addCategory(Intent.CATEGORY_BROWSABLE);
                    i.setComponent(null);
                    startActivity(i);
                } catch (Exception e) {
                    if (sc.equals("intent")) {
                        try {
                            String fb = Intent.parseUri(u.toString(), Intent.URI_INTENT_SCHEME).getStringExtra("browser_fallback_url");
                            if (fb != null) v.loadUrl(fb);
                        } catch (Exception ignored) {
                        }
                    }
                }
                return true;
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                if (r.isForMainFrame() || !prefs.getBoolean("adblock", true)) return null;
                if (AdBlock.blocked(r.getUrl())) {
                    x.blocked++;
                    return AdBlock.empty();
                }
                return null;
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest r, android.webkit.WebResourceError e) {
                if (!r.isForMainFrame()) return;
                x.failed = true;
                String d = e.getDescription() == null ? "" : e.getDescription().toString();
                Diag.line("browser.errore", "pagina · codice " + e.getErrorCode()
                        + (d.matches("net::ERR_[A-Z0-9_]{1,60}") ? " " + d : ""));   // mai l'indirizzo
                httpFallback(x, r.getUrl().toString());
            }

            @Override
            public void onReceivedSslError(WebView v, android.webkit.SslErrorHandler h, android.net.http.SslError e) {
                h.cancel();
                x.failed = true;
                Diag.line("browser.errore", "pagina · certificato non valido (errore ssl " + e.getPrimaryError() + ")");
                httpFallback(x, e.getUrl());
            }

            @Override
            public boolean onRenderProcessGone(WebView v, android.webkit.RenderProcessGoneDetail d) {
                renderGone(x, v, d.didCrash());
                return true;   // altrimenti Android chiude tutto il browser
            }

            @Override
            public void onPageStarted(WebView v, String url, Bitmap fav) {
                x.loading = true;
                x.url = url;
                x.blocked = 0;
                x.failed = false;
                if (x == tab) showAddress();
            }

            @Override
            public void onPageCommitVisible(WebView v, String url) {
                applyDark(x);
                if (guardOn) pauseVideos(x, true);
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                x.loading = false;
                x.url = url;
                x.autoHttps = null;   // l'eventuale errore https e' gia' arrivato prima (onReceivedError)
                applyDark(x);
                if (guardOn) pauseVideos(x, true);
                if (!url.startsWith("about:") && !x.failed) data.visit(v.getTitle(), url);
                if (x == tab) showAddress();
            }

            @Override
            public void doUpdateVisitedHistory(WebView v, String url, boolean reload) {
                x.url = url;
                if (x == tab) showAddress();
            }
        });

        w.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView v, int p) {
                x.progress = p;
                if (x == tab) {
                    progress.setProgress(p);
                    progress.setVisibility(p < 100 && home.getVisibility() != View.VISIBLE ? View.VISIBLE : View.INVISIBLE);
                }
            }

            @Override
            public void onReceivedTitle(WebView v, String title) {
                x.title = title;
            }

            @Override
            public void onReceivedIcon(WebView v, Bitmap icon) {
                saveFavicon(v.getUrl() == null ? x.url : v.getUrl(), icon);
            }

            @Override
            public void onShowCustomView(View view, CustomViewCallback cb) {
                if (guardOn) {   // niente video a schermo intero durante la guida
                    cb.onCustomViewHidden();
                    showBanner(L.s(R.string.drive_paused), 4000);
                    Diag.line("browser.video", "schermo intero bloccato (auto in movimento)");
                    return;
                }
                if (customView != null) exitFullscreen();
                try {
                    if (view.getParent() != null) ((ViewGroup) view.getParent()).removeView(view);
                    fullscreen.addView(view, new FrameLayout.LayoutParams(-1, -1));
                } catch (Exception ex) {
                    Diag.line("browser.video", "schermo intero non partito · " + ex.getClass().getSimpleName());
                    cb.onCustomViewHidden();
                    return;
                }
                customView = view;
                customCallback = cb;
                fullscreen.setVisibility(View.VISIBLE);
                goFullscreen();
            }

            @Override
            public void onHideCustomView() {
                exitFullscreen();
            }

            @Override
            public boolean onCreateWindow(WebView v, boolean dialog, boolean user, Message msg) {
                if (!user) return false;   // finestre che si aprono da sole: no
                makeRoom();
                Tab n = new Tab();
                n.parent = x;
                n.desktop = x.desktop;
                n.url = "about:blank";   // la WebView nuova non deve aver caricato niente prima del trasporto
                tabs.add(n);
                makeWeb(n);
                select(n);
                ((WebView.WebViewTransport) msg.obj).setWebView(n.web);
                msg.sendToTarget();
                return true;
            }

            @Override
            public void onCloseWindow(WebView v) {
                main.post(() -> {
                    if (x == tab && customView != null) exitFullscreen();
                    closeTab(x);
                });
            }

            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback cb) {
                ask(L.f(R.string.perm_location, Uri.parse(origin).getHost()), ok -> {
                    if (ok) withPermission(Manifest.permission.ACCESS_FINE_LOCATION, () -> cb.invoke(origin, true, true));
                    else cb.invoke(origin, false, false);
                });
            }

            @Override
            public void onPermissionRequest(PermissionRequest r) {
                boolean audio = false;
                for (String res : r.getResources()) if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(res)) audio = true;
                if (!audio) {
                    r.deny();
                    return;
                }
                main.post(() -> ask(L.f(R.string.perm_mic, r.getOrigin().getHost()), ok -> {
                    if (ok) withPermission(Manifest.permission.RECORD_AUDIO,
                            () -> r.grant(new String[]{PermissionRequest.RESOURCE_AUDIO_CAPTURE}));
                    else r.deny();
                }));
            }

            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = cb;
                try {
                    startActivityForResult(p.createIntent(), REQ_FILE);
                    return true;
                } catch (ActivityNotFoundException e) {
                    fileCallback = null;
                    toast(L.s(R.string.not_available));
                    return false;
                }
            }
        });

        w.setDownloadListener((url, ua, disp, mime, len) -> {
            try {
                String name = URLUtil.guessFileName(url, disp, mime);
                DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url));
                r.setMimeType(mime);
                r.addRequestHeader("User-Agent", ua);
                String ck = CookieManager.getInstance().getCookie(url);
                if (ck != null) r.addRequestHeader("Cookie", ck);
                r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
                ((DownloadManager) getSystemService(DOWNLOAD_SERVICE)).enqueue(r);
                toast(L.f(R.string.downloading, name));
                Diag.line("browser.download", "avviato");
            } catch (Exception e) {
                Diag.line("browser.errore", "download · " + e.getClass().getSimpleName());
                toast(L.s(R.string.not_available));
            }
        });
    }

    private void applyDesktop(Tab x) {
        if (x.web == null) return;
        WebSettings s = x.web.getSettings();
        s.setUserAgentString(userAgent(x.desktop));
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(x.desktop);
    }

    private interface Answer {
        void on(boolean ok);
    }

    private void ask(String msg, Answer a) {
        confirm(msg, L.s(R.string.allow), L.s(R.string.deny), false, a);
    }

    /** Domanda si'/no nei colori MG4 (al posto del dialogo di sistema). Indietro o tocco fuori = no. */
    private void confirm(String msg, String yes, String no, boolean danger, Answer a) {
        confirm(msg, yes, no, danger, false, a);
    }

    /** noDefault: la scelta di serie (pulsante pieno) e' "no", es. "Più tardi" prima di scaricare con i dati. */
    private Dialog confirm(String msg, String yes, String no, boolean danger, boolean noDefault, Answer a) {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        final boolean[] done = {false};
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(Ui.round(t.panel, 28));
        box.setPadding(Ui.dp(36), Ui.dp(32), Ui.dp(36), Ui.dp(28));
        TextView m = Ui.text(this, msg, 20, t.text, false);
        m.setLineSpacing(0, 1.15f);
        box.addView(m, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
        rp.topMargin = Ui.dp(28);
        box.addView(row, rp);
        TextView bNo = button(no, noDefault);
        TextView bYes;
        if (noDefault) {
            bYes = button(yes, false);
        } else {
            bYes = Ui.text(this, yes, 20, danger ? 0xFFFFFFFF : t.onText, true);
            bYes.setGravity(Gravity.CENTER);
            bYes.setMinWidth(Ui.dp(220));
            bYes.setPadding(Ui.dp(32), Ui.dp(18), Ui.dp(32), Ui.dp(18));
            bYes.setBackground(Ui.touch(danger ? Theme.DANGER : t.text, t.track, 30));
        }
        row.addView(bNo);
        LinearLayout.LayoutParams yp = new LinearLayout.LayoutParams(-2, -2);
        yp.leftMargin = Ui.dp(14);
        row.addView(bYes, yp);
        bNo.setOnClickListener(v -> d.cancel());
        bYes.setOnClickListener(v -> {
            done[0] = true;
            d.dismiss();
            a.on(true);
        });
        d.setOnCancelListener(x -> {
            if (!done[0]) a.on(false);
        });
        d.setContentView(box);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            w.setLayout(Ui.dp(760), ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setDimAmount(0.6f);
            // senza fuoco mentre si apre, cosi' le barre di sistema restano nascoste (schermo intero dell'auto)
            w.setFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
            w.getDecorView().setSystemUiVisibility(getWindow().getDecorView().getSystemUiVisibility());
        }
        d.show();
        if (w != null) w.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        // 0.3.6: se il tema cambia mentre la domanda e' aperta, si ridisegna uguale coi colori nuovi (stessa risposta)
        openConfirm = d;
        openConfirmRedo = () -> {
            done[0] = true;   // la vecchia non risponde
            d.dismiss();
            Dialog nd = confirm(msg, yes, no, danger, noDefault, a);
            if (dataDialog == d) dataDialog = nd;
        };
        d.setOnDismissListener(x -> {
            if (openConfirm == d) {
                openConfirm = null;
                openConfirmRedo = null;
            }
        });
        return d;
    }

    private Dialog openConfirm;
    private Runnable openConfirmRedo;

    /** Chiude una domanda senza risposta (es. la domanda dei dati quando si accende l'officina). */
    private void closeConfirmQuietly(Dialog d) {
        if (d == null) return;
        if (openConfirm == d) {
            openConfirm = null;
            openConfirmRedo = null;
        }
        d.setOnCancelListener(null);
        d.dismiss();
    }

    private void exitFullscreen() {
        if (customView == null) return;
        fullscreen.removeView(customView);
        fullscreen.setVisibility(View.GONE);
        customView = null;
        if (customCallback != null) customCallback.onCustomViewHidden();
        customCallback = null;
        goFullscreen();
        if (themePending) main.post(() -> applyTheme("fine del video a schermo intero"));
    }

    @Override
    protected void onActivityResult(int req, int res, Intent d) {
        super.onActivityResult(req, res, d);
        if (req == REQ_FILE && fileCallback != null) {
            fileCallback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, d));
            fileCallback = null;
        } else if (req == REQ_VOICE && res == RESULT_OK && d != null) {
            ArrayList<String> r = d.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (r != null && !r.isEmpty()) go(r.get(0));
        }
    }

    // ---------------------------------------------------------------- rendering morto

    /**
     * Il processo che disegna le pagine e' morto (crash o chiuso da Android per la memoria). La WebView di quella scheda
     * non si puo' piu' usare: si toglie e, se e' la scheda aperta, si ricarica. Se muore di nuovo entro 30 secondi
     * non si insiste: si apre la pagina iniziale (niente ricariche a ripetizione).
     */
    private void renderGone(Tab x, WebView v, boolean crashed) {
        // su Android 9 le schede condividono lo stesso processo di rendering: un evento = un richiamo per scheda.
        // Si scrive e si invia una volta sola per evento (finestra di 5 secondi).
        long t0 = android.os.SystemClock.elapsedRealtime();
        if (t0 - lastRenderGone > 5000) {
            int live = 0;
            for (Tab o : tabs) if (o.web != null) live++;
            Diag.line("browser.render", (crashed ? "crash del processo di rendering" : "rendering chiuso dal sistema (di solito per memoria)")
                    + " · RAM libera " + freeRamMb() + " MB · schede vive " + live);
            LogSend.auto(this, LogSend.RENDER);
        }
        lastRenderGone = t0;
        if (customView != null && x == tab) exitFullscreen();
        if (x.web == v) {
            if (v.getUrl() != null) x.url = v.getUrl();
            if (v.getParent() != null) ((ViewGroup) v.getParent()).removeView(v);
            x.web = null;
        }
        v.destroy();
        long now = android.os.SystemClock.elapsedRealtime();
        boolean again = now - x.renderGoneAt < 30_000;
        x.renderGoneAt = now;
        if (x != tab) return;
        if (again) {
            x.url = "";
            showBanner(L.s(R.string.render_gone_stop), 5000);
            showHome();
        } else {
            showBanner(L.s(R.string.render_gone), 4000);
            main.post(() -> {
                if (x == tab) select(x);
            });
        }
    }

    // ---------------------------------------------------------------- pagine scure di notte

    private static final String DARK_ON = "(function(){var s=document.getElementById('mg4-dark');if(!s){s=document.createElement('style');"
            + "s.id='mg4-dark';(document.head||document.documentElement).appendChild(s);}"
            + "s.textContent='html{filter:invert(.9) hue-rotate(180deg)!important;background:#0a0b0d!important;min-height:100%!important}"
            + "img,video,picture,canvas,iframe,embed,object,[style*=\"background-image\"]{filter:invert(1) hue-rotate(180deg)!important}';})()";
    private static final String DARK_OFF = "(function(){var s=document.getElementById('mg4-dark');if(s)s.remove();})()";

    /**
     * Pagine scure di notte: con la WebView 138 lo scuro vero del motore (i siti con un tema scuro usano il loro);
     * con la WebView 66 il ripiego, un filtro CSS che inverte i colori.
     */
    private void applyDark(Tab x) {
        if (x.web == null) return;
        boolean on = !t.day && prefs.getBoolean("dark_pages", false);
        if (WebFeatures.setDark(x.web.getSettings(), on)) {
            x.web.evaluateJavascript(DARK_OFF, null);   // se prima c'era il ripiego, lo tolgo
        } else {
            x.web.evaluateJavascript(on ? DARK_ON : DARK_OFF, null);
        }
    }

    // ---------------------------------------------------------------- guida: video in pausa

    private static final String PAUSE_JS = "(function(){window.__mg4d=%s;if(!window.__mg4h){window.__mg4h=1;"
            + "document.addEventListener('play',function(e){if(window.__mg4d&&e.target&&e.target.pause&&e.target.tagName==='VIDEO')e.target.pause();},true);}"
            + "document.querySelectorAll('video').forEach(function(v){if(window.__mg4d){if(!v.paused){v.__mg4p=1;v.pause();}}"
            + "else if(v.__mg4p){v.__mg4p=0;var p=v.play();if(p&&p.catch)p.catch(function(){});}});})()";   // da fermi riparte solo quello fermato da noi

    private void pauseVideos(Tab x, boolean on) {
        if (x.web != null) x.web.evaluateJavascript(String.format(java.util.Locale.US, PAUSE_JS, on ? "true" : "false"), null);
    }

    private void onMoving(boolean moving) {
        guardOn = moving;
        if (!webReady || isDestroyed()) return;   // l'avviso puo' arrivare dal thread della guida dopo la chiusura
        applyGuard(moving);
        if (moving) {
            exitFullscreen();
            if (!marcia().banner) showBanner(L.s(R.string.drive_paused), 4000);   // con la voce accesa c'e' gia' il banner fisso
        } else {
            main.postDelayed(() -> maybeNovita("auto ferma"), 1500);   // novità rimandate in marcia
        }
    }

    /** 0.3.5: cosa succede adesso (RegolaMarcia): pagine ferme o libere, banner, video fermi. */
    private RegolaMarcia.Esito marcia() {
        return RegolaMarcia.decidi(guardOn, driveUse(), webReady && WebFeatures.frameScripts());
    }

    private boolean driveUse() {
        return prefs.getBoolean(PREF_DRIVE_USE, false);
    }

    /**
     * Applica lo stato di marcia a tutte le schede. In marcia i video si fermano sempre (JS della pagina e, con la
     * WebView aggiornata, uno script in ogni iframe). Voce spenta: anche WebView.onPause() di ogni scheda e
     * pauseTimers() (fermano anche gli iframe), velo con l'avviso. Voce accesa: pagine libere e banner in alto.
     * Da fermi: resumeTimers(), onResume() della scheda davanti, via velo e banner. Le pagine si riprendono solo con il
     * browser davanti.
     */
    private void applyGuard(boolean justStarted) {
        if (!webReady) return;
        RegolaMarcia.Esito e = marcia();
        boolean ok = true;
        WebView any = null;
        for (Tab x : tabs) {
            if (x.web == null) continue;
            any = x.web;
            frameState(x, guardOn);
            if (e.pagineFerme) ok &= guardWeb(x);
            else if (guardOn) pauseVideos(x, true);
        }
        if (!e.pagineFerme && foreground) {
            if (timersPaused && any != null) {
                try {
                    any.resumeTimers();
                    timersPaused = false;
                } catch (Throwable ignored) {
                }
            }
            if (tab != null && tab.web != null) tab.web.onResume();
            if (!guardOn) for (Tab x : tabs) pauseVideos(x, false);   // dopo onResume: riparte il video fermato per la marcia
        }
        updateVeil();
        updateDriveBanner(e);
        drive.uso = (driveUse() ? "voce accesa" : "voce spenta") + " · pagine " + (e.pagineFerme ? "ferme" : "libere")
                + " · video fermi sì" + (driveUse() && !WebFeatures.frameScripts() ? " (motore web vecchio: pagine ferme)" : "");
        if (justStarted && guardOn && foreground) drive.paused(e.pagineFerme ? ok && (any == null || timersPaused) : WebFeatures.frameScripts());
    }

    /** Script in ogni riquadro della pagina: in marcia ferma i video e chiude lo schermo intero; da fermi li riprende. */
    private static final String FRAME_JS = "(function(){if(window.__mg4g)return;window.__mg4g=1;var d=false,ch=window.mg4guida;"
            + "function stop(){document.querySelectorAll('video').forEach(function(v){if(!v.paused){v.__mg4p=1;v.pause();}});"
            + "try{if(document.fullscreenElement&&document.exitFullscreen)document.exitFullscreen();}catch(e){}}"
            + "function go(){document.querySelectorAll('video').forEach(function(v){if(v.__mg4p){v.__mg4p=0;var p=v.play();if(p&&p.catch)p.catch(function(){});}});}"
            + "document.addEventListener('play',function(e){if(d&&e.target&&e.target.tagName==='VIDEO')e.target.pause();},true);"
            + "if(ch){ch.onmessage=function(m){var on=m.data==='1';if(on)stop();if(on===d)return;d=on;if(!on)go();};ch.postMessage('ciao');}})()";

    /** Con la WebView aggiornata: script in tutti i riquadri (anche di altri siti) e canale per l'ordine «ferma i video». */
    private void installFrameGuard(Tab x) {
        if (x.web == null || !WebFeatures.frameScripts()) return;
        try {
            java.util.Set<String> all = java.util.Collections.singleton("*");
            androidx.webkit.WebViewCompat.addWebMessageListener(x.web, "mg4guida", all, (view, msg, origin, isMain, reply) -> {
                synchronized (x.frames) {
                    x.frames.add(reply);
                    if (x.frames.size() > 64) x.frames.remove(0);   // riquadri di pagine vecchie: si tengono gli ultimi
                }
                reply.postMessage(guardOn ? "1" : "0");
            });
            androidx.webkit.WebViewCompat.addDocumentStartJavaScript(x.web, FRAME_JS, all);
        } catch (Throwable e) {
            Diag.line("guida.marcia", "script nei riquadri non installato · " + e.getClass().getSimpleName());
        }
    }

    private void frameState(Tab x, boolean on) {
        List<androidx.webkit.JavaScriptReplyProxy> copy;
        synchronized (x.frames) {
            copy = new ArrayList<>(x.frames);
        }
        for (androidx.webkit.JavaScriptReplyProxy r : copy) {
            try {
                r.postMessage(on ? "1" : "0");
            } catch (Throwable ignored) {   // riquadro gia' chiuso
            }
        }
    }

    /** Altezza del banner in marcia (dp): al massimo 40, come chiede la regola. */
    static final int DRIVE_BANNER_H = 40;
    /** Testo scuro sul banner caldo FF7A3D: il "text" giorno della palette, leggibile di giorno e di notte. */
    static final int ON_WARM = 0xFF111318;

    private LinearLayout buildDriveBanner() {
        LinearLayout b = Ui.row(this);
        b.setGravity(Gravity.CENTER);
        b.setBackgroundColor(t.warm);
        b.setPadding(Ui.dp(16), 0, Ui.dp(16), 0);
        ImageView ic = new ImageView(this);
        ic.setImageResource(R.drawable.ic_warn);
        ic.setColorFilter(ON_WARM);
        b.addView(ic, new LinearLayout.LayoutParams(Ui.dp(24), Ui.dp(24)));
        TextView tx = Ui.text(this, L.s(R.string.drive_banner), 18, ON_WARM, true);
        tx.setPadding(Ui.dp(10), 0, 0, 0);
        tx.setSingleLine(true);
        b.addView(tx);
        b.setVisibility(View.GONE);
        b.setTag("guida.banner");
        return b;
    }

    private void updateDriveBanner(RegolaMarcia.Esito e) {
        if (driveBanner == null) return;
        boolean show = e.banner;
        driveBanner.setVisibility(show ? View.VISIBLE : View.GONE);
        // solo quando cambia: banner mostrato / tolto, o voce accesa con il motore web vecchio (pagine ferme)
        String key = show ? "banner mostrato" : e.perche.contains("motore") ? e.perche : "banner tolto";
        if (!key.equals(lastMarcia)) {
            if (lastMarcia != null || !"banner tolto".equals(key)) Diag.line("guida.marcia", key + (guardOn ? " · in marcia" : " · auto ferma"));
            lastMarcia = key;
        }
    }

    /** Ferma una scheda per la marcia. True se pagina e timer sono fermi. */
    private boolean guardWeb(Tab x) {
        if (x.web == null) return true;
        try {
            pauseVideos(x, true);
            x.web.onPause();
            x.web.pauseTimers();   // vale per tutte le WebView del browser, iframe compresi
            timersPaused = true;
            return true;
        } catch (Throwable e) {
            Diag.line("browser.video", "pausa in marcia non riuscita · " + e.getClass().getSimpleName());
            return false;
        }
    }

    private FrameLayout buildVeil() {
        FrameLayout v = new FrameLayout(this);
        v.setBackgroundColor(t.scrim);
        v.setClickable(true);   // la pagina sotto e' ferma: niente tocchi
        v.setVisibility(View.GONE);
        LinearLayout box = Ui.column(this);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setBackground(Ui.round(t.panel, 28));
        box.setPadding(Ui.dp(48), Ui.dp(36), Ui.dp(48), Ui.dp(36));
        TextView title = Ui.text(this, L.s(R.string.drive_veil_title), 26, t.text, true);
        title.setGravity(Gravity.CENTER);
        box.addView(title);
        TextView sub = Ui.text(this, L.s(R.string.drive_veil_sub), 19, t.sub, false);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, Ui.dp(12), 0, 0);
        box.addView(sub);
        v.addView(box, new FrameLayout.LayoutParams(Ui.dp(820), -2, Gravity.CENTER));
        return v;
    }

    /** Velo sopra la pagina in marcia; sulla pagina iniziale (niente video) non serve. */
    private void updateVeil() {
        if (veil == null) return;
        boolean show = marcia().pagineFerme && tab != null && tab.web != null && home.getVisibility() != View.VISIBLE;
        veil.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) veil.bringToFront();
    }

    // ---------------------------------------------------------------- voce

    private void voice() {
        withPermission(Manifest.permission.RECORD_AUDIO, this::listen);
    }

    private void listen() {
        if (SpeechRecognizer.isRecognitionAvailable(this)) {
            if (recognizer == null) recognizer = SpeechRecognizer.createSpeechRecognizer(this);
            recognizer.setRecognitionListener(new RecognitionListener() {
                public void onReadyForSpeech(Bundle b) {
                    showBanner(L.s(R.string.speak_now), 0);
                }
                public void onBeginningOfSpeech() {}
                public void onRmsChanged(float v) {}
                public void onBufferReceived(byte[] b) {}
                public void onEndOfSpeech() {
                    showBanner(L.s(R.string.listening_done), 0);
                }
                public void onError(int e) {
                    Diag.line("browser.voce", "errore " + e);
                    showBanner(L.s(e == SpeechRecognizer.ERROR_NO_MATCH || e == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                            ? R.string.voice_nothing : R.string.voice_error), 3000);
                }
                public void onResults(Bundle b) {
                    hideBanner.run();
                    ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (r != null && !r.isEmpty()) go(r.get(0));
                }
                public void onPartialResults(Bundle b) {
                    ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (r != null && !r.isEmpty() && !r.get(0).isEmpty()) showBanner(r.get(0), 0);
                }
                public void onEvent(int t, Bundle b) {}
            });
            recognizer.startListening(voiceIntent());
            return;
        }
        try {
            startActivityForResult(voiceIntent(), REQ_VOICE);
        } catch (ActivityNotFoundException e) {
            Diag.line("browser.voce", "riconoscimento vocale non disponibile sull'auto");
            toast(L.s(R.string.voice_unavailable));
        }
    }

    private Intent voiceIntent() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, L.resolve(prefs.getString("lang", L.AUTO)));
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        return i;
    }

    // ---------------------------------------------------------------- pannelli laterali

    /** Riapre il pannello aperto col tema nuovo; null = pannello con campi da scrivere (il tema aspetta la chiusura). */
    private Runnable sheetReopen;

    private void openSheet(String title, Runnable onBack) {
        sheetReopen = null;
        sheet.removeAllViews();
        LinearLayout panel = Ui.column(this);
        panel.setBackground(Ui.round(t.panel, 0));
        panel.setClickable(true);
        panel.setElevation(Ui.dp(16));
        sheet.addView(panel, new FrameLayout.LayoutParams(Ui.dp(620), -1, Gravity.END));

        LinearLayout head = Ui.row(this);
        head.setPadding(Ui.dp(12), 0, Ui.dp(12), 0);
        if (onBack != null) head.addView(Ui.iconButton(this, R.drawable.ic_back, t, v -> onBack.run()));
        TextView tv = Ui.text(this, title, 24, t.text, true);
        tv.setPadding(Ui.dp(onBack == null ? 16 : 4), 0, 0, 0);
        head.addView(tv, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView x = Ui.closeSmall(this, t, L.s(R.string.close), v -> closeSheet());   // 0.3.4: tasto piccolo
        head.addView(x);
        panel.addView(head, new LinearLayout.LayoutParams(-1, Ui.dp(84)));
        checkX("pannelli e menu", x);

        ScrollView sc = new ScrollView(this);
        sheetBody = Ui.column(this);
        sheetBody.setPadding(Ui.dp(14), 0, Ui.dp(14), Ui.dp(20));
        sc.addView(sheetBody);
        panel.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1));
        sheet.setVisibility(View.VISIBLE);
        unfocus();
    }

    private void closeSheet() {
        sheet.setVisibility(View.GONE);
        sheet.removeAllViews();
        sheetReopen = null;
        goFullscreen();
        if (themePending) main.post(() -> applyTheme("pannello chiuso"));
    }

    /** Riga di elenco: icona, titolo, sottotitolo, a destra un elemento facoltativo (interruttore, testo, X). */
    private LinearLayout listRow(int icon, String title, String sub, View right) {
        LinearLayout r = Ui.row(this);
        r.setPadding(Ui.dp(18), Ui.dp(12), Ui.dp(14), Ui.dp(12));
        r.setMinimumHeight(Ui.dp(76));
        r.setBackground(Ui.touch(0, t.track, 16));
        r.addView(Ui.icon(this, icon, t.text, 28));
        LinearLayout txt = Ui.column(this);
        txt.setPadding(Ui.dp(20), 0, Ui.dp(10), 0);
        TextView a = Ui.text(this, title, 20, t.text, false);
        a.setSingleLine(true);
        a.setEllipsize(TextUtils.TruncateAt.END);
        txt.addView(a);
        if (sub != null && !sub.isEmpty()) {
            TextView b = Ui.text(this, sub, 16, t.sub, false);
            boolean link = !sub.contains(" ") || sub.contains(" · ");   // indirizzo, o "data · indirizzo" della cronologia
            if (link) {   // indirizzi: una riga, tagliati al centro
                b.setSingleLine(true);
                b.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            } else {      // descrizioni: fino a due righe
                b.setMaxLines(2);
                b.setEllipsize(TextUtils.TruncateAt.END);
                b.setLineSpacing(0, 1.1f);
            }
            b.setPadding(0, Ui.dp(6), 0, 0);
            txt.addView(b);
        }
        r.addView(txt, new LinearLayout.LayoutParams(0, -2, 1));
        if (right != null) r.addView(right);
        return r;
    }

    private void action(int icon, String title, String sub, Runnable r) {
        LinearLayout row = listRow(icon, title, sub, null);
        row.setOnClickListener(v -> r.run());
        sheetBody.addView(row);
    }

    private interface Toggle {
        void on(boolean value);
    }

    private void toggle(int icon, String title, String sub, boolean value, Toggle cb) {
        final Switch sw = new Switch(this);
        sw.setChecked(value);
        sw.setThumbTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{t.text, t.sub}));
        sw.setTrackTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{t.glow, t.track}));
        sw.setClickable(false);
        sw.setScaleX(1.3f);
        sw.setScaleY(1.3f);
        LinearLayout.LayoutParams swl = new LinearLayout.LayoutParams(-2, -2);
        swl.leftMargin = Ui.dp(12);
        swl.rightMargin = Ui.dp(14);   // l'interruttore e' ingrandito: margine per non tagliarlo sul bordo
        sw.setLayoutParams(swl);
        LinearLayout row = listRow(icon, title, sub, sw);
        row.setOnClickListener(v -> {
            sw.setChecked(!sw.isChecked());
            cb.on(sw.isChecked());
        });
        sheetBody.addView(row);
    }

    private void showMenu() {
        openSheet(L.s(R.string.menu), null);
        sheetReopen = this::showMenu;
        action(R.drawable.ic_plus, L.s(R.string.new_tab), null, () -> {
            closeSheet();
            newTab(null, null);
            address.requestFocus();
        });
        action(R.drawable.ic_star, L.s(R.string.bookmarks), null, this::showBookmarks);
        action(R.drawable.ic_history, L.s(R.string.history), null, this::showHistory);
        if (tab.web != null && !TextUtils.isEmpty(tab.url)) {
            toggle(R.drawable.ic_desktop, L.s(R.string.desktop_site), L.s(R.string.desktop_site_sub), tab.desktop, on -> {
                tab.desktop = on;
                applyDesktop(tab);
                tab.web.reload();
                closeSheet();
            });
        }
        action(R.drawable.ic_gear, L.s(R.string.settings), null, this::showSettings);
    }

    private void showTabs() {
        openSheet(L.f(R.string.tabs_title, tabs.size()), null);
        sheetReopen = this::showTabs;
        action(R.drawable.ic_plus, L.s(R.string.new_tab), null, () -> {
            closeSheet();
            newTab(null, null);
            address.requestFocus();
        });
        for (final Tab x : new ArrayList<>(tabs)) {
            ImageView close = Ui.iconButton(this, R.drawable.ic_close, t, null);
            String title = TextUtils.isEmpty(x.url) ? L.s(R.string.home_page)
                    : TextUtils.isEmpty(x.title) ? displayUrl(x.url) : x.title;
            LinearLayout row = listRow(x == tab ? R.drawable.ic_check : R.drawable.ic_globe, title,
                    TextUtils.isEmpty(x.url) ? null : displayUrl(x.url), close);
            if (x == tab) row.setBackground(Ui.touch(t.chip, t.track, 16));
            close.setOnClickListener(v -> {
                closeTab(x);
                showTabs();
            });
            row.setOnClickListener(v -> {
                closeSheet();
                select(x);
            });
            sheetBody.addView(row);
        }
    }

    private void showBookmarks() {
        openSheet(L.s(R.string.bookmarks), this::showMenu);
        sheetReopen = this::showBookmarks;
        if (data.bookmarks.isEmpty()) sheetBody.addView(note(L.s(R.string.no_bookmarks)));
        for (final Data.Entry e : new ArrayList<>(data.bookmarks)) {
            ImageView del = Ui.iconButton(this, R.drawable.ic_trash, t, null);
            LinearLayout row = listRow(R.drawable.ic_star, e.title, displayUrl(e.url), del);
            del.setOnClickListener(v -> {
                data.removeBookmark(e);
                showBookmarks();
            });
            row.setOnClickListener(v -> {
                closeSheet();
                load(tab, e.url);
            });
            sheetBody.addView(row);
        }
    }

    private void showHistory() {
        openSheet(L.s(R.string.history), this::showMenu);
        sheetReopen = this::showHistory;
        if (data.history.isEmpty()) sheetBody.addView(note(L.s(R.string.no_history)));
        else action(R.drawable.ic_trash, L.s(R.string.clear_history), null, () -> {
            data.clearHistory();
            showHistory();
        });
        java.text.DateFormat df = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT);
        for (int i = 0; i < Math.min(100, data.history.size()); i++) {
            final Data.Entry e = data.history.get(i);
            LinearLayout row = listRow(R.drawable.ic_history, e.title, df.format(new java.util.Date(e.time)) + " · " + displayUrl(e.url), null);
            row.setOnClickListener(v -> {
                closeSheet();
                load(tab, e.url);
            });
            sheetBody.addView(row);
        }
    }

    private TextView note(String s) {
        TextView v = Ui.text(this, s, 18, t.sub, false);
        v.setPadding(Ui.dp(18), Ui.dp(18), Ui.dp(18), Ui.dp(18));
        return v;
    }

    // ---------------------------------------------------------------- impostazioni (modello comune delle app MG4)

    /** Sezioni: Navigazione, Privacy, Video e schermo, Motore web, Aspetto e lingua, Sistema. */
    private static final int SEC_NAV = 0, SEC_PRIVACY = 1, SEC_VIDEO = 2, SEC_ENGINE = 3, SEC_LOOK = 4, SEC_SYSTEM = 5;
    private static final int[][] SECTIONS = {
            {R.string.sec_nav, R.string.sec_nav_sub}, {R.string.sec_privacy, R.string.sec_privacy_sub},
            {R.string.sec_video, R.string.sec_video_sub}, {R.string.sec_engine, R.string.sec_engine_sub},
            {R.string.sec_look, R.string.sec_look_sub}, {R.string.sec_system, R.string.sec_system_sub},
    };

    private FrameLayout settings;
    private LinearLayout settingsMenu, settingsBody;
    private ScrollView settingsScroll;
    private int settingsSection = -1;
    /** 0.3.4: pagina dentro la sezione (0 = la sezione, SUB_LICENSE = Sistema → Licenza). */
    private int settingsSub = 0;
    private static final int SUB_LICENSE = 1;

    private boolean settingsOpen() {
        return settings != null && settings.getVisibility() == View.VISIBLE;
    }

    /**
     * Impostazioni a schermo intero: a sinistra le sezioni (nome + una riga di spiegazione) con la versione in fondo,
     * a destra le voci raggruppate in riquadri; interruttori sempre a destra, scelte come bottoni affiancati.
     */
    private void showSettings() {
        closeSheet();
        unfocus();
        openSettings(settingsSection < 0 ? SEC_NAV : settingsSection);
    }

    private void openSettings(int section) {
        buildSettings(section, 0);
    }

    /** Freccia indietro delle impostazioni: dalla pagina Licenza si torna a Sistema, dalla sezione si chiude. */
    private void settingsBack() {
        if (settingsSub != 0) buildSettings(settingsSection, 0);
        else closeSettings();
    }

    private void buildSettings(int section, int sub) {
        settingsSection = section;
        settingsSub = sub;
        if (settings == null || settings.getParent() != root) {
            settings = new FrameLayout(this);
            settings.setClickable(true);   // i tocchi non passano alla pagina sotto
            root.addView(settings, new FrameLayout.LayoutParams(-1, -1));
        }
        settings.removeAllViews();
        settings.setBackgroundColor(t.bg);
        settings.setVisibility(View.VISIBLE);
        settings.bringToFront();
        if (banner != null) banner.bringToFront();

        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.TOP);
        settings.addView(row, new FrameLayout.LayoutParams(-1, -1));

        // --- menu a sinistra
        LinearLayout left = Ui.column(this);
        left.setBackgroundColor(t.panel);
        row.addView(left, new LinearLayout.LayoutParams(Ui.dp(440), -1));
        LinearLayout head = Ui.row(this);
        head.setPadding(Ui.dp(12), 0, Ui.dp(12), 0);
        head.addView(Ui.iconButton(this, R.drawable.ic_back, t, v -> settingsBack()));
        TextView title = Ui.text(this, L.s(R.string.settings), 26, t.text, true);
        title.setPadding(Ui.dp(6), 0, 0, 0);
        head.addView(title);
        left.addView(head, new LinearLayout.LayoutParams(-1, Ui.dp(84)));
        ScrollView menuScroll = new ScrollView(this);
        settingsMenu = Ui.column(this);
        settingsMenu.setPadding(Ui.dp(12), Ui.dp(4), Ui.dp(12), Ui.dp(12));
        menuScroll.addView(settingsMenu);
        left.addView(menuScroll, new LinearLayout.LayoutParams(-1, 0, 1));
        for (int i = 0; i < SECTIONS.length; i++) {
            final int k = i;
            LinearLayout item = Ui.column(this);
            item.setPadding(Ui.dp(22), Ui.dp(15), Ui.dp(18), Ui.dp(15));
            item.setBackground(Ui.touch(i == section ? t.chip : 0, t.track, 18));
            TextView a = Ui.text(this, L.s(SECTIONS[i][0]), 20, t.text, i == section);
            TextView b = Ui.text(this, L.s(SECTIONS[i][1]), 15, t.sub, false);
            b.setPadding(0, Ui.dp(6), 0, 0);
            b.setMaxLines(2);
            b.setEllipsize(TextUtils.TruncateAt.END);
            item.addView(a);
            item.addView(b);
            item.setOnClickListener(v -> openSettings(k));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = Ui.dp(4);
            settingsMenu.addView(item, lp);
        }
        TextView ver = Ui.text(this, L.s(R.string.app_name) + " " + BuildInfo.VERSION, 15, t.sub, false);
        ver.setPadding(Ui.dp(34), Ui.dp(12), Ui.dp(20), Ui.dp(22));
        left.addView(ver);

        // --- voci a destra: intestazione fissa con il titolo e, a destra del titolo, la X piccola (0.3.4)
        LinearLayout right = Ui.column(this);
        row.addView(right, new LinearLayout.LayoutParams(0, -1, 1));
        LinearLayout rhead = Ui.row(this);
        rhead.setPadding(Ui.dp(36), 0, Ui.dp(20), 0);
        boolean lic = sub == SUB_LICENSE;
        TextView st = Ui.text(this, L.s(lic ? R.string.license : SECTIONS[section][0]), 26, t.text, true);
        st.setSingleLine(true);
        st.setEllipsize(TextUtils.TruncateAt.END);
        rhead.addView(st, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView x = Ui.closeSmall(this, t, L.s(R.string.close), v -> closeSettings());
        rhead.addView(x);
        right.addView(rhead, new LinearLayout.LayoutParams(-1, Ui.dp(84)));
        settingsScroll = new ScrollView(this);
        settingsBody = Ui.column(this);
        settingsBody.setPadding(Ui.dp(36), 0, Ui.dp(36), Ui.dp(40));
        settingsScroll.addView(settingsBody);
        right.addView(settingsScroll, new LinearLayout.LayoutParams(-1, 0, 1));
        TextView ss = Ui.text(this, L.s(lic ? R.string.license_sub : SECTIONS[section][1]), 16, t.sub, false);
        ss.setPadding(0, 0, 0, Ui.dp(4));
        settingsBody.addView(ss);
        checkX("impostazioni", x);

        if (lic) {
            fillLicense();
            goFullscreen();
            return;
        }
        switch (section) {
            case SEC_NAV: fillNav(); break;
            case SEC_PRIVACY: fillPrivacy(); break;
            case SEC_VIDEO: fillVideo(); break;
            case SEC_ENGINE: fillEngine(); break;
            case SEC_LOOK: fillLook(); break;
            default: fillSystem(); break;
        }
        goFullscreen();
    }

    private void closeSettings() {
        if (settings == null) return;
        settings.setVisibility(View.GONE);
        settings.removeAllViews();
        settingsSection = -1;
        settingsSub = 0;
        goFullscreen();
        main.postDelayed(() -> maybeNovita("impostazioni chiuse"), 800);
    }

    /** Ricostruisce la sezione aperta (dopo un cambio), tenendo la posizione dello scorrimento. */
    private void refreshSettings() {
        if (!settingsOpen()) return;
        final int y = settingsScroll == null ? 0 : settingsScroll.getScrollY();
        buildSettings(settingsSection, settingsSub);
        settingsScroll.post(() -> settingsScroll.scrollTo(0, y));
    }

    // --- mattoni delle sezioni

    /** Riquadro con titolo: le voci si aggiungono dentro, separate da una riga. */
    private LinearLayout group(String title) {
        TextView g = Ui.text(this, title, 17, t.sub, true);
        g.setPadding(Ui.dp(6), Ui.dp(26), 0, Ui.dp(10));
        settingsBody.addView(g);
        LinearLayout box = Ui.column(this);
        box.setBackground(Ui.round(t.panel, 22));
        settingsBody.addView(box, new LinearLayout.LayoutParams(-1, -2));
        return box;
    }

    private void divider(LinearLayout box) {
        if (box.getChildCount() == 0) return;
        View d = new View(this);
        d.setBackgroundColor(t.track);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Ui.dp(1));
        lp.leftMargin = Ui.dp(24);
        lp.rightMargin = Ui.dp(24);
        box.addView(d, lp);
    }

    /** Testo della voce: titolo e, se c'e', una spiegazione sotto. */
    private LinearLayout labels(String title, String sub) {
        LinearLayout c = Ui.column(this);
        TextView a = Ui.text(this, title, 20, t.text, false);
        c.addView(a);
        if (sub != null && !sub.isEmpty()) {
            TextView b = Ui.text(this, sub, 15, t.sub, false);
            b.setPadding(0, Ui.dp(6), 0, 0);
            b.setLineSpacing(0, 1.1f);
            c.addView(b);
        }
        return c;
    }

    private LinearLayout itemRow() {
        LinearLayout r = Ui.row(this);
        r.setPadding(Ui.dp(24), Ui.dp(16), Ui.dp(20), Ui.dp(16));
        r.setMinimumHeight(Ui.dp(84));
        return r;
    }

    /** Voce con interruttore a destra (si tocca tutta la riga). */
    private void switchItem(LinearLayout box, String title, String sub, boolean value, Toggle cb) {
        divider(box);
        LinearLayout r = itemRow();
        r.addView(labels(title, sub), new LinearLayout.LayoutParams(0, -2, 1));
        final Switch sw = new Switch(this);
        sw.setChecked(value);
        sw.setThumbTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{t.text, t.sub}));
        sw.setTrackTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{t.text, t.track}));
        sw.setClickable(false);
        sw.setScaleX(1.3f);
        sw.setScaleY(1.3f);
        LinearLayout.LayoutParams swl = new LinearLayout.LayoutParams(-2, -2);
        swl.leftMargin = Ui.dp(20);
        swl.rightMargin = Ui.dp(14);
        r.addView(sw, swl);
        r.setBackground(Ui.touch(0, t.track, 22));
        r.setOnClickListener(v -> {
            sw.setChecked(!sw.isChecked());
            cb.on(sw.isChecked());
        });
        box.addView(r);
    }

    private interface Pick {
        void on(int index);
    }

    /** Voce con scelte a bottoni affiancati (al massimo perRow per riga). */
    private void choiceItem(LinearLayout box, String title, String sub, String[] options, int selected, int perRow, Pick cb) {
        divider(box);
        LinearLayout c = Ui.column(this);
        c.setPadding(Ui.dp(24), Ui.dp(16), Ui.dp(20), Ui.dp(18));
        c.addView(labels(title, sub));
        LinearLayout line = null;
        for (int i = 0; i < options.length; i++) {
            if (i % perRow == 0) {
                line = Ui.row(this);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.topMargin = Ui.dp(12);
                c.addView(line, lp);
            }
            final int k = i;
            boolean on = i == selected;
            TextView b = Ui.text(this, options[i], 18, on ? t.onText : t.text, on);
            b.setGravity(Gravity.CENTER);
            b.setSingleLine(true);
            b.setEllipsize(TextUtils.TruncateAt.END);
            b.setPadding(Ui.dp(14), Ui.dp(14), Ui.dp(14), Ui.dp(14));
            b.setBackground(Ui.touch(on ? t.text : t.chip, t.track, 22));
            b.setOnClickListener(v -> {
                if (k != selected) cb.on(k);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(58), 1);
            lp.rightMargin = Ui.dp(10);
            line.addView(b, lp);
        }
        int rest = options.length % perRow;   // l'ultima riga ha i bottoni larghi come le altre
        if (rest != 0 && options.length > perRow) {
            for (int i = rest; i < perRow; i++) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(58), 1);
                lp.rightMargin = Ui.dp(10);
                line.addView(new View(this), lp);
            }
        }
        box.addView(c);
    }

    /** Voce con un pulsante a destra (danger = rosso, per le azioni che cancellano). */
    private void buttonItem(LinearLayout box, String title, String sub, String label, boolean danger, Runnable r) {
        divider(box);
        LinearLayout row = itemRow();
        row.addView(labels(title, sub), new LinearLayout.LayoutParams(0, -2, 1));
        TextView b = Ui.text(this, label, 18, danger ? 0xFFFFFFFF : t.text, true);
        b.setGravity(Gravity.CENTER);
        b.setMinWidth(Ui.dp(180));
        b.setPadding(Ui.dp(24), Ui.dp(14), Ui.dp(24), Ui.dp(14));
        b.setBackground(Ui.touch(danger ? Theme.DANGER : t.chip, t.track, 22));
        b.setOnClickListener(v -> r.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.leftMargin = Ui.dp(20);
        row.addView(b, lp);
        box.addView(row);
    }

    /** Voce solo da leggere, con la spiegazione sotto e niente comandi (regole fisse). */
    private void noteItem(LinearLayout box, String title, String sub) {
        divider(box);
        LinearLayout row = itemRow();
        row.addView(labels(title, sub), new LinearLayout.LayoutParams(0, -2, 1));
        box.addView(row);
    }

    /** Voce solo da leggere: titolo a sinistra, valore a destra. */
    private void infoItem(LinearLayout box, String title, String value) {
        divider(box);
        LinearLayout row = itemRow();
        row.addView(labels(title, null), new LinearLayout.LayoutParams(0, -2, 1));
        TextView v = Ui.text(this, value, 18, t.sub, false);
        v.setGravity(Gravity.END);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.leftMargin = Ui.dp(20);
        row.addView(v, lp);
        box.addView(row);
    }

    // --- le sei sezioni

    private void fillNav() {
        LinearLayout g = group(L.s(R.string.grp_search));
        String[] names = new String[ENGINES.length];
        for (int i = 0; i < names.length; i++) names[i] = ENGINES[i][0];
        int e = Math.max(0, Math.min(ENGINES.length - 1, prefs.getInt("engine", 0)));
        choiceItem(g, L.s(R.string.search_engine), null, names, e, 4, k -> {
            prefs.edit().putInt("engine", k).apply();
            refreshSettings();
        });
        LinearLayout tb = group(L.s(R.string.grp_tabs));
        switchItem(tb, L.s(R.string.desktop_default), L.s(R.string.desktop_default_sub), prefs.getBoolean("desktop_default", false),
                on -> prefs.edit().putBoolean("desktop_default", on).apply());
    }

    private void fillPrivacy() {
        LinearLayout g = group(L.s(R.string.adblock));
        String sub = L.f(AdBlock.remoteSize() > 0 ? R.string.adblock_count_repo : R.string.adblock_count_app, AdBlock.size());
        switchItem(g, L.s(R.string.adblock), L.s(R.string.adblock_sub) + "\n" + sub, prefs.getBoolean("adblock", true), on -> {
            prefs.edit().putBoolean("adblock", on).apply();
            if (tab.web != null) tab.web.reload();
        });
        LinearLayout d = group(L.s(R.string.grp_data));
        buttonItem(d, L.s(R.string.clear_history), L.s(R.string.clear_history_sub), L.s(R.string.remove), false, () -> {
            data.clearHistory();
            toast(L.s(R.string.cleared));
        });
        buttonItem(d, L.s(R.string.clear_data), L.s(R.string.clear_data_sub), L.s(R.string.remove), false, () ->
                confirm(L.s(R.string.clear_data_q), L.s(R.string.remove), L.s(R.string.cancel), true, ok -> {
                    if (!ok) return;
                    CookieManager.getInstance().removeAllCookies(null);
                    WebStorage.getInstance().deleteAllData();
                    for (Tab x : tabs) if (x.web != null) x.web.clearCache(true);
                    data.clearHistory();
                    toast(L.s(R.string.cleared));
                }));
    }

    private void fillVideo() {
        LinearLayout g = group(L.s(R.string.grp_video));
        noteItem(g, L.s(R.string.drive_pause), L.s(R.string.drive_pause_sub));
        // 0.3.5: browser in marcia a scelta dell'utente (spenta di serie), con avviso; i video restano fermi
        String dsub = L.s(R.string.drive_use_sub) + (WebFeatures.frameScripts() ? "" : "\n" + L.s(R.string.drive_use_old));
        switchItem(g, L.s(R.string.drive_use), dsub, driveUse(), on -> {
            if (!on) {
                prefs.edit().putBoolean(PREF_DRIVE_USE, false).apply();
                Diag.line("guida.marcia", "voce spenta");
                applyGuard(false);
                return;
            }
            confirm(L.s(R.string.drive_use_q), L.s(R.string.btn_activate), L.s(R.string.cancel), false, true, ok -> {
                if (ok) {
                    prefs.edit().putBoolean(PREF_DRIVE_USE, true).apply();
                    Diag.line("guida.marcia", "voce accesa · conferma data");
                    applyGuard(false);
                } else {
                    Diag.line("guida.marcia", "conferma annullata · voce resta spenta");
                }
                refreshSettings();
            });
        });
        LinearLayout s = group(L.s(R.string.grp_screen));
        int zoom = prefs.getInt("text_zoom", 115), sel = 1;
        String[] opts = new String[TEXT_ZOOM.length];
        for (int i = 0; i < opts.length; i++) {
            opts[i] = TEXT_ZOOM[i] + "%";
            if (TEXT_ZOOM[i] == zoom) sel = i;
        }
        choiceItem(s, L.s(R.string.text_size), null, opts, sel, 4, k -> {
            prefs.edit().putInt("text_zoom", TEXT_ZOOM[k]).apply();
            for (Tab x : tabs) if (x.web != null) x.web.getSettings().setTextZoom(TEXT_ZOOM[k]);
            refreshSettings();
        });
        switchItem(s, L.s(R.string.dark_pages), L.s(WebFeatures.nativeDark() ? R.string.dark_pages_native_sub : R.string.dark_pages_sub),
                prefs.getBoolean("dark_pages", false), on -> {
                    prefs.edit().putBoolean("dark_pages", on).apply();
                    for (Tab x : tabs) applyDark(x);
                });
    }

    private void fillEngine() {
        LinearLayout g = group(L.s(R.string.engine));
        PackageInfo wv = WebViewUpdate.current(this);
        infoItem(g, L.s(R.string.engine_active), wv == null ? "?" : wv.versionName);
        if (WebViewUpdate.running()) {   // download in corso mentre si naviga: niente pulsante (riavvierebbe l'app)
            String st = updState;
            infoItem(g, L.s(R.string.engine_state), st != null ? st : L.s(R.string.setup_connecting));
        } else if (WebViewUpdate.needed(this) && officinaOn) {   // 0.3.6: in officina niente aggiornamenti
            noteItem(g, L.s(R.string.engine_update), L.s(R.string.officina_engine_wait));
        } else if (WebViewUpdate.needed(this)) {
            buttonItem(g, L.s(R.string.engine_update), L.s(R.string.engine_update_sub), L.s(R.string.setup_go), false,
                    this::updateEngineNow);
        } else if (wv != null && WebViewUpdate.code(wv) >= WebViewUpdate.TARGET_CODE) {
            infoItem(g, L.s(R.string.engine_state), L.s(R.string.engine_ok_short));
        }
        // regola delle app MG4: in Wi-Fi da solo, con i dati dell'auto chiede prima (accesa di serie)
        switchItem(g, L.s(R.string.data_ask_title), L.s(R.string.data_ask_sub), Rete.askOnData(this), on -> {
            prefs.edit().putBoolean(Rete.PREF_ASK, on).apply();
            Diag.line("aggiornamento.rete", "domanda coi dati " + (on ? "accesa" : "spenta") + " dalle impostazioni");
        });
        LinearLayout f = group(L.s(R.string.grp_engine_features));
        infoItem(f, L.s(R.string.engine_dark), L.s(WebFeatures.nativeDark() ? R.string.yes : R.string.no));
        infoItem(f, L.s(R.string.engine_app_header), L.s(WebFeatures.canHideRequestedWith() ? R.string.engine_header_hidden : R.string.no));
    }

    private void fillLook() {
        LinearLayout g = group(L.s(R.string.theme));
        if (Theme.FONTE_LAUNCHER.equals(t.fonte)) {
            // 0.3.6: decide MG4 Launcher. La scelta del browser resta salvata e torna a valere senza il launcher
            noteItem(g, L.s(R.string.theme_launcher), null);
        } else {
            fillThemeChoice(g);
        }
        fillLanguage();
    }

    private void fillThemeChoice(LinearLayout g) {
        String[] themeKeys = {Theme.AUTO, Theme.DAY, Theme.NIGHT};
        String[] themeNames = {L.s(R.string.theme_auto), L.s(R.string.theme_day), L.s(R.string.theme_night)};
        int ts = Math.max(0, java.util.Arrays.asList(themeKeys).indexOf(prefs.getString("theme", Theme.AUTO)));
        choiceItem(g, L.s(R.string.theme), null, themeNames, ts, 3, k -> {
            prefs.edit().putString("theme", themeKeys[k]).apply();
            applyTheme("scelta nelle impostazioni");
            refreshSettings();   // anche se il colore non cambia, il bottone scelto si
        });
    }

    private void fillLanguage() {
        LinearLayout l = group(L.s(R.string.language));
        String lang = prefs.getString("lang", L.AUTO);
        String[] langNames = new String[L.CODES.length + 1];
        langNames[0] = L.s(R.string.lang_auto_short);
        System.arraycopy(L.NAMES, 0, langNames, 1, L.NAMES.length);
        int ls = L.AUTO.equals(lang) ? 0 : java.util.Arrays.asList(L.CODES).indexOf(lang) + 1;
        choiceItem(l, L.s(R.string.language), L.s(R.string.lang_auto), langNames, Math.max(0, ls), 5, k -> {
            prefs.edit().putString("lang", k == 0 ? L.AUTO : L.CODES[k - 1]).apply();
            L.init(this, prefs.getString("lang", L.AUTO));
            build();
        });
    }

    private void fillSystem() {
        LinearLayout g = group(L.s(R.string.grp_logs));
        switchItem(g, L.s(R.string.log_auto), L.s(R.string.log_auto_sub), prefs.getBoolean("send_logs", true), on -> {
            prefs.edit().putBoolean("send_logs", on).apply();
            Diag.line("log.invio", "automatico " + (on ? "acceso" : "spento") + " dall'utente");
            if (!on) LogSend.clearQueue(this);
        });
        buttonItem(g, L.s(R.string.log_send), L.s(R.string.log_send_sub), L.s(R.string.log_send_btn), false, () -> {
            showBanner(L.s(R.string.log_sending), 0);
            LogSend.manual(this, r -> main.post(() -> {
                if (isDestroyed() || r == LogSend.BUSY) return;   // app chiusa, o invio gia' in corso (doppio tocco)
                showBanner(L.s(r == LogSend.OK ? R.string.log_sent
                        : r == LogSend.QUEUED ? R.string.log_queued
                        : r == LogSend.NOT_CONFIGURED ? R.string.log_not_configured
                        : R.string.log_failed), 4000);
            }));
        });
        LinearLayout i = group(L.s(R.string.grp_info));
        infoItem(i, L.s(R.string.app_name), L.f(R.string.version_n, BuildInfo.VERSION));
        infoItem(i, L.s(R.string.about_model), Firmware.logModel(this));
        fillOfficina();
        // 0.3.4: licenza GPL-3.0 o successive, sopra Disinstalla
        LinearLayout lg = group(L.s(R.string.license));
        buttonItem(lg, L.s(R.string.license), L.s(R.string.license_sub), L.s(R.string.license_open), false,
                () -> buildSettings(SEC_SYSTEM, SUB_LICENSE));
        LinearLayout u = group(L.s(R.string.uninstall));
        buttonItem(u, L.s(R.string.uninstall), L.s(R.string.uninstall_sub), L.s(R.string.uninstall), true, () ->
                confirm(L.s(R.string.uninstall_q), L.s(R.string.uninstall), L.s(R.string.cancel), true, ok -> {
                    if (!ok) return;
                    Diag.line("browser.disinstalla", "richiesta dall'utente");
                    try {
                        startActivity(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + getPackageName())));
                    } catch (ActivityNotFoundException ex) {
                        toast(L.s(R.string.not_available));
                    }
                }));
    }

    // ---------------------------------------------------------------- 0.3.4: licenza, tasti, icone

    /** Indirizzo del codice sorgente (solo testo nella voce Licenza). */
    static final String SOURCE_URL = "https://github.com/ernestomicco2026-cell/MG4-Browser";
    /** Testi dentro l'APK (assets, copiati da build.sh): licenza del browser e delle parti di terzi. */
    static final String LICENSE_ASSET = "LICENSE", CHROMIUM_ASSET = "licenses/Chromium-BSD-3-Clause.txt",
            APACHE_ASSET = "licenses/Apache-2.0.txt";

    private FrameLayout licenseView;
    private String licenseAsset, licenseTitle;

    /** Sistema → Licenza: copyright, software libero, nessuna garanzia, codice sorgente, testo completo, parti di terzi. */
    private void fillLicense() {
        LinearLayout a = group(L.s(R.string.app_name));
        noteItem(a, L.s(R.string.license_copyright), L.s(R.string.license_free));
        noteItem(a, L.s(R.string.license_source), SOURCE_URL);
        buttonItem(a, L.s(R.string.license_full), L.s(R.string.license_full_sub), L.s(R.string.license_read), false,
                () -> showLicenseText(LICENSE_ASSET, "GNU General Public License v3.0"));
        LinearLayout tp = group(L.s(R.string.license_third));
        buttonItem(tp, L.s(R.string.tp_webview), L.s(R.string.tp_webview_sub), L.s(R.string.license_read), false,
                () -> showLicenseText(CHROMIUM_ASSET, "Chromium · BSD 3-Clause"));
        buttonItem(tp, L.s(R.string.tp_androidx), L.s(R.string.tp_androidx_sub), L.s(R.string.license_read), false,
                () -> showLicenseText(APACHE_ASSET, "Apache License 2.0"));
        noteItem(tp, L.s(R.string.tp_marks), L.s(R.string.tp_marks_sub));
    }

    private boolean licenseOpen() {
        return licenseView != null && licenseView.getVisibility() == View.VISIBLE;
    }

    /** Testo completo di una licenza, offline (dall'APK), in una schermata scorrevole con la X piccola. */
    private void showLicenseText(String asset, String title) {
        String txt = readAsset(asset);
        if (txt == null) {
            Diag.line("verifica.licenza", "✗ testo " + asset + " non leggibile dall'APK");
            toast(L.s(R.string.license_unreadable));
            return;
        }
        licenseAsset = asset;
        licenseTitle = title;
        if (licenseView == null || licenseView.getParent() != root) {
            licenseView = new FrameLayout(this);
            licenseView.setClickable(true);   // i tocchi non passano sotto
            root.addView(licenseView, new FrameLayout.LayoutParams(-1, -1));
        }
        licenseView.removeAllViews();
        licenseView.setBackgroundColor(t.bg);
        licenseView.setVisibility(View.VISIBLE);
        licenseView.bringToFront();
        if (banner != null) banner.bringToFront();
        LinearLayout col = Ui.column(this);
        licenseView.addView(col, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout head = Ui.row(this);
        head.setBackgroundColor(t.panel);
        head.setPadding(Ui.dp(36), 0, Ui.dp(20), 0);
        TextView ti = Ui.text(this, title, 26, t.text, true);
        ti.setSingleLine(true);
        ti.setEllipsize(TextUtils.TruncateAt.END);
        head.addView(ti, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView x = Ui.closeSmall(this, t, L.s(R.string.close), v -> closeLicenseText());
        head.addView(x);
        col.addView(head, new LinearLayout.LayoutParams(-1, Ui.dp(84)));
        ScrollView sc = new ScrollView(this);
        TextView body = Ui.text(this, txt, 16, t.text, false);
        body.setTypeface(android.graphics.Typeface.MONOSPACE);
        body.setLineSpacing(0, 1.15f);
        body.setPadding(Ui.dp(48), Ui.dp(24), Ui.dp(48), Ui.dp(40));
        sc.addView(body);
        col.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1));
        checkX("testo della licenza", x);
        goFullscreen();
    }

    private void closeLicenseText() {
        if (licenseView == null) return;
        licenseView.setVisibility(View.GONE);
        licenseView.removeAllViews();
        licenseAsset = null;
        licenseTitle = null;
        goFullscreen();
    }

    /** Testo di un file dentro l'APK (assets), o null se non c'e'. */
    private String readAsset(String name) {
        try (java.io.InputStream in = getAssets().open(name)) {
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) bo.write(b, 0, n);
            return new String(bo.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    /** Riga verifica.licenza all'avvio: testi dentro l'APK leggibili e voce Licenza con i suoi testi. */
    private void checkLicense() {
        String gpl = readAsset(LICENSE_ASSET);
        String why = null;
        if (gpl == null) why = "manca il testo della licenza nell'APK";
        else if (!gpl.contains("GNU GENERAL PUBLIC LICENSE") || !gpl.contains("Version 3, 29 June 2007"))
            why = "il testo nell'APK non è la GPL versione 3";
        else if (readAsset(CHROMIUM_ASSET) == null || readAsset(APACHE_ASSET) == null)
            why = "manca un testo delle parti di terzi";
        else if (L.s(R.string.license).isEmpty() || L.s(R.string.license_copyright).isEmpty())
            why = "testi della voce Licenza vuoti";
        Diag.line("verifica.licenza", why == null
                ? "✓ testo della licenza nell'APK (GPL-3.0, " + gpl.length() + " caratteri) · parti di terzi: 2 testi"
                + " · voce Licenza in Sistema · GPL-3.0-or-later"
                : "✗ " + why);
    }

    /** Righe di verifica.tasti già scritte (una per posto e per tema). */
    private final java.util.Set<String> xLogged = new java.util.HashSet<>();

    /** verifica.tasti per una X piccola appena messa nell'intestazione. */
    private void checkX(String place, View x) {
        if (!xLogged.add(place + "|" + t.day)) return;
        String why = Ui.checkSmallX(x, t);
        Diag.line("verifica.tasti", (why == null ? "✓ " : "✗ ") + place + " · "
                + (why == null ? "X piccola: cerchio 64, ic_close 30 colore text, fondo chip, a destra del titolo" : why)
                + " · tema " + (t.day ? "giorno" : "notte"));
    }

    /**
     * Schermata principale appena costruita: verifica.tasti (niente X in alto a destra, resta la barra) e
     * verifica.icone (tema, icona chiara e scura dell'app, nessuna icona di altre app, tasti della barra uguali).
     */
    private void checkMainScreen() {
        if (!xLogged.add("principale|" + t.day)) return;
        int smallX = 0, n = 0, size = -1;
        boolean same = true;
        for (int k = 0; k < bar.getChildCount(); k++) {
            View v = bar.getChildAt(k);
            if (v.getTag() instanceof Ui.SmallX) smallX++;
            if (v instanceof ImageView || v instanceof FrameLayout) {   // tasti della barra (non il campo dell'indirizzo)
                ViewGroup.LayoutParams lp = v.getLayoutParams();
                int w = lp == null ? -1 : lp.width;
                if (size < 0) size = w;
                else if (w != size) same = false;
                n++;
            }
        }
        Diag.line("verifica.tasti", (smallX == 0 ? "✓ " : "✗ ") + "schermata principale · "
                + (smallX == 0 ? "niente X in alto a destra, resta la barra (scelta di Ernesto) · ingranaggio nel menu"
                : smallX + " X nella barra"));
        String dayIcon = "assente";
        String darkIcon = "assente";
        try {
            android.content.pm.ApplicationInfo ai = getPackageManager().getApplicationInfo(getPackageName(),
                    PackageManager.GET_META_DATA);
            int res = ai.metaData == null ? 0 : ai.metaData.getInt(DAY_ICON_META, 0);
            if (res != 0 && getDrawable(res) != null) dayIcon = "presente";
            if (ai.icon != 0 && getDrawable(ai.icon) != null) darkIcon = "presente";
        } catch (Exception e) {
            dayIcon = "non leggibile";
        }
        boolean ok = same && "presente".equals(dayIcon) && "presente".equals(darkIcon);
        Diag.line("verifica.icone", (ok ? "✓ " : "✗ ") + "tema " + (t.day ? "giorno" : "notte")
                + " · icona dell'app: chiara (" + DAY_ICON_META + ") " + dayIcon + ", scura (android:icon) " + darkIcon
                + " · icone di app MG4 mostrate: 0 (il browser non mostra icone di altre app)"
                + " · barra: " + n + " tasti " + (same ? "tutti da " + Math.round(size / Ui.density) : "di misure diverse"));
    }

    /** Nome del meta-data con l'icona chiara dell'app (regola comune del 14/12 e del 19/12). */
    static final String DAY_ICON_META = "mg4.icona_giorno";

    // ---------------------------------------------------------------- 0.3.6: modalità officina comune

    /**
     * Sistema → «Modalità officina (tutte le app MG4)», uguale in tutte le app. Spenta: spiegazione, 1 / 3 / 7 giorni e
     * «Attiva» (con conferma). Attiva: «Attiva fino al <giorno> alle <ora>» e «Termina». Se il browser non puo' scrivere
     * la chiave comune: solo lo stato e «Apri MG4 Store», mai un errore in rosso.
     */
    private void fillOfficina() {
        LinearLayout og = group(L.s(R.string.officina_title));
        long f = Officina.fine(this);
        boolean scrive = Officina.puoScrivere(this);
        String stato = f > 0 ? L.f(R.string.officina_until, Officina.giorno(f), Officina.ora(f)) : L.s(R.string.officina_off);
        if (!scrive) {
            buttonItem(og, L.s(R.string.officina_title), stato, L.s(R.string.officina_open_store), false, this::openStore);
            return;
        }
        if (f > 0) {
            buttonItem(og, L.s(R.string.officina_title), stato, L.s(R.string.officina_end), false, () -> {
                Officina.termina(this);
                onOfficinaChange();
            });
            return;
        }
        String[] names = {L.s(R.string.days_1), L.s(R.string.days_3), L.s(R.string.days_7)};
        int sel = 1;
        for (int k = 0; k < OFFICINA_DAYS.length; k++) if (OFFICINA_DAYS[k] == officinaDays) sel = k;
        choiceItem(og, L.s(R.string.officina_title), L.s(R.string.officina_sub), names, sel, 3, k -> {
            officinaDays = OFFICINA_DAYS[k];
            refreshSettings();
        });
        long anteprima = System.currentTimeMillis() + officinaDays * Officina.GIORNO;
        buttonItem(og, L.f(R.string.officina_preview, Officina.giorno(anteprima), Officina.ora(anteprima)), null,
                L.s(R.string.btn_activate), false, () -> {
            final int giorni = officinaDays;
            long end = System.currentTimeMillis() + giorni * Officina.GIORNO;
            confirm(L.f(R.string.officina_q, Officina.giorno(end), Officina.ora(end)), L.s(R.string.btn_activate),
                    L.s(R.string.cancel), false, true, ok -> {
                        if (ok && !Officina.avvia(this, giorni)) toast(L.s(R.string.officina_open_store_hint));
                        onOfficinaChange();
                    });
        });
    }

    /** «Apri MG4 Store» quando il browser non puo' scrivere la chiave comune. */
    private void openStore() {
        Intent i = getPackageManager().getLaunchIntentForPackage(Officina.STORE_PKG);
        if (i == null) {
            Diag.line("officina", "Apri MG4 Store: lo Store non è installato");
            toast(L.s(R.string.not_available));
            return;
        }
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            toast(L.s(R.string.not_available));
        }
    }

    /** Riga verifica.officina all'avvio: chiave letta, permesso di scrivere, osservatore, stato, cosa fa il browser. */
    private void checkOfficina() {
        String meta = "?";
        try {
            android.content.pm.ApplicationInfo ai = getPackageManager().getApplicationInfo(getPackageName(), PackageManager.GET_META_DATA);
            Object v = ai.metaData == null ? null : ai.metaData.get("mg4.officina_comune");
            meta = String.valueOf(v);
        } catch (Exception ignored) {
        }
        String v = Officina.valore(this);
        boolean scrive = Officina.puoScrivere(this);
        boolean ok = "1".equals(meta) && officinaObs != null;
        Diag.line("verifica.officina", (ok ? "✓ " : "✗ ") + "chiave mg4_officina_fino letta (" + (v == null ? "assente" : v.isEmpty() ? "vuota" : v) + ")"
                + " · permesso di scrivere " + (scrive ? "sì" : "no (voce con «Apri MG4 Store»)")
                + " · osservatore " + (officinaObs != null ? "registrato" : "NON registrato")
                + " · stato " + Officina.stato(System.currentTimeMillis(), v, Officina.da(this))
                + " · meta-data mg4.officina_comune=" + meta
                + " · in officina il browser: niente aggiornamenti del motore web, niente novità e popup, elenco anti-pubblicità e log automatici rimandati"
                + bootCheck());
    }

    /** Regola comune: niente letture della memoria CE prima dello sblocco. Il browser non ha codice che parte all'accensione. */
    private String bootCheck() {
        int n = -1;
        try {
            n = 0;
            for (String a : new String[]{Intent.ACTION_BOOT_COMPLETED, "android.intent.action.LOCKED_BOOT_COMPLETED"}) {
                Intent i = new Intent(a).setPackage(getPackageName());
                n += getPackageManager().queryBroadcastReceivers(i, 0).size();
            }
        } catch (Exception ignored) {
        }
        boolean dba = !isDirectBootAwareSafe();
        return " · avvio: " + (n == 0 ? "nessun ricevitore all'accensione" : n + " ricevitori all'accensione (!)")
                + (dba ? ", non directBootAware" : ", directBootAware (!)");
    }

    private boolean isDirectBootAwareSafe() {
        try {
            Object r = android.content.pm.ApplicationInfo.class.getMethod("isDirectBootAware").invoke(getApplicationInfo());
            return Boolean.TRUE.equals(r);
        } catch (Throwable e) {
            return false;
        }
    }

    private final Runnable officinaTick = this::onOfficinaChange;

    /** «Allarme» alla scadenza (o almeno ogni 6 ore) mentre il browser e' aperto; da chiuso si ricontrolla al ritorno. */
    private void scheduleOfficinaEnd() {
        main.removeCallbacks(officinaTick);
        long f = Officina.fine(this);
        if (f > 0) main.postDelayed(officinaTick, Math.max(1000, Math.min(f - System.currentTimeMillis() + 1000, 6 * 3600_000L)));
    }

    /** L'officina e' cambiata (da questa o da un'altra app MG4, o e' scaduta): alla fine riparte quello che aspettava. */
    private void onOfficinaChange() {
        boolean on = Officina.attiva(this);
        scheduleOfficinaEnd();
        Officina.registraStato(this);
        if (on != officinaOn) {
            officinaOn = on;
            if (on) {
                Diag.line("officina", "attiva fino al " + Officina.data(Officina.fine(this))
                        + " · sospesi: aggiornamenti del motore web, novità e popup, elenco anti-pubblicità, invio automatico dei log");
                if (dataDialog != null) {   // domanda per i dati aperta: in officina niente popup non chiesti
                    Dialog d = dataDialog;
                    dataDialog = null;
                    closeConfirmQuietly(d);
                }
            } else {
                Diag.line("officina", "finita · riprendono aggiornamenti automatici, novità e invio dei log");
                AdBlock.start(this);
                LogSend.flushLater(this);
                if (((webReady && netType == Rete.WIFI) || setupVisible()) && WebViewUpdate.needed(this) && !WebViewUpdate.running())
                    beginUpdate(false, "fine officina");   // con i dati, sulla schermata del motore, chiede prima
                main.postDelayed(() -> maybeNovita("fine officina"), 1500);
            }
        }
        if (settingsOpen()) refreshSettings();
    }

    // ---------------------------------------------------------------- 0.3.5: finestra delle novità

    /** Novità della 0.3.6 (voci brevi, regola comune del 20/12). */
    private static final int[] NOVITA = {R.string.novita_036_1, R.string.novita_036_2};
    private FrameLayout novitaView;
    private String novitaWhy;
    /** Ultima finestra delle novità mostrata: si ridisegna col tema nuovo se cambia mentre e' aperta. */
    private String novitaVersion;
    private String[] novitaItems;

    /** Mostra le novità una volta per versione dopo un aggiornamento; altrimenti scrive perché no (una volta per motivo). */
    private void maybeNovita(String when) {
        if (!webReady || isFinishing() || isDestroyed() || (novitaView != null && novitaView.getParent() != null)) return;
        boolean updated = false;
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            updated = pi.lastUpdateTime > pi.firstInstallTime;
        } catch (Exception ignored) {
        }
        int seen = prefs.getInt("novita_vista", 0);
        boolean call = false;
        try {
            android.telephony.TelephonyManager tm = (android.telephony.TelephonyManager) getSystemService(TELEPHONY_SERVICE);
            call = tm != null && tm.getCallState() != android.telephony.TelephonyManager.CALL_STATE_IDLE;
        } catch (Throwable ignored) {
        }
        boolean front = foreground && hasWindowFocus() && !settingsOpen() && customView == null && !setupVisible();
        String r = Novita.decidi(updated, seen, BuildInfo.CODE, guardOn, officinaOn, call, front);
        if ("prima installazione".equals(r)) prefs.edit().putInt("novita_vista", BuildInfo.CODE).apply();
        if (Novita.MOSTRA.equals(r)) {
            String[] items = new String[NOVITA.length];
            for (int k = 0; k < items.length; k++) items[k] = L.s(NOVITA[k]);
            showNovita(BuildInfo.VERSION, items);
            prefs.edit().putInt("novita_vista", BuildInfo.CODE).apply();
            Diag.line("verifica.novita", "✓ mostrata (" + when + ") · lingua " + L.lang() + " · voci " + items.length);
        } else if (!r.equals(novitaWhy)) {
            novitaWhy = r;
            Diag.line("verifica.novita", (r.startsWith("rimandata") ? "… " : "✓ ") + r + " (" + when + ") · lingua " + L.lang());
        }
    }

    /**
     * Riquadro delle novità come Confirm.notice() del launcher SWI68 2.0.x: sfondo scurito (nero 40% di giorno, 70% di
     * notte, tocchi dietro bloccati), riquadro 1000 al centro, fondo panel, angoli 28, margini 44/36/30, titolo 32,
     * punti tondi da 8, testo 20 con interlinea 1,1 e 12 tra le voci (l'elenco lungo scorre), un solo tasto OK alto 60.
     */
    private void showNovita(String version, String[] items) {
        novitaVersion = version;
        novitaItems = items;
        FrameLayout dim = new FrameLayout(this);
        dim.setBackgroundColor(t.day ? 0x66000000 : 0xB3000000);
        dim.setClickable(true);
        LinearLayout card = Ui.column(this);
        card.setBackground(Ui.round(t.panel, 28));
        card.setPadding(Ui.dp(44), Ui.dp(36), Ui.dp(44), Ui.dp(30));
        card.setClickable(true);
        TextView title = Ui.text(this, L.f(R.string.novita_title, version), 32, t.text, false);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        card.addView(title);
        LinearLayout list = Ui.column(this);
        for (String it : items) {
            LinearLayout r = Ui.row(this);
            r.setGravity(Gravity.TOP);
            View dot = new View(this);
            dot.setBackground(Ui.round(t.text, 4));
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(Ui.dp(8), Ui.dp(8));
            dl.topMargin = Ui.dp(10);
            dl.rightMargin = Ui.dp(16);
            r.addView(dot, dl);
            TextView tv = Ui.text(this, it, 20, t.text, false);
            tv.setLineSpacing(0, 1.1f);
            r.addView(tv, new LinearLayout.LayoutParams(0, -2, 1));
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
            rl.topMargin = Ui.dp(12);
            list.addView(r, rl);
        }
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(list);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, -2);
        sl.topMargin = Ui.dp(12);
        // l'elenco lungo scorre dentro il riquadro: spazio per titolo, tasto e margini (30 sopra e sotto)
        int maxList = getResources().getDisplayMetrics().heightPixels - Ui.dp(30 + 30 + 36 + 30 + 44 + 26 + 60 + 12);
        card.addView(new MaxHeight(this, sv, maxList), sl);
        LinearLayout btns = Ui.row(this);
        btns.setGravity(Gravity.END);
        TextView ok = button(L.s(R.string.ok), true);
        ok.setMinHeight(Ui.dp(60));
        ok.setOnClickListener(v -> {
            if (dim.getParent() != null) ((ViewGroup) dim.getParent()).removeView(dim);
            novitaView = null;
        });
        btns.addView(ok, new LinearLayout.LayoutParams(-2, Ui.dp(60)));
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, -2);
        bl.topMargin = Ui.dp(26);
        card.addView(btns, bl);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Ui.dp(1000), -2, Gravity.CENTER);
        lp.topMargin = Ui.dp(30);
        lp.bottomMargin = Ui.dp(30);
        dim.addView(card, lp);
        root.addView(dim, new FrameLayout.LayoutParams(-1, -1));
        novitaView = dim;
    }

    /** Contenitore che non supera un'altezza massima (l'elenco delle novità scorre dentro). */
    private static final class MaxHeight extends FrameLayout {
        private final int max;

        MaxHeight(Context c, View child, int max) {
            super(c);
            this.max = max;
            addView(child, new FrameLayout.LayoutParams(-1, -2));
        }

        @Override
        protected void onMeasure(int w, int h) {
            super.onMeasure(w, View.MeasureSpec.makeMeasureSpec(max, View.MeasureSpec.AT_MOST));
        }
    }
}
