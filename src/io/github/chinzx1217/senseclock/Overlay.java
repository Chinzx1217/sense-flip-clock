package io.github.chinzx1217.senseclock;

import android.content.Context;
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

    static boolean allowed(Context c) { return Settings.canDrawOverlays(c); }

    /** plays `kind`; a second one while the first plays takes its place. then: when it is over (may be null) */
    static boolean play(Context ctx, String kind, final Runnable then) {
        final Context c = ctx.getApplicationContext();
        if (!allowed(c)) { if (then != null) then.run(); return false; }
        final WindowManager wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
        if (showing != null) showing.dismiss();
        Show s = new Show(c, kind, Math.min(W.length(c), 8), done -> {
            try { wm.removeViewImmediate(done); } catch (Exception ignored) {}
            if (showing == done) showing = null;
            if (then != null) then.run();
        });
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, -1,
                Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        if (Build.VERSION.SDK_INT >= 31) lp.alpha = 0.8f;
        if (Build.VERSION.SDK_INT >= 28) lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        try {
            wm.addView(s, lp);
            showing = s;
            return true;
        } catch (Exception e) {
            if (then != null) then.run();
            return false;
        }
    }
}
