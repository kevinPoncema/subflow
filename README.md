# SubFlow

**SubFlow** es una aplicación nativa de Android (Kotlin) para **traducir en tiempo real y 100% offline el audio interno del dispositivo entre cualquiera de los idiomas disponibles**, con descarga dinámica de modelos Whisper (baja latencia o alta precisión), subtítulos flotantes arrastrables y doblaje por voz (TTS) multi-idioma.

## Descargar última versión (APK ~46 MB)

- **Descarga directa desde la rama `deploy` (Android 10+, `arm64-v8a`):**
  [Descargar `SubFlow-latest-arm64-v8a.apk`](https://github.com/kevinPoncema/subflow/raw/deploy/SubFlow-latest-arm64-v8a.apk)
- Solo instala el APK en tu teléfono Android, abre **SubFlow**, descarga dentro de la app el perfil de Whisper que prefieras (**Baja latencia ~99 MB**, **Equilibrado ~153 MB** o **Alta precisión ~358 MB**) y el paquete offline de idiomas de ML Kit.

---

## ¿Qué hace la aplicación?

1. **Captura el audio interno del sistema** sin micrófono externo (`MediaProjection` + `AudioPlaybackCapture` en `USAGE_MEDIA` y `USAGE_GAME`, `16 kHz / MONO / PCM 16-bit`), aplicando **triple aislamiento del TTS** (exclusión de `USAGE_ASSISTANT`, del UID de SubFlow y de los UIDs de los motores TTS instalados) y compensación adaptativa de ganancia durante el *ducking*.
2. **Segmenta voz con mínima latencia:** **Silero VAD** (`silero_vad.onnx`, empaquetado en `assets/`) con pre-roll de `~160 ms`, pausa de `180 ms` y segmento máximo de `2.0 s`.
3. **Transcribe en local con Whisper multilingüe (`sherpa-onnx`):** permite elegir y descargar dinámicamente desde la propia app entre:
   - **Baja latencia (Whisper Tiny `int8` · ~99 MB)**
   - **Equilibrado (Whisper Base `int8` · ~153 MB)**
   - **Alta precisión (Whisper Small `int8` · ~358 MB)**
4. **Traduce en el dispositivo (Google ML Kit Translate)** entre cualquier combinación **Origen ↔ Destino** con intercambio rápido (`⇄`):
   - Inglés (`en`), Español (`es`), Italiano (`it`), Alemán (`de`), Ruso (`ru`), Francés (`fr`) y Portugués (`pt`).
5. **Salida configurable (`OutputMode`):**
   - **Solo subtítulos flotantes:** caja oscura semitransparente arrastrable verticalmente sobre cualquier app.
   - **Solo doblaje por voz (TTS):** voz en el idioma destino atenuando el audio original (`AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`) con cola inteligente.
   - **Subtítulos + Doblaje simultáneos.**
6. **Quick Settings Tile:** mosaico nativo **SubFlow Traductor** para activar o detener la traducción desde cualquier app.

---

## ¿Con qué está construida?

| Área | Tecnología / Librería | Rol |
| --- | --- | --- |
| Lenguaje y concurrencia | Kotlin `2.2.10` + Coroutines `1.8.1` | Pipeline paralelo de 3 etapas (`Dispatchers.IO` + `Dispatchers.Default`) |
| UI principal | Jetpack Compose + Material 3 (`Compose BOM 2026.06.00`) | Interfaz claro/oscuro edge-to-edge, gestor de descargas Whisper y selector bidireccional |
| Overlay flotante | Android Views clásicas (`FrameLayout` / `TextView` + `WindowManager`) | Ventana ligera `TYPE_APPLICATION_OVERLAY` desde `Service` sin overhead de `ComposeView` |
| VAD y ASR offline | `com.github.k2-fsa:sherpa-onnx:v1.12.25` (JitPack, `arm64-v8a`) | Silero VAD empaquetado + Whisper multilingüe cargado desde disco (`newFromFile` / `mmap`) |
| Traducción offline | `com.google.mlkit:translate:17.0.3` | Traducción bidireccional local entre pares de idiomas |
| Doblaje TTS | `android.speech.tts.TextToSpeech` + `AudioFocusRequest` | Voz multi-idioma con `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` |
| Arquitectura | SOLID + Patrón Orquestador (`TranslationPipelineOrchestrator`) | Desacoplamiento total entre Android y pipeline de inferencia |

---

## Configuraciones necesarias para desarrollar

1. **Entorno:** Android Studio compatible con **AGP `9.5.3`**, **JDK 11+**, `compileSdk = 37`, `targetSdk = 35`, `minSdk = 29`.
2. **Dispositivo de pruebas:** teléfono físico Android 10+ con arquitectura **`arm64-v8a`** (`ndk { abiFilters += listOf("arm64-v8a") }`).
3. **Asset base requerido:** únicamente `app/src/main/assets/silero_vad.onnx` (~630 KB) se empaqueta en el APK. Los modelos Whisper se descargan dinámicamente en `filesDir/whisper_models/<perfil>/` desde la app.
4. **Compilar:**
   ```bash
   ./gradlew :app:assembleDebug
   ./gradlew :app:assembleRelease
   ```

---

## Documentación técnica

- [Arquitectura, pipeline de 3 etapas y aislamiento TTS (`docs/architecture.md`)](docs/architecture.md)
- [Modelos Whisper dinámicos, Silero VAD y ML Kit (`docs/models-setup.md`)](docs/models-setup.md)
- [Permisos, compatibilidad y solución de problemas (`docs/permissions-and-troubleshooting.md`)](docs/permissions-and-troubleshooting.md)
