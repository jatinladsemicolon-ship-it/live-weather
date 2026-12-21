package com.jaydippatel.liveweather.domain.usecase.language

import com.jaydippatel.liveweather.domain.model.AppLanguage
import com.jaydippatel.liveweather.domain.repository.LanguageRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetLanguagesUseCase @Inject constructor(
    private val languageRepository: LanguageRepository
) {
    fun getSupportedLanguages(): List<AppLanguage> =
        languageRepository.getSupportedLanguages()

    fun getSelectedLanguageCode(): Flow<String> =
        languageRepository.getSelectedLanguageCode()
}

