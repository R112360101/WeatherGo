package com.example.weathergo;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.airbnb.lottie.LottieAnimationView;

import java.util.List;
import java.util.Locale;

/**
 * 主畫面 ViewPager2 Adapter：依序顯示目前主頁與各收藏城市的天氣卡片。
 */
public class WeatherPagerAdapter extends RecyclerView.Adapter<WeatherPagerAdapter.PageViewHolder> {

    private final List<WeatherPageItem> pages;
    private final AppSettings settings;

    public WeatherPagerAdapter(List<WeatherPageItem> pages, AppSettings settings) {
        this.pages = pages;
        this.settings = settings;
        setHasStableIds(true);
    }

    @Override
    public long getItemId(int position) {
        if (position < 0 || position >= pages.size()) {
            return RecyclerView.NO_ID;
        }
        WeatherPageItem item = pages.get(position);
        if (item.isPrimary) {
            return 0L;
        }
        String key = item.city != null ? item.city : String.valueOf(position);
        // 避免與主頁 0L 碰撞
        return 1L + (key.hashCode() & 0xFFFFFFFFL);
    }

    @NonNull
    @Override
    public PageViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_weather_page, parent, false);
        return new PageViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PageViewHolder holder, int position) {
        WeatherPageItem item = pages.get(position);

        if (item.weatherJson != null && !Double.isNaN(item.feelsLike)) {
            holder.tvTemperature.setText(settings.formatTemp(item.feelsLike));
            holder.tvActualTemperature.setText("實際氣溫：" + settings.formatTemp(item.temperature));
            holder.tvWeather.setText(item.city + "・" + getWeatherName(item.weatherCode)
                    + (item.isOfflineCache ? "（離線快取）" : ""));

            String rainText = item.rainProbability >= 0 ? item.rainProbability + "%" : "無資料";
            String uvText = item.uvIndex >= 0
                    ? String.format(Locale.TAIWAN, "%.1f", item.uvIndex)
                    : "無資料";

            holder.tvDetails.setText(
                    "濕度：" + item.humidity + "%\n"
                            + "風速：" + item.windSpeed + " km/h\n"
                            + "今日最高降雨機率：" + rainText + "\n"
                            + "今日最高紫外線：" + uvText + "\n"
                            + "日出：" + item.sunriseTime + "  ｜  日落：" + item.sunsetTime
            );
            setAnimationIfNeeded(holder, getAnimationRes(item.weatherCode));
        } else if (item.isError) {
            holder.tvTemperature.setText("--°C");
            holder.tvActualTemperature.setText("實際氣溫：--°C");
            holder.tvWeather.setText(item.city + "・天氣查詢失敗");
            holder.tvDetails.setText("目前無天氣資料，請確認網路連線後下拉重試");
            setAnimationIfNeeded(holder, R.raw.weather_cloudy);
        } else {
            holder.tvTemperature.setText("--°C");
            holder.tvActualTemperature.setText("實際氣溫：--°C");
            holder.tvWeather.setText(item.city + (item.isLoading ? "・正在查詢天氣..." : "・尚未查詢天氣"));
            holder.tvDetails.setText(
                    "濕度：--\n風速：--\n今日最高降雨機率：--\n今日最高紫外線：--\n日出：--  ｜  日落：--"
            );
            setAnimationIfNeeded(holder, R.raw.weather_cloudy);
        }
    }

    @Override
    public int getItemCount() {
        return pages.size();
    }

    private void setAnimationIfNeeded(PageViewHolder holder, int animRes) {
        if (holder.lastAnimRes != animRes) {
            holder.lastAnimRes = animRes;
            holder.weatherAnimation.setAnimation(animRes);
            holder.weatherAnimation.setRepeatCount(-1);
            holder.weatherAnimation.playAnimation();
        }
    }

    private int getAnimationRes(int code) {
        if (code == 0) {
            return R.raw.weather_sunny;
        }
        if ((code >= 51 && code <= 67)
                || (code >= 80 && code <= 82)
                || (code >= 95 && code <= 99)) {
            return R.raw.weather_rainy;
        }
        return R.raw.weather_cloudy;
    }

    public static String getWeatherName(int code) {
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

    static class PageViewHolder extends RecyclerView.ViewHolder {
        final LottieAnimationView weatherAnimation;
        final TextView tvTemperature;
        final TextView tvActualTemperature;
        final TextView tvWeather;
        final TextView tvDetails;
        int lastAnimRes = 0;

        PageViewHolder(@NonNull View itemView) {
            super(itemView);
            weatherAnimation = itemView.findViewById(R.id.pageWeatherAnimation);
            tvTemperature = itemView.findViewById(R.id.pageTemperature);
            tvActualTemperature = itemView.findViewById(R.id.pageActualTemperature);
            tvWeather = itemView.findViewById(R.id.pageWeather);
            tvDetails = itemView.findViewById(R.id.pageDetails);
        }
    }
}
