package com.jaydippatel.liveweather.smsModule.service

import android.app.Service
import android.content.Intent
import android.net.Uri
import android.os.IBinder
import android.provider.Telephony
import android.telephony.TelephonyManager
import com.jaydippatel.liveweather.smsModule.core.DispatcherProvider
import com.jaydippatel.liveweather.smsModule.domain.usecase.SendMessageUseCase
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@AndroidEntryPoint
class HeadlessSmsSendService : Service() {

    @Inject
    lateinit var sendMessageUseCase: SendMessageUseCase

    @Inject
    lateinit var dispatchers: DispatcherProvider

    private val serviceScope by lazy { CoroutineScope(SupervisorJob() + dispatchers.io) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action != TelephonyManager.ACTION_RESPOND_VIA_MESSAGE) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        val extras = intent.extras
        val body = extras?.getCharSequence(Intent.EXTRA_TEXT)?.toString().orEmpty()
        val recipient = extractRecipient(intent.data)

        if (recipient.isBlank() || body.isBlank()) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        serviceScope.launch {
            // onDestroy cancels this scope. NonCancellable keeps the send (and stopSelf)
            // running if the service is destroyed before the attempt finishes.
            withContext(NonCancellable) {
                try {
                    val threadId = runCatching {
                        Telephony.Threads.getOrCreateThreadId(applicationContext, recipient)
                    }.getOrDefault(0L)
                    sendMessageUseCase(
                        conversationId = if (threadId > 0L) threadId.toString() else recipient,
                        recipientAddress = recipient,
                        body = body
                    )
                } finally {
                    stopSelf(startId)
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun extractRecipient(uri: Uri?): String {
        val raw = uri?.schemeSpecificPart ?: return ""
        return raw.substringBefore('?').trim()
    }

    override fun onDestroy() {
        // Do not cancel in-flight respond-via-message work. The send runs in
        // NonCancellable and stopSelf is called after that attempt finishes.
        super.onDestroy()
    }
}
