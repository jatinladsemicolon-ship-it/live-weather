package com.jaydippatel.liveweather.presentation.tabs

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import com.jaydippatel.common.presentation.base.BaseFragment
import com.jaydippatel.liveweather.databinding.FragmentQuickActionBinding
import com.jaydippatel.liveweather.smsModule.core.DefaultSmsRoleHelper
import com.jaydippatel.liveweather.smsModule.presentation.defaultrole.SetDefaultSmsActivity
import com.jaydippatel.liveweather.smsModule.presentation.scheduled.ScheduledMessagesActivity
import com.jaydippatel.liveweather.smsModule.presentation.selectcontact.SelectContactActivity
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class QuickActionFragment : BaseFragment<FragmentQuickActionBinding>() {

    override val bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> FragmentQuickActionBinding
        get() = FragmentQuickActionBinding::inflate

    override fun onCreated(savedInstanceState: Bundle?) {
        with(binding) {
            layoutNewMessage.setOnClickListener {
                openSmsDestination(SelectContactActivity::class.java)
            }
            layoutScheduleMessage.setOnClickListener {
                openSmsDestination(ScheduledMessagesActivity::class.java)
            }
        }
    }

    private fun openSmsDestination(targetActivity: Class<*>) {
        val context = requireContext()
        val destination = if (DefaultSmsRoleHelper(context.applicationContext).isDefaultSmsApp()) {
            targetActivity
        } else {
            SetDefaultSmsActivity::class.java
        }
        startActivity(Intent(context, destination))
    }
}
