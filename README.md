# SubFlow

**Traducción en tiempo real y 100% local (offline) del audio interno de Android hacia español**, diseñada con arquitectura **SOLID**, patrón **Orquestador**, **Jetpack Compose (Material 3)** y motores nativos **Whisper multilingüe + Silero VAD (`sherpa-onnx`) + ML Kit Translate**.

---

## Características principales

- **Captura de audio interno sin micrófono externo:** utiliza `MediaProjection` + `AudioPlaybackCaptureConfiguration` (`USAGE_MEDIA`, `USAGE_GAME`) a `16 kHz / MONO / PCM 16-bit`, excluyendo explícitamente el propio UID de la app para evitar retroalimentación con el TTS.
- **Pipeline 100% offline con baja latencia:**
  - **Silero VAD** (`silero_vad.onnx`) para segmentación inteligente por pausas (`350 ms`) o ventana máxima (`4 s`).
  - **Whisper multilingüe** en `sherpa-onnx` (`OfflineRecognizer` + `OfflineWhisperModelConfig`, limitado a `3` hilos para controlar temperatura y batería).
  - **ML Kit Translate** para traducción local hacia **Español (`es`)**.
- **Modos de salida configurables (`OutputMode`):**
  - **Solo subtítulos flotantes:** ventana flotante arrastrable verticalmente sobre cualquier app (`WindowManager`, `TYPE_APPLICATION_OVERLAY`).
  - **Solo doblaje por voz (TTS):** lectura en español con `TextToSpeech` solicitando `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` para atenuar el volumen original mientras habla.
  - **Subtítulos + Doblaje simultáneos.**
- **Idiomas de origen soportados:** Inglés, Italiano, Alemán, Ruso, Francés y Portugués hacia Español.
- **Acceso rápido desde cualquier app:** mosaico nativo de Ajustes Rápidos (`TranslationTileService`) sincronizado con el estado del servicio.
- **Interfaz moderna en Jetpack Compose (Material 3):** modo claro/oscuro, edge-to-edge, verificación de permisos, estado de modelos ONNX y descarga guiada de paquetes ML Kit.

---

## Stack tecnológico

| Capa | Tecnología |
| --- | --- |
| Lenguaje | Kotlin (`2.2.10`) + Coroutines (`1.8.1`) |
| UI principal | Jetpack Compose + Material 3 (`Compose BOM 2026.06.00`) |
| Overlay flotante | Android Views clásicas (`FrameLayout` / `TextView`) sobre `WindowManager` |
| VAD y ASR offline | `com.github.k2-fsa:sherpa-onnx:v1.12.25` (JitPack, ABI `arm64-v8a`) |
| Traducción offline | `com.google.mlkit:translate:17.0.3` |
| Doblaje por voz | `android.speech.tts.TextToSpeech` + `AudioFocusRequest` |
| Android SDK | `minSdk = 29` (Android 10) · `targetSdk = 35` · `compileSdk = 37` |

---

## Estructura del proyecto

```text
SubFlow/
├── README.md
├── docs/
│   ├── architecture.md                    # Arquitectura SOLID, patrón Orquestador, diagramas y concurrencia
│   ├── models-setup.md                    # Descarga y configuración de modelos Silero VAD, Whisper y ML Kit
│   └── permissions-and-troubleshooting.md # Permisos Android, DRM y solución de problemas
├── gradle/libs.versions.toml
├── gradle.properties                      # -Xmx4096m para empaquetar modelos ONNX grandes
└── app/src/main/
    ├── AndroidManifest.xml                # Permisos, largeHeap="true" y componentes
    ├── assets/                            # (Ignorado en Git; colocar modelos locales aquí)
    │   ├── silero_vad.onnx
    │   └── stt/
    │       ├── encoder.onnx
    │       ├── decoder.onnx
    │       └── tokens.txt
    ├── java/com/example/subflow/
    │   ├── config/
    │   │   ├── OutputMode.kt
    │   │   ├── PipelineConfig.kt
    │   │   ├── SupportedSourceLanguage.kt
    │   │   └── TranslationPreferencesRepository.kt
    │   ├── pipeline/
    │   │   ├── ForegroundNotificationHelper.kt
    │   │   ├── InternalAudioCapturer.kt
    │   │   ├── OfflineSpanishTranslator.kt
    │   │   ├── PipelineContracts.kt
    │   │   ├── SpanishVoiceSpeaker.kt
    │   │   ├── TranslationOutputDispatcher.kt
    │   │   ├── TranslationPipelineOrchestrator.kt
    │   │   ├── VoiceActivitySegmenter.kt
    │   │   └── WhisperSpeechTranscriber.kt
    │   ├── ui/
    │   │   ├── SubFlowScreen.kt
    │   │   ├── SubFlowUiState.kt
    │   │   └── theme/SubFlowTheme.kt
    │   ├── MainActivity.kt
    │   ├── PermissionBridgeActivity.kt
    │   ├── SubtitleOverlayManager.kt
    │   ├── TranslationForegroundService.kt
    │   ├── TranslationState.kt
    │   └── TranslationTileService.kt
    └── res/
```

---

## Requisitos previos e instalación

### 1. Entorno
- Android Studio reciente compatible con **AGP 9.5.3** y **JDK 11+**.
- Dispositivo físico Android **10+ (API 29+)** con arquitectura **`arm64-v8a`** (los emuladores `x86_64` no cargan los binarios `arm64-v8a`).
- Al menos **4 GB de RAM libre** para Gradle (`org.gradle.jvmargs=-Xmx4096m`) al empaquetar modelos Whisper.

### 2. Colocar los modelos ONNX
Los modelos binarios (`.onnx` y `tokens.txt`) están excluidos de Git por su tamaño (~100–360 MB). Descárgalos siguiendo [docs/models-setup.md](docs/models-setup.md) y colócalos exactamente así:

```text
app/src/main/assets/
├── silero_vad.onnx
└── stt/
    ├── encoder.onnx
    ├── decoder.onnx
    └── tokens.txt
```

### 3. Compilar el proyecto
```bash
# Compilar APK de depuración
./gradlew :app:assembleDebug

# Compilar APK de producción (con R8 y reglas ProGuard para JNI)
./gradlew :app:assembleRelease
```

El APK generado quedará en `app/build/outputs/apk/debug/app-debug.apk`.

---

## Guía de uso

1. Abre **SubFlow** en tu dispositivo Android.
2. En **Permisos requeridos**, activa:
   - **Audio interno (Micrófono)** (`RECORD_AUDIO`)
   - **Notificaciones** (`POST_NOTIFICATIONS`, en Android 13+)
   - **Superposición sobre otras apps** (`SYSTEM_ALERT_WINDOW`)
3. En **Idioma y traductor offline**, selecciona el idioma del contenido a escuchar y pulsa **Descargar paquete offline** (requiere Internet únicamente para esa primera descarga de ML Kit).
4. Elige tu **Modo de salida** preferido (`Solo subtítulos flotantes`, `Solo doblaje por voz` o `Subtítulos + Doblaje`).
5. Pulsa **Iniciar traducción ahora** (o añade y toca el mosaico **SubFlow Traductor** desde los Ajustes Rápidos de Android) y acepta el diálogo del sistema para compartir audio/pantalla.
6. Reproduce tu video, podcast o juego. Puedes arrastrar verticalmente la caja de subtítulos a cualquier altura de la pantalla y detener el servicio desde el mosaico, la app o el botón **Detener** de la notificación.

---

## Documentación detallada

- [Arquitectura y concurrencia (`docs/architecture.md`)](docs/architecture.md)
- [Configuración de modelos Whisper, Silero VAD y ML Kit (`docs/models-setup.md`)](docs/models-setup.md)
- [Permisos, compatibilidad y solución de problemas (`docs/permissions-and-troubleshooting.md`)](docs/permissions-and-troubleshooting.md)
