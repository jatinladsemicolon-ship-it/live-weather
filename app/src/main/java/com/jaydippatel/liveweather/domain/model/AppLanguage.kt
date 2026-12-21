package com.jaydippatel.liveweather.domain.model

data class AppLanguage(
    val code: String,
    val nativeName: String,
    val englishName: String,
    val isDefault: Boolean = false
) {
    companion object {
        const val CODE_DEFAULT = "system"
    }
}

