# Modelos Dinámicos de Whisper, Silero VAD y ML Kit

Para mantener el APK ligero (~46 MB en Release), únicamente **Silero VAD** (~630 KB) va empaquetado en `assets/`. Los modelos **Whisper multilingüe** se descargan dinámicamente desde la propia app en el almacenamiento interno (`filesDir/whisper_models/<perfil>/`).

---

## 1. Perfiles descargables de Whisper (`WhisperModelProfile`)

| Perfil | Modelo (`sherpa-onnx` int8) | Tamaño aprox. | Recomendación |
| --- | --- | --- | --- |
| `LOW_LATENCY` | Whisper Tiny (`int8`) | ~99 MB | Respuesta ultrarrápida y menor consumo (por defecto) |
| `BALANCED` | Whisper Base (`int8`) | ~153 MB | Gran equilibrio entre velocidad y precisión |
| `HIGH_ACCURACY` | Whisper Small (`int8`) | ~358 MB | Máxima precisión multilingüe |

- **Descarga segura:** `WhisperModelManager` descarga `tokens.txt`, `encoder.onnx` y `decoder.onnx` desde Hugging Face (`csukuangfj/sherpa-onnx-whisper-*`) usando archivos temporales `.part` con renombrado atómico, progreso en tiempo real (`%` y `MB`), soporte de cancelación y botón de borrado para liberar espacio.
- **Carga directa desde disco:** `WhisperSpeechTranscriber` pasa `assetManager = null` a `OfflineRecognizer` (`newFromFile`), permitiendo mapear los archivos desde disco con menor uso de RAM.

---

## 2. Único archivo empaquetado en `app/src/main/assets/`

```text
app/src/main/assets/
└── silero_vad.onnx   (~630 KB)
```

---

## 3. Idiomas soportados (`SupportedLanguage`)

Cualquier idioma puede elegirse como **Origen** o **Destino**:

| Enum | Código ML Kit | Código Whisper | Locale TTS | Nombre en UI |
| --- | --- | --- | --- | --- |
| `ENGLISH` | `en` | `en` | `en-US` (`en`) | Inglés (English) |
| `SPANISH` | `es` | `es` | `es-ES` (`es`) | Español (Español) |
| `ITALIAN` | `it` | `it` | `it-IT` (`it`) | Italiano (Italiano) |
| `GERMAN` | `de` | `de` | `de-DE` (`de`) | Alemán (Deutsch) |
| `RUSSIAN` | `ru` | `ru` | `ru-RU` (`ru`) | Ruso (Русский) |
| `FRENCH` | `fr` | `fr` | `fr-FR` (`fr`) | Francés (Français) |
| `PORTUGUESE` | `pt` | `pt` | `pt-BR` (`pt`) | Portugués (Português) |

---

## 4. Traducción offline (ML Kit Translate)

Desde la pantalla principal de SubFlow, selecciona el par **Origen → Destino** y pulsa **Descargar paquete offline** (~30 MB por idioma, solo una vez con conexión a Internet).
