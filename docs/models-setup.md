# Configuración de Modelos (Whisper, Silero VAD y ML Kit)

SubFlow ejecuta reconocimiento de voz y traducción completamente en el dispositivo. Por el tamaño de los archivos binarios, los modelos ONNX se excluyen de Git (`.gitignore`) y deben ubicarse manualmente en `app/src/main/assets/`.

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

> **Importante:** los nombres de archivo deben coincidir exactamente con las constantes definidas en `PipelineConfig.kt`:
> - `VAD_MODEL_PATH = "silero_vad.onnx"`
> - `WHISPER_ENCODER_PATH = "stt/encoder.onnx"`
> - `WHISPER_DECODER_PATH = "stt/decoder.onnx"`
> - `WHISPER_TOKENS_PATH = "stt/tokens.txt"`

Si alguno de estos archivos falta al iniciar el servicio, `ForegroundNotificationHelper.findMissingModelAssets()` lo detecta de forma defensiva, informa exactamente qué archivos faltan en la notificación, en el overlay y en Logcat, y evita cierres inesperados.

---

## 2. Dónde obtener los modelos compatibles con `sherpa-onnx`

1. **Silero VAD (`silero_vad.onnx`):**
   - Disponible en los lanzamientos oficiales de `k2-fsa/sherpa-onnx` (archivo `silero_vad.onnx`, ~630 KB).
2. **Whisper multilingüe para `sherpa-onnx`:**
   - Descarga un paquete preconvertido de Whisper multilingüe (no los modelos `.en` de solo inglés) desde las releases de modelos ASR de `k2-fsa/sherpa-onnx` (por ejemplo, `sherpa-onnx-whisper-tiny`, `sherpa-onnx-whisper-base` o `sherpa-onnx-whisper-small`).
   - Dentro del archivo comprimido encontrarás versiones `fp32` y cuantizadas `int8` (por ejemplo `small-encoder.int8.onnx`, `small-decoder.int8.onnx` y `small-tokens.txt`).
   - **Renombra** los archivos elegidos a `encoder.onnx`, `decoder.onnx` y `tokens.txt` dentro de `app/src/main/assets/stt/`.

### Recomendación de variantes Whisper para móviles

| Variante (int8) | Tamaño aprox. | Latencia típica | Recomendación |
| --- | --- | --- | --- |
| `whisper-tiny` (int8) | ~110 MB | Muy baja (~0.3–0.6 s) | Ideal para dispositivos de gama media o prioridad absoluta en velocidad |
| `whisper-base` (int8) | ~165 MB | Baja (~0.5–1.0 s) | Excelente equilibrio entre velocidad y precisión multilingüe |
| `whisper-small` (int8) | ~360 MB | Media (~1.0–2.2 s) | Alta precisión multilingüe; requiere teléfono `arm64-v8a` con buena RAM |

---

## 3. Idiomas soportados (`SupportedSourceLanguage`)

La única fuente de verdad de idiomas es el enum `app/src/main/java/com/example/subflow/config/SupportedSourceLanguage.kt`:

| Enum | Código ML Kit | Código Whisper | Nombre en UI |
| --- | --- | --- | --- |
| `ENGLISH` | `en` | `en` | Inglés (English) |
| `ITALIAN` | `it` | `it` | Italiano (Italiano) |
| `GERMAN` | `de` | `de` | Alemán (Deutsch) |
| `RUSSIAN` | `ru` | `ru` | Ruso (Русский) |
| `FRENCH` | `fr` | `fr` | Francés (Français) |
| `PORTUGUESE` | `pt` | `pt` | Portugués (Português) |

### Cómo añadir un nuevo idioma
Agrega una única entrada al enum `SupportedSourceLanguage` con su constante `TranslateLanguage.*`, su código ISO de Whisper (2 letras) y su nombre legible. La pantalla de Compose, el repositorio de preferencias, `WhisperSpeechTranscriber` y `OfflineSpanishTranslator` lo reconocerán automáticamente sin modificar ninguna otra clase.

---

## 4. Traducción offline (ML Kit Translate)

- El destino está centralizado en `PipelineConfig.TARGET_ML_KIT_LANGUAGE = TranslateLanguage.SPANISH`.
- Cada par de idiomas pesa ~30 MB y se descarga una sola vez desde la pantalla principal de **SubFlow** usando el botón **Descargar paquete offline**.
- Una vez descargado, el dispositivo puede operar completamente en modo avión / sin conexión.

---

## 5. Optimización de empaquetado y ProGuard/R8

- `app/build.gradle.kts` declara:
  - `androidResources { noCompress += listOf("onnx", "txt") }` para almacenar los modelos como `Stored` (0% compresión) en el APK.
  - `ndk { abiFilters += listOf("arm64-v8a") }` para incluir únicamente librerías nativas ARM de 64 bits.
- `gradle.properties` asigna `-Xmx4096m` al daemon de Gradle para manejar el empaquetado de modelos >250 MB sin `OutOfMemoryError`.
- `app/proguard-rules.pro` y `app/src/main/keepRules/rules.keep` conservan las clases JNI de Sherpa-ONNX:
  ```proguard
  -keep class com.k2fsa.sherpa.onnx.** { *; }
  ```
