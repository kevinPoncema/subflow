package com.example.subflow.config

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

class TranslationPreferencesRepository(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PipelineConfig.PREFS_FILE_NAME,
        Context.MODE_PRIVATE
    )

    var sourceLanguage: SupportedSourceLanguage
        get() = SupportedSourceLanguage.fromMlKitCode(
            prefs.getString(
                PipelineConfig.PREF_KEY_SOURCE_LANGUAGE,
                SupportedSourceLanguage.DEFAULT.mlKitCode
            )
        )
        set(value) {
            prefs.edit {
                putString(PipelineConfig.PREF_KEY_SOURCE_LANGUAGE, value.mlKitCode)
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
}
