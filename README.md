# WeatherGo

智慧定位與穿搭建議天氣 Android App（Java + Kotlin 2.4.0 混合開發），整合 Open-Meteo 氣象 API、Firebase Firestore 雲端收藏同步、Lottie 動態天氣特效與背景定時提醒，讓使用者出門前能快速掌握天氣、穿著建議與生活指數。

## 主要功能

* **自動 GPS 定位與即時天氣**
  * 啟動自動透過 GPS 定位並反查台灣縣市區名（失敗或無權限時自動改查預設城市）。
  * 主畫面顯示**體感溫度**、實際氣溫、天氣狀態（搭配 Lottie 動態動畫）、濕度、風速、今日最高降雨機率、最高紫外線指數（UV）與日出／日落時間。
  * 支援下拉選單切換 10 個台灣城市、`SwipeRefreshLayout` 下拉刷新與 `ProgressBar` 載入提示。
* **雲端收藏城市與滑動切換**
  * 使用 Firebase 匿名登入與 Cloud Firestore 即時同步收藏清單。
  * 主畫面右上角可一鍵收藏／取消收藏當前城市。
  * 收藏管理頁支援**點擊跳轉**至主畫面對應城市、**長按項目刪除**（含確認對話框）與**按住右側 ↕ 把手上下拖曳排序**（批次寫回 Firestore）。
  * 主畫面支援 `ViewPager2` **左右滑動**依序切換「目前位置／自選主頁」與已排序的收藏城市。
* **未來七日預報**
  * 顯示未來 7 天日期、天氣狀態、最高／最低溫與降雨機率，並同步套用設定頁的溫度單位（°C / °F）。
* **今日穿搭建議與生活指數**
  * 依體感溫度、日夜溫差、風速、降雨機率與 UV 指數提供穿著、帶傘與防曬建議。
  * 提供晾衣、洗車與戶外運動三項生活指數情境卡。
* **設定頁、夜間模式與每日提醒**
  * **外觀主題**：跟隨系統、手動淺色、手動深色、自動切換（支援日出日落、環境光感應器遲滯防閃爍、自訂夜間時段）。
  * **每日定時推播**：使用 `WorkManager` 每日定時抓取最新天氣與穿搭建議並發送系統通知（相容 Android 13+ 通知權限，附測試通知按鈕）。
  * **溫度單位與離線快取**：支援 °C / °F 即時切換；透過 `SharedPreferences` 儲存離線快取，啟動或斷網時仍可顯示上次查詢資料。

## 使用技術與函式庫

| 類別 | 技術／套件 |
| :--- | :--- |
| 語言 | Java + Kotlin 2.4.0 |
| 外部 API | Open-Meteo REST API（`HttpURLConnection` + `JSONObject`） |
| 雲端資料庫 | Firebase Authentication（匿名登入）、Cloud Firestore（`addSnapshotListener`、`WriteBatch`） |
| 定位服務 | Google Play Services Location（`FusedLocationProviderClient`）+ `Geocoder` |
| 動畫與元件 | Airbnb Lottie、`ViewPager2`、`RecyclerView`、`ItemTouchHelper`、`SwipeRefreshLayout`、`MaterialCardView` |
| 背景與本地儲存 | AndroidX `WorkManager`、`SharedPreferences`、`SensorManager`（環境光感應） |

## 檔案結構

* **UI 頁面（Activity）**
  * `MainActivity.java`：主畫面、`ViewPager2` 滑動切換、GPS 定位觸發、下拉刷新與收藏同步。
  * `FavoriteActivity.java`：收藏城市管理（長按刪除、拖曳排序、即時同步）。
  * `ForecastActivity.java`：未來七日天氣預報列表。
  * `AdviceActivity.java`：今日穿搭、防曬與生活指數情境卡。
  * `SettingsActivity.java`：主題、每日提醒、溫度單位與離線快取設定。
* **Adapter**
  * `WeatherPagerAdapter.java`：主畫面 `ViewPager2` 天氣卡片與 Lottie 動畫（實作穩定 ID）。
  * `FavoriteAdapter.java`：收藏列表 `RecyclerView` 卡片與拖曳把手。
* **Model / 工具 / 背景服務**
  * `CityCatalog.java`、`FavoriteCity.java`、`WeatherPageItem.java`
  * `WeatherApi.java`、`LocationHelper.kt`、`AppSettings.java`、`NightModeHelper.java`
  * `DailyWeatherWorker.java`、`NotificationHelper.java`

## Git 分支說明

* `master`：主幹整合分支。
* `brian`：GPS 定位、下拉刷新、主畫面改版、設定頁、夜間模式、每日提醒、離線快取、進階穿搭建議、收藏排序與 `ViewPager2` 同步。
* `feature-home`：主畫面基礎架構、天氣動畫與頁面導覽。
* `feature-favorite`：Firebase 匿名登入與 Firestore 基礎收藏功能。

## 執行環境注意事項

* 建議使用 Android Studio 開啟本專案並執行 Gradle Sync。
* 若專案位於含中文字元的 Windows 路徑下，請自行於本機 `gradle.properties` 加入 `android.overridePathCheck=true`（請勿提交該本機設定）。
