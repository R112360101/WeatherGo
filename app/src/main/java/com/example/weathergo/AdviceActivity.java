package com.example.weathergo;

import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.activity.EdgeToEdge;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class AdviceActivity extends AppCompatActivity {

    private TextView tvCity;
    private TextView tvTemperature;
    private TextView tvClothesIcon;
    private TextView tvClothes;
    private TextView tvAdvice;
    private TextView tvRain;

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_advice);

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
        tvTemperature = findViewById(R.id.tvTemperature);
        tvClothesIcon = findViewById(R.id.tvClothesIcon);
        tvClothes = findViewById(R.id.tvClothes);
        tvAdvice = findViewById(R.id.tvAdvice);
        tvRain = findViewById(R.id.tvRain);

        Button btnBack = findViewById(R.id.btnBack);

        // 接收首頁傳送的資料
        String city = getIntent().getStringExtra("city");

        double temperature =
                getIntent().getDoubleExtra(
                        "temperature", Double.NaN);

        int rainProbability =
                getIntent().getIntExtra(
                        "rainProbability", -1);

        tvCity.setText(city);

        if (Double.isNaN(temperature)) {

            tvTemperature.setText("--°C");
            tvClothes.setText("暫無天氣資料");
            tvAdvice.setText("請返回首頁重新查詢");

        } else {

            tvTemperature.setText(temperature + "°C");

            showClothesAdvice(temperature);
        }

        showRainAdvice(rainProbability);

        btnBack.setOnClickListener(v -> finish());
    }

    private void showClothesAdvice(double temperature) {

        if (temperature >= 30) {

            tvClothesIcon.setText("👕");

            tvClothes.setText("短袖＋透氣衣物");

            tvAdvice.setText(
                    "天氣炎熱，建議穿著透氣衣物，"
                            + "注意防曬及補充水分。");

        } else if (temperature >= 25) {

            tvClothesIcon.setText("👕");

            tvClothes.setText("短袖＋輕便衣物");

            tvAdvice.setText(
                    "天氣溫暖，建議選擇舒適的輕便衣物。");

        } else if (temperature >= 20) {

            tvClothesIcon.setText("👔");

            tvClothes.setText("薄長袖＋薄外套");

            tvAdvice.setText(
                    "天氣舒適，建議攜帶薄外套，"
                            + "方便因應溫度變化。");

        } else if (temperature >= 15) {

            tvClothesIcon.setText("🧥");

            tvClothes.setText("長袖＋保暖外套");

            tvAdvice.setText(
                    "天氣偏涼，外出時建議穿著保暖衣物。");

        } else {

            tvClothesIcon.setText("🧣");

            tvClothes.setText("厚外套＋保暖衣物");

            tvAdvice.setText(
                    "天氣寒冷，建議加強保暖。");
        }
    }

    private void showRainAdvice(int rainProbability) {

        if (rainProbability < 0) {

            tvRain.setText("目前無降雨機率資料");

        } else if (rainProbability >= 70) {

            tvRain.setText(
                    "今日最高降雨機率：" + rainProbability
                            + "%\n降雨機率高，建議攜帶雨傘或雨衣。");

        } else if (rainProbability >= 40) {

            tvRain.setText(
                    "今日最高降雨機率：" + rainProbability
                            + "%\n可能下雨，建議攜帶折疊傘。");

        } else {

            tvRain.setText(
                    "今日最高降雨機率：" + rainProbability
                            + "%\n降雨機率較低，可視需求攜帶雨傘。");
        }
    }
}