package io.github.chinzx1217.senseclock;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The weather (Open-Meteo, no key, no account) and the app's settings. */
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

    private static String get(String url) throws Exception {
        // (before Android 5 the system cannot speak today's HTTPS: plain HTTP there, which Open-Meteo answers too)
        if (android.os.Build.VERSION.SDK_INT < 21) url = url.replace("https://", "http://");
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(8000);
        h.setReadTimeout(8000);
        h.setRequestProperty("User-Agent", "SenseFlipClock/1.0");
        InputStream in = null;
        try {
            in = h.getInputStream();
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
            return o.toString("UTF-8");
        } finally {
            if (in != null) try { in.close(); } catch (Exception ignored) {}
            h.disconnect();
        }
    }

    private static long lastTry;

    /** on a background thread: the weather of the chosen place, when the kept one is older than half an hour */
    static boolean refresh(Context c, boolean force) {
        if (!hasPlace(c)) return false;
        JSONObject n = now(c);
        long t = System.currentTimeMillis();
        if (!force && n != null && t - n.optLong("at") < 30 * 60000L) return false;
        if (!force && t - lastTry < 120000) return false;
        lastTry = t;
        try {
            String url = String.format(Locale.US, "https://api.open-meteo.com/v1/forecast?latitude=%.3f&longitude=%.3f"
                    + "&current=temperature_2m,weather_code,is_day,wind_speed_10m"
                    + "&daily=temperature_2m_max,temperature_2m_min&forecast_days=1&timezone=auto",
                    p(c).getFloat("lat", 0), p(c).getFloat("lon", 0));
            JSONObject all = new JSONObject(get(url)), cur = all.getJSONObject("current"), daily = all.optJSONObject("daily");
            int code = cur.optInt("weather_code");
            boolean day = cur.optInt("is_day", 1) == 1;
            double temp = cur.optDouble("temperature_2m", 20), wind = cur.optDouble("wind_speed_10m", 0);
            JSONObject o = new JSONObject();
            o.put("temp", temp);
            o.put("code", code);
            o.put("kind", kind(code, day, temp, wind));
            o.put("icon", iconNo(code, day, temp, wind));
            o.put("at", t);
            try {   // (today's highest and lowest)
                o.put("hi", daily.getJSONArray("temperature_2m_max").getDouble(0));
                o.put("lo", daily.getJSONArray("temperature_2m_min").getDouble(0));
            } catch (Exception ignored) {}
            save(p(c).edit().putString("weather", o.toString()));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** places for a name: {label, lat, lon} */
    static List<String[]> search(String q) {
        List<String[]> out = new ArrayList<>();
        try {
            JSONArray a = new JSONObject(get("https://geocoding-api.open-meteo.com/v1/search?count=10&language=" + (zh() ? "zh" : "en")
                    + "&name=" + URLEncoder.encode(q, "UTF-8"))).optJSONArray("results");
            for (int i = 0; a != null && i < a.length(); i++) {
                JSONObject r = a.getJSONObject(i);
                String label = r.optString("name");
                String more = r.optString("admin1", "");
                String country = r.optString("country", "");
                out.add(new String[]{label, (more.length() == 0 ? "" : more + ", ") + country, String.valueOf(r.optDouble("latitude")), String.valueOf(r.optDouble("longitude"))});
            }
        } catch (Exception ignored) {}
        return out;
    }

    static void setPlace(Context c, String name, float lat, float lon) {
        save(p(c).edit().putString("city", name).putFloat("lat", lat).putFloat("lon", lon).remove("weather"));
        lastTry = 0;
    }
}
