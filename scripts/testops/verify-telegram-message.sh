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
export GITHUB_RUN_ID=123 GITHUB_RUN_NUMBER=9 GITHUB_RUN_ATTEMPT=2
export GITHUB_SHA=abcdef0123456789abcdef0123456789abcdef01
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
    export CI_COMMIT_SHA=1234567890abcdef1234567890abcdef12345678
    export CI_PR_NUMBER=57 CI_PR_AUTHOR=pr-author CI_ACTOR=run-initiator GITHUB_ACTOR=original-initiator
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
message_has 'TeamCity · ✅ PASS'
message_has 'API (✅ PASS)'
message_has 'UI (✅ PASS)'
message_has 'P0: ✅ PASS, 37/37 обязательных выполнений'
message_has "Коммит: 1234567 · https://github.com/example/teamcity/commit/$CI_COMMIT_SHA"
message_lacks "https://github.com/example/teamcity/commit/$GITHUB_SHA"
message_has 'PR #57: https://github.com/example/teamcity/pull/57'
message_has 'Автор PR (GitHub): pr-author'
message_has 'Запустил (GitHub): run-initiator'
check '.sourceCommit.sha == "1234567890abcdef1234567890abcdef12345678" and .sha == "abcdef0123456789abcdef0123456789abcdef01" and .pullRequest.number == 57 and .pullRequest.author == "pr-author" and .triggeredBy == "run-initiator"'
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
message_has 'TeamCity · ❌ FAILURE'
message_has 'UI (❌ FAILURE)'
message_has 'P0: ❌ FAILURE, 36/37'

# Ошибка reports сохраняет красный итог при успешно выполненных тестах.
reset_fixture
export REPORTS_RESULT=failure
prepare
message_has 'TeamCity · ❌ FAILURE'
message_has 'Проверки: ✅ PASS; отчёты: ❌ FAILURE'
check '.checksStatus == "FAIL" and .jobs.tests == "success" and .jobs.reports == "failure"'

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

# Ручной запуск без PR использует выбранный коммит и фактического инициатора.
reset_fixture
unset CI_PR_NUMBER CI_PR_AUTHOR CI_COMMIT_SHA CI_ACTOR
export GITHUB_ACTOR=manual-user
prepare
message_lacks 'PR #'
message_lacks 'Автор PR'
message_has "Коммит: abcdef0 · https://github.com/example/teamcity/commit/$GITHUB_SHA"
message_has 'Запустил (GitHub): manual-user'
check '.pullRequest == null and .sourceCommit.sha == .sha and .triggeredBy == "manual-user"'

# Повторный запуск не приписывается автору PR или инициатору первой попытки.
reset_fixture
export CI_ACTOR=rerun-user
prepare
message_has 'Автор PR (GitHub): pr-author'
message_has 'Запустил (GitHub): rerun-user'
check '.pullRequest.author == "pr-author" and .triggeredBy == "rerun-user"'

# Пропущенные, отменённые и неизвестные этапы не выглядят как успешно выполненные.
reset_fixture
export TESTS_RESULT=failure API_RESULT=skipped UI_RESULT=cancelled
prepare
message_has 'API (⏭️ SKIPPED)'
message_has 'UI (🚫 CANCELLED)'
export API_RESULT=unknown
prepare
message_has 'API (❓ UNKNOWN)'

# Неполные метаданные не ломают отправку и не создают ошибочные ссылки.
reset_fixture
export CI_COMMIT_SHA=invalid CI_PR_NUMBER=invalid
prepare
message_has 'Коммит: нет данных'
message_lacks '/commit/'
message_lacks 'PR #'
check '.sourceCommit == null and .pullRequest == null'

# Защита от шаблонов Action распространяется также на новые текстовые поля.
reset_fixture
export CI_PR_AUTHOR=$'author\n{{template}}' CI_ACTOR=$'actor\r\n{{template}}'
prepare
message_lacks '{{'
message_has 'Автор PR (GitHub): author template'
message_has 'Запустил (GitHub): actor  template'

printf 'Telegram message checks passed: statistics, P0, status icons, PR and commit metadata, manual runs, failures, Pages and retries.\n'
