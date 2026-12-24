package com.example.weathergo;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.ExistingWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import org.json.JSONObject;

import java.util.Calendar;
import java.util.concurrent.TimeUnit;

/**
 * WorkManager 每日定時天氣提醒（方案 B）：抓取最新天氣後發送通知並排程隔天。
 */
public class DailyWeatherWorker extends Worker {

    private static final String UNIQUE_WORK_NAME = "weathergo_daily_reminder_work";

    public DailyWeatherWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context context = getApplicationContext();
        AppSettings settings = new AppSettings(context);

        if (!settings.isReminderEnabled()) {
            return Result.success();
        }

        try {
            double lat = settings.getLastLat();
            double lon = settings.getLastLon();
            String city = settings.getLastCity();

            JSONObject result = WeatherApi.getWeather(lat, lon);
            JSONObject current = result.getJSONObject("current");
            JSONObject daily = result.getJSONObject("daily");

            double feelsLike = current.getDouble("apparent_temperature");
            double temp = current.getDouble("temperature_2m");
            int rain = daily.getJSONArray("precipitation_probability_max").optInt(0, -1);

            String outfit = buildShortOutfit(feelsLike, rain);
            String title = "早安！" + city + "今日天氣提醒";
            String rainText = rain >= 0 ? rain + "%" : "無資料";
            String body = "體感 " + settings.formatTemp(feelsLike)
                    + "（實際 " + settings.formatTemp(temp) + "），降雨機率 "
                    + rainText + "。" + outfit;

            NotificationHelper.showWeatherNotification(context, title, body);
        } catch (Exception e) {
            NotificationHelper.showWeatherNotification(
                    context,
                    "WeatherGo 每日提醒",
                    "暫時無法取得最新天氣資料，點擊開啟 App 更新。"
            );
        } finally {
            // 自動排程下一天的定時提醒
            scheduleNext(context);
        }

        return Result.success();
    }

    private String buildShortOutfit(double feelsLike, int rain) {
        String clothes;
        if (feelsLike >= 30) {
            clothes = "建議穿短袖與透氣衣物";
        } else if (feelsLike >= 25) {
            clothes = "建議穿短袖輕便衣物";
        } else if (feelsLike >= 20) {
            clothes = "建議薄長袖搭配薄外套";
        } else if (feelsLike >= 15) {
            clothes = "建議長袖搭配保暖外套";
        } else {
            clothes = "天氣寒冷，請穿厚外套加強保暖";
        }

        if (rain >= 40) {
            return clothes + "，並記得攜帶雨傘！";
        }
        return clothes + "。";
    }

    public static void scheduleNext(Context context) {
        AppSettings settings = new AppSettings(context);
        if (!settings.isReminderEnabled()) {
            cancel(context);
            return;
        }

        Calendar now = Calendar.getInstance();
        Calendar target = Calendar.getInstance();
        target.set(Calendar.HOUR_OF_DAY, settings.getReminderHour());
        target.set(Calendar.MINUTE, settings.getReminderMin());
        target.set(Calendar.SECOND, 0);
        target.set(Calendar.MILLISECOND, 0);

        if (!target.after(now)) {
            target.add(Calendar.DAY_OF_YEAR, 1);
        }

        long delayMs = target.getTimeInMillis() - now.getTimeInMillis();
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(DailyWeatherWorker.class)
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .build();

        WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
        );
    }

    public static void cancel(Context context) {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME);
    }
}
