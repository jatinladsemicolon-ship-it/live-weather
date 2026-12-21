package com.jaydippatel.liveweather.data.repository

import com.jaydippatel.common.data.preference.AppPreferences
import com.jaydippatel.liveweather.domain.model.AppLanguage
import com.jaydippatel.liveweather.domain.repository.LanguageRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class LanguageRepositoryImpl @Inject constructor(
    private val appPreferences: AppPreferences
) : LanguageRepository {

    override fun getSupportedLanguages(): List<AppLanguage> = listOf(
        AppLanguage(
            code = AppLanguage.CODE_DEFAULT,
            nativeName = "Default",
            englishName = "",
            isDefault = true
        ),
        AppLanguage(
            code = "en",
            nativeName = "English",
            englishName = "English"
        ),
        AppLanguage(
            code = "hi",
            nativeName = "हिन्दी",
            englishName = "Hindi"
        ),
        AppLanguage(
            code = "es",
            nativeName = "Español",
            englishName = "Spanish"
        ),
        AppLanguage(
            code = "fr",
            nativeName = "Français",
            englishName = "French"
        ),
        AppLanguage(
            code = "pt",
            nativeName = "Português",
            englishName = "Portuguese"
        ),
        AppLanguage(
            code = "ko",
            nativeName = "한국어",
            englishName = "Korean"
        ),
        AppLanguage(
            code = "zh",
            nativeName = "中文",
            englishName = "Mandarin Chinese"
        ),
        AppLanguage(
            code = "ar",
            nativeName = "العربية",
            englishName = "Arabic"
        ),
        AppLanguage(
            code = "ru",
            nativeName = "Русский",
            englishName = "Russian"
        ),
        AppLanguage(
            code = "ur",
            nativeName = "اردو",
            englishName = "Urdu"
        ),
        AppLanguage(
            code = "id",
            nativeName = "Bahasa Indonesia",
            englishName = "Indonesian"
        ),
        AppLanguage(
            code = "de",
            nativeName = "Deutsch",
            englishName = "German"
        ),
        AppLanguage(
            code = "ja",
            nativeName = "日本語",
            englishName = "Japanese"
        ),
        AppLanguage(
            code = "pcm",
            nativeName = "Naijá",
            englishName = "Nigerian Pidgin"
        ),
        AppLanguage(
            code = "tr",
            nativeName = "Türkçe",
            englishName = "Turkish"
        ),
        AppLanguage(
            code = "uz",
            nativeName = "Oʻzbek",
            englishName = "Uzbek"
        ),
        AppLanguage(
            code = "fil",
            nativeName = "Filipino",
            englishName = "Filipino"
        ),
        AppLanguage(
            code = "th",
            nativeName = "ไทย",
            englishName = "Thai"
        )
    )

    override fun getSelectedLanguageCode(): Flow<String> =
        appPreferences.getString(KEY_SELECTED_LANGUAGE, AppLanguage.CODE_DEFAULT)

    override suspend fun saveSelectedLanguageCode(code: String) {
        appPreferences.putString(KEY_SELECTED_LANGUAGE, code)
        appPreferences.putBoolean(KEY_LANGUAGE_SELECTED, true)
    }

    companion object {
        const val KEY_SELECTED_LANGUAGE = "selected_language_code"
        const val KEY_LANGUAGE_SELECTED = "is_language_selected"
    }
}

