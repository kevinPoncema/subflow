package com.example.subflow.config

import com.google.mlkit.nl.translate.TranslateLanguage

enum class SupportedLanguage(
    val mlKitCode: String,
    val whisperCode: String,
    val ttsLocaleTag: String,
    val ttsFallbackLocaleTag: String,
    val displayName: String,
    val shortName: String
) {
    ENGLISH(
        mlKitCode = TranslateLanguage.ENGLISH,
        whisperCode = "en",
        ttsLocaleTag = "en-US",
        ttsFallbackLocaleTag = "en",
        displayName = "Inglés (English)",
        shortName = "Inglés"
    ),
    SPANISH(
        mlKitCode = TranslateLanguage.SPANISH,
        whisperCode = "es",
        ttsLocaleTag = "es-ES",
        ttsFallbackLocaleTag = "es",
        displayName = "Español (Español)",
        shortName = "Español"
    ),
    ITALIAN(
        mlKitCode = TranslateLanguage.ITALIAN,
        whisperCode = "it",
        ttsLocaleTag = "it-IT",
        ttsFallbackLocaleTag = "it",
        displayName = "Italiano (Italiano)",
        shortName = "Italiano"
    ),
    GERMAN(
        mlKitCode = TranslateLanguage.GERMAN,
        whisperCode = "de",
        ttsLocaleTag = "de-DE",
        ttsFallbackLocaleTag = "de",
        displayName = "Alemán (Deutsch)",
        shortName = "Alemán"
    ),
    RUSSIAN(
        mlKitCode = TranslateLanguage.RUSSIAN,
        whisperCode = "ru",
        ttsLocaleTag = "ru-RU",
        ttsFallbackLocaleTag = "ru",
        displayName = "Ruso (Русский)",
        shortName = "Ruso"
    ),
    FRENCH(
        mlKitCode = TranslateLanguage.FRENCH,
        whisperCode = "fr",
        ttsLocaleTag = "fr-FR",
        ttsFallbackLocaleTag = "fr",
        displayName = "Francés (Français)",
        shortName = "Francés"
    ),
    PORTUGUESE(
        mlKitCode = TranslateLanguage.PORTUGUESE,
        whisperCode = "pt",
        ttsLocaleTag = "pt-BR",
        ttsFallbackLocaleTag = "pt",
        displayName = "Portugués (Português)",
        shortName = "Portugués"
    );

    companion object {
        val DEFAULT_SOURCE: SupportedLanguage = ENGLISH
        val DEFAULT_TARGET: SupportedLanguage = SPANISH

        fun fromMlKitCode(
            code: String?,
            fallback: SupportedLanguage = DEFAULT_SOURCE
        ): SupportedLanguage {
            if (code.isNullOrBlank()) return fallback
            return entries.firstOrNull { it.mlKitCode.equals(code, ignoreCase = true) } ?: fallback
        }
    }
}
