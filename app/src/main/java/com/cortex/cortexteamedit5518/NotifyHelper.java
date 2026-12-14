package com.cortex.cortexteamedit5518;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

public final class NotifyHelper {
    private NotifyHelper() {}

    public static void show(Context ctx, String title, String body) {
        NotifyReceiver.showNow(ctx, title, body);
    }

    public static void showRich(Context ctx, String title, String body, String style, String colorHex) {
        NotifyReceiver.showRich(ctx, title, body, style, colorHex);
    }

    public static void showById(Context ctx, String id) {
        if ("welcome_vip".equals(id)) { NotifyReceiver.showRich(ctx, "🛡️ مرحباً بك في نسختك الأصلية", "كل الميزات مفعّلة بالكامل وتعمل أوفلاين 100%", "bigtext", "#10b981"); return; }
        if ("daily_plan".equals(id)) { NotifyReceiver.showRich(ctx, "📋 خطة اليوم السريعة", "راجع الدرس الأول | أكمل الاختبار القصير | احفظ تقدمك", "inbox", "#6366f1"); return; }
    }

    public static void showWelcomeOnce(Context ctx, String title, String body) {
        showOnceRich(ctx, "welcome_sent", title, body, "bigtext", NotifyReceiver.DEFAULT_COLOR);
    }

    public static void showOnceRich(Context ctx, String key, String title, String body, String style, String colorHex) {
        try {
            SharedPreferences sp = ctx.getSharedPreferences("cx_notify_prefs", Context.MODE_PRIVATE);
            if (!sp.getBoolean(key, false)) {
                sp.edit().putBoolean(key, true).apply();
                NotifyReceiver.showRich(ctx, title, body, style, colorHex);
            }
        } catch (Throwable ignored) {}
    }

    public static void scheduleOnce(Context ctx, String title, String body, long delayMinutes) {
        try {
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            Intent i = new Intent(ctx, NotifyReceiver.class);
            i.putExtra("title", title);
            i.putExtra("body", body);
            i.putExtra("style", "standard");
            i.putExtra("color", NotifyReceiver.DEFAULT_COLOR);
            int pFlags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
            PendingIntent pi = PendingIntent.getBroadcast(ctx, (int) (System.currentTimeMillis() & 0xFFFF), i, pFlags);
            long triggerAt = System.currentTimeMillis() + Math.max(1L, delayMinutes) * 60000L;
            am.set(AlarmManager.RTC_WAKEUP, triggerAt, pi);
        } catch (Throwable ignored) {}
    }

    public static void schedulePeriodic(Context ctx, String title, String body, long intervalHours) {
        schedulePeriodicRich(ctx, 7701, title, body, "standard", NotifyReceiver.DEFAULT_COLOR, intervalHours);
    }

    public static void schedulePeriodicRich(Context ctx, int reqCode, String title, String body, String style, String colorHex, long intervalHours) {
        try {
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            Intent i = new Intent(ctx, NotifyReceiver.class);
            i.putExtra("title", title);
            i.putExtra("body", body);
            i.putExtra("style", style);
            i.putExtra("color", colorHex);
            int pFlags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
            PendingIntent pi = PendingIntent.getBroadcast(ctx, reqCode, i, pFlags);
            long intervalMs = Math.max(1L, intervalHours) * 3600000L;
            am.setInexactRepeating(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + intervalMs, intervalMs, pi);
        } catch (Throwable ignored) {}
    }
}
