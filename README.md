# SubFlow

**SubFlow** es una aplicación nativa de Android (Kotlin) para **traducir en tiempo real y 100% offline el audio interno del dispositivo entre cualquiera de los idiomas disponibles**, mostrando subtítulos flotantes sobre otras aplicaciones y/o reproduciendo doblaje por voz con atenuación automática del volumen original.

## Descargar última versión (APK)

- **Descarga directa (Android 10+, `arm64-v8a`):** [GitHub Releases — Última versión](https://github.com/kevinPoncema/subflow/releases/latest)
- Para actualizar sin desinstalar, usa siempre los APKs firmados publicados en **Releases** (ver flujo completo en [`docs/release-distribution.md`](docs/release-distribution.md)).

---

## ¿Qué hace la aplicación?

Cuando reproduces un video, podcast, curso o juego en tu teléfono Android, SubFlow:

1. **Captura directamente el audio interno del sistema** sin usar el micrófono externo (mediante `MediaProjection` + `AudioPlaybackCapture`), excluyendo su propio audio para evitar eco o bucles.
2. **Detecta únicamente los fragmentos donde hay voz** con **Silero VAD** y los segmenta automáticamente en pausas cortas (`250 ms`) o bloques máximos de `2.5 s` para mantener baja latencia.
3. **Transcribe la voz de forma local** usando **Whisper multilingüe** sobre ONNX Runtime (`sherpa-onnx`).
4. **Traduce en el dispositivo** entre cualquier par de los 7 idiomas disponibles usando **Google ML Kit Translate** sin conexión a Internet.
5. **Presenta el resultado en vivo** según el modo elegido:
   - **Solo subtítulos flotantes:** ventana oscura semitransparente con esquinas redondeadas que flota sobre cualquier app y se puede arrastrar verticalmente.
   - **Solo doblaje por voz (TTS):** sintetiza la traducción en el idioma de destino atenuando el volumen del video original (`AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`) y con cola inteligente para evitar cortes bruscos.
   - **Subtítulos + Doblaje por voz simultáneos.**
6. **Permite activar o detener la traducción desde cualquier app** mediante un mosaico nativo de Ajustes Rápidos (**SubFlow Traductor**).

### Idiomas soportados (cualquier combinación Origen ↔ Destino)
- **Inglés (`en`)**
- **Español (`es`)**
- **Italiano (`it`)**
- **Alemán (`de`)**
- **Ruso (`ru`)**
- **Francés (`fr`)**
- **Portugués (`pt`)**

Incluye intercambio rápido (`⇄`) desde la pantalla principal.

---

## ¿Con qué está construida?

| Área | Tecnología / Librería | Rol en el proyecto |
| --- | --- | --- |
| Lenguaje y concurrencia | Kotlin `2.2.10` + `kotlinx-coroutines-android:1.8.1` | Pipeline asíncrono productor-consumidor (`Dispatchers.IO` + `Dispatchers.Default`) |
| Interfaz principal | Jetpack Compose + Material 3 (`Compose BOM 2026.06.00`) | Pantalla principal moderna claro/oscuro, edge-to-edge y selector de idiomas |
| Overlay flotante | Android Views clásicas (`FrameLayout` / `TextView` + `WindowManager`) | Ventana flotante ligera (`TYPE_APPLICATION_OVERLAY`) desde `Service` sin overhead de `ComposeView` |
| Captura de audio interno | `MediaProjection` + `AudioPlaybackCaptureConfiguration` + `AudioRecord` | Captura `USAGE_MEDIA` y `USAGE_GAME` a `16 kHz`, `MONO`, `PCM 16-bit` con `excludeUid(Process.myUid())` |
| VAD y reconocimiento de voz | `com.github.k2-fsa:sherpa-onnx:v1.12.25` (JitPack) | **Silero VAD** (`silero_vad.onnx`) + **Whisper multilingüe** (`OfflineRecognizer` + `OfflineWhisperModelConfig`, `4` hilos) |
| Traducción offline | `com.google.mlkit:translate:17.0.3` | Traducción local bidireccional entre pares de idiomas descargados |
| Doblaje por voz | `android.speech.tts.TextToSpeech` + `AudioFocusRequest` | Síntesis de voz en el idioma destino con ducking de audio |
| Arquitectura | SOLID + Patrón Orquestador (`TranslationPipelineOrchestrator`) | Desacoplamiento total entre ciclo de vida Android y pipeline de inferencia |

---

## Configuraciones necesarias para trabajar en el proyecto

### 1. Requisitos de entorno y dispositivo
- **Android Studio** compatible con **AGP `9.5.3`** y **Gradle Wrapper** incluido en el repositorio.
- **JDK 11+** (`sourceCompatibility` y `targetCompatibility` = Java 11).
- **Android SDK:** `compileSdk = 37`, `targetSdk = 35`, `minSdk = 29` (Android 10 o superior).
- **Memoria para Gradle:** el proyecto ya define `org.gradle.jvmargs=-Xmx4096m` en [`gradle.properties`](gradle.properties) para empaquetar modelos ONNX grandes sin errores de memoria.
- **Dispositivo físico `arm64-v8a`:** el proyecto filtra binarios nativos exclusivamente a `arm64-v8a` (`ndk { abiFilters += listOf("arm64-v8a") }`). Para ejecutarlo y depurarlo necesitas un **teléfono Android 10+ de 64 bits** (o emulador con imagen `arm64-v8a`; los emuladores `x86_64` fallarán al cargar las librerías `.so`).

### 2. Repositorios y reglas ya configuradas en el proyecto
- **JitPack** en [`settings.gradle.kts`](settings.gradle.kts) para resolver `com.github.k2-fsa:sherpa-onnx`.
- **Sin compresión para modelos** en [`app/build.gradle.kts`](app/build.gradle.kts): `androidResources { noCompress += listOf("onnx", "txt") }` para acelerar compilación y carga desde `AssetManager`.
- **Heap ampliado** en [`app/src/main/AndroidManifest.xml`](app/src/main/AndroidManifest.xml): `android:largeHeap="true"` para alojar modelos Whisper grandes en memoria.
- **Protección JNI para Release (R8 / ProGuard)** en [`app/proguard-rules.pro`](app/proguard-rules.pro) y [`app/src/main/keepRules/rules.keep`](app/src/main/keepRules/rules.keep): `-keep class com.k2fsa.sherpa.onnx.** { *; }`.

### 3. Clonar el proyecto y colocar los modelos ONNX (paso obligatorio)
Por su tamaño (~110–360 MB), los modelos `.onnx` y `tokens.txt` están excluidos de Git en [`.gitignore`](.gitignore). Después de clonar el repositorio:

```bash
git clone https://github.com/kevinPoncema/subflow.git
cd subflow
```

Descarga **Silero VAD** y un modelo **Whisper multilingüe para `sherpa-onnx`** (recomendado `whisper-base` o `whisper-tiny` cuantizado `int8` para mínima latencia, o `whisper-small` para máxima precisión) y colócalos con **estos nombres exactos**:

```text
app/src/main/assets/
├── silero_vad.onnx
└── stt/
    ├── encoder.onnx
    ├── decoder.onnx
    └── tokens.txt
```

Consulta la guía detallada de descarga, tamaños y comparativa de rendimiento en [`docs/models-setup.md`](docs/models-setup.md).

### 4. Compilar e instalar
```bash
# Compilar APK de depuración
./gradlew :app:assembleDebug

# Instalar directamente en un dispositivo conectado por ADB
./gradlew :app:installDebug

# Compilar APK de producción (con R8 y reglas JNI)
./gradlew :app:assembleRelease
```

---

## Primer uso en el dispositivo

1. Abre **SubFlow** y concede los permisos en la sección **Permisos requeridos**:
   - **Audio interno (Micrófono)** (`RECORD_AUDIO`)
   - **Notificaciones** (`POST_NOTIFICATIONS` en Android 13+)
   - **Superposición sobre otras apps** (`SYSTEM_ALERT_WINDOW`)
2. Selecciona tu par **Origen → Destino** y pulsa **Descargar paquete offline** (requiere conexión a Internet solo la primera vez que descargas cada idioma de ML Kit).
3. Si vas a usar **Doblaje por voz (TTS)**, verifica en *Ajustes de Android → Salida de texto a voz* que tengas instalado el paquete de voz del idioma destino.
4. Elige tu **Modo de salida** y pulsa **Iniciar traducción ahora** (o añade y toca el mosaico **SubFlow Traductor** desde los Ajustes Rápidos de Android).

---

## Estructura del proyecto

```text
SubFlow/
├── README.md
├── docs/
│   ├── architecture.md                    # Arquitectura SOLID, Orquestador, pipeline asíncrono y JNI
│   ├── models-setup.md                    # Descarga de modelos Whisper/VAD, idiomas y ML Kit offline
│   └── permissions-and-troubleshooting.md # Permisos Android, restricciones DRM y solución de problemas
├── gradle/libs.versions.toml
├── gradle.properties                      # -Xmx4096m
└── app/src/main/
    ├── AndroidManifest.xml                # Permisos, largeHeap="true" y servicios
    ├── assets/                            # (Ignorado en Git; colocar modelos ONNX aquí)
    ├── java/com/example/subflow/
    │   ├── config/
    │   │   ├── OutputMode.kt
    │   │   ├── PipelineConfig.kt
    │   │   ├── SupportedLanguage.kt
    │   │   └── TranslationPreferencesRepository.kt
    │   ├── pipeline/
    │   │   ├── ForegroundNotificationHelper.kt
    │   │   ├── InternalAudioCapturer.kt
    │   │   ├── OfflineTextTranslator.kt
    │   │   ├── PipelineContracts.kt
    │   │   ├── TranslationOutputDispatcher.kt
    │   │   ├── TranslationPipelineOrchestrator.kt
    │   │   ├── VoiceActivitySegmenter.kt
    │   │   ├── VoiceSpeaker.kt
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

## Documentación técnica

- [Arquitectura, concurrencia y optimización de latencia (`docs/architecture.md`)](docs/architecture.md)
- [Guía de modelos Whisper, Silero VAD y ML Kit (`docs/models-setup.md`)](docs/models-setup.md)
- [Permisos, compatibilidad y solución de problemas (`docs/permissions-and-troubleshooting.md`)](docs/permissions-and-troubleshooting.md)
- [Distribución de APKs firmados vía rama `deploy` y GitHub Releases (`docs/release-distribution.md`)](docs/release-distribution.md)
