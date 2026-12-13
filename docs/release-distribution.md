# Distribución de APKs sin Play Store (Rama `deploy` + GitHub Releases)

Como el APK de SubFlow incluye modelos Whisper locales (~160–460 MB), **no debe subirse a una rama Git** (GitHub bloquea archivos mayores a 100 MB en ramas). En su lugar, SubFlow usa **rama `deploy` + tags semánticos + GitHub Releases**, que admite archivos gratuitos de hasta **2 GB** con descargas ilimitadas y enlace directo permanente.

---

## ¿Necesito configurar algo en GitHub?

**No necesitas configurar GitHub Actions, Git LFS ni nada de pago.** GitHub Releases ya viene activo en el repositorio.

Solo ten en cuenta estas dos cosas opcionales en GitHub:
1. **Visibilidad del repositorio:** si el repositorio es *Privado*, solo tú y los colaboradores que invites podrán descargar el APK. Si quieres compartir el enlace libremente con cualquiera, configura el repositorio como *Público* en *Settings → Danger Zone → Change visibility*.
2. **Si prefieres publicar desde la terminal** (con `--publish`), autentica una sola vez GitHub CLI:
   ```bash
   gh auth login -h github.com
   ```
   *(Si prefieres subir el APK arrastrándolo desde el navegador en `Releases → Draft a new release`, no necesitas autenticar `gh`).*

---

## Paso 1: Crear tu Keystore de firma (una sola vez)

Firmar tus releases con tu propio keystore garantiza que los usuarios puedan **actualizar de `v1.0.0` a `v1.1.0` encima sin desinstalar la app** ni perder su configuración.

```bash
keytool -genkeypair -v \
  -keystore subflow-release.jks \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -alias subflow
```

Copia la plantilla y escribe tus contraseñas locales:

```bash
cp keystore.properties.example keystore.properties
```

> **Seguridad:** tanto `subflow-release.jks` como `keystore.properties` y `dist/` están ignorados en `.gitignore`. **Guarda una copia de seguridad privada de `subflow-release.jks`** fuera del repositorio; si lo pierdes, no podrás firmar actualizaciones compatibles con versiones anteriores.

---

## Paso 2: Generar y publicar una versión

1. Actualiza `versionCode` y `versionName` en `app/build.gradle.kts` y haz commit en `main`.
2. Ejecuta el script de preparación:

```bash
# Compila APK firmado + SHA-256 en dist/ (para subir manualmente en GitHub)
./scripts/prepare-release.sh v1.0.0

# O compila, actualiza rama deploy, crea tag v1.0.0 y publica en GitHub Releases automáticamente:
./scripts/prepare-release.sh v1.0.0 --publish
```

---

## Paso 3: Compartir el enlace de descarga

Una vez publicado el Release, comparte este enlace permanente:

- **Página de descarga de la última versión:** `https://github.com/kevinPoncema/subflow/releases/latest`

### Instalación en teléfonos Android
1. Abrir el enlace desde el navegador del teléfono (`Android 10+`, arquitectura `arm64-v8a`).
2. Descargar `SubFlow-vX.Y.Z-arm64-v8a.apk`.
3. Tocar el archivo y habilitar *Instalar apps desconocidas* para el navegador.
4. *(Opcional)* Quienes usen **Obtainium** pueden pegar la URL del repositorio `https://github.com/kevinPoncema/subflow` para recibir avisos y actualizaciones automáticas de cada nuevo Release.
