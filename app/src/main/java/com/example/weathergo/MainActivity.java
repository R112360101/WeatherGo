package com.example.weathergo;

import android.Manifest;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.airbnb.lottie.LottieAnimationView;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import org.json.JSONObject;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class MainActivity extends AppCompatActivity implements SensorEventListener {

    private SwipeRefreshLayout swipeRefresh;
    private ProgressBar progressBar;

    private Spinner spinnerCity;

    private TextView tvTemperature;
    private TextView tvActualTemperature;
    private TextView tvWeather;
    private TextView tvDetails;

    private LottieAnimationView weatherAnimation;

    private Button btnLocate;
    private MaterialButton btnToggleFavorite;
    private Button btnForecast;
    private Button btnAdvice;
    private Button btnFavorite;
    private MaterialButton btnSettings;

    private AppSettings settings;
    private SensorManager sensorManager;
    private Sensor lightSensor;
    private long lastLuxCheckTime = 0L;

    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private CollectionReference favoritesRef;
    private final Set<String> favoriteCities = new HashSet<>();

    private JSONObject weatherData;

    private double temperature;
    private double feelsLikeTemp = Double.NaN;
    private double windSpeedValue = -1;
    private double humidityValue = -1;
    private double uvIndexValue = -1;
    private double tempMaxValue = Double.NaN;
    private double tempMinValue = Double.NaN;
    private int rainProbability;

    private String loadedCity;
    private boolean isUsingGps = false;
    private boolean isSpinnerInitialized = false;

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestMultiplePermissions(),
                    result -> {
                        Boolean fine = result.getOrDefault(
                                Manifest.permission.ACCESS_FINE_LOCATION, false);
                        Boolean coarse = result.getOrDefault(
                                Manifest.permission.ACCESS_COARSE_LOCATION, false);

                        if (Boolean.TRUE.equals(fine) || Boolean.TRUE.equals(coarse)) {
                            fetchGpsWeather();
                        } else {
                            Toast.makeText(
                                    this,
                                    "未取得定位權限，改為查詢預設城市",
                                    Toast.LENGTH_SHORT
                            ).show();
                            loadWeather();
                        }
                    });

    private final String[] cities = {
            "台北市",
            "新北市",
            "桃園市",
            "新竹市",
            "台中市",
            "彰化市",
            "台南市",
            "高雄市",
            "花蓮市",
            "台東市"
    };

    private final double[] latitudes = {
            25.0330,
            25.0169,
            24.9937,
            24.8138,
            24.1477,
            24.0756,
            22.9999,
            22.6273,
            23.9911,
            22.7583
    };

    private final double[] longitudes = {
            121.5654,
            121.4628,
            121.3010,
            120.9675,
            120.6736,
            120.5423,
            120.2269,
            120.3014,
            121.6112,
            121.1444
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        NightModeHelper.apply(this);
        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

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

        // 綁定 XML 元件
        swipeRefresh = findViewById(R.id.swipeRefresh);
        progressBar = findViewById(R.id.progressBar);
        spinnerCity = findViewById(R.id.spinnerCity);

        tvTemperature = findViewById(R.id.tvTemperature);
        tvActualTemperature = findViewById(R.id.tvActualTemperature);
        tvWeather = findViewById(R.id.tvWeather);
        tvDetails = findViewById(R.id.tvDetails);

        weatherAnimation =
                findViewById(R.id.weatherAnimation);

        btnLocate = findViewById(R.id.btnLocate);
        btnToggleFavorite = findViewById(R.id.btnToggleFavorite);
        btnForecast = findViewById(R.id.btnForecast);
        btnAdvice = findViewById(R.id.btnAdvice);
        btnFavorite = findViewById(R.id.btnFavorite);
        btnSettings = findViewById(R.id.btnSettings);

        settings = new AppSettings(this);
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        if (sensorManager != null) {
            lightSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT);
        }

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        connectFavoriteDatabase();

        // 城市下拉選單
        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_spinner_item,
                        cities);

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item);

        spinnerCity.setAdapter(adapter);

        // 預設台中市
        spinnerCity.setSelection(4, false);

        // 切換城市時自動查詢天氣（跳過初始化時觸發的第一次事件）
        spinnerCity.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (!isSpinnerInitialized) {
                    isSpinnerInitialized = true;
                    return;
                }
                loadWeather();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        // 下拉刷新
        swipeRefresh.setColorSchemeColors(0xFF3476C5);
        swipeRefresh.setOnRefreshListener(() -> {
            if (isUsingGps) {
                requestGpsWeather();
            } else {
                loadWeather();
            }
        });

        // 使用目前位置（GPS）
        btnLocate.setOnClickListener(v -> requestGpsWeather());

        // 一鍵收藏 / 取消收藏目前城市
        btnToggleFavorite.setOnClickListener(v -> toggleCurrentCityFavorite());

        // 七日預報
        btnForecast.setOnClickListener(v -> showForecast());

        // 穿搭推薦
        btnAdvice.setOnClickListener(v -> showAdvice());

        // 收藏城市
        btnFavorite.setOnClickListener(v -> showFavorites());

        // 設定頁面
        btnSettings.setOnClickListener(v -> startActivity(
                new Intent(MainActivity.this, SettingsActivity.class)));

        if (settings.isReminderEnabled()) {
            DailyWeatherWorker.scheduleNext(this);
        }

        // 先嘗試顯示上次離線快取，讓啟動畫面立即有資訊
        tryShowCachedWeather(false);

        // APP 開啟時自動定位查詢，若無權限或失敗則 fallback 回預設城市
        requestGpsWeather();
    }

    @Override
    protected void onResume() {
        super.onResume();
        NightModeHelper.apply(this);
        if (lightSensor != null && sensorManager != null
                && settings.getThemeMode() == AppSettings.THEME_AUTO
                && settings.getAutoMode() == AppSettings.AUTO_LIGHT_SENSOR) {
            sensorManager.registerListener(this, lightSensor, SensorManager.SENSOR_DELAY_NORMAL);
        }
        if (weatherData != null && loadedCity != null) {
            renderWeatherJson(weatherData, loadedCity, false);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_LIGHT) {
            long now = System.currentTimeMillis();
            if (now - lastLuxCheckTime > 2000) {
                lastLuxCheckTime = now;
                NightModeHelper.applyByLux(this, event.values[0]);
            }
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    // 檢查並請求定位權限
    private void requestGpsWeather() {
        if (LocationHelper.hasLocationPermission(this)) {
            fetchGpsWeather();
        } else {
            locationPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    // 透過 LocationHelper.kt 取得目前位置並查詢天氣
    private void fetchGpsWeather() {
        setControlsEnabled(false);
        tvWeather.setText("正在取得目前位置...");

        LocationHelper.fetchCurrentLocation(this, new LocationHelper.LocationCallback() {
            @Override
            public void onSuccess(double latitude, double longitude, String placeName) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                isUsingGps = true;
                loadWeatherByCoords(latitude, longitude, placeName);
            }

            @Override
            public void onError(String message) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Toast.makeText(
                        MainActivity.this,
                        message + "，改為查詢預設城市",
                        Toast.LENGTH_SHORT
                ).show();
                loadWeather();
            }
        });
    }

    private void setControlsEnabled(boolean enabled) {
        btnLocate.setEnabled(enabled);
        spinnerCity.setEnabled(enabled);
        progressBar.setVisibility(enabled ? View.GONE : View.VISIBLE);
        if (enabled && swipeRefresh.isRefreshing()) {
            swipeRefresh.setRefreshing(false);
        }
    }

    // 依下拉選單查詢天氣 API
    private void loadWeather() {

        int position = spinnerCity.getSelectedItemPosition();

        double latitude = latitudes[position];
        double longitude = longitudes[position];

        String city = cities[position];
        isUsingGps = false;

        loadWeatherByCoords(latitude, longitude, city);
    }

    // 依經緯度查詢天氣 API
    private void loadWeatherByCoords(double latitude, double longitude, String city) {

        setControlsEnabled(false);

        tvWeather.setText("正在查詢天氣...");

        new Thread(() -> {

            try {

                JSONObject result =
                        WeatherApi.getWeather(latitude, longitude);

                JSONObject daily = result.getJSONObject("daily");
                String sunriseRaw = daily.has("sunrise")
                        ? daily.getJSONArray("sunrise").optString(0, "")
                        : "";
                String sunsetRaw = daily.has("sunset")
                        ? daily.getJSONArray("sunset").optString(0, "")
                        : "";
                String sunriseTime = formatTimeOnly(sunriseRaw);
                String sunsetTime = formatTimeOnly(sunsetRaw);

                runOnUiThread(() -> {

                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    settings.saveWeatherCache(
                            city,
                            latitude,
                            longitude,
                            result.toString(),
                            sunriseTime,
                            sunsetTime
                    );

                    renderWeatherJson(result, city, false);
                    NightModeHelper.apply(this);
                    setControlsEnabled(true);

                    Toast.makeText(
                            this,
                            "天氣更新成功",
                            Toast.LENGTH_SHORT
                    ).show();
                });

            } catch (Exception e) {

                runOnUiThread(() -> {

                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    boolean shownCache = tryShowCachedWeather(true);
                    if (!shownCache) {
                        weatherData = null;
                        tvTemperature.setText("--°C");
                        tvActualTemperature.setText("實際氣溫：--°C");
                        weatherAnimation.setAnimation(R.raw.weather_cloudy);
                        weatherAnimation.playAnimation();
                        tvDetails.setText("目前無天氣資料");
                        tvWeather.setText("天氣查詢失敗");
                        Toast.makeText(
                                this,
                                "天氣查詢失敗，請確認網路連線",
                                Toast.LENGTH_LONG
                        ).show();
                    }

                    setControlsEnabled(true);
                });
            }

        }).start();
    }

    private boolean tryShowCachedWeather(boolean showToast) {
        String cachedJson = settings.getCachedJson();
        if (cachedJson == null || cachedJson.isEmpty()) {
            return false;
        }
        try {
            JSONObject cachedObj = new JSONObject(cachedJson);
            String cachedCity = settings.getCachedCity();
            renderWeatherJson(cachedObj, cachedCity, true);
            if (showToast) {
                Toast.makeText(this, "無法連線，已顯示離線快取", Toast.LENGTH_LONG).show();
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private void renderWeatherJson(JSONObject result, String city, boolean isOfflineCache) {
        try {
            JSONObject current = result.getJSONObject("current");
            JSONObject daily = result.getJSONObject("daily");

            double temp = current.getDouble("temperature_2m");
            double humidity = current.getDouble("relative_humidity_2m");
            double wind = current.getDouble("wind_speed_10m");
            double feelsLike = current.getDouble("apparent_temperature");
            int code = current.getInt("weather_code");

            int rain = daily.getJSONArray("precipitation_probability_max").optInt(0, -1);
            double uvIndex = daily.has("uv_index_max")
                    ? daily.getJSONArray("uv_index_max").optDouble(0, -1)
                    : -1;
            double tempMax = daily.has("temperature_2m_max")
                    ? daily.getJSONArray("temperature_2m_max").optDouble(0, Double.NaN)
                    : Double.NaN;
            double tempMin = daily.has("temperature_2m_min")
                    ? daily.getJSONArray("temperature_2m_min").optDouble(0, Double.NaN)
                    : Double.NaN;

            String sunriseRaw = daily.has("sunrise")
                    ? daily.getJSONArray("sunrise").optString(0, "")
                    : "";
            String sunsetRaw = daily.has("sunset")
                    ? daily.getJSONArray("sunset").optString(0, "")
                    : "";
            String sunriseTime = formatTimeOnly(sunriseRaw);
            String sunsetTime = formatTimeOnly(sunsetRaw);

            weatherData = result;
            temperature = temp;
            feelsLikeTemp = feelsLike;
            windSpeedValue = wind;
            humidityValue = humidity;
            uvIndexValue = uvIndex;
            tempMaxValue = tempMax;
            tempMinValue = tempMin;
            rainProbability = rain;
            loadedCity = city;

            updateFavoriteButtonState();

            tvTemperature.setText(settings.formatTemp(feelsLike));
            tvActualTemperature.setText("實際氣溫：" + settings.formatTemp(temp));
            tvWeather.setText(city + "・" + getWeatherName(code)
                    + (isOfflineCache ? "（離線快取）" : ""));

            updateWeatherAnimation(code);

            String rainText = rain >= 0 ? rain + "%" : "無資料";
            String uvText = uvIndex >= 0
                    ? String.format(Locale.TAIWAN, "%.1f", uvIndex)
                    : "無資料";

            tvDetails.setText(
                    "濕度：" + humidity + "%\n"
                            + "風速：" + wind + " km/h\n"
                            + "今日最高降雨機率：" + rainText + "\n"
                            + "今日最高紫外線：" + uvText + "\n"
                            + "日出：" + sunriseTime + "  ｜  日落：" + sunsetTime
            );
        } catch (Exception ignored) {
        }
    }

    // 檢查目前是否具有有效天氣資料
    private boolean checkWeather() {

        if (weatherData == null
                || (!isUsingGps && !spinnerCity.getSelectedItem()
                        .toString().equals(loadedCity))
                || !spinnerCity.isEnabled()) {

            Toast.makeText(
                    this,
                    "請先查詢目前選擇的城市",
                    Toast.LENGTH_SHORT
            ).show();

            return false;
        }

        return true;
    }

    // 開啟七日預報頁面
    private void showForecast() {

        if (!checkWeather()) {
            return;
        }

        Intent intent = new Intent(
                MainActivity.this,
                ForecastActivity.class
        );

        intent.putExtra("city", loadedCity);

        intent.putExtra(
                "weatherData",
                weatherData.toString()
        );

        startActivity(intent);
    }

    // 開啟穿搭推薦頁面
    private void showAdvice() {

        if (!checkWeather()) {
            return;
        }

        Intent intent = new Intent(
                MainActivity.this,
                AdviceActivity.class
        );

        intent.putExtra("city", loadedCity);
        intent.putExtra("temperature", temperature);
        intent.putExtra("feelsLike", feelsLikeTemp);
        intent.putExtra("rainProbability", rainProbability);
        intent.putExtra("windSpeed", windSpeedValue);
        intent.putExtra("humidity", humidityValue);
        intent.putExtra("uvIndex", uvIndexValue);
        intent.putExtra("tempMax", tempMaxValue);
        intent.putExtra("tempMin", tempMinValue);

        startActivity(intent);
    }

    // 連線 Firebase 並即時同步收藏城市集合
    private void connectFavoriteDatabase() {
        if (auth.getCurrentUser() != null) {
            listenFavorites();
        } else {
            auth.signInAnonymously()
                    .addOnSuccessListener(this, result -> listenFavorites());
        }
    }

    private void listenFavorites() {
        if (auth.getCurrentUser() == null) {
            return;
        }
        String uid = auth.getCurrentUser().getUid();
        favoritesRef = db.collection("users")
                .document(uid)
                .collection("favorites");

        favoritesRef.addSnapshotListener(this, (snapshots, e) -> {
            if (e != null || snapshots == null) {
                return;
            }
            favoriteCities.clear();
            for (QueryDocumentSnapshot doc : snapshots) {
                String city = doc.getString("city");
                if (city != null) {
                    favoriteCities.add(city);
                }
            }
            updateFavoriteButtonState();
        });
    }

    private String getCurrentCityName() {
        if (loadedCity != null && !loadedCity.isEmpty()) {
            return loadedCity;
        }
        return spinnerCity.getSelectedItem().toString();
    }

    private void updateFavoriteButtonState() {
        if (btnToggleFavorite == null) {
            return;
        }
        boolean isFav = favoriteCities.contains(getCurrentCityName());
        if (isFav) {
            btnToggleFavorite.setIconResource(android.R.drawable.btn_star_big_on);
            btnToggleFavorite.setBackgroundTintList(ColorStateList.valueOf(0xFFFFB703));
            btnToggleFavorite.setIconTint(ColorStateList.valueOf(0xFFFFFFFF));
        } else {
            btnToggleFavorite.setIconResource(android.R.drawable.btn_star_big_off);
            btnToggleFavorite.setBackgroundTintList(
                    ColorStateList.valueOf(ContextCompat.getColor(this, R.color.btn_neutral_bg)));
            btnToggleFavorite.setIconTint(
                    ColorStateList.valueOf(ContextCompat.getColor(this, R.color.text_primary)));
        }
    }

    private void toggleCurrentCityFavorite() {
        if (favoritesRef == null) {
            Toast.makeText(this, "正在連線收藏資料庫，請稍後再試", Toast.LENGTH_SHORT).show();
            return;
        }
        String city = getCurrentCityName();
        btnToggleFavorite.setEnabled(false);

        if (favoriteCities.contains(city)) {
            favoritesRef.document(city)
                    .delete()
                    .addOnSuccessListener(this, unused -> {
                        btnToggleFavorite.setEnabled(true);
                        Toast.makeText(this, "已取消收藏 " + city, Toast.LENGTH_SHORT).show();
                    })
                    .addOnFailureListener(this, e -> {
                        btnToggleFavorite.setEnabled(true);
                        Toast.makeText(this, "取消收藏失敗：" + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
        } else {
            Map<String, Object> data = new HashMap<>();
            data.put("city", city);
            favoritesRef.document(city)
                    .set(data)
                    .addOnSuccessListener(this, unused -> {
                        btnToggleFavorite.setEnabled(true);
                        Toast.makeText(this, "已收藏 " + city, Toast.LENGTH_SHORT).show();
                    })
                    .addOnFailureListener(this, e -> {
                        btnToggleFavorite.setEnabled(true);
                        Toast.makeText(this, "收藏失敗：" + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
        }
    }

    // 開啟 Firebase 收藏頁面
    private void showFavorites() {

        Intent intent = new Intent(
                MainActivity.this,
                FavoriteActivity.class
        );

        intent.putExtra(
                "city",
                spinnerCity.getSelectedItem().toString()
        );

        startActivity(intent);
    }

    // 擷取 ISO 時間字串中的 HH:mm
    private String formatTimeOnly(String isoTime) {
        if (isoTime == null || isoTime.isEmpty()) {
            return "--";
        }
        int tIndex = isoTime.indexOf('T');
        if (tIndex >= 0 && tIndex + 1 < isoTime.length()) {
            return isoTime.substring(tIndex + 1);
        }
        return isoTime;
    }

    // 天氣代碼轉換成中文
    private String getWeatherName(int code) {

        if (code == 0) return "晴天";
        if (code == 1) return "晴時多雲";
        if (code == 2) return "多雲";
        if (code == 3) return "陰天";

        if (code == 45 || code == 48) return "霧";

        if (code >= 51 && code <= 57) return "毛毛雨";
        if (code >= 61 && code <= 67) return "下雨";
        if (code >= 71 && code <= 77) return "下雪";
        if (code >= 80 && code <= 82) return "陣雨";
        if (code == 85 || code == 86) return "陣雪";

        if (code >= 95 && code <= 99) return "雷雨";

        return "未知天氣";
    }

    // 根據天氣代碼切換 Lottie 動畫
    private void updateWeatherAnimation(int code) {

        if (code == 0) {

            // 晴天
            weatherAnimation.setAnimation(
                    R.raw.weather_sunny);

        } else if ((code >= 51 && code <= 67)
                || (code >= 80 && code <= 82)
                || (code >= 95 && code <= 99)) {

            // 下雨及雷雨
            weatherAnimation.setAnimation(
                    R.raw.weather_rainy);

        } else {

            // 多雲、陰天及其他天氣
            weatherAnimation.setAnimation(
                    R.raw.weather_cloudy);
        }

        // 無限循環播放
        weatherAnimation.setRepeatCount(-1);

        weatherAnimation.playAnimation();
    }
}