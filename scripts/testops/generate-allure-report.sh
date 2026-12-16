#!/usr/bin/env bash
# Формирует Allure Report по результатам API и UI с текущей историей.
set -e

cd "$(dirname "$0")/../.."

echo '{"name": "Allure Report", "historyPath": "./history.jsonl", "appendHistory": true}' > allurerc.json
mkdir -p site
dirs=()
for stage in api ui; do
  if [ -d "target/testops/$stage/allure-results" ]; then dirs+=("target/testops/$stage/allure-results"); fi
done
npx --yes allure@${ALLURE_VERSION} generate --clean --output site/allure-report "${dirs[@]}" || {
  report_exit=$?
  echo "::error::Не удалось сформировать Allure Report: генератор завершился с кодом $report_exit. Подробности — выше в логе этого шага."
  exit "$report_exit"
}
if [ ! -s site/allure-report/index.html ]; then
  echo "::error::Allure Report не сформирован: отсутствует или пуст файл site/allure-report/index.html."
  exit 1
fi
