package io.github.chinzx1217.senseclock;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.view.accessibility.AccessibilityEvent;

import org.json.JSONObject;

import java.util.HashSet;

/** Optional (the owner turns it on in the system's accessibility settings): Android tells this service
 *  which screen came to the front, the moment it happens and without any polling. Used for two things only:
 *    - back on the home screen from an app: the weather's animation plays once, as on the original HTC
 *    - another app is opened while the animation plays: it fades away at once
 *  It asks for window changes only; it cannot and does not read what is on the screen. */
public class Watcher extends AccessibilityService {
    static volatile boolean on;          // the service is running
    static volatile boolean home = true; // the home screen is in front (as far as it has seen)

    private final HashSet<String> homes = new HashSet<>();
    private String other;                // the app that was in front before the home screen
    private long played;

    @Override protected void onServiceConnected() {
        AccessibilityServiceInfo i = new AccessibilityServiceInfo();
        i.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
        i.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC;
        i.notificationTimeout = 100;
        setServiceInfo(i);
        homes.clear();
        try {
            for (ResolveInfo r : getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0))
                homes.add(r.activityInfo.packageName);
        } catch (Exception ignored) {}
        on = true;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e == null || e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        CharSequence p = e.getPackageName(), c = e.getClassName();
        if (p == null || c == null) return;
        String pkg = p.toString(), cls = c.toString();
        if (pkg.equals(getPackageName()) && cls.endsWith("PlayActivity")) return;
        // (only real screens count: not the keyboard, a dialog, the notification shade …)
        try { getPackageManager().getActivityInfo(new ComponentName(pkg, cls), 0); } catch (Exception x) { return; }
        if (!homes.contains(pkg)) {
            home = false;
            other = pkg;
            Overlay.dismissNow();
            return;
        }
        home = true;
        ClockWidget.heal(this);   // (back on the home screen: the right time at once)
        String from = other;
        other = null;
        long now = System.currentTimeMillis();
        if (from == null || !W.p(this).getBoolean("onHome", false)) return;
        ClockWidget.flip(this);
        if (now - played < 8000 || !Overlay.allowed(this)) return;
        JSONObject n = W.now(this);
        if (n == null) return;
        played = now;
        W.save(W.p(this).edit().putLong("played", now / 60000));
        Overlay.play(this, n.optString("kind", "clouds"), null);
    }

    @Override public void onInterrupt() {}

    @Override public boolean onUnbind(Intent i) { on = false; return super.onUnbind(i); }
    @Override public void onDestroy() { on = false; super.onDestroy(); }
}
