package com.example.subflow.config

import com.google.mlkit.nl.translate.TranslateLanguage

enum class SupportedSourceLanguage(
    val mlKitCode: String,
    val whisperCode: String,
    val displayName: String
) {
    ENGLISH(
        mlKitCode = TranslateLanguage.ENGLISH,
        whisperCode = "en",
        displayName = "Inglés (English)"
    ),
    ITALIAN(
        mlKitCode = TranslateLanguage.ITALIAN,
        whisperCode = "it",
        displayName = "Italiano (Italiano)"
    ),
    GERMAN(
        mlKitCode = TranslateLanguage.GERMAN,
        whisperCode = "de",
        displayName = "Alemán (Deutsch)"
    ),
    RUSSIAN(
        mlKitCode = TranslateLanguage.RUSSIAN,
        whisperCode = "ru",
        displayName = "Ruso (Русский)"
    ),
    FRENCH(
        mlKitCode = TranslateLanguage.FRENCH,
        whisperCode = "fr",
        displayName = "Francés (Français)"
    ),
    PORTUGUESE(
        mlKitCode = TranslateLanguage.PORTUGUESE,
        whisperCode = "pt",
        displayName = "Portugués (Português)"
    );

    companion object {
        val DEFAULT: SupportedSourceLanguage = ENGLISH

        fun fromMlKitCode(code: String?): SupportedSourceLanguage {
            if (code.isNullOrBlank()) return DEFAULT
            return entries.firstOrNull { it.mlKitCode.equals(code, ignoreCase = true) } ?: DEFAULT
        }
    }
}
