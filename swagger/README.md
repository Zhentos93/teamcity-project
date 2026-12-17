# API coverage

В проекте два отчёта о покрытии API:

1. **Отчёт по тест-плану** (`ApiCoverageReport`): сколько кейсов тест-плана автоматизировано, по приоритетам P0/P1/P2.
2. **Swagger Coverage** (внешний инструмент): какой процент условий Swagger тест-плана покрыли запросы тестов.

Оба отчёта строятся из одних и тех же записанных запросов.

## 1. Файлы

| Файл | Назначение |
|---|---|
| [`test-plan-endpoints.csv`](test-plan-endpoints.csv) | кейсы тест-плана: id, приоритет, HTTP-метод и путь. Знаменатель отчёта по тест-плану |
| [`teamcity-test-plan.swagger.json`](teamcity-test-plan.swagger.json) | урезанный Swagger: только операции тест-плана (47 путей, 62 операции) |
| [`swagger.json`](swagger.json) | полный Swagger TeamCity для изучения контрактов |
| [`client-path/teamcity-client-path.swagger.json`](client-path/teamcity-client-path.swagger.json) | клиентский путь для исследования и Postman, в отчётах не участвует |
| [`../swagger-coverage-config.json`](../swagger-coverage-config.json) | настройки внешнего Swagger Coverage |

В CSV 85 уникальных API-кейсов: 17 P0, 40 P1, 28 P2. P0-кейсы используют 14 операций.

## 2. Как записываются запросы

1. В [`pom.xml`](../pom.xml) подключена библиотека `swagger-coverage-rest-assured:1.5.0`.
2. В [`RequestSpecs`](../src/main/java/teamcity/api/specs/RequestSpecs.java) в `defaultBuilder()` добавлен фильтр `SwaggerCoverageRestAssured`.
3. Каждый API-запрос тестов (метод, путь, код ответа) записывается JSON-файлом в `swagger-coverage-output/` (папка в `.gitignore`).

Записанные пути идут без `/app/rest`, поэтому в Swagger тест-плана указан `basePath: /app/rest`, а пути относительные.

## 3. Отчёт по тест-плану

### Как работает

После прогона API-тестов [`ApiCoverageListener`](../src/test/java/teamcity/coverage/ApiCoverageListener.java)
(JUnit-listener, подключён в `src/test/resources/META-INF/services/org.junit.platform.launcher.TestExecutionListener`):

1. в начале прогона очищает `swagger-coverage-output/`, чтобы старые запросы не попали в отчёт;
2. после прогона вызывает генератор, который:
    - `TestPlanReader` — читает кейсы из `test-plan-endpoints.csv`;
    - `TestCaseIdReader` — ищет id кейсов в `@Story` тестов `src/test/java/teamcity/api` (`USR-02a` считается как `USR-02`);
    - `CoverageOutputReader` — читает вызванные операции из `swagger-coverage-output/`;
    - `SwaggerReader` — берёт описания операций из `teamcity-test-plan.swagger.json`;
    - [`ApiCoverageReport`](../src/test/java/teamcity/coverage/ApiCoverageReport.java) — пишет HTML.

### Запуск

Нужен запущенный TeamCity и заполненный `config.properties`. Из корня проекта:

```
mvn test "-Dtest=teamcity.api.**"
```

Только P0:

```
mvn "-Dtest=teamcity.api.*ApiTest" -Dgroups=P0 test
```

Обычный `mvn test` запускает и UI-тесты: они тоже делают API-запросы для подготовки данных. Для отчёта запускай только API-тесты.

### Результат

В конце в консоли будет ссылка `file:///.../target/api-coverage-report.html`. Открой её в браузере.

- **P0** — обязательный quality gate: зелёный, если все P0-кейсы автоматизированы, иначе красный.
- **P1 / P2** — нейтрально: «в работе» / «по возможности».
- Разделы по тестовым классам: процент по операциям, процент по кейсам, таблица запросов с описанием.
- **Бэклог** — кейсы, которые ещё не автоматизированы.

### Как добавить кейс

1. Кейс должен быть в `test-plan-endpoints.csv`.
2. В тесте указать id в `@Story("USR-01")` и в начале `@DisplayName`.
3. Новую операцию добавить в `teamcity-test-plan.swagger.json`.
4. Запустить API-тесты и проверить, что кейс ушёл из бэклога.

### Ограничения

- Кейс считается автоматизированным по наличию `@Story` в коде, независимо от того, прошёл ли тест.
  Успешное выполнение P0 проверяет отдельный P0 quality gate в CI.
- Операция считается вызванной, если она есть в записанных запросах, без привязки к конкретному тесту.
- Если генерация упала с ошибкой, listener пишет её в консоль и не роняет прогон; старый HTML не удаляется.
- Колонка `testClass` в CSV содержит исторические имена групп (`ProjectAndVcsRootTest` и др.), а классы уже называются `*ApiTest`.
  На результат это не влияет: `@Story` ищется во всём каталоге `teamcity/api`.

## 4. Swagger Coverage

### Как работает

Внешний инструмент `swagger-coverage-commandline` 1.5.0 сравнивает записанные запросы из `swagger-coverage-output/`
с `teamcity-test-plan.swagger.json` и считает процент покрытых **условий** (коды ответов, параметры).
Поэтому этот процент ниже, чем доля вызванных операций в отчёте по тест-плану.

### Запуск локально

1. Скачай [swagger-coverage-commandline 1.5.0](https://github.com/viclovsky/swagger-coverage/releases/download/1.5.0/swagger-coverage-1.5.0.zip)
   и распакуй, например в `C:\tools\swagger-coverage-commandline-1.5.0`.
2. Запусти API-тесты: `mvn test "-Dtest=teamcity.api.**"`.
3. Из корня проекта:

```
C:\tools\swagger-coverage-commandline-1.5.0\bin\swagger-coverage-commandline.bat -s swagger/teamcity-test-plan.swagger.json -i swagger-coverage-output
```

В `-s` путь пишется через `/`.

### Результат

`swagger-coverage-report.html` в корне проекта (в `.gitignore`).

### В CI

Workflow `Run tests` ([`.github/workflows/run-tests.yml`](../.github/workflows/run-tests.yml)):

1. job **Stand, API and UI tests** сохраняет записанные запросы API и HTML отчёта по тест-плану в артефакт `testops-results`
   (API и UI хранятся отдельными снимками, см. [план TestOps](../docs/testops-plan.md#изоляция-api-и-ui-в-ci));
2. job **Reports and coverage check** считает Swagger Coverage и публикует отчёт на GitHub Pages вместе с Allure;
3. если процент ниже `COVERAGE_MIN` (50%), выводится предупреждение;
4. процент передаётся в дашборд метрик как `SWAGGER_COVERAGE_PERCENT`, см. [`monitoring/README.md`](../monitoring/README.md).

## 5. Справка: полный Swagger

`swagger.json` — Swagger 2.0 для TeamCity REST API: версия `2026.1 (current)`, 268 путей, 239 моделей.

```bash
jq empty swagger/swagger.json
jq '{swagger, title: .info.title, version: .info.version, pathCount: (.paths | length)}' swagger/swagger.json
```

Локальный стенд — TeamCity 2026.2.2, спецификации помечены 2026.1. Совместимость P0-операций со стендом
подтверждает зелёный P0 quality gate в CI.