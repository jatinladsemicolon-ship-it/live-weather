package com.jaydippatel.liveweather.contactModule.data.repository

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.telecom.TelecomManager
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

    override suspend fun placeCall(number: String): ContactResult<Unit> = withContext(dispatchers.main) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return@withContext ContactResult.Error(ContactError.PermissionDenied)
        }
        runCatching {
            val telecom = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
            telecom.placeCall(Uri.fromParts("tel", number, null), Bundle())
        }.fold(
            onSuccess = { ContactResult.Success(Unit) },
            onFailure = { ContactResult.Error(errorMapper.map(it)) }
        )
    }
}
