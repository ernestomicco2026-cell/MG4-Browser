// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.browser;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.Build;
import android.provider.Settings;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Dialogo con il Worker "store" (lo stesso di MG4 Store): l'auto si presenta e scarica i file.
 * L'identificativo dell'auto si calcola come nello Store, cosi' un'auto gia' registrata resta riconosciuta.
 */
final class Api {
    static final String BASE = "https://store.ernesto-micco2026.workers.dev";

    static final class Fail extends Exception {
        private static final long serialVersionUID = 1L;
        final int code;

        Fail(int code, String msg) {
            super(msg);
            this.code = code;
        }
    }

    private final String id;

    Api(Context c) {
        id = deviceId(c);
    }

    @SuppressLint("HardwareIds")
    static String deviceId(Context c) {
        String raw = null;
        try {
            raw = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ANDROID_ID);
        } catch (Throwable ignored) {
        }
        if (raw == null || raw.isEmpty() || "9774d56d682e549c".equals(raw)) {
            android.content.SharedPreferences p = c.getSharedPreferences("browser", Context.MODE_PRIVATE);
            raw = p.getString("rnd_id", null);
            if (raw == null) {
                raw = java.util.UUID.randomUUID().toString();
                p.edit().putString("rnd_id", raw).apply();
            }
        }
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(("mg4store:" + raw).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 16; i++) sb.append(String.format(java.util.Locale.US, "%02x", h[i]));
            return sb.toString();
        } catch (Exception e) {
            return raw.replaceAll("[^A-Za-z0-9]", "");
        }
    }

    void register(String software) throws Fail {
        HttpURLConnection c = null;
        try {
            JSONObject b = new JSONObject();
            b.put("id", id);
            b.put("manufacturer", Build.MANUFACTURER);
            b.put("model", Build.MODEL);
            b.put("sdk", Build.VERSION.SDK_INT);
            b.put("software", software);
            c = open("/registra");
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json");
            try (OutputStream os = c.getOutputStream()) {
                os.write(b.toString().getBytes(StandardCharsets.UTF_8));
            }
            check(c);
        } catch (Fail f) {
            throw f;
        } catch (IOException e) {
            throw new Fail(0, e.toString());
        } catch (Exception e) {
            throw new Fail(-1, e.toString());
        } finally {
            if (c != null) c.disconnect();
        }
    }

    JSONObject json(String file) throws Fail {
        HttpURLConnection c = null;
        try {
            c = open("/scarica?file=" + URLEncoder.encode(file, "UTF-8"));
            check(c);
            try (InputStream in = c.getInputStream()) {
                return new JSONObject(new String(readAll(in), StandardCharsets.UTF_8));
            }
        } catch (Fail f) {
            throw f;
        } catch (IOException e) {
            throw new Fail(0, e.toString());
        } catch (Exception e) {
            throw new Fail(-1, e.toString());
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /**
     * Apre il download di un file del repository Store; chi chiama legge lo stream e chiude la connessione.
     * Con from > 0 chiede solo il resto del file (Range): se il server lo accetta risponde 206, altrimenti 200 con il
     * file intero, e chi chiama deve ripartire da zero. Tempo di lettura lungo: sulle reti lente dell'auto il flusso
     * puo' fermarsi per decine di secondi senza essere caduto.
     */
    HttpURLConnection stream(String file, long from) throws Fail {
        HttpURLConnection c = null;
        try {
            c = open("/scarica?file=" + URLEncoder.encode(file, "UTF-8"));
            c.setConnectTimeout(20000);
            c.setReadTimeout(120000);
            c.setRequestProperty("Accept-Encoding", "identity");   // byte esatti del file: servono per riprendere
            if (from > 0) c.setRequestProperty("Range", "bytes=" + from + "-");
            check(c);
            return c;
        } catch (Fail f) {
            c.disconnect();
            throw f;
        } catch (IOException e) {
            if (c != null) c.disconnect();
            throw new Fail(0, e.toString());
        }
    }

    private HttpURLConnection open(String path) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(BASE + path).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(60000);
        c.setRequestProperty("X-Store-Key", AppKey.get());
        c.setRequestProperty("X-Auto-Id", id);
        c.setRequestProperty("User-Agent", "MG4Browser/" + BuildInfo.VERSION);
        return c;
    }

    private static void check(HttpURLConnection c) throws IOException, Fail {
        int code = c.getResponseCode();
        if (code / 100 == 2) return;
        String msg = "";
        try (InputStream es = c.getErrorStream()) {
            if (es != null) msg = new JSONObject(new String(readAll(es), StandardCharsets.UTF_8)).optString("errore");
        } catch (Exception ignored) {
        }
        throw new Fail(code, msg);
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] b = new byte[16384];
        int n;
        while ((n = in.read(b)) > 0) bo.write(b, 0, n);
        return bo.toByteArray();
    }
}
