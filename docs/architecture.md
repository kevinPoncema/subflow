# Arquitectura de SubFlow

SubFlow está estructurada siguiendo **principios SOLID**, el **patrón Orquestador** y **cero valores quemados** (*hardcoded*), separando estrictamente el ciclo de vida de Android del pipeline asíncrono de captura, segmentación, transcripción, traducción y salida.

---

## 1. Visión general de capas

1. **Capa de configuración (`com.example.subflow.config`):**
   - `PipelineConfig`: fuente única de verdad para rutas de `assets`, frecuencia de muestreo (`16 kHz`), ventanas de VAD (`512` muestras), pausas (`250 ms`), ventana máxima (`2500 ms`), hilos de inferencia (`4`), capacidad de cola (`2`), constantes de TTS, dimensiones del overlay, notificaciones, claves de `SharedPreferences` y acciones/extras de `Intent`.
   - `SupportedLanguage`: enum unificado para origen y destino que encapsula `mlKitCode`, `whisperCode`, `ttsLocaleTag`, `ttsFallbackLocaleTag`, `displayName` y `shortName`.
   - `OutputMode`: enum explícito con `SUBTITLES_ONLY`, `VOICE_DUBBING_ONLY` y `SUBTITLES_AND_VOICE`.
   - `TranslationPreferencesRepository`: persistencia compartida mediante `SharedPreferences` del par `sourceLanguage` / `targetLanguage` y `outputMode` entre `MainActivity`, `TranslationTileService`, `PermissionBridgeActivity` y `TranslationForegroundService`.

2. **Capa de pipeline (`com.example.subflow.pipeline`):**
   - `PipelineContracts.kt`: define las 5 interfaces de inversión de dependencias (DIP):
     - `AudioChunkSource`
     - `SpeechSegmenter`
     - `SpeechTranscriber`
     - `TextTranslator`
     - `OutputDispatcher`
   - `TranslationPipelineOrchestrator`: orquestador central desacoplado con arquitectura **productor-consumidor asíncrona** para minimizar la latencia.
   - Implementaciones SRP: `InternalAudioCapturer`, `VoiceActivitySegmenter`, `WhisperSpeechTranscriber`, `OfflineTextTranslator`, `TranslationOutputDispatcher`, `VoiceSpeaker` y `ForegroundNotificationHelper`.

3. **Capa de componentes Android (`com.example.subflow`):**
   - `TranslationForegroundService`: gestiona únicamente el ciclo de vida del servicio (`FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION`), la validación defensiva de modelos, la carga asíncrona en `Dispatchers.IO` y la delegación en `TranslationPipelineOrchestrator`.
   - `TranslationTileService`: controla el mosaico de Ajustes Rápidos sincronizado mediante `TranslationState`.
   - `PermissionBridgeActivity`: actividad translúcida (`@android:style/Theme.Translucent.NoTitleBar`) sin animaciones que solicita `MediaProjection` y lanza el servicio con el par de idiomas y modo de salida activos.
   - `SubtitleOverlayManager`: ventana flotante arrastrable verticalmente en `WindowManager`.

4. **Capa de presentación (`com.example.subflow.ui`):**
   - `SubFlowTheme`, `SubFlowUiState` y `SubFlowScreen` en Jetpack Compose Material 3 con selector bidireccional **Origen ↔ Destino**, flujo de datos unidireccional y previews claro/oscuro.

---

## 2. Pipeline productor-consumidor de baja latencia

```mermaid
flowchart LR
    subgraph IO["Productor (Dispatchers.IO)"]
        A["Audio interno\n(USAGE_MEDIA / USAGE_GAME)"] --> B["InternalAudioCapturer\n(16kHz MONO PCM16 -> FloatArray)"]
        B --> C["VoiceActivitySegmenter\n(Silero VAD: pausa 250ms o máx 2.5s)"]
    end

    C -->|"Channel(capacity=2, DROP_OLDEST)"| D

    subgraph CPU["Consumidor (Dispatchers.Default)"]
        D["WhisperSpeechTranscriber\n(OfflineRecognizer + Whisper, 4 hilos)"] --> E["OfflineTextTranslator\n(ML Kit: origen -> destino)"]
        E --> F["TranslationOutputDispatcher\n(OutputMode)"]
    end

    F -->|"includesSubtitles"| G["SubtitleOverlayManager\n(WindowManager Overlay)"]
    F -->|"includesVoiceDubbing"| H["VoiceSpeaker\n(TTS multi-idioma + MAY_DUCK)"]
```

- **Desacoplamiento captura vs. inferencia:** el productor lee `AudioRecord` y ejecuta Silero VAD continuamente sin detenerse mientras Whisper decodifica el segmento anterior.
- **Protección contra retraso acumulado:** el `Channel` acotado con `BufferOverflow.DROP_OLDEST` garantiza que, en diálogos muy rápidos, siempre se procese el habla más reciente en lugar de acumular segundos de cola.
- **Precalentamiento paralelo:** `textTranslator.ensureModelReady()` corre en paralelo al inicio sin retrasar el arranque de la captura de audio.

---

## 3. Flujo de inicio desde el Quick Settings Tile

```mermaid
sequenceDiagram
    participant U as Usuario
    participant T as TranslationTileService
    participant P as PermissionBridgeActivity
    participant S as TranslationForegroundService
    participant O as TranslationPipelineOrchestrator

    U->>T: Toca el mosaico (STATE_INACTIVE)
    T->>P: startActivityAndCollapse (PendingIntent API 34+)
    P->>U: createScreenCaptureIntent()
    U-->>P: RESULT_OK + resultData
    P->>S: ContextCompat.startForegroundService(resultCode, data, source, target, mode)
    P->>P: finishWithoutAnimation()
    S->>S: startForeground(FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
    S->>S: getMediaProjection(resultCode, resultData)
    S->>S: Carga Silero VAD y Whisper en Dispatchers.IO
    S->>O: orchestrator.start(serviceScope)
    S-->>T: TranslationState.setRunning(true) -> STATE_ACTIVE
```

> **Regla crítica de Android 10–15+:** `startForeground()` con `ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION` siempre se ejecuta **antes** de `getMediaProjection()` para evitar `SecurityException`.

---

## 4. Prevención de ANR, memoria y liberación segura de JNI

- **Carga asíncrona en `Dispatchers.IO`:** modelos como Whisper Small (~360 MB) se cargan fuera del hilo principal mientras la UI y el overlay muestran *"Cargando modelos Whisper en memoria…"*.
- **Liberación ordenada en reversa (`releaseAll()`):**
  1. `audioChunkSource.stop()` desbloquea `AudioRecord.read()`.
  2. Se cancela el `Job` del pipeline y, únicamente al concluir tanto el productor como el consumidor (`finally` / `invokeOnCompletion`), se liberan en orden inverso: `OutputDispatcher` → `TextTranslator` → `SpeechTranscriber` → `SpeechSegmenter` → `AudioChunkSource`.
  3. Las banderas `AtomicBoolean` evitan doble liberación y condiciones de carrera JNI.
- **TTS multi-idioma con cola inteligente (`VoiceSpeaker`):**
  - Configura automáticamente `TextToSpeech` en el `ttsLocaleTag` del idioma destino.
  - Usa `QUEUE_ADD` cuando hay menos de `TTS_MAX_QUEUED_UTTERANCES` (2) locuciones pendientes para no cortar palabras, y `QUEUE_FLUSH` si se acumula cola para mantenerse sincronizado.
  - Libera `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` al completarse la última locución pendiente.
- **Overlay con Views clásicas:** `SubtitleOverlayManager` utiliza `res/layout/view_subtitle_overlay.xml` (`FrameLayout` + `TextView`) en lugar de `ComposeView` porque se adjunta desde un `Service` sin `Activity`, evitando gestionar `LifecycleOwner` / `SavedStateRegistryOwner` sintéticos en `WindowManager`.
