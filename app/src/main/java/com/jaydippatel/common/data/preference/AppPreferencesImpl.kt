package com.jaydippatel.common.data.preference

import android.content.Context
import androidx.datastore.core.IOException
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import javax.inject.Inject

private val Context.dataStore by preferencesDataStore(name = "live_weather_prefs")

class AppPreferencesImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : AppPreferences {

    // region String

    override fun getString(key: String, default: String): Flow<String> {
        val prefsKey = stringPreferencesKey(key)
        return context.dataStore.data
            .catchAndRecover()
            .map { it[prefsKey] ?: default }
    }

    override suspend fun putString(key: String, value: String) {
        val prefsKey = stringPreferencesKey(key)
        context.dataStore.edit { it[prefsKey] = value }
    }

    // endregion

    // region Boolean

    override fun getBoolean(key: String, default: Boolean): Flow<Boolean> {
        val prefsKey = booleanPreferencesKey(key)
        return context.dataStore.data
            .catchAndRecover()
            .map { it[prefsKey] ?: default }
    }

    override suspend fun putBoolean(key: String, value: Boolean) {
        val prefsKey = booleanPreferencesKey(key)
        context.dataStore.edit { it[prefsKey] = value }
    }

    // endregion

    // region Int

    override fun getInt(key: String, default: Int): Flow<Int> {
        val prefsKey = intPreferencesKey(key)
        return context.dataStore.data
            .catchAndRecover()
            .map { it[prefsKey] ?: default }
    }

    override suspend fun putInt(key: String, value: Int) {
        val prefsKey = intPreferencesKey(key)
        context.dataStore.edit { it[prefsKey] = value }
    }

    // endregion

    // region Long

    override fun getLong(key: String, default: Long): Flow<Long> {
        val prefsKey = longPreferencesKey(key)
        return context.dataStore.data
            .catchAndRecover()
            .map { it[prefsKey] ?: default }
    }

    override suspend fun putLong(key: String, value: Long) {
        val prefsKey = longPreferencesKey(key)
        context.dataStore.edit { it[prefsKey] = value }
    }

    // endregion

    // region Float

    override fun getFloat(key: String, default: Float): Flow<Float> {
        val prefsKey = floatPreferencesKey(key)
        return context.dataStore.data
            .catchAndRecover()
            .map { it[prefsKey] ?: default }
    }

    override suspend fun putFloat(key: String, value: Float) {
        val prefsKey = floatPreferencesKey(key)
        context.dataStore.edit { it[prefsKey] = value }
    }

    // endregion

    // region Remove & Clear

    override suspend fun remove(key: String) {
        context.dataStore.edit { preferences ->
            preferences.asMap().keys
                .firstOrNull { it.name == key }
                ?.let { preferences.remove(it) }
        }
    }

    override suspend fun clear() {
        context.dataStore.edit { it.clear() }
    }

    // endregion

    // region Internal Helpers

    private fun <T> Flow<T>.catchAndRecover(): Flow<T> {
        @Suppress("UNCHECKED_CAST")
        return catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences() as T)
            } else {
                throw exception
            }
        }
    }

    // endregion
}

