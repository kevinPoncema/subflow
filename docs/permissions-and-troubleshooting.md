# Permisos, Compatibilidad y Solución de Problemas

---

## 1. Permisos declarados en `AndroidManifest.xml`

| Permiso | Propósito | Solicitud |
| --- | --- | --- |
| `RECORD_AUDIO` | Requerido por Android para inicializar `AudioRecord` incluso en captura interna (`AudioPlaybackCapture`). | En tiempo de ejecución desde `MainActivity`. |
| `FOREGROUND_SERVICE` y `FOREGROUND_SERVICE_MEDIA_PROJECTION` | Mantiene activo `TranslationForegroundService` capturando audio del sistema en segundo plano. | Declarativo + consentimiento interactivo de `MediaProjection`. |
| `POST_NOTIFICATIONS` | Muestra la notificación persistente y el botón **Detener** (Android 13 / API 33+). | En tiempo de ejecución desde `MainActivity`. |
| `SYSTEM_ALERT_WINDOW` | Permite a `SubtitleOverlayManager` dibujar la caja de subtítulos flotante sobre otras aplicaciones. | Ajustes del sistema (`ACTION_MANAGE_OVERLAY_PERMISSION`). |
| `INTERNET` | Usado únicamente para la descarga inicial de paquetes de idiomas de ML Kit Translate. | Declarativo. |

---

## 2. Restricciones de `AudioPlaybackCapture` y audio del sistema

- **Apps compatibles:** YouTube, Chrome, Firefox, VLC, podcasts, videollamadas y juegos que permitan captura de audio (`USAGE_MEDIA` y `USAGE_GAME`).
- **Apps bloqueadas por DRM:** apps como Netflix, Prime Video, Disney+ o Spotify suelen bloquear `AudioPlaybackCapture` a nivel de sistema (`ALLOW_CAPTURE_BY_NONE` / DRM), entregando silencio al capturador por diseño de Android.
- **Sin eco en doblaje por voz:** `InternalAudioCapturer` llama explícitamente a `.excludeUid(Process.myUid())` para que la voz del TTS no vuelva a capturarse, y `VoiceSpeaker` solicita `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` para atenuar temporalmente el audio original mientras habla.

---

## 3. Solución de problemas frecuentes

### La app muestra "Faltan modelos ONNX en assets/"
- Verifica las rutas exactas en `app/src/main/assets/`:
  - `silero_vad.onnx`
  - `stt/encoder.onnx`
  - `stt/decoder.onnx`
  - `stt/tokens.txt`
- Recompila e instala de nuevo (`./gradlew :app:installDebug`).

### Error `UnsatisfiedLinkError` en emulador
- El APK empaqueta binarios únicamente para **`arm64-v8a`**. Ejecútalo en un teléfono físico Android 10+ de 64 bits o en un emulador con imagen `arm64-v8a`.

### El doblaje TTS no se escucha en el idioma destino elegido
- Abre **Ajustes de Android → Accesibilidad / Idioma → Salida de texto a voz** y descarga los datos de voz del idioma destino (por ejemplo Inglés, Italiano, Alemán, Francés, Portugués, Ruso o Español).
- Comprueba en Logcat el tag `VoiceSpeaker` para verificar si el motor TTS informó `LANG_MISSING_DATA`.

### Quiero reducir aún más la latencia
- El pipeline ya separa captura/VAD y Whisper en corutinas paralelas (`Channel` con `DROP_OLDEST`), segmentos máximos de `2.5 s`, pausa de `250 ms` y `4` hilos.
- Si estás usando **Whisper Small** (~360 MB), cambiar los archivos de `app/src/main/assets/stt/` por **Whisper Base `int8`** (~165 MB) o **Whisper Tiny `int8`** (~110 MB) reduce la latencia de inferencia entre 2× y 3× sin cambiar código.

### El mosaico de Ajustes Rápidos no aparece automáticamente
- Desliza dos veces el panel de notificaciones, pulsa el icono de editar mosaicos, busca **SubFlow Traductor** y arrástralo a tus mosaicos activos.
