package com.jaydippatel.liveweather.core

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.jaydippatel.liveweather.launcher.ui.main.MainFragment
import com.jaydippatel.liveweather.di.MapLibreHttpClient
import com.jaydippatel.liveweather.notification.WeatherNotificationScheduler
import com.jaydippatel.liveweather.presentation.home.WeatherMainFragment
import com.jaydippatel.liveweather.smsModule.worker.SmsWorkScheduler
import dagger.hilt.android.HiltAndroidApp
import okhttp3.OkHttpClient
import org.maplibre.android.MapLibre
import org.maplibre.android.module.http.HttpRequestUtil
import javax.inject.Inject

@HiltAndroidApp
class LiveWeatherApp : Application(), ImageLoaderFactory, Configuration.Provider {

    @Inject
    lateinit var okHttpClient: OkHttpClient

    @Inject
    @MapLibreHttpClient
    lateinit var mapLibreOkHttpClient: OkHttpClient

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var notificationScheduler: WeatherNotificationScheduler

    @Inject
    lateinit var smsWorkScheduler: SmsWorkScheduler

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    override fun onCreate() {
        super.onCreate()
        MapLibre.getInstance(applicationContext)
        HttpRequestUtil.setOkHttpClient(mapLibreOkHttpClient)
        val loader = newImageLoader()
        runCatching {
            loader.diskCache?.clear()
            loader.memoryCache?.clear()
        }
        notificationScheduler.syncOnAppStart()
        smsWorkScheduler.enqueueQueueFlush()
        _root_ide_package_.com.jaydippatel.liveweather.launcher.ui.main.MainFragment.contentFragmentFactory = { WeatherMainFragment() }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient(okHttpClient)
            .crossfade(true)
            .build()
    }
}
