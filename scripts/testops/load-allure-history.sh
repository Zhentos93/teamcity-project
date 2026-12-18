#!/usr/bin/env bash
# Загружает историю Allure; первый запуск без истории допустим.
set -euo pipefail

cd "$(dirname "$0")/../.."

history_error() {
  echo "::error::Не удалось загрузить историю Allure: $1. Общая история не будет перезаписана."
  exit 1
}
rm -f history.jsonl
if git ls-remote --exit-code origin refs/heads/gh-pages > /dev/null; then
  git fetch --depth=1 origin refs/heads/gh-pages \
    || history_error "ошибка получения ветки gh-pages"
else
  history_exit=$?
  if [ "$history_exit" -eq 2 ]; then
    echo "Ветка gh-pages ещё не создана: первый запуск Allure без истории."
    exit 0
  fi
  history_error "не удалось проверить наличие ветки gh-pages (код $history_exit)"
fi
history_entry="$(git ls-tree FETCH_HEAD -- history/allure-history.jsonl)" \
  || history_error "не удалось прочитать дерево ветки gh-pages"
if [ -z "$history_entry" ]; then
  echo "Файл истории Allure ещё не создан: первый запуск без истории."
  exit 0
fi
history_file="$(mktemp)" || history_error "не удалось создать временный файл"
trap 'rm -f "$history_file"' EXIT
git show FETCH_HEAD:history/allure-history.jsonl > "$history_file" \
  || history_error "не удалось прочитать history/allure-history.jsonl из gh-pages"
if [ ! -s "$history_file" ]; then
  history_error "файл history/allure-history.jsonl пуст"
fi
node - "$history_file" <<'NODE' || history_error "файл истории содержит некорректный JSONL"
const fs = require('node:fs');
const lines = fs.readFileSync(process.argv[2], 'utf8').trim().split(/\r?\n/);
for (let index = 0; index < lines.length; index++) {
  const entry = JSON.parse(lines[index]);
  if (entry === null || typeof entry !== 'object' || Array.isArray(entry)) {
    throw new Error(`Строка ${index + 1}: ожидался JSON-объект истории Allure`);
  }
}
NODE
mv "$history_file" history.jsonl || history_error "не удалось сохранить локальную копию истории"
echo "История Allure успешно загружена."
