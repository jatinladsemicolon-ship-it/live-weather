package com.jaydippatel.liveweather.contactModule.service

import android.os.Handler
import android.os.Looper
import android.telecom.Call
import android.telecom.CallScreeningService
import com.jaydippatel.liveweather.contactModule.core.ContactDispatcherProvider
import com.jaydippatel.liveweather.contactModule.domain.usecase.ScreenIncomingCallUseCase
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

@AndroidEntryPoint
class MyCallScreeningService : CallScreeningService() {

    @Inject lateinit var screenIncomingCallUseCase: ScreenIncomingCallUseCase
    @Inject lateinit var dispatchers: ContactDispatcherProvider

    private val scope by lazy { CoroutineScope(SupervisorJob() + dispatchers.io) }
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    override fun onScreenCall(callDetails: Call.Details) {
        val rawNumber = callDetails.handle?.schemeSpecificPart.orEmpty()
        val responded = AtomicBoolean(false)
        if (rawNumber.isBlank()) {
            respondOnMainThread(callDetails, isBlocked = false, responded = responded)
            return
        }
        val job = scope.launch {
            val isBlocked = withTimeoutOrNull(SCREEN_TIMEOUT_MS) {
                runCatching { screenIncomingCallUseCase(rawNumber) }.getOrDefault(false)
            } ?: false
            respondOnMain(callDetails, isBlocked, responded)
        }
        job.invokeOnCompletion { cause ->
            if (cause != null) {
                respondOnMainThread(callDetails, isBlocked = false, responded = responded)
            }
        }
        mainHandler.postDelayed(
            { respondOnMainThread(callDetails, isBlocked = false, responded = responded) },
            SCREEN_TIMEOUT_MS
        )
    }

    private suspend fun respondOnMain(
        callDetails: Call.Details,
        isBlocked: Boolean,
        responded: AtomicBoolean
    ) {
        withContext(NonCancellable + dispatchers.main) {
            if (!responded.compareAndSet(false, true)) return@withContext
            runCatching { respondToCall(callDetails, buildResponse(isBlocked)) }
        }
    }

    private fun respondOnMainThread(
        callDetails: Call.Details,
        isBlocked: Boolean,
        responded: AtomicBoolean
    ) {
        if (!responded.compareAndSet(false, true)) return
        val action = Runnable { runCatching { respondToCall(callDetails, buildResponse(isBlocked)) } }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action.run()
        } else {
            mainHandler.post(action)
        }
    }

    private fun buildResponse(isBlocked: Boolean): CallResponse =
        CallResponse.Builder()
            .setDisallowCall(isBlocked)
            .setRejectCall(isBlocked)
            .setSkipCallLog(false)
            .setSkipNotification(isBlocked)
            .build()

    private companion object {
        const val SCREEN_TIMEOUT_MS = 2_500L
    }
}
