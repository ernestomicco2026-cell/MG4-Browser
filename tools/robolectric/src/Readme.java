// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.browser;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.annotation.LooperMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Simulazioni per il README (giorno e notte, 1920×720) con la grafica della versione pubblicata. Robolectric non
 * disegna le pagine web: dentro la scheda c'e' una pagina d'esempio generica (nessun sito o marchio vero).
 * Escono in build/screenshot/readme/<soggetto>-<versione>-<tema>.png. Si lancia con tools/robolectric/screenshot.sh.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "w1920dp-h720dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
public class Readme {
    private static final File OUT = new File(System.getProperty("mg4.out", "build/screenshot"), "readme");

    @Test
    public void giorno() throws Exception {
        serie(true);
    }

    @Test
    public void notte() throws Exception {
        serie(false);
    }

    private void serie(boolean day) throws Exception {
        String v = BuildInfo.VERSION, tema = day ? "giorno" : "notte";
        Context c = RuntimeEnvironment.getApplication();
        c.getSharedPreferences("browser", Context.MODE_PRIVATE).edit().clear()
                .putString("theme", day ? "day" : "night").putString("lang", "it").commit();
        setStatic(WebFeatures.class, "frames", Boolean.TRUE);   // come in auto con la WebView 138

        // 1. aggiornamento del motore web, download in corso (attività a parte, prima che il browser sia pronto)
        BrowserActivity s = Robolectric.buildActivity(BrowserActivity.class).setup().get();
        set(s, "webReady", false);
        call(s, "showSetup");
        call(s, "setupProgress");
        ((TextView) get(s, "setupBody")).setText(L.f(R.string.setup_body, "66.0.3359.158", WebViewUpdate.TARGET_NAME));
        ((android.widget.ProgressBar) get(s, "setupBar")).setProgress(473);
        ((TextView) get(s, "setupStatus")).setText(L.f(R.string.setup_progress, 115, 243));
        foto(s, "motore-" + v + "-" + tema);

        BrowserActivity a = Robolectric.buildActivity(BrowserActivity.class).setup().get();
        // 2. pagina iniziale con i preferiti
        foto(a, "home-" + v + "-" + tema);
        // 3. una pagina aperta (d'esempio) e le schede
        call(a, "go", "https://example.org/");
        pagina(a, day);
        foto(a, "pagina-" + v + "-" + tema);
        call(a, "showTabs");
        foto(a, "schede-" + v + "-" + tema);
        call(a, "closeSheet");
        // 4. in marcia, voce spenta (di serie): pagina e video fermi, velo
        set(a, "guardOn", true);
        call(a, "applyGuard", false);
        foto(a, "marcia-" + v + "-" + tema);
        // 5. in marcia con la voce accesa: pagina libera e banner
        a.getSharedPreferences("browser", Context.MODE_PRIVATE).edit().putBoolean("drive_use", true).commit();
        call(a, "applyGuard", false);
        foto(a, "marcia-banner-" + v + "-" + tema);
        set(a, "guardOn", false);
        call(a, "applyGuard", false);
        a.getSharedPreferences("browser", Context.MODE_PRIVATE).edit().putBoolean("drive_use", false).commit();
        // 6. Video e schermo con la voce «Usa il browser in marcia»
        call(a, "showSettings");
        call(a, "openSettings", 2);
        foto(a, "impostazioni-video-" + v + "-" + tema);
        // 7. conferma all'accensione della voce
        Object answer = java.lang.reflect.Proxy.newProxyInstance(a.getClassLoader(),
                new Class<?>[]{Class.forName("com.mg4.browser.BrowserActivity$Answer")}, (pr, m, ar) -> null);
        android.app.Dialog d = (android.app.Dialog) callRet(a, "confirm", L.s(R.string.drive_use_q), L.s(R.string.btn_activate),
                L.s(R.string.cancel), false, true, answer);
        fotoDialog(a, d, "conferma-marcia-" + v + "-" + tema);
        d.dismiss();
        // 8. Sistema: modalità officina comune (spenta, il browser la può accendere per tutte le app MG4)
        ((org.robolectric.shadows.ShadowApplication) org.robolectric.shadow.api.Shadow.extract(RuntimeEnvironment.getApplication())).grantPermissions(android.Manifest.permission.WRITE_SECURE_SETTINGS);
        call(a, "openSettings", 5);
        android.widget.ScrollView sc = (android.widget.ScrollView) get(a, "settingsScroll");
        disegna(a);
        sc.scrollTo(0, Math.max(0, sc.getChildAt(0).getHeight() - sc.getHeight() - 20));
        foto(a, "officina-" + v + "-" + tema);
        // 9. Licenza
        call(a, "buildSettings", 5, 1);
        foto(a, "licenza-" + v + "-" + tema);
        call(a, "closeSettings");
        // 10. novità dopo l'aggiornamento
        String[] voci = {L.s(R.string.novita_036_1), L.s(R.string.novita_036_2)};
        call(a, "showNovita", v, voci);
        foto(a, "novita-" + v + "-" + tema);
        android.view.View nv = (android.view.View) get(a, "novitaView");
        if (nv != null && nv.getParent() != null) ((android.view.ViewGroup) nv.getParent()).removeView(nv);
        set(a, "novitaView", null);
        // 11. 0.3.6: Aspetto e lingua con MG4 Launcher che decide il tema
        android.provider.Settings.Global.putString(c.getContentResolver(), "mg4_tema", day ? "giorno" : "notte");
        call(a, "applyTheme", "prova");
        call(a, "showSettings");
        call(a, "openSettings", 4);
        foto(a, "aspetto-" + v + "-" + tema);
        android.provider.Settings.Global.putString(c.getContentResolver(), "mg4_tema", "");
    }

    /** Pagina d'esempio generica dentro la scheda (Robolectric non disegna le pagine web). */
    private static void pagina(BrowserActivity a, boolean day) throws Exception {
        FrameLayout content = (FrameLayout) get(a, "content");
        int bg = day ? 0xFFFFFFFF : 0xFF17191D, fg = day ? 0xFF1B1D21 : 0xFFE6E8EB, sub = day ? 0xFF6B7280 : 0xFF9BA1A9,
                line = day ? 0xFFE5E7EB : 0xFF2A2E35, accent = 0xFF2F6FB0;
        LinearLayout p = new LinearLayout(a);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setBackgroundColor(bg);
        LinearLayout bar = new LinearLayout(a);
        bar.setBackgroundColor(accent);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(240, 0, 240, 0);
        TextView site = text(a, "Viaggi in elettrico", 24, 0xFFFFFFFF, true);
        bar.addView(site, new LinearLayout.LayoutParams(0, -2, 1));
        bar.addView(text(a, "Itinerari   Ricarica   Consigli", 18, 0xFFFFFFFF, false));
        p.addView(bar, new LinearLayout.LayoutParams(-1, 64));
        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.HORIZONTAL);
        body.setPadding(240, 36, 240, 0);
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(text(a, "Cinque strade di montagna da fare in elettrico", 36, fg, true));
        TextView dt = text(a, "Itinerari · 8 minuti di lettura", 17, sub, false);
        dt.setPadding(0, 10, 0, 22);
        col.addView(dt);
        String[] par = {"Salite lunghe, discese che ricaricano la batteria e colonnine nei paesi lungo la strada: ecco "
                + "cinque percorsi pensati per chi guida un'auto elettrica, con le tappe e i punti di ricarica.",
                "Per ogni strada trovi la lunghezza, il dislivello e quanta autonomia serve, più qualche consiglio su "
                + "dove fermarsi a mangiare mentre l'auto si ricarica."};
        for (String s : par) {
            TextView t = text(a, s, 20, fg, false);
            t.setLineSpacing(0, 1.3f);
            t.setPadding(0, 0, 0, 18);
            col.addView(t);
        }
        body.addView(col, new LinearLayout.LayoutParams(0, -2, 1.4f));
        View img = new View(a);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF8FB8DE, 0xFF5E8F6F, 0xFF3F5E4A});
        g.setCornerRadius(18);
        img.setBackground(g);
        LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(0, 300, 1f);
        il.leftMargin = 48;
        body.addView(img, il);
        p.addView(body);
        View sep = new View(a);
        sep.setBackgroundColor(line);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, 2);
        sl.setMargins(240, 24, 240, 0);
        p.addView(sep, sl);
        content.addView(p, 1, new FrameLayout.LayoutParams(-1, -1));   // sopra la scheda, sotto il velo della marcia
    }

    private static TextView text(Context c, String s, int sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return t;
    }

    // ---------------------------------------------------------------- strumenti

    private static void setStatic(Class<?> c, String name, Object v) throws Exception {
        Field f = c.getDeclaredField(name);
        f.setAccessible(true);
        f.set(null, v);
    }

    private static Object get(Object o, String name) throws Exception {
        Field f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(o);
    }

    private static void set(Object o, String name, Object v) throws Exception {
        Field f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(o, v);
    }

    private static void call(Object o, String name, Object... args) throws Exception {
        for (Method m : o.getClass().getDeclaredMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == args.length) {
                m.setAccessible(true);
                m.invoke(o, args);
                ShadowLooper.idleMainLooper();
                return;
            }
        }
        throw new NoSuchMethodException(name);
    }

    private static Object callRet(Object o, String name, Object... args) throws Exception {
        for (Method m : o.getClass().getDeclaredMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == args.length && m.getReturnType() != void.class) {
                m.setAccessible(true);
                Object r = m.invoke(o, args);
                ShadowLooper.idleMainLooper();
                return r;
            }
        }
        throw new NoSuchMethodException(name);
    }

    private static Bitmap disegna(BrowserActivity a) {
        ShadowLooper.idleMainLooper();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1920, 720);
        Bitmap b = Bitmap.createBitmap(1920, 720, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        return b;
    }

    private static void salva(Bitmap b, String name) throws Exception {
        OUT.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(OUT, name + ".png"))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, o);
        }
        System.out.println("  readme: " + name + ".png");
    }

    private static void foto(BrowserActivity a, String name) throws Exception {
        salva(disegna(a), name);
    }

    /** Schermata sotto scurita (come setDimAmount 0.6) con il Dialog al centro. */
    private static void fotoDialog(BrowserActivity a, android.app.Dialog d, String name) throws Exception {
        Bitmap b = disegna(a);
        Canvas cv = new Canvas(b);
        cv.drawColor(0x99000000);
        View dv = d.getWindow().getDecorView();
        int w = Math.round(760 * a.getResources().getDisplayMetrics().density);
        dv.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.AT_MOST));
        dv.layout(0, 0, dv.getMeasuredWidth(), dv.getMeasuredHeight());
        cv.save();
        cv.translate((1920 - dv.getMeasuredWidth()) / 2f, (720 - dv.getMeasuredHeight()) / 2f);
        dv.draw(cv);
        cv.restore();
        salva(b, name);
    }
}
