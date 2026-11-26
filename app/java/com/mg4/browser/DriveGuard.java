package com.mg4.browser;

import android.annotation.SuppressLint;
import android.content.Context;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Looper;
import android.os.SystemClock;

/**
 * Sicurezza alla guida: dal GPS capisce se l'auto si muove (sopra 8 km/h per 3 secondi) e lo comunica al browser,
 * che mette in pausa i video. Si torna "fermo" sotto 3 km/h per 5 secondi o se il GPS tace da 30 secondi.
 */
final class DriveGuard implements LocationListener {
    interface Listener {
        void moving(boolean moving);
    }

    private static final float GO = 8 / 3.6f, STOP = 3 / 3.6f;

    private final LocationManager lm;
    private final Listener l;
    private boolean moving, running;
    private long fastSince, slowSince, lastFix;

    DriveGuard(Context c, Listener l) {
        lm = (LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
        this.l = l;
    }

    boolean moving() {
        if (moving && SystemClock.elapsedRealtime() - lastFix > 30_000) set(false);
        return moving;
    }

    @SuppressLint("MissingPermission")
    void start() {
        if (running || lm == null) return;
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this, Looper.getMainLooper());
            running = true;
        } catch (Throwable ignored) {
        }
    }

    void stop() {
        if (!running) return;
        try {
            lm.removeUpdates(this);
        } catch (Throwable ignored) {
        }
        running = false;
        set(false);
    }

    @Override
    public void onLocationChanged(Location loc) {
        long now = SystemClock.elapsedRealtime();
        lastFix = now;
        float v = loc.hasSpeed() ? loc.getSpeed() : 0;
        if (v >= GO) {
            slowSince = 0;
            if (fastSince == 0) fastSince = now;
            if (!moving && now - fastSince >= 3000) set(true);
        } else if (v <= STOP) {
            fastSince = 0;
            if (slowSince == 0) slowSince = now;
            if (moving && now - slowSince >= 5000) set(false);
        }
    }

    private void set(boolean m) {
        if (m == moving) return;
        moving = m;
        l.moving(m);
    }

    @Override
    public void onStatusChanged(String p, int s, Bundle b) {
    }

    @Override
    public void onProviderEnabled(String p) {
    }

    @Override
    public void onProviderDisabled(String p) {
    }
}
