#!/usr/bin/env bash
set -Eeuo pipefail

# Teste automatizado do fluxo de assinatura e empacotamento Dual APK (Release + Debug)
# usando exclusivamente keystores descartáveis em diretório temporário isolado.

TMP_DIR="$(mktemp -d)"
cleanup() {
  rm -rf "$TMP_DIR"
}
trap cleanup EXIT

echo "=== 1. Validando resolve-release-version.sh ==="
STABLE_META="$(./scripts/resolve-release-version.sh v1.1.0)"
printf '%s\n' "$STABLE_META" | grep -Fxq "VERSION_NAME=1.1.0"
printf '%s\n' "$STABLE_META" | grep -Fxq "VERSION_CODE=1010099"
printf '%s\n' "$STABLE_META" | grep -Fxq "IS_PRERELEASE=false"

RC_META="$(./scripts/resolve-release-version.sh v1.1.0-rc.1)"
printf '%s\n' "$RC_META" | grep -Fxq "VERSION_NAME=1.1.0-rc.1"
printf '%s\n' "$RC_META" | grep -Fxq "VERSION_CODE=1010071"
printf '%s\n' "$RC_META" | grep -Fxq "IS_PRERELEASE=true"
if ./scripts/resolve-release-version.sh v1.0.0-rc.29 >/dev/null 2>&1; then
  echo "Erro: resolve-release-version.sh deveria rejeitar rc.29." >&2
  exit 1
fi
if ./scripts/resolve-release-version.sh v1.0.0-preview.1 >/dev/null 2>&1; then
  echo "Erro: resolve-release-version.sh deveria rejeitar preview.1." >&2
  exit 1
fi
echo "OK: resolve-release-version.sh"

echo "=== 2. Validando rejeição de configuração parcial no Gradle ==="
PARTIAL_OUT=""
if PARTIAL_OUT="$(DEBUG_KEYSTORE_PATH="/tmp/fake.jks" DEBUG_KEY_ALIAS="test-alias" ./gradlew help 2>&1)"; then
  echo "Erro: Gradle deveria rejeitar configuração parcial de assinatura debug." >&2
  exit 1
fi
if printf '%s' "$PARTIAL_OUT" | grep -Fq "test-alias"; then
  echo "Erro: mensagem de erro de configuração parcial não deve vazar valores." >&2
  exit 1
fi
echo "OK: configuração parcial rejeitada sem vazar valores sensíveis"

echo "=== 3. Gerando keystores descartáveis isoladas ==="
REL_KS="${TMP_DIR}/test-release.jks"
DBG_KS="${TMP_DIR}/test-debug.jks"
TEST_REL_PASS="rel-test-pass-123"
TEST_DBG_PASS="dbg-test-pass-456"

keytool -genkeypair -noprompt \
  -keystore "$REL_KS" \
  -alias test-release \
  -keyalg RSA -keysize 2048 -validity 1 \
  -storepass "$TEST_REL_PASS" -keypass "$TEST_REL_PASS" \
  -dname "CN=GymSlut Test Release, OU=QA, O=GymSlut, L=Test, ST=Test, C=BR" >/dev/null 2>&1

keytool -genkeypair -noprompt \
  -keystore "$DBG_KS" \
  -alias test-debug \
  -keyalg RSA -keysize 2048 -validity 1 \
  -storepass "$TEST_DBG_PASS" -keypass "$TEST_DBG_PASS" \
  -dname "CN=GymSlut Test Debug, OU=QA, O=GymSlut, L=Test, ST=Test, C=BR" >/dev/null 2>&1

echo "=== 4. Compilando assembleDebug e assembleRelease assinados ==="
RELEASE_KEYSTORE_PATH="$REL_KS" \
RELEASE_KEYSTORE_PASSWORD="$TEST_REL_PASS" \
RELEASE_KEY_ALIAS="test-release" \
RELEASE_KEY_PASSWORD="$TEST_REL_PASS" \
DEBUG_KEYSTORE_PATH="$DBG_KS" \
DEBUG_KEYSTORE_PASSWORD="$TEST_DBG_PASS" \
DEBUG_KEY_ALIAS="test-debug" \
DEBUG_KEY_PASSWORD="$TEST_DBG_PASS" \
./gradlew assembleDebug assembleRelease \
  -PversionName="1.1.0-rc.1" \
  -PversionCode="1010071" \
  --stacktrace

echo "=== 5. Validando empacotamento positivo (4 assets) ==="
OUT_DIR="${TMP_DIR}/release-assets"
RELEASE_KEYSTORE_PASSWORD="$TEST_REL_PASS" \
DEBUG_KEYSTORE_PASSWORD="$TEST_DBG_PASS" \
./scripts/verify-and-package-release.sh \
  "v1.1.0-rc.1" "1.1.0-rc.1" "1010071" \
  "app/build/outputs/apk/release/app-release.apk" \
  "app/build/outputs/apk/debug/app-debug.apk" \
  "$REL_KS" "test-release" \
  "$DBG_KS" "test-debug" \
  "$OUT_DIR"

for asset in \
  "gym-slut-v1.1.0-rc.1.apk" \
  "gym-slut-v1.1.0-rc.1.apk.sha256" \
  "gym-slut-v1.1.0-rc.1-debug.apk" \
  "gym-slut-v1.1.0-rc.1-debug.apk.sha256"; do
  test -s "${OUT_DIR}/${asset}"
done
echo "OK: 4 assets gerados e validados"

echo "=== 6. Validação negativa: rejeitar mesma keystore para debug e release ==="
if RELEASE_KEYSTORE_PASSWORD="$TEST_REL_PASS" \
   DEBUG_KEYSTORE_PASSWORD="$TEST_REL_PASS" \
   ./scripts/verify-and-package-release.sh \
     "v1.1.0-rc.1" "1.1.0-rc.1" "1010071" \
     "app/build/outputs/apk/release/app-release.apk" \
     "app/build/outputs/apk/debug/app-debug.apk" \
     "$REL_KS" "test-release" \
     "$REL_KS" "test-release" \
     "${TMP_DIR}/neg-same-cert" >/dev/null 2>&1; then
  echo "Erro: script deveria rejeitar certificados iguais entre debug e release." >&2
  exit 1
fi
echo "OK: certificados idênticos rejeitados"

echo "=== 7. Validação negativa: rejeitar APK faltante ==="
if RELEASE_KEYSTORE_PASSWORD="$TEST_REL_PASS" \
   DEBUG_KEYSTORE_PASSWORD="$TEST_DBG_PASS" \
   ./scripts/verify-and-package-release.sh \
     "v1.1.0-rc.1" "1.1.0-rc.1" "1010071" \
     "app/build/outputs/apk/release/app-release.apk" \
     "${TMP_DIR}/nao-existe.apk" \
     "$REL_KS" "test-release" \
     "$DBG_KS" "test-debug" \
     "${TMP_DIR}/neg-missing" >/dev/null 2>&1; then
  echo "Erro: script deveria rejeitar APK faltante." >&2
  exit 1
fi
echo "OK: APK faltante rejeitado"

echo "=== Todos os testes de assinatura e empacotamento passaram! ==="
