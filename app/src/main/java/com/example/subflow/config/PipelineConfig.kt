package com.example.subflow.config

object PipelineConfig {

    // Rutas de modelos en app/src/main/assets/
    const val VAD_MODEL_PATH: String = "silero_vad.onnx"
    const val WHISPER_ENCODER_PATH: String = "stt/encoder.onnx"
    const val WHISPER_DECODER_PATH: String = "stt/decoder.onnx"
    const val WHISPER_TOKENS_PATH: String = "stt/tokens.txt"

    const val ASSET_KEY_VAD: String = "vad"
    const val ASSET_KEY_WHISPER_ENCODER: String = "whisper_encoder"
    const val ASSET_KEY_WHISPER_DECODER: String = "whisper_decoder"
    const val ASSET_KEY_WHISPER_TOKENS: String = "whisper_tokens"

    val MODEL_ASSET_PATHS: Map<String, String> = mapOf(
        ASSET_KEY_VAD to VAD_MODEL_PATH,
        ASSET_KEY_WHISPER_ENCODER to WHISPER_ENCODER_PATH,
        ASSET_KEY_WHISPER_DECODER to WHISPER_DECODER_PATH,
        ASSET_KEY_WHISPER_TOKENS to WHISPER_TOKENS_PATH
    )

    val REQUIRED_ASSET_PATHS: List<String> = MODEL_ASSET_PATHS.values.toList()

    // Parámetros de audio, VAD y segmentación optimizados para baja latencia
    const val SAMPLE_RATE_HZ: Int = 16000
    const val VAD_WINDOW_SAMPLES: Int = 512
    const val SILENCE_TIMEOUT_MS: Long = 250L
    const val MAX_SEGMENT_DURATION_MS: Long = 2500L
    const val MIN_SPEECH_DURATION_MS: Long = 200L
    const val VAD_THRESHOLD: Float = 0.5f
    const val VAD_THREADS: Int = 1
    const val INFERENCE_THREADS: Int = 4
    const val SEGMENT_QUEUE_CAPACITY: Int = 2
    const val PCM_NORMALIZATION_FACTOR: Float = 32768.0f
    const val NORMALIZED_AUDIO_MIN: Float = -1.0f
    const val NORMALIZED_AUDIO_MAX: Float = 1.0f
    const val BYTES_PER_PCM_16_SAMPLE: Int = 2
    const val AUDIO_RECORD_BUFFER_MULTIPLIER: Int = 2
    const val AUDIO_RECORD_MIN_CHUNKS_BUFFER: Int = 4
    const val FEATURE_DIM: Int = 80
    const val MILLIS_PER_SECOND: Long = 1000L

    val MAX_SEGMENT_SAMPLES: Int =
        ((SAMPLE_RATE_HZ * MAX_SEGMENT_DURATION_MS) / MILLIS_PER_SECOND).toInt()
    val MIN_SEGMENT_SAMPLES: Int =
        ((SAMPLE_RATE_HZ * MIN_SPEECH_DURATION_MS) / MILLIS_PER_SECOND).toInt()
    val SILENCE_TIMEOUT_SAMPLES: Int =
        ((SAMPLE_RATE_HZ * SILENCE_TIMEOUT_MS) / MILLIS_PER_SECOND).toInt()
    val SILENCE_TIMEOUT_SECONDS: Float = SILENCE_TIMEOUT_MS / MILLIS_PER_SECOND.toFloat()
    val MAX_SEGMENT_DURATION_SECONDS: Float = MAX_SEGMENT_DURATION_MS / MILLIS_PER_SECOND.toFloat()
    val MIN_SPEECH_DURATION_SECONDS: Float = MIN_SPEECH_DURATION_MS / MILLIS_PER_SECOND.toFloat()

    // Configuración de Whisper y TTS
    const val WHISPER_TASK_TRANSCRIBE: String = "transcribe"
    const val DECODING_METHOD_GREEDY: String = "greedy_search"
    const val INFERENCE_PROVIDER: String = "cpu"
    const val TTS_SPEECH_RATE: Float = 1.15f
    const val TTS_UTTERANCE_PREFIX: String = "subflow_tts_"
    const val TTS_MAX_QUEUED_UTTERANCES: Int = 2

    // Dimensiones del overlay flotante
    const val OVERLAY_INITIAL_BOTTOM_OFFSET_DP: Float = 72f
    const val OVERLAY_EDGE_MARGIN_DP: Float = 16f
    const val OVERLAY_MIN_HEIGHT_DP: Float = 64f

    // Notificación, códigos de solicitud y acciones/extras de Intent
    const val NOTIFICATION_CHANNEL_ID: String = "subflow_translation_channel"
    const val NOTIFICATION_ID: Int = 1001
    const val REQUEST_CODE_PERMISSION_BRIDGE: Int = 2001
    const val REQUEST_CODE_OPEN_APP: Int = 3001
    const val REQUEST_CODE_STOP_SERVICE: Int = 3002

    const val ACTION_START: String = "com.example.subflow.action.START"
    const val ACTION_STOP: String = "com.example.subflow.action.STOP"
    const val ACTION_UPDATE_SETTINGS: String = "com.example.subflow.action.UPDATE_SETTINGS"

    const val EXTRA_RESULT_CODE: String = "com.example.subflow.extra.RESULT_CODE"
    const val EXTRA_RESULT_DATA: String = "com.example.subflow.extra.RESULT_DATA"
    const val EXTRA_SOURCE_LANG: String = "com.example.subflow.extra.SOURCE_LANG"
    const val EXTRA_TARGET_LANG: String = "com.example.subflow.extra.TARGET_LANG"
    const val EXTRA_OUTPUT_MODE: String = "com.example.subflow.extra.OUTPUT_MODE"

    // SharedPreferences
    const val PREFS_FILE_NAME: String = "subflow_preferences"
    const val PREF_KEY_SOURCE_LANGUAGE: String = "source_language"
    const val PREF_KEY_TARGET_LANGUAGE: String = "target_language"
    const val PREF_KEY_OUTPUT_MODE: String = "output_mode"

    // URI de ajustes de superposición
    const val PACKAGE_URI_SCHEME: String = "package"
}
