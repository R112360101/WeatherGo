package com.example.weathergo;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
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
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class MainActivity extends AppCompatActivity implements SensorEventListener {

    private SwipeRefreshLayout swipeRefresh;
    private ProgressBar progressBar;
    private Spinner spinnerCity;

    private TextView tvPageIndicatorText;
    private LinearLayout layoutPageDots;
    private ViewPager2 weatherViewPager;
    private WeatherPagerAdapter pagerAdapter;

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
    private final List<FavoriteCity> orderedFavorites = new ArrayList<>();
    private final List<WeatherPageItem> pages = new ArrayList<>();
    private final Map<String, JSONObject> cityWeatherCache = new HashMap<>();

    private boolean isUsingGps = false;
    private boolean isSpinnerInitialized = false;
    private boolean suppressSpinnerSelection = false;
    private String pendingJumpCity = null;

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
                            loadPrimarySelectedCity();
                        }
                    });

    private final ActivityResultLauncher<Intent> favoriteActivityLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                            String selectedCity = result.getData()
                                    .getStringExtra(FavoriteActivity.EXTRA_SELECTED_CITY);
                            if (selectedCity != null && !selectedCity.isEmpty()) {
                                jumpToFavoriteCity(selectedCity);
                            }
                        }
                    });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        NightModeHelper.apply(this);
        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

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

        // 綁定 XML 元件
        swipeRefresh = findViewById(R.id.swipeRefresh);
        progressBar = findViewById(R.id.progressBar);
        spinnerCity = findViewById(R.id.spinnerCity);
        tvPageIndicatorText = findViewById(R.id.tvPageIndicatorText);
        layoutPageDots = findViewById(R.id.layoutPageDots);
        weatherViewPager = findViewById(R.id.weatherViewPager);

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

        // 初始化第 0 頁（目前位置／下拉選單主頁）
        int defaultIdx = CityCatalog.DEFAULT_INDEX;
        pages.add(new WeatherPageItem(
                true,
                CityCatalog.CITIES[defaultIdx],
                CityCatalog.LATITUDES[defaultIdx],
                CityCatalog.LONGITUDES[defaultIdx]
        ));

        pagerAdapter = new WeatherPagerAdapter(pages, settings);
        weatherViewPager.setAdapter(pagerAdapter);
        weatherViewPager.setOffscreenPageLimit(1);

        weatherViewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageScrollStateChanged(int state) {
                // 左右滑動期間停用下拉刷新，避免手勢衝突
                swipeRefresh.setEnabled(state == ViewPager2.SCROLL_STATE_IDLE);
            }

            @Override
            public void onPageSelected(int position) {
                updatePageIndicator();
                updateFavoriteButtonState();

                if (position >= 0 && position < pages.size()) {
                    WeatherPageItem page = pages.get(position);
                    int cityIdx = CityCatalog.findCityIndex(page.city);
                    if (cityIdx >= 0 && spinnerCity.getSelectedItemPosition() != cityIdx) {
                        suppressSpinnerSelection = true;
                        spinnerCity.setSelection(cityIdx, false);
                        // 防呆：若系統未觸發 onItemSelected，確保旗標不卡在 true
                        spinnerCity.post(() -> suppressSpinnerSelection = false);
                    }
                    if (!page.isPrimary && page.weatherJson == null && !page.isLoading) {
                        loadWeatherForPage(page, false);
                    }
                }
            }
        });

        // 城市下拉選單
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                CityCatalog.CITIES);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerCity.setAdapter(adapter);
        spinnerCity.setSelection(defaultIdx, false);

        spinnerCity.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (!isSpinnerInitialized) {
                    isSpinnerInitialized = true;
                    return;
                }
                if (suppressSpinnerSelection) {
                    suppressSpinnerSelection = false;
                    return;
                }
                isUsingGps = false;
                WeatherPageItem primary = pages.get(0);
                primary.city = CityCatalog.CITIES[position];
                primary.lat = CityCatalog.LATITUDES[position];
                primary.lon = CityCatalog.LONGITUDES[position];
                if (weatherViewPager.getCurrentItem() != 0) {
                    weatherViewPager.setCurrentItem(0, true);
                }
                loadWeatherForPage(primary, true);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        // 下拉刷新
        swipeRefresh.setColorSchemeColors(0xFF3476C5);
        swipeRefresh.setOnRefreshListener(() -> {
            WeatherPageItem current = getCurrentPage();
            if (current.isPrimary && isUsingGps) {
                requestGpsWeather();
            } else {
                loadWeatherForPage(current, true);
            }
        });

        // 使用目前位置（GPS）
        btnLocate.setOnClickListener(v -> {
            if (weatherViewPager.getCurrentItem() != 0) {
                weatherViewPager.setCurrentItem(0, true);
            }
            requestGpsWeather();
        });

        // 一鍵收藏 / 取消收藏目前分頁城市
        btnToggleFavorite.setOnClickListener(v -> toggleCurrentCityFavorite());

        // 七日預報
        btnForecast.setOnClickListener(v -> showForecast());

        // 穿搭推薦
        btnAdvice.setOnClickListener(v -> showAdvice());

        // 收藏城市管理頁面
        btnFavorite.setOnClickListener(v -> showFavorites());

        // 設定頁面
        btnSettings.setOnClickListener(v -> startActivity(
                new Intent(MainActivity.this, SettingsActivity.class)));

        if (settings.isReminderEnabled()) {
            DailyWeatherWorker.scheduleNext(this);
        }

        // Firebase 即時同步收藏順序與清單
        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        connectFavoriteDatabase();

        updatePageIndicator();
        updateFavoriteButtonState();

        // 先顯示上次離線快取，讓啟動畫面立即有資訊
        tryShowCachedWeatherForPrimary(false);

        // APP 開啟時自動定位查詢，若無權限或失敗則 fallback 回預設城市
        requestGpsWeather();
    }

    @SuppressLint("NotifyDataSetChanged")
    @Override
    protected void onResume() {
        super.onResume();
        NightModeHelper.apply(this);
        if (lightSensor != null && sensorManager != null
                && settings.getThemeMode() == AppSettings.THEME_AUTO
                && settings.getAutoMode() == AppSettings.AUTO_LIGHT_SENSOR) {
            sensorManager.registerListener(this, lightSensor, SensorManager.SENSOR_DELAY_NORMAL);
        }
        // 從設定頁返回後即時刷新所有分頁的溫度單位（°C / °F）
        pagerAdapter.notifyDataSetChanged();
        // 從收藏頁返回後主動向 Firestore 同步最新收藏順序與刪除狀態
        refreshFavoritesFromFirestore();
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

    private WeatherPageItem getCurrentPage() {
        int pos = weatherViewPager.getCurrentItem();
        if (pos >= 0 && pos < pages.size()) {
            return pages.get(pos);
        }
        return pages.get(0);
    }

    private void jumpToFavoriteCity(String city) {
        for (int i = 1; i < pages.size(); i++) {
            if (city.equals(pages.get(i).city)) {
                pendingJumpCity = null;
                weatherViewPager.setCurrentItem(i, true);
                return;
            }
        }
        pendingJumpCity = city;
    }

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

    private void fetchGpsWeather() {
        setControlsEnabled(false);
        WeatherPageItem primary = pages.get(0);
        primary.isLoading = true;
        pagerAdapter.notifyItemChanged(0);

        LocationHelper.fetchCurrentLocation(this, new LocationHelper.LocationCallback() {
            @Override
            public void onSuccess(double latitude, double longitude, String placeName) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                isUsingGps = true;
                primary.city = placeName;
                primary.lat = latitude;
                primary.lon = longitude;
                updatePageIndicator();
                updateFavoriteButtonState();
                loadWeatherForPage(primary, true);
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
                loadPrimarySelectedCity();
            }
        });
    }

    private void loadPrimarySelectedCity() {
        int position = spinnerCity.getSelectedItemPosition();
        if (position < 0 || position >= CityCatalog.CITIES.length) {
            position = CityCatalog.DEFAULT_INDEX;
        }
        isUsingGps = false;
        WeatherPageItem primary = pages.get(0);
        primary.city = CityCatalog.CITIES[position];
        primary.lat = CityCatalog.LATITUDES[position];
        primary.lon = CityCatalog.LONGITUDES[position];
        loadWeatherForPage(primary, true);
    }

    private void setControlsEnabled(boolean enabled) {
        btnLocate.setEnabled(enabled);
        spinnerCity.setEnabled(enabled);
        progressBar.setVisibility(enabled ? View.GONE : View.VISIBLE);
        if (enabled && swipeRefresh.isRefreshing()) {
            swipeRefresh.setRefreshing(false);
        }
    }

    private void loadWeatherForPage(WeatherPageItem page, boolean showResultToast) {
        if (page == null) {
            return;
        }
        final String targetCity = page.city;
        final double lat = page.lat;
        final double lon = page.lon;
        final boolean isPrimary = page.isPrimary;

        if (!isPrimary && !showResultToast) {
            JSONObject cached = cityWeatherCache.get(targetCity);
            if (cached != null) {
                page.applyJson(cached, false);
                notifyPageChanged(page);
                return;
            }
        }

        page.isLoading = true;
        page.isError = false;
        notifyPageChanged(page);
        if (page == getCurrentPage()) {
            setControlsEnabled(false);
        }

        new Thread(() -> {
            try {
                JSONObject result = WeatherApi.getWeather(lat, lon);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    cityWeatherCache.put(targetCity, result);
                    page.applyJson(result, false);

                    if (isPrimary) {
                        settings.saveWeatherCache(
                                targetCity,
                                lat,
                                lon,
                                result.toString(),
                                page.sunriseTime,
                                page.sunsetTime
                        );
                        NightModeHelper.apply(this);
                    }

                    notifyPageChanged(page);
                    if (page == getCurrentPage()) {
                        setControlsEnabled(true);
                        updateFavoriteButtonState();
                        if (showResultToast) {
                            Toast.makeText(this, "天氣更新成功", Toast.LENGTH_SHORT).show();
                        }
                    } else if (swipeRefresh.isRefreshing()) {
                        swipeRefresh.setRefreshing(false);
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    page.isLoading = false;
                    boolean shownCache = false;
                    if (isPrimary) {
                        shownCache = tryShowCachedWeatherForPrimary(showResultToast);
                    }
                    if (!shownCache) {
                        page.isError = true;
                        notifyPageChanged(page);
                        if (page == getCurrentPage() && showResultToast) {
                            Toast.makeText(
                                    this,
                                    "天氣查詢失敗，請確認網路連線",
                                    Toast.LENGTH_LONG
                            ).show();
                        }
                    }
                    if (page == getCurrentPage()) {
                        setControlsEnabled(true);
                    } else if (swipeRefresh.isRefreshing()) {
                        swipeRefresh.setRefreshing(false);
                    }
                });
            }
        }).start();
    }

    private void notifyPageChanged(WeatherPageItem targetPage) {
        int index = pages.indexOf(targetPage);
        if (index >= 0) {
            pagerAdapter.notifyItemChanged(index);
        }
    }

    private boolean tryShowCachedWeatherForPrimary(boolean showToast) {
        String cachedJson = settings.getCachedJson();
        if (cachedJson == null || cachedJson.isEmpty()) {
            return false;
        }
        try {
            JSONObject cachedObj = new JSONObject(cachedJson);
            String cachedCity = settings.getCachedCity();
            WeatherPageItem primary = pages.get(0);
            primary.city = cachedCity;
            primary.applyJson(cachedObj, true);
            pagerAdapter.notifyItemChanged(0);
            updateFavoriteButtonState();
            if (showToast) {
                Toast.makeText(this, "無法連線，已顯示離線快取", Toast.LENGTH_LONG).show();
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private boolean checkWeather() {
        WeatherPageItem current = getCurrentPage();
        if (current.weatherJson == null) {
            Toast.makeText(this, "請等待目前城市天氣載入完成", Toast.LENGTH_SHORT).show();
            return false;
        }
        return true;
    }

    private void showForecast() {
        if (!checkWeather()) {
            return;
        }
        WeatherPageItem current = getCurrentPage();
        Intent intent = new Intent(MainActivity.this, ForecastActivity.class);
        intent.putExtra("city", current.city);
        intent.putExtra("weatherData", current.weatherJson.toString());
        startActivity(intent);
    }

    private void showAdvice() {
        if (!checkWeather()) {
            return;
        }
        WeatherPageItem current = getCurrentPage();
        Intent intent = new Intent(MainActivity.this, AdviceActivity.class);
        intent.putExtra("city", current.city);
        intent.putExtra("temperature", current.temperature);
        intent.putExtra("feelsLike", current.feelsLike);
        intent.putExtra("rainProbability", current.rainProbability);
        intent.putExtra("windSpeed", current.windSpeed);
        intent.putExtra("humidity", current.humidity);
        intent.putExtra("uvIndex", current.uvIndex);
        intent.putExtra("tempMax", current.tempMax);
        intent.putExtra("tempMin", current.tempMin);
        startActivity(intent);
    }

    // 連線 Firebase 並即時同步已排序的收藏城市清單
    private void connectFavoriteDatabase() {
        if (auth.getCurrentUser() != null) {
            listenFavorites();
        } else {
            auth.signInAnonymously()
                    .addOnSuccessListener(this, result -> listenFavorites())
                    .addOnFailureListener(this, e -> Toast.makeText(
                            this,
                            "收藏資料庫連線失敗：" + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show());
        }
    }

    @SuppressLint("NotifyDataSetChanged")
    private void rebuildFavoritePages() {
        // 記住更新前正在檢視的頁面，盡量保持位置不跳動
        int oldPos = weatherViewPager.getCurrentItem();
        String previousCity = (oldPos > 0 && oldPos < pages.size())
                ? pages.get(oldPos).city
                : null;

        // 重建分頁：第 0 頁永遠保留主頁狀態，後續依收藏排序排列
        WeatherPageItem primary = pages.get(0);
        pages.clear();
        pages.add(primary);

        for (FavoriteCity fav : orderedFavorites) {
            double[] coords = CityCatalog.resolveCoords(fav.city, fav.lat, fav.lon);
            WeatherPageItem favPage = new WeatherPageItem(false, fav.city, coords[0], coords[1]);
            JSONObject cached = cityWeatherCache.get(fav.city);
            if (cached != null) {
                favPage.applyJson(cached, false);
            } else if (primary.city != null && primary.city.equals(fav.city) && primary.weatherJson != null) {
                favPage.applyJson(primary.weatherJson, primary.isOfflineCache);
            }
            pages.add(favPage);
        }

        pagerAdapter.notifyDataSetChanged();

        int targetPos = 0;
        if (pendingJumpCity != null) {
            for (int i = 1; i < pages.size(); i++) {
                if (pendingJumpCity.equals(pages.get(i).city)) {
                    targetPos = i;
                    pendingJumpCity = null;
                    break;
                }
            }
        } else if (previousCity != null) {
            boolean found = false;
            for (int i = 1; i < pages.size(); i++) {
                if (previousCity.equals(pages.get(i).city)) {
                    targetPos = i;
                    found = true;
                    break;
                }
            }
            if (!found) {
                targetPos = Math.min(oldPos, pages.size() - 1);
            }
        }

        if (weatherViewPager.getCurrentItem() != targetPos) {
            weatherViewPager.setCurrentItem(targetPos, false);
        }

        updatePageIndicator();
        updateFavoriteButtonState();

        WeatherPageItem current = getCurrentPage();
        if (!current.isPrimary && current.weatherJson == null && !current.isLoading) {
            loadWeatherForPage(current, false);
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
            if (e != null) {
                Toast.makeText(
                        this,
                        "收藏同步失敗：" + e.getMessage(),
                        Toast.LENGTH_SHORT
                ).show();
                return;
            }
            if (snapshots == null) {
                return;
            }
            applyFavoriteSnapshots(snapshots);
        });
    }

    private void refreshFavoritesFromFirestore() {
        if (favoritesRef == null) {
            return;
        }
        favoritesRef.get()
                .addOnSuccessListener(this, this::applyFavoriteSnapshots);
    }

    private void applyFavoriteSnapshots(com.google.firebase.firestore.QuerySnapshot snapshots) {
        if (snapshots == null) {
            return;
        }
        List<FavoriteCity> loaded = new ArrayList<>();
        favoriteCities.clear();
        for (QueryDocumentSnapshot doc : snapshots) {
            FavoriteCity fav = FavoriteCity.fromDocument(doc);
            if (fav != null) {
                loaded.add(fav);
                favoriteCities.add(fav.city);
            }
        }
        FavoriteCity.sortList(loaded);

        orderedFavorites.clear();
        orderedFavorites.addAll(loaded);

        rebuildFavoritePages();
    }

    private void updatePageIndicator() {
        int total = pages.size();
        int currentPos = weatherViewPager.getCurrentItem();
        if (currentPos >= total) {
            currentPos = Math.max(0, total - 1);
        }

        if (total <= 1) {
            tvPageIndicatorText.setText("目前位置／自選（收藏城市後可左右滑動切換）");
        } else if (currentPos == 0) {
            tvPageIndicatorText.setText("目前位置／自選・左滑查看收藏（1 / " + total + "）");
        } else {
            tvPageIndicatorText.setText("收藏第 " + currentPos + " 順位（"
                    + (currentPos + 1) + " / " + total + "）");
        }

        layoutPageDots.removeAllViews();
        float density = getResources().getDisplayMetrics().density;
        int activeColor = 0xFF3476C5;
        int inactiveColor = ContextCompat.getColor(this, R.color.divider_color);

        for (int i = 0; i < total; i++) {
            View dot = new View(this);
            boolean isActive = (i == currentPos);
            int widthPx = (int) ((isActive ? 18 : 7) * density);
            int heightPx = (int) (7 * density);
            int marginPx = (int) (3 * density);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(widthPx, heightPx);
            lp.setMargins(marginPx, 0, marginPx, 0);
            dot.setLayoutParams(lp);

            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.RECTANGLE);
            bg.setCornerRadius(heightPx / 2f);
            bg.setColor(isActive ? activeColor : inactiveColor);
            dot.setBackground(bg);

            layoutPageDots.addView(dot);
        }
    }

    private void updateFavoriteButtonState() {
        if (btnToggleFavorite == null) {
            return;
        }
        String city = getCurrentPage().city;
        boolean isFav = city != null && favoriteCities.contains(city);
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
        WeatherPageItem current = getCurrentPage();
        String city = current.city;
        if (city == null || city.isEmpty()) {
            return;
        }
        btnToggleFavorite.setEnabled(false);

        if (favoriteCities.contains(city)) {
            favoritesRef.document(city)
                    .delete()
                    .addOnSuccessListener(this, unused -> {
                        btnToggleFavorite.setEnabled(true);
                        favoriteCities.remove(city);
                        for (int i = orderedFavorites.size() - 1; i >= 0; i--) {
                            if (city.equals(orderedFavorites.get(i).city)) {
                                orderedFavorites.remove(i);
                            }
                        }
                        rebuildFavoritePages();
                        Toast.makeText(this, "已取消收藏 " + city, Toast.LENGTH_SHORT).show();
                    })
                    .addOnFailureListener(this, e -> {
                        btnToggleFavorite.setEnabled(true);
                        Toast.makeText(this, "取消收藏失敗：" + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
        } else {
            int nextOrder = orderedFavorites.size();
            Map<String, Object> data = new HashMap<>();
            data.put("city", city);
            data.put("order", nextOrder);
            data.put("lat", current.lat);
            data.put("lon", current.lon);
            if (current.weatherJson != null) {
                cityWeatherCache.put(city, current.weatherJson);
            }
            favoritesRef.document(city)
                    .set(data)
                    .addOnSuccessListener(this, unused -> {
                        btnToggleFavorite.setEnabled(true);
                        if (!favoriteCities.contains(city)) {
                            favoriteCities.add(city);
                            orderedFavorites.add(new FavoriteCity(city, nextOrder, current.lat, current.lon));
                            FavoriteCity.sortList(orderedFavorites);
                            rebuildFavoritePages();
                        }
                        Toast.makeText(this, "已收藏 " + city, Toast.LENGTH_SHORT).show();
                    })
                    .addOnFailureListener(this, e -> {
                        btnToggleFavorite.setEnabled(true);
                        Toast.makeText(this, "收藏失敗：" + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
        }
    }

    private void showFavorites() {
        Intent intent = new Intent(MainActivity.this, FavoriteActivity.class);
        intent.putExtra("city", getCurrentPage().city);
        favoriteActivityLauncher.launch(intent);
    }
}
