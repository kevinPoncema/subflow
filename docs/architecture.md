# Arquitectura de SubFlow

SubFlow aplica **principios SOLID**, el **patrón Orquestador**, **cero valores quemados** y un **pipeline paralelo de 3 etapas** para lograr mínima latencia y cero interferencia entre doblaje TTS y captura de entrada.

---

## 1. Pipeline paralelo de 3 etapas

```mermaid
flowchart LR
    subgraph S1["Etapa 1 — Dispatchers.IO (THREAD_PRIORITY_AUDIO)"]
        A["Audio interno\n(USAGE_MEDIA / USAGE_GAME)"] --> B["InternalAudioCapturer\n(Buffer reutilizable + AGC ducking)"]
        B --> C["VoiceActivitySegmenter\n(Silero VAD + Pre-roll 160ms\npausa 180ms / máx 2.0s)"]
    end

    C -->|"Channel(cap=2, DROP_OLDEST)"| D

    subgraph S2["Etapa 2 — Dispatchers.Default (MORE_FAVORABLE)"]
        D["WhisperSpeechTranscriber\n(OfflineRecognizer desde disco, 4 hilos\n+ filtro de artefactos no verbales)"]
    end

    D -->|"Channel(cap=4, DROP_OLDEST)"| E

    subgraph S3["Etapa 3 — Dispatchers.Default"]
        E["OfflineTextTranslator\n(ML Kit: origen -> destino)"] --> F["TranslationOutputDispatcher\n(OutputMode)"]
    end

    F -->|"includesSubtitles"| G["SubtitleOverlayManager\n(WindowManager Views clásicas)"]
    F -->|"includesVoiceDubbing"| H["VoiceSpeaker\n(TTS multi-idioma + MAY_DUCK)"]
```

- **Etapa 1 (Captura + VAD):** nunca se bloquea esperando inferencia ni traducción; usa buffer `FloatArray` reutilizable y un anillo *pre-roll* (~160 ms) para no perder la primera sílaba.
- **Etapa 2 (Whisper STT):** arranca el siguiente segmento en cuanto termina el anterior, sin esperar a ML Kit Translate.
- **Etapa 3 (ML Kit + Salida):** traduce y actualiza subtítulos / TTS en paralelo con la siguiente decodificación de Whisper.

---

## 2. Triple aislamiento del TTS y compensación de *ducking*

Para garantizar que el doblaje TTS nunca interfiera con la próxima frase del video:

1. **Aislamiento de Usage:** `VoiceSpeaker` reproduce con `USAGE_ASSISTANT` + `CONTENT_TYPE_SPEECH`, mientras `InternalAudioCapturer` captura únicamente `USAGE_MEDIA` y `USAGE_GAME` y excluye explícitamente `USAGE_ASSISTANT` y `USAGE_ASSISTANCE_ACCESSIBILITY`.
2. **Exclusión de UIDs externos:** `VoiceSpeaker.resolveInstalledTtsEngineUids()` descubre todos los motores TTS del sistema (`com.google.android.tts`, Samsung TTS, etc.) e `InternalAudioCapturer` excluye tanto `Process.myUid()` como todos esos UIDs a nivel de `AudioFlinger`.
3. **Compensación adaptativa durante *ducking*:** mientras `VoiceSpeaker.isSpeaking` es `true`, Android atenúa el video original (~20%). `InternalAudioCapturer` compensa suavemente esa caída de amplitud (hasta `3.0×` sobre el piso de ruido) para que Silero VAD y Whisper sigan escuchando la siguiente frase con claridad.

---

## 3. Gestión dinámica de modelos y seguridad JNI

- `WhisperModelManager` descarga atómicamente los perfiles `LOW_LATENCY`, `BALANCED` y `HIGH_ACCURACY` a `filesDir/whisper_models/<id>/`.
- `TranslationForegroundService` inicializa `VoiceActivitySegmenter` y `WhisperSpeechTranscriber` en `Dispatchers.IO` después de promover el servicio a `FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION` para evitar ANR.
- `TranslationPipelineOrchestrator.releaseAll()` detiene primero `AudioChunkSource`, espera a que terminen las 3 etapas y libera en orden inverso (`OutputDispatcher` → `TextTranslator` → `SpeechTranscriber` → `SpeechSegmenter` → `AudioChunkSource`).
