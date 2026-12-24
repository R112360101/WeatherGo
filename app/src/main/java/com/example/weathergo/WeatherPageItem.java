package com.example.weathergo;

import org.json.JSONObject;

/**
 * 封裝 ViewPager2 單一城市頁面的天氣資料與載入狀態。
 */
public class WeatherPageItem {

    public final boolean isPrimary;
    public String city;
    public double lat;
    public double lon;

    public JSONObject weatherJson;
    public boolean isOfflineCache;
    public boolean isLoading;
    public boolean isError;

    public double temperature = Double.NaN;
    public double feelsLike = Double.NaN;
    public double windSpeed = -1;
    public double humidity = -1;
    public double uvIndex = -1;
    public double tempMax = Double.NaN;
    public double tempMin = Double.NaN;
    public int rainProbability = -1;
    public int weatherCode = -1;
    public String sunriseTime = "--";
    public String sunsetTime = "--";

    public WeatherPageItem(boolean isPrimary, String city, double lat, double lon) {
        this.isPrimary = isPrimary;
        this.city = city;
        this.lat = lat;
        this.lon = lon;
    }

    public void applyJson(JSONObject result, boolean offlineCache) {
        if (result == null) {
            return;
        }
        try {
            JSONObject current = result.getJSONObject("current");
            JSONObject daily = result.getJSONObject("daily");

            this.weatherJson = result;
            this.isOfflineCache = offlineCache;
            this.isLoading = false;
            this.isError = false;

            this.temperature = current.getDouble("temperature_2m");
            this.humidity = current.getDouble("relative_humidity_2m");
            this.windSpeed = current.getDouble("wind_speed_10m");
            this.feelsLike = current.getDouble("apparent_temperature");
            this.weatherCode = current.getInt("weather_code");

            this.rainProbability = daily.getJSONArray("precipitation_probability_max").optInt(0, -1);
            this.uvIndex = daily.has("uv_index_max")
                    ? daily.getJSONArray("uv_index_max").optDouble(0, -1)
                    : -1;
            this.tempMax = daily.has("temperature_2m_max")
                    ? daily.getJSONArray("temperature_2m_max").optDouble(0, Double.NaN)
                    : Double.NaN;
            this.tempMin = daily.has("temperature_2m_min")
                    ? daily.getJSONArray("temperature_2m_min").optDouble(0, Double.NaN)
                    : Double.NaN;

            String sunriseRaw = daily.has("sunrise")
                    ? daily.getJSONArray("sunrise").optString(0, "")
                    : "";
            String sunsetRaw = daily.has("sunset")
                    ? daily.getJSONArray("sunset").optString(0, "")
                    : "";
            this.sunriseTime = formatTimeOnly(sunriseRaw);
            this.sunsetTime = formatTimeOnly(sunsetRaw);
        } catch (Exception ignored) {
            this.isError = true;
            this.isLoading = false;
        }
    }

    public static String formatTimeOnly(String isoTime) {
        if (isoTime == null || isoTime.isEmpty()) {
            return "--";
        }
        int tIndex = isoTime.indexOf('T');
        if (tIndex >= 0 && tIndex + 1 < isoTime.length()) {
            return isoTime.substring(tIndex + 1);
        }
        return isoTime;
    }
}
