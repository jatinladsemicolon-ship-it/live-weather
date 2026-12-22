package com.jaydippatel.liveweather.contactModule.data.repository

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import com.jaydippatel.liveweather.contactModule.core.ContactDispatcherProvider
import com.jaydippatel.liveweather.contactModule.core.ContactError
import com.jaydippatel.liveweather.contactModule.core.ContactResult
import com.jaydippatel.liveweather.contactModule.data.mapper.ContactErrorMapper
import com.jaydippatel.liveweather.contactModule.domain.repository.ContactCallRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ContactCallRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val errorMapper: ContactErrorMapper,
    private val dispatchers: ContactDispatcherProvider
) : ContactCallRepository {

    override suspend fun placeCall(number: String, subscriptionId: Int?): ContactResult<Unit> =
        withContext(dispatchers.main) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE)
                != PackageManager.PERMISSION_GRANTED
            ) {
                return@withContext ContactResult.Error(ContactError.PermissionDenied)
            }
            runCatching {
                val telecom = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
                val extras = Bundle().apply {
                    val handle = subscriptionId?.let { phoneAccountHandle(telecom, it) }
                    if (handle != null) {
                        putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, handle)
                    }
                }
                telecom.placeCall(Uri.fromParts("tel", number, null), extras)
            }.fold(
                onSuccess = { ContactResult.Success(Unit) },
                onFailure = { ContactResult.Error(errorMapper.map(it)) }
            )
        }

    @SuppressLint("MissingPermission")
    private fun phoneAccountHandle(
        telecom: TelecomManager,
        subscriptionId: Int
    ): PhoneAccountHandle? {
        return try {
            val subscriptionManager =
                context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
            val targetSim = subscriptionManager?.getActiveSubscriptionInfo(subscriptionId)
            telecom.callCapablePhoneAccounts.firstOrNull { handle ->
                val account = telecom.getPhoneAccount(handle)
                val handleSubId = account?.extras?.getInt(EXTRA_SUBSCRIPTION_ID, -1) ?: -1
                handleSubId == subscriptionId ||
                    (!targetSim?.iccId.isNullOrBlank() && handle.id.contains(targetSim?.iccId.orEmpty()))
            }
        } catch (_: Exception) {
            null
        }
    }

    private companion object {
        const val EXTRA_SUBSCRIPTION_ID = "android.telecom.extra.SUBSCRIPTION_ID"
    }
}
