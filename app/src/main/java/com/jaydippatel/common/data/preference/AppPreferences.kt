package com.jaydippatel.common.data.preference

import kotlinx.coroutines.flow.Flow

interface AppPreferences {

    fun getString(key: String, default: String = ""): Flow<String>

    suspend fun putString(key: String, value: String)

    fun getBoolean(key: String, default: Boolean = false): Flow<Boolean>

    suspend fun putBoolean(key: String, value: Boolean)

    fun getInt(key: String, default: Int = 0): Flow<Int>

    suspend fun putInt(key: String, value: Int)

    fun getLong(key: String, default: Long = 0L): Flow<Long>

    suspend fun putLong(key: String, value: Long)

    fun getFloat(key: String, default: Float = 0f): Flow<Float>

    suspend fun putFloat(key: String, value: Float)

    suspend fun remove(key: String)

    suspend fun clear()
}

