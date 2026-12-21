package com.jaydippatel.common

import android.util.Log
import com.jaydippatel.liveweather.BuildConfig

object AppLogger {

    private const val DEFAULT_TAG = "Jatin"

    fun d(
        tag: String = DEFAULT_TAG,
        message: String
    ) {
        if (BuildConfig.DEBUG) {
            Log.d(tag, message)
        }
    }

    fun e(
        tag: String = DEFAULT_TAG,
        message: String,
        throwable: Throwable? = null
    ) {
        if (BuildConfig.DEBUG) {
            Log.e(tag, message, throwable)
        }
    }
}