#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

PUBLISH=false
VERSION_TAG=""

for arg in "$@"; do
    case "$arg" in
        --publish)
            PUBLISH=true
            ;;
        -h|--help)
            cat <<'EOF'
Uso: ./scripts/prepare-release.sh [TAG] [--publish]

Compila el APK release firmado de SubFlow, genera su checksum SHA-256 en dist/
y opcionalmente crea el tag y publica el Release en GitHub desde la rama deploy.

Ejemplos:
  ./scripts/prepare-release.sh              # Usa versionName de app/build.gradle.kts (ej. v1.0.0)
  ./scripts/prepare-release.sh v1.0.0       # Prepara dist/SubFlow-v1.0.0-arm64-v8a.apk
  ./scripts/prepare-release.sh v1.0.0 --publish  # Sincroniza rama deploy, crea tag y sube a GitHub Releases
EOF
            exit 0
            ;;
        *)
            if [[ -z "$VERSION_TAG" ]]; then
                VERSION_TAG="$arg"
            else
                echo "Error: argumento no reconocido: $arg" >&2
                exit 1
            fi
            ;;
    esac
done

if [[ -z "$VERSION_TAG" ]]; then
    VERSION_NAME="$(sed -n 's/^[[:space:]]*versionName[[:space:]]*=[[:space:]]*"\([^"]*\)".*/\1/p' app/build.gradle.kts | head -n 1)"
    if [[ -z "$VERSION_NAME" ]]; then
        echo "Error: no se pudo leer versionName en app/build.gradle.kts" >&2
        exit 1
    fi
    VERSION_TAG="v${VERSION_NAME#v}"
fi

if [[ ! -f "keystore.properties" ]]; then
    cat >&2 <<'EOF'
Error: no existe keystore.properties en la raíz del proyecto.

Para generar tu keystore de distribución (una sola vez):
  keytool -genkeypair -v -keystore subflow-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias subflow

Luego copia la plantilla y rellena tus contraseñas:
  cp keystore.properties.example keystore.properties
EOF
    exit 1
fi

for required_asset in \
    "app/src/main/assets/silero_vad.onnx" \
    "app/src/main/assets/stt/encoder.onnx" \
    "app/src/main/assets/stt/decoder.onnx" \
    "app/src/main/assets/stt/tokens.txt"; do
    if [[ ! -f "$required_asset" ]]; then
        echo "Error: falta el modelo obligatorio $required_asset" >&2
        exit 1
    fi
done

echo "==> Compilando APK Release firmado ($VERSION_TAG)..."
./gradlew :app:assembleRelease

APK_SOURCE="app/build/outputs/apk/release/app-release.apk"
if [[ ! -f "$APK_SOURCE" ]]; then
    echo "Error: no se encontró $APK_SOURCE. Verifica que keystore.properties apunte a un archivo .jks válido." >&2
    exit 1
fi

mkdir -p dist
OUT_APK="dist/SubFlow-${VERSION_TAG}-arm64-v8a.apk"
OUT_SHA="${OUT_APK}.sha256"

cp "$APK_SOURCE" "$OUT_APK"
(cd dist && sha256sum "$(basename "$OUT_APK")" > "$(basename "$OUT_SHA")")

echo ""
echo "APK listo para distribución:"
ls -lh "$OUT_APK" "$OUT_SHA"
echo ""
cat "$OUT_SHA"

if [[ "$PUBLISH" == "true" ]]; then
    if ! command -v gh >/dev/null 2>&1; then
        echo "Error: instala GitHub CLI (gh) o sube los archivos manualmente en GitHub Releases." >&2
        exit 1
    fi

    if ! gh auth status >/dev/null 2>&1; then
        echo "Error: tu sesión de gh CLI no está activa. Ejecuta primero: gh auth login -h github.com" >&2
        exit 1
    fi

    CURRENT_BRANCH="$(git rev-parse --abbrev-ref HEAD)"
    if [[ -n "$(git status --porcelain)" ]]; then
        echo "Error: tienes cambios sin commitear. Haz commit antes de publicar con --publish." >&2
        exit 1
    fi

    echo ""
    echo "==> Actualizando rama deploy y subiendo tag $VERSION_TAG..."
    git branch -f deploy HEAD
    git push origin "$CURRENT_BRANCH"
    git push origin deploy

    if ! git rev-parse "$VERSION_TAG" >/dev/null 2>&1; then
        git tag -a "$VERSION_TAG" -m "Release $VERSION_TAG"
    fi
    git push origin "$VERSION_TAG"

    echo "==> Publicando GitHub Release $VERSION_TAG..."
    gh release create "$VERSION_TAG" \
        "$OUT_APK" \
        "$OUT_SHA" \
        --target deploy \
        --title "SubFlow $VERSION_TAG" \
        --notes "Distribución oficial de SubFlow $VERSION_TAG (Android 10+, arm64-v8a, Whisper + Silero VAD + ML Kit Translate 100% offline)."

    echo ""
    echo "Release publicado correctamente en GitHub."
else
    cat <<EOF

Siguiente paso para publicar en GitHub Releases (soporta APKs de hasta 2 GB):
  Opción 1 (desde la web):
    1. Sube tu rama deploy y tag:
       git branch -f deploy HEAD && git push origin deploy
       git tag -a $VERSION_TAG -m "Release $VERSION_TAG" && git push origin $VERSION_TAG
    2. Abre https://github.com/kevinPoncema/subflow/releases/new
    3. Selecciona el tag $VERSION_TAG y arrastra:
       - $OUT_APK
       - $OUT_SHA

  Opción 2 (automática por terminal tras 'gh auth login -h github.com'):
    ./scripts/prepare-release.sh $VERSION_TAG --publish
EOF
fi
