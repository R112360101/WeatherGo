package com.example.weathergo;

import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.activity.EdgeToEdge;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

public class ForecastActivity extends AppCompatActivity {

    private TextView tvCity;
    private ListView listForecast;
    private Button btnBack;

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_forecast);

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.main), (v, insets) -> {

                    Insets bars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars());

                    int padding = (int) (20 *
                            getResources().getDisplayMetrics().density);

                    v.setPadding(
                            padding + bars.left,
                            padding + bars.top,
                            padding + bars.right,
                            padding + bars.bottom);

                    return insets;
                });

        tvCity = findViewById(R.id.tvCity);
        listForecast = findViewById(R.id.listForecast);
        btnBack = findViewById(R.id.btnBack);

        String city = getIntent().getStringExtra("city");

        String jsonData =
                getIntent().getStringExtra("weatherData");

        tvCity.setText(city);

        btnBack.setOnClickListener(v -> finish());

        showForecast(jsonData);
    }

    private void showForecast(String jsonData) {

        try {

            JSONObject result = new JSONObject(jsonData);

            JSONObject daily = result.getJSONObject("daily");

            JSONArray dates =
                    daily.getJSONArray("time");

            JSONArray max =
                    daily.getJSONArray("temperature_2m_max");

            JSONArray min =
                    daily.getJSONArray("temperature_2m_min");

            JSONArray codes =
                    daily.getJSONArray("weather_code");

            JSONArray rain =
                    daily.getJSONArray(
                            "precipitation_probability_max");

            AppSettings settings = new AppSettings(this);
            ArrayList<String> forecastList = new ArrayList<>();

            for (int i = 0; i < dates.length(); i++) {

                int probability = rain.optInt(i, -1);

                String rainText = probability >= 0
                        ? probability + "%" : "無資料";

                String item =
                        dates.getString(i) + "\n"
                                + getWeatherName(codes.getInt(i)) + "\n"
                                + "最低溫：" + settings.formatTemp(min.getDouble(i)) + "  "
                                + "最高溫：" + settings.formatTemp(max.getDouble(i)) + "\n"
                                + "降雨機率：" + rainText;

                forecastList.add(item);
            }

            ArrayAdapter<String> adapter =
                    new ArrayAdapter<>(
                            this,
                            android.R.layout.simple_list_item_1,
                            forecastList);

            listForecast.setAdapter(adapter);

        } catch (Exception e) {

            Toast.makeText(
                    this,
                    "預報資料讀取失敗",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    private String getWeatherName(int code) {

        if (code == 0) return "☀️ 晴天";
        if (code == 1) return "🌤️ 晴時多雲";
        if (code == 2) return "🌤️ 多雲";
        if (code == 3) return "☁️ 陰天";
        if (code == 45 || code == 48) return "🌫️ 霧";
        if (code >= 51 && code <= 57) return "🌧️ 毛毛雨";
        if (code >= 61 && code <= 67) return "🌧️ 下雨";
        if (code >= 71 && code <= 77) return "❄️ 下雪";
        if (code >= 80 && code <= 82) return "🌧️ 陣雨";
        if (code == 85 || code == 86) return "❄️ 陣雪";
        if (code >= 95) return "⛈️ 雷雨";

        return "未知天氣";
    }
}