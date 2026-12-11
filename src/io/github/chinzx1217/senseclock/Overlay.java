package io.github.chinzx1217.senseclock;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.graphics.PixelFormat;
import android.os.Build;
import android.provider.Settings;
import android.view.WindowManager;

/** The weather's animation over whatever is on the screen (the home screen with the widget): a window above
 *  the other apps that never takes a touch. Needs "display over other apps", given once by the owner.
 *  From Android 12 a window like this lets touches through only when it is at most 80 % opaque. */
final class Overlay {
    private Overlay() {}

    private static Show showing;
    private static View probe;
    private static final Handler H = new Handler(Looper.getMainLooper());

    /** (before Android 6 the permission comes with the installation) */
    static boolean allowed(Context c) { return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(c); }

    /** can it be known which app is in front? (before Android 5: always; later: with "usage access") */
    static boolean knowsFront(Context c) { return Watcher.on || Build.VERSION.SDK_INT < 21 || Modern.usageAllowed(c); }

    private static java.util.HashSet<String> homes(Context c) {
        java.util.HashSet<String> ok = new java.util.HashSet<>();
        ok.add(c.getPackageName());
        try {
            for (ResolveInfo r : c.getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0))
                ok.add(r.activityInfo.packageName);
        } catch (Exception ignored) {}
        return ok;
    }

    /** for the animations that start by themselves: is the home screen in front? (not known: yes) */
    @SuppressWarnings("deprecation")
    static boolean homeInFront(Context c) {
        if (Watcher.on) return Watcher.home;
        try {
            if (Build.VERSION.SDK_INT >= 21) {
                if (!Modern.usageAllowed(c)) return true;
                String p = Modern.front(c);
                return p == null || homes(c).contains(p);
            }
            ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
            return homes(c).contains(am.getRunningTasks(1).get(0).topActivity.getPackageName());
        } catch (Exception e) { return true; }
    }

    /** another app was opened (Watcher saw it) */
    static void dismissNow() { if (showing != null) showing.dismiss(); }

    private static int type() {
        return Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE;
    }

    private static void unprobe(WindowManager wm) {
        if (probe == null) return;
        try { wm.removeViewImmediate(probe); } catch (Exception ignored) {}
        probe = null;
    }

    /** owner 12-11: when another app is opened the animation fades away at once (it is for the home screen).
     *  Where the app in front can be known, that is looked at twice a second while it plays; where it
     *  cannot (no "usage access"), the first touch on the screen ends it instead. */
    @SuppressWarnings("deprecation")
    private static void watch(final Context c, final WindowManager wm, final Show s) {
        final long from = System.currentTimeMillis() + 600;
        if (Watcher.on) return;   // (it is told the moment another app opens)
        if (knowsFront(c)) {
            final java.util.HashSet<String> ok = homes(c);
            H.postDelayed(new Runnable() {
                @Override public void run() {
                    if (showing != s) return;
                    String p = null;
                    if (Build.VERSION.SDK_INT >= 21) p = Modern.opened(c, from, ok);
                    else try {
                        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
                        String top = am.getRunningTasks(1).get(0).topActivity.getPackageName();
                        if (!ok.contains(top)) p = top;
                    } catch (Exception ignored) {}
                    if (p != null) { s.dismiss(); return; }
                    H.postDelayed(this, 500);
                }
            }, 800);
            return;
        }
        // a dot of a window that hears "a touch somewhere else"
        View v = new View(c);
        v.setOnTouchListener((x, e) -> {
            if (e.getAction() == MotionEvent.ACTION_OUTSIDE && System.currentTimeMillis() > from && showing == s) s.dismiss();
            return false;
        });
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(1, 1, type(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH, PixelFormat.TRANSLUCENT);
        lp.gravity = android.view.Gravity.TOP | android.view.Gravity.LEFT;
        try { unprobe(wm); wm.addView(v, lp); probe = v; } catch (Exception ignored) {}
    }

    /** plays `kind`; a second one while the first plays takes its place. then: when it is over (may be null) */
    static boolean play(Context ctx, String kind, final Runnable then) {
        final Context c = ctx.getApplicationContext();
        if (!allowed(c)) { if (then != null) then.run(); return false; }
        final WindowManager wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
        if (showing != null) showing.dismiss();
        Show s = new Show(c, kind, Math.min(W.length(c), 8), done -> {
            try { wm.removeViewImmediate(done); } catch (Exception ignored) {}
            if (showing == done) { showing = null; unprobe(wm); }
            if (then != null) then.run();
        });
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, -1,
                type(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        if (Build.VERSION.SDK_INT >= 31) lp.alpha = 0.8f;
        if (Build.VERSION.SDK_INT >= 28) lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        try {
            wm.addView(s, lp);
            showing = s;
            watch(c, wm, s);
            return true;
        } catch (Exception e) {
            if (then != null) then.run();
            return false;
        }
    }
}
