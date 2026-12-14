package com.cortex.cortexteamedit5518;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Build;

public class NotifyReceiver extends BroadcastReceiver {
    public static final String CHANNEL_ID = "cx_notify_default_hi_v";
    public static final String DEFAULT_COLOR = "#10b981";

    @Override
    public void onReceive(Context ctx, Intent intent) {
        String title = intent.getStringExtra("title");
        String body = intent.getStringExtra("body");
        String style = intent.getStringExtra("style");
        String colorHex = intent.getStringExtra("color");
        if (title == null || title.isEmpty()) title = ctx.getString(R.string.app_name);
        if (body == null) body = "";
        showRich(ctx, title, body, style != null ? style : "standard", colorHex != null ? colorHex : DEFAULT_COLOR);
    }

    public static void showNow(Context ctx, String title, String body) {
        showRich(ctx, title, body, "standard", DEFAULT_COLOR);
    }

    public static void showRich(Context ctx, String title, String body, String style, String colorHex) {
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            Uri soundUri = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION);
            String chId = "urgent".equals(style) ? (CHANNEL_ID + "_urg") : CHANNEL_ID;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                int imp = ("urgent".equals(style) || true)
                    ? NotificationManager.IMPORTANCE_HIGH
                    : NotificationManager.IMPORTANCE_DEFAULT;
                NotificationChannel ch = new NotificationChannel(chId, ctx.getString(R.string.app_name), imp);
                ch.enableVibration(true);
                if (soundUri == null) {
                    ch.setSound(null, null);
                } else {
                    AudioAttributes aa = new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build();
                    ch.setSound(soundUri, aa);
                }
                nm.createNotificationChannel(ch);
            }
            Intent launch = new Intent(ctx, MainActivity.class);
            launch.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            int pFlags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
            PendingIntent pi = PendingIntent.getActivity(ctx, 0, launch, pFlags);

            Notification.Builder b = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                ? new Notification.Builder(ctx, chId)
                : new Notification.Builder(ctx);
            b.setContentTitle(title)
             .setContentText(body)
             .setSmallIcon(R.mipmap.ic_launcher)
             .setContentIntent(pi)
             .setAutoCancel(true);

            try {
                int c = Color.parseColor((colorHex != null && colorHex.startsWith("#")) ? colorHex : DEFAULT_COLOR);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) b.setColor(c);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && "urgent".equals(style)) b.setColorized(true);
            } catch (Throwable ignored) {}

            try {
                int customId = ctx.getResources().getIdentifier("ic_notify_custom", "drawable", ctx.getPackageName());
                Bitmap large = BitmapFactory.decodeResource(ctx.getResources(), customId != 0 ? customId : R.mipmap.ic_launcher);
                if (large != null) b.setLargeIcon(large);
            } catch (Throwable ignored) {}

            if ("bigtext".equals(style) || "urgent".equals(style)) {
                b.setStyle(new Notification.BigTextStyle().bigText(body));
            } else if ("inbox".equals(style)) {
                Notification.InboxStyle inbox = new Notification.InboxStyle();
                String[] lines = body.replace("\r", "").replace("|", "\n").split("\n");
                for (String ln : lines) {
                    String t = ln.trim();
                    if (!t.isEmpty()) inbox.addLine("• " + t);
                }
                b.setStyle(inbox);
            }

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O && soundUri != null) {
                b.setSound(soundUri);
            }
            nm.notify((int) (System.currentTimeMillis() & 0x7FFFFFFF), b.build());
        } catch (Throwable ignored) {}
    }
}
