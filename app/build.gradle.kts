plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

val weatherApiBaseUrl = providers.gradleProperty("BASE_URL").get()
val weatherApiKey = providers.gradleProperty("WEATHER_API_KEY").get()
val appVersionName = providers.gradleProperty("VERSION_NAME").get()
val appVersionCode = providers.gradleProperty("VERSION_CODE").get().toIntOrNull()
    ?: error("VERSION_CODE must be a positive integer.")

require(weatherApiBaseUrl.startsWith("https://") && weatherApiBaseUrl.endsWith("/")) {
    "Set BASE_URL to an HTTPS URL ending with '/'."
}
require(weatherApiKey.isNotBlank()) {
    "Set WEATHER_API_KEY in the project gradle.properties file."
}
require(appVersionName.isNotBlank()) {
    "Set VERSION_NAME in the project gradle.properties file."
}
require(appVersionCode > 0) {
    "VERSION_CODE must be a positive integer."
}

android {
    namespace = "com.jaydippatel.liveweather"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.jaydippatel.liveweather"
        minSdk = 24
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "BASE_URL", "\"$weatherApiBaseUrl\"")
        buildConfigField("String", "WEATHER_API_KEY", "\"$weatherApiKey\"")
    }

    buildTypes {
        debug {
            // Official Google Mobile Ads sample app ID for debug builds only.
            manifestPlaceholders["admobAppId"] = "ca-app-pub-3940256099942544~3347511713"
        }
        release {
            // Production must supply ADMOB_APP_ID in local gradle.properties; never ship sample ID.
            manifestPlaceholders["admobAppId"] = providers.gradleProperty("ADMOB_APP_ID").orNull.orEmpty()
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
}

configurations.all {
    // Prevent transitive classic play-services-ads from colliding with Next-Gen ads-mobile-sdk.
    exclude(group = "com.google.android.gms", module = "play-services-ads-api")
    exclude(group = "com.google.android.gms", module = "play-services-ads")
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.swiperefreshlayout)
    implementation(libs.material)
    implementation(libs.maplibre.android){
        exclude(group = "org.maplibre.gl", module = "android-sdk")
    }

    // Dagger Hilt
    implementation(libs.hilt.android)
    implementation(libs.work.runtime.ktx)
    ksp(libs.hilt.compiler)

    // Room Database
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Networking (Retrofit + Gson + OkHttp)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp.logging.interceptor)

    // Image Loading (Coil)
    implementation(libs.coil)

    // Lottie animations
    implementation(libs.lottie.android)

    // Shimmer loading
    implementation(libs.facebook.shimmer)

    // WorkManager & Hilt Worker
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)

//    ---

    // ViewPager2
    implementation(libs.androidx.viewpager2)

    // RecyclerView
    implementation(libs.androidx.recyclerview)

    // Lifecycle
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.livedata.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    // Coroutines
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.core)

    // DataStore Preferences
    implementation(libs.androidx.datastore.preferences)

    // Ads support dependencies (approved; google-services plugin deferred until google-services.json is provided)
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.config)
    implementation(libs.next.gen.ads)
    implementation(libs.mediation.facebook)
    implementation(libs.google.ump)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.lifecycle.process)

}
