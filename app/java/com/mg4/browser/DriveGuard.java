// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.browser;

import android.annotation.SuppressLint;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.os.SystemClock;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Sicurezza alla guida (0.3.3): capisce se l'auto si muove e lo dice al browser, che ferma i video.
 * <ul>
 * <li>Fonte principale: la velocita' dell'auto, letta ogni secondo su un thread di lavoro (solo letture), come nei
 *     launcher: servizio veicolo SAIC "vehiclecondition" (getCarSpeed, SWI68/SWI133) oppure la proprieta'
 *     PERF_VEHICLE_SPEED del CarService di Android (SWI69/SWI132, permesso CAR_SPEED).</li>
 * <li>Riserva: il GPS, se ha dato una velocita' negli ultimi 3 secondi.</li>
 * <li>Nessuna fonte valida: l'auto vale IN MARCIA. Mai "ferma" per mancanza di dati.</li>
 * </ul>
 * In marcia sopra 8 km/h per 3 secondi, ferma sotto 3 km/h per 5 secondi.
 */
final class DriveGuard implements LocationListener, ServiceConnection {
    interface Listener {
        void moving(boolean moving);
    }

    static final int NESSUNA = 0, AUTO = 1, GPS = 2;

    private static final String PKG = "com.saicmotor.service.vehicle";
    private static final String ACTION = "com.saicmotor.service.vehicle.VehicleService";
    private static final String HUB = "com.saicmotor.sdk.vehiclesettings.IHubService";
    private static final String COND = "com.saicmotor.sdk.vehiclesettings.IVehicleConditionService";
    private static final int HUB_GET_SERVICE = 1, COND_SPEED = 3;
    /** VehiclePropertyIds.PERF_VEHICLE_SPEED (m/s, proprieta' globale: area 0). */
    private static final int PERF_VEHICLE_SPEED = 291504647;

    private static final float GO_KMH = 8f, STOP_KMH = 3f, MAX_KMH = 400f;
    private static final long GO_MS = 3000, STOP_MS = 5000, GPS_FRESH_MS = 3000, TICK_MS = 1000;
    private static final long CHECK_AFTER_MS = 10_000, CAR_ON_MS = 60_000, NONE_ALARM_MS = 10_000, REBIND_MS = 5000;

    private final Context app;
    private final LocationManager lm;
    private final Listener l;
    private final Handler main = new Handler(Looper.getMainLooper());
    private HandlerThread thread;
    private Handler bg;

    // thread principale
    private boolean running, bound, gpsOn;

    // GPS (scritti sul thread principale, letti sul thread di lavoro)
    private volatile float gpsKmh = Float.NaN;
    private volatile long gpsAt;

    // servizio dell'auto
    private volatile IBinder hub;
    private IBinder cond;   // solo thread di lavoro

    // CarService di Android (solo thread di lavoro, tranne carConnected)
    private Object car, carProps;
    private volatile boolean carConnected;
    private boolean carTried, carOff;
    private int via = -1, loggedVia = -2;   // 0 servizio veicolo, 1 CarService

    // stato (scritto sul thread di lavoro)
    private volatile boolean moving;
    private volatile int source = -1;
    private long fastSince, slowSince, startedAt;
    private volatile long noneSince;
    private volatile boolean checkLogged;
    private volatile boolean noneAlarmed;
    private int loggedSource = -2;
    private long loggedAt = -60_000;
    private boolean loggedMoving;

    // ultima pausa in marcia (thread principale)
    private volatile long lastPauseAt;
    private volatile boolean lastPauseIframes;

    DriveGuard(Context c, Listener l) {
        app = c.getApplicationContext();
        lm = (LocationManager) app.getSystemService(Context.LOCATION_SERVICE);
        this.l = l;
    }

    boolean moving() {
        return moving;
    }

    /** Si chiama con l'attivita' davanti. Lo stato (in marcia o no) resta quello di prima finche' le fonti non dicono altro. */
    @SuppressLint("MissingPermission")
    void start() {
        if (running) return;
        running = true;
        if (thread == null) {
            thread = new HandlerThread("mg4-guida");
            thread.start();
            bg = new Handler(thread.getLooper());
        }
        bind();
        if (lm != null && !gpsOn) {
            try {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this, Looper.getMainLooper());
                gpsOn = true;
            } catch (Throwable ignored) {
                // niente GPS o niente permesso: resta il servizio dell'auto (o nessuna fonte = in marcia)
            }
        }
        bg.removeCallbacks(tick);
        bg.post(tick);
    }

    /** Attivita' non visibile: niente letture. Lo stato resta (non si torna "ferma" da soli). */
    void stop() {
        if (!running) return;
        running = false;
        if (bg != null) bg.removeCallbacks(tick);
        main.removeCallbacks(rebind);
        if (gpsOn) {
            try {
                lm.removeUpdates(this);
            } catch (Throwable ignored) {
            }
            gpsOn = false;
        }
    }

    void destroy() {
        stop();
        if (bound) {
            try {
                app.unbindService(this);
            } catch (Throwable ignored) {
            }
            bound = false;
        }
        hub = null;
        final Object c = car;
        Handler h = bg;
        if (c != null && h != null) h.post(() -> {
            try {
                c.getClass().getMethod("disconnect").invoke(c);
            } catch (Throwable ignored) {
            }
        });
        if (thread != null) thread.quitSafely();
        thread = null;
        bg = null;
    }

    /**
     * 0.3.5: cosa fa il browser in marcia, per la riga verifica.guida (es. "voce spenta · pagine ferme · video fermi sì").
     * Lo scrive BrowserActivity quando cambia la voce o lo stato.
     */
    volatile String uso;

    /** Il browser ha fermato le pagine per la marcia: serve alla riga verifica.guida. */
    void paused(boolean iframes) {
        lastPauseAt = System.currentTimeMillis();
        lastPauseIframes = iframes;
        checkLogged = true;   // questa riga vale anche come verifica iniziale
        if (source == NESSUNA) noneAlarmed = true;   // la riga qui sotto dice gia' che manca la fonte
        Diag.line("verifica.guida", check(source, SystemClock.elapsedRealtime() - noneSinceSafe()));
    }

    // ---------------------------------------------------------------- servizio dell'auto

    private void bind() {
        if (bound) return;
        try {
            bound = app.bindService(new Intent(ACTION).setPackage(PKG), this, Context.BIND_AUTO_CREATE);
        } catch (Throwable t) {
            bound = false;
        }
        if (!bound) main.postDelayed(rebind, REBIND_MS * 6);   // servizio assente (o non ancora pronto)
    }

    private final Runnable rebind = () -> {
        if (running) bind();
    };

    @Override
    public void onServiceConnected(ComponentName n, IBinder b) {
        hub = b;
    }

    @Override
    public void onServiceDisconnected(ComponentName n) {
        hub = null;   // Android lo ricollega da solo quando il servizio riparte
    }

    /** Velocita' dall'auto in km/h (servizio veicolo, poi CarService), NaN se non leggibile. Solo dal thread di lavoro. */
    private float autoSpeed() {
        float v = vehicleSpeed();
        if (!Float.isNaN(v)) {
            via = 0;
            return v;
        }
        v = carServiceSpeed();
        via = Float.isNaN(v) ? -1 : 1;
        return v;
    }

    private float vehicleSpeed() {
        IBinder h = hub;
        if (h == null || !h.isBinderAlive()) {
            cond = null;
            return Float.NaN;
        }
        try {
            if (cond == null || !cond.isBinderAlive()) cond = subService(h, "vehiclecondition");
            if (cond == null) return Float.NaN;
            float v = Math.abs(readFloat(cond, COND, COND_SPEED));
            return Float.isNaN(v) || Float.isInfinite(v) || v > MAX_KMH ? Float.NaN : v;
        } catch (Throwable t) {
            cond = null;
            return Float.NaN;
        }
    }

    /** PERF_VEHICLE_SPEED dal CarService (via reflection: la libreria android.car c'e' solo sull'auto). */
    private float carServiceSpeed() {
        if (carOff) return Float.NaN;
        try {
            if (!carTried) {
                carTried = true;
                Class<?> cls = Class.forName("android.car.Car");
                ServiceConnection conn = new ServiceConnection() {
                    @Override
                    public void onServiceConnected(ComponentName n, IBinder b) {
                        carConnected = true;
                    }

                    @Override
                    public void onServiceDisconnected(ComponentName n) {
                        carConnected = false;
                    }
                };
                car = cls.getMethod("createCar", Context.class, ServiceConnection.class).invoke(null, app, conn);
                cls.getMethod("connect").invoke(car);
            }
            if (car == null || !carConnected) return Float.NaN;
            if (carProps == null) carProps = car.getClass().getMethod("getCarManager", String.class).invoke(car, "property");
            if (carProps == null) return Float.NaN;
            Object v = carProps.getClass().getMethod("getFloatProperty", int.class, int.class).invoke(carProps, PERF_VEHICLE_SPEED, 0);
            if (!(v instanceof Float)) return Float.NaN;
            float kmh = Math.abs((Float) v) * 3.6f;
            return Float.isNaN(kmh) || Float.isInfinite(kmh) || kmh > MAX_KMH ? Float.NaN : kmh;
        } catch (ClassNotFoundException e) {
            carOff = true;   // niente CarService (emulatore o firmware senza): non si riprova
            return Float.NaN;
        } catch (java.lang.reflect.InvocationTargetException e) {
            Throwable c = e.getCause();
            if (c instanceof SecurityException || c instanceof IllegalArgumentException) {
                carOff = true;   // permesso CAR_SPEED negato o proprieta' assente: una riga e basta
                Diag.line("guida.carservice", "velocità non leggibile · " + c.getClass().getSimpleName());
            } else {
                carProps = null;
            }
            return Float.NaN;
        } catch (Throwable t) {
            carProps = null;
            return Float.NaN;
        }
    }

    /** Chiamate binder con lo stesso protocollo delle interfacce AIDL del servizio (token, argomenti, eccezione, risultato). */
    private static IBinder subService(IBinder hub, String name) throws Exception {
        Parcel d = Parcel.obtain(), r = Parcel.obtain();
        try {
            d.writeInterfaceToken(HUB);
            d.writeString(name);
            hub.transact(HUB_GET_SERVICE, d, r, 0);
            r.readException();
            return r.readStrongBinder();
        } finally {
            r.recycle();
            d.recycle();
        }
    }

    private static float readFloat(IBinder b, String descriptor, int code) throws Exception {
        Parcel d = Parcel.obtain(), r = Parcel.obtain();
        try {
            d.writeInterfaceToken(descriptor);
            b.transact(code, d, r, 0);
            r.readException();
            return r.readFloat();
        } finally {
            r.recycle();
            d.recycle();
        }
    }

    // ---------------------------------------------------------------- decisione, ogni secondo

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            try {
                evaluate();
            } catch (Throwable t) {
                Diag.line("guida.errore", t.getClass().getSimpleName());
            }
            Handler h = bg;
            if (running && h != null) h.postDelayed(this, TICK_MS);
        }
    };

    private void evaluate() {
        long now = SystemClock.elapsedRealtime();
        if (startedAt == 0) startedAt = now;
        float v = autoSpeed();
        int src = AUTO;
        if (Float.isNaN(v)) {
            float g = gpsKmh;
            if (!Float.isNaN(g) && now - gpsAt <= GPS_FRESH_MS) {
                v = g;
                src = GPS;
            } else {
                src = NESSUNA;
            }
        }
        source = src;

        boolean fast = src == NESSUNA || v >= GO_KMH;   // senza dati: come in marcia
        boolean slow = src != NESSUNA && v <= STOP_KMH;
        if (fast) {
            slowSince = 0;
            if (fastSince == 0) fastSince = now;
            if (!moving && now - fastSince >= GO_MS) set(true);
        } else if (slow) {
            fastSince = 0;
            if (slowSince == 0) slowSince = now;
            if (moving && now - slowSince >= STOP_MS) set(false);
        } else {
            fastSince = 0;   // tra 3 e 8 km/h resta com'e'
            slowSince = 0;
        }

        int v2 = src == AUTO ? via : -1;
        // il cambio di marcia si scrive sempre; il solo cambio di fonte al massimo ogni 30 s (GPS che va e viene)
        if (moving != loggedMoving || ((src != loggedSource || v2 != loggedVia) && now - loggedAt >= 30_000)) {
            loggedAt = now;
            loggedSource = src;
            loggedMoving = moving;
            loggedVia = v2;
            Diag.line("guida.velocita", "fonte " + name(src) + " · in marcia " + (moving ? "sì" : "no") + viaName(v2));
        }

        if (src == NESSUNA) {
            if (noneSince == 0) noneSince = now;
        } else {
            noneSince = 0;
            noneAlarmed = false;
        }
        if (!checkLogged && now - startedAt >= CHECK_AFTER_MS) {
            checkLogged = true;
            noneAlarmed = src == NESSUNA;   // gia' detto qui: niente seconda riga uguale
            Diag.line("verifica.guida", check(src, src == NESSUNA ? now - noneSince : 0));
        } else if (src == NESSUNA && !noneAlarmed && now - noneSince >= NONE_ALARM_MS && now >= CAR_ON_MS) {
            noneAlarmed = true;
            Diag.line("verifica.guida", check(src, now - noneSince));
        }
    }

    private long noneSinceSafe() {
        long n = noneSince;
        return n == 0 ? SystemClock.elapsedRealtime() : n;
    }

    /** Riga verifica.guida: ✗ se non c'e' nessuna fonte e l'auto e' accesa da piu' di 1 minuto. */
    private String check(int src, long noneFor) {
        boolean bad = src == NESSUNA && SystemClock.elapsedRealtime() >= CAR_ON_MS;
        long p = lastPauseAt;
        String when = p == 0 ? "nessuna" : new SimpleDateFormat("HH:mm", Locale.US).format(new Date(p));
        return (bad ? "✗" : "✓") + " fonte della velocità: " + name(src) + viaName(src == AUTO ? via : -1)
                + (src == NESSUNA ? " (da " + noneFor / 1000 + " s, video fermi)" : "")
                + " · ultima pausa in marcia: " + when
                + (p == 0 ? "" : " · iframe fermati " + (lastPauseIframes ? "sì" : "no"))
                + (uso == null ? "" : " · uso in marcia: " + uso);
    }

    private static String viaName(int v) {
        return v == 0 ? " (servizio veicolo)" : v == 1 ? " (CarService)" : "";
    }

    static String name(int src) {
        return src == AUTO ? "auto" : src == GPS ? "GPS" : "nessuna";
    }

    private void set(boolean m) {
        if (m == moving) return;
        moving = m;
        main.post(() -> l.moving(m));
    }

    // ---------------------------------------------------------------- GPS (riserva)

    @Override
    public void onLocationChanged(Location loc) {
        gpsKmh = loc.hasSpeed() ? Math.abs(loc.getSpeed()) * 3.6f : Float.NaN;
        gpsAt = SystemClock.elapsedRealtime();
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
