package com.example.subflow.config

enum class WhisperModelProfile(
    val id: String,
    val encoderUrl: String,
    val decoderUrl: String,
    val tokensUrl: String,
    val approxSizeMb: Int
) {
    LOW_LATENCY(
        id = "tiny",
        encoderUrl = "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-tiny/resolve/main/tiny-encoder.int8.onnx",
        decoderUrl = "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-tiny/resolve/main/tiny-decoder.int8.onnx",
        tokensUrl = "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-tiny/resolve/main/tiny-tokens.txt",
        approxSizeMb = 99
    ),
    BALANCED(
        id = "base",
        encoderUrl = "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-base/resolve/main/base-encoder.int8.onnx",
        decoderUrl = "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-base/resolve/main/base-decoder.int8.onnx",
        tokensUrl = "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-base/resolve/main/base-tokens.txt",
        approxSizeMb = 153
    ),
    HIGH_ACCURACY(
        id = "small",
        encoderUrl = "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-small/resolve/main/small-encoder.int8.onnx",
        decoderUrl = "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-small/resolve/main/small-decoder.int8.onnx",
        tokensUrl = "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-small/resolve/main/small-tokens.txt",
        approxSizeMb = 358
    );

    companion object {
        val DEFAULT: WhisperModelProfile = LOW_LATENCY

        fun fromId(id: String?): WhisperModelProfile {
            if (id.isNullOrBlank()) return DEFAULT
            return entries.firstOrNull {
                it.id.equals(id, ignoreCase = true) || it.name.equals(id, ignoreCase = true)
            } ?: DEFAULT
        }
    }
}
