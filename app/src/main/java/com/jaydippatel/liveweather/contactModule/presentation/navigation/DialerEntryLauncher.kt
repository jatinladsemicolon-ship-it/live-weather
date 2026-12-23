package com.jaydippatel.liveweather.contactModule.presentation.navigation

import android.content.Context
import android.content.Intent
import com.jaydippatel.liveweather.contactModule.core.DefaultDialerRoleHelper
import com.jaydippatel.liveweather.contactModule.presentation.defaultrole.SetDefaultDialerActivity
import com.jaydippatel.liveweather.contactModule.presentation.dialer.DialerActivity

object DialerEntryLauncher {

    fun createLaunchIntent(context: Context, startTab: String? = null): Intent {
        val isDefaultDialer = DefaultDialerRoleHelper(context.applicationContext).isDefaultDialer()
        val destination = if (isDefaultDialer) {
            DialerActivity::class.java
        } else {
            SetDefaultDialerActivity::class.java
        }
        return Intent(context, destination).apply {
            if (!startTab.isNullOrBlank()) {
                putExtra(DialerActivity.EXTRA_START_TAB, startTab)
            }
        }
    }

    fun openDialer(context: Context) {
        context.startActivity(createLaunchIntent(context))
    }

    fun openContacts(context: Context) {
        context.startActivity(createLaunchIntent(context, DialerActivity.TAB_CONTACTS))
    }
}
