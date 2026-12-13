package com.example.subflow.config

enum class OutputMode(
    val includesSubtitles: Boolean,
    val includesVoiceDubbing: Boolean
) {
    SUBTITLES_ONLY(
        includesSubtitles = true,
        includesVoiceDubbing = false
    ),
    VOICE_DUBBING_ONLY(
        includesSubtitles = false,
        includesVoiceDubbing = true
    ),
    SUBTITLES_AND_VOICE(
        includesSubtitles = true,
        includesVoiceDubbing = true
    );

    companion object {
        val DEFAULT: OutputMode = SUBTITLES_ONLY

        fun fromName(name: String?): OutputMode {
            if (name.isNullOrBlank()) return DEFAULT
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: DEFAULT
        }
    }
}
