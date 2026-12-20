// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.browser;

import android.app.UiModeManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;

import java.util.Calendar;

/**
 * Palette MG4 (Theme.java del launcher SWI68), senza colore d'accento.
 * Tema automatico: quello applicato dal launcher MG4 e scritto nel sistema
 * (SWI68/SWI133 UiModeManager, SWI69/SWI132 Settings.System SKIN_THEME_CONFIG); se manca, l'ora del giorno.
 */
public final class Theme {
    public static final String AUTO = "auto", DAY = "day", NIGHT = "night";

    /** Sfondo dei video a schermo intero: il nero della palette notte (bg 0A0B0D), uguale con entrambi i temi. */
    public static final int VIDEO_BG = 0xFF0A0B0D;
    /** Rosso delle azioni che cancellano (Disinstalla, Elimina): lo stesso del launcher SWI68 (Confirm.DANGER). */
    public static final int DANGER = 0xFFE5484D;

    public final boolean day;
    public final int bg, panel, chip, track, text, sub, glow, shadow, ok, onText, scrim, warm;

    private Theme(boolean day) {
        this.day = day;
        if (day) {
            bg = 0xFFE6E8EB; panel = 0xFFFFFFFF; chip = 0xFFF1F3F5; track = 0xFFE1E4E8;
            text = 0xFF111318; sub = 0xFF555C66; glow = 0xFFC9D3E0; shadow = 0x1A000000; ok = 0xFF1E9E5A;
            scrim = 0x66000000;
        } else {
            bg = 0xFF0A0B0D; panel = 0xFF15171B; chip = 0xFF1E2126; track = 0xFF262A30;
            text = 0xFFF2F3F5; sub = 0xFF9BA1A9; glow = 0xFF1F2A3A; shadow = 0x8C000000; ok = 0xFF34C77B;
            scrim = 0xB3000000;
        }
        warm = 0xFFFF7A3D;
        onText = day ? 0xFFFFFFFF : 0xFF111318;
    }

    public static Theme resolve(Context c, SharedPreferences p) {
        String mode = p.getString("theme", AUTO);
        if (DAY.equals(mode)) return new Theme(true);
        if (NIGHT.equals(mode)) return new Theme(false);
        return new Theme(!autoNight(c));
    }

    /** true = notte secondo il launcher; se il sistema non lo dice, dalle 19 alle 7. */
    static boolean autoNight(Context c) {
        int sys = systemNight(c);
        if (sys >= 0) return sys == 1;
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return h >= 19 || h < 7;
    }

    /** 1 = notte, 0 = giorno, -1 = non c'e'. Stessa lettura di MG4 Clima. */
    static int systemNight(Context c) {
        try {
            int v = Settings.System.getInt(c.getContentResolver(), "SKIN_THEME_CONFIG", -1);   // SWI69 / SWI132
            if (v == 0) return 1;
            if (v == 1) return 0;
        } catch (Throwable ignored) {
        }
        try {
            UiModeManager um = (UiModeManager) c.getSystemService(Context.UI_MODE_SERVICE);   // SWI68 / SWI133
            int m = um.getNightMode();
            if (m == UiModeManager.MODE_NIGHT_YES) return 1;
            if (m == UiModeManager.MODE_NIGHT_NO) return 0;
        } catch (Throwable ignored) {
        }
        return -1;
    }
}
