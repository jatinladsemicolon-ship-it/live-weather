package com.jaydippatel.liveweather.smsModule.domain.catalog

object SecurityQuestionCatalog {
    val questions: List<String> = listOf(
        "What is the name of your favorite friend?",
        "What was your favorite childhood cartoon?",
        "What was your childhood nickname?",
        "What was your favorite food?",
        "What is your favorite movie?"
    )

    fun defaultQuestion(): String = questions.first()
}
