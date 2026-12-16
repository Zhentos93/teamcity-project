#!/usr/bin/env bash
# Проверяет сводку P0; низкое или неизвестное покрытие остаётся предупреждением.
set -e

cd "$(dirname "$0")/../.."

summary=target/testops/p0-summary.json
if [ ! -f "$summary" ]; then
  echo "::error::Нет сводки P0 ($summary): проверка P0 не выполнялась"
  exit 1
fi

jq -r '"P0: \(.status), обязательных кейсов: \(.expected), прошло: \(.passed // 0)"' "$summary"
jq -r '.results[] | select(.status != "PASSED") | "  \(.status): \(.stage) \(.caseId) \(.displayName)"' "$summary"
jq -r '.problems[] | "  Проблема: \(.)"' "$summary"

percent="$COVERAGE_PERCENT"
if [ -z "$percent" ]; then
  echo "::warning::Покрытие API не рассчитано"
elif ! awk -v p="$percent" -v m="$COVERAGE_MIN" 'BEGIN { exit !(p >= m) }'; then
  echo "::warning::Покрытие API $percent % ниже ориентира $COVERAGE_MIN %"
else
  echo "Покрытие API $percent % (ориентир $COVERAGE_MIN %)"
fi

if ! jq -e '.status == "PASS"' "$summary" > /dev/null; then
  echo "::error::Quality gate не пройден: не все P0-кейсы выполнены успешно"
  exit 1
fi
echo "Quality gate пройден: все P0-кейсы выполнены успешно"
