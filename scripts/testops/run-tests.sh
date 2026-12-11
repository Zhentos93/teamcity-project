#!/usr/bin/env bash
set -eu

cd "$(dirname "$0")/../.."

STAGE="${1:-}"
TEST_GROUPS="${2:-P0}"

ROOT="target/testops"
LOCK="target/testops.lock"

case "$STAGE" in
    init)
        ;;

    api)
        TEST_PATTERN="teamcity.api.*ApiTest"
        ;;

    ui)
        TEST_PATTERN="teamcity.ui.*UiTest"
        ;;

    *)
        echo "Usage: $0 init|api|ui [groups]" >&2
        exit 2
        ;;
esac

mkdir -p target

if ! mkdir "$LOCK" 2>/dev/null; then
    echo "Cannot acquire TestOps lock: $LOCK" >&2
    echo "Another TestOps command may be running." >&2
    exit 3
fi

release_lock() {
    rmdir "$LOCK"
}

trap release_lock EXIT
trap 'exit 129' HUP
trap 'exit 130' INT
trap 'exit 143' TERM

if [[ "$STAGE" == "init" ]]; then
    rm -rf "$ROOT" target/surefire-reports target/allure-results \
        swagger-coverage-output

    rm -f target/api-coverage-report.html \
        target/api-coverage-summary.json

    mkdir -p "$ROOT"

    echo "TestOps run initialized"
    exit 0
fi

OUTPUT="$ROOT/$STAGE"


if [[ ! -d "$ROOT" || -e "$OUTPUT" ]]; then
    echo "Initialize a new run first; existing stage results will not be overwritten." >&2
    exit 2
fi

rm -rf target/surefire-reports \
    target/allure-results \
    swagger-coverage-output

if [[ "$STAGE" == "api" ]]; then
    rm -f target/api-coverage-report.html \
        target/api-coverage-summary.json
fi

mkdir -p "$OUTPUT"

TEST_EXIT=0

mvn "-Dtest=$TEST_PATTERN" "-Dgroups=$TEST_GROUPS" test || TEST_EXIT=$?

printf '%s\n' "$TEST_EXIT" > "$OUTPUT/exit-code.txt"

ARTIFACT_EXIT=0

save_directory() {
    local source="$1"
    local pattern="$2"

    if [[ -d "$source" ]]; then
        cp -R "$source" "$OUTPUT/" || ARTIFACT_EXIT=1

        if [[ -z "$(find "$source" -type f -name "$pattern" -print -quit)" ]]; then
            echo "Required files missing in $source" >&2
            ARTIFACT_EXIT=1
        fi
    else
        echo "Missing directory: $source" >&2
        ARTIFACT_EXIT=1
    fi
}

save_directory target/surefire-reports 'TEST-*.xml'
save_directory target/allure-results '*-result.json'

if [[ "$STAGE" == "api" ]]; then
    save_directory swagger-coverage-output '*.json'

    if [[ -s target/api-coverage-report.html ]]; then
        cp target/api-coverage-report.html "$OUTPUT/" || ARTIFACT_EXIT=1
    else
        echo "Missing API Coverage HTML" >&2
        ARTIFACT_EXIT=1
    fi
fi

printf '%s\n' "$ARTIFACT_EXIT" > "$OUTPUT/artifact-exit-code.txt"

printf 'Stage: %s\nGroups: %s\nResults: %s\n' \
    "$STAGE" "$TEST_GROUPS" "$OUTPUT"

if [[ "$TEST_EXIT" -ne 0 ]]; then
    exit "$TEST_EXIT"
fi

exit "$ARTIFACT_EXIT"
