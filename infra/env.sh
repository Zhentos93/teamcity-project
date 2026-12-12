#!/usr/bin/env bash
# Оболочка собирает отдельную Java-утилиту, не меняя общий pom.xml и команды JUnit.
set -euo pipefail # Ошибка команды, отсутствующая переменная и ошибка конвейера прерывают запуск.
infra_dir="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd -P)" # Определяем infra независимо от текущего каталога.
if [[ "${1:-help}" == help || "${1:-}" == --help ]]; then # Справка доступна даже без Maven и Docker.
    printf '%s\n' 'Использование: ./infra/env.sh {up|bootstrap|wait-ready|check-parallel|check-ui-build|collect-logs|down [--purge]|self-test|self-test-docker|check-failure missing-agent|check-failure browser-network}' # Публичные команды и приёмочные проверки инфраструктуры.
    exit 0 # Просмотр справки не изменяет окружение.
fi # Остальные команды запускают Java-реализацию.
for executable in java javac mvn; do # Проверяем инструменты запуска до создания стенда.
    command -v "$executable" >/dev/null || { printf 'Не найдена команда %s\n' "$executable" >&2; exit 2; } # Сообщаем отсутствующий инструмент.
done # Docker дополнительно проверяется внутри Java-команды.
tooling="$infra_dir/.runtime/tooling" # Кеш classpath и классов находится внутри infra.
for path in "$infra_dir/.runtime" "$tooling"; do # Не записываем кеш через подменённую ссылку за пределы infra.
    [[ ! -L "$path" ]] || { printf 'Символическая ссылка запрещена: %s\n' "$path" >&2; exit 2; } # Защита действует ещё до запуска Java.
done # Остальные пути дополнительно проверяет контроллер стенда.
mkdir -p "$tooling" # Создаём только служебный каталог утилиты.
classpath_file="$tooling/classpath.txt" # Maven запишет зависимости существующего проекта в этот файл.
pom_signature="$(cksum < "$infra_dir/../pom.xml")" # Изменение pom.xml требует обновления зависимостей.
if [[ ! -s "$classpath_file" || ! -f "$tooling/pom.signature" || "$(cat "$tooling/pom.signature")" != "$pom_signature" ]]; then # Не используем зависимости от другой версии проекта.
    printf '%s\n' 'Подготавливаю зависимости инфраструктурной Java-утилиты…' >&2 # Объясняем возможную загрузку Maven.
    temporary_classpath="$tooling/classpath.$$.txt" # Параллельные команды не читают частично записанный classpath.
    mvn --batch-mode --no-transfer-progress -f "$infra_dir/../pom.xml" org.apache.maven.plugins:maven-dependency-plugin:3.8.1:build-classpath -DincludeScope=runtime "-Dmdep.outputFile=$temporary_classpath" > "$tooling/maven.$$.log" 2>&1 || { cat "$tooling/maven.$$.log" >&2; exit 2; } # Получаем Selenium без запуска тестов.
    mv -f -- "$temporary_classpath" "$classpath_file" # Публикуем только полностью сформированный classpath.
    printf '%s\n' "$pom_signature" > "$tooling/pom.signature" # Отмечаем успешное разрешение зависимостей.
fi # Повторные вызовы используют готовый classpath.
classpath="$(cat "$classpath_file")" # Пробелы в пути допустимы, поскольку classpath передаётся одним аргументом.
classes="$(mktemp -d "$tooling/classes.XXXXXX")" # Параллельные команды получают отдельные классы.
trap 'rm -rf -- "$classes"' EXIT # Удаляем только созданный этим процессом временный каталог.
javac -proc:none -encoding UTF-8 --release 21 -cp "$classpath" -d "$classes" "$infra_dir"/src/*.java # Компилируем инфраструктуру без обработки аннотаций продуктового проекта.
main_class=Environment # Обычные команды выполняет контроллер стенда.
if [[ "${1:-}" == self-test ]]; then # Самопроверка не запускает Docker.
    main_class=InfrastructureSelfTest # Проверки используют локальные HTTP-заглушки.
    shift # Убираем имя команды перед передачей аргументов проверке.
fi # Регрессионные тесты проекта остаются вне этого процесса.
if [[ "${1:-}" == self-test-docker ]]; then # Короткая Docker-проверка не поднимает TeamCity и браузеры.
    main_class=InfrastructureDockerSelfTest # Проверяем реальное удаление анонимных томов и обработку SIGTERM.
    shift # Имя команды не передаётся программе проверки.
fi # Обе самопроверки используют тот же скомпилированный контроллер.
if [[ "${1:-}" == check-failure ]]; then # Реальные отказы проверяются только на заранее подготовленном собственном стенде.
    main_class=InfrastructureFailureCheck # Отдельная программа не изменяет продуктовые тесты.
    shift # Передаём ей только имя проверяемого отказа.
fi # Обычные команды продолжает обрабатывать Environment.
java -Dfile.encoding=UTF-8 -Dtestops.infra="$infra_dir" -cp "$classes:$classpath" "$main_class" "$@" & # Запускаем Java как дочерний процесс для передачи сигналов.
child_pid=$! # Сохраняем PID именно своего процесса.
trap 'kill -TERM "$child_pid" 2>/dev/null || true' INT TERM # Просим Java собрать диагностику и остановить стенд.
status=0 # Сохраняем исходный код завершения инфраструктурной команды.
wait "$child_pid" || status=$? # Ожидаем Java, включая её обработчик остановки.
if kill -0 "$child_pid" 2>/dev/null; then # Сигнал оболочке мог прервать wait раньше завершения Java.
    wait "$child_pid" || status=$? # Дожидаемся очистки перед удалением классов.
fi # Java возвращает ненулевой статус при ошибке или прерывании.
exit "$status" # Передаём результат вызывающему workflow.
