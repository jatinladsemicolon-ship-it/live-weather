package com.jaydippatel.liveweather.domain.usecase.language

import com.jaydippatel.liveweather.domain.repository.LanguageRepository
import javax.inject.Inject

class SaveLanguageUseCase @Inject constructor(
    private val languageRepository: LanguageRepository
) {
    suspend operator fun invoke(code: String): Result<Unit> = runCatching {
        languageRepository.saveSelectedLanguageCode(code)
    }
}

