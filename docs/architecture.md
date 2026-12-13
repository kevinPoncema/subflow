# Arquitectura de SubFlow

SubFlow está estructurada siguiendo **principios SOLID**, el **patrón Orquestador** y **cero valores quemados** (*hardcoded*), separando estrictamente el ciclo de vida de Android de la lógica de procesamiento de audio, inferencia ONNX, traducción y salida.

---

## 1. Visión general de capas

1. **Capa de configuración (`com.example.subflow.config`):**
   - `PipelineConfig`: fuente única de verdad para rutas de `assets`, frecuencias de muestreo, ventanas de VAD, límites de segmentación, hilos de inferencia, constantes de notificación, claves de `SharedPreferences` y acciones/extras de `Intent`.
   - `SupportedSourceLanguage`: enum que mapea cada idioma entre su código de ML Kit (`mlKitCode`), su código de Whisper (`whisperCode`) y su nombre de presentación (`displayName`).
   - `OutputMode`: enum que modela explícitamente `SUBTITLES_ONLY`, `VOICE_DUBBING_ONLY` y `SUBTITLES_AND_VOICE`.
   - `TranslationPreferencesRepository`: persistencia compartida mediante `SharedPreferences` entre `MainActivity`, `TranslationTileService`, `PermissionBridgeActivity` y `TranslationForegroundService`.

2. **Capa de pipeline (`com.example.subflow.pipeline`):**
   - `PipelineContracts.kt`: define las 5 interfaces de inversión de dependencias (DIP):
     - `AudioChunkSource`
     - `SpeechSegmenter`
     - `SpeechTranscriber`
     - `TextTranslator`
     - `OutputDispatcher`
   - `TranslationPipelineOrchestrator`: orquestador central desacoplado de las implementaciones concretas.
   - Implementaciones de responsabilidad única (SRP): `InternalAudioCapturer`, `VoiceActivitySegmenter`, `WhisperSpeechTranscriber`, `OfflineSpanishTranslator`, `TranslationOutputDispatcher`, `SpanishVoiceSpeaker` y `ForegroundNotificationHelper`.

3. **Capa de componentes Android (`com.example.subflow`):**
   - `TranslationForegroundService`: únicamente gestiona el ciclo de vida del servicio en primer plano (`FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION`), valida assets y construye/delega en `TranslationPipelineOrchestrator`.
   - `TranslationTileService`: controla el mosaico de Ajustes Rápidos sincronizado mediante `TranslationState`.
   - `PermissionBridgeActivity`: actividad translúcida (`@android:style/Theme.Translucent.NoTitleBar`) sin animaciones que solicita el consentimiento de `MediaProjection` y arranca el servicio.
   - `SubtitleOverlayManager`: gestiona la ventana flotante arrastrable en `WindowManager`.

4. **Capa de presentación (`com.example.subflow.ui`):**
   - `SubFlowTheme`, `SubFlowUiState` y `SubFlowScreen` en Jetpack Compose Material 3 con flujo de datos unidireccional desde `MainActivity`.

---

## 2. Flujo de datos del pipeline

```mermaid
flowchart LR
    A["Audio interno del sistema\n(USAGE_MEDIA / USAGE_GAME)"] --> B["InternalAudioCapturer\n(16kHz MONO PCM16 -> FloatArray)"]
    B --> C["VoiceActivitySegmenter\n(Silero VAD: pausa 350ms o máx 4s)"]
    C -->|"Segmento hablado completo"| D["WhisperSpeechTranscriber\n(OfflineRecognizer + Whisper, 3 hilos)"]
    D -->|"Texto en idioma origen"| E["OfflineSpanishTranslator\n(ML Kit Translate -> Español)"]
    E -->|"Texto traducido"| F["TranslationOutputDispatcher\n(OutputMode)"]
    F -->|"includesSubtitles"| G["SubtitleOverlayManager\n(WindowManager Overlay)"]
    F -->|"includesVoiceDubbing"| H["SpanishVoiceSpeaker\n(TTS + AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)"]
```

Dentro de `TranslationPipelineOrchestrator.start(scope)`, el ciclo principal se ejecuta en `Dispatchers.IO` llamando en secuencia cinco operaciones atómicas y legibles:
1. `captureAudioChunk()`
2. `extractSpeechSegment(chunk)`
3. `transcribeSegment(segment)`
4. `translateToSpanish(text)`
5. `dispatchOutput(translatedText, originalText)`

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
    P->>S: ContextCompat.startForegroundService(resultCode, data, lang, mode)
    P->>P: finishWithoutAnimation()
    S->>S: startForeground(FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
    S->>S: getMediaProjection(resultCode, resultData)
    S->>S: Carga Silero VAD y Whisper en Dispatchers.IO
    S->>O: orchestrator.start(serviceScope)
    S-->>T: TranslationState.setRunning(true) -> STATE_ACTIVE
```

> **Regla crítica de Android 10–15+:** `startForeground()` con `ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION` siempre se invoca **antes** de obtener el objeto `MediaProjection`, evitando `SecurityException`.

---

## 4. Concurrencia, prevención de ANR y seguridad JNI

- **Carga asíncrona de modelos pesados:** los archivos Whisper Small superan los ~350 MB. `TranslationForegroundService` instancia `VoiceActivitySegmenter` y `WhisperSpeechTranscriber` en `Dispatchers.IO`, mostrando un estado visual *"Cargando modelos Whisper en memoria…"* sin bloquear el hilo principal ni disparar ANR.
- **Propiedad de recursos nativos (JNI):** la inferencia y la liberación de los punteros nativos (`OfflineRecognizer`, `OfflineStream`, `Vad`) están protegidas mediante banderas `AtomicBoolean` y orden inverso estricto en `TranslationPipelineOrchestrator.releaseAll()`:
  1. Se detiene `AudioChunkSource` primero para desbloquear `AudioRecord.read()`.
  2. Se cancela el `Job` del pipeline y, al finalizar (`finally` / `invokeOnCompletion`), se liberan en orden inverso: `OutputDispatcher` → `TextTranslator` → `SpeechTranscriber` → `SpeechSegmenter` → `AudioChunkSource`.
  3. Esto evita condiciones de carrera (*use-after-free*) sobre JNI al detener el servicio en mitad de una decodificación.
- **Control térmico y de memoria:**
  - `PipelineConfig.INFERENCE_THREADS = 3` para Whisper y `VAD_THREADS = 1` para Silero VAD.
  - `android:largeHeap="true"` en `AndroidManifest.xml`.
  - `androidResources { noCompress += listOf("onnx", "txt") }` en `app/build.gradle.kts` para evitar descompresión en memoria y acelerar el acceso desde `AssetManager`.

---

## 5. Por qué el overlay usa Views clásicas y no `ComposeView`

`SubtitleOverlayManager` infla `res/layout/view_subtitle_overlay.xml` (`FrameLayout` + `LinearLayout` + `TextView`) directamente sobre `WindowManager` con `TYPE_APPLICATION_OVERLAY` y `FLAG_NOT_FOCUSABLE`.

Aunque toda la pantalla de configuración usa Jetpack Compose, el overlay se mantiene deliberadamente con Views clásicas porque se adjunta desde un `Service` sin `Activity`: usar `ComposeView` requeriría mantener manualmente un `LifecycleOwner`, `SavedStateRegistryOwner` y `ViewModelStoreOwner` sintéticos, añadiendo complejidad y riesgo de fugas sin beneficio visual para una caja de subtítulos ligera.
