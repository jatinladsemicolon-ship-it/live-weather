package com.jaydippatel.liveweather.smsModule.receiver

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.jaydippatel.liveweather.smsModule.core.DispatcherProvider
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveSmsSettingsUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ResolveParticipantUseCase
import com.jaydippatel.liveweather.smsModule.presentation.aftercall.SmsAfterCallActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@AndroidEntryPoint
class AfterCallPhoneStateReceiver : BroadcastReceiver() {

    @Inject lateinit var observeSmsSettingsUseCase: ObserveSmsSettingsUseCase
    @Inject lateinit var resolveParticipantUseCase: ResolveParticipantUseCase
    @Inject lateinit var dispatchers: DispatcherProvider

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

        val hasPhoneState = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPhoneState) return

        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE).orEmpty()
        val number = extractNumber(intent)

        when (state) {
            TelephonyManager.EXTRA_STATE_RINGING,
            TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                synchronized(STATE_LOCK) {
                    wasInCall = true
                    if (!number.isNullOrBlank()) {
                        lastKnownNumber = number
                    }
                }
            }

            TelephonyManager.EXTRA_STATE_IDLE -> {
                val endedNumber: String?
                val shouldLaunch: Boolean
                synchronized(STATE_LOCK) {
                    shouldLaunch = wasInCall
                    endedNumber = number?.takeIf { it.isNotBlank() } ?: lastKnownNumber
                    wasInCall = false
                    lastKnownNumber = null
                }
                if (!shouldLaunch) return

                val pendingResult = goAsync()
                CoroutineScope(SupervisorJob() + dispatchers.io).launch {
                    try {
                        val settings = observeSmsSettingsUseCase().first()
                        if (!settings.afterCallEnabled) return@launch

                        val finalNumber = endedNumber.orEmpty()
                        val callerName = if (finalNumber.isNotBlank()) {
                            resolveParticipantUseCase(finalNumber).displayName.orEmpty()
                        } else {
                            ""
                        }
                        withContext(dispatchers.main) {
                            runCatching {
                                context.applicationContext.startActivity(
                                    SmsAfterCallActivity.createIntent(
                                        context = context.applicationContext,
                                        phoneNumber = finalNumber,
                                        callerName = callerName
                                    )
                                )
                            }
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun extractNumber(intent: Intent): String? {
        val extras = intent.extras ?: return null
        val keys = arrayOf(
            TelephonyManager.EXTRA_INCOMING_NUMBER,
            "incoming_number",
            Intent.EXTRA_PHONE_NUMBER
        )
        for (key in keys) {
            val raw = runCatching { extras.getString(key) }.getOrNull()?.trim()
            if (!raw.isNullOrBlank()) return raw
        }
        return null
    }

    private companion object {
        val STATE_LOCK = Any()
        @Volatile var wasInCall = false
        @Volatile var lastKnownNumber: String? = null
    }
}
