#!/usr/bin/env bash
# Zwięzły skrypt weryfikacji jakości checkpointu (oszczędza tokeny agenta AI, filtrując szum logów Gradle).
# Użycie:
#   ./scripts/verify-checkpoint.sh                  -> pełna weryfikacja przed commitem checkpointu
#   ./scripts/verify-checkpoint.sh --fast :label-engine -> szybki cykl TDD dla jednego modułu

set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

if [[ ! -x "./gradlew" ]]; then
  echo "[VERIFY-ERROR] Brak pliku wykonywalnego ./gradlew w $ROOT_DIR (zainicjalizuj Gradle Wrapper w CP-01)."
  exit 1
fi

if [[ "${1:-}" == "--fast" && -n "${2:-}" ]]; then
  MODULE="$2"
  echo "[VERIFY-FAST] Uruchamiam testy i analizę statyczną dla modułu $MODULE..."
  ./gradlew "${MODULE}:test" "${MODULE}:ktlintCheck" "${MODULE}:detekt" --console=plain --quiet
  echo "[VERIFY-OK] Moduł $MODULE przeszedł testy i analizę statyczną."
  exit 0
fi

echo "[VERIFY-FULL] 1/3 Testy jednostkowe wszystkich modułów..."
./gradlew :niimbot-protocol:test :label-engine:test :app:testDebugUnitTest --console=plain --warning-mode=summary

echo "[VERIFY-FULL] 2/3 Statyczna analiza kodu (ktlint + detekt + Android Lint)..."
./gradlew ktlintCheck detekt :app:lintDebug --console=plain --warning-mode=summary

echo "[VERIFY-FULL] 3/3 Budowanie instalowalnego pakietu APK (assembleDebug)..."
./gradlew :app:assembleDebug --console=plain --warning-mode=summary

APK_PATH="$(find app/build/outputs/apk/debug -name '*.apk' | head -n 1 || true)"
echo "[VERIFY-OK] Wszystkie bramki jakości zaliczone! APK: ${APK_PATH:-OK}"
