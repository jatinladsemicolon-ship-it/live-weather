package com.jaydippatel.liveweather.domain.repository

import com.jaydippatel.liveweather.domain.model.AppLanguage
import kotlinx.coroutines.flow.Flow

interface LanguageRepository {
    fun getSupportedLanguages(): List<AppLanguage>
    fun getSelectedLanguageCode(): Flow<String>
    suspend fun saveSelectedLanguageCode(code: String)
}

