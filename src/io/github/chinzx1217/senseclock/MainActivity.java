package io.github.chinzx1217.senseclock;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.util.Calendar;
import java.util.List;

/** The app: the same clock (here its cards really flip), and under it the settings and the previews. */
public class MainActivity extends Activity {
    static final String YOUTUBE = "https://www.youtube.com/@xiaohei1217";
    static final String GITHUB = "https://github.com/Chinzx1217/sense-flip-clock";

    private FrameLayout root;
    private ClockView clock;
    private LinearLayout list;
    private Show show;
    private String previewKind;
    private final Handler h = new Handler(Looper.getMainLooper());

    private int px(float dp) { return Math.round(dp * getResources().getDisplayMetrics().density); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        root = new FrameLayout(this);
        root.setBackgroundDrawable(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFF2B3A55, 0xFF0D121C}));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        if (Build.VERSION.SDK_INT >= 14) col.setFitsSystemWindows(true);
        clock = new ClockView(this);
        col.addView(clock, new LinearLayout.LayoutParams(-1, 0, 0.42f));
        ScrollView sv = new ScrollView(this);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(px(14), px(4), px(14), px(24));
        sv.addView(list);
        col.addView(sv, new LinearLayout.LayoutParams(-1, 0, 0.58f));
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        rows();
        clock.start();
        refreshWeather(false);
    }

    @Override protected void onPause() {
        super.onPause();
        clock.stop();
        // (another screen is opened over it: the animation ends there)
        if (show != null) { root.removeView(show); show = null; previewKind = null; }
        ClockWidget.redraw(this);
        ClockWidget.schedule(this);
    }

    private boolean updating, again;

    /** by hand: always asks, and says how it went. Otherwise (the app opened): only when the weather is old. */
    private void refreshWeather(final boolean byHand) {
        if (!W.hasPlace(this)) { if (byHand) toast(W.t("先设城市", "Set a city first")); return; }
        if (updating) { if (byHand) again = true; return; }   // (asked by hand meanwhile: once more afterwards)
        updating = true;
        if (byHand) rows();
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            boolean ok = false;
            try { ok = W.refresh(app, byHand ? W.FORCE : W.STALE, 25000); } catch (Throwable ignored) {}
            final boolean got = ok;
            h.post(() -> {
                updating = false;
                if (got) ClockWidget.redraw(app);
                if (isFinishing()) return;
                if (again) { again = false; if (got) clock.invalidate(); refreshWeather(true); return; }
                if (got) clock.invalidate();
                rows();
                if (!byHand) return;
                String err = W.lastError(app);
                if (got) toast(W.t("天气已更新", "The weather is updated"));
                else toast(W.t("更新失败：", "Not updated: ") + (err.length() > 0 ? err : W.why("io")));
            });
        }).start();
    }

    // ------------------------------------------------------------------------------- the animation
    /** kind == null: the weather as it is */
    private void play(String kind, boolean preview) {
        if (kind == null) {
            JSONObject n = W.now(this);
            if (n == null) { toast(W.t("先设城市，天气来了才有动画", "Set a city first: the animation follows the weather")); return; }
            kind = n.optString("kind", "clouds");
        }
        if (show != null) show.dismiss();   // (another preview: this one fades away as the new one fades in)
        previewKind = preview ? kind : null;
        clock.invalidate();
        final Show s = new Show(this, kind, W.length(this), done -> {
            root.removeView(done);
            if (show == done) { show = null; previewKind = null; clock.invalidate(); }
        });
        show = s;
        root.addView(s, new FrameLayout.LayoutParams(-1, -1));
    }

    // ------------------------------------------------------------------------------------ settings
    /** (a build made with --no-watcher has no accessibility service) */
    private boolean hasWatcher() {
        try { getPackageManager().getServiceInfo(new android.content.ComponentName(this, Watcher.class), 0); return true; }
        catch (Exception e) { return false; }
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    private void head(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(13);
        t.setTextColor(0xFF8FB4FF);
        t.setPadding(px(6), px(16), 0, px(4));
        list.addView(t);
    }

    private void row(String title, String value, View.OnClickListener tap) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(px(14), px(12), px(14), px(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x1AFFFFFF);
        bg.setCornerRadius(px(12));
        r.setBackgroundDrawable(bg);
        TextView a = new TextView(this);
        a.setText(title);
        a.setTextSize(16);
        a.setTextColor(0xFFFFFFFF);
        r.addView(a, new LinearLayout.LayoutParams(0, -2, 1));
        if (value != null) {
            TextView v = new TextView(this);
            v.setText(value);
            v.setTextSize(15);
            v.setTextColor(0xFFB9C4D6);
            v.setGravity(Gravity.END);
            v.setPadding(px(10), 0, 0, 0);
            r.addView(v, new LinearLayout.LayoutParams(-2, -2));
        }
        r.setOnClickListener(tap);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = px(6);
        list.addView(r, lp);
    }

    private void note(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(13);
        t.setTextColor(0xFF9AA6B8);
        t.setPadding(px(6), px(8), px(6), 0);
        t.setLineSpacing(px(2), 1);
        list.addView(t);
    }

    private String onOff(boolean b) { return b ? W.t("开", "On") : W.t("关", "Off"); }

    private void flag(String key, boolean def) {
        W.save(W.p(this).edit().putBoolean(key, !W.p(this).getBoolean(key, def)));
        rows();
        clock.invalidate();
    }

    private void choose(String title, final int[] values, String[] names, final String key) {
        new AlertDialog.Builder(this).setTitle(title).setItems(names, (d, i) -> {
            W.save(W.p(this).edit().putInt(key, values[i]));
            rows();
        }).show();
    }

    private void rows() {
        list.removeAllViews();
        HomeWatch.sync(this);
        head(W.t("天气", "Weather"));
        row(W.t("城市", "City"), W.hasPlace(this) ? W.city(this) : W.t("点这里设置", "Tap to set"), v -> askCity());
        row(W.t("温度单位", "Temperature"), W.fahrenheit(this) ? "°F" : "°C", v -> flag("f", false));
        row(W.t("时钟上显示城市和天气", "City and weather on the clock"), onOff(W.showTemp(this)), v -> flag("showTemp", true));
        row(W.t("右下角显示日期（不显示温度）", "The date at the bottom right (instead of the temperature)"), onOff(W.p(this).getBoolean("dateRight", false)), v -> flag("dateRight", false));
        row(W.t("天气源", "Weather source"), W.sourceName(W.source(this)), v -> {
            final String[] names = new String[4];
            names[0] = W.t("自动（用第一个有回应的）", "Automatic (the first that answers)");
            for (int i = 1; i < names.length; i++) names[i] = W.sourceName(i);
            new AlertDialog.Builder(this).setTitle(W.t("天气源", "Weather source")).setItems(names, (d, i) -> {
                if (i == W.source(this)) return;
                W.save(W.p(this).edit().putInt("src", i).remove("fails").remove("tryAt").remove("err"));
                rows();
                refreshWeather(true);
            }).show();
        });
        row(W.t("马上更新天气", "Update the weather now"), updating ? W.t("正在更新…", "Updating…") : null, v -> refreshWeather(true));
        note(W.status(this));

        head(W.t("时钟", "Clock"));
        row(W.t("24 小时制", "24-hour clock"), onOff(W.h24(this)), v -> flag("h24", false));

        head(W.t("全屏天气动画", "Full-screen weather animation"));
        if (Build.VERSION.SDK_INT >= 23) {
            boolean ok = Overlay.allowed(this);
            row(W.t("允许在桌面上方播放（悬浮权限）", "Allow over the home screen (display over other apps)"), ok ? W.t("已允许", "Allowed") : W.t("未允许，点这里", "Not allowed: tap"),
                    v -> {
                        try { startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))); }
                        catch (Exception e) { toast(W.t("这台机器打不开这个设置", "This device cannot open that setting")); }
                    });
        }
        if (Build.VERSION.SDK_INT >= 21) {
            boolean knows = Overlay.knowsFront(this);   // (the accessibility service above does this too, and at once)
            row(W.t("打开别的 app 时收掉动画", "End it when another app is opened"),
                    knows ? W.t("已开", "On") : W.t("现在：碰一下屏幕就收。点这里改成精确", "Now: any touch ends it. Tap for exact"),
                    v -> {
                        try { startActivity(new Intent("android.settings.USAGE_ACCESS_SETTINGS")); }
                        catch (Exception e) { toast(W.t("这台机器打不开这个设置", "This device cannot open that setting")); }
                    });
            if (!knows) note(W.t("要知道「打开了别的 app」，系统要求给一次「使用情况访问」权限。没给的话，播动画时碰一下屏幕它就淡出（碰的那一下照常有效）。",
                    "To know that another app was opened, Android wants \"usage access\" once. Without it, the first touch while it plays fades it out (the touch itself still works)."));
        }
        int every = W.every(this);
        row(W.t("自动播放", "Play by itself"), every == 0 ? W.t("只在点天气图标时", "Only when the picture is tapped") : W.t("每 " + every + " 分钟", "Every " + every + " min"),
                v -> choose(W.t("自动播放", "Play by itself"), new int[]{0, 5, 10, 30, 60},
                        new String[]{W.t("只在点天气图标时", "Only when the picture is tapped"), W.t("每 5 分钟", "Every 5 min"), W.t("每 10 分钟", "Every 10 min"),
                                W.t("每 30 分钟", "Every 30 min"), W.t("每 60 分钟", "Every 60 min")}, "every"));
        row(W.t("天气更新时播一次", "Play once when the weather is updated"), onOff(W.p(this).getBoolean("onUpdate", false)), v -> flag("onUpdate", false));
        boolean wantHome = W.p(this).getBoolean("onHome", false);
        boolean canHome = Watcher.on || Build.VERSION.SDK_INT < 21 || Modern.usageAllowed(this);
        row(W.t("从 app 回到桌面时播一次（像原版 HTC）", "Play once when back on the home screen (as on the HTC)"),
                !wantHome ? W.t("关", "Off") : canHome ? W.t("开", "On") : W.t("还要给「使用情况访问」，点这里", "Needs usage access: tap"),
                v -> {
                    if (wantHome && canHome) { flag("onHome", false); return; }
                    if (!canHome) {
                        toast(W.t("在列表里找到「Sense 翻页时钟」并允许。它只用来知道哪个 app 到了前面。",
                                "Find \"Sense Flip Clock\" in the list and allow it. It is only used to know which app came to the front."));
                        try { startActivity(new Intent("android.settings.USAGE_ACCESS_SETTINGS")); }
                        catch (Exception e) { toast(W.t("这台机器打不开这个设置", "This device cannot open that setting")); }
                    }
                    if (!wantHome) flag("onHome", false);
                });
        if (wantHome && hasWatcher() && !Watcher.on)
            row(W.t("改用辅助功能来做（即时，不用每秒查）", "Use the accessibility service for it instead (instant, no polling)"), null, v -> {
                try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
                catch (Exception e) { toast(W.t("这台机器打不开这个设置", "This device cannot open that setting")); }
            });
        if (wantHome) note(W.t("开着时，屏幕亮的时候大约每秒查一次哪个 app 在前面（Android 8 以上会有一条常驻通知）；屏幕关了就完全不动。",
                "While this is on and the screen is on, the app in front is looked up about once a second (Android 8+ shows a permanent notice); with the screen off nothing runs."));
        row(W.t("动画长度", "Length"), W.length(this) + W.t(" 秒", " s"),
                v -> choose(W.t("动画长度", "Length"), new int[]{4, 6, 8, 10}, new String[]{"4", "6", "8", "10"}, "len"));
        note(W.t("动画不挡触摸，播的时候桌面照常用。点小部件中间的天气图标播一次。",
                "The animation never takes a touch: the home screen works as usual while it plays. Tap the weather picture on the widget to play it once."));

        head(W.t("预览天气动画", "Preview the animations"));
        for (int i = 0; i < W.KINDS.length; i++) {
            final String k = W.KINDS[i];
            row(W.kindName(i), null, v -> play(k, true));
        }

        head(W.t("关于", "About"));
        row(W.t("支持作者：订阅我的 YouTube ❤", "Support me: subscribe on YouTube ❤"), "@xiaohei1217", v -> open(YOUTUBE));
        row(W.t("源代码（GitHub）", "Source code (GitHub)"), null, v -> open(GITHUB));
        note(W.t("这是爱好者做的非官方重制，和 HTC 没有任何关系。代码以 MIT 许可开源；时钟和天气的图片来自 HTC Sense，版权归 HTC 所有，不在开源许可之内。天气数据来自 Open-Meteo、MET Norway（挪威气象局）或 wttr.in，看你选哪个天气源；城市搜索用 Open-Meteo，找不到时用 OpenStreetMap。",
                "An unofficial fan remake, not affiliated with HTC. The code is open source (MIT). The clock and weather artwork comes from HTC Sense and belongs to HTC; it is not covered by the licence. Weather data by Open-Meteo, MET Norway or wttr.in, whichever source is chosen; the place search by Open-Meteo, or OpenStreetMap when it finds nothing."));
        note(W.t("添加小部件：长按桌面 → 小部件 → Sense 翻页时钟。", "To add the widget: long-press the home screen → Widgets → Sense Flip Clock."));
    }

    private void open(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Exception e) { toast(url); }
    }

    private void askCity() {
        final EditText e = new EditText(this);
        e.setHint(W.t("城市名字，例如 Melaka", "City name, e.g. Melaka"));
        e.setSingleLine(true);
        FrameLayout box = new FrameLayout(this);
        box.setPadding(px(20), px(8), px(20), 0);
        box.addView(e);
        new AlertDialog.Builder(this).setTitle(W.t("城市", "City")).setView(box)
                .setPositiveButton(W.t("搜索", "Search"), (d, w) -> {
                    final String q = e.getText().toString().trim();
                    if (q.length() == 0) return;
                    toast(W.t("正在搜索…", "Searching…"));
                    final android.content.Context app = getApplicationContext();
                    new Thread(() -> {
                        List<String[]> got = null;
                        String why = null;
                        try { got = W.search(app, q); } catch (W.Fail f) { why = f.code; } catch (Throwable t) { why = "io"; }
                        final List<String[]> found = got;
                        final String failed = why;
                        h.post(() -> {
                            if (isFinishing()) return;
                            if (found == null) toast(W.t("搜索失败：", "The search failed: ") + W.why(failed).replace("天气源", "城市搜索").replace("The source", "The place search"));
                            else pickCity(found);
                        });
                    }).start();
                }).setNegativeButton(android.R.string.cancel, null).show();
    }

    private void pickCity(final List<String[]> found) {
        if (isFinishing()) return;
        if (found.isEmpty()) { toast(W.t("找不到这个城市", "No such place found")); return; }
        String[] names = new String[found.size()];
        for (int i = 0; i < names.length; i++) names[i] = found.get(i)[0] + "  ·  " + found.get(i)[1];
        new AlertDialog.Builder(this).setTitle(W.t("选一个", "Choose")).setItems(names, (d, i) -> {
            String[] f = found.get(i);
            W.setPlace(this, f[0], Float.parseFloat(f[2]), Float.parseFloat(f[3]));
            rows();
            clock.invalidate();
            refreshWeather(true);
        }).show();
    }

    // ------------------------------------------------------------------------------------ the clock
    private final class ClockView extends View {
        private Calendar shown = Calendar.getInstance(), before;
        private float p = 1;
        private long flipAt;
        private boolean running;
        private final Runnable tick = new Runnable() {
            @Override public void run() {
                if (!running) return;
                Calendar now = Calendar.getInstance();
                if (now.get(Calendar.MINUTE) != shown.get(Calendar.MINUTE) || now.get(Calendar.HOUR_OF_DAY) != shown.get(Calendar.HOUR_OF_DAY)) flipTo(now);
                h.postDelayed(this, 1000 - System.currentTimeMillis() % 1000 + 20);
            }
        };

        ClockView(Context c) { super(c); }

        void start() {
            running = true;
            before = null;
            shown = Calendar.getInstance();
            h.removeCallbacks(tick);
            h.post(tick);
            // (the cards fall into place when the clock comes up)
            Calendar blank = (Calendar) shown.clone();
            blank.add(Calendar.MINUTE, -1);
            Calendar to = shown;
            shown = blank;
            h.postDelayed(() -> { if (running) flipTo(to); }, 350);
            invalidate();
        }

        void stop() { running = false; h.removeCallbacks(tick); }

        private void flipTo(Calendar now) {
            before = shown;
            shown = now;
            flipAt = SystemClock.uptimeMillis();
            p = 0;
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            int pad = px(12);
            if (before != null && p < 1) {
                p = Math.min(1, (SystemClock.uptimeMillis() - flipAt) / 440f);
                if (p < 1) invalidate();
            }
            c.save();
            c.translate(pad, pad);
            Face.draw(c, getContext(), getWidth() - 2 * pad, getHeight() - 2 * pad, shown, before, p, previewKind);
            c.restore();
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_UP) {
                int pad = px(12);
                RectF r = Face.iconBox(getWidth() - 2 * pad, getHeight() - 2 * pad);
                if (r.contains(e.getX() - pad, e.getY() - pad)) play(null, false);
                else if (!W.hasPlace(getContext())) askCity();
            }
            return true;
        }
    }
}
