package com.jaydippatel.liveweather.smsModule.data.preference

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.jaydippatel.liveweather.smsModule.core.DispatcherProvider
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.data.mapper.SmsErrorMapper
import com.jaydippatel.liveweather.smsModule.domain.model.SmsSettings
import com.jaydippatel.liveweather.smsModule.domain.model.SmsSwipeAction
import com.jaydippatel.liveweather.smsModule.domain.repository.SmsSettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.smsSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sms_settings_prefs"
)

@Singleton
class SmsSettingsRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val errorMapper: SmsErrorMapper,
    private val dispatchers: DispatcherProvider
) : SmsSettingsRepository {

    override fun observeSettings(): Flow<SmsSettings> {
        return context.smsSettingsDataStore.data
            .catch { exception ->
                if (exception is IOException) emit(emptyPreferences()) else throw exception
            }
            .map { prefs ->
                SmsSettings(
                    quickOtpEnabled = prefs[KEY_QUICK_OTP] ?: true,
                    coloredAvatarsEnabled = prefs[KEY_COLORED_AVATARS] ?: true,
                    afterCallEnabled = prefs[KEY_AFTER_CALL] ?: false,
                    deliveryReportsEnabled = prefs[KEY_DELIVERY_REPORTS] ?: false,
                    autoDeleteOtpEnabled = prefs[KEY_AUTO_DELETE_OTP] ?: false,
                    swipeLeftAction = parseSwipeAction(prefs[KEY_SWIPE_LEFT], SmsSwipeAction.DELETE),
                    swipeRightAction = parseSwipeAction(prefs[KEY_SWIPE_RIGHT], SmsSwipeAction.ARCHIVE)
                )
            }
            .flowOn(dispatchers.io)
    }

    override suspend fun setQuickOtpEnabled(enabled: Boolean): SmsResult<Unit> =
        updatePref { it[KEY_QUICK_OTP] = enabled }

    override suspend fun setColoredAvatarsEnabled(enabled: Boolean): SmsResult<Unit> =
        updatePref { it[KEY_COLORED_AVATARS] = enabled }

    override suspend fun setAfterCallEnabled(enabled: Boolean): SmsResult<Unit> =
        updatePref { it[KEY_AFTER_CALL] = enabled }

    override suspend fun setDeliveryReportsEnabled(enabled: Boolean): SmsResult<Unit> =
        updatePref { it[KEY_DELIVERY_REPORTS] = enabled }

    override suspend fun setAutoDeleteOtpEnabled(enabled: Boolean): SmsResult<Unit> =
        updatePref { it[KEY_AUTO_DELETE_OTP] = enabled }

    override suspend fun setSwipeLeftAction(action: SmsSwipeAction): SmsResult<Unit> =
        updatePref { it[KEY_SWIPE_LEFT] = action.name }

    override suspend fun setSwipeRightAction(action: SmsSwipeAction): SmsResult<Unit> =
        updatePref { it[KEY_SWIPE_RIGHT] = action.name }

    override suspend fun resetToDefaults(): SmsResult<Unit> =
        updatePref { it.clear() }

    private suspend fun updatePref(
        transform: (androidx.datastore.preferences.core.MutablePreferences) -> Unit
    ): SmsResult<Unit> = withContext(dispatchers.io) {
        runCatching {
            context.smsSettingsDataStore.edit(transform)
            SmsResult.Success(Unit)
        }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
    }

    private fun parseSwipeAction(raw: String?, default: SmsSwipeAction): SmsSwipeAction =
        SmsSwipeAction.entries.firstOrNull { it.name == raw } ?: default

    private companion object {
        val KEY_QUICK_OTP = booleanPreferencesKey("pref_quick_otp_enabled")
        val KEY_COLORED_AVATARS = booleanPreferencesKey("pref_colored_avatars_enabled")
        val KEY_AFTER_CALL = booleanPreferencesKey("pref_after_call_enabled")
        val KEY_DELIVERY_REPORTS = booleanPreferencesKey("pref_delivery_reports_enabled")
        val KEY_AUTO_DELETE_OTP = booleanPreferencesKey("pref_auto_delete_otp_enabled")
        val KEY_SWIPE_LEFT = stringPreferencesKey("pref_swipe_left_action")
        val KEY_SWIPE_RIGHT = stringPreferencesKey("pref_swipe_right_action")
    }
}
