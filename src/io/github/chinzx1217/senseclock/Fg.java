package io.github.chinzx1217.senseclock;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** Android 8+ only (kept apart like Modern): a service that keeps running there has to show a notice. */
final class Fg {
    private Fg() {}

    static void startService(Context c, Intent i) { c.startForegroundService(i); }

    static void show(Service s) {
        NotificationManager nm = (NotificationManager) s.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("home", W.t("回到桌面时播动画", "Animation when back on the home screen"), NotificationManager.IMPORTANCE_MIN));
        Notification n = new Notification.Builder(s, "home")
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle(W.t("Sense 翻页时钟", "Sense Flip Clock"))
                .setContentText(W.t("回到桌面时播一次天气动画（可在 app 里关）", "Plays the weather animation when you are back on the home screen (switch in the app)"))
                .setContentIntent(PendingIntent.getActivity(s, 2, new Intent(s, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                .build();
        if (Build.VERSION.SDK_INT >= 34) s.startForeground(7, n, 1 << 30);   // (special use)
        else s.startForeground(7, n);
    }
}
