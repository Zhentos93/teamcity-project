# Архитектура UI-автотестов TeamCity

Документ описывает устройство UI-слоя и взаимодействие с API-подготовкой. Состав кейсов, приоритеты и предусловия —
в [карте покрытия](ui-coverage.md); настройки, команды и пути результатов — в [README](README.md).

## От сценария до интерфейса

```mermaid
flowchart TD
    tests["UI-тесты JUnit<br/>Действия и проверки"]
    base["BaseUITest / BaseApiTest<br/>Браузер, SoftAssertions и очистка"]
    pages["pages<br/>Навигация, локаторы и ожидания"]
    components["components / elements<br/>Шапка, строки таблиц и диалоги"]
    fixtures["support / extensions<br/>Предусловия и авторизация"]
    api["API-шаги<br/>Подготовка, ожидание и очистка"]
    storage["common.storage<br/>Реестр очистки текущего теста"]
    browser["Selenide / WebDriver<br/>Локальный Chrome или Selenoid"]
    server["TeamCity<br/>UI и REST API"]
    tests -.->|наследуют| base
    tests -->|действия| pages
    pages -->|переиспользуют| components
    pages --> browser
    components --> browser
    browser -->|пользовательский интерфейс| server
    tests -->|предусловия| fixtures
    fixtures --> api
    api -->|регистрируют очистку| storage
    base -->|запускает очистку| storage
    storage -->|удаление и откат| api
    api -->|REST API| server
```

В тестах вызываются цепочки действий Page Object и проверки результата. Локаторы находятся в страницах, компонентах и
элементах. API создаёт технические предусловия и очищает данные. Создание сущности через UI сохраняется в сценарии,
когда это проверяемое действие.

В текущем наборе есть дополнительные независимые API-проверки сохранённых данных после UI-действий. Фактические проверки
каждого кейса перечислены в карте покрытия.

`ProjectAndVcsRootUiTest` использует единые fluent-цепочки `ProjectCreationScenario`. Объект сценария хранит ID и
входные данные одного запуска и вызывает Page Object и API-шаги. В Allure сценарий отдельно отмечает проверки
полученных данных и содержимого JAR. Вызовы UI и API выполняются без дополнительной обёртки сценария.
Проверки через GET явно выделены в цепочках. Для обоих проектов проверяется родитель `_Root`, для импортированной
конфигурации дополнительно сравниваются её ID и имя. Ожидания Maven-фикстуры остаются именованными константами теста.

## Пакеты и ответственность

Пути указаны относительно `src/main/java`.

| Пакет                                               | Назначение                                                                               |
|-----------------------------------------------------|------------------------------------------------------------------------------------------|
| `teamcity/ui/pages`                                 | Страницы, формы, переходы и ожидания пользовательского результата                        |
| `teamcity/ui/scenarios`                             | Последовательность UI-действий и API-проверок с данными отдельного запуска               |
| `teamcity/ui/components`                            | Повторно используемые части интерфейса TeamCity, например `Header`                       |
| `teamcity/ui/elements`                              | Строки таблиц, параметры и диалоги: `BuildStepRow`, `AgentRow`, `TriggerDialog` и другие |
| `teamcity/ui/support`                               | Фикстуры агентов и сборок, UI-статусы, скачивание файлов через браузерную сессию         |
| `teamcity/ui/annotations`, `teamcity/ui/extensions` | UI-данные проекта и готовность build-агента без создания проекта через API               |
| `common/annotations`, `common/extensions`           | Подготовка сущностей через JUnit и служебный вход в браузер                              |
| `common/storage`                                    | Реестр очистки и отката изменений                                                        |
| `teamcity/api/requests/steps`                       | API-операции подготовки, ожидания и удаления сущностей                                   |

Основные точки входа: [BaseUITest](../../src/test/java/teamcity/ui/BaseUITest.java),
[BasePage](../../src/main/java/teamcity/ui/pages/BasePage.java),
[Header](../../src/main/java/teamcity/ui/components/Header.java),
[BuildFixtureFactory](../../src/main/java/teamcity/ui/support/BuildFixtureFactory.java).

## Авторизация и жизненный цикл

`BaseUITest` наследует SoftAssertions и расширение очистки из `BaseApiTest`. Его `@BeforeAll` настраивает Selenide через
`Config`, а `@AfterEach` закрывает WebDriver текущего теста.

В наборе используются три способа входа:

- Через форму `LoginPage`: тест вводит логин и пароль и проверяет результат входа.
- Через `@AdminSession`: подключённый в `BaseUITest` `AdminSessionExtension` открывает сайт, получает API-сессию
  системного администратора и добавляет её cookie в браузер. Без метки расширение не выполняет вход.
- Через `@WithUser(login = true)`: расширение создаёт отдельного пользователя и передаёт его API-сессию браузеру. По
  умолчанию `login = false`: API-тесты и тесты формы входа не открывают браузер автоматически.

`BrowserSession.login()` используется обоими расширениями входа: сначала открывает домен TeamCity, затем получает сессию
и добавляет cookie. `LoginPage` отвечает только за действия с формой входа.

`@WithProject` и `@WithBuildType` готовят сущности через API. Когда создание проекта или конфигурации входит в цель
UI-кейса, оно выполняется в методе теста. Роли и способы подготовки для каждого сценария указаны в карте покрытия.

Реализация: [AdminSessionExtension](../../src/main/java/common/extensions/AdminSessionExtension.java),
[UserExtension](../../src/main/java/common/extensions/UserExtension.java),
[LoginPage](../../src/main/java/teamcity/ui/pages/LoginPage.java).

## Фикстуры, ожидания и артефакты

`BuildFixtureFactory` использует общие API-шаги для создания конфигурации с Command Line step или завершённой сборки.
Импортированную через UI конфигурацию настраивает отдельный `MavenBuildPreparation`: сохраняет ID обнаруженного
Maven-шага, задаёт goals и artifact rules, добавляет требование имени агента, ожидает совместимости и регистрирует
остановку незавершённых сборок до Run. Запросы подготовки выполняются от имени проектного администратора.

`@WithUiProjectData` передаёт `CreateProjectRequest` и регистрирует удаление по уникальному имени до отправки UI-формы.
Проект через API не создаётся. `@WithReadyBuildAgent` передаёт готовый `AgentResponse` только в UI-PRJ-02; отсутствие
настройки или готового агента считается ошибкой подготовки. UI-PRJ-01 не зависит от build-агента.

`AgentUiFixture` регистрирует откат и подготавливает нужное состояние существующего агента.
`CompletedBuildFixture` передаёт идентификаторы проекта, конфигурации и завершённой сборки.

UI-ожидания реализованы средствами Selenide. Долгие сборки ожидаются через API с ограниченным timeout, затем проверяется
отображение результата. В UI-PRJ-02 ожидается конкретный build ID, полученный со страницы результатов. Оба публичных
ожидания `BuildSteps` используют общий polling с `Supplier<BuildResponse>`; таймаут сообщает последнее состояние, ошибки
API не скрываются, прерывание потока сохраняется. Общие UI-таймауты находятся в `UiTimeouts`.
`BuildLogPage.awaitOutput()` ищет точную строку лога, `awaitOutputContaining()` — строку с заданным фрагментом.

`BrowserFileDownloader` скачивает файл по ссылке из UI. Для локального браузера используется скачивание Selenide; для
удалённого — HTTP-запрос только с сессионной cookie `TCSESSIONID`. До запроса проверяются схема, хост и эффективный порт
исходной ссылки относительно UI и итогового адреса относительно API-адреса TeamCity. Перенаправления не выполняются.
Копия артефакта для проверки сохраняется в `@TempDir`. `JarAssertions.assertContainsTextEntry()` проверяет наличие JAR,
записи внутри и точное содержимое UTF-8. Ожидаемые данные артефакта находятся только в
[контракте Maven-проекта](ui-coverage.md#контракт-maven-проекта-для-ui-prj-02).

Реализация: [AgentUiFixture](../../src/main/java/teamcity/ui/support/AgentUiFixture.java),
[BuildLogPage](../../src/main/java/teamcity/ui/pages/BuildLogPage.java),
[BrowserFileDownloader](../../src/main/java/teamcity/ui/support/BrowserFileDownloader.java),
[JarAssertions](../../src/main/java/common/assertions/JarAssertions.java).

## Очистка и общие ресурсы

Очистка данных выполняется через `TestDataStorage` и `TestDataCleanupExtension`, унаследованное от `BaseApiTest`. Общий
механизм `ThreadLocal`, обратный порядок действий и обработка ошибок описаны в
[архитектуре API-тестов](../api/test-architecture.md#изоляция-очистка-и-общие-ресурсы).

В UI-PRJ до отправки формы регистрируется поиск и удаление проекта по уникальному имени. До Run регистрируется остановка
сборок этой конфигурации. Это позволяет выполнить очистку и при сбое навигации после успешного UI-действия. После сборок
и проекта удаляется временный пользователь.

`@ResourceLock("teamcity-agents")` координирует изменение состояния агентов и выполнение сборок. Отдельные классы также
задают `ExecutionMode.SAME_THREAD`. Список затронутых сценариев находится в
[карте покрытия](ui-coverage.md#общие-ресурсы).
