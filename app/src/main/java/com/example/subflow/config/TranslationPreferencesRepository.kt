package com.example.subflow.config

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

class TranslationPreferencesRepository(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PipelineConfig.PREFS_FILE_NAME,
        Context.MODE_PRIVATE
    )

    var sourceLanguage: SupportedLanguage
        get() = SupportedLanguage.fromMlKitCode(
            code = prefs.getString(
                PipelineConfig.PREF_KEY_SOURCE_LANGUAGE,
                SupportedLanguage.DEFAULT_SOURCE.mlKitCode
            ),
            fallback = SupportedLanguage.DEFAULT_SOURCE
        )
        set(value) {
            prefs.edit {
                putString(PipelineConfig.PREF_KEY_SOURCE_LANGUAGE, value.mlKitCode)
            }
        }

    var targetLanguage: SupportedLanguage
        get() = SupportedLanguage.fromMlKitCode(
            code = prefs.getString(
                PipelineConfig.PREF_KEY_TARGET_LANGUAGE,
                SupportedLanguage.DEFAULT_TARGET.mlKitCode
            ),
            fallback = SupportedLanguage.DEFAULT_TARGET
        )
        set(value) {
            prefs.edit {
                putString(PipelineConfig.PREF_KEY_TARGET_LANGUAGE, value.mlKitCode)
            }
        }

    var outputMode: OutputMode
        get() = OutputMode.fromName(
            prefs.getString(
                PipelineConfig.PREF_KEY_OUTPUT_MODE,
                OutputMode.DEFAULT.name
            )
        )
        set(value) {
            prefs.edit {
                putString(PipelineConfig.PREF_KEY_OUTPUT_MODE, value.name)
            }
        }

    var whisperModelProfile: WhisperModelProfile
        get() = WhisperModelProfile.fromId(
            prefs.getString(
                PipelineConfig.PREF_KEY_WHISPER_PROFILE,
                WhisperModelProfile.DEFAULT.id
            )
        )
        set(value) {
            prefs.edit {
                putString(PipelineConfig.PREF_KEY_WHISPER_PROFILE, value.id)
            }
        }

    fun setLanguagePair(source: SupportedLanguage, target: SupportedLanguage) {
        prefs.edit {
            putString(PipelineConfig.PREF_KEY_SOURCE_LANGUAGE, source.mlKitCode)
            putString(PipelineConfig.PREF_KEY_TARGET_LANGUAGE, target.mlKitCode)
        }
    }
}
