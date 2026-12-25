#!/usr/bin/env bash
set -Eeuo pipefail

# Gera metadados de versão independentes e monotônicos para o APK Debug de distribuição:
# - VERSION_CODE = epoch_seconds / 60 (sempre > 1150099, último code da era acoplada v1.15.0,
#   e < 2147483647 / Int.MAX_VALUE — sem overflow até o ano 6053).
# - VERSION_NAME = debug-YYYYMMDD-<short_sha>
#
# Overrides opcionais (úteis para testes determinísticos):
# - DEBUG_EPOCH_SECONDS: timestamp Unix em segundos.
# - DEBUG_COMMIT_SHA: commit SHA (serão usados os 7 primeiros caracteres).

MIN_EXCLUSIVE_VERSION_CODE=1150099
MAX_EXCLUSIVE_VERSION_CODE=2147483647

EPOCH_SECONDS="${DEBUG_EPOCH_SECONDS:-$(date -u +%s)}"
if [[ ! "$EPOCH_SECONDS" =~ ^[0-9]+$ ]]; then
  printf 'Erro: timestamp Unix inválido: "%s" (esperado inteiro não negativo).\n' "$EPOCH_SECONDS" >&2
  exit 1
fi

VERSION_CODE=$(( 10#$EPOCH_SECONDS / 60 ))
if (( VERSION_CODE <= MIN_EXCLUSIVE_VERSION_CODE || VERSION_CODE >= MAX_EXCLUSIVE_VERSION_CODE )); then
  printf 'Erro: VERSION_CODE calculado (%s) fora da faixa permitida (%s < code < %s).\n' \
    "$VERSION_CODE" "$MIN_EXCLUSIVE_VERSION_CODE" "$MAX_EXCLUSIVE_VERSION_CODE" >&2
  exit 1
fi

DATE_UTC="$(date -u -d "@${EPOCH_SECONDS}" +%Y%m%d)"
RAW_SHA="${DEBUG_COMMIT_SHA:-${GITHUB_SHA:-$(git rev-parse --short=7 HEAD)}}"
SHORT_SHA="$(printf '%s' "$RAW_SHA" | tr '[:upper:]' '[:lower:]' | cut -c1-7)"

if [[ ! "$SHORT_SHA" =~ ^[0-9a-z]{7}$ ]]; then
  printf 'Erro: short SHA inválido: "%s" (esperado 7 caracteres alfanuméricos).\n' "$SHORT_SHA" >&2
  exit 1
fi

VERSION_NAME="debug-${DATE_UTC}-${SHORT_SHA}"

printf 'VERSION_NAME=%s\n' "$VERSION_NAME"
printf 'VERSION_CODE=%s\n' "$VERSION_CODE"
