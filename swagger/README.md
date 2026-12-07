# TeamCity REST API specification

## Источники и назначение

| Файл                                                                                             | Назначение                                                                                         |
|--------------------------------------------------------------------------------------------------|----------------------------------------------------------------------------------------------------|
| [`test-plan-endpoints.csv`](test-plan-endpoints.csv)                                             | Связь API-кейсов, приоритетов и операций тест-плана; источник обязательного P0-поднабора           |
| [`teamcity-test-plan.swagger.json`](teamcity-test-plan.swagger.json)                             | Swagger для отчёта API Coverage по тест-плану: 47 путей и 62 уникальные операции всех приоритетов  |
| [`client-path/teamcity-client-path.swagger.json`](client-path/teamcity-client-path.swagger.json) | Отдельный клиентский путь для исследования и Postman; не источник знаменателя отчёта по тест-плану |
| [`swagger.json`](swagger.json)                                                                   | Полный исходный Swagger для изучения контрактов                                                    |

В CSV 94 строки данных и 85 уникальных API-кейсов: 17 P0, 40 P1 и 28 P2. P0-кейсы используют 14 уникальных операций
`HTTP-метод + шаблон пути`; одна операция может использоваться кейсами разных приоритетов. Для планируемого Quality Gate
выбирается P0-поднабор, без добавления P1/P2 в знаменатель. CSV и Swagger согласованы по всем 62 операциям.

В колонке `testClass` CSV пока используются исторические имена групп (`ProjectAndVcsRootTest` и другие). В рабочей копии
исполняемые API-классы уже имеют суффикс `ApiTest`. Генератор ищет `@Story` во всём API-каталоге, поэтому переименование
файлов не меняет механизм определения наличия кейса; имена групп не являются путями к Java-файлам.

## Что уже реализовано

В [`pom.xml`](../pom.xml) подключён `swagger-coverage-rest-assured:1.5.0`, а в
[`RequestSpecs`](../src/main/java/teamcity/api/specs/RequestSpecs.java) — `SwaggerCoverageRestAssured`. Фильтр
записывает обращения в `swagger-coverage-output/`.

[`ApiCoverageListener`](../src/test/java/teamcity/coverage/ApiCoverageListener.java) зарегистрирован через
`src/test/resources/META-INF/services/org.junit.platform.launcher.TestExecutionListener`. Он проверяет наличие
API-тестов в JUnit-плане, очищает raw output перед API-прогоном и после выполнения API-тестов вызывает
[`ApiCoverageReport`](../src/test/java/teamcity/coverage/ApiCoverageReport.java).

Запуск из корня проекта только P0 API:

```bash
mvn '-Dtest=teamcity.api.*ApiTest' -Dgroups=P0 test
```

Входы генератора: CSV, Swagger тест-плана, `@Story` из `src/test/java/teamcity/api` и raw JSON текущего API-прогона.
Результат — **`target/api-coverage-report.html`** со встроенными стилями. Он генерируется listener после API-тестов,
включая тестовые падения, если завершился JUnit-план и генерация не прервалась ошибкой.

`swagger-coverage-config.json` содержит настройки внешнего инструмента Swagger Coverage; собственный
`ApiCoverageReport` этот файл не читает. В частности, его настройки статусов не являются условиями собственного отчёта
или CI Gates.

## Ограничения текущего отчёта

- Кейс считается автоматизированным по наличию `@Story` в исходнике, независимо от выбора, выполнения и результата
  теста. Суффиксы `USR-02a` / `USR-02b` / `USR-02c` объединяются в ID `USR-02`.
- Операция считается вызванной по наличию в raw JSON; формат агрегирует операции и коды ответов, без привязки к
  отдельному тесту. Вызов не подтверждает корректность ответа или прохождение сценария.
- Зелёная итоговая карточка P0 текущего HTML определяется наличием всех P0 ID в исходниках. Она не доказывает 100%
  вызванных P0-операций и не заменяет проверку успешного выполнения P0 по JUnit/Surefire.
- Машинной сводки `target/api-coverage-summary.json` пока нет. Её доработка и отдельная проверка в CI запланированы:
  отсутствие данных или значение ниже 100% должны блокировать мерж.
- При `IOException` генерации listener выводит ошибку в stderr, не проваливая запуск этим обработчиком. Старый
  `target/api-coverage-report.html` listener не удаляет; наличие файла без проверки актуальности не подтверждает успех.
- Общий фильтр используется и для API-подготовки UI. UI-only прогон может добавить raw JSON, но без выполненных
  API-тестов listener HTML не генерирует. До UI нужно сохранить API-снимок и не включать UI-запросы в Coverage API.

Перед запуском CI рабочие результаты должны быть свежими. Между API и UI сохраняются отдельные снимки Surefire, Allure и
Coverage; детали ответственности и порядка — в [плане TestOps](../docs/testops-plan.md#изоляция-api-и-ui-в-ci).
Сохранение HTML и raw JSON как артефактов CI и публикация HTML по ссылке на конкретный прогон входят в этот план;
текущий workflow Repository checks их не выполняет.

## Полный исходный Swagger

`swagger.json` — валидный Swagger 2.0-файл для TeamCity REST API.

- название API: `TeamCity REST API`;
- версия в спецификации: `2026.1 (current)`;
- количество путей: 268;
- количество моделей: 239.

Проверка синтаксиса и основных метаданных:

```bash
jq empty swagger/swagger.json
jq '{swagger, title: .info.title, version: .info.version, pathCount: (.paths | length)}' swagger/swagger.json
```

Локальный стенд использует TeamCity 2026.2.2; полный Swagger и Swagger тест-плана пока помечены 2026.1. Для
обязательного CI необходимо подтвердить совместимость используемых P0-операций с 2026.2.2 либо обновить контракт по
тестовому серверу. Само наличие спецификации не подтверждает её соответствие версии стенда.
