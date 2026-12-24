package com.example.weathergo;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 集中管理設定與離線快取（SharedPreferences）。
 */
public class AppSettings {

    private static final String PREF_NAME = "weathergo_settings";

    // 主題模式
    public static final int THEME_SYSTEM = 0;
    public static final int THEME_LIGHT = 1;
    public static final int THEME_DARK = 2;
    public static final int THEME_AUTO = 3;

    // 自動夜間模式子選項
    public static final int AUTO_SUNSET = 0;
    public static final int AUTO_LIGHT_SENSOR = 1;
    public static final int AUTO_CUSTOM_TIME = 2;

    private static final String KEY_THEME_MODE = "theme_mode";
    private static final String KEY_AUTO_MODE = "auto_mode";
    private static final String KEY_LIGHT_THRESHOLD = "light_threshold";
    private static final String KEY_DARK_START_HOUR = "dark_start_hour";
    private static final String KEY_DARK_START_MIN = "dark_start_min";
    private static final String KEY_DARK_END_HOUR = "dark_end_hour";
    private static final String KEY_DARK_END_MIN = "dark_end_min";

    // 每日提醒（WorkManager）
    private static final String KEY_REMINDER_ENABLED = "reminder_enabled";
    private static final String KEY_REMINDER_HOUR = "reminder_hour";
    private static final String KEY_REMINDER_MIN = "reminder_min";

    // 單位與快取
    private static final String KEY_USE_FAHRENHEIT = "use_fahrenheit";
    private static final String KEY_CACHE_ENABLED = "cache_enabled";
    private static final String KEY_CACHED_JSON = "cached_weather_json";
    private static final String KEY_CACHED_CITY = "cached_weather_city";
    private static final String KEY_CACHED_TIME = "cached_weather_time";
    private static final String KEY_LAST_LAT = "last_lat";
    private static final String KEY_LAST_LON = "last_lon";
    private static final String KEY_LAST_CITY = "last_city";
    private static final String KEY_LAST_SUNRISE = "last_sunrise";
    private static final String KEY_LAST_SUNSET = "last_sunset";

    private final SharedPreferences prefs;

    public AppSettings(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    // --- 主題與夜間模式 ---
    public int getThemeMode() {
        return prefs.getInt(KEY_THEME_MODE, THEME_SYSTEM);
    }

    public void setThemeMode(int mode) {
        prefs.edit().putInt(KEY_THEME_MODE, mode).apply();
    }

    public int getAutoMode() {
        return prefs.getInt(KEY_AUTO_MODE, AUTO_SUNSET);
    }

    public void setAutoMode(int mode) {
        prefs.edit().putInt(KEY_AUTO_MODE, mode).apply();
    }

    public int getLightThreshold() {
        return prefs.getInt(KEY_LIGHT_THRESHOLD, 50);
    }

    public void setLightThreshold(int lux) {
        prefs.edit().putInt(KEY_LIGHT_THRESHOLD, lux).apply();
    }

    public int getDarkStartHour() {
        return prefs.getInt(KEY_DARK_START_HOUR, 18);
    }

    public int getDarkStartMin() {
        return prefs.getInt(KEY_DARK_START_MIN, 30);
    }

    public void setDarkStartTime(int hour, int min) {
        prefs.edit()
                .putInt(KEY_DARK_START_HOUR, hour)
                .putInt(KEY_DARK_START_MIN, min)
                .apply();
    }

    public int getDarkEndHour() {
        return prefs.getInt(KEY_DARK_END_HOUR, 6);
    }

    public int getDarkEndMin() {
        return prefs.getInt(KEY_DARK_END_MIN, 0);
    }

    public void setDarkEndTime(int hour, int min) {
        prefs.edit()
                .putInt(KEY_DARK_END_HOUR, hour)
                .putInt(KEY_DARK_END_MIN, min)
                .apply();
    }

    // --- 每日定時提醒 ---
    public boolean isReminderEnabled() {
        return prefs.getBoolean(KEY_REMINDER_ENABLED, false);
    }

    public void setReminderEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_REMINDER_ENABLED, enabled).apply();
    }

    public int getReminderHour() {
        return prefs.getInt(KEY_REMINDER_HOUR, 7);
    }

    public int getReminderMin() {
        return prefs.getInt(KEY_REMINDER_MIN, 0);
    }

    public void setReminderTime(int hour, int min) {
        prefs.edit()
                .putInt(KEY_REMINDER_HOUR, hour)
                .putInt(KEY_REMINDER_MIN, min)
                .apply();
    }

    // --- 單位 ---
    public boolean isUseFahrenheit() {
        return prefs.getBoolean(KEY_USE_FAHRENHEIT, false);
    }

    public void setUseFahrenheit(boolean useFahrenheit) {
        prefs.edit().putBoolean(KEY_USE_FAHRENHEIT, useFahrenheit).apply();
    }

    public String formatTemp(double celsius) {
        if (isUseFahrenheit()) {
            double f = celsius * 9.0 / 5.0 + 32.0;
            return String.format(java.util.Locale.TAIWAN, "%.1f°F", f);
        }
        return String.format(java.util.Locale.TAIWAN, "%.1f°C", celsius);
    }

    // --- 離線快取 ---
    public boolean isCacheEnabled() {
        return prefs.getBoolean(KEY_CACHE_ENABLED, true);
    }

    public void setCacheEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_CACHE_ENABLED, enabled).apply();
    }

    public void saveWeatherCache(String city, double lat, double lon,
                                 String json, String sunrise, String sunset) {
        SharedPreferences.Editor editor = prefs.edit()
                .putString(KEY_LAST_CITY, city)
                .putString(KEY_LAST_LAT, String.valueOf(lat))
                .putString(KEY_LAST_LON, String.valueOf(lon))
                .putString(KEY_LAST_SUNRISE, sunrise)
                .putString(KEY_LAST_SUNSET, sunset);
        if (isCacheEnabled()) {
            editor.putString(KEY_CACHED_CITY, city)
                    .putString(KEY_CACHED_JSON, json)
                    .putLong(KEY_CACHED_TIME, System.currentTimeMillis());
        }
        editor.apply();
    }

    public String getCachedJson() {
        if (!isCacheEnabled()) {
            return null;
        }
        return prefs.getString(KEY_CACHED_JSON, null);
    }

    public String getCachedCity() {
        return prefs.getString(KEY_CACHED_CITY, "台中市");
    }

    public long getCachedTime() {
        return prefs.getLong(KEY_CACHED_TIME, 0L);
    }

    public void clearCache() {
        prefs.edit()
                .remove(KEY_CACHED_JSON)
                .remove(KEY_CACHED_CITY)
                .remove(KEY_CACHED_TIME)
                .apply();
    }

    public String getLastCity() {
        return prefs.getString(KEY_LAST_CITY, "台中市");
    }

    public double getLastLat() {
        try {
            return Double.parseDouble(prefs.getString(KEY_LAST_LAT, "24.1477"));
        } catch (Exception e) {
            return 24.1477;
        }
    }

    public double getLastLon() {
        try {
            return Double.parseDouble(prefs.getString(KEY_LAST_LON, "120.6736"));
        } catch (Exception e) {
            return 120.6736;
        }
    }

    public String getLastSunrise() {
        return prefs.getString(KEY_LAST_SUNRISE, "06:00");
    }

    public String getLastSunset() {
        return prefs.getString(KEY_LAST_SUNSET, "18:00");
    }
}
