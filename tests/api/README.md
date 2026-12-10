# API tests

Автоматизированные проверки TeamCity REST API находятся в
[`src/test/java/teamcity/api`](../../src/test/java/teamcity/api).

## Документация

- [Карта покрытия API](api-coverage.md) — состав набора, статистика P0/P1/P2, ID, ответственные, проверки,
  параметризация и предусловия сценариев.
- [Архитектура API-тестов](test-architecture.md) — пакеты, REST-клиент, расширения JUnit, изоляция и очистка данных.
- [Общий тест-план](../../docs/test-plans/TeamCity_Test_Plan_RU_Vika.docx) — исходные требования к API- и UI-сценариям.
- [Swagger и API Coverage](../../swagger/README.md) — источники расчёта покрытия операций и ограничения отчёта.

## Подготовка к запуску

Нужны JDK 21, Maven и работающий TeamCity с доступом системного администратора. API-тесты обращаются к REST API; браузер
и Selenoid для них не требуются.

Скопируйте [`config.properties.example`](../../src/main/resources/config.properties.example)
в локальный `src/main/resources/config.properties` и заполните настройки:

- `teamcity.baseUrl`, `admin.username`, `admin.password` — адрес сервера и доступ администратора;
- `agent.name` — агент для проверок изменения его состояния;
- `agent.build.name` — подключённый build-агент для выполнения сборок;
- `teamcity.test.git.url`, `teamcity.test.git.branch` — общий репозиторий для API `PRJ-19`/`PRJ-20` и `UI-PRJ-02`:
  `https://github.com/Zhentos93/teamcity-build-fixture.git`, ветка `refs/heads/main`.

Для полного набора должны быть доступны агенты, указанные в конфигурации. Требования отдельных сценариев перечислены
в [карте покрытия](api-coverage.md#фактическая-подготовка-и-зависимости).

Локальный `config.properties` исключён из Git. Значения можно переопределять системными свойствами `-D`
или переменными окружения: например, `teamcity.baseUrl` соответствует `TEAMCITY_BASEURL`.

## Запуск

Команды выполняются из корня проекта.

Все API-тесты:

```bash
mvn '-Dtest=teamcity.api.*ApiTest' test
```

Отдельные приоритеты:

```bash
mvn '-Dtest=teamcity.api.*ApiTest' -Dgroups=P0 test
mvn '-Dtest=teamcity.api.*ApiTest' -Dgroups=P1 test
mvn '-Dtest=teamcity.api.*ApiTest' -Dgroups=P2 test
```

Один класс:

```bash
mvn -Dtest=ProjectAndVcsRootApiTest test
```

`-Dtest` ограничивает набор API-пакетом, а `-Dgroups` выбирает JUnit-тег приоритета.
См. [выбор классов](https://maven.apache.org/surefire/maven-surefire-plugin/examples/single-test.html)
и [фильтрацию тегов](https://maven.apache.org/surefire/maven-surefire-plugin/examples/junit-platform.html#Filtering_by_Tags)
в документации Maven Surefire.

В [`junit-platform.properties`](../../src/main/resources/junit-platform.properties) установлены целевая параллельность 6
и максимальный размер пула 6. Ограничения совместного доступа к агентам описаны в
[архитектуре](test-architecture.md#изоляция-очистка-и-общие-ресурсы), привязка блокировок к сценариям — в карте
покрытия.

## Результаты

- Результаты Maven Surefire: `target/surefire-reports`.
- Исходные результаты Allure: `target/allure-results` согласно
  [`allure.properties`](../../src/test/resources/allure.properties).
- Данные фильтра Swagger Coverage: `swagger-coverage-output/`.
- Coverage HTML: `target/api-coverage-report.html`; после API-прогона его формирует `ApiCoverageListener`.

Фактический результат выполнения смотрите в JUnit/Surefire конкретного прогона. Карта реализованных кейсов и отчёт
покрытия операций отвечают на отдельные вопросы; правила расчёта и текущие ограничения приведены в
[документации Swagger](../../swagger/README.md).

Перед UI-прогоном сохраняйте API-результаты отдельно: UI-подготовка тоже использует фильтр и может добавлять JSON.
Порядок изоляции результатов указан в [плане TestOps](../../docs/testops-plan.md#изоляция-api-и-ui-в-ci).
