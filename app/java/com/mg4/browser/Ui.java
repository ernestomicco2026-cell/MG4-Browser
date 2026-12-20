// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.browser;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Piccoli aiuti per costruire l'interfaccia senza XML (come lo Store). */
final class Ui {
    private Ui() {}

    static float density = 1;

    static int dp(float v) {
        return Math.round(v * density);
    }

    static GradientDrawable round(int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    static GradientDrawable stroke(int fill, int line, float radiusDp) {
        GradientDrawable g = round(fill, radiusDp);
        g.setStroke(dp(1.5f), line);
        return g;
    }

    /** Sfondo con effetto al tocco. */
    static RippleDrawable touch(int fill, int ripple, float radiusDp) {
        return new RippleDrawable(ColorStateList.valueOf(ripple), round(fill, radiusDp), round(0xFFFFFFFF, radiusDp));
    }

    static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    static ImageView icon(Context c, int res, int color, int sizeDp) {
        ImageView i = new ImageView(c);
        i.setImageResource(res);
        i.setColorFilter(color);
        i.setScaleType(ImageView.ScaleType.FIT_CENTER);
        i.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        return i;
    }

    /** Pulsante rotondo con icona, grande per lo schermo dell'auto (area di tocco 64 dp). */
    static ImageView iconButton(Context c, int res, Theme t, View.OnClickListener l) {
        ImageView i = new ImageView(c);
        i.setImageResource(res);
        i.setColorFilter(t.text);
        int p = dp(17);
        i.setPadding(p, p, p, p);
        i.setBackground(Ui.touch(0x00000000, t.track, 32));
        i.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(64), dp(64));
        lp.gravity = Gravity.CENTER_VERTICAL;
        i.setLayoutParams(lp);
        return i;
    }

    /** 0.3.4: segno messo sul tasto piccolo, per il controllo di verifica.tasti. */
    static final class SmallX {
        final int bg, fg;

        SmallX(int bg, int fg) {
            this.bg = bg;
            this.fg = fg;
        }
    }

    /** Misure del tasto piccolo della regola comune del 19/12: cerchio 64, icona 30 (dp; lo schermo dell'auto e' mdpi). */
    static final int SMALL_X = 64, SMALL_X_ICON = 30;

    /**
     * 0.3.4, regola comune X e ingranaggio: TASTO PICCOLO per chiudere pannelli, menu, impostazioni e finestre.
     * Come la X di SettingsView del launcher SWI68: cerchio 64, fondo "chip", ic_close del launcher (viewport 24,
     * tratto 1.8) da 30 al centro, colore "text". Va nell'intestazione, a destra del titolo.
     */
    static ImageView closeSmall(Context c, Theme t, String description, View.OnClickListener l) {
        ImageView i = new ImageView(c);
        i.setImageResource(R.drawable.ic_close);
        i.setColorFilter(t.text);
        i.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int p = dp((SMALL_X - SMALL_X_ICON) / 2f);
        i.setPadding(p, p, p, p);
        i.setBackground(touch(t.chip, t.track, SMALL_X / 2f));
        i.setContentDescription(description);
        i.setOnClickListener(l);
        i.setTag(new SmallX(t.chip, t.text));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(SMALL_X), dp(SMALL_X));
        lp.gravity = Gravity.CENTER_VERTICAL;
        i.setLayoutParams(lp);
        return i;
    }

    /**
     * Controllo del tasto piccolo per verifica.tasti: null se e' giusto, altrimenti il motivo. Guarda misura,
     * icona, colori (fondo chip e X colore testo del tema in uso) e posizione (ultimo dell'intestazione, dopo il titolo).
     */
    static String checkSmallX(View x, Theme t) {
        if (!(x instanceof ImageView) || !(x.getTag() instanceof SmallX)) return "non è il tasto piccolo";
        SmallX m = (SmallX) x.getTag();
        android.view.ViewGroup.LayoutParams lp = x.getLayoutParams();
        if (lp == null || lp.width != dp(SMALL_X) || lp.height != dp(SMALL_X)) return "misura diversa da 64";
        if (lp.width - x.getPaddingLeft() - x.getPaddingRight() != dp(SMALL_X_ICON)) return "icona diversa da 30";
        if (m.bg != t.chip) return "fondo diverso da chip";
        if (m.fg != t.text) return "X di colore diverso da text";
        if (!(x.getParent() instanceof android.view.ViewGroup)) return "non è nell'intestazione";
        android.view.ViewGroup head = (android.view.ViewGroup) x.getParent();
        if (head.getChildAt(head.getChildCount() - 1) != x) return "non è a destra del titolo";
        boolean title = false;
        for (int k = 0; k < head.getChildCount() - 1; k++) if (head.getChildAt(k) instanceof TextView) title = true;
        if (!title) return "intestazione senza titolo";
        return null;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }
}
