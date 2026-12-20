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
