package com.jaydippatel.liveweather.contactModule.data.preference

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.jaydippatel.liveweather.contactModule.core.ContactDispatcherProvider
import com.jaydippatel.liveweather.contactModule.core.ContactResult
import com.jaydippatel.liveweather.contactModule.data.mapper.ContactErrorMapper
import com.jaydippatel.liveweather.contactModule.domain.model.DialerSettings
import com.jaydippatel.liveweather.contactModule.domain.repository.DialerSettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dialerSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "contact_dialer_prefs"
)

@Singleton
class DialerSettingsRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val errorMapper: ContactErrorMapper,
    private val dispatchers: ContactDispatcherProvider
) : DialerSettingsRepository {

    override fun observeSettings(): Flow<DialerSettings> {
        return context.dialerSettingsDataStore.data
            .catch { exception ->
                if (exception is IOException) emit(emptyPreferences()) else throw exception
            }
            .map { prefs ->
                DialerSettings(
                    afterCallEnabled = prefs[KEY_AFTER_CALL] ?: true,
                    keypadSoundEnabled = prefs[KEY_KEYPAD_SOUND] ?: true,
                    keypadVibrationEnabled = prefs[KEY_KEYPAD_VIBRATION] ?: true,
                    blockUnknownNumbers = prefs[KEY_BLOCK_UNKNOWN] ?: false,
                    flashOnCallEnabled = prefs[KEY_FLASH_ON_CALL] ?: false,
                    defaultSimSubId = prefs[KEY_DEFAULT_SIM_SUB_ID] ?: -1,
                    autoDeleteRecycleBin = prefs[KEY_AUTO_DELETE_RECYCLE_BIN] ?: false
                )
            }
            .flowOn(dispatchers.io)
    }

    override suspend fun setAfterCallEnabled(enabled: Boolean): ContactResult<Unit> =
        updatePref { it[KEY_AFTER_CALL] = enabled }

    override suspend fun setKeypadSoundEnabled(enabled: Boolean): ContactResult<Unit> =
        updatePref { it[KEY_KEYPAD_SOUND] = enabled }

    override suspend fun setKeypadVibrationEnabled(enabled: Boolean): ContactResult<Unit> =
        updatePref { it[KEY_KEYPAD_VIBRATION] = enabled }

    override suspend fun setBlockUnknownNumbers(enabled: Boolean): ContactResult<Unit> =
        updatePref { it[KEY_BLOCK_UNKNOWN] = enabled }

    override suspend fun setFlashOnCallEnabled(enabled: Boolean): ContactResult<Unit> =
        updatePref { it[KEY_FLASH_ON_CALL] = enabled }

    override suspend fun setDefaultSimSubId(subId: Int): ContactResult<Unit> =
        updatePref { it[KEY_DEFAULT_SIM_SUB_ID] = subId }

    override suspend fun setAutoDeleteRecycleBin(enabled: Boolean): ContactResult<Unit> =
        updatePref { it[KEY_AUTO_DELETE_RECYCLE_BIN] = enabled }

    override suspend fun resetToDefaults(): ContactResult<Unit> =
        updatePref { it.clear() }

    private suspend fun updatePref(
        transform: (MutablePreferences) -> Unit
    ): ContactResult<Unit> = withContext(dispatchers.io) {
        runCatching {
            context.dialerSettingsDataStore.edit(transform)
            ContactResult.Success(Unit)
        }.getOrElse { ContactResult.Error(errorMapper.map(it)) }
    }

    private companion object {
        val KEY_AFTER_CALL = booleanPreferencesKey("after_call_permission")
        val KEY_KEYPAD_SOUND = booleanPreferencesKey("keypad_sound")
        val KEY_KEYPAD_VIBRATION = booleanPreferencesKey("keypad_vibration")
        val KEY_BLOCK_UNKNOWN = booleanPreferencesKey("block_unknown_numbers")
        val KEY_FLASH_ON_CALL = booleanPreferencesKey("flash_on_call")
        val KEY_DEFAULT_SIM_SUB_ID = intPreferencesKey("default_sim_sub_id")
        val KEY_AUTO_DELETE_RECYCLE_BIN = booleanPreferencesKey("auto_delete_recycle_bin")
    }
}
