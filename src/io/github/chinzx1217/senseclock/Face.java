package io.github.chinzx1217.senseclock;

import android.app.ActivityManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Camera;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

import org.json.JSONObject;

import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** The flip clock, drawn from the original pictures laid out as in the original widget (452 x 306 of its
 *  units): the dark panel at (0, 34), the two cards at (22, 5) and (233, 5), the weather's picture 143
 *  wide at (149, 160), the date under the minutes. The same drawing is used by the home screen widget
 *  (as a bitmap) and by the app's own clock. */
final class Face {
    private Face() {}

    static final float UW = 452, UH = 306, SPLIT = 0.463f;

    private static final java.util.HashMap<String, Bitmap> CACHE = new java.util.HashMap<>();
    private static long held;
    private static int sample;

    /** one of the pictures in assets/htc (without "htc_" and ".png"); the big ones at half size on a
     *  device with little memory (an HTC HD2 gives an app 24 … 32 MB) */
    static Bitmap art(Context c, String name) {
        synchronized (CACHE) {
            Bitmap b = CACHE.get(name);
            if (b != null) return b;
        }
        if (sample == 0) {
            ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
            sample = am != null && am.getMemoryClass() <= 64 ? 2 : 1;
        }
        Bitmap b = null;
        InputStream in = null;
        try {
            in = c.getAssets().open("htc/htc_" + name + ".png");
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = name.matches("(cloud|bolt|w\\d|panel|card|smear|wiper|flare|leaf).*") ? sample : 1;
            b = BitmapFactory.decodeStream(in, null, o);
        } catch (Throwable e) {
            b = null;
        } finally {
            if (in != null) try { in.close(); } catch (Exception ignored) {}
        }
        if (b == null) return null;
        synchronized (CACHE) {
            long size = (long) b.getWidth() * b.getHeight() * 4;
            if (held + size > (sample == 2 ? 10 : 40) * 1024L * 1024L) { CACHE.clear(); held = 0; }   // (those in use stay alive where they are used)
            CACHE.put(name, b);
            held += size;
        }
        return b;
    }

    private static final Paint P = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private static final Paint TEXT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint LINE = new Paint();
    private static final Camera CAM = new Camera();
    private static final Matrix M = new Matrix();
    private static final RectF R = new RectF();

    private static void pic(Canvas c, Context x, String name, float l, float t, float w, float h) {
        Bitmap b = art(x, name);
        if (b == null) return;
        R.set(l, t, l + w, t + h);
        c.drawBitmap(b, null, R, P);
    }

    static String hours(Context c, Calendar n) {
        if (W.h24(c)) return String.format(Locale.US, "%02d", n.get(Calendar.HOUR_OF_DAY));
        int h = n.get(Calendar.HOUR);
        return String.valueOf(h == 0 ? 12 : h);
    }

    static String minutes(Calendar n) { return String.format(Locale.US, "%02d", n.get(Calendar.MINUTE)); }

    /** a whole card (197 x 216 units at k per unit) with its digits; one digit alone stands in the middle */
    private static void card(Canvas c, Context x, float l, float t, float k, String text, String half, float lead) {
        float mid = Math.round(216 * k * SPLIT);
        pic(c, x, "card", l, t, 197 * k, 216 * k);
        pic(c, x, "tabup", l + 13 * k, t + 17 * k, 173 * k, mid - 17 * k);
        pic(c, x, "tabdown", l + 13 * k, t + mid, 173 * k, 193 * k - mid);
        int n = Math.min(text.length(), 2);
        float x0 = n >= 2 ? lead : 61;
        for (int i = 0; i < n; i++) {
            char ch = text.charAt(i);
            if (ch < '0' || ch > '9') continue;
            pic(c, x, "d" + ch, l + (x0 + i * 80) * k, t + 38 * k, 75 * k, 129 * k);
        }
        if (half != null) pic(c, x, half, l + 23 * k, t + 149 * k, 35.2f * k, 17.6f * k);
        float th = Math.max(1, k * 0.5f);
        LINE.setColor(0xE66B6B6B);
        c.drawRect(l + 13 * k, t + mid - th, l + 184 * k, t + mid, LINE);
        LINE.setColor(0xBFFFFFFF);
        c.drawRect(l + 13 * k, t + mid, l + 184 * k, t + mid + th, LINE);
    }

    /** a card on its way from `old` to `now` (p: 0 … 1): the old top half falls over, the new bottom half lands */
    private static void flip(Canvas c, Context x, float l, float t, float k, String old, String now, float p,
                             String halfOld, String halfNow, float leadOld, float leadNow) {
        if (old == null || p >= 1 || (old.equals(now) && eq(halfOld, halfNow))) { card(c, x, l, t, k, now, halfNow, leadNow); return; }
        float w = 197 * k, h = 216 * k, mid = t + Math.round(h * SPLIT);
        c.save();
        c.clipRect(l, t, l + w, mid);
        card(c, x, l, t, k, now, halfNow, leadNow);
        c.restore();
        c.save();
        c.clipRect(l, mid, l + w, t + h);
        card(c, x, l, t, k, old, halfOld, leadOld);
        c.restore();
        boolean first = p < 0.5f;
        float f = first ? p * 2 : (p - 0.5f) * 2;
        float deg = first ? -90 * f * f : 90 * (1 - f) * (1 - f);
        CAM.save();
        CAM.setLocation(0, 0, -Math.max(8, h * 4 / 72f));
        CAM.rotateX(deg);
        CAM.getMatrix(M);
        CAM.restore();
        M.preTranslate(-(l + w / 2), -mid);
        M.postTranslate(l + w / 2, mid);
        c.save();
        c.concat(M);
        if (first) { c.clipRect(l, t, l + w, mid); card(c, x, l, t, k, old, halfOld, leadOld); }
        else { c.clipRect(l, mid, l + w, t + h); card(c, x, l, t, k, now, halfNow, leadNow); }
        c.restore();
    }

    private static boolean eq(String a, String b) { return a == null ? b == null : a.equals(b); }

    private static float lead(String hours) { return hours.length() > 1 ? 21 : 15; }

    /** where the weather's picture is, for taps (in the same canvas the clock was drawn in) */
    static RectF iconBox(float width, float height) {
        float k = Math.min(width / UW, height / UH), ox = (width - UW * k) / 2, oy = (height - UH * k) / 2;
        return new RectF(ox + 154.5f * k, oy + 160 * k, ox + 297.5f * k, oy + 303 * k);
    }

    /** the whole clock into width x height (kept whole, in the middle).
     *  before / p: the time it flips from (null: no flip) and how far the flip is; kind: a previewed weather or null */
    static void draw(Canvas c, Context x, float width, float height, Calendar now, Calendar before, float p, String kind) {
        float k = Math.min(width / UW, height / UH), ox = (width - UW * k) / 2, oy = (height - UH * k) / 2;
        pic(c, x, "panel", ox, oy + 34 * k, 452 * k, 272 * k);
        boolean h24 = W.h24(x);
        String h = hours(x, now), m = minutes(now);
        String half = h24 ? null : now.get(Calendar.AM_PM) == Calendar.AM ? "am" : "pm";
        String ho = before == null ? null : hours(x, before), mo = before == null ? null : minutes(before);
        String halfO = before == null || h24 ? null : before.get(Calendar.AM_PM) == Calendar.AM ? "am" : "pm";
        flip(c, x, ox + 22 * k, oy + 5 * k, k, ho, h, p, halfO, half, ho == null ? 0 : lead(ho), lead(h));
        flip(c, x, ox + 233 * k, oy + 5 * k, k, mo, m, p, null, null, 24, 24);

        JSONObject n = W.now(x);
        int icon = kind != null ? W.iconForKind(kind) : n == null ? 0 : n.optInt("icon");
        if (icon > 0) pic(c, x, "w" + icon, ox + 154.5f * k, oy + 160 * k, 143 * k, 143 * k);   // (in the middle between the two cards)

        TEXT.setColor(0xFFFFFFFF);
        TEXT.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        TEXT.setShadowLayer(2 * k, 0, k, 0xAA000000);
        // owner 12-11, after his picture of the HTC's widget: on the left the place and the weather in words,
        // on the right the temperature large with H / L beside it; the date there instead when that is
        // chosen (or while there is no weather)
        boolean words = W.showTemp(x);
        float b1 = oy + 258 * k, b2 = oy + 283 * k;
        if (words) {
            TEXT.setTextAlign(Paint.Align.LEFT);
            if (!W.hasPlace(x)) fit(c, W.t("点一下设城市", "Tap to set a city"), ox + 14 * k, b1, 128 * k, 17 * k);
            else {
                fit(c, W.city(x), ox + 14 * k, b1, 128 * k, 17 * k);
                if (n != null) fit(c, W.words(n.optInt("code")), ox + 14 * k, b2, 128 * k, 17 * k);
            }
        }
        if (!words || n == null || W.p(x).getBoolean("dateRight", false)) {
            String date = new SimpleDateFormat(W.zh() ? "yyyy/MM/dd EEEE" : "EEE, d MMM yyyy", Locale.getDefault()).format(new Date(now.getTimeInMillis()));
            TEXT.setTextAlign(Paint.Align.RIGHT);
            fit(c, date, ox + 438 * k, oy + 271 * k, 138 * k, 17 * k);
        } else {
            boolean range = n.has("hi") && n.has("lo");
            TEXT.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
            TEXT.setTextAlign(Paint.Align.RIGHT);
            fit(c, W.deg(x, n.optDouble("temp", 0)), ox + (range ? 378 : 438) * k, b2, 78 * k, 42 * k);
            TEXT.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            if (range) {
                TEXT.setTextAlign(Paint.Align.LEFT);
                fit(c, "H:", ox + 386 * k, b1, 20 * k, 14 * k);
                fit(c, "L:", ox + 386 * k, b2, 20 * k, 14 * k);
                TEXT.setTextAlign(Paint.Align.RIGHT);
                fit(c, W.deg(x, n.optDouble("hi", 0)), ox + 442 * k, b1, 34 * k, 14 * k);
                fit(c, W.deg(x, n.optDouble("lo", 0)), ox + 442 * k, b2, 34 * k, 14 * k);
            }
        }
    }

    private static void fit(Canvas c, String s, float x, float y, float max, float size) {
        TEXT.setTextSize(size);
        float w = TEXT.measureText(s);
        if (w > max) TEXT.setTextSize(Math.max(size * 0.5f, size * max / w));
        c.drawText(s, x, y, TEXT);
    }

    /** how wide the widget's picture is drawn: the screen's width at most (an old Android hands pictures to
     *  the launcher through a 1 MB pipe; and a smaller picture costs less every minute) */
    static int widgetWidth(Context c) {
        android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
        int w = Math.min(dm.widthPixels, dm.heightPixels), cap = android.os.Build.VERSION.SDK_INT < 21 ? 480 : 904;
        return Math.max(240, Math.min(cap, w));
    }

    static Bitmap bitmap(Context x, int w, Calendar now, Calendar before, float p, String kind) {
        int h = Math.round(w * UH / UW);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        draw(new Canvas(b), x, w, h, now, before, p, kind);
        return b;
    }
}
