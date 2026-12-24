package com.example.weathergo

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import java.util.Locale
import java.util.concurrent.Executors

/**
 * GPS 定位與地名反查工具類別（Kotlin 實作，供 MainActivity.java 呼叫）。
 */
object LocationHelper {

    interface LocationCallback {
        fun onSuccess(latitude: Double, longitude: Double, placeName: String)
        fun onError(message: String)
    }

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    @JvmStatic
    fun hasLocationPermission(context: Context): Boolean {
        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fineGranted || coarseGranted
    }

    @JvmStatic
    @SuppressLint("MissingPermission")
    fun fetchCurrentLocation(context: Context, callback: LocationCallback) {
        if (!hasLocationPermission(context)) {
            callback.onError("尚未取得定位權限")
            return
        }

        val fusedClient = LocationServices.getFusedLocationProviderClient(context)
        val tokenSource = CancellationTokenSource()

        fusedClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, tokenSource.token)
            .addOnSuccessListener { location: Location? ->
                if (location != null) {
                    resolvePlaceName(context, location.latitude, location.longitude, callback)
                } else {
                    // 若即時定位回傳 null，嘗試讀取上次已知位置
                    fusedClient.lastLocation
                        .addOnSuccessListener { last: Location? ->
                            if (last != null) {
                                resolvePlaceName(context, last.latitude, last.longitude, callback)
                            } else {
                                callback.onError("無法取得目前位置")
                            }
                        }
                        .addOnFailureListener {
                            callback.onError("無法取得目前位置")
                        }
                }
            }
            .addOnFailureListener {
                callback.onError("定位服務發生錯誤")
            }
    }

    private fun resolvePlaceName(
        context: Context,
        latitude: Double,
        longitude: Double,
        callback: LocationCallback
    ) {
        val appContext = context.applicationContext
        if (!Geocoder.isPresent()) {
            callback.onSuccess(latitude, longitude, "目前位置")
            return
        }

        val geocoder = Geocoder(appContext, Locale.TAIWAN)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            geocoder.getFromLocation(latitude, longitude, 1) { addresses ->
                val placeName = formatAddress(addresses.firstOrNull()?.adminArea, addresses.firstOrNull()?.subAdminArea, addresses.firstOrNull()?.locality)
                mainHandler.post {
                    callback.onSuccess(latitude, longitude, placeName)
                }
            }
        } else {
            executor.execute {
                val placeName = try {
                    @Suppress("DEPRECATION")
                    val list = geocoder.getFromLocation(latitude, longitude, 1)
                    val first = list?.firstOrNull()
                    formatAddress(first?.adminArea, first?.subAdminArea, first?.locality)
                } catch (_: Exception) {
                    "目前位置"
                }
                mainHandler.post {
                    callback.onSuccess(latitude, longitude, placeName)
                }
            }
        }
    }

    private fun formatAddress(adminArea: String?, subAdminArea: String?, locality: String?): String {
        val parts = listOfNotNull(adminArea, locality ?: subAdminArea)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        return if (parts.isNotEmpty()) parts.joinToString("") else "目前位置"
    }
}
