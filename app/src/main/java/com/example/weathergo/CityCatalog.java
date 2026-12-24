package com.example.weathergo;

/**
 * 集中管理內建台灣城市清單與座標查詢。
 */
public final class CityCatalog {

    public static final String[] CITIES = {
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

    public static final double[] LATITUDES = {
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

    public static final double[] LONGITUDES = {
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

    public static final int DEFAULT_INDEX = 4; // 台中市

    private CityCatalog() {
    }

    public static int findCityIndex(String cityName) {
        if (cityName == null || cityName.trim().isEmpty()) {
            return -1;
        }
        String normalized = normalize(cityName);

        // 優先精確比對
        for (int i = 0; i < CITIES.length; i++) {
            if (normalize(CITIES[i]).equals(normalized)) {
                return i;
            }
        }

        // 次之以 startsWith / contains 模糊比對（例如「臺北市信義區」對應「台北市」）
        for (int i = 0; i < CITIES.length; i++) {
            String target = normalize(CITIES[i]);
            String shortTarget = target.endsWith("市") || target.endsWith("縣")
                    ? target.substring(0, target.length() - 1)
                    : target;
            if (normalized.startsWith(target)
                    || normalized.contains(target)
                    || normalized.startsWith(shortTarget)) {
                return i;
            }
        }

        return -1;
    }

    public static double[] resolveCoords(String cityName, double savedLat, double savedLon) {
        if (!Double.isNaN(savedLat) && !Double.isNaN(savedLon)) {
            return new double[]{savedLat, savedLon};
        }
        int idx = findCityIndex(cityName);
        if (idx >= 0) {
            return new double[]{LATITUDES[idx], LONGITUDES[idx]};
        }
        return new double[]{LATITUDES[DEFAULT_INDEX], LONGITUDES[DEFAULT_INDEX]};
    }

    private static String normalize(String s) {
        return s.trim().replace('臺', '台');
    }
}
