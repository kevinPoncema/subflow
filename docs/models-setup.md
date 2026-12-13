# Configuración de Modelos (Whisper, Silero VAD y ML Kit)

SubFlow ejecuta reconocimiento de voz y traducción completamente en el dispositivo. Por su tamaño, los modelos ONNX están excluidos de Git (`.gitignore`) y deben colocarse manualmente en `app/src/main/assets/`.

---

## 1. Estructura exacta en `app/src/main/assets/`

```text
app/src/main/assets/
├── silero_vad.onnx
└── stt/
    ├── encoder.onnx
    ├── decoder.onnx
    └── tokens.txt
```

Los nombres coinciden exactamente con las constantes de `PipelineConfig.kt`:
- `VAD_MODEL_PATH = "silero_vad.onnx"`
- `WHISPER_ENCODER_PATH = "stt/encoder.onnx"`
- `WHISPER_DECODER_PATH = "stt/decoder.onnx"`
- `WHISPER_TOKENS_PATH = "stt/tokens.txt"`

Si falta algún archivo al iniciar el servicio, `ForegroundNotificationHelper.findMissingModelAssets()` lo informa en la notificación, en el overlay y en Logcat sin cerrar la app.

---

## 2. Descarga y selección de variantes Whisper

1. **Silero VAD (`silero_vad.onnx`):** descargar `silero_vad.onnx` (~630 KB) desde las releases oficiales de `k2-fsa/sherpa-onnx`.
2. **Whisper multilingüe para `sherpa-onnx`:** descargar un paquete multilingüe (no los modelos `.en` de solo inglés) desde las releases ASR de `k2-fsa/sherpa-onnx` (por ejemplo `sherpa-onnx-whisper-tiny`, `sherpa-onnx-whisper-base` o `sherpa-onnx-whisper-small`).
3. Renombrar los archivos elegidos (preferiblemente las variantes cuantizadas `int8`) a `encoder.onnx`, `decoder.onnx` y `tokens.txt` dentro de `app/src/main/assets/stt/`.

| Variante (`int8`) | Tamaño aprox. | Latencia típica | Uso recomendado |
| --- | --- | --- | --- |
| `whisper-tiny` (int8) | ~110 MB | Muy baja (~0.3–0.6 s) | Máxima rapidez y menor consumo de batería |
| `whisper-base` (int8) | ~165 MB | Baja (~0.5–1.0 s) | Mejor equilibrio entre velocidad y precisión multilingüe |
| `whisper-small` (int8) | ~360 MB | Media (~1.0–2.0 s) | Máxima precisión multilingüe en teléfonos con buena RAM |

---

## 3. Idiomas soportados (`SupportedLanguage`)

La fuente única de verdad es `app/src/main/java/com/example/subflow/config/SupportedLanguage.kt`. Cualquier idioma del enum puede actuar como **Origen** o **Destino**:

| Enum | Código ML Kit | Código Whisper | Locale TTS | Nombre en UI |
| --- | --- | --- | --- | --- |
| `ENGLISH` | `en` | `en` | `en-US` (`en`) | Inglés (English) |
| `SPANISH` | `es` | `es` | `es-ES` (`es`) | Español (Español) |
| `ITALIAN` | `it` | `it` | `it-IT` (`it`) | Italiano (Italiano) |
| `GERMAN` | `de` | `de` | `de-DE` (`de`) | Alemán (Deutsch) |
| `RUSSIAN` | `ru` | `ru` | `ru-RU` (`ru`) | Ruso (Русский) |
| `FRENCH` | `fr` | `fr` | `fr-FR` (`fr`) | Francés (Français) |
| `PORTUGUESE` | `pt` | `pt` | `pt-BR` (`pt`) | Portugués (Português) |

### Cómo añadir un nuevo idioma
Agrega una nueva entrada al enum `SupportedLanguage` con su constante `TranslateLanguage.*`, su código Whisper de 2 letras, su locale TTS y su nombre. La UI en Compose, `TranslationPreferencesRepository`, `WhisperSpeechTranscriber`, `OfflineTextTranslator` y `VoiceSpeaker` lo soportarán automáticamente.

---

## 4. Traducción offline (ML Kit Translate)

- Desde la app principal, elige el par **Origen → Destino** y pulsa **Descargar paquete offline**.
- ML Kit descarga los paquetes (~30 MB por idioma) una única vez; a partir de ese momento la traducción funciona completamente sin conexión.

---

## 5. Empaquetado y reglas R8/ProGuard

- `app/build.gradle.kts`:
  - `androidResources { noCompress += listOf("onnx", "txt") }` almacena los modelos sin compresión (`Stored`) dentro del APK.
  - `ndk { abiFilters += listOf("arm64-v8a") }` incluye solo librerías nativas de 64 bits.
- `gradle.properties`: `org.gradle.jvmargs=-Xmx4096m` para empaquetar modelos grandes sin `OutOfMemoryError`.
- `app/proguard-rules.pro` y `app/src/main/keepRules/rules.keep`:
  ```proguard
  -keep class com.k2fsa.sherpa.onnx.** { *; }
  ```
