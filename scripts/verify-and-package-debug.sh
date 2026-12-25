#!/usr/bin/env bash
set -Eeuo pipefail

# Verifica assinatura, certificado, metadados (aapt2) e empacota os 2 assets do APK Debug de distribuição:
# - gym-slut-<version_name>.apk + .sha256
#
# Variáveis de ambiente:
# - DEBUG_KEYSTORE_PASSWORD (obrigatória)
# - FORBID_CERT_SHA256 (opcional: se definida, rejeita se o certificado coincidir com o fingerprint proibido)

if [[ $# -ne 6 ]]; then
  cat >&2 <<EOF
Uso: $0 <version_name> <version_code> <debug_apk> <debug_keystore> <debug_alias> <output_dir>
EOF
  exit 1
fi

VERSION_NAME="$1"
VERSION_CODE="$2"
DEBUG_APK="$3"
DEBUG_KEYSTORE="$4"
DEBUG_ALIAS="$5"
OUTPUT_DIR="$6"

if [[ -z "${DEBUG_KEYSTORE_PASSWORD:-}" ]]; then
  printf 'Erro: variável DEBUG_KEYSTORE_PASSWORD é obrigatória.\n' >&2
  exit 1
fi

for required_file in "$DEBUG_APK" "$DEBUG_KEYSTORE"; do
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
  local verify_out actual_fp

  verify_out="$("$APKSIGNER" verify --verbose --print-certs "$apk" 2>&1)"
  actual_fp="$(printf '%s\n' "$verify_out" | sed -n 's/^.*certificate SHA-256 digest:[[:space:]]*//p' | head -n 1 | normalize_sha256)"

  if [[ -z "$actual_fp" ]]; then
    printf 'Erro: não foi possível extrair SHA-256 do certificado do APK debug.\n' >&2
    exit 1
  fi

  if [[ "$actual_fp" != "$expected_fp" ]]; then
    printf 'Erro: fingerprint SHA-256 do APK debug (%s) diverge da keystore esperada (%s).\n' "$actual_fp" "$expected_fp" >&2
    exit 1
  fi

  if [[ -n "${FORBID_CERT_SHA256:-}" ]]; then
    local forbidden_fp
    forbidden_fp="$(printf '%s' "$FORBID_CERT_SHA256" | normalize_sha256)"
    if [[ "$actual_fp" == "$forbidden_fp" ]]; then
      printf 'Erro: certificado do APK debug coincide com o fingerprint proibido (%s). Use uma keystore exclusiva para Debug.\n' "$actual_fp" >&2
      exit 1
    fi
  fi

  printf 'OK [debug]: assinatura válida (SHA-256=%s)\n' "$actual_fp"
}

verify_apk_badging() {
  local apk="$1"
  local expected_pkg="com.gymslut.app.debug"
  local expected_label="Gym Slut (Debug)"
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

  if ! printf '%s\n' "$badging" | grep -Fq "application-debuggable"; then
    printf 'Erro: APK Debug deveria conter flag application-debuggable (%s)\n' "$apk" >&2
    exit 1
  fi

  printf 'OK [%s]: package=%s label="%s" version=%s (%s) debuggable=true\n' \
    "$expected_pkg" "$expected_pkg" "$expected_label" "$VERSION_NAME" "$VERSION_CODE"
}

DEBUG_EXPECTED_FP="$(extract_keystore_sha256 "$DEBUG_KEYSTORE" "$DEBUG_ALIAS" "DEBUG_KEYSTORE_PASSWORD")"
verify_apk_signature_and_cert "$DEBUG_APK" "$DEBUG_EXPECTED_FP"
verify_apk_badging "$DEBUG_APK"

rm -rf "$OUTPUT_DIR"
mkdir -p "$OUTPUT_DIR"

DEBUG_ASSET="gym-slut-${VERSION_NAME}.apk"
cp "$DEBUG_APK" "${OUTPUT_DIR}/${DEBUG_ASSET}"

(
  cd "$OUTPUT_DIR"
  sha256sum "$DEBUG_ASSET" > "${DEBUG_ASSET}.sha256"
  sha256sum -c "${DEBUG_ASSET}.sha256"
)

ls -lh "$OUTPUT_DIR"
