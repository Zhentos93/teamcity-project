#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")/../.."

ROOT="target/testops"
RESULTS=()

for stage in api ui; do
    directory="$ROOT/$stage/allure-results"
    if [[ -d "$directory" && -n "$(find "$directory" -type f -name '*-result.json' -print -quit)" ]]; then
        RESULTS+=("$directory")
    else
        echo "No Allure results for stage: $stage" >&2
    fi
done

if [[ "${#RESULTS[@]}" -eq 0 ]]; then
    exit 1
fi

exec npx --yes allure@3.34.1 generate --clean --output "$ROOT/allure-report" "$@" "${RESULTS[@]}"
