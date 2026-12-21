package com.jaydippatel.liveweather.contactModule.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jaydippatel.liveweather.contactModule.notification.CallNotificationHelper
import com.jaydippatel.liveweather.contactModule.service.CallStateController
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class CallActionReceiver : BroadcastReceiver() {

    @Inject lateinit var callStateController: CallStateController
    @Inject lateinit var callNotificationHelper: CallNotificationHelper

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        when (intent.action) {
            ACTION_ANSWER -> {
                callStateController.answerPrimaryCall()
                callNotificationHelper.cancelCallNotification()
            }
            ACTION_REJECT -> {
                callStateController.rejectPrimaryCall()
                callNotificationHelper.cancelCallNotification()
            }
            ACTION_HANG_UP -> {
                callStateController.disconnectPrimaryCall()
                callNotificationHelper.cancelCallNotification()
            }
        }
    }

    companion object {
        const val ACTION_ANSWER = "com.jaydippatel.liveweather.contactModule.ACTION_ANSWER"
        const val ACTION_REJECT = "com.jaydippatel.liveweather.contactModule.ACTION_REJECT"
        const val ACTION_HANG_UP = "com.jaydippatel.liveweather.contactModule.ACTION_HANG_UP"
    }
}
