package io.github.chinzx1217.senseclock;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.os.Process;

import java.util.Set;

/** What only newer Androids have, kept apart so that an old one (2.2 on an HTC HD2) never looks at it. */
final class Modern {
    private Modern() {}

    /** Android 3+: a receiver that goes on working after onReceive */
    static Object hold(android.content.BroadcastReceiver r) { return r.goAsync(); }
    static void release(Object held) { ((android.content.BroadcastReceiver.PendingResult) held).finish(); }

    /** has the owner given "usage access" (to know that another app was opened)? */
    static boolean usageAllowed(Context c) {
        try {
            AppOpsManager ops = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
            return ops != null && ops.checkOpNoThrow("android:get_usage_stats", Process.myUid(), c.getPackageName()) == AppOpsManager.MODE_ALLOWED;
        } catch (Throwable e) { return false; }
    }

    /** the app that came to the front last (looking back three hours), or null */
    static String front(Context c) {
        String last = null;
        try {
            UsageStatsManager usm = (UsageStatsManager) c.getSystemService("usagestats");
            if (usm == null) return null;
            long now = System.currentTimeMillis();
            UsageEvents ev = usm.queryEvents(now - 3 * 3600000L, now + 1000);
            UsageEvents.Event e = new UsageEvents.Event();
            while (ev.hasNextEvent()) {
                ev.getNextEvent(e);
                if (e.getEventType() == 1) last = e.getPackageName();
            }
        } catch (Throwable ignored) {}
        return last;
    }

    /** the app that came to the front last since from[0] (null: none); from[0] moves on past what was read */
    static String scan(Context c, long[] from) {
        String last = null;
        try {
            UsageStatsManager usm = (UsageStatsManager) c.getSystemService("usagestats");
            if (usm == null) return null;
            UsageEvents ev = usm.queryEvents(from[0], System.currentTimeMillis() + 1000);
            UsageEvents.Event e = new UsageEvents.Event();
            while (ev.hasNextEvent()) {
                ev.getNextEvent(e);
                if (e.getEventType() == 1) last = e.getPackageName();
                if (e.getTimeStamp() >= from[0]) from[0] = e.getTimeStamp() + 1;
            }
        } catch (Throwable ignored) {}
        return last;
    }

    /** an app outside `ok` that came to the front since `from`, or null */
    static String opened(Context c, long from, Set<String> ok) {
        try {
            UsageStatsManager usm = (UsageStatsManager) c.getSystemService("usagestats");
            if (usm == null) return null;
            UsageEvents ev = usm.queryEvents(from, System.currentTimeMillis() + 1000);
            UsageEvents.Event e = new UsageEvents.Event();
            while (ev.hasNextEvent()) {
                ev.getNextEvent(e);
                if (e.getEventType() == 1 && !ok.contains(e.getPackageName())) return e.getPackageName();   // (1: moved to the front)
            }
        } catch (Throwable ignored) {}
        return null;
    }
}
