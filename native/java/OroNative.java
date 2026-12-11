package com.andrews.oro;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Puente nativo de Oro: revisa el precio con la app cerrada, avisa y pinta los widgets. */
public final class OroNative {
    static final String CAP = "CapacitorStorage";   // donde escribe @capacitor/preferences
    static final String NAT = "oro_nativo";
    static final String CANAL = "oro_alertas";
    static final int JOB_PER = 4101, JOB_YA = 4102;
    static final double OZ = 31.1034768;

    private OroNative() {}

    static JSONObject cfg(Context c) {
        try {
            String s = c.getSharedPreferences(CAP, Context.MODE_PRIVATE).getString("oroNative", null);
            return s == null ? null : new JSONObject(s);
        } catch (Exception e) { return null; }
    }

    static String hoy() { return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()); }

    /** Programa la revisión periódica (cada ~15 min, con internet). Sobrevive reinicios. */
    static void programar(Context c) {
        JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (js == null) return;
        for (JobInfo j : js.getAllPendingJobs()) if (j.getId() == JOB_PER) return;
        JobInfo.Builder b = new JobInfo.Builder(JOB_PER, new ComponentName(c, OroJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(15 * 60 * 1000L);
        try { b.setPersisted(true); js.schedule(b.build()); }
        catch (Exception e) { b.setPersisted(false); try { js.schedule(b.build()); } catch (Exception ignored) {} }
    }

    /** Pide una revisión inmediata (al poner el widget o al abrir la app). */
    static void refrescarYa(Context c) {
        JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (js == null) return;
        try {
            js.schedule(new JobInfo.Builder(JOB_YA, new ComponentName(c, OroJob.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build());
        } catch (Exception ignored) {}
    }

    static double precio(String sym) {
        HttpURLConnection h = null;
        try {
            h = (HttpURLConnection) new URL("https://api.gold-api.com/price/" + sym).openConnection();
            h.setConnectTimeout(10000); h.setReadTimeout(10000);
            h.setRequestProperty("User-Agent", "OroApp/1.1 (Android)");
            if (h.getResponseCode() != 200) return 0;
            BufferedReader r = new BufferedReader(new InputStreamReader(h.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder(); String l;
            while ((l = r.readLine()) != null) sb.append(l);
            r.close();
            return new JSONObject(sb.toString()).optDouble("price", 0);
        } catch (Exception e) { return 0; }
        finally { if (h != null) h.disconnect(); }
    }

    static String simbolo(String met) {
        switch (met) { case "ag": return "XAG"; case "pt": return "XPT"; case "pd": return "XPD"; default: return "XAU"; }
    }

    /** Un ciclo completo: precio → widgets → alertas → resumen diario. */
    static void ciclo(Context c) {
        SharedPreferences np = c.getSharedPreferences(NAT, Context.MODE_PRIVATE);
        String hoy = hoy();
        double spot = precio("XAU");
        if (spot > 0) {
            SharedPreferences.Editor e = np.edit();
            String dia = np.getString("dia", "");
            if (!hoy.equals(dia) && np.contains("spot")) { e.putString("prevNat", np.getString("spot", "0")); e.putString("prevDia", hoy); }
            e.putString("spot", String.valueOf(spot)).putLong("t", System.currentTimeMillis()).putString("dia", hoy).apply();
        }
        pintarWidgets(c);
        JSONObject cf = cfg(c);
        if (cf == null) return;
        double tasa = cf.optDouble("rate", 60);

        // Alertas de precio
        try {
            JSONArray al = cf.optJSONArray("alertas");
            Set<String> disp = new HashSet<>(np.getStringSet("disp", new HashSet<String>()));
            Set<String> vivos = new HashSet<>();
            SharedPreferences cp = c.getSharedPreferences(CAP, Context.MODE_PRIVATE);
            String fs = cp.getString("oroNativeFired", null);
            JSONArray fired = fs == null ? new JSONArray() : new JSONArray(fs);
            Map<String, Double> px = new HashMap<>();
            if (spot > 0) px.put("au", spot);
            boolean nuevo = false;
            for (int i = 0; al != null && i < al.length(); i++) {
                JSONObject a = al.getJSONObject(i);
                String id = a.optString("id"), met = a.optString("met", "au"), cond = a.optString("cond", "<"), uni = a.optString("uni", "usd-oz");
                double v = a.optDouble("v", 0);
                vivos.add(id);
                if (disp.contains(id) || v <= 0) continue;
                Double p = px.get(met);
                if (p == null) { p = precio(simbolo(met)); px.put(met, p); }
                if (p <= 0) continue;
                double val = uni.equals("usd-oz") ? p : p / OZ * tasa * (uni.equals("rd-g14") ? 0.585 : 1);
                if ((cond.equals("<") && val < v) || (cond.equals(">") && val > v)) {
                    String nom = met.equals("ag") ? "La plata" : met.equals("pt") ? "El platino" : met.equals("pd") ? "El paladio" : "El oro";
                    String u = uni.equals("usd-oz") ? "/oz" : uni.equals("rd-g14") ? "/g 14K" : "/g 24K";
                    String mon = uni.equals("usd-oz") ? "US$" : "RD$";
                    String txt = "Ahora " + mon + num(val, 2) + u;
                    if (spot > 0) txt += ". Pagas máx.: mina 95% RD$" + num(spot / OZ * tasa * cf.optDouble("kMina", 0), 0) + "/g · 14K RD$" + num(spot / OZ * tasa * cf.optDouble("kP14", 0), 0) + "/g";
                    avisar(c, 7000 + (Math.abs(id.hashCode()) % 900),
                            nom + (cond.equals("<") ? " bajó de " : " subió de ") + mon + num(v, uni.equals("usd-oz") ? 0 : 2) + u, txt);
                    disp.add(id);
                    JSONObject f = new JSONObject(); f.put("id", id); f.put("t", System.currentTimeMillis()); f.put("v", val);
                    fired.put(f); nuevo = true;
                }
            }
            disp.retainAll(vivos);
            np.edit().putStringSet("disp", disp).apply();
            if (nuevo) cp.edit().putString("oroNativeFired", fired.toString()).apply();
        } catch (Exception ignored) {}

        // Resumen diario de la mañana
        try {
            int hora = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
            if (cf.optBoolean("resumen", false) && spot > 0 && hora >= cf.optInt("hora", 8) && hora < 12 && !hoy.equals(np.getString("resDia", ""))) {
                String t = "Oro US$" + num(spot, 0) + " · Dólar RD$" + num(tasa, 2) + " · Pagas máx. mina 95% RD$" + num(spot / OZ * tasa * cf.optDouble("kMina", 0), 0) + "/g";
                int lotes = cf.optInt("lotes", 0);
                if (lotes > 0) t += ". Tienes " + lotes + (lotes == 1 ? " lote" : " lotes") + " con RD$" + num(cf.optDouble("ganNR", 0), 0) + " de ganancia no realizada";
                avisar(c, 6999, "Resumen de apertura", t);
                np.edit().putString("resDia", hoy).apply();
            }
        } catch (Exception ignored) {}
    }

    static String num(double v, int dec) {
        NumberFormat f = NumberFormat.getNumberInstance(Locale.US);
        f.setMinimumFractionDigits(dec); f.setMaximumFractionDigits(dec);
        return f.format(v);
    }

    static int icono(Context c) {
        int r = c.getResources().getIdentifier("ic_stat_oro", "drawable", c.getPackageName());
        return r != 0 ? r : c.getApplicationInfo().icon;
    }

    static PendingIntent abrirApp(Context c, int req) {
        Intent i = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        if (i == null) i = new Intent();
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(c, req, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static void avisar(Context c, int id, String tit, String txt) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) return;
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(CANAL, "Alertas de precio", NotificationManager.IMPORTANCE_HIGH));
            b = new Notification.Builder(c, CANAL);
        } else b = new Notification.Builder(c);
        b.setSmallIcon(icono(c)).setContentTitle(tit).setContentText(txt)
         .setStyle(new Notification.BigTextStyle().bigText(txt))
         .setColor(0xFFE2BD62).setAutoCancel(true).setContentIntent(abrirApp(c, id));
        nm.notify(id, b.build());
    }

    /** Pinta los dos tamaños de widget con lo último que se sabe. */
    static void pintarWidgets(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        if (m == null) return;
        int[] g = m.getAppWidgetIds(new ComponentName(c, OroWidget.class));
        int[] p = m.getAppWidgetIds(new ComponentName(c, OroWidgetMini.class));
        if (g.length == 0 && p.length == 0) return;
        SharedPreferences np = c.getSharedPreferences(NAT, Context.MODE_PRIVATE);
        JSONObject cf = cfg(c);
        double spot = 0, prev = 0, tasa = 60, kM = 0, k14 = 0; long t = 0;
        try { spot = Double.parseDouble(np.getString("spot", "0")); } catch (Exception ignored) {}
        t = np.getLong("t", 0);
        if (cf != null) {
            tasa = cf.optDouble("rate", 60); kM = cf.optDouble("kMina", 0); k14 = cf.optDouble("kP14", 0);
            if (cf.optLong("ts", 0) > t && cf.optDouble("spot", 0) > 0) { spot = cf.optDouble("spot", 0); t = cf.optLong("ts", 0); }
            prev = cf.optDouble("prev", 0);
        }
        if (hoy().equals(np.getString("prevDia", ""))) { try { double pn = Double.parseDouble(np.getString("prevNat", "0")); if (pn > 0) prev = pn; } catch (Exception ignored) {} }
        String sSpot = spot > 0 ? "US$" + num(spot, 0) : "—";
        double ch = prev > 0 && spot > 0 ? (spot / prev - 1) * 100 : 0;
        String sCh = prev > 0 && spot > 0 ? (ch < 0 ? "▼ " : "▲ ") + num(Math.abs(ch), 2) + "%" : "";
        int col = ch < 0 ? 0xFFF07065 : 0xFF4CD08B;
        String hace = hace(t);
        String sM = kM > 0 && spot > 0 ? "RD$" + num(spot / OZ * tasa * kM, 0) : "—";
        String s14 = k14 > 0 && spot > 0 ? "RD$" + num(spot / OZ * tasa * k14, 0) : "—";
        PendingIntent pi = abrirApp(c, 6000);
        for (int id : g) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_oro);
            v.setTextViewText(R.id.w_spot, sSpot); v.setTextViewText(R.id.w_cambio, sCh); v.setTextColor(R.id.w_cambio, col);
            v.setTextViewText(R.id.w_hace, hace); v.setTextViewText(R.id.w_mina, sM); v.setTextViewText(R.id.w_14k, s14);
            v.setOnClickPendingIntent(R.id.w_raiz, pi);
            m.updateAppWidget(id, v);
        }
        for (int id : p) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_oro_mini);
            v.setTextViewText(R.id.w_spot, sSpot); v.setTextViewText(R.id.w_cambio, sCh); v.setTextColor(R.id.w_cambio, col);
            v.setTextViewText(R.id.w_mina, sM);
            v.setOnClickPendingIntent(R.id.w_raiz, pi);
            m.updateAppWidget(id, v);
        }
    }

    static String hace(long t) {
        if (t <= 0) return "";
        long min = (System.currentTimeMillis() - t) / 60000;
        if (min < 1) return "ahora";
        if (min < 60) return "hace " + min + " min";
        long h = min / 60;
        if (h < 24) return "hace " + h + " h";
        return "hace " + (h / 24) + " d";
    }
}
