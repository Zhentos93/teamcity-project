#!/usr/bin/env bash
# Формирует Swagger Coverage по API-снимку и передаёт процент в GITHUB_OUTPUT.
set -e

cd "$(dirname "$0")/../.."

set -o pipefail
wget -q "https://github.com/viclovsky/swagger-coverage/releases/download/${SWAGGER_COVERAGE_VERSION}/swagger-coverage-${SWAGGER_COVERAGE_VERSION}.zip"
unzip -q "swagger-coverage-${SWAGGER_COVERAGE_VERSION}.zip"
cli="swagger-coverage-commandline-${SWAGGER_COVERAGE_VERSION}/bin/swagger-coverage-commandline"
chmod +x "$cli"
# Вывод CLI огромный (DEBUG с полным Swagger), поэтому пишем его в файл
# и показываем в логе шага только итоговые строки
"$cli" \
  -s swagger/teamcity-test-plan.swagger.json \
  -i target/testops/api/swagger-coverage-output \
  -c swagger-coverage-config.json > swagger-coverage.log 2>&1 \
  || {
    report_exit=$?
    echo "::error::Не удалось сформировать Swagger Coverage: генератор завершился с кодом $report_exit. Последние строки лога:"
    tail -n 40 swagger-coverage.log
    exit "$report_exit"
  }
if [ ! -s swagger-coverage-report.html ]; then
  echo "::error::Swagger Coverage не сформирован: отсутствует или пуст файл swagger-coverage-report.html."
  exit 1
fi
echo "--- Итог swagger-coverage ---"
# Из лога убираем шум: предупреждения про атрибуты Swagger и длинные строки статистики
grep -E '^[0-9]{2}:[0-9]{2}:[0-9]{2}' swagger-coverage.log | grep -vE ' DEBUG |attribute .* is missing|StatisticsBuilder' | tail -n 15 || true
ls -la swagger-coverage-report.html
mkdir -p site/swagger-coverage
cp swagger-coverage-report.html site/swagger-coverage/index.html
# CLI не пишет итоговую строку, но в статистике по тегам есть счётчики вариантов запросов:
# ConditionCounter{all=N, covered=M}. Складываем их по всем тегам: это "Покрыто: M/N" из отчёта.
percent="$(grep 'TagStatisticsBuilder' swagger-coverage.log | tail -n 1 \
  | grep -oE 'ConditionCounter\{all=[0-9]+, covered=[0-9]+\}' \
  | sed -E 's/.*all=([0-9]+), covered=([0-9]+).*/\1 \2/' \
  | awk '{a+=$1; c+=$2} END {if (a>0) printf "%.2f", c*100/a}' || true)"
# Запасной вариант: процент по вариантам запросов из HTML-отчёта ("Покрыто: 37.56% (77/205)")
if [ -z "$percent" ]; then
  percent="$(grep -oE 'Покрыто: [0-9]+([.,][0-9]+)?' swagger-coverage-report.html | head -n 1 | grep -oE '[0-9]+([.,][0-9]+)?$' | tr , . || true)"
fi
echo "Покрытие API (варианты запросов): '${percent}' %"
echo "percent=$percent" >> "$GITHUB_OUTPUT"
