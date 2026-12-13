#!/usr/bin/env bash
set -eu

cd "$(dirname "$0")/../.."

REGISTRY="config/testops/required-p0.csv"
RESULTS="target/testops"
SUMMARY="$RESULTS/p0-summary.json"

mkdir -p "$RESULTS"
rm -f "$SUMMARY"

exec java src/main/java/teamcity/testops/P0Verifier.java \
    "$REGISTRY" \
    "$RESULTS" \
    "$SUMMARY"
