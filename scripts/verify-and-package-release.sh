#!/usr/bin/env bash
set -Eeuo pipefail

# Verifica assinaturas, certificados, metadados (aapt2) e empacota os 4 assets da GitHub Release:
# - gym-slut-<tag>.apk + .sha256
# - gym-slut-<tag>-debug.apk + .sha256
#
# Senhas de keystore devem ser fornecidas apenas por variáveis de ambiente:
# - RELEASE_KEYSTORE_PASSWORD
# - DEBUG_KEYSTORE_PASSWORD

if [[ $# -ne 10 ]]; then
  cat >&2 <<EOF
Uso: $0 <tag> <version_name> <version_code> <release_apk> <debug_apk> <release_keystore> <release_alias> <debug_keystore> <debug_alias> <output_dir>
EOF
  exit 1
fi

TAG="$1"
VERSION_NAME="$2"
VERSION_CODE="$3"
RELEASE_APK="$4"
DEBUG_APK="$5"
RELEASE_KEYSTORE="$6"
RELEASE_ALIAS="$7"
DEBUG_KEYSTORE="$8"
DEBUG_ALIAS="$9"
OUTPUT_DIR="${10}"

if [[ -z "${RELEASE_KEYSTORE_PASSWORD:-}" || -z "${DEBUG_KEYSTORE_PASSWORD:-}" ]]; then
  printf 'Erro: variáveis RELEASE_KEYSTORE_PASSWORD e DEBUG_KEYSTORE_PASSWORD são obrigatórias.\n' >&2
  exit 1
fi

for required_file in "$RELEASE_APK" "$DEBUG_APK" "$RELEASE_KEYSTORE" "$DEBUG_KEYSTORE"; do
  if [[ ! -f "$required_file" ]]; then
    printf 'Erro: arquivo obrigatório não encontrado: %s\n' "$required_file" >&2
    exit 1
  fi
done

SDK_ROOT="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [[ -z "$SDK_ROOT" ]]; then
  printf 'Erro: ANDROID_HOME ou ANDROID_SDK_ROOT não está configurado.\n' >&2
  exit 1
fi

find_sdk_tool() {
  local tool="$1"
  local found
  found="$(find "${SDK_ROOT}/build-tools" -maxdepth 2 -type f -name "$tool" 2>/dev/null | sort -V | tail -n 1 || true)"
  if [[ -z "$found" ]]; then
    printf 'Erro: ferramenta "%s" não encontrada em %s/build-tools\n' "$tool" "$SDK_ROOT" >&2
    exit 1
  fi
  printf '%s' "$found"
}

APKSIGNER="$(find_sdk_tool apksigner)"
AAPT2="$(find_sdk_tool aapt2)"

normalize_sha256() {
  tr -d ':' | tr '[:upper:]' '[:lower:]' | tr -d '[:space:]'
}

extract_keystore_sha256() {
  local keystore="$1"
  local alias="$2"
  local pass_env_var="$3"
  local output fp
  output="$(keytool -list -v -keystore "$keystore" -alias "$alias" -storepass:env "$pass_env_var" 2>&1)" || {
    printf 'Erro: falha ao ler certificado da keystore "%s" (alias "%s").\n' "$keystore" "$alias" >&2
    exit 1
  }
  fp="$(printf '%s\n' "$output" | sed -n 's/^[[:space:]]*SHA256:[[:space:]]*//p' | head -n 1 | normalize_sha256)"
  if [[ -z "$fp" ]]; then
    printf 'Erro: não foi possível extrair fingerprint SHA-256 da keystore "%s".\n' "$keystore" >&2
    exit 1
  fi
  printf '%s' "$fp"
}

verify_apk_signature_and_cert() {
  local apk="$1"
  local expected_fp="$2"
  local label="$3"
  local verify_out actual_fp

  verify_out="$("$APKSIGNER" verify --verbose --print-certs "$apk" 2>&1)"
  actual_fp="$(printf '%s\n' "$verify_out" | sed -n 's/^.*certificate SHA-256 digest:[[:space:]]*//p' | head -n 1 | normalize_sha256)"

  if [[ -z "$actual_fp" ]]; then
    printf 'Erro: não foi possível extrair SHA-256 do certificado do APK %s.\n' "$label" >&2
    exit 1
  fi

  if [[ "$actual_fp" != "$expected_fp" ]]; then
    printf 'Erro: fingerprint SHA-256 do APK %s (%s) diverge da keystore esperada (%s).\n' "$label" "$actual_fp" "$expected_fp" >&2
    exit 1
  fi

  printf 'OK [%s]: assinatura válida (SHA-256=%s)\n' "$label" "$actual_fp"
}

verify_apk_badging() {
  local apk="$1"
  local expected_pkg="$2"
  local expected_label="$3"
  local expect_debuggable="$4"
  local badging

  badging="$("$AAPT2" dump badging "$apk")"

  if ! printf '%s\n' "$badging" | grep -Fq "package: name='${expected_pkg}'"; then
    printf 'Erro: applicationId esperado "%s" não encontrado em %s\n' "$expected_pkg" "$apk" >&2
    exit 1
  fi

  if ! printf '%s\n' "$badging" | grep -Fq "versionCode='${VERSION_CODE}'"; then
    printf 'Erro: versionCode esperado "%s" não encontrado em %s\n' "$VERSION_CODE" "$apk" >&2
    exit 1
  fi

  if ! printf '%s\n' "$badging" | grep -Fq "versionName='${VERSION_NAME}'"; then
    printf 'Erro: versionName esperado "%s" não encontrado em %s\n' "$VERSION_NAME" "$apk" >&2
    exit 1
  fi

  if ! printf '%s\n' "$badging" | grep -Fq "application-label:'${expected_label}'"; then
    printf 'Erro: label esperada "%s" não encontrada em %s\n' "$expected_label" "$apk" >&2
    exit 1
  fi

  if [[ "$expect_debuggable" == "true" ]]; then
    if ! printf '%s\n' "$badging" | grep -Fq "application-debuggable"; then
      printf 'Erro: APK Debug deveria conter flag application-debuggable (%s)\n' "$apk" >&2
      exit 1
    fi
  else
    if printf '%s\n' "$badging" | grep -Fq "application-debuggable"; then
      printf 'Erro: APK Release NÃO pode conter flag application-debuggable (%s)\n' "$apk" >&2
      exit 1
    fi
  fi

  printf 'OK [%s]: package=%s label="%s" version=%s (%s) debuggable=%s\n' \
    "$expected_pkg" "$expected_pkg" "$expected_label" "$VERSION_NAME" "$VERSION_CODE" "$expect_debuggable"
}

RELEASE_EXPECTED_FP="$(extract_keystore_sha256 "$RELEASE_KEYSTORE" "$RELEASE_ALIAS" "RELEASE_KEYSTORE_PASSWORD")"
DEBUG_EXPECTED_FP="$(extract_keystore_sha256 "$DEBUG_KEYSTORE" "$DEBUG_ALIAS" "DEBUG_KEYSTORE_PASSWORD")"

if [[ "$RELEASE_EXPECTED_FP" == "$DEBUG_EXPECTED_FP" ]]; then
  printf 'Erro: os certificados de Debug e Release são idênticos (%s). Use uma keystore exclusiva para Debug.\n' "$DEBUG_EXPECTED_FP" >&2
  exit 1
fi

verify_apk_signature_and_cert "$RELEASE_APK" "$RELEASE_EXPECTED_FP" "release"
verify_apk_signature_and_cert "$DEBUG_APK" "$DEBUG_EXPECTED_FP" "debug"

verify_apk_badging "$RELEASE_APK" "com.gymslut.app" "Gym Slut" "false"
verify_apk_badging "$DEBUG_APK" "com.gymslut.app.debug" "Gym Slut (Debug)" "true"

rm -rf "$OUTPUT_DIR"
mkdir -p "$OUTPUT_DIR"

RELEASE_ASSET="gym-slut-${TAG}.apk"
DEBUG_ASSET="gym-slut-${TAG}-debug.apk"

cp "$RELEASE_APK" "${OUTPUT_DIR}/${RELEASE_ASSET}"
cp "$DEBUG_APK" "${OUTPUT_DIR}/${DEBUG_ASSET}"

(
  cd "$OUTPUT_DIR"
  sha256sum "$RELEASE_ASSET" > "${RELEASE_ASSET}.sha256"
  sha256sum "$DEBUG_ASSET" > "${DEBUG_ASSET}.sha256"
  sha256sum -c "${RELEASE_ASSET}.sha256"
  sha256sum -c "${DEBUG_ASSET}.sha256"
)

ls -lh "$OUTPUT_DIR"
