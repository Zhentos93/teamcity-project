#!/usr/bin/env bash
# Изолированные проверки подготовки сообщения. Telegram и реальная сеть не используются.
set -euo pipefail
script_dir="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
temporary="$(mktemp -d)"
trap 'rm -rf -- "$temporary"' EXIT
mkdir -p "$temporary/bin"

# Подмена только curl позволяет проверить ожидание Pages без реального хостинга.
cat > "$temporary/bin/curl" <<'SH'
#!/usr/bin/env bash
url="${!#}"
case "$url" in
    *"${UNAVAILABLE_REPORT:-no-match}"*) exit 22 ;;
esac
if [[ -n "${DELAY_PAGE_FILE:-}" && ! -f "$DELAY_PAGE_FILE" ]]; then
    touch "$DELAY_PAGE_FILE"
    exit 22
fi
SH
chmod +x "$temporary/bin/curl"
export PATH="$temporary/bin:$PATH"
export GITHUB_SERVER_URL=https://github.com GITHUB_REPOSITORY=example/teamcity
export GITHUB_RUN_ID=123 GITHUB_RUN_NUMBER=9 GITHUB_RUN_ATTEMPT=2 GITHUB_SHA=abc123
export TESTS_ATTEMPT=2 CI_BRANCH='feature/test_<>&{{example}}'
export TESTOPS_RESULTS_DIR="$temporary/results" TELEGRAM_OUTPUT_DIR="$temporary/output"
export GITHUB_STEP_SUMMARY="$temporary/summary"
export BASE_URL=https://example.github.io/teamcity/test-report/9
export PAGES_WAIT_SECONDS=0

reset_fixture() {
    mkdir -p "$TESTOPS_RESULTS_DIR/api/surefire-reports" "$TESTOPS_RESULTS_DIR/ui/surefire-reports"
    printf '%s\n' 'Tests run: 55, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1 s' \
        > "$TESTOPS_RESULTS_DIR/api/surefire-reports/API.txt"
    printf '%s\n' 'Tests run: 18, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1 s' \
        > "$TESTOPS_RESULTS_DIR/ui/surefire-reports/UI.txt"
    printf '%s\n' '{"status":"PASS","expected":37,"passed":37,"problems":[]}' \
        > "$TESTOPS_RESULTS_DIR/p0-summary.json"
    export TESTS_RESULT=success REPORTS_RESULT=success API_RESULT=success UI_RESULT=success
    export ALLURE_RESULT=success API_COVERAGE_RESULT=success COVERAGE_RESULT=success
    export COVERAGE_PERCENT=37.56 PUBLISH_RESULT=success REPORT_ATTEMPT=2
    export PAGES_WAIT_SECONDS=0
    unset UNAVAILABLE_REPORT DELAY_PAGE_FILE
}
prepare() { bash "$script_dir/prepare-telegram-message.sh"; }
check() { jq -e "$1" "$TELEGRAM_OUTPUT_DIR/run-summary.json" >/dev/null; }
message_has() { grep -q -F -- "$1" "$TELEGRAM_OUTPUT_DIR/message.txt"; }
message_lacks() { if message_has "$1"; then echo "Unexpected message content: $1" >&2; exit 1; fi; }

reset_fixture
prepare
check '.checksStatus == "PASS" and .reportsAvailable and .api.passed == 55 and .ui.total == 18'
message_has 'P0: PASS, 37/37 обязательных выполнений'
message_has 'Swagger Coverage (условия): 37.56%'
message_has "$BASE_URL/api-coverage/"
message_lacks '{{example}}'

# Агрегация нескольких классов, ошибки и пропуски учитываются раздельно.
reset_fixture
printf '%s\n' 'Tests run: 10, Failures: 1, Errors: 2, Skipped: 3, Time elapsed: 1 s' \
    > "$TESTOPS_RESULTS_DIR/api/surefire-reports/API.txt"
printf '%s\n' 'Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1 s' \
    > "$TESTOPS_RESULTS_DIR/api/surefire-reports/API-extra.txt"
export TESTS_RESULT=failure API_RESULT=failure
prepare
check '.api.total == 15 and .api.passed == 9 and .api.failed == 1 and .api.errors == 2 and .api.skipped == 3'
rm "$TESTOPS_RESULTS_DIR/api/surefire-reports/API-extra.txt"

# Ошибка теста не скрывается; доступные отчёты сохраняют ссылки.
reset_fixture
export TESTS_RESULT=failure UI_RESULT=failure
printf '%s\n' 'Tests run: 18, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 1 s' \
    > "$TESTOPS_RESULTS_DIR/ui/surefire-reports/UI.txt"
printf '%s\n' '{"status":"FAIL","expected":37,"passed":36,"problems":[]}' > "$TESTOPS_RESULTS_DIR/p0-summary.json"
prepare
check '.checksStatus == "FAIL" and .ui.passed == 17 and .p0.passed == 36 and .reportsAvailable'

# Пропущенные и сломанные результаты не выглядят как 0/0 успешных тестов.
reset_fixture
rm "$TESTOPS_RESULTS_DIR/p0-summary.json"
printf 'broken report\n' > "$TESTOPS_RESULTS_DIR/api/surefire-reports/API.txt"
prepare
check '.checksStatus == "PASS" and .api == null and .p0 == null'
message_has 'нет статистики'
message_has 'нет корректной сводки'
reset_fixture
printf '%s\n' '{"status":"PASS","expected":37,"passed":36,"problems":[]}' > "$TESTOPS_RESULTS_DIR/p0-summary.json"
prepare
check '.p0 == null'

# Ошибки генерации и публикации объясняются без неработающих ссылок.
reset_fixture
export ALLURE_RESULT=failure
prepare
check '.checksStatus == "PASS" and (.reports.allure.available | not) and .reports.apiCoverage.available and (.reportsAvailable | not)'
message_has 'Allure: не сформирован'
message_lacks "$BASE_URL/allure-report/"
reset_fixture
export PUBLISH_RESULT=failure
prepare
check '.checksStatus == "PASS" and .reportsAvailable == false'
message_has 'не опубликован'
message_lacks "$BASE_URL/allure-report/"

reset_fixture
export BASE_URL=
prepare
check '.reportsAvailable == false'
message_has 'нет адреса публикации'
export BASE_URL=https://example.github.io/teamcity/test-report/9

# HTTP 200 подтверждает только доступность: механизм публикации остаётся прежним.
reset_fixture
export REPORT_ATTEMPT=1
prepare
check '.reportsAvailable'
message_has 'Адреса отчётов общие для попыток'
reset_fixture
export UNAVAILABLE_REPORT=api-coverage
prepare
check '.reports.allure.available and (.reports.apiCoverage.available | not)'
message_lacks "$BASE_URL/api-coverage/"
message_has "$BASE_URL/allure-report/"

# Первая попытка чтения Pages ещё не готова, следующая уже подтверждает публикацию.
reset_fixture
export PAGES_WAIT_SECONDS=10 DELAY_PAGE_FILE="$temporary/page-delay"
prepare
check '.reportsAvailable'

# При повторе только Notify используем точную публикацию из outputs reports, а не угадываем новую.
reset_fixture
export TESTS_ATTEMPT=1 REPORT_ATTEMPT=1
prepare
check '.reportsAvailable and .attempt == "2" and .publication.attempt == "1"'
message_has 'результаты сохранены в попытке 1'
reset_fixture
export COVERAGE_PERCENT=unknown
prepare
message_has 'Swagger Coverage (условия): нет данных'
check '.checksStatus == "PASS"'

printf 'Telegram message checks passed: statistics, P0, failures, partial reports, Pages, retries and plain text.\n'
