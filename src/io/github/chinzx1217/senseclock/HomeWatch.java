package io.github.chinzx1217.senseclock;

import android.app.ActivityManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

import org.json.JSONObject;

import java.util.HashSet;

/** The switch "play once when back on the home screen", without an accessibility service (owner 12-11: a
 *  phone's Play Protect refused the APK that had one). While the screen is on it asks, about once a second,
 *  which app came to the front: Android 5+ from the usage events ("usage access", given by hand), before
 *  that from the task list. Screen off: it does nothing at all. Runs only while the switch is on. */
public class HomeWatch extends Service {
    static volatile boolean on;

    private final Handler h = new Handler(Looper.getMainLooper());
    private final HashSet<String> homes = new HashSet<>();
    private final long[] from = {0};
    private String other, top;
    private long played;
    private boolean screen = true;

    /** starts or stops it to fit the switch (called from the settings and from the widget's minute tick) */
    static void sync(Context c) {
        boolean want = W.p(c).getBoolean("onHome", false) && !Watcher.on;
        if (want == on) return;
        Intent i = new Intent(c, HomeWatch.class);
        try {
            if (!want) c.stopService(i);
            else if (Build.VERSION.SDK_INT >= 26) Fg.startService(c, i);
            else c.startService(i);
        } catch (Throwable ignored) {}
    }

    private final BroadcastReceiver power = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            screen = Intent.ACTION_SCREEN_ON.equals(i.getAction());
            if (screen) ClockWidget.heal(c);   // (the screen on: the right time at once)
            h.removeCallbacks(poll);
            if (screen) h.postDelayed(poll, 500);
        }
    };

    private final Runnable poll = new Runnable() {
        @SuppressWarnings("deprecation")
        @Override public void run() {
            if (!W.p(HomeWatch.this).getBoolean("onHome", false) || Watcher.on) { stopSelf(); return; }
            if (!screen) return;
            long next = 800;
            try {
                if (Build.VERSION.SDK_INT >= 21) {
                    if (!Modern.usageAllowed(HomeWatch.this)) next = 5000;
                    else seen(Modern.scan(HomeWatch.this, from));
                } else {
                    ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
                    String p = am.getRunningTasks(1).get(0).topActivity.getPackageName();
                    if (!p.equals(top)) { top = p; seen(p); }
                }
            } catch (Throwable ignored) {}
            h.postDelayed(this, next);
        }
    };

    /** `pkg` came to the front */
    private void seen(String pkg) {
        if (pkg == null || pkg.equals(getPackageName())) return;
        if (!homes.contains(pkg)) { other = pkg; return; }
        if (other == null) return;
        other = null;
        ClockWidget.flip(this);
        long now = System.currentTimeMillis();
        if (now - played < 8000 || !Overlay.allowed(this)) return;
        JSONObject n = W.now(this);
        if (n == null) return;
        played = now;
        W.save(W.p(this).edit().putLong("played", now / 60000));
        Overlay.play(this, n.optString("kind", "clouds"), null);
    }

    @SuppressWarnings("deprecation")
    @Override public void onCreate() {
        super.onCreate();
        on = true;
        if (Build.VERSION.SDK_INT >= 26) {
            try { Fg.show(this); } catch (Throwable e) { stopSelf(); return; }
        }
        try {
            for (ResolveInfo r : getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0))
                homes.add(r.activityInfo.packageName);
        } catch (Exception ignored) {}
        from[0] = System.currentTimeMillis() - 3 * 3600000L;
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_SCREEN_OFF);
        registerReceiver(power, f);
        try { screen = ((PowerManager) getSystemService(Context.POWER_SERVICE)).isScreenOn(); } catch (Throwable ignored) {}
        h.postDelayed(poll, 500);
    }

    @Override public int onStartCommand(Intent i, int flags, int id) { return START_STICKY; }

    @Override public void onDestroy() {
        on = false;
        h.removeCallbacks(poll);
        try { unregisterReceiver(power); } catch (Exception ignored) {}
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent i) { return null; }
}
