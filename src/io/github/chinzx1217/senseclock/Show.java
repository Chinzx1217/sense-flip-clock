package io.github.chinzx1217.senseclock;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;

import java.util.ArrayList;
import java.util.Random;

/** A weather's animation over the whole screen: sunlight, the night's stars and moonlight, clouds, rain with
 *  drops on the glass and the wiper that clears them, lightning under storm clouds, snow, frost, wind
 *  with leaves. It never takes a touch (the view is not clickable; in the overlay its window is not
 *  touchable), plays for `len` seconds, fades away and tells `done`. */
final class Show extends View {
    interface Done { void done(Show s); }

    private abstract static class Sp {
        boolean dead;
        abstract void draw(Canvas c, float t, float dt, boolean making);
    }

    private static final class Tick {
        float period, next;
        Runnable work;
    }

    private final String kind;
    private final float len;
    private final Done done;
    @SuppressWarnings("unchecked")
    private final ArrayList<Sp>[] layers = new ArrayList[8];
    private final ArrayList<Tick> ticks = new ArrayList<>();
    private final Random rnd = new Random();
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private float W, H, u, q, now;
    private float ga = 1;                                   // the whole show's alpha where a view has none (before Android 3)
    private final boolean lite = Build.VERSION.SDK_INT < 14;   // an old phone draws without the graphics chip: fewer pieces
    private long t0, last;
    private boolean built, started, finished;
    private float quitAt = -1;
    private Glass glass;

    Show(Context c, String kind, float len, Done done) {
        super(c);
        this.kind = kind;
        this.len = len;
        this.done = done;
        for (int i = 0; i < layers.length; i++) layers[i] = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 11) setAlpha(0.01f);   // (not 0: a fully transparent view is never drawn, so it would never start)
    }

    /** another one takes its place: gone in under half a second */
    void dismiss() { if (quitAt < 0) quitAt = now; }

    private float r() { return rnd.nextFloat(); }
    private Bitmap art(String name) { return Face.art(getContext(), name); }
    private void add(int z, Sp s) { layers[z].add(s); }

    private void every(float period, float first, Runnable work) {
        Tick k = new Tick();
        k.period = period;
        k.next = first;
        k.work = work;
        ticks.add(k);
    }

    private static float pulse(float t, float period, float lo, float hi) {
        float ph = (t / period) % 2f, f = ph < 1 ? ph : 2 - ph;
        return lo + (hi - lo) * f;
    }

    private static float ease(float f) { return f * f * (3 - 2 * f); }

    /** linear through (times, values) */
    private static float kf(float x, float[] times, float[] v) {
        if (x <= times[0]) return v[0];
        for (int i = 1; i < times.length; i++)
            if (x <= times[i]) {
                float d = times[i] - times[i - 1];
                return d <= 0 ? v[i] : v[i - 1] + (v[i] - v[i - 1]) * (x - times[i - 1]) / d;
            }
        return v[v.length - 1];
    }

    private static int argb(float a, float r, float g, float b) {
        return (Math.round(a * 255) << 24) | (Math.round(r * 255) << 16) | (Math.round(g * 255) << 8) | Math.round(b * 255);
    }

    private void img(Canvas c, Bitmap b, float cx, float cy, float w, float h, float alpha, float deg, float sx, float sy) {
        alpha *= ga;
        if (b == null || alpha <= 0.004f) return;
        paint.setShader(null);
        paint.setXfermode(null);
        paint.setAlpha(Math.round(255 * Math.min(1, alpha)));
        box.set(-w / 2, -h / 2, w / 2, h / 2);
        c.save();
        c.translate(cx, cy);
        if (deg != 0) c.rotate(deg);
        if (sx != 1 || sy != 1) c.scale(sx, sy);
        c.drawBitmap(b, null, box, paint);
        c.restore();
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        if (built || w <= 0 || h <= 0) return;
        built = true;
        W = w; H = h;
        u = Math.min(W, H);
        q = u / 560f;
        build();
    }

    @Override protected void onDraw(Canvas c) {
        if (!built || finished) return;
        long ms = SystemClock.uptimeMillis();
        if (!started) { started = true; t0 = ms; last = ms; }
        float t = (ms - t0) / 1000f, dt = Math.min(0.05f, (ms - last) / 1000f);
        last = ms;
        now = t;
        boolean making = t < len && quitAt < 0;
        float a = Math.min(1, t / 0.5f);
        if (quitAt >= 0) a *= Math.max(0, 1 - (t - quitAt) / 0.45f);
        else if (t > len) a *= Math.max(0, 1 - (t - len));
        if (a <= 0 && t > 0.5f) {
            finished = true;
            if (done != null) new Handler(Looper.getMainLooper()).post(() -> done.done(this));
            return;
        }
        if (Build.VERSION.SDK_INT >= 11) setAlpha(Math.max(0.01f, a)); else ga = a;
        if (making) for (Tick k : ticks) while (t >= k.next) { k.next += k.period; k.work.run(); }
        for (ArrayList<Sp> l : layers) {
            for (int i = 0; i < l.size(); i++) {
                Sp s = l.get(i);
                s.draw(c, t, dt, making);
                if (s.dead) l.remove(i--);
            }
        }
        if (Build.VERSION.SDK_INT >= 16) postInvalidateOnAnimation(); else invalidate();
    }

    // ------------------------------------------------------------------------------- the weathers
    private void build() {
        boolean wet = kind.equals("showers") || kind.equals("thundershowers") || kind.equals("thunderstorms");
        if (wet) tint(argb(kind.equals("showers") ? 0.25f : 0.4f, 0.03f, 0.05f, 0.1f));
        switch (kind) {
            case "sunny": sunny(); break;
            case "moon": moon(false); break;
            case "moonclouds": moon(true); break;
            case "showers":
                rain(14);
                drops(0.045f, 110);
                wiper(4.4f, 2.4f);
                break;
            case "thundershowers":
            case "thunderstorms": {
                boolean heavy = kind.equals("thunderstorms");
                storm(heavy ? 1.4f : 2.3f, heavy);
                rain(heavy ? 26 : 17);
                drops(heavy ? 0.03f : 0.04f, heavy ? 150 : 120);
                wiper(heavy ? 3.6f : 4.2f, 2.2f);
                break;
            }
            case "snow":
                frost(true, 1.3f);
                drift("cloud5", u, -u * 0.45f, H * 0.24f, u * 0.75f, len + 1, 0.92f, 0);
                drift("cloud2", u * 0.7f, -u * 0.5f, H * 0.42f, u * 0.55f, len + 1, 0.8f, 0);
                snow(6);
                wiper(Math.max(8, len * 2), len * 0.42f);
                break;
            case "windy": windy(); break;
            case "cold":
                tint(argb(0.12f, 0.7f, 0.86f, 1f));
                frost(true, 1.75f);
                snow(5);
                break;
            default: clouds(); break;
        }
    }

    private void tint(final int color) {
        add(0, new Sp() {
            void draw(Canvas c, float t, float dt, boolean making) {
                c.drawColor(ga >= 1 ? color : (Math.round((color >>> 24) * ga) << 24) | (color & 0xFFFFFF));
            }
        });
    }

    /** a cloud (or any picture) drifting sideways */
    private void drift(String name, final float size, final float x, final float y, final float dx, final float dur, final float alpha, final float fadeIn) {
        final Bitmap b = art(name);
        add(3, new Sp() {
            void draw(Canvas c, float t, float dt, boolean making) {
                float a = fadeIn > 0 ? alpha * Math.min(1, t / fadeIn) : alpha;
                img(c, b, x + dx * Math.min(1, t / dur), y, size, size, a, 0, 1, 1);
            }
        });
    }

    // sunlight from the top corner: a warm glow, slowly turning rays, the flare
    private void sunny() {
        final float ox = W * 0.9f, oy = H * 0.07f, R = Math.max(W, H) * 0.7f;
        final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setShader(new RadialGradient(ox, oy, R, new int[]{argb(0.8f, 1, 0.95f, 0.7f), argb(0.28f, 1, 0.8f, 0.4f), argb(0, 1, 0.7f, 0.3f)},
                new float[]{0, 0.35f, 1}, Shader.TileMode.CLAMP));
        final float RR = R * 1.2f;
        final Paint ray1 = new Paint(Paint.ANTI_ALIAS_FLAG), ray2 = new Paint(Paint.ANTI_ALIAS_FLAG);
        ray1.setShader(new RadialGradient(ox, oy, RR, argb(0.32f, 1, 0.95f, 0.7f), argb(0, 1, 0.9f, 0.6f), Shader.TileMode.CLAMP));
        ray2.setShader(new RadialGradient(ox, oy, RR, argb(0.2f, 1, 0.95f, 0.7f), argb(0, 1, 0.9f, 0.6f), Shader.TileMode.CLAMP));
        final Path[] rays = new Path[18];
        for (int i = 0; i < 18; i++) {
            double a = i * Math.PI / 9 + (i % 3) * 0.05, wd = 0.035 + (i % 4) * 0.012;
            Path p = new Path();
            p.moveTo(ox, oy);
            p.lineTo(ox + (float) Math.cos(a - wd) * RR, oy + (float) Math.sin(a - wd) * RR);
            p.lineTo(ox + (float) Math.cos(a + wd) * RR, oy + (float) Math.sin(a + wd) * RR);
            p.close();
            rays[i] = p;
        }
        final Bitmap flare = art("flare");
        add(3, new Sp() {
            void draw(Canvas c, float t, float dt, boolean making) {
                glow.setAlpha(Math.round(255 * pulse(t, 1.6f, 0.55f, 1)));
                c.drawCircle(ox, oy, R, glow);
                c.save();
                c.rotate(t / 50f * 360f, ox, oy);
                for (int i = 0; i < 18; i++) c.drawPath(rays[i], i % 2 == 1 ? ray2 : ray1);
                c.restore();
                if (flare == null) return;
                float ph = (t / 3.5f) % 2f, f = ease(ph < 1 ? ph : 2 - ph), s = u * 1.7f;
                paint.setShader(null);
                paint.setXfermode(null);
                paint.setAlpha(Math.round(255 * pulse(t, 1.3f, 0.65f, 1)));
                c.save();
                c.translate(ox, oy);
                c.scale(-1, 1);
                c.rotate((float) Math.toDegrees(-0.25 + 0.6 * f));
                box.set(-0.29f * s, -0.30f * s, 0.71f * s, 0.70f * s);
                c.drawBitmap(flare, null, box, paint);
                c.restore();
            }
        });
    }

    // the night: the sky darkens, stars twinkle, moonlight from the top corner, now and then a shooting star;
    // with clouds: they pass slowly
    private void moon(boolean cloudy) {
        tint(argb(0.4f, 0.01f, 0.03f, 0.1f));
        final int n = cloudy ? 18 : 40;
        final float[] sx = new float[n], sy = new float[n], sd = new float[n], sp = new float[n], so = new float[n];
        for (int i = 0; i < n; i++) {
            sx[i] = r() * W; sy[i] = r() * H * 0.75f;
            sd[i] = (1.5f + r() * 2.5f) * Math.max(1, q); sp[i] = 0.6f + r() * 1.2f; so[i] = r();
        }
        final float mx = W * 0.9f, my = H * 0.07f, R = Math.max(W, H) * 0.75f;
        final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
        halo.setShader(new RadialGradient(mx, my, R, new int[]{argb(0.6f, 0.85f, 0.92f, 1), argb(0.2f, 0.65f, 0.8f, 1), argb(0, 0.55f, 0.72f, 1)},
                new float[]{0, 0.3f, 1}, Shader.TileMode.CLAMP));
        final Paint star = new Paint(Paint.ANTI_ALIAS_FLAG);
        star.setColor(0xFFFFFFFF);
        add(1, new Sp() {
            void draw(Canvas c, float t, float dt, boolean making) {
                for (int i = 0; i < n; i++) {
                    star.setAlpha(Math.round(255 * pulse(t + so[i], sp[i], 0.1f, 1)));
                    c.drawCircle(sx[i], sy[i], sd[i] / 2, star);
                }
                halo.setAlpha(Math.round(255 * pulse(t, 2.2f, 0.55f, 1)));
                c.drawCircle(mx, my, R, halo);
            }
        });
        every(2.4f, 2.4f, () -> {
            final float born = now, l = u * 0.22f;
            final float fx = W * (0.1f + 0.6f * r()), fy = H * (0.05f + 0.3f * r()), tx = fx + W * 0.3f, ty = fy + W * 0.14f;
            final float d = (float) Math.hypot(tx - fx, ty - fy), ux = (tx - fx) / d, uy = (ty - fy) / d;
            final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
            line.setColor(0xFFFFFFFF);
            line.setStrokeWidth(Math.max(2, 2 * q));
            line.setStrokeCap(Paint.Cap.ROUND);
            add(2, new Sp() {
                void draw(Canvas c, float t, float dt, boolean making) {
                    float f = (t - born) / 0.7f;
                    if (f >= 1) { dead = true; return; }
                    float a = kf(f, new float[]{0, 0.3f, 1}, new float[]{0, 1, 0});
                    float px = fx + (tx - fx) * f, py = fy + (ty - fy) * f;
                    for (int i = 0; i < 6; i++) {   // (the tail fades away behind it)
                        line.setAlpha(Math.round(255 * a * (1 - i / 6f)));
                        c.drawLine(px - ux * l * i / 6, py - uy * l * i / 6, px - ux * l * (i + 1) / 6, py - uy * l * (i + 1) / 6, line);
                    }
                }
            });
        });
        if (!cloudy) return;
        float cx = W / 2, cy = H * 0.34f;
        drift("cloud1", u * 0.62f, cx - u * 0.42f, cy + u * 0.16f, u * 0.5f, len + 1.2f, 0.94f, 1.4f);
        drift("cloud3", u * 0.5f, cx - u * 0.75f, cy - u * 0.2f, u * 0.55f, len + 1.2f, 0.94f, 1.4f);
        drift("cloud2", u * 0.46f, cx + u * 0.5f, cy + u * 0.3f, u * 0.45f, len + 1.2f, 0.94f, 1.4f);
    }

    // clouds drifting across the whole screen
    private void clouds() {
        float[][] rows = {{5, -0.3f, 0.2f, 1.0f, 0.65f}, {4, 1.3f, 0.36f, 0.85f, -0.6f}, {2, -0.25f, 0.58f, 0.7f, 0.55f},
                {8, 1.25f, 0.78f, 0.9f, -0.5f}, {7, 0.15f, 0.04f, 0.6f, 0.3f}};
        for (float[] r : rows) drift("cloud" + (int) r[0], u * r[3], W * r[1], H * r[2], W * r[4], len + 1.2f, 0.9f, 0);
    }

    // rain: streaks falling over the whole screen, far ones small and faint, near ones long and bright
    private void rain(final float rate0) {
        final float rate = lite ? rate0 * 0.45f : rate0;
        final Bitmap streak = Bitmap.createBitmap(10, 120, Bitmap.Config.ARGB_8888);
        Canvas sc = new Canvas(streak);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, 0, 120, new int[]{argb(0, 0.16f, 0.24f, 0.38f), argb(0.3f, 0.16f, 0.24f, 0.38f), argb(0.42f, 0.16f, 0.24f, 0.38f)},
                new float[]{0, 0.75f, 1}, Shader.TileMode.CLAMP));
        sc.drawRoundRect(new RectF(1.5f, 0, 8.5f, 120), 3.5f, 3.5f, p);
        p.setShader(new LinearGradient(0, 0, 0, 120, new int[]{argb(0, 0.9f, 0.95f, 1), argb(0.75f, 0.9f, 0.95f, 1), 0xFFFFFFFF},
                new float[]{0, 0.75f, 1}, Shader.TileMode.CLAMP));
        sc.drawRoundRect(new RectF(3.2f, 2, 6.8f, 119), 1.8f, 1.8f, p);
        final float slant = 0.12f;
        final ArrayList<float[]> drops = new ArrayList<>();   // x, y, vx, vy, scale, alpha
        final float[] owed = new float[3];
        final Sp s = new Sp() {
            void draw(Canvas c, float t, float dt, boolean making) {
                if (making) for (int i = 0; i < 3; i++) {
                    owed[i] += rate * (i == 0 ? 6 : i == 1 ? 4 : 2.2f) * dt;
                    while (owed[i] >= 1) {
                        owed[i]--;
                        float v = H * (0.95f + 0.32f * i) * (0.88f + 0.24f * r());
                        float sc2 = q * (0.5f + 0.28f * i) * (0.75f + 0.5f * r());
                        drops.add(new float[]{-40 + r() * (W + H * slant + 80), -80, (float) (-Math.sin(slant) * v), (float) (Math.cos(slant) * v), sc2,
                                0.6f + 0.2f * i - 0.2f * r()});
                    }
                }
                float deg = (float) Math.toDegrees(slant);
                for (int i = 0; i < drops.size(); i++) {
                    float[] d = drops.get(i);
                    d[0] += d[2] * dt;
                    d[1] += d[3] * dt;
                    if (d[1] > H + 140) { drops.remove(i--); continue; }
                    if (c != null) img(c, streak, d[0], d[1], 10 * d[4], 120 * d[4], d[5], deg, 1, 1);
                }
            }
        };
        for (int i = 0; i < 36; i++) s.draw(null, 0, 1 / 30f, true);   // (already raining when it shows)
        add(5, s);
    }

    /** the drops on the glass */
    private final class Glass extends Sp {
        final ArrayList<Bead> beads = new ArrayList<>();
        final float[] popT = {0, 0.45f, 0.75f, 1}, popV = {0.2f, 1.18f, 0.96f, 1};
        final float[] runT = {0, 0.18f, 0.3f, 0.42f, 0.52f, 0.6f, 1};

        void draw(Canvas c, float t, float dt, boolean making) {
            for (int i = 0; i < beads.size(); i++) {
                Bead b = beads.get(i);
                float age = t - b.born;
                b.yNow = b.y;
                if (b.runs) {
                    float f = age / b.dur;
                    if (f >= 1) { beads.remove(i--); continue; }
                    if (f > 0.6f) { float g = (f - 0.6f) / 0.4f; b.yNow = b.y + b.fall * (b.b + (1 - b.b) * g * g); }   // (off down the glass, faster and faster)
                    else b.yNow = b.y + b.fall * kf(f, runT, new float[]{0, 0, b.a, b.a, b.b, b.b, b.b});
                }
                float s = age < 0.22f ? kf(age / 0.22f, popT, popV) : 1;
                img(c, b.pic, b.x, b.yNow, b.w * s, b.h * s, Math.min(1, age / 0.08f), 0, 1, 1);
            }
        }

        /** the wiper passed between these angles (round its pivot) */
        void wipe(float px, float py, float lo, float hi) {
            for (int i = 0; i < beads.size(); i++) {
                Bead b = beads.get(i);
                float at = (float) Math.atan2(-(b.x - px), b.yNow - py);
                if (at >= lo && at <= hi) beads.remove(i--);
            }
        }
    }

    private static final class Bead {
        Bitmap pic;
        float x, y, yNow, w, h, born, fall, a, b, dur;
        boolean runs;
    }

    // drops landing on the glass all over the screen; the long ones hold, slip, hold, then run off
    private void drops(float gap, final int most0) {
        final int most = lite ? most0 / 2 : most0;
        glass = new Glass();
        add(6, glass);
        every(gap, gap, () -> {
            if (glass.beads.size() >= most) return;
            int n = 1 + rnd.nextInt(11);
            Bead b = new Bead();
            b.pic = art("drop" + n);
            if (b.pic == null) return;
            float k = q / 4 * (n <= 4 ? 0.75f + 0.6f * r() : 0.85f + 0.45f * r());
            b.w = b.pic.getWidth() * k;
            b.h = b.pic.getHeight() * k;
            b.x = W * r();
            b.y = b.yNow = H * r();
            b.born = now;
            b.runs = n == 5 || n >= 9;
            if (b.runs) {
                b.fall = H - b.y + b.h;
                b.a = 0.04f + 0.06f * r();
                b.b = b.a + 0.05f + 0.08f * r();
                b.dur = 2.6f + 1.8f * r();
            }
            glass.beads.add(b);
        });
    }

    // the wiper: hung above the screen, swinging across like a pendulum; it clears the drops (new ones
    // land again after it) and leaves its smear for a moment
    private void wiper(final float period, final float first) {
        final Bitmap arm = art("wiper"), smear = art("smear");
        if (arm == null) return;
        final float px = W / 2, py = -H * 0.25f, L = (float) Math.hypot(W / 2, H * 1.25f) * 1.03f;
        final float amax = (float) Math.atan2(W / 2, H * 0.25f) + 0.24f, cross = 0.62f / period;
        final float aw = L * arm.getWidth() / arm.getHeight();
        final float[] st = {0, cross * 0.5f, cross, Math.min(0.49f, cross + 1.3f / period), 0.5f + cross * 0.5f, 0.5f + cross,
                Math.min(0.99f, 0.5f + cross + 1.3f / period), 1};
        final float[] sv = {0, 0, 0.85f, 0, 0, 0.85f, 0, 0};
        add(7, new Sp() {
            float lastA = amax;
            void draw(Canvas c, float t, float dt, boolean making) {
                float tt = t - first, a = amax, sa = 0;
                if (tt >= 0) {
                    float ph = (tt % period) / period;
                    if (ph < cross) a = amax - 2 * amax * ease(ph / cross);
                    else if (ph < 0.5f) a = -amax;
                    else if (ph < 0.5f + cross) a = -amax + 2 * amax * ease((ph - 0.5f) / cross);
                    sa = kf(ph, st, sv);
                }
                if (smear != null && sa > 0) {
                    paint.setShader(null);
                    paint.setXfermode(null);
                    paint.setAlpha(Math.round(255 * sa));
                    box.set(0, 0, W, H * 0.6f);
                    c.drawBitmap(smear, null, box, paint);
                }
                if (Math.abs(a - lastA) > 0.0005f && glass != null) glass.wipe(px, py, Math.min(a, lastA) - 0.05f, Math.max(a, lastA) + 0.05f);
                lastA = a;
                if (Math.abs(a) >= amax - 0.001f) return;   // (out of the screen)
                paint.setShader(null);
                paint.setXfermode(null);
                paint.setAlpha(255);
                c.save();
                c.translate(px, py);
                c.rotate((float) Math.toDegrees(a));
                box.set(-aw / 2, 0, aw / 2, L);
                c.drawBitmap(arm, null, box, paint);
                c.restore();
            }
        });
    }

    // storm clouds along the top; a bolt hangs from them and the whole screen is lit for a moment
    private void storm(float gap, final boolean heavy) {
        final float[] struck = {-10};
        final float[] ft = {0, 0.1f, 0.25f, 0.4f, 1};
        final float peak = heavy ? 0.6f : 0.48f;
        add(1, new Sp() {
            void draw(Canvas c, float t, float dt, boolean making) {
                float f = (t - struck[0]) / 0.55f;
                if (f < 0 || f > 1) return;
                c.drawColor(argb(ga * kf(f, ft, new float[]{0, peak, peak * 0.2f, peak * 0.8f, 0}), 0.82f, 0.85f, 0.9f));
            }
        });
        final String[] names = {"cloud6", "cloud6", "cloud1", "cloud6", "cloud6", "cloud5"};
        final float w = u * 0.95f, step = w * 0.5f;
        final int n = (int) Math.ceil((W + w) / step) + 1;
        final Paint lit = new Paint(Paint.FILTER_BITMAP_FLAG);
        lit.setXfermode(new PorterDuffXfermode(Build.VERSION.SDK_INT >= 11 ? PorterDuff.Mode.ADD : PorterDuff.Mode.SCREEN));
        add(3, new Sp() {
            void draw(Canvas c, float t, float dt, boolean making) {
                float in = Math.min(1, t / 0.9f), down = -u * 0.35f * (1 - in) * (1 - in);
                float f = (t - struck[0]) / 0.55f;
                float la = f < 0 || f > 1 ? 0 : kf(f, ft, new float[]{0, 0.55f, 0.1f, 0.45f, 0});
                for (int i = 0; i < n; i++) {
                    Bitmap b = art(names[i % names.length]);
                    if (b == null) continue;
                    float z = w * (0.85f + 0.3f * ((i * 7) % 5) / 4f);
                    float x = -w * 0.3f + i * step + pulse(t, 9 + (i % 3) * 2, -step * 0.35f, step * 0.35f);
                    float y = H * (0.015f + 0.05f * ((i * 3) % 4) / 3f) + down;
                    img(c, b, x, y, z, z, 1, 0, i % 2 == 1 ? -1 : 1, 1);
                    if (la > 0) {
                        lit.setAlpha(Math.round(255 * la));
                        box.set(-z / 2, -z / 2, z / 2, z / 2);
                        c.save();
                        c.translate(x, y);
                        if (i % 2 == 1) c.scale(-1, 1);
                        c.drawBitmap(b, null, box, lit);
                        c.restore();
                    }
                }
            }
        });
        every(gap, 0.7f, () -> {
            struck[0] = now;
            final float born = now;
            final Bitmap bolt = art("bolt" + (1 + rnd.nextInt(3)));
            final float side = Math.min(H * (0.72f + 0.14f * r()), W * 0.9f), x = W * (0.2f + 0.6f * r());
            final boolean mirror = rnd.nextBoolean();
            add(2, new Sp() {
                void draw(Canvas c, float t, float dt, boolean making) {
                    float f = (t - born) / 0.7f;
                    if (f >= 1) { dead = true; return; }
                    float a = kf(f, new float[]{0, 0.08f, 0.2f, 0.32f, 0.6f, 1}, new float[]{0, 1, 0.35f, 1, 0.6f, 0});
                    img(c, bolt, x, H * 0.06f + side / 2, side, side, a, 0, mirror ? -1 : 1, 1);
                }
            });
        });
    }

    // snow: soft white dots of many sizes drifting down, little flakes among them
    private void snow(final float rate0) {
        final float rate = lite ? rate0 * 0.6f : rate0;
        final Bitmap dot = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new RadialGradient(16, 16, 16, new int[]{0xFFFFFFFF, 0xCCFFFFFF, 0x00FFFFFF}, new float[]{0, 0.35f, 1}, Shader.TileMode.CLAMP));
        new Canvas(dot).drawCircle(16, 16, 16, p);
        final Bitmap[] flakes = new Bitmap[5];
        for (int i = 0; i < 5; i++) flakes[i] = art("flake" + (i + 1));
        final ArrayList<float[]> list = new ArrayList<>();   // x, y, vx, vy, size, alpha, kind (-1 dot), rot, spin
        final float[] owed = new float[2];
        final Sp s = new Sp() {
            void draw(Canvas c, float t, float dt, boolean making) {
                if (making) {
                    owed[0] += rate * dt;
                    owed[1] += rate * 0.45f * dt;
                    while (owed[0] >= 1) {
                        owed[0]--;
                        float v = H / 8 + (r() - 0.5f) * H / 10, a = (r() - 0.5f) * 0.7f;
                        list.add(new float[]{-30 + r() * (W + 60), -20, (float) Math.sin(a) * v, (float) Math.cos(a) * v,
                                32 * q * (0.34f + (r() - 0.5f) * 0.4f), 1 - 0.4f * r(), -1, 0, 0});
                    }
                    while (owed[1] >= 1) {
                        owed[1]--;
                        int k = rnd.nextInt(5);
                        if (flakes[k] == null) continue;
                        float v = H / 9 + (r() - 0.5f) * H / 12, a = (r() - 0.5f) * 0.6f;
                        list.add(new float[]{-30 + r() * (W + 60), -20, (float) Math.sin(a) * v, (float) Math.cos(a) * v,
                                q / 4 * 1.5f * (0.7f + 0.6f * r()), 1 - 0.25f * r(), k, r() * 360, (r() - 0.5f) * 140});
                    }
                }
                for (int i = 0; i < list.size(); i++) {
                    float[] d = list.get(i);
                    d[2] += 4 * dt;
                    d[0] += d[2] * dt;
                    d[1] += d[3] * dt;
                    d[7] += d[8] * dt;
                    if (d[1] > H + 40) { list.remove(i--); continue; }
                    if (c == null) continue;
                    if (d[6] < 0) img(c, dot, d[0], d[1], Math.max(2, d[4]), Math.max(2, d[4]), d[5], 0, 1, 1);
                    else {
                        Bitmap f = flakes[(int) d[6]];
                        img(c, f, d[0], d[1], f.getWidth() * d[4], f.getHeight() * d[4], d[5], d[7], 1, 1);
                    }
                }
            }
        };
        for (int i = 0; i < 70; i++) s.draw(null, 0, 0.1f, true);   // (already snowing when it shows)
        add(5, s);
    }

    // frost: ice crystals growing in from the screen's corners and edges (drawn once, off the main thread)
    private void frost(final boolean heavy, final float more) {
        final Bitmap[] made = new Bitmap[2];
        final float born = 0;
        add(0, new Sp() {
            void draw(Canvas c, float t, float dt, boolean making) {
                for (int i = 0; i < 2; i++) {
                    Bitmap b = made[i];
                    if (b == null) continue;
                    float start = born + (i == 1 ? len * 0.22f : 0), dur = Math.max(1, len * (i == 1 ? 0.45f : 0.3f));
                    float a = Math.max(0, Math.min(1, (t - start) / dur));
                    if (a <= 0) continue;
                    paint.setShader(null);
                    paint.setXfermode(null);
                    paint.setAlpha(Math.round(255 * a));
                    box.set(0, 0, W, H);
                    c.drawBitmap(b, null, box, paint);
                }
            }
        });
        final float W = this.W, H = this.H, u = this.u;
        new Thread(() -> {
            final float k = 0.5f;   // (half size: it is soft anyway)
            Random rd = new Random();
            float reach = u * (heavy ? 0.46f : 0.36f) * more, foot = u * (heavy ? 0.13f : 0.085f) * more, side = u * (heavy ? 0.1f : 0.06f) * more;
            int corners = heavy ? 4 : 2;
            ArrayList<float[]> list = new ArrayList<>();   // x, y, r, alpha, rot, stage
            for (int cn = 0; cn < corners; cn++) {
                float cx = cn % 2 == 1 ? W : 0, cy = cn < 2 ? H : 0, sx = cn % 2 == 1 ? -1 : 1, sy = cn < 2 ? -1 : 1, rr = cn < 2 ? reach : reach * 0.7f;
                int n = (int) ((heavy ? 380 : 300) * more * more);
                for (int i = 0; i < n; i++) {
                    float f = (float) Math.pow(rd.nextFloat(), 0.75), a = rd.nextFloat() * (float) Math.PI / 2;
                    list.add(crystal(rd, cx + sx * (float) Math.cos(a) * rr * f, cy + sy * (float) Math.sin(a) * rr * f, f, 0.022f, u));
                }
            }
            int n = (int) (W / u * (heavy ? 520 : 380) * more);
            for (int i = 0; i < n; i++) { float f = (float) Math.pow(rd.nextFloat(), 1.5); list.add(crystal(rd, W * rd.nextFloat(), H - foot * f, f, 0.016f, u)); }
            float y0 = heavy ? 0 : H * 0.4f;
            n = (int) ((H - y0) / u * (heavy ? 380 : 240) * more);
            for (int i = 0; i < n * 2; i++) {
                float f = (float) Math.pow(rd.nextFloat(), 1.5), fy = rd.nextFloat(), band = side * (heavy ? 1 : 0.3f + 0.7f * fy);
                list.add(crystal(rd, i % 2 == 1 ? W - band * f : band * f, y0 + (H - y0) * fy, f, 0.016f, u));
            }
            if (heavy) {
                n = (int) (W / u * 300 * more);
                for (int i = 0; i < n; i++) { float f = (float) Math.pow(rd.nextFloat(), 1.5); list.add(crystal(rd, W * rd.nextFloat(), u * 0.08f * more * f, f, 0.016f, u)); }
            }
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            for (int stage = 0; stage < 2; stage++) {
                Bitmap b;
                try { b = Bitmap.createBitmap(Math.max(1, Math.round(W * k)), Math.max(1, Math.round(H * k)), Bitmap.Config.ARGB_8888); }
                catch (Throwable e) { return; }
                Canvas c = new Canvas(b);
                c.scale(k, k);
                if (stage == 0) {   // the white haze under the crystals
                    int hi = argb(Math.min(0.6f, (heavy ? 0.4f : 0.3f) * more), 1, 1, 1), lo = 0x00FFFFFF;
                    p.setStyle(Paint.Style.FILL);
                    for (int cn = 0; cn < corners; cn++) {
                        float ox = cn % 2 == 1 ? W : 0, oy = cn < 2 ? H : 0;
                        p.setShader(new RadialGradient(ox, oy, reach * 0.85f, hi, lo, Shader.TileMode.CLAMP));
                        c.drawCircle(ox, oy, reach * 0.85f, p);
                    }
                    p.setShader(new LinearGradient(0, H, 0, H - foot * 1.3f, hi, lo, Shader.TileMode.CLAMP));
                    c.drawRect(0, H - foot * 1.3f, W, H, p);
                    if (heavy) {
                        p.setShader(new LinearGradient(0, 0, 0, u * 0.1f * more, hi, lo, Shader.TileMode.CLAMP));
                        c.drawRect(0, 0, W, u * 0.1f * more, p);
                        p.setShader(new LinearGradient(0, 0, side * 1.2f, 0, hi, lo, Shader.TileMode.CLAMP));
                        c.drawRect(0, 0, side * 1.2f, H, p);
                        p.setShader(new LinearGradient(W, 0, W - side * 1.2f, 0, hi, lo, Shader.TileMode.CLAMP));
                        c.drawRect(W - side * 1.2f, 0, W, H, p);
                    }
                    p.setShader(null);
                }
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setColor(0xFFFFFFFF);
                float[] seg = new float[30 * 4];
                for (float[] cr : list) {
                    if ((int) cr[5] != stage) continue;
                    int m = 0;
                    float r = cr[2];
                    for (int i = 0; i < 6; i++) {
                        double a = cr[4] + i * Math.PI / 3;
                        float ca = (float) Math.cos(a), sa = (float) Math.sin(a);
                        seg[m++] = cr[0]; seg[m++] = cr[1]; seg[m++] = cr[0] + ca * r; seg[m++] = cr[1] + sa * r;
                        for (int j = 1; j <= 2; j++) {
                            float f = 0.34f + 0.26f * j, bl = r * (0.38f - 0.11f * j), bx = cr[0] + ca * r * f, by = cr[1] + sa * r * f;
                            for (int s2 = -1; s2 <= 1; s2 += 2) {
                                double ba = a + s2;
                                seg[m++] = bx; seg[m++] = by; seg[m++] = bx + (float) Math.cos(ba) * bl; seg[m++] = by + (float) Math.sin(ba) * bl;
                            }
                        }
                    }
                    p.setStrokeWidth(Math.max(1.8f, r * 0.13f));
                    p.setAlpha(Math.round(255 * cr[3]));
                    c.drawLines(seg, 0, m, p);
                }
                made[stage] = b;
                postInvalidate();
            }
        }).start();
    }

    private static float[] crystal(Random rd, float x, float y, float f, float big, float u) {
        return new float[]{x, y, u * big * (1.15f - 0.75f * f) * (0.55f + 0.9f * rd.nextFloat()), 0.95f - 0.5f * f,
                rd.nextFloat() * (float) Math.PI / 3, f < 0.42f ? 0 : 1};
    }

    // wind: pale streaks rushing across, maple leaves tumbling in it
    private void windy() {
        final Bitmap wind = art("wind");
        add(3, new Sp() {
            void draw(Canvas c, float t, float dt, boolean making) {
                for (int i = 0; i < 6; i++) {
                    float w = W * (0.9f + 0.15f * (i % 3)), h = u * (0.2f + 0.06f * (i % 2)), d = 1.0f + 0.22f * (i % 3), tt = t - i * 0.37f;
                    if (tt < 0) continue;
                    float f = (tt % d) / d;
                    img(c, wind, -w * 0.5f + (W + w) * f, H * (0.1f + 0.16f * i), w, h, 0.75f, 0, 1, 1);
                }
            }
        });
        for (int i = 0; i < 3; i++) leaf();
        every(0.28f, 0.28f, this::leaf);
    }

    private void leaf() {
        final int n = 1 + rnd.nextInt(4);
        final Bitmap b = art("leaf" + n);
        final float z = u * (n == 1 ? 0.2f : 0.12f) * (0.6f + 0.6f * r());
        final float y0 = H * (0.05f + 0.8f * r()), y1 = y0 + H * (r() - 0.35f) * 0.5f;
        final float c1x = W * 0.3f, c1y = y0 - H * 0.2f * r(), c2x = W * 0.65f, c2y = y1 + H * 0.22f * r();
        final float dur = 1.8f + 1.6f * r(), born = now;
        final float r0 = r() * 6, r1 = r0 + (rnd.nextBoolean() ? 1 : -1) * (3 + 5 * r()), rx = 4 + 6 * r(), ry = 2 + 4 * r();
        add(4, new Sp() {
            void draw(Canvas c, float t, float dt, boolean making) {
                float f = (t - born) / dur;
                if (f >= 1) { dead = true; return; }
                float g = 1 - f;
                float x = g * g * g * -z + 3 * g * g * f * c1x + 3 * g * f * f * c2x + f * f * f * (W + z);
                float y = g * g * g * y0 + 3 * g * g * f * c1y + 3 * g * f * f * c2y + f * f * f * y1;
                // (turning over and over: seen flat, its width and height swing)
                img(c, b, x, y, z, z, 1, (float) Math.toDegrees(r0 + (r1 - r0) * f), (float) Math.cos(ry * f), (float) Math.cos(rx * f));
            }
        });
    }
}
