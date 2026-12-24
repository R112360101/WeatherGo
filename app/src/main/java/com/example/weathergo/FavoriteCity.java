package com.example.weathergo;

import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.Collections;
import java.util.List;

/**
 * Firebase 收藏城市資料模型（包含排序權重與經緯度）。
 */
public class FavoriteCity {

    public String city;
    public int order;
    public double lat;
    public double lon;

    public FavoriteCity(String city, int order, double lat, double lon) {
        this.city = city;
        this.order = order;
        this.lat = lat;
        this.lon = lon;
    }

    public static FavoriteCity fromDocument(QueryDocumentSnapshot doc) {
        String city = doc.getString("city");
        if (city == null || city.trim().isEmpty()) {
            return null;
        }
        Long orderLong = doc.getLong("order");
        int order = orderLong != null ? orderLong.intValue() : Integer.MAX_VALUE;

        Double latObj = doc.getDouble("lat");
        Double lonObj = doc.getDouble("lon");
        double lat = latObj != null ? latObj : Double.NaN;
        double lon = lonObj != null ? lonObj : Double.NaN;

        return new FavoriteCity(city, order, lat, lon);
    }

    public static void sortList(List<FavoriteCity> list) {
        Collections.sort(list, (a, b) -> {
            int cmp = Integer.compare(a.order, b.order);
            if (cmp != 0) {
                return cmp;
            }
            String cityA = a.city != null ? a.city : "";
            String cityB = b.city != null ? b.city : "";
            return cityA.compareTo(cityB);
        });
    }
}
