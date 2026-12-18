#!/usr/bin/env bash
# Подготовка сообщения отдельно от доставки: секреты и обращения к Telegram здесь не нужны.
set -euo pipefail

results="${TESTOPS_RESULTS_DIR:-target/testops}"
output="${TELEGRAM_OUTPUT_DIR:-target/telegram}"
mkdir -p "$output"

# Surefire 3.5.4 сохраняет одну итоговую строку в TXT каждого тестового класса.
# Повреждённые или отсутствующие данные показываем как неизвестные, а не как 0 успешных тестов.
statistics() {
    local files=("$results/$1/surefire-reports/"*.txt)
    if [[ ! -f "${files[0]}" ]]; then printf 'null'; return; fi
    awk -F '[:,]' '
        FNR == 1 { files++ }
        /^Tests run: [0-9]+, Failures: [0-9]+, Errors: [0-9]+, Skipped: [0-9]+,/ {
            if (++seen[FILENAME] != 1 || $2 < $4 + $6 + $8) bad=1
            reports++; total+=$2; failures+=$4; errors+=$6; skipped+=$8
        }
        END {
            if (bad || reports != files || total == 0) { print "null"; exit }
            printf "{\"total\":%d,\"passed\":%d,\"failed\":%d,\"errors\":%d,\"skipped\":%d}",
                total, total-failures-errors-skipped, failures, errors, skipped
        }
    ' "${files[@]}"
}

api_stats="$(statistics api)"
ui_stats="$(statistics ui)"
p0=null
if [[ -f "$results/p0-summary.json" ]] && jq -e '
    def count: type == "number" and . >= 0 and floor == .;
    type == "object" and (.status == "PASS" or .status == "FAIL") and
    (.expected | count) and (.passed | count) and .passed <= .expected and
    (.status != "PASS" or (.expected > 0 and .passed == .expected and .problems == []))
' "$results/p0-summary.json" >/dev/null 2>&1; then
    p0="$(jq -c '{status, expected, passed}' "$results/p0-summary.json")"
fi

labels=(Allure 'API Coverage по тест-плану' 'Swagger Coverage')
directories=(allure-report api-coverage swagger-coverage)
outcomes=("${ALLURE_RESULT:-unknown}" "${API_COVERAGE_RESULT:-unknown}" "${COVERAGE_RESULT:-unknown}")
ready=(false false false)
reasons=('' '' '')
base="${BASE_URL:-}"
base="${base%/}"
wanted=0
for i in 0 1 2; do
    if [[ "${outcomes[$i]}" != success ]]; then
        reasons[$i]="не сформирован (этап: ${outcomes[$i]})"
    elif [[ "${PUBLISH_RESULT:-unknown}" != success ]]; then
        reasons[$i]="не опубликован (публикация: ${PUBLISH_RESULT:-unknown})"
    elif [[ "$base" != https://* ]]; then
        reasons[$i]='нет адреса публикации'
    else
        wanted=$((wanted + 1))
    fi
done

# Только наблюдаем доступность существующих страниц. Исходная публикация не меняется.
# Её адрес общий для попыток, поэтому HTTP 200 не доказывает свежесть содержимого.
wait_seconds="${PAGES_WAIT_SECONDS:-180}"
[[ "$wait_seconds" =~ ^(0|[1-9][0-9]{0,2})$ && "$wait_seconds" -le 300 ]] || exit 2
deadline=$((SECONDS + wait_seconds))
page_available() {
    local remaining=$((deadline - SECONDS))
    # Ноль используется в локальных проверках: один опрос, без ожидания.
    if [[ "$wait_seconds" -eq 0 ]]; then remaining=1; fi
    if [[ "$remaining" -le 0 ]]; then return 1; fi
    if [[ "$remaining" -gt 5 ]]; then remaining=5; fi
    curl -fsSLI --connect-timeout 2 --max-time "$remaining" \
        "$1?verify=$GITHUB_RUN_ID&poll=$SECONDS" >/dev/null 2>&1
}
found=0
if [[ "$wanted" -gt 0 ]]; then
    while :; do
        for i in 0 1 2; do
            if [[ -z "${reasons[$i]}" && "${ready[$i]}" == false ]] &&
               page_available "$base/${directories[$i]}/"; then
                ready[$i]=true
                found=$((found + 1))
            fi
        done
        if [[ "$found" -eq "$wanted" || "$SECONDS" -ge "$deadline" ]]; then break; fi
        remaining=$((deadline - SECONDS))
        if [[ "$remaining" -gt 5 ]]; then remaining=5; fi
        sleep "$remaining"
    done
fi

reports_ready=true
for i in 0 1 2; do
    if [[ "${ready[$i]}" != true ]]; then
        reports_ready=false
        if [[ -z "${reasons[$i]}" ]]; then
            reasons[$i]="страница недоступна после ожидания Pages ($wait_seconds с)"
        fi
    fi
done

percent="${COVERAGE_PERCENT:-}"
if ! jq -en --arg value "$percent" '
    $value | tonumber | select(. >= 0 and . <= 100)
' >/dev/null 2>&1; then percent='нет данных'; fi
coverage_text="$percent"
if [[ "$percent" != 'нет данных' ]]; then coverage_text="$percent%"; fi

# Передаём статус существующих jobs без нового Quality Gate в уведомлении.
status=FAIL
if [[ "${TESTS_RESULT:-unknown}" == success && "${REPORTS_RESULT:-unknown}" == success ]]; then
    status=PASS
fi
run_url="${GITHUB_SERVER_URL:-https://github.com}/$GITHUB_REPOSITORY/actions/runs/$GITHUB_RUN_ID"

# Plain text исключает ошибки Markdown. Убираем переносы и фигурные скобки из метаданных,
# чтобы Telegram Action не интерпретировал их как собственный шаблон {{ ... }}.
single_line() {
    local value
    value="$(printf '%s' "$1" | tr '\r\n' '  ' | tr -d '{}')"
    printf '%s' "${value:0:100}"
}
format_status() {
    case "$1" in
        PASS|success|passed) printf '✅ PASS' ;;
        FAIL|FAILURE|failure|failed) printf '❌ FAILURE' ;;
        cancelled|canceled) printf '🚫 CANCELLED' ;;
        skipped) printf '⏭️ SKIPPED' ;;
        *) printf '❓ UNKNOWN' ;;
    esac
}
branch="$(single_line "${CI_BRANCH:-unknown}")"
actor="$(single_line "${CI_ACTOR:-${GITHUB_ACTOR:-unknown}}")"
pr_author="$(single_line "${CI_PR_AUTHOR:-unknown}")"
pr_number="${CI_PR_NUMBER:-}"
[[ "$pr_number" =~ ^[1-9][0-9]*$ ]] || pr_number=''
pr_url=''
if [[ -n "$pr_number" ]]; then
    pr_url="${GITHUB_SERVER_URL:-https://github.com}/$GITHUB_REPOSITORY/pull/$pr_number"
fi
commit_sha="${CI_COMMIT_SHA:-${GITHUB_SHA:-}}"
[[ "$commit_sha" =~ ^[[:xdigit:]]{7,64}$ ]] || commit_sha=''
commit_url=''
if [[ -n "$commit_sha" ]]; then
    commit_url="${GITHUB_SERVER_URL:-https://github.com}/$GITHUB_REPOSITORY/commit/$commit_sha"
fi
stats_line() {
    if [[ "$1" == null ]]; then printf 'нет статистики (не запускались или результаты неполные)';
    else jq -r '"\(.passed)/\(.total) успешно; failures=\(.failed), errors=\(.errors), skipped=\(.skipped)"' <<< "$1"; fi
}
{
    printf 'TeamCity · %s · прогон #%s · попытка %s\n' "$(format_status "$status")" "$GITHUB_RUN_NUMBER" "$GITHUB_RUN_ATTEMPT"
    printf 'Ветка: %s\n' "$branch"
    if [[ -n "$commit_sha" ]]; then
        printf 'Коммит: %s · %s\n' "${commit_sha:0:7}" "$commit_url"
    else printf 'Коммит: нет данных\n'; fi
    if [[ -n "$pr_number" ]]; then
        printf 'PR #%s: %s\n' "$pr_number" "$pr_url"
        printf 'Автор PR (GitHub): %s\n' "$pr_author"
    fi
    printf 'Запустил (GitHub): %s\n' "$actor"
    printf 'Проверки: %s; отчёты: %s\n' "$(format_status "${TESTS_RESULT:-unknown}")" "$(format_status "${REPORTS_RESULT:-unknown}")"
    if [[ -n "${TESTS_ATTEMPT:-}" && "$TESTS_ATTEMPT" != "$GITHUB_RUN_ATTEMPT" ]]; then
        printf 'Тестовые результаты сохранены в попытке %s (повтор служебных jobs).\n' "$TESTS_ATTEMPT"
    fi
    printf '\nAPI (%s): %s\n' "$(format_status "${API_RESULT:-unknown}")" "$(stats_line "$api_stats")"
    printf 'UI (%s): %s\n' "$(format_status "${UI_RESULT:-unknown}")" "$(stats_line "$ui_stats")"
    if [[ "$p0" == null ]]; then printf 'P0: ❓ нет корректной сводки\n';
    else
        p0_status="$(jq -r '.status' <<< "$p0")"
        jq -r --arg label "$(format_status "$p0_status")" \
            '"P0: \($label), \(.passed)/\(.expected) обязательных выполнений"' <<< "$p0"
    fi
    printf 'Swagger Coverage (условия): %s\n' "$coverage_text"
    printf '\nПрогон: %s\n' "$run_url"
    for i in 0 1 2; do
        if [[ "${ready[$i]}" == true ]]; then
            printf '✅ %s: %s/%s/\n' "${labels[$i]}" "$base" "${directories[$i]}"
        else printf '⚠️ %s: %s\n' "${labels[$i]}" "${reasons[$i]}"; fi
    done
    if [[ "$GITHUB_RUN_ATTEMPT" -gt 1 ]]; then
        printf '\nАдреса отчётов общие для попыток прогона; Pages может ещё обновляться.\n'
    fi
} > "$output/message.txt"

jq -n --arg status "$status" --arg run "$GITHUB_RUN_ID" --arg attempt "$GITHUB_RUN_ATTEMPT" \
    --arg sha "$GITHUB_SHA" --arg branch "$branch" --arg url "$run_url" \
    --arg commit "$commit_sha" --arg commitUrl "$commit_url" --arg actor "$actor" \
    --arg prNumber "$pr_number" --arg prUrl "$pr_url" --arg prAuthor "$pr_author" \
    --arg tests "${TESTS_RESULT:-unknown}" --arg reports "${REPORTS_RESULT:-unknown}" \
    --argjson api "$api_stats" --argjson ui "$ui_stats" --argjson p0 "$p0" \
    --arg coverage "$percent" --arg base "$base" --arg reportAttempt "${REPORT_ATTEMPT:-}" \
    --argjson ready "$reports_ready" \
    --argjson allure "${ready[0]}" --argjson apiCoverage "${ready[1]}" --argjson swagger "${ready[2]}" \
    --arg allureReason "${reasons[0]}" --arg apiReason "${reasons[1]}" --arg swaggerReason "${reasons[2]}" \
    '{checksStatus: $status, runId: $run, attempt: $attempt, sha: $sha, branch: $branch,
      sourceCommit: (if $commit == "" then null else {sha: $commit, url: $commitUrl} end),
      pullRequest: (if $prNumber == "" then null else {number: ($prNumber | tonumber), url: $prUrl, author: $prAuthor} end),
      triggeredBy: $actor,
      runUrl: $url, jobs: {tests: $tests, reports: $reports}, api: $api, ui: $ui, p0: $p0,
      swaggerCoverage: $coverage, reportsAvailable: $ready,
      publication: {baseUrl: $base, attempt: $reportAttempt},
      reports: {allure: {available: $allure, reason: $allureReason},
        apiCoverage: {available: $apiCoverage, reason: $apiReason},
        swaggerCoverage: {available: $swagger, reason: $swaggerReason}}}' > "$output/run-summary.json"

if [[ -n "${GITHUB_STEP_SUMMARY:-}" ]]; then
    printf '### Telegram: подготовленное сообщение\n\n' >> "$GITHUB_STEP_SUMMARY"
    sed 's/^/> /' "$output/message.txt" >> "$GITHUB_STEP_SUMMARY"
fi
