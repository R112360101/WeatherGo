package com.example.weathergo;

import android.Manifest;
import android.app.TimePickerDialog;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.SeekBar;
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

import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.Locale;

public class SettingsActivity extends AppCompatActivity {

    private AppSettings settings;

    private LinearLayout layoutAutoOptions;
    private LinearLayout layoutLightThreshold;
    private LinearLayout layoutCustomTime;
    private TextView tvLightThreshold;
    private MaterialButton btnDarkStart;
    private MaterialButton btnDarkEnd;
    private MaterialButton btnReminderTime;
    private MaterialSwitch switchReminder;

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestPermission(),
                    granted -> {
                        if (Boolean.TRUE.equals(granted)) {
                            settings.setReminderEnabled(true);
                            DailyWeatherWorker.scheduleNext(this);
                            Toast.makeText(this, "已啟用每日天氣提醒", Toast.LENGTH_SHORT).show();
                        } else {
                            switchReminder.setChecked(false);
                            settings.setReminderEnabled(false);
                            Toast.makeText(this, "未取得通知權限，無法啟用提醒", Toast.LENGTH_SHORT).show();
                        }
                    });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_settings);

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

        settings = new AppSettings(this);

        RadioGroup rgThemeMode = findViewById(R.id.rgThemeMode);
        RadioGroup rgAutoMode = findViewById(R.id.rgAutoMode);
        layoutAutoOptions = findViewById(R.id.layoutAutoOptions);
        layoutLightThreshold = findViewById(R.id.layoutLightThreshold);
        layoutCustomTime = findViewById(R.id.layoutCustomTime);
        tvLightThreshold = findViewById(R.id.tvLightThreshold);
        SeekBar seekLightThreshold = findViewById(R.id.seekLightThreshold);
        btnDarkStart = findViewById(R.id.btnDarkStart);
        btnDarkEnd = findViewById(R.id.btnDarkEnd);

        switchReminder = findViewById(R.id.switchReminder);
        btnReminderTime = findViewById(R.id.btnReminderTime);
        MaterialButton btnTestNotify = findViewById(R.id.btnTestNotify);

        MaterialSwitch switchFahrenheit = findViewById(R.id.switchFahrenheit);
        MaterialSwitch switchCache = findViewById(R.id.switchCache);
        MaterialButton btnClearCache = findViewById(R.id.btnClearCache);
        MaterialButton btnBack = findViewById(R.id.btnBack);

        // 初始化主題選項
        int themeMode = settings.getThemeMode();
        if (themeMode == AppSettings.THEME_LIGHT) {
            rgThemeMode.check(R.id.rbThemeLight);
        } else if (themeMode == AppSettings.THEME_DARK) {
            rgThemeMode.check(R.id.rbThemeDark);
        } else if (themeMode == AppSettings.THEME_AUTO) {
            rgThemeMode.check(R.id.rbThemeAuto);
        } else {
            rgThemeMode.check(R.id.rbThemeSystem);
        }

        int autoMode = settings.getAutoMode();
        if (autoMode == AppSettings.AUTO_LIGHT_SENSOR) {
            rgAutoMode.check(R.id.rbAutoSensor);
        } else if (autoMode == AppSettings.AUTO_CUSTOM_TIME) {
            rgAutoMode.check(R.id.rbAutoCustom);
        } else {
            rgAutoMode.check(R.id.rbAutoSunset);
        }

        updateAutoVisibility(themeMode, autoMode);

        int threshold = settings.getLightThreshold();
        seekLightThreshold.setProgress(Math.min(threshold, 200));
        tvLightThreshold.setText("感光門檻：" + threshold + " lux");
        updateTimeButtons();

        rgThemeMode.setOnCheckedChangeListener((group, checkedId) -> {
            int mode = AppSettings.THEME_SYSTEM;
            if (checkedId == R.id.rbThemeLight) mode = AppSettings.THEME_LIGHT;
            else if (checkedId == R.id.rbThemeDark) mode = AppSettings.THEME_DARK;
            else if (checkedId == R.id.rbThemeAuto) mode = AppSettings.THEME_AUTO;
            settings.setThemeMode(mode);
            updateAutoVisibility(mode, settings.getAutoMode());
            NightModeHelper.apply(this);
        });

        rgAutoMode.setOnCheckedChangeListener((group, checkedId) -> {
            int aMode = AppSettings.AUTO_SUNSET;
            if (checkedId == R.id.rbAutoSensor) aMode = AppSettings.AUTO_LIGHT_SENSOR;
            else if (checkedId == R.id.rbAutoCustom) aMode = AppSettings.AUTO_CUSTOM_TIME;
            settings.setAutoMode(aMode);
            updateAutoVisibility(settings.getThemeMode(), aMode);
            NightModeHelper.apply(this);
        });

        seekLightThreshold.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                tvLightThreshold.setText("感光門檻：" + progress + " lux");
                if (fromUser) {
                    settings.setLightThreshold(progress);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        btnDarkStart.setOnClickListener(v -> new TimePickerDialog(
                this,
                (view, hourOfDay, minute) -> {
                    settings.setDarkStartTime(hourOfDay, minute);
                    updateTimeButtons();
                    NightModeHelper.apply(this);
                },
                settings.getDarkStartHour(),
                settings.getDarkStartMin(),
                true
        ).show());

        btnDarkEnd.setOnClickListener(v -> new TimePickerDialog(
                this,
                (view, hourOfDay, minute) -> {
                    settings.setDarkEndTime(hourOfDay, minute);
                    updateTimeButtons();
                    NightModeHelper.apply(this);
                },
                settings.getDarkEndHour(),
                settings.getDarkEndMin(),
                true
        ).show());

        // 初始化每日提醒
        switchReminder.setChecked(settings.isReminderEnabled());
        switchReminder.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                        && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
                } else {
                    settings.setReminderEnabled(true);
                    DailyWeatherWorker.scheduleNext(this);
                    Toast.makeText(this, "已排程每日天氣提醒", Toast.LENGTH_SHORT).show();
                }
            } else {
                settings.setReminderEnabled(false);
                DailyWeatherWorker.cancel(this);
                Toast.makeText(this, "已關閉每日天氣提醒", Toast.LENGTH_SHORT).show();
            }
        });

        btnReminderTime.setOnClickListener(v -> new TimePickerDialog(
                this,
                (view, hourOfDay, minute) -> {
                    settings.setReminderTime(hourOfDay, minute);
                    updateTimeButtons();
                    if (settings.isReminderEnabled()) {
                        DailyWeatherWorker.scheduleNext(this);
                        Toast.makeText(this, "已更新提醒時間", Toast.LENGTH_SHORT).show();
                    }
                },
                settings.getReminderHour(),
                settings.getReminderMin(),
                true
        ).show());

        btnTestNotify.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
                return;
            }
            NotificationHelper.showWeatherNotification(
                    this,
                    "WeatherGo 測試提醒",
                    "每日天氣與穿搭提醒通知功能正常運作！"
            );
            Toast.makeText(this, "已發送測試通知", Toast.LENGTH_SHORT).show();
        });

        // 單位與離線快取
        switchFahrenheit.setChecked(settings.isUseFahrenheit());
        switchFahrenheit.setOnCheckedChangeListener((buttonView, isChecked) -> {
            settings.setUseFahrenheit(isChecked);
            Toast.makeText(this, isChecked ? "已切換為華氏 (°F)" : "已切換為攝氏 (°C)", Toast.LENGTH_SHORT).show();
        });

        switchCache.setChecked(settings.isCacheEnabled());
        switchCache.setOnCheckedChangeListener((buttonView, isChecked) -> {
            settings.setCacheEnabled(isChecked);
            if (!isChecked) {
                settings.clearCache();
            }
        });

        btnClearCache.setOnClickListener(v -> {
            settings.clearCache();
            Toast.makeText(this, "已清除離線天氣快取", Toast.LENGTH_SHORT).show();
        });

        btnBack.setOnClickListener(v -> finish());
    }

    private void updateAutoVisibility(int themeMode, int autoMode) {
        if (themeMode == AppSettings.THEME_AUTO) {
            layoutAutoOptions.setVisibility(View.VISIBLE);
            layoutLightThreshold.setVisibility(
                    autoMode == AppSettings.AUTO_LIGHT_SENSOR ? View.VISIBLE : View.GONE);
            layoutCustomTime.setVisibility(
                    autoMode == AppSettings.AUTO_CUSTOM_TIME ? View.VISIBLE : View.GONE);
        } else {
            layoutAutoOptions.setVisibility(View.GONE);
        }
    }

    private void updateTimeButtons() {
        btnDarkStart.setText(String.format(Locale.TAIWAN, "開始 %02d:%02d",
                settings.getDarkStartHour(), settings.getDarkStartMin()));
        btnDarkEnd.setText(String.format(Locale.TAIWAN, "結束 %02d:%02d",
                settings.getDarkEndHour(), settings.getDarkEndMin()));
        btnReminderTime.setText(String.format(Locale.TAIWAN, "提醒時間：%02d:%02d",
                settings.getReminderHour(), settings.getReminderMin()));
    }
}
