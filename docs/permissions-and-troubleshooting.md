# Permisos, Compatibilidad y Solución de Problemas

---

## 1. Permisos declarados en `AndroidManifest.xml`

| Permiso | Propósito | Solicitud |
| --- | --- | --- |
| `RECORD_AUDIO` | Requerido por Android para instanciar `AudioRecord` incluso al capturar audio interno vía `AudioPlaybackCapture`. | En tiempo de ejecución desde `MainActivity`. |
| `FOREGROUND_SERVICE` y `FOREGROUND_SERVICE_MEDIA_PROJECTION` | Permite mantener activo `TranslationForegroundService` con captura de audio del sistema en segundo plano. | Declarativo + consentimiento interactivo de `MediaProjection`. |
| `POST_NOTIFICATIONS` | Muestra la notificación persistente con estado del motor y acción rápida **Detener** (Android 13 / API 33+). | En tiempo de ejecución desde `MainActivity`. |
| `SYSTEM_ALERT_WINDOW` | Permite a `SubtitleOverlayManager` dibujar los subtítulos flotantes sobre otras aplicaciones. | Ajustes del sistema (`ACTION_MANAGE_OVERLAY_PERMISSION`). |
| `INTERNET` | Usado **únicamente** para la descarga inicial del paquete offline de ML Kit Translate. | Declarativo. |

---

## 2. Restricciones de `AudioPlaybackCapture` en Android

Android impone reglas de privacidad y derechos de autor a la captura de audio interno:

- **Apps compatibles:** navegadores (Chrome, Firefox), YouTube, reproductores locales (VLC), podcasts, videollamadas o juegos que no deshabiliten captura (`USAGE_MEDIA` y `USAGE_GAME`).
- **Apps bloqueadas por DRM:** servicios como Netflix, Disney+, Prime Video o Spotify suelen marcar su audio con `ALLOW_CAPTURE_BY_NONE` o DRM hardware; en esos casos `AudioRecord` recibirá silencio (ceros) por diseño del sistema operativo.
- **Prevención de eco con doblaje TTS:** `InternalAudioCapturer` llama explícitamente a `.excludeUid(Process.myUid())` para que la voz sintetizada por `SpanishVoiceSpeaker` nunca vuelva a entrar al pipeline de captura. Además, el TTS solicita `AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` para atenuar temporalmente el volumen del video original mientras habla y restaurarlo al terminar cada locución.

---

## 3. Solución de problemas frecuentes

### La app indica "Faltan modelos ONNX en assets/"
- Verifica que los 4 archivos existan con los nombres exactos dentro de `app/src/main/assets/`:
  - `silero_vad.onnx`
  - `stt/encoder.onnx`
  - `stt/decoder.onnx`
  - `stt/tokens.txt`
- Recompila e instala nuevamente (`./gradlew :app:assembleDebug`).

### Error `UnsatisfiedLinkError` al abrir en un emulador
- El proyecto filtra binarios nativos exclusivamente a `arm64-v8a` (`ndk { abiFilters += listOf("arm64-v8a") }`) para reducir el peso del APK.
- Ejecuta la aplicación en un **teléfono físico Android 10+ de 64 bits (`arm64-v8a`)** o en un emulador con imagen de sistema `arm64-v8a`.

### Se ven los subtítulos con texto original pero no se traduce o no aparecen traducciones
- Asegúrate de haber pulsado **Descargar paquete offline** para el idioma de origen seleccionado antes de desconectarte de Internet.
- Comprueba en Logcat el tag `OfflineSpanishTranslator` para confirmar el mensaje `"Modelo ML Kit offline listo"`.

### El doblaje TTS no habla en español
- Verifica en **Ajustes de Android → Accesibilidad / Idioma → Salida de texto a voz** que el motor TTS del dispositivo (por ejemplo, *Servicios de voz de Google*) tenga instalado el paquete de voz **Español**.

### La carga inicial tarda unos segundos al iniciar el servicio
- Con **Whisper Small** (~360 MB), la carga de `encoder.onnx` y `decoder.onnx` en ONNX Runtime ocurre en segundo plano (`Dispatchers.IO`) y puede tardar entre 2 y 8 segundos según el procesador y la memoria del teléfono.
- Si deseas menor tiempo de arranque y menor latencia por frase, puedes sustituir los archivos en `assets/stt/` por **Whisper Base int8** o **Whisper Tiny int8** sin cambiar una sola línea de código.

### El mosaico de Ajustes Rápidos no aparece automáticamente
- Desliza dos veces la barra de notificaciones, toca el icono de editar mosaicos (lápiz), busca **SubFlow Traductor** en la lista inferior y arrástralo a tus mosaicos activos.
