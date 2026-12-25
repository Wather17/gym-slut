#!/usr/bin/env bash
set -Eeuo pipefail

# Teste automatizado dos fluxos independentes de assinatura e empacotamento:
# - Release (produção, 2 assets)
# - Debug de distribuição (workflow manual, 2 assets, versionamento epoch/60)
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

echo "=== 2. Validando resolve-debug-version.sh ==="
DBG_META="$(DEBUG_EPOCH_SECONDS=1798231800 DEBUG_COMMIT_SHA=D4A22FD99999 ./scripts/resolve-debug-version.sh)"
printf '%s\n' "$DBG_META" | grep -Fxq "VERSION_NAME=debug-20261225-d4a22fd"
printf '%s\n' "$DBG_META" | grep -Fxq "VERSION_CODE=29970530"

# Deve rejeitar versionCode <= 1150099 (downgrade em relação à última release acoplada v1.15.0)
if DEBUG_EPOCH_SECONDS=$(( 1150099 * 60 )) DEBUG_COMMIT_SHA=abcdef1 ./scripts/resolve-debug-version.sh >/dev/null 2>&1; then
  echo "Erro: resolve-debug-version.sh deveria rejeitar versionCode <= 1150099." >&2
  exit 1
fi
# Deve rejeitar overflow de Int32 (>= 2147483647)
if DEBUG_EPOCH_SECONDS=$(( 2147483647 * 60 )) DEBUG_COMMIT_SHA=abcdef1 ./scripts/resolve-debug-version.sh >/dev/null 2>&1; then
  echo "Erro: resolve-debug-version.sh deveria rejeitar versionCode >= Int.MAX_VALUE." >&2
  exit 1
fi
if DEBUG_EPOCH_SECONDS=not-a-number DEBUG_COMMIT_SHA=abcdef1 ./scripts/resolve-debug-version.sh >/dev/null 2>&1; then
  echo "Erro: resolve-debug-version.sh deveria rejeitar timestamp inválido." >&2
  exit 1
fi
if DEBUG_EPOCH_SECONDS=1798231800 DEBUG_COMMIT_SHA="bad!" ./scripts/resolve-debug-version.sh >/dev/null 2>&1; then
  echo "Erro: resolve-debug-version.sh deveria rejeitar SHA inválido." >&2
  exit 1
fi
echo "OK: resolve-debug-version.sh"

echo "=== 3. Validando rejeição de configuração parcial no Gradle ==="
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

echo "=== 4. Gerando keystores descartáveis isoladas ==="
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

REL_FP="$(keytool -list -v -keystore "$REL_KS" -alias test-release -storepass "$TEST_REL_PASS" | sed -n 's/^[[:space:]]*SHA256:[[:space:]]*//p' | head -n 1)"

echo "=== 5. Compilando e validando Release independente (2 assets) ==="
RELEASE_KEYSTORE_PATH="$REL_KS" \
RELEASE_KEYSTORE_PASSWORD="$TEST_REL_PASS" \
RELEASE_KEY_ALIAS="test-release" \
RELEASE_KEY_PASSWORD="$TEST_REL_PASS" \
./gradlew assembleRelease \
  -PversionName="1.1.0-rc.1" \
  -PversionCode="1010071" \
  --stacktrace

REL_OUT="${TMP_DIR}/release-assets"
RELEASE_KEYSTORE_PASSWORD="$TEST_REL_PASS" \
./scripts/verify-and-package-release.sh \
  "v1.1.0-rc.1" "1.1.0-rc.1" "1010071" \
  "app/build/outputs/apk/release/app-release.apk" \
  "$REL_KS" "test-release" \
  "$REL_OUT"

for asset in \
  "gym-slut-v1.1.0-rc.1.apk" \
  "gym-slut-v1.1.0-rc.1.apk.sha256"; do
  test -s "${REL_OUT}/${asset}"
done
echo "OK: 2 assets Release gerados e validados"

echo "=== 6. Compilando e validando Debug independente (2 assets) ==="
DEBUG_KEYSTORE_PATH="$DBG_KS" \
DEBUG_KEYSTORE_PASSWORD="$TEST_DBG_PASS" \
DEBUG_KEY_ALIAS="test-debug" \
DEBUG_KEY_PASSWORD="$TEST_DBG_PASS" \
./gradlew assembleDebug \
  -PversionName="debug-20261225-d4a22fd" \
  -PversionCode="29970530" \
  --stacktrace

DBG_OUT="${TMP_DIR}/debug-assets"
DEBUG_KEYSTORE_PASSWORD="$TEST_DBG_PASS" \
FORBID_CERT_SHA256="$REL_FP" \
./scripts/verify-and-package-debug.sh \
  "debug-20261225-d4a22fd" "29970530" \
  "app/build/outputs/apk/debug/app-debug.apk" \
  "$DBG_KS" "test-debug" \
  "$DBG_OUT"

for asset in \
  "gym-slut-debug-20261225-d4a22fd.apk" \
  "gym-slut-debug-20261225-d4a22fd.apk.sha256"; do
  test -s "${DBG_OUT}/${asset}"
done
echo "OK: 2 assets Debug gerados e validados"

echo "=== 7. Validações negativas ==="
if RELEASE_KEYSTORE_PASSWORD="$TEST_REL_PASS" \
   ./scripts/verify-and-package-release.sh \
     "v1.1.0-rc.1" "1.1.0-rc.1" "1010071" \
     "app/build/outputs/apk/debug/app-debug.apk" \
     "$REL_KS" "test-release" \
     "${TMP_DIR}/neg-rel-wrong-apk" >/dev/null 2>&1; then
  echo "Erro: verify-and-package-release.sh deveria rejeitar APK debug." >&2
  exit 1
fi
if RELEASE_KEYSTORE_PASSWORD="$TEST_REL_PASS" \
   ./scripts/verify-and-package-release.sh \
     "v1.1.0-rc.1" "1.1.0-rc.1" "1010071" \
     "${TMP_DIR}/nao-existe.apk" \
     "$REL_KS" "test-release" \
     "${TMP_DIR}/neg-rel-missing" >/dev/null 2>&1; then
  echo "Erro: verify-and-package-release.sh deveria rejeitar APK faltante." >&2
  exit 1
fi
if DEBUG_KEYSTORE_PASSWORD="$TEST_DBG_PASS" \
   ./scripts/verify-and-package-debug.sh \
     "debug-20261225-d4a22fd" "29970530" \
     "app/build/outputs/apk/release/app-release.apk" \
     "$DBG_KS" "test-debug" \
     "${TMP_DIR}/neg-dbg-wrong-apk" >/dev/null 2>&1; then
  echo "Erro: verify-and-package-debug.sh deveria rejeitar APK release." >&2
  exit 1
fi
if DEBUG_KEYSTORE_PASSWORD="$TEST_DBG_PASS" \
   FORBID_CERT_SHA256="$(keytool -list -v -keystore "$DBG_KS" -alias test-debug -storepass "$TEST_DBG_PASS" | sed -n 's/^[[:space:]]*SHA256:[[:space:]]*//p' | head -n 1)" \
   ./scripts/verify-and-package-debug.sh \
     "debug-20261225-d4a22fd" "29970530" \
     "app/build/outputs/apk/debug/app-debug.apk" \
     "$DBG_KS" "test-debug" \
     "${TMP_DIR}/neg-dbg-forbidden-fp" >/dev/null 2>&1; then
  echo "Erro: verify-and-package-debug.sh deveria rejeitar fingerprint proibido." >&2
  exit 1
fi
if DEBUG_KEYSTORE_PASSWORD="$TEST_DBG_PASS" \
   ./scripts/verify-and-package-debug.sh \
     "debug-20261225-d4a22fd" "29970530" \
     "${TMP_DIR}/nao-existe.apk" \
     "$DBG_KS" "test-debug" \
     "${TMP_DIR}/neg-dbg-missing" >/dev/null 2>&1; then
  echo "Erro: verify-and-package-debug.sh deveria rejeitar APK faltante." >&2
  exit 1
fi
echo "OK: todas as validações negativas passaram"

echo "=== Todos os testes de assinatura e empacotamento passaram! ==="
