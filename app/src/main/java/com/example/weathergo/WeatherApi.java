package com.example.weathergo;

import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class WeatherApi {

    public static JSONObject getWeather(
            double latitude,
            double longitude) throws Exception {

        String urlString =
                "https://api.open-meteo.com/v1/forecast"
                        + "?latitude=" + latitude
                        + "&longitude=" + longitude
                        + "&current=temperature_2m,"
                        + "relative_humidity_2m,"
                        + "apparent_temperature,"
                        + "weather_code,"
                        + "wind_speed_10m"
                        + "&daily=temperature_2m_max,"
                        + "temperature_2m_min,"
                        + "weather_code,"
                        + "precipitation_probability_max,"
                        + "uv_index_max,"
                        + "sunrise,"
                        + "sunset"
                        + "&timezone=Asia%2FTaipei"
                        + "&forecast_days=7";

        URL url = new URL(urlString);

        HttpURLConnection connection =
                (HttpURLConnection) url.openConnection();

        connection.setRequestMethod("GET");
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(10000);

        try {

            if (connection.getResponseCode() != 200) {
                throw new Exception("API 連線失敗");
            }

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(
                            connection.getInputStream(),
                            StandardCharsets.UTF_8))) {

                StringBuilder result = new StringBuilder();
                String line;

                while ((line = reader.readLine()) != null) {
                    result.append(line);
                }

                return new JSONObject(result.toString());
            }

        } finally {
            connection.disconnect();
        }
    }
}