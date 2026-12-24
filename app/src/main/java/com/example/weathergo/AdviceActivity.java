package com.example.weathergo;

import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.Locale;

public class AdviceActivity extends AppCompatActivity {

    private TextView tvCity;
    private TextView tvTemperature;
    private TextView tvClothesIcon;
    private TextView tvClothes;
    private TextView tvAdvice;
    private TextView tvRain;
    private TextView tvUv;
    private TextView tvLifestyle;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_advice);

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.main), (v, insets) -> {
                    Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                    int padding = (int) (20 * getResources().getDisplayMetrics().density);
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
        tvUv = findViewById(R.id.tvUv);
        tvLifestyle = findViewById(R.id.tvLifestyle);

        Button btnBack = findViewById(R.id.btnBack);
        AppSettings settings = new AppSettings(this);

        // 接收首頁傳送的資料
        String city = getIntent().getStringExtra("city");
        double temperature = getIntent().getDoubleExtra("temperature", Double.NaN);
        double feelsLike = getIntent().getDoubleExtra("feelsLike", temperature);
        int rainProbability = getIntent().getIntExtra("rainProbability", -1);
        double windSpeed = getIntent().getDoubleExtra("windSpeed", -1);
        double humidity = getIntent().getDoubleExtra("humidity", -1);
        double uvIndex = getIntent().getDoubleExtra("uvIndex", -1);
        double tempMax = getIntent().getDoubleExtra("tempMax", Double.NaN);
        double tempMin = getIntent().getDoubleExtra("tempMin", Double.NaN);

        tvCity.setText(city != null ? city : "");

        if (Double.isNaN(feelsLike)) {
            tvTemperature.setText("--°C");
            tvClothes.setText("暫無天氣資料");
            tvAdvice.setText("請返回首頁重新查詢");
        } else {
            tvTemperature.setText("體感 " + settings.formatTemp(feelsLike));
            showClothesAdvice(feelsLike, windSpeed, tempMax, tempMin);
        }

        showRainAdvice(rainProbability);
        showUvAdvice(uvIndex);
        showLifestyleAdvice(rainProbability, humidity, windSpeed, feelsLike);

        btnBack.setOnClickListener(v -> finish());
    }

    private void showClothesAdvice(double feelsLike, double windSpeed,
                                   double tempMax, double tempMin) {
        StringBuilder advice = new StringBuilder();

        if (feelsLike >= 30) {
            tvClothesIcon.setText("👕");
            tvClothes.setText("短袖＋透氣衣物");
            advice.append("天氣炎熱，建議穿著透氣吸汗衣物並多補充水分。");
        } else if (feelsLike >= 25) {
            tvClothesIcon.setText("👕");
            tvClothes.setText("短袖＋輕便衣物");
            advice.append("天氣溫暖，建議選擇舒適輕便的穿著。");
        } else if (feelsLike >= 20) {
            tvClothesIcon.setText("👔");
            tvClothes.setText("薄長袖＋薄外套");
            advice.append("天氣舒適，建議搭配薄外套因應室內外溫差。");
        } else if (feelsLike >= 15) {
            tvClothesIcon.setText("🧥");
            tvClothes.setText("長袖＋保暖外套");
            advice.append("天氣偏涼，外出建議穿著保暖外套。");
        } else {
            tvClothesIcon.setText("🧣");
            tvClothes.setText("厚外套＋保暖衣物");
            advice.append("天氣寒冷，請加強頸部與四肢保暖。");
        }

        if (windSpeed >= 25) {
            advice.append("\n🌬️ 目前風速較強（")
                    .append(String.format(Locale.TAIWAN, "%.1f", windSpeed))
                    .append(" km/h），建議加穿防風外套。");
        }

        if (!Double.isNaN(tempMax) && !Double.isNaN(tempMin) && (tempMax - tempMin) >= 8) {
            advice.append("\n🌡️ 今日日夜溫差較大（約 ")
                    .append(String.format(Locale.TAIWAN, "%.0f", tempMax - tempMin))
                    .append("°C），建議採洋蔥式穿搭。");
        }

        tvAdvice.setText(advice.toString());
    }

    private void showRainAdvice(int rainProbability) {
        if (rainProbability < 0) {
            tvRain.setText("目前無降雨機率資料");
        } else if (rainProbability >= 70) {
            tvRain.setText("今日最高降雨機率：" + rainProbability
                    + "%\n降雨機率高，建議攜帶雨傘或雨衣。");
        } else if (rainProbability >= 40) {
            tvRain.setText("今日最高降雨機率：" + rainProbability
                    + "%\n可能下雨，建議攜帶折疊傘。");
        } else {
            tvRain.setText("今日最高降雨機率：" + rainProbability
                    + "%\n降雨機率較低，可視需求攜帶雨傘。");
        }
    }

    private void showUvAdvice(double uvIndex) {
        if (uvIndex < 0) {
            tvUv.setText("目前無紫外線指數資料");
            return;
        }
        String level;
        String tip;
        if (uvIndex >= 11) {
            level = "危險級";
            tip = "盡量避免於正午長時間曝曬，務必擦防曬、戴帽與太陽眼鏡。";
        } else if (uvIndex >= 8) {
            level = "過量級";
            tip = "外出建議塗抹高係數防曬乳並配戴遮陽帽或撐傘。";
        } else if (uvIndex >= 6) {
            level = "高量級";
            tip = "白天戶外活動建議做好防曬措施，減少直曬時間。";
        } else if (uvIndex >= 3) {
            level = "中量級";
            tip = "長時間在戶外時建議適度防曬。";
        } else {
            level = "低量級";
            tip = "紫外線偏弱，一般外出無須特別防曬。";
        }
        tvUv.setText(String.format(Locale.TAIWAN,
                "今日最高紫外線指數：%.1f（%s）\n%s", uvIndex, level, tip));
    }

    private void showLifestyleAdvice(int rain, double humidity, double wind, double feelsLike) {
        String laundry;
        if (rain >= 40) {
            laundry = "不宜晾曬（可能下雨）";
        } else if (humidity >= 80) {
            laundry = "不易快乾（濕度偏高）";
        } else {
            laundry = "適合晾曬衣服";
        }

        String carWash;
        if (rain >= 40) {
            carWash = "不建議洗車（近期可能下雨）";
        } else if (wind >= 30) {
            carWash = "普通（風大易揚塵）";
        } else {
            carWash = "適合洗車";
        }

        String sport;
        if (rain >= 60) {
            sport = "建議改至室內運動";
        } else if (!Double.isNaN(feelsLike) && feelsLike >= 32) {
            sport = "天氣酷熱，建議傍晚再運動";
        } else if (!Double.isNaN(feelsLike) && feelsLike <= 10) {
            sport = "氣溫較低，運動前請充分暖身";
        } else {
            sport = "適合戶外慢跑或散步";
        }

        tvLifestyle.setText("👕 晾衣指數：" + laundry
                + "\n🚗 洗車指數：" + carWash
                + "\n🏃 運動指數：" + sport);
    }
}
