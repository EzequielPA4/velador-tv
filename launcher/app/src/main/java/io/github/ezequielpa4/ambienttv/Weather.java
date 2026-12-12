package io.github.ezequielpa4.ambienttv;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Clima de la ciudad configurada en config.xml desde Open-Meteo: gratuito, sin cuenta ni clave.
 * Es la ÚNICA conexión a Internet de la app. Se guarda en caché y se renueva como mucho cada 30 minutos.
 */
final class Weather {

    /** Condiciones actuales + máx/mín, lluvia, amanecer y puesta de hoy (zona horaria de la ubicación). */
    private static final String QUERY = "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,is_day,"
            + "wind_speed_10m,wind_direction_10m,pressure_msl,visibility,dew_point_2m,uv_index"
            + "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,"
            + "sunrise,sunset,daylight_duration&forecast_days=1&timezone=auto";
    private static volatile String urlStr, city = "", location = "";

    /** Lee ciudad y coordenadas de config.xml (y se las pasa al cálculo de la Luna). */
    static void configure(Context ctx) {
        if (urlStr != null) return;
        String lat = ctx.getString(R.string.weather_latitude).trim();
        String lon = ctx.getString(R.string.weather_longitude).trim();
        city = ctx.getString(R.string.weather_city);
        location = lat + "," + lon;
        try {
            Astro.setLocation(Double.parseDouble(lat), Double.parseDouble(lon));
        } catch (NumberFormatException ignored) {
        }
        urlStr = "https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon + QUERY;
    }

    static String city() {
        return city;
    }
    private static final long MAX_AGE_MS = 30 * 60_000L;
    private static final String PREFS = "weather";
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile boolean busy;

    interface Listener {
        void onWeather(String text);
    }

    /** Datos ya interpretados para la tarjeta del launcher. */
    static final class Data {
        String icon, condition;
        int temp, max, min;
        final String[] dayName = new String[7], dayIcon = new String[7];
        final int[] dayMax = new int[7], dayMin = new int[7], dayRain = new int[7];
        final boolean[] weekend = new boolean[7];
        int days;
        int humidity, feels, wind, windDir, uv, pressure, dew, rainToday;
        double visibilityKm;
        long sunrise, sunset;      // epoch ms
        long daylightSec;
    }

    private Weather() {
    }

    /** Devuelve al instante el texto corto en caché (o null) y, si está viejo, lo renueva en segundo plano. */
    static String get(Context ctx, Listener listener) {
        configure(ctx);
        SharedPreferences p = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!location.equals(p.getString("loc", ""))) p.edit().clear().putString("loc", location).apply();
        String cached = p.getString("text", null);
        long age = System.currentTimeMillis() - p.getLong("time", 0);
        boolean noForecast = p.getString("json8", null) == null;
        if ((cached == null || noForecast || age > MAX_AGE_MS) && !busy) {
            busy = true;
            IO.execute(() -> {
                String json = fetch();
                busy = false;
                Data d = parse(json);
                if (d != null) {
                    String text = d.icon + "  " + d.temp + "°  " + city;
                    p.edit().putString("text", text).putString("json8", json)
                            .putLong("time", System.currentTimeMillis()).apply();
                    if (listener != null) MAIN.post(() -> listener.onWeather(text));
                }
            });
        }
        return cached;
    }

    /** Lo último guardado, interpretado; null si todavía no hay datos. */
    static Data data(Context ctx) {
        SharedPreferences p = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return parse(p.getString("json8", null));
    }

    private static Data parse(String json) {
        if (json == null) return null;
        try {
            JSONObject root = new JSONObject(json);
            JSONObject cur = root.getJSONObject("current");
            Data d = new Data();
            int code = cur.getInt("weather_code");
            boolean day = cur.optInt("is_day", 1) == 1;
            d.temp = (int) Math.round(cur.getDouble("temperature_2m"));
            d.icon = icon(code, day);
            d.condition = condition(code);
            d.humidity = cur.optInt("relative_humidity_2m");
            d.feels = (int) Math.round(cur.optDouble("apparent_temperature", d.temp));
            d.wind = (int) Math.round(cur.optDouble("wind_speed_10m"));
            d.windDir = cur.optInt("wind_direction_10m");
            d.uv = (int) Math.round(cur.optDouble("uv_index"));
            d.pressure = (int) Math.round(cur.optDouble("pressure_msl"));
            d.dew = (int) Math.round(cur.optDouble("dew_point_2m"));
            d.visibilityKm = cur.optDouble("visibility") / 1000.0;
            JSONObject daily = root.optJSONObject("daily");
            if (daily != null) {
                JSONArray time = daily.getJSONArray("time");
                JSONArray codes = daily.getJSONArray("weather_code");
                JSONArray max = daily.getJSONArray("temperature_2m_max");
                JSONArray min = daily.getJSONArray("temperature_2m_min");
                JSONArray rain = daily.optJSONArray("precipitation_probability_max");
                d.max = (int) Math.round(max.getDouble(0));
                d.min = (int) Math.round(min.getDouble(0));
                JSONArray rain0 = daily.optJSONArray("precipitation_probability_max");
                d.rainToday = rain0 == null || rain0.isNull(0) ? 0 : rain0.getInt(0);
                SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US);
                iso.setTimeZone(java.util.TimeZone.getTimeZone(root.optString("timezone", java.util.TimeZone.getDefault().getID())));
                if (daily.has("sunrise")) d.sunrise = iso.parse(daily.getJSONArray("sunrise").getString(0)).getTime();
                if (daily.has("sunset")) d.sunset = iso.parse(daily.getJSONArray("sunset").getString(0)).getTime();
                d.daylightSec = Math.round(daily.optJSONArray("daylight_duration") == null ? 0
                        : daily.getJSONArray("daylight_duration").getDouble(0));
                SimpleDateFormat in = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
                SimpleDateFormat out = new SimpleDateFormat("EEE", Locale.getDefault());
                for (int i = 0; i < time.length() && d.days < 7; i++, d.days++) {
                    Date date = in.parse(time.getString(i));
                    String n = i == 0 ? "Hoy" : out.format(date).replace(".", "");
                    d.dayName[d.days] = n.isEmpty() ? n : Character.toUpperCase(n.charAt(0)) + n.substring(1);
                    d.dayIcon[d.days] = icon(codes.getInt(i), true);
                    d.dayMax[d.days] = (int) Math.round(max.getDouble(i));
                    d.dayMin[d.days] = (int) Math.round(min.getDouble(i));
                    d.dayRain[d.days] = rain == null || rain.isNull(i) ? 0 : rain.getInt(i);
                    java.util.Calendar cal = java.util.Calendar.getInstance();
                    cal.setTime(date);
                    int dow = cal.get(java.util.Calendar.DAY_OF_WEEK);
                    d.weekend[d.days] = dow == java.util.Calendar.SATURDAY || dow == java.util.Calendar.SUNDAY;
                }
            }
            return d;
        } catch (Exception e) {
            return null;
        }
    }

    private static String fetch() {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(urlStr).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            c.setRequestProperty("User-Agent", "AmbientTV-launcher");
            if (c.getResponseCode() != 200) return null;
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                return out.toString("UTF-8");
            }
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** Códigos WMO de Open-Meteo a un símbolo sencillo. */
    private static String icon(int code, boolean day) {
        if (code == 0) return day ? "☀" : "☾";
        if (code <= 2) return day ? "⛅" : "☾";
        if (code == 3) return "☁";
        if (code == 45 || code == 48) return "≋";
        if (code >= 51 && code <= 67) return "☂";
        if (code >= 71 && code <= 77) return "❄";
        if (code >= 80 && code <= 82) return "☂";
        if (code >= 85 && code <= 86) return "❄";
        if (code >= 95) return "⚡";
        return "☁";
    }

    private static String condition(int code) {
        if (code == 0) return "Despejado";
        if (code == 1) return "Mayormente despejado";
        if (code == 2) return "Parcialmente nublado";
        if (code == 3) return "Nublado";
        if (code == 45 || code == 48) return "Niebla";
        if (code >= 51 && code <= 57) return "Llovizna";
        if (code >= 61 && code <= 67) return "Lluvia";
        if (code >= 71 && code <= 77) return "Nieve";
        if (code >= 80 && code <= 82) return "Chaparrones";
        if (code >= 85 && code <= 86) return "Nevadas";
        if (code >= 95) return "Tormenta";
        return "";
    }
}
