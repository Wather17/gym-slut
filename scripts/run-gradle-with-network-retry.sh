#!/usr/bin/env bash
set -uo pipefail

if (($# == 0)); then
  echo "Usage: $0 <gradle command and arguments>" >&2
  exit 2
fi

max_attempts=3
attempt=1
while true; do
  log_file=$(mktemp)
  set +e
  "$@" 2>&1 | tee "$log_file"
  result=${PIPESTATUS[0]}
  set -e

  if ((result == 0)); then
    rm -f "$log_file"
    exit 0
  fi

  if ((attempt >= max_attempts)) || ! grep -Eiq \
    'HTTP[ /:]?429|Too Many Requests|MavenArtifactFetcher|Read timed out|Connection reset|Connection timed out|UnknownHostException|Temporary failure in name resolution' \
    "$log_file"; then
    rm -f "$log_file"
    exit "$result"
  fi

  rm -f "$log_file"
  delay=$((15 * (2 ** (attempt - 1))) )
  echo "Transient dependency/network failure; retrying attempt $((attempt + 1))/$max_attempts in ${delay}s." >&2
  sleep "$delay"
  attempt=$((attempt + 1))
done
