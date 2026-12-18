#!/usr/bin/env bash
# Формирует Allure Report по результатам API и UI с текущей историей.
set -e

cd "$(dirname "$0")/../.."

# allurerc.mjs добавляет контекст окружения из сохранённой диагностики стенда.
mkdir -p site
dirs=()
for stage in api ui; do
  directory="target/testops/$stage/allure-results"
  if [ -d "$directory" ] && [ -n "$(find "$directory" -type f -name '*-result.json' -print -quit)" ]; then
    dirs+=("$directory")
  fi
done
if [ "${#dirs[@]}" -eq 0 ]; then
  echo "::error::Нет файлов *-result.json в снимках API/UI: пустой Allure Report не формируется."
  exit 1
fi

# Снимок нужен для проверки добавления именно текущего отчёта, а не повторной публикации старой истории.
history_before="$(mktemp)"
trap 'rm -f "$history_before"' EXIT
if [ -f history.jsonl ]; then cp history.jsonl "$history_before"; fi

npx --yes allure@${ALLURE_VERSION} generate --clean --output site/allure-report "${dirs[@]}" || {
  report_exit=$?
  echo "::error::Не удалось сформировать Allure Report: генератор завершился с кодом $report_exit. Подробности — выше в логе этого шага."
  exit "$report_exit"
}
if [ ! -s site/allure-report/index.html ]; then
  echo "::error::Allure Report не сформирован: отсутствует или пуст файл site/allure-report/index.html."
  exit 1
fi

node - "$history_before" <<'NODE'
const fs = require('node:fs');

function fail(message) {
  console.error(`::error::История Allure не прошла проверку: ${message}`);
  process.exit(1);
}
function readHistory(filename) {
  let contents;
  try { contents = fs.readFileSync(filename, 'utf8'); }
  catch { fail('не удалось прочитать файл истории'); }
  return contents.split(/\r?\n/).filter(line => line.trim()).map((line, index) => {
    let entry;
    try { entry = JSON.parse(line); }
    catch { fail(`некорректный JSONL в строке ${index + 1}`); }
    if (!entry || typeof entry.uuid !== 'string' || !entry.uuid) {
      fail(`нет UUID отчёта в строке ${index + 1}`);
    }
    return entry;
  });
}

const previous = readHistory(process.argv[2]);
const current = readHistory('history.jsonl');
let summary;
try { summary = JSON.parse(fs.readFileSync('site/allure-report/summary.json', 'utf8')); }
catch { fail('нет корректного summary.json сформированного отчёта'); }
const reportId = summary?.meta?.reportId;
if (typeof reportId !== 'string' || !reportId) fail('нет UUID текущего отчёта в summary.json');
if (current.length !== previous.length + 1) fail('генерация не добавила ровно одну запись текущего отчёта');
if (current.at(-1).uuid !== reportId) fail('последняя запись не соответствует UUID текущего отчёта');
if (previous.some(entry => entry.uuid === reportId)) fail('UUID текущего отчёта уже был в истории до генерации');
if (previous.some((entry, index) => current[index].uuid !== entry.uuid)) {
  fail('прежние записи истории удалены или переставлены');
}
console.log(`История Allure обновлена: добавлен текущий отчёт ${reportId}.`);
NODE
