// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.browser;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.annotation.LooperMode;
import org.robolectric.shadows.ShadowLog;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Method;


/**
 * 0.3.4: screenshot Robolectric della schermata principale, del menu, delle impostazioni (Sistema) e della pagina
 * Licenza, giorno e notte, a 1920×720 come lo schermo dell'auto. Stampa anche le righe verifica.* del browser.
 * Si lancia con tools/robolectric/screenshot.sh; le immagini escono in build/screenshot/.
 * Gira su Android 15 (sdk 35): la grafica nativa di Robolectric (le foto vere) non funziona su Android 9, a cui manca
 * HardwareRenderer. L'interfaccia del browser e' tutta disegnata dal codice, quindi l'aspetto e' lo stesso.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "w1920dp-h720dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
public class Schermate {
    private static final File OUT = new File(System.getProperty("mg4.out", "build/screenshot"));

    @Test
    public void giorno() throws Exception {
        tutte(true);
    }

    @Test
    public void notte() throws Exception {
        tutte(false);
    }

    private void tutte(boolean day) throws Exception {
        ShadowLog.stream = new java.io.PrintStream(new java.io.OutputStream() {   // solo le righe verifica.*
            private final java.io.ByteArrayOutputStream line = new java.io.ByteArrayOutputStream();

            @Override
            public void write(int b) {
                if (b == '\n') {
                    String s = new String(line.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
                    if (s.contains("verifica.")) System.out.println("  log: " + s.substring(s.indexOf("verifica.")));
                    line.reset();
                } else {
                    line.write(b);
                }
            }
        }, true, "UTF-8");
        Context c = RuntimeEnvironment.getApplication();
        c.getSharedPreferences("browser", Context.MODE_PRIVATE).edit()
                .putString("theme", day ? "day" : "night").putString("lang", "it").commit();
        BrowserActivity a = Robolectric.buildActivity(BrowserActivity.class).setup().get();
        String tema = day ? "giorno" : "notte";
        foto(a, "home-" + tema);
        call(a, "showMenu");
        foto(a, "menu-" + tema);
        call(a, "closeSheet");
        call(a, "showTabs");
        foto(a, "schede-" + tema);
        call(a, "showSettings");   // chiude il pannello e apre le impostazioni
        call(a, "openSettings", 2);   // Video e schermo
        foto(a, "impostazioni-video-" + tema);
        call(a, "openSettings", 5);   // Sistema: voce Licenza sopra Disinstalla
        foto(a, "impostazioni-" + tema);
        call(a, "buildSettings", 5, 1);   // Sistema → Licenza
        foto(a, "licenza-" + tema);
        call(a, "showLicenseText", "LICENSE", "GNU General Public License v3.0");
        foto(a, "licenza-testo-" + tema);
        call(a, "closeLicenseText");

        // 0.3.5: voce «Usa il browser in marcia» in Video e schermo, con la WebView aggiornata (come in auto)
        setStatic(WebFeatures.class, "frames", Boolean.TRUE);
        call(a, "openSettings", 2);
        foto(a, "impostazioni-marcia-" + tema);
        // finestra di conferma (e' un Dialog: si disegna sopra la schermata scurita)
        Object answer = java.lang.reflect.Proxy.newProxyInstance(a.getClassLoader(),
                new Class<?>[]{Class.forName("com.mg4.browser.BrowserActivity$Answer")}, (pr, m, ar) -> null);
        android.app.Dialog d = (android.app.Dialog) callRet(a, "confirm", L.s(R.string.drive_use_q), L.s(R.string.btn_activate),
                L.s(R.string.cancel), false, true, answer);
        fotoDialog(a, d, "conferma-marcia-" + tema);
        d.dismiss();
        // 0.3.6: Sistema con la modalità officina comune: spenta, conferma, attiva, senza permesso di scrivere
        ((org.robolectric.shadows.ShadowApplication) org.robolectric.shadow.api.Shadow.extract(RuntimeEnvironment.getApplication())).grantPermissions(android.Manifest.permission.WRITE_SECURE_SETTINGS);
        android.provider.Settings.Global.putString(c.getContentResolver(), "mg4_officina_fino", "");
        call(a, "onOfficinaChange");
        call(a, "openSettings", 5);
        officinaFoto(a, "officina-" + tema);
        long end = System.currentTimeMillis() + 3 * 24 * 3600_000L;
        android.app.Dialog dq = (android.app.Dialog) callRet(a, "confirm", L.f(R.string.officina_q, Officina.giorno(end), Officina.ora(end)),
                L.s(R.string.btn_activate), L.s(R.string.cancel), false, true, answer);
        fotoDialog(a, dq, "conferma-officina-" + tema);
        dq.dismiss();
        check(Officina.avvia(a, 3), "officina: «Attiva» scrive la chiave comune");
        call(a, "onOfficinaChange");
        check((Boolean) getField(a, "officinaOn"), "officina: dopo «Attiva» il browser è in officina");
        officinaFoto(a, "officina-attiva-" + tema);
        check(Officina.termina(a) && "0".equals(Officina.valore(a)), "officina: «Termina» scrive \"0\"");
        call(a, "onOfficinaChange");
        check(!(Boolean) getField(a, "officinaOn"), "officina: dopo «Termina» il browser non è più in officina");
        ((org.robolectric.shadows.ShadowApplication) org.robolectric.shadow.api.Shadow.extract(RuntimeEnvironment.getApplication())).denyPermissions(android.Manifest.permission.WRITE_SECURE_SETTINGS);
        call(a, "refreshSettings");
        officinaFoto(a, "officina-senza-permesso-" + tema);
        call(a, "closeSettings");

        // 0.3.6: tema dal launcher. Con la chiave la scelta del browser sparisce e c'e' una riga sola
        android.provider.Settings.Global.putString(c.getContentResolver(), "mg4_tema", day ? "giorno" : "notte");
        call(a, "applyTheme", "prova");
        call(a, "openSettings", 4);
        foto(a, "aspetto-launcher-" + tema);
        check(c.getSharedPreferences("browser", Context.MODE_PRIVATE).getString("theme", "").equals(day ? "day" : "night"),
                "tema: la scelta del browser resta salvata");
        // cambio dal vivo con le impostazioni aperte e la voce in marcia accesa: niente riapertura, banner che resta
        a.getSharedPreferences("browser", Context.MODE_PRIVATE).edit().putBoolean("drive_use", true).commit();
        setField(a, "guardOn", true);
        call(a, "applyGuard", false);
        android.provider.Settings.Global.putString(c.getContentResolver(), "mg4_tema", day ? "notte" : "giorno");
        setField(a, "themeKeyAt", android.os.SystemClock.elapsedRealtime());
        call(a, "applyTheme", "chiave mg4_tema");
        Theme tt = (Theme) getField(a, "t");
        check(tt.day != day && Theme.FONTE_LAUNCHER.equals(tt.fonte), "tema: cambiato dal launcher (" + (tt.day ? "giorno" : "notte") + ")");
        check((Boolean) callRet(a, "settingsOpen"), "tema: le impostazioni restano aperte");
        call(a, "closeSettings");
        check(((android.view.View) getField(a, "driveBanner")).getVisibility() == android.view.View.VISIBLE,
                "marcia: banner di rischio visibile dopo il cambio di tema");
        setField(a, "guardOn", false);
        call(a, "applyGuard", false);
        a.getSharedPreferences("browser", Context.MODE_PRIVATE).edit().putBoolean("drive_use", false).commit();
        android.provider.Settings.Global.putString(c.getContentResolver(), "mg4_tema", "");
        call(a, "applyTheme", "launcher assente");
        check(((Theme) getField(a, "t")).day == day, "tema: senza launcher torna la scelta del browser");
        // banner in marcia con la voce accesa: pagina libera, banner in alto
        a.getSharedPreferences("browser", Context.MODE_PRIVATE).edit().putBoolean("drive_use", true).commit();
        call(a, "go", "about:blank");
        setField(a, "guardOn", true);
        call(a, "applyGuard", false);
        foto(a, "marcia-banner-" + tema);
        setField(a, "guardOn", false);
        call(a, "applyGuard", false);
        // finestra delle novità: elenco della versione e uno lungo che scorre
        String[] corte = {L.s(R.string.novita_036_1), L.s(R.string.novita_036_2)};
        call(a, "showNovita", BuildInfo.VERSION, corte);
        foto(a, "novita-" + tema);
        removeNovita(a);
        String[] lunghe = new String[9];
        for (int k = 0; k < lunghe.length; k++) lunghe[k] = corte[k % corte.length];
        call(a, "showNovita", BuildInfo.VERSION, lunghe);
        foto(a, "novita-lunga-" + tema);
        removeNovita(a);
    }

    /** In fondo a Sistema, dove c'e' l'officina. */
    private static void officinaFoto(BrowserActivity a, String name) throws Exception {
        android.widget.ScrollView sc = (android.widget.ScrollView) getField(a, "settingsScroll");
        foto(a, "officina-tmp");   // primo giro di layout
        sc = (android.widget.ScrollView) getField(a, "settingsScroll");
        sc.scrollTo(0, Math.max(0, sc.getChildAt(0).getHeight() - sc.getHeight() - 150));
        foto(a, name);
    }

    private static void check(boolean ok, String what) {
        System.out.println("  " + (ok ? "✓ " : "✗ ") + what);
        if (!ok) throw new AssertionError(what);
    }

    private static void setStatic(Class<?> c, String name, Object v) throws Exception {
        java.lang.reflect.Field f = c.getDeclaredField(name);
        f.setAccessible(true);
        f.set(null, v);
    }

    private static Object getField(Object o, String name) throws Exception {
        java.lang.reflect.Field f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(o);
    }

    private static void setField(Object o, String name, Object v) throws Exception {
        java.lang.reflect.Field f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(o, v);
    }

    private static void removeNovita(BrowserActivity a) throws Exception {
        java.lang.reflect.Field f = a.getClass().getDeclaredField("novitaView");
        f.setAccessible(true);
        android.view.View v = (android.view.View) f.get(a);
        if (v != null && v.getParent() != null) ((android.view.ViewGroup) v.getParent()).removeView(v);
        f.set(a, null);
    }

    private static Object callRet(Object o, String name, Object... args) throws Exception {
        for (Method m : o.getClass().getDeclaredMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == args.length && m.getReturnType() != void.class) {
                m.setAccessible(true);
                Object r = m.invoke(o, args);
                org.robolectric.shadows.ShadowLooper.idleMainLooper();
                return r;
            }
        }
        throw new NoSuchMethodException(name);
    }

    /** Schermata sotto scurita (come setDimAmount 0.6) con il Dialog al centro. */
    private static void fotoDialog(BrowserActivity a, android.app.Dialog d, String name) throws Exception {
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1920, 720);
        Bitmap b = Bitmap.createBitmap(1920, 720, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        root.draw(cv);
        cv.drawColor(0x99000000);
        View dv = d.getWindow().getDecorView();
        int w = Math.round(760 * a.getResources().getDisplayMetrics().density);
        dv.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.AT_MOST));
        dv.layout(0, 0, dv.getMeasuredWidth(), dv.getMeasuredHeight());
        cv.save();
        cv.translate((1920 - dv.getMeasuredWidth()) / 2f, (720 - dv.getMeasuredHeight()) / 2f);
        dv.draw(cv);
        cv.restore();
        OUT.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(OUT, name + ".png"))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, o);
        }
        System.out.println("  screenshot: " + name + ".png");
    }

    private static void call(Object o, String name, Object... args) throws Exception {
        for (Method m : o.getClass().getDeclaredMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == args.length) {
                m.setAccessible(true);
                m.invoke(o, args);
                org.robolectric.shadows.ShadowLooper.idleMainLooper();
                return;
            }
        }
        throw new NoSuchMethodException(name);
    }

    private static void foto(BrowserActivity a, String name) throws Exception {
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1920, 720);
        Bitmap b = Bitmap.createBitmap(1920, 720, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        OUT.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(OUT, name + ".png"))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, o);
        }
        System.out.println("  screenshot: " + name + ".png");
    }
}
