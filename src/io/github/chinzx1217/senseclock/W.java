package io.github.chinzx1217.senseclock;

import android.content.Context;
import android.content.SharedPreferences;

import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** The weather (Open-Meteo, MET Norway or wttr.in: no key, no account) and the app's settings. */
final class W {
    private W() {}

    static final String[] KINDS = {"sunny", "moon", "moonclouds", "clouds", "showers", "thundershowers", "thunderstorms", "snow", "cold", "windy"};
    private static final String[] ZH = {"晴天", "晴朗的夜晚", "多云的夜晚", "多云", "阵雨", "雷阵雨", "雷暴", "下雪", "寒冷", "有风"};
    private static final String[] EN = {"Sunny", "Clear night", "Cloudy night", "Clouds", "Showers", "Thunder showers", "Thunderstorms", "Snow", "Cold", "Windy"};

    static boolean zh() { return Locale.getDefault().getLanguage().startsWith("zh"); }
    static String t(String zh, String en) { return zh() ? zh : en; }
    static String kindName(int i) { return zh() ? ZH[i] : EN[i]; }

    static SharedPreferences p(Context c) { return c.getSharedPreferences("clock", Context.MODE_PRIVATE); }

    /** (Android 2.2 has no apply()) */
    static void save(SharedPreferences.Editor e) {
        if (android.os.Build.VERSION.SDK_INT >= 9) e.apply(); else e.commit();
    }

    // ---- settings ----
    static boolean h24(Context c) { return p(c).getBoolean("h24", false); }
    static boolean fahrenheit(Context c) { return p(c).getBoolean("f", false); }
    static boolean showTemp(Context c) { return p(c).getBoolean("showTemp", true); }
    /** minutes between the animations by themselves; 0: only when the picture is tapped */
    static int every(Context c) { return p(c).getInt("every", 0); }
    static int length(Context c) { return p(c).getInt("len", 6); }
    static String city(Context c) { return p(c).getString("city", ""); }
    static boolean hasPlace(Context c) { return p(c).contains("lat"); }

    // ---- WMO weather codes → the animation, the HTC's picture (AccuWeather's numbers), the words ----
    static String kind(int code, boolean day, double temp, double wind) {
        if (code >= 96) return "thunderstorms";
        if (code == 95) return "thundershowers";
        if ((code >= 71 && code <= 77) || code == 85 || code == 86) return "snow";
        if ((code >= 51 && code <= 67) || (code >= 80 && code <= 82)) return "showers";
        if (temp <= 3) return "cold";
        if (wind >= 35) return "windy";
        if (code == 0) return day ? "sunny" : "moon";
        if (!day && code <= 3) return "moonclouds";
        return "clouds";
    }

    static int iconNo(int code, boolean day, double temp, double wind) {
        String k = kind(code, day, temp, wind);
        if (k.equals("cold")) return 31;
        if (k.equals("windy")) return 32;
        switch (code) {
            case 0: return day ? (temp >= 35 ? 30 : 1) : 33;
            case 1: return day ? 2 : 34;
            case 2: return day ? 4 : 36;
            case 3: return day ? 7 : 38;
            case 45: case 48: return 11;
            case 51: case 53: case 55: return day ? 12 : 40;
            case 56: case 57: case 66: case 67: return 26;
            case 61: case 63: case 65: return 18;
            case 71: case 73: case 75: return 22;
            case 77: return 19;
            case 80: case 81: return day ? 14 : 39;
            case 82: return day ? 13 : 40;
            case 85: case 86: return day ? 23 : 44;
            case 95: return day ? 17 : 41;
            case 96: case 99: return day ? 15 : 42;
        }
        return day ? 6 : 38;
    }

    static int iconForKind(String k) {
        switch (k) {
            case "sunny": return 1;
            case "moon": return 33;
            case "moonclouds": return 35;
            case "showers": return 12;
            case "snow": return 23;
            case "clouds": return 4;
            case "windy": return 32;
            case "thundershowers": return 17;
            case "cold": return 31;
            case "thunderstorms": return 15;
        }
        return 0;
    }

    /** what is kept: {temp (°C), code, kind, icon, at (ms)} or null */
    static JSONObject now(Context c) {
        try {
            String s = p(c).getString("weather", "");
            return s.length() == 0 ? null : new JSONObject(s);
        } catch (Exception e) { return null; }
    }

    /** a temperature in the chosen unit, as on the HTC: 24° */
    static String deg(Context c, double t) { return Math.round(fahrenheit(c) ? t * 9 / 5 + 32 : t) + "°"; }

    /** a WMO weather code in words */
    static String words(int code) {
        switch (code) {
            case 0: return t("晴", "Clear");
            case 1: return t("大致晴朗", "Mostly clear");
            case 2: return t("局部多云", "Partly cloudy");
            case 3: return t("多云", "Cloudy");
            case 45: case 48: return t("雾", "Fog");
            case 51: case 53: case 55: return t("毛毛雨", "Drizzle");
            case 56: case 57: case 66: case 67: return t("冻雨", "Freezing rain");
            case 61: return t("小雨", "Light rain");
            case 63: return t("雨", "Rain");
            case 65: return t("大雨", "Heavy rain");
            case 71: case 73: case 75: case 77: return t("雪", "Snow");
            case 80: case 81: case 82: return t("阵雨", "Showers");
            case 85: case 86: return t("阵雪", "Snow showers");
            case 95: return t("雷阵雨", "Thundershowers");
            case 96: case 99: return t("雷暴", "Thunderstorms");
        }
        return "";
    }

    static String tempText(Context c, JSONObject n) {
        if (n == null) return "";
        double t = n.optDouble("temp", 0);
        return fahrenheit(c) ? Math.round(t * 9 / 5 + 32) + "°F" : Math.round(t) + "°C";
    }

    // ---- the weather sources: all free, without a key or an account ----
    static final int AUTO = 0, OPEN_METEO = 1, MET_NO = 2, WTTR = 3;
    private static final String[] SOURCES = {"", "Open-Meteo", "MET Norway", "wttr.in"};
    /** (the services ask for a client that says what it is; nothing about the owner or the device in it) */
    private static final String AGENT = "SenseFlipClock/1.0 (+https://github.com/Chinzx1217/sense-flip-clock)";
    /** the weather is asked for again when the kept one is older than this */
    static final long FRESH = 30 * 60000L;
    /** how refresh() is asked: QUIET waits between failed tries, STALE only looks at the age, FORCE always asks */
    static final int QUIET = 0, STALE = 1, FORCE = 2;

    /** 0: automatic (the first that answers) */
    static int source(Context c) {
        int s = p(c).getInt("src", AUTO);
        return s < 0 || s >= SOURCES.length ? AUTO : s;
    }

    static String sourceName(int s) { return s <= 0 || s >= SOURCES.length ? t("自动", "Automatic") : SOURCES[s]; }

    /** why a request failed: net, timeout, http:503, ssl, bad, io */
    static final class Fail extends Exception {
        final String code;
        Fail(String code) { super(code); this.code = code; }
    }

    /** a failure in plain words */
    static String why(String code) {
        if (code == null) code = "";
        if (code.equals("net")) return t("没有网络", "No network");
        if (code.equals("timeout")) return t("天气源没有回应（超时）", "The source did not answer (timed out)");
        if (code.equals("http:429")) return t("天气源说请求太多，晚点再试（HTTP 429）", "The source says: too many requests, try later (HTTP 429)");
        if (code.startsWith("http:")) return t("天气源没有回应（HTTP " + code.substring(5) + "）", "The source did not answer (HTTP " + code.substring(5) + ")");
        if (code.equals("ssl")) return t("安全连接失败（系统太旧，或者手机的日期不对）", "The secure connection failed (old system, or the device's date is wrong)");
        if (code.equals("bad")) return t("天气源回的内容看不懂", "The source's answer could not be read");
        return t("连不上天气源", "Could not reach the source");
    }

    /** is there a network at all? (not known: yes) */
    private static boolean online(Context c) {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return true;
            android.net.NetworkInfo n = cm.getActiveNetworkInfo();
            return n != null && n.isConnected();
        } catch (Throwable e) { return true; }
    }

    private static String fetch(String url, int timeout) throws Fail {
        HttpURLConnection h = null;
        InputStream in = null;
        long end = SystemClock.elapsedRealtime() + 3L * timeout;
        try {
            if (Build.VERSION.SDK_INT < 9) System.setProperty("http.keepAlive", "false");   // (Android 2.2 reuses dead connections)
            h = (HttpURLConnection) new URL(url).openConnection();
            h.setConnectTimeout(timeout);
            h.setReadTimeout(timeout);
            h.setRequestProperty("User-Agent", AGENT);
            h.setRequestProperty("Accept", "application/json");
            int code = h.getResponseCode();
            if (code != 200) throw new Fail("http:" + code);
            in = h.getInputStream();
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) > 0; ) {
                o.write(b, 0, n);
                if (o.size() > 4 * 1024 * 1024) throw new Fail("bad");
                if (SystemClock.elapsedRealtime() > end) throw new Fail("timeout");
            }
            return o.toString("UTF-8");
        } catch (Fail f) {
            throw f;
        } catch (java.net.SocketTimeoutException e) {
            throw new Fail("timeout");
        } catch (java.net.UnknownHostException e) {
            throw new Fail("net");
        } catch (javax.net.ssl.SSLException e) {
            throw new Fail("ssl");
        } catch (Throwable e) {
            throw new Fail("io");
        } finally {
            if (in != null) try { in.close(); } catch (Exception ignored) {}
            if (h != null) try { h.disconnect(); } catch (Exception ignored) {}
        }
    }

    /** plain: the service answers plain HTTP too. An old Android cannot speak today's HTTPS or does not know
     *  today's certificates (before 7.1), so it asks in plain HTTP; so does one whose secure try fails
     *  (Android 9+ allows no plain HTTP: nothing changes there). */
    private static String get(String url, int timeout, boolean plain) throws Fail {
        if (plain && Build.VERSION.SDK_INT < 25) return fetch(url.replace("https://", "http://"), timeout);
        try {
            return fetch(url, timeout);
        } catch (Fail f) {
            if (plain && f.code.equals("ssl") && Build.VERSION.SDK_INT < 28) return fetch(url.replace("https://", "http://"), timeout);
            throw f;
        }
    }

    // ---- what each source says, turned into the same thing: {temp (°C), code (WMO), kind, icon, hi, lo} ----
    private static JSONObject made(double temp, int code, boolean day, double wind) throws Exception {
        if (Double.isNaN(temp) || temp < -90 || temp > 70) throw new Fail("bad");
        JSONObject o = new JSONObject();
        o.put("temp", temp);
        o.put("code", code);
        o.put("kind", kind(code, day, temp, wind));
        o.put("icon", iconNo(code, day, temp, wind));
        return o;
    }

    static JSONObject readOpenMeteo(String body) throws Exception {
        JSONObject all = new JSONObject(body), cur = all.getJSONObject("current"), daily = all.optJSONObject("daily");
        JSONObject o = made(cur.getDouble("temperature_2m"), cur.getInt("weather_code"), cur.optInt("is_day", 1) == 1, cur.optDouble("wind_speed_10m", 0));
        try {   // (today's highest and lowest)
            o.put("hi", daily.getJSONArray("temperature_2m_max").getDouble(0));
            o.put("lo", daily.getJSONArray("temperature_2m_min").getDouble(0));
        } catch (Exception ignored) {}
        return o;
    }

    /** MET Norway's symbol ("lightrainshowers_day", "heavysnowandthunder" …) as a WMO weather code */
    static int metCode(String symbol) {
        String s = symbol;
        int cut = s.indexOf('_');
        if (cut >= 0) s = s.substring(0, cut);
        boolean heavy = s.startsWith("heavy"), light = s.startsWith("light");
        if (s.contains("thunder")) return heavy ? 96 : 95;
        if (s.contains("sleet")) return heavy ? 67 : 66;
        if (s.contains("snow")) return s.contains("showers") ? (heavy ? 86 : 85) : heavy ? 75 : light ? 71 : 73;
        if (s.contains("rain")) return s.contains("showers") ? (heavy ? 82 : light ? 80 : 81) : heavy ? 65 : light ? 61 : 63;
        if (s.equals("clearsky")) return 0;
        if (s.equals("fair")) return 1;
        if (s.equals("partlycloudy")) return 2;
        if (s.equals("fog")) return 45;
        return 3;
    }

    private static long utc(String iso) throws Exception {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.parse(iso).getTime();
    }

    /** (MET Norway has no "today's highest and lowest": they are taken from the hours of today that it lists,
     *  which is the rest of the day; refresh() keeps what an earlier answer of the same day had) */
    static JSONObject readMetNo(String body, double lat, double lon, long now) throws Exception {
        JSONArray ts = new JSONObject(body).getJSONObject("properties").getJSONArray("timeseries");
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        long from = c.getTimeInMillis(), to = from + 24 * 3600000L;
        int at = 0;
        double hi = -999, lo = 999;
        for (int i = 0; i < ts.length(); i++) {
            JSONObject e = ts.getJSONObject(i);
            long time = utc(e.getString("time"));
            if (time <= now) at = i;
            if (time >= to) break;
            if (time + 3600000L <= now || time < from) continue;
            double v = e.getJSONObject("data").getJSONObject("instant").getJSONObject("details").optDouble("air_temperature", Double.NaN);
            if (Double.isNaN(v)) continue;
            hi = Math.max(hi, v);
            lo = Math.min(lo, v);
        }
        JSONObject data = ts.getJSONObject(at).getJSONObject("data"), det = data.getJSONObject("instant").getJSONObject("details");
        String symbol = null;
        for (String k : new String[]{"next_1_hours", "next_6_hours", "next_12_hours"}) {
            JSONObject x = data.optJSONObject(k);
            if (x == null || x.optJSONObject("summary") == null) continue;
            symbol = x.getJSONObject("summary").optString("symbol_code", "");
            if (symbol.length() > 0) break;
            symbol = null;
        }
        int code;
        if (symbol != null) code = metCode(symbol);
        else {   // (no symbol for this hour: from the clouds)
            double clouds = det.optDouble("cloud_area_fraction", 50);
            code = clouds < 13 ? 0 : clouds < 38 ? 1 : clouds < 75 ? 2 : 3;
        }
        boolean day = symbol != null && symbol.endsWith("_day") || !(symbol != null && symbol.endsWith("_night")) && sunUp(lat, lon, now);
        JSONObject o = made(det.getDouble("air_temperature"), code, day, det.optDouble("wind_speed", 0) * 3.6);
        if (hi > -999) { o.put("hi", hi); o.put("lo", lo); o.put("rest", true); }
        return o;
    }

    /** wttr.in's (World Weather Online's) weather code as a WMO weather code */
    static int wwoCode(int w) {
        switch (w) {
            case 113: return 0;
            case 116: return 2;
            case 119: case 122: return 3;
            case 143: case 248: return 45;
            case 260: return 48;
            case 263: case 266: return 51;
            case 185: case 281: return 56;
            case 284: return 57;
            case 293: case 296: return 61;
            case 299: case 302: return 63;
            case 305: case 308: return 65;
            case 182: case 311: case 317: case 362: return 66;
            case 314: case 320: case 365: return 67;
            case 179: case 323: case 326: return 71;
            case 227: case 329: case 332: return 73;
            case 230: case 335: case 338: return 75;
            case 350: case 374: case 377: return 77;
            case 176: case 353: return 80;
            case 356: return 81;
            case 359: return 82;
            case 368: return 85;
            case 371: return 86;
            case 200: case 386: case 392: return 95;
            case 389: case 395: return 96;
        }
        return 3;
    }

    static JSONObject readWttr(String body, double lat, double lon, long now) throws Exception {
        JSONObject all = new JSONObject(body), cur = all.getJSONArray("current_condition").getJSONObject(0);
        JSONObject o = made(Double.parseDouble(cur.getString("temp_C")), wwoCode(Integer.parseInt(cur.getString("weatherCode").trim())),
                sunUp(lat, lon, now), cur.optDouble("windspeedKmph", 0));
        try {
            JSONObject d = all.getJSONArray("weather").getJSONObject(0);
            o.put("hi", Double.parseDouble(d.getString("maxtempC")));
            o.put("lo", Double.parseDouble(d.getString("mintempC")));
        } catch (Exception ignored) {}
        return o;
    }

    /** is the sun above the horizon there? (for the sources that do not say day or night) */
    static boolean sunUp(double lat, double lon, long ms) {
        double d = ms / 86400000.0 - 10957.5;   // (days since 1 January 2000, 12:00 UTC)
        double g = Math.toRadians(357.529 + 0.98560028 * d), q = 280.459 + 0.98564736 * d;
        double l = Math.toRadians(q + 1.915 * Math.sin(g) + 0.020 * Math.sin(2 * g)), e = Math.toRadians(23.439 - 0.00000036 * d);
        double dec = Math.asin(Math.sin(e) * Math.sin(l)), ra = Math.atan2(Math.cos(e) * Math.sin(l), Math.cos(l));
        double ha = Math.toRadians((18.697374558 + 24.06570982441908 * d) * 15 + lon) - ra, la = Math.toRadians(lat);
        return Math.asin(Math.sin(la) * Math.sin(dec) + Math.cos(la) * Math.cos(dec) * Math.cos(ha)) > Math.toRadians(-0.83);
    }

    private static JSONObject ask(int source, double lat, double lon, long now, int timeout) throws Exception {
        try {
            switch (source) {
                case MET_NO:
                    return readMetNo(get(String.format(Locale.US, "https://api.met.no/weatherapi/locationforecast/2.0/compact?lat=%.3f&lon=%.3f", lat, lon),
                            timeout, false), lat, lon, now);
                case WTTR:
                    return readWttr(get(String.format(Locale.US, "https://wttr.in/%.3f,%.3f?format=j1", lat, lon), timeout, true), lat, lon, now);
                default:
                    return readOpenMeteo(get(String.format(Locale.US, "https://api.open-meteo.com/v1/forecast?latitude=%.3f&longitude=%.3f"
                            + "&current=temperature_2m,weather_code,is_day,wind_speed_10m"
                            + "&daily=temperature_2m_max,temperature_2m_min&forecast_days=1&timezone=auto", lat, lon), timeout, true));
            }
        } catch (Fail f) {
            throw f;
        } catch (Exception e) {
            throw new Fail("bad");
        }
    }

    // ---- when ----
    private static boolean stale(Context c, long t) {
        JSONObject n = now(c);
        long at = n == null ? 0 : n.optLong("at");
        return n == null || t - at >= FRESH || at > t + 60000;
    }

    /** is it time to ask? After a failed try the next one waits 1, 2, 4, 8, 16, then 30 minutes. */
    static boolean due(Context c) {
        if (!hasPlace(c)) return false;
        long t = System.currentTimeMillis(), last = p(c).getLong("tryAt", 0);
        if (!stale(c, t)) return false;
        int fails = p(c).getInt("fails", 0);
        if (fails <= 0 || last > t) return true;
        return t - last >= Math.min(30, 1 << Math.min(fails - 1, 5)) * 60000L;
    }

    /** on a background thread: the weather of the chosen place from the chosen source (automatic: the first
     *  that answers). true: there is new weather. A failed try changes nothing that is shown; it is only
     *  written down (when, why) for the app's "last update" line. budget: about how long it may take (ms). */
    static synchronized boolean refresh(Context c, int mode, int budget) {
        if (!hasPlace(c)) return false;
        long t = System.currentTimeMillis();
        if (mode != FORCE && !stale(c, t)) return false;
        if (mode == QUIET && !due(c)) return false;
        SharedPreferences sp = p(c);
        double lat = sp.getFloat("lat", 0), lon = sp.getFloat("lon", 0);
        int want = source(c);
        // (automatic: one after the other; MET Norway only where the system knows its certificate. A chosen one: twice)
        int[] order = want != AUTO ? new int[]{want, want} : Build.VERSION.SDK_INT < 25 ? new int[]{OPEN_METEO, WTTR} : new int[]{OPEN_METEO, MET_NO, WTTR};
        long end = SystemClock.elapsedRealtime() + budget;
        StringBuilder errors = new StringBuilder();
        JSONObject o = null;
        if (!online(c)) errors.append("0:net");
        else for (int i = 0; i < order.length; i++) {
            int left = (int) (end - SystemClock.elapsedRealtime());
            if (i > 0 && left < 1500) break;
            try {
                o = ask(order[i], lat, lon, t, Math.max(1500, Math.min(budget >= 20000 ? 8000 : 4000, left)));
                o.put("src", order[i]);
                break;
            } catch (Exception e) {
                String code = e instanceof Fail ? ((Fail) e).code : "bad";
                if (want != AUTO) errors.setLength(0);
                errors.append(errors.length() > 0 ? ";" : "").append(order[i]).append(':').append(code);
                if (want != AUTO && !code.equals("timeout") && !code.equals("io")) break;   // (asking again would not help)
            }
        }
        if (o == null) {
            boolean offline = errors.toString().endsWith(":net");
            save(sp.edit().putLong("tryAt", t).putInt("fails", offline ? 1 : sp.getInt("fails", 0) + 1).putString("err", errors.toString()));
            return false;
        }
        // (another city was chosen meanwhile: this answer is for the old one)
        if (sp.getFloat("lat", 0) != (float) lat || sp.getFloat("lon", 0) != (float) lon) return false;
        try {
            int day = Integer.parseInt(new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date(t)));
            JSONObject old = now(c);
            if (o.optBoolean("rest") && old != null && old.optInt("day") == day && old.has("hi") && old.has("lo")) {
                o.put("hi", Math.max(o.optDouble("hi"), old.optDouble("hi")));
                o.put("lo", Math.min(o.optDouble("lo"), old.optDouble("lo")));
            }
            o.remove("rest");
            o.put("day", day);
            o.put("at", t);
        } catch (Exception ignored) {}
        save(sp.edit().putString("weather", o.toString()).putLong("tryAt", t).putInt("fails", 0).putString("err", ""));
        return true;
    }

    /** from anywhere, cheap: when the weather is old and it is time, it is asked for in the background (the
     *  widget tapped, the screen on, the 15-minute job …), so it comes back even when the minute alarm was cut */
    static void kick(Context ctx) {
        final Context c = ctx.getApplicationContext();
        if (!due(c)) return;
        if (Build.VERSION.SDK_INT >= 21) { Fetch.ask(c); return; }
        new Thread(() -> {
            if (refresh(c, QUIET, 20000)) new Handler(Looper.getMainLooper()).post(() -> ClockWidget.fresh(c));
        }).start();
    }

    // ---- the "last update" line of the app ----
    private static String when(long ms) {
        return new SimpleDateFormat(zh() ? "yyyy/MM/dd HH:mm" : "d MMM yyyy HH:mm", Locale.getDefault()).format(new Date(ms));
    }

    /** the last failed try in words ("" when the last try worked) */
    static String lastError(Context c) {
        String err = p(c).getString("err", "");
        if (err.length() == 0) return "";
        String[] parts = err.split(";");
        StringBuilder b = new StringBuilder();
        for (String part : parts) {
            int cut = part.indexOf(':');
            if (cut < 0) continue;
            int s = 0;
            try { s = Integer.parseInt(part.substring(0, cut)); } catch (Exception ignored) {}
            if (b.length() > 0) b.append(t("；", "; "));
            if (s > 0 && s < SOURCES.length && parts.length > 1) b.append(SOURCES[s]).append(t("：", ": "));
            b.append(why(part.substring(cut + 1)));
        }
        return b.toString();
    }

    /** "上次更新：2026/12/14 16:32（Open-Meteo）", and under it the last failed try with its reason */
    static String status(Context c) {
        if (!hasPlace(c)) return t("先设城市。", "Set a city first.");
        JSONObject n = now(c);
        String s;
        if (n == null) s = t("上次更新：还没有更新过", "Last update: none yet");
        else {
            int src = n.optInt("src", OPEN_METEO);
            s = t("上次更新：" + when(n.optLong("at")) + "（" + sourceName(src) + "）", "Last update: " + when(n.optLong("at")) + " (" + sourceName(src) + ")");
        }
        String err = lastError(c);
        if (err.length() > 0) {
            long at = p(c).getLong("tryAt", 0);
            s += "\n" + t("上次尝试 " + when(at) + " 失败：" + err, "The last try, " + when(at) + ", failed: " + err);
        }
        return s;
    }

    // ---- the city ----
    private static void place(List<String[]> out, String name, String more, double lat, double lon) {
        if (name == null || name.length() == 0 || Double.isNaN(lat) || Double.isNaN(lon)) return;
        out.add(new String[]{name, more, String.valueOf(lat), String.valueOf(lon)});
    }

    /** places for a name: {label, where, lat, lon}; empty: no such place. Open-Meteo's place search first,
     *  OpenStreetMap's (Nominatim) when that one fails or knows nothing. */
    static List<String[]> search(Context c, String q) throws Fail {
        List<String[]> out = new ArrayList<>();
        if (!online(c)) throw new Fail("net");
        String lang = zh() ? "zh" : "en", name;
        try { name = URLEncoder.encode(q, "UTF-8"); } catch (Exception e) { throw new Fail("bad"); }
        Fail first = null;
        try {
            JSONArray a = new JSONObject(get("https://geocoding-api.open-meteo.com/v1/search?count=10&language=" + lang + "&name=" + name, 8000, true)).optJSONArray("results");
            for (int i = 0; a != null && i < a.length(); i++) {
                JSONObject r = a.getJSONObject(i);
                String more = r.optString("admin1", ""), country = r.optString("country", "");
                place(out, r.optString("name"), (more.length() == 0 ? "" : more + ", ") + country, r.optDouble("latitude"), r.optDouble("longitude"));
            }
        } catch (Fail f) {
            first = f;
        } catch (Exception e) {
            first = new Fail("bad");
        }
        if (!out.isEmpty()) return out;
        try {
            JSONArray a = new JSONArray(get("https://nominatim.openstreetmap.org/search?format=jsonv2&limit=10&accept-language=" + lang + "&q=" + name, 8000, false));
            for (int i = 0; i < a.length(); i++) {
                JSONObject r = a.getJSONObject(i);
                String all = r.optString("display_name", ""), label = r.optString("name", "");
                if (label.length() == 0) label = all;
                String more = all.startsWith(label + ", ") ? all.substring(label.length() + 2) : all.equals(label) ? "" : all;
                place(out, label, more, r.optDouble("lat"), r.optDouble("lon"));
            }
        } catch (Fail f) {
            if (first != null) throw first;
        } catch (Exception e) {
            if (first != null) throw first;
        }
        return out;
    }

    static void setPlace(Context c, String name, float lat, float lon) {
        save(p(c).edit().putString("city", name).putFloat("lat", lat).putFloat("lon", lon).remove("weather")
                .remove("tryAt").remove("fails").remove("err"));
    }
}
