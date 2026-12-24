package com.example.weathergo;

import android.content.Context;
import androidx.appcompat.app.AppCompatDelegate;
import java.util.Calendar;

/**
 * 依據 AppSettings 套用淺色／深色／跟隨系統／自動夜間模式。
 */
public class NightModeHelper {

    public static void apply(Context context) {
        AppSettings settings = new AppSettings(context);
        int mode = settings.getThemeMode();

        if (mode == AppSettings.THEME_LIGHT) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        } else if (mode == AppSettings.THEME_DARK) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        } else if (mode == AppSettings.THEME_AUTO) {
            boolean shouldBeDark = shouldAutoDark(settings);
            AppCompatDelegate.setDefaultNightMode(
                    shouldBeDark
                            ? AppCompatDelegate.MODE_NIGHT_YES
                            : AppCompatDelegate.MODE_NIGHT_NO
            );
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        }
    }

    public static void applyByLux(Context context, float lux) {
        AppSettings settings = new AppSettings(context);
        if (settings.getThemeMode() == AppSettings.THEME_AUTO
                && settings.getAutoMode() == AppSettings.AUTO_LIGHT_SENSOR) {
            int threshold = settings.getLightThreshold();
            int currentMode = AppCompatDelegate.getDefaultNightMode();
            int target = currentMode;
            if (lux < threshold) {
                target = AppCompatDelegate.MODE_NIGHT_YES;
            } else if (lux > threshold + 10) {
                target = AppCompatDelegate.MODE_NIGHT_NO;
            }
            if (currentMode != target) {
                AppCompatDelegate.setDefaultNightMode(target);
            }
        }
    }

    private static boolean shouldAutoDark(AppSettings settings) {
        int autoMode = settings.getAutoMode();
        if (autoMode == AppSettings.AUTO_CUSTOM_TIME) {
            return isCurrentTimeInDarkWindow(
                    settings.getDarkStartHour(), settings.getDarkStartMin(),
                    settings.getDarkEndHour(), settings.getDarkEndMin()
            );
        }
        if (autoMode == AppSettings.AUTO_SUNSET) {
            int[] sunrise = parseHourMin(settings.getLastSunrise(), 6, 0);
            int[] sunset = parseHourMin(settings.getLastSunset(), 18, 0);
            return isCurrentTimeInDarkWindow(sunset[0], sunset[1], sunrise[0], sunrise[1]);
        }
        // 感光模式預設先保持目前模式，待感測器回報數值後即時切換
        return AppCompatDelegate.getDefaultNightMode() == AppCompatDelegate.MODE_NIGHT_YES;
    }

    private static boolean isCurrentTimeInDarkWindow(int startH, int startM, int endH, int endM) {
        Calendar now = Calendar.getInstance();
        int current = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        int start = startH * 60 + startM;
        int end = endH * 60 + endM;
        if (start > end) {
            // 跨午夜，例如 18:30 ~ 06:00
            return current >= start || current < end;
        }
        return current >= start && current < end;
    }

    private static int[] parseHourMin(String timeStr, int fallbackH, int fallbackM) {
        try {
            String[] parts = timeStr.trim().split(":");
            if (parts.length >= 2) {
                return new int[]{Integer.parseInt(parts[0]), Integer.parseInt(parts[1])};
            }
        } catch (Exception ignored) {
        }
        return new int[]{fallbackH, fallbackM};
    }
}
