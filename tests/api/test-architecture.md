# Архитектура API-автотестов TeamCity

Схема для ревью Java-тестов. В `src/test/java/teamcity/api` пять классов сценариев с 40 идентификаторами `@Story`. `@ParameterizedTest` в `USR-14` и `USR-15` разворачивает один идентификатор в несколько запусков. [Карта приоритетов и зависимостей P0](p0-api-coverage.md). [Схема компонентов](assets/api-test-architecture.png).

## От сценария до REST API

```mermaid
flowchart TD
    tests["Тесты JUnit в src/test/java<br/>Предусловия, действия и проверки"]
    base["BaseApiTest<br/>AssertJ SoftAssertions и очистка после теста"]
    steps["steps<br/>Операции с проектами, VCS, сборками, пользователями и агентами"]
    data["RandomModelGenerator и models<br/>Тестовые данные и JSON-модели"]
    requests["requests<br/>CrudRequester и GetAllRequester<br/>Типизированные обёртки Validated…"]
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

В классе теста видны сценарий и проверки полей. В `*Steps` собраны операции, которые переиспользуют разные сценарии. `Endpoint` задаёт путь и модели, `RequestSpecs` — параметры запроса, `ResponseSpecs` — ожидаемый статус и, где требуется, тип ответа. Типизированные реквестеры преобразуют JSON в Java-модель. [BaseApiTest](../../src/test/java/teamcity/api/BaseApiTest.java), [Endpoint](../../src/main/java/teamcity/api/requests/skeleton/Endpoint.java), [ResponseSpecs](../../src/main/java/teamcity/api/specs/ResponseSpecs.java)

## Карта реализованных сценариев

| Класс и владелец | Кейсы | Основные классы шагов |
|---|---|---|
| [ProjectAndVcsRootTest](../../src/test/java/teamcity/api/ProjectAndVcsRootTest.java) · Евгений | `PRJ-01`, `PRJ-02`, `PRJ-06`, `PRJ-19`, `PRJ-20` | `ProjectSteps`, `VcsRootSteps`, `BuildTypeSteps` |
| [BuildConfigurationTest](../../src/test/java/teamcity/api/BuildConfigurationTest.java) · Валерия | `BT-01`, `BT-08` | `ProjectSteps`, `BuildTypeSteps` |
| [BuildsAndQueueTest](../../src/test/java/teamcity/api/BuildsAndQueueTest.java) · Мария | `BLD-01`, `BLD-02`, `BLD-03`, `BLD-04`, `BLD-05`, `BLD-08` | `BuildScenarioSteps`, `BuildTypeSteps`, `BuildQueueSteps`, `BuildSteps`, `AgentSteps` |
| [UserAndAccessTest](../../src/test/java/teamcity/api/UserAndAccessTest.java) · Виктория | `USR-01`, `USR-02a`, `USR-02b`, `USR-02c`, `USR-03`, `USR-04`, `USR-07`, `USR-08`, `USR-09`, `USR-11`, `USR-12`, `USR-13`, `USR-14`, `USR-15`, `USR-16` | `AdminSteps`, `UserSteps`, `ProjectSteps`, `BuildTypeSteps` |
| [AgentAndServerTest](../../src/test/java/teamcity/api/AgentAndServerTest.java) · Хава | `AGT-01`–`AGT-12` | `AgentSteps`, `AgentPoolSteps`, `ServerSteps`. `AGT-04` также использует шаги сборки и очереди. |

Предусловия сценариев создаются через общие шаги и, где это предусмотрено, расширения JUnit. Например, `PRJ-20` создаёт проект, VCS root и конфигурацию сборки. `BuildTypeSteps.createBuildConfiguration()` также используется в `BT-01`. [ProjectAndVcsRootTest](../../src/test/java/teamcity/api/ProjectAndVcsRootTest.java), [BuildTypeSteps](../../src/main/java/teamcity/api/steps/BuildTypeSteps.java)

## Жизненный цикл на примере PRJ-20

```mermaid
sequenceDiagram
    participant T as JUnit / PRJ-20
    participant S as API-шаги
    participant A as TeamCity REST API
    participant C as TestDataStorage

    Note over T,A: Подготовка от системного администратора
    T->>S: @BeforeEach создаёт тестового пользователя
    S->>A: POST /users
    S->>C: Зарегистрировать удаление пользователя
    S->>A: Назначить PROJECT_ADMIN на _Root

    Note over T,A: Запросы сценария от проектного администратора
    T->>S: Создать проект, VCS root и конфигурацию
    S->>A: POST /projects
    S->>C: Зарегистрировать удаление проекта
    S->>A: POST /vcs-roots
    S->>C: Зарегистрировать удаление VCS root
    S->>A: POST /projects/{projectLocator}/buildTypes
    S->>C: Зарегистрировать удаление конфигурации
    T->>S: Подключить VCS root и прочитать список подключений
    S->>A: POST и GET /buildTypes/{btLocator}/vcs-root-entries
    A-->>T: ID VCS root в ответе POST и списке GET

    Note over T,A: AfterEachCallback от системного администратора
    T->>C: TestDataCleanupExtension вызывает clean()
    C->>A: DELETE конфигурации, VCS root, проекта и пользователя
```

`PRJ-19` проверяет создание VCS root и читает его по ID, чтобы сравнить сохранённые проект-владелец, URL и ветку. `PRJ-20` проверяет сохранённую связь с конфигурацией. Оба сценария заканчиваются на проверке REST API и выполняются без build-агента. [Тесты PRJ](../../src/test/java/teamcity/api/ProjectAndVcsRootTest.java), [VcsRootSteps](../../src/main/java/teamcity/api/steps/VcsRootSteps.java)

`TestDataStorage` выполняет зарегистрированные действия в обратном порядке. Для удаления уже отсутствующей сущности cleanup принимает `404`. `BuildQueueSteps` регистрирует отдельное действие для отмены сборки, которая к моменту очистки ещё находится в очереди. [TestDataStorage](../../src/main/java/teamcity/api/storage/TestDataStorage.java), [BuildQueueSteps](../../src/main/java/teamcity/api/steps/BuildQueueSteps.java)

## Что нужно для запуска

| Сценарии | Что требуется от стенда |
|---|---|
| `ProjectAndVcsRootTest` | Работающий TeamCity. `PRJ-19` и `PRJ-20` читают URL и ветку из `teamcity.test.git.url` и `teamcity.test.git.branch`. |
| `BLD-01`, `BLD-04`, `BLD-05`, `BLD-08` | TeamCity для проверки очереди. В сценариях с валидной конфигурацией требование к несуществующему агенту удерживает сборку в очереди. |
| `BLD-02`, `BLD-03` | Подключённый build-агент, указанный в `agent.build.name`. Перед тестом агент приводится в готовое состояние, после теста исходное состояние восстанавливается. |
| `AgentAndServerTest` | Агент `agent.name` нужен сценариям, которые проверяют или меняют его состояние. `AGT-01` и `AGT-04` дополнительно обращаются к build-агенту из `agent.build.name`. Восстановление состояния регистрируется для соответствующих сценариев. |
| `USR-15`, `USR-16` | Проектные права на сервере, соответствующие предпосылкам теста. Дополнительные права через группы могут изменить ожидаемый HTTP-ответ. |

Шаблон настроек лежит в `src/main/resources/config.properties.example`. При запуске `Config` читает локальный `config.properties`. Один класс можно запустить командой `mvn -Dtest=ProjectAndVcsRootTest test`. [Шаблон конфигурации](../../src/main/resources/config.properties.example), [Config](../../src/main/java/teamcity/api/configs/Config.java)
