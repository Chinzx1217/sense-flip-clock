package io.github.chinzx1217.senseclock;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.widget.RemoteViews;

import org.json.JSONObject;

import java.util.Calendar;

/** The clock on the home screen. A widget is a picture the launcher shows, so the clock is drawn here and
 *  handed over; at each new minute a few in-between pictures are handed over quickly, which is the flip.
 *  An alarm at every full minute (not waking the device: with the screen off nothing is drawn) keeps it
 *  going; the weather is asked for every half hour on the same alarm. */
public class ClockWidget extends AppWidgetProvider {
    static final String TICK = "io.github.chinzx1217.senseclock.TICK";

    private static int[] ids(Context c) {
        return AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c, ClockWidget.class));
    }

    private static PendingIntent tick(Context c) {
        return PendingIntent.getBroadcast(c, 1, new Intent(c, ClockWidget.class).setAction(TICK).addFlags(Intent.FLAG_RECEIVER_FOREGROUND),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void schedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        if (ids(c).length == 0) { am.cancel(tick(c)); Heal.cancel(c); return; }
        long now = System.currentTimeMillis(), at = now - now % 60000 + 60000;
        try {
            if (Build.VERSION.SDK_INT < 19) am.set(AlarmManager.RTC, at, tick(c));   // (exact there)
            else if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) am.setWindow(AlarmManager.RTC, at, 3000, tick(c));
            else am.setExact(AlarmManager.RTC, at, tick(c));
        } catch (Exception e) {
            am.set(AlarmManager.RTC, at, tick(c));
        }
    }

    private static void push(Context c, Calendar now, Calendar before, float p, int width) {
        int[] all = ids(c);
        if (all.length == 0) return;
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        v.setImageViewBitmap(R.id.face, Face.bitmap(c, width, now, before, p, null));
        int f = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        v.setOnClickPendingIntent(R.id.face, PendingIntent.getActivity(c, 2, new Intent(c, MainActivity.class), f));
        v.setOnClickPendingIntent(R.id.icon, PendingIntent.getActivity(c, 3, new Intent(c, PlayActivity.class), f));
        try { AppWidgetManager.getInstance(c).updateAppWidget(all, v); } catch (Exception ignored) {}
    }

    /** the widget as it is now, without a flip */
    static void redraw(Context c) {
        Calendar now = Calendar.getInstance();
        push(c, now, null, 1, Face.widgetWidth(c));
        W.save(W.p(c).edit().putLong("shown", now.getTimeInMillis() / 60000));
    }

    /** owner 12-12 (the time stopped): the minute chain tied again, and the right time put on at once when the
     *  widget shows another minute. Cheap: called by the 15-minute job, the screen coming on, the home screen */
    static void heal(Context c) {
        if (ids(c).length == 0) return;
        schedule(c);
        Heal.ensure(c);
        long minute = System.currentTimeMillis() / 60000;
        if (W.p(c).getLong("shown", 0) != minute) redraw(c);
        W.kick(c);   // (and the weather, when it is old)
    }

    /** new weather came: the picture again, and the switch "play once when the weather is updated" (on the
     *  home screen, screen on) */
    static void fresh(Context c) {
        redraw(c);
        try {
            PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
            boolean on = pm == null || (Build.VERSION.SDK_INT >= 20 ? pm.isInteractive() : pm.isScreenOn());
            JSONObject w = W.now(c);
            if (on && w != null && W.p(c).getBoolean("onUpdate", false) && Overlay.allowed(c) && Overlay.homeInFront(c)) {
                W.save(W.p(c).edit().putLong("played", System.currentTimeMillis() / 60000));
                Overlay.play(c, w.optString("kind", "clouds"), null);
            }
        } catch (Throwable ignored) {}
    }

    /** owner 12-11: back on the home screen the time flips once too, both cards, as on the HTC */
    static void flip(final Context c) {
        if (ids(c).length == 0) return;
        final Handler h = new Handler(Looper.getMainLooper());
        final Calendar now = Calendar.getInstance(), before = Calendar.getInstance();
        before.setTimeInMillis(now.getTimeInMillis() - 61 * 60000L);   // (an hour and a minute back: both cards turn)
        final float[] steps = {0.1f, 0.2f, 0.3f, 0.4f, 0.5f, 0.6f, 0.7f, 0.8f, 0.9f};
        for (int k = 0; k < steps.length; k++) {
            final float p = steps[k];
            h.postDelayed(() -> push(c, now, before, p, Face.widgetWidth(c) * 2 / 3), 150 + k * 50L);
        }
        h.postDelayed(() -> redraw(c), 150 + steps.length * 50L);
    }

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        redraw(c);
        schedule(c);
        Heal.ensure(c);
    }

    @Override public void onEnabled(Context c) { schedule(c); Heal.ensure(c); }
    @Override public void onDisabled(Context c) { schedule(c); }

    @Override public void onReceive(final Context c, Intent i) {
        HomeWatch.sync(c);
        String a = i.getAction();
        if (!TICK.equals(a)) {
            super.onReceive(c, i);
            if (Intent.ACTION_BOOT_COMPLETED.equals(a) || Intent.ACTION_TIME_CHANGED.equals(a) || Intent.ACTION_TIMEZONE_CHANGED.equals(a)
                    || Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) {
                if (ids(c).length > 0) redraw(c);
                schedule(c);
                Heal.ensure(c);
                W.kick(c);
            } else if (Intent.ACTION_USER_PRESENT.equals(a)) {
                heal(c);   // (unlocked; only Androids before 8 tell a widget this)
            }
            return;
        }
        schedule(c);
        if (ids(c).length == 0) return;
        PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
        final boolean on = pm == null || (Build.VERSION.SDK_INT >= 20 ? pm.isInteractive() : pm.isScreenOn());
        final Calendar now = Calendar.getInstance();
        long minute = now.getTimeInMillis() / 60000, shown = W.p(c).getLong("shown", 0);
        final Object res = Build.VERSION.SDK_INT >= 11 ? Modern.hold(this) : null;   // (so the work may go on after this returns)
        final Handler h = new Handler(Looper.getMainLooper());
        final int[] open = {1};
        final Runnable close = () -> { if (--open[0] == 0 && res != null) Modern.release(res); };

        // the weather, every half hour (and the picture again when it came). A receiver has about ten seconds:
        // the try here is short and this receiver is let go after 8.5 s whatever happens; when it did not
        // work, the system's job (Android 5+) takes over, which has the time for every source
        if (W.due(c)) {
            open[0]++;
            final boolean[] let = {false};
            final Runnable go = () -> { if (!let[0]) { let[0] = true; close.run(); } };
            h.postDelayed(go, 8500);
            new Thread(() -> {
                boolean ok = false;
                try { ok = W.refresh(c, W.QUIET, 7000); } catch (Throwable ignored) {}
                final boolean got = ok;
                h.post(() -> {
                    if (got) fresh(c);
                    else if (Build.VERSION.SDK_INT >= 21 && W.lastError(c).length() > 0) Fetch.ask(c);
                    go.run();
                });
            }).start();
        }

        // the animation by itself, every N minutes, when it is allowed over other apps and the screen is on
        int every = W.every(c);
        JSONObject n = W.now(c);
        long lastPlay = W.p(c).getLong("played", 0);
        if (on && every > 0 && n != null && Overlay.allowed(c) && minute - lastPlay >= every && Overlay.homeInFront(c)) {
            W.save(W.p(c).edit().putLong("played", minute));
            open[0]++;
            h.postDelayed(() -> Overlay.play(c, n.optString("kind", "clouds"), null), 700);
            h.postDelayed(close, 6000);   // (a receiver may not be held for long: the animation goes on by itself)
        }

        if (on && minute == shown + 1) {
            // one minute on: the cards flip
            final Calendar before = Calendar.getInstance();
            before.setTimeInMillis(now.getTimeInMillis() - 60000);
            final float[] steps = {0.18f, 0.36f, 0.5f, 0.66f, 0.84f};
            for (int k = 0; k < steps.length; k++) {
                final float p = steps[k];
                h.postDelayed(() -> push(c, now, before, p, Face.widgetWidth(c) * 2 / 3), k * 55L);
            }
            h.postDelayed(() -> { redraw(c); close.run(); }, steps.length * 55L);
        } else {
            if (on || minute != shown) redraw(c);
            close.run();
        }
    }
}
