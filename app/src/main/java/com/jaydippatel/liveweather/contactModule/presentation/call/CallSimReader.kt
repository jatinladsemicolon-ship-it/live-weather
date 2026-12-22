package com.jaydippatel.liveweather.contactModule.presentation.call

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.jaydippatel.liveweather.R

data class CallSimOption(
    val subscriptionId: Int,
    val slotNumber: Int,
    val label: String
)

object CallSimReader {

    fun hasCallPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasPhoneStatePermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun readySims(context: Context): List<CallSimOption> {
        if (!hasPhoneStatePermission(context)) return emptyList()
        val subscriptionManager =
            context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
                ?: return emptyList()
        val telephonyManager =
            context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
                ?: return emptyList()
        val activeSubs = try {
            subscriptionManager.activeSubscriptionInfoList
        } catch (_: SecurityException) {
            null
        } ?: return emptyList()

        return activeSubs
            .filter { info ->
                telephonyManager.createForSubscriptionId(info.subscriptionId).simState ==
                    TelephonyManager.SIM_STATE_READY
            }
            .sortedBy { it.simSlotIndex }
            .mapIndexed { index, info ->
                val slotNumber = if (info.simSlotIndex >= 0) info.simSlotIndex + 1 else index + 1
                val fallback = context.getString(R.string.contact_sim_slot, slotNumber)
                val displayName = info.displayName?.toString()?.takeIf { it.isNotBlank() } ?: fallback
                val carrier = info.carrierName?.toString().orEmpty()
                val label = if (carrier.isNotBlank() && !carrier.equals(displayName, ignoreCase = true)) {
                    context.getString(R.string.contact_sim_label_with_carrier, displayName, carrier)
                } else {
                    displayName
                }
                CallSimOption(
                    subscriptionId = info.subscriptionId,
                    slotNumber = slotNumber,
                    label = label
                )
            }
    }
}
