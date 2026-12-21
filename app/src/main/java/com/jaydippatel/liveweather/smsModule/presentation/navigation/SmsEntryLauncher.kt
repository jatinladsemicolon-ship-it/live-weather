package com.jaydippatel.liveweather.smsModule.presentation.navigation

import android.content.Context
import android.content.Intent
import com.jaydippatel.liveweather.smsModule.core.DefaultSmsRoleHelper
import com.jaydippatel.liveweather.smsModule.presentation.defaultrole.SetDefaultSmsActivity
import com.jaydippatel.liveweather.smsModule.presentation.inbox.SmsInboxActivity

object SmsEntryLauncher {

    fun createLaunchIntent(context: Context): Intent {
        val isDefaultSms = DefaultSmsRoleHelper(context.applicationContext).isDefaultSmsApp()
        val destination = if (isDefaultSms) {
            SmsInboxActivity::class.java
        } else {
            SetDefaultSmsActivity::class.java
        }
        return Intent(context, destination)
    }

    fun openSms(context: Context) {
        context.startActivity(createLaunchIntent(context))
    }
}
