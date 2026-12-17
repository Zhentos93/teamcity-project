#!/usr/bin/env bash
# Проверяет статусы загрузки истории и генерации обязательных отчётов.
set -e

cd "$(dirname "$0")/../.."

report_exit=0
if [ "$HISTORY_RESULT" != success ]; then
  echo "::error::История Allure не загружена (статус шага: ${HISTORY_RESULT:-unknown}); прежний файл истории не обновляется. Подробности — в шаге Load Allure history."
  report_exit=1
fi
if [ "$ALLURE_RESULT" != success ]; then
  echo "::error::Allure Report или обновление его истории не прошли проверку (статус шага: ${ALLURE_RESULT:-unknown}). Подробности — в шаге Allure report."
  report_exit=1
fi
if [ "$COVERAGE_RESULT" != success ]; then
  echo "::error::Swagger Coverage не сформирован (статус шага: ${COVERAGE_RESULT:-unknown}). Подробности — в шаге Swagger coverage report."
  report_exit=1
fi
exit "$report_exit"
