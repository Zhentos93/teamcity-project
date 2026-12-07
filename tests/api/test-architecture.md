# Архитектура API-автотестов TeamCity

Документ описывает устройство кода и жизненный цикл данных. Состав кейсов, ответственные, статистика и предусловия
сценариев находятся в [карте покрытия](api-coverage.md); настройка окружения, команды и пути результатов —
в [README](README.md). [Дополнительная схема компонентов](assets/api-test-architecture.png).

## От сценария до REST API

```mermaid
flowchart TD
    tests["Тесты JUnit в src/test/java<br/>Предусловия, действия и проверки"]
    base["BaseApiTest<br/>AssertJ SoftAssertions и очистка после теста"]
    steps["requests/steps<br/>Операции с проектами, VCS, сборками, пользователями и агентами"]
    data["RandomModelGenerator и models<br/>Тестовые данные и JSON-модели"]
    requests["requests/skeleton/requesters<br/>CrudRequester и GetAllRequester<br/>Типизированные обёртки Validated…"]
    contract["Endpoint, RequestSpecs, ResponseSpecs<br/>Маршрут, авторизация и ожидаемый ответ"]
    config["Config<br/>Локальные настройки стенда"]
    storage["TestDataStorage<br/>Действия очистки текущего теста"]
    server["TeamCity On-Premises<br/>REST API /app/rest"]
    tests -->|используют| steps
    tests -.->|наследуют| base
    tests -->|готовят данные| data
    steps -->|отправляют запросы| requests
    steps -->|регистрируют очистку| storage
    base -->|запускает очистку| storage
    storage -->|удаляет через API| requests
    config --> contract
    contract --> requests
    requests -->|HTTP через RestAssured| server
```

В классе теста видны сценарий и проверки. В `*Steps` собраны переиспользуемые операции.
`Endpoint` задаёт путь и модели, `RequestSpecs` — параметры запроса, `ResponseSpecs` — ожидаемый статус и, где
требуется, тип ответа. Типизированные реквестеры преобразуют JSON в Java-модель.

## Пакеты и ответственность

Пути указаны относительно `src/main/java`.

| Пакет | Назначение |
|---|---|
| `common/annotations` | Метки подготовки пользователя, проекта и конфигурации; метка входа в UI |
| `common/extensions` | Подготовка через JUnit callbacks, передача данных в параметры тестов, регистрация отката и запуск очистки |
| `common/storage` | Реестр действий очистки текущего теста и виды удаляемых ресурсов |
| `teamcity/api/configs` | Чтение настроек окружения |
| `teamcity/api/generators`, `teamcity/api/models` | Генерация входных данных, DTO и общие правила сравнения моделей |
| `teamcity/api/requests/steps` | Предметные операции с сущностями TeamCity и регистрация их очистки |
| `teamcity/api/requests/skeleton` | Каталог эндпоинтов и параметров; вложенный пакет `requesters` содержит HTTP-реквестеры |
| `teamcity/api/specs` | Общие спецификации запросов и ответов |

`@WithUser` подключает `UserExtension`; `@WithProject` и `@WithBuildType` — `PreconditionsExtension`.
Эти расширения готовят сущности и через `ParameterResolver` передают их в тестовые методы.
`AgentStateExtension` регистрирует восстановление состояния агента. `BaseApiTest` подключает
`SoftAssertionsExtension` и `TestDataCleanupExtension`.

Основные точки входа: [BaseApiTest](../../src/test/java/teamcity/api/BaseApiTest.java),
[PreconditionsExtension](../../src/main/java/common/extensions/PreconditionsExtension.java),
[Endpoint](../../src/main/java/teamcity/api/requests/skeleton/Endpoint.java),
[ResponseSpecs](../../src/main/java/teamcity/api/specs/ResponseSpecs.java).

## Жизненный цикл на примере PRJ-20

```mermaid
sequenceDiagram
    participant T as JUnit / PRJ-20
    participant S as API-шаги
    participant A as TeamCity REST API
    participant C as TestDataStorage
    Note over T, A: Подготовка от системного администратора
    T ->> S: @BeforeEach создаёт тестового пользователя
    S ->> A: POST /users
    S ->> C: Зарегистрировать удаление пользователя
    S ->> A: Назначить PROJECT_ADMIN на _Root
    Note over T, A: Запросы сценария от проектного администратора
    T ->> S: Создать проект, VCS root и конфигурацию
    S ->> A: POST /projects
    S ->> C: Зарегистрировать удаление проекта
    S ->> A: POST /vcs-roots
    S ->> C: Зарегистрировать удаление VCS root
    S ->> A: POST /projects/{projectLocator}/buildTypes
    S ->> C: Зарегистрировать удаление конфигурации
    T ->> S: Подключить VCS root и прочитать список подключений
    S ->> A: POST и GET /buildTypes/{btLocator}/vcs-root-entries
    A -->> T: ID VCS root в ответе POST и списке GET
    Note over T, A: AfterEachCallback от системного администратора
    T ->> C: TestDataCleanupExtension вызывает clean()
    C ->> A: DELETE конфигурации, VCS root, проекта и пользователя
```

Схема показывает момент регистрации очистки и разделение служебного доступа с ролью пользователя сценария.
Ожидания этого и остальных кейсов приведены в [карте покрытия](api-coverage.md#реализованные-p0-проверки).

## Изоляция, очистка и общие ресурсы

Каждый тест создаёт свои предусловия через шаги или расширения. `TestDataStorage` хранит действия в `ThreadLocal`:
параллельные тесты имеют отдельные реестры. Действие регистрируется сразу после создания ресурса или до изменения,
которое потребуется откатить.

`TestDataCleanupExtension` вызывает очистку после каждого теста, включая падение. Действия выполняются в обратном
порядке регистрации в потоке теста. Для удаления уже отсутствующей сущности допускается `404`. Ошибка одного действия
не останавливает остальные: после обработки реестра ошибки объединяются и передаются в JUnit.

`BuildQueueSteps` регистрирует отмену сборок, оставшихся в очереди. Изменения агентов откатываются через
`AgentStateExtension` либо явную регистрацию `AgentSteps.registerAgentStateRestore`.
`@ResourceLock("teamcity-agents")` координирует тесты, работающие с общими агентами. Это блокировка общего ресурса;
успешный прогон другого кейса не является предусловием теста.

Реализация: [TestDataStorage](../../src/main/java/common/storage/TestDataStorage.java),
[TestDataCleanupExtension](../../src/main/java/common/extensions/TestDataCleanupExtension.java),
[BuildQueueSteps](../../src/main/java/teamcity/api/requests/steps/BuildQueueSteps.java).

## Подключение API Coverage

В `RequestSpecs` установлен фильтр `SwaggerCoverageRestAssured`, который записывает обращения REST Assured.
`ApiCoverageListener` зарегистрирован через JUnit ServiceLoader: перед API-прогоном очищает raw output,
после выполнения API-тестов вызывает `ApiCoverageReport`. При UI-only запуске listener HTML не генерирует.

Источники расчёта и ограничения — в [документации Swagger](../../swagger/README.md), пути результатов —
в [README](README.md#результаты).
