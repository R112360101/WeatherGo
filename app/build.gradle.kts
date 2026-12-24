plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    id("com.google.gms.google-services")
}

android {
    namespace = "com.example.weathergo"

    compileSdk {
        version = release(36)
    }

    defaultConfig {
        applicationId = "com.example.weathergo"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner =
            "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false

            proguardFiles(
                getDefaultProguardFile(
                    "proguard-android-optimize.txt"
                ),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
    }
}

dependencies {

    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)

    // Firebase
    implementation(
        platform("com.google.firebase:firebase-bom:35.2.0")
    )

    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")

    // Lottie 動畫
    implementation("com.airbnb.android:lottie:6.6.7")

    // GPS 定位 (Google Play Services Location)
    implementation(libs.play.services.location)

    // 下拉刷新 SwipeRefreshLayout
    implementation(libs.swiperefreshlayout)

    // 收藏拖曳排序與主畫面左右滑動切換
    implementation(libs.recyclerview)
    implementation(libs.viewpager2)

    // WorkManager 每日定時天氣提醒
    implementation(libs.work.runtime)
    implementation("com.google.guava:guava:33.3.1-android")

    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
}