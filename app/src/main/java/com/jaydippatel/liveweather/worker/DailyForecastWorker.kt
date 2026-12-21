package com.jaydippatel.liveweather.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.jaydippatel.common.AppLogger
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class DailyForecastWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        AppLogger.d(TAG, "Ignoring legacy forecast work after migration to shared notification checks (workId=$id).")
        return Result.success()
    }

    private companion object {
        const val TAG = "WeatherNotificationWorker"
    }
}
