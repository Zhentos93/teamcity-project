# TeamCity Client Path API — Swagger и Postman

Набор подготовлен для ручного исследования REST API и дальнейшей реализации API-автотестов основного клиентского пути:

```text
готовый TeamCity
  → проект и существующий Git-репозиторий
  → Maven build configuration
  → ручной запуск и VCS trigger
  → очередь и совместимый агент
  → SUCCESS/FAILURE
  → JUnit-результаты, диагностика и артефакты
```

Установка сервера и агента, производительность и полный административный API в этот набор не входят.

## Что находится в каталоге

| Файл                                                     |               Запросов | Назначение                                                                         |
|----------------------------------------------------------|-----------------------:|------------------------------------------------------------------------------------|
| `teamcity-client-path.swagger.json`                      | 47 уникальных операций | Сокращённый Swagger 2.0 для клиентского пути                                       |
| `postman/01-projects-vcs.postman_collection.json`        |                      7 | Проект и Git VCS root                                                              |
| `postman/02-build-configuration.postman_collection.json` |                     12 | Maven step и его параметры, artifact paths, VCS root, trigger и agent requirements |
| `postman/03-builds-results.postman_collection.json`      |                      9 | Запуск, очередь, результат, тесты, ошибки и артефакты                              |
| `postman/04-agents.postman_collection.json`              |                      8 | Готовность и совместимость build agent                                             |
| `postman/05-users-roles.postman_collection.json`         |                      8 | Служебная подготовка пользователей и ролей                                         |
| `postman/06-server-health.postman_collection.json`       |                      3 | Версия и состояние стенда                                                          |
| `postman/07-access-control.postman_collection.json`      |                      6 | Репрезентативные проверки `200`, `401` и `403`                                     |
| `postman/teamcity-local.postman_environment.json`        |                      — | Несекретные URL, ID и тестовые данные                                              |

Итого: **7 коллекций, 53 запроса и 47 уникальных TeamCity API-операций**. Повторяющиеся операции в коллекции `07` нужны
для проверки другого уровня доступа.

Swagger и Postman содержат одинаковые **47 операций**, включая две операции `PUT`
для настройки параметров build step и настроек build configuration. Обе находятся в коллекции `02`, принимают и
возвращают `text/plain`:

- `/app/rest/buildTypes/{btLocator}/steps/{stepId}/parameters/{parameterName}` — например, `parameterName=goals`, тело
  `clean package`;
- `/app/rest/buildTypes/{btLocator}/settings/{field}` — например, `field=artifactRules`, тело `target/fixture.jar`.

Первая операция взята из исходного Swagger, вторая добавлена по
[документации JetBrains](https://support.jetbrains.com/hc/en-us/articles/40053611640722-Modifying-artifact-paths-of-build-configuration-using-REST-API).
Ссылки на источники также указаны в `externalDocs` соответствующих операций. Исходный `swagger/swagger.json` сохранён
без изменений.

## Персоны и токены

Это тестовые персоны, а не новые названия встроенных ролей TeamCity:

| Маркер      | Кто выполняет запрос                                                  | Для чего используется                                                                       |
|-------------|-----------------------------------------------------------------------|---------------------------------------------------------------------------------------------|
| `[ADMIN]`   | System Administrator                                                  | Подготовка пользователей, ролей и состояния агента; токен берётся из `{{systemAdminToken}}` |
| `[CLIENT]`  | Обычный пользователь с ролью Project Administrator в тестовом проекте | Основной клиентский путь; токен берётся из `{{clientToken}}`                                |
| `[VIEWER]`  | Пользователь с ролью Project Viewer                                   | Чтение результатов и негативные проверки прав; токен берётся из `{{viewerToken}}`           |
| `[NO_AUTH]` | Запрос без авторизации                                                | Проверка `401 Unauthorized`                                                                 |

У каждого авторизованного запроса собственная настройка **Authorization → Bearer Token**. Вместо секрета указан один из
placeholders:

- `{{systemAdminToken}}` — для всех `[ADMIN]`-запросов;
- `{{clientToken}}` — для всех `[CLIENT]`-запросов;
- `{{viewerToken}}` — для всех `[VIEWER]`-запросов.

Каждый токен один раз записывается в соответствующую секретную переменную окружения. Старой общей переменной
`teamcityToken` в окружении больше нет, поэтому запрос нельзя случайно выполнить от имени другой роли путём переключения
одного общего значения.

Во всех запросах включена настройка **Disable cookie jar**. Postman не отправляет сохранённую браузерную cookie
TeamCity, поэтому авторизация выполняется только через Bearer Token и изменяющие запросы не блокируются CSRF-проверкой
из-за смешивания двух способов входа.

> Не экспортируйте окружение с заполненными токенами в общую папку и не коммитьте его. В репозитории значения
> `systemAdminToken`, `clientToken` и `viewerToken` должны оставаться пустыми.

## Приоритеты в названиях запросов

| Маркер      | Значение                                                 |
|-------------|----------------------------------------------------------|
| `[P0]`      | Критический клиентский путь и обязательный Smoke         |
| `[P1]`      | Важная регрессия после стабилизации P0                   |
| `[SETUP]`   | Подготовка стенда, а не проверка основной бизнес-функции |
| `[CLEANUP]` | Удаление созданных тестовых данных                       |

Пример: `[P0][CLIENT] Создать проект`.

## Формат request body

Запросы с JSON-телом настроены как:

```text
Body → raw → JSON
Content-Type: application/json
```

Два PUT-запроса изменения параметра шага и настройки конфигурации используют `Body → raw → Text`,
`Content-Type: text/plain` и `Accept: text/plain`. Тело передаётся без JSON-кавычек:
`clean package` для `{parameterName}=goals` и `target/fixture.jar` для `{field}=artifactRules`.
`{stepId}` заменяется на ID существующего Maven-шага из ответа запроса получения build steps.

В примерах body оставлены поля или текст, необходимые выбранному сценарию:

| Операция                     | Поля сценария                                 |
|------------------------------|-----------------------------------------------|
| Создание проекта             | `name`                                        |
| Создание Git VCS root        | `name`, `vcsName`, `project`, URL репозитория |
| Создание build configuration | `name`                                        |
| Добавление Maven step        | `type=Maven2`, `goals=clean test`             |
| Изменение целей Maven step   | raw Text: `clean package`                     |
| Настройка публикации JAR     | raw Text: `target/fixture.jar`                |
| Подключение VCS root         | `vcs-root.locator`                            |
| Добавление VCS trigger       | `type=vcsTrigger`                             |
| Запуск build                 | идентификатор build configuration             |
| Авторизация/включение агента | `status=true`                                 |
| Создание пользователя        | `username`                                    |

Optional query-параметры и необязательные DTO-поля не добавлены.

GET, DELETE и операции POST без тела по контракту остаются с `Body → none`. Добавлять им пустой raw JSON `{}` не нужно:
это не часть запроса и может исказить проверку API.

## Что проверяют Postman Scripts

У каждого запроса проверяется ожидаемый HTTP status. Остальные проверки зависят от операции:

- `Content-Type` для JSON-ответов;
- `Content-Type: text/plain` и точное совпадение сохранённого значения с отправленным для двух PUT-запросов настройки
  сборки;
- наличие ключевых полей компактного контракта;
- имя созданного проекта;
- признаки готовности агента: `connected`, `authorized`, `enabled`;
- непустое содержимое скачанного артефакта.

Коллекции являются рабочими шаблонами запросов и smoke-проверок. Реализованные Java-сценарии, их позитивные и
негативные проверки перечислены в [карте API-покрытия](../../tests/api/api-coverage.md). Наличие операции в Postman
само по себе не означает, что все её варианты из тест-плана уже автоматизированы.

## Импорт в Postman

1. Импортируйте `postman/teamcity-local.postman_environment.json`.
2. Импортируйте все семь файлов `*.postman_collection.json`.
3. Если Postman обнаружит предыдущую версию с тем же ID, выберите **Replace**. Иначе удалите старые копии, чтобы запросы
   не дублировались.
4. Выберите окружение **TeamCity Local**.
5. Заполните `gitRepositoryUrl` и при необходимости скорректируйте `projectName`, `vcsRootName`, `buildTypeName`,
   `username` и другие тестовые значения.
6. Один раз заполните секретные переменные `systemAdminToken`, `clientToken` и `viewerToken` в окружении. Запросы
   автоматически выберут токен своей персоны.

После создания сущности скопируйте её фактический `id` из ответа и вручную замените соответствующий Swagger placeholder
в следующем URL. Например, `{agentLocator}` заменяется целиком на `id:1`.

## Рекомендуемый порядок работы

Порядок ниже описывает ручное выполнение запросов с подстановкой фактических ID. Запросы `[CLEANUP]` выполняются
в конце, даже если в самой коллекции они расположены рядом с запросами создания сущностей.

1. `06 — Server Health` — убедиться, что REST API доступен.
2. `05 — Users and Roles` — один раз подготовить обычного пользователя и Viewer под токеном администратора.
3. `04 — Agents` — проверить готовность агента; авторизация и включение относятся к `[SETUP][ADMIN]`.
4. `01 — Projects and VCS` — создать проект и VCS root.
5. `02 — Build Configuration` — создать Maven-конфигурацию и подключить VCS. Для проверки JAR выполнить PUT целей
   `clean package` и PUT настройки `artifactRules=target/fixture.jar`; VCS trigger относится к P1.
6. `03 — Builds and Results` — запустить build и проверить очередь, результат, JUnit и артефакты.
7. `07 — Access Control` — выполнить минимальные проверки разных уровней доступа.
8. Выполнить `[CLEANUP]` в обратном порядке зависимостей: build configuration → VCS root → project.

После служебной подготовки `[SETUP]` первый основной проход выполняется по P0. P1 выполняется после успешного
прохождения основного пути; `[CLEANUP]` завершает проход.

## Переменные окружения

Окружение содержит только общие настройки и повторно используемые значения request body:

- `baseUrl` — `http://localhost:8111`;
- `systemAdminToken` — access token системного администратора; значение заполняется локально и не хранится в
  репозитории;
- `clientToken` — access token пользователя с ролью Project Administrator;
- `viewerToken` — access token пользователя с ролью Project Viewer;
- `gitRepositoryUrl` — тестовый Java + Maven репозиторий;
- `projectName`, `vcsRootName`, `buildTypeName`, `username` — тестовые значения JSON body;
- `forbiddenProjectName`, `forbiddenUsername` — данные негативных проверок.

Swagger path-параметры намеренно не хранятся в окружении. В Postman URL остаются исходные имена из контракта:
`{projectLocator}`, `{vcsRootLocator}`, `{btLocator}`, `{stepId}`, `{parameterName}`, `{field}`, `{queuedBuildLocator}`,
`{buildLocator}`, `{agentLocator}`, `{userLocator}`, `{roleId}`, `{scope}` и `{path}`.

Перед отправкой запроса каждый placeholder заменяется вручную целиком. Фигурные скобки в отправляемом URL оставаться не
должны.

`projectName`, `vcsRootName`, `buildTypeName`, `username` и `gitRepositoryUrl` являются тестовыми значениями JSON-полей,
а не переименованными Swagger path/query-параметрами.

### Примеры замены path-параметров

| Swagger placeholder    | Пример значения в готовом URL                  |
|------------------------|------------------------------------------------|
| `{projectLocator}`     | `id:TcEvaluationProject`                       |
| `{vcsRootLocator}`     | `id:TcEvaluationProject_EvaluationGit`         |
| `{btLocator}`          | `id:TcEvaluationProject_MavenBuild`            |
| `{stepId}`             | `RUNNER_1` — фактический ID существующего шага |
| `{parameterName}`      | `goals`                                        |
| `{field}`              | `artifactRules`                                |
| `{queuedBuildLocator}` | `id:100`                                       |
| `{buildLocator}`       | `id:100`                                       |
| `{agentLocator}`       | `id:1`                                         |
| `{userLocator}`        | `username:tc_evaluation_user`                  |
| `{roleId}`             | `PROJECT_ADMIN` или `PROJECT_VIEWER`           |
| `{scope}`              | `p:TcEvaluationProject`                        |
| `{path}`               | `/artifact.txt`                                |

Пример:

```text
до:    {{baseUrl}}/app/rest/agents/{agentLocator}/authorizedInfo
после: {{baseUrl}}/app/rest/agents/id:1/authorizedInfo
```

В raw JSON некоторых запросов также оставлены понятные locator-примеры. После получения реальных ID проверьте и при
необходимости замените:

- `project.locator` при создании VCS root;
- `vcs-root.locator` при подключении VCS root к build configuration;
- `buildType.locator` при запуске build.

### Что проверить перед первым запуском

| Переменная                                  | Что сделать                                                                        |
|---------------------------------------------|------------------------------------------------------------------------------------|
| `baseUrl`                                   | Оставить `http://localhost:8111`, если TeamCity доступен по этому адресу           |
| `systemAdminToken`                          | Один раз вставить значение admin access token без префикса `Bearer`                |
| `clientToken`                               | Вставить access token подготовленного Project Administrator без префикса `Bearer` |
| `viewerToken`                               | Вставить access token подготовленного Project Viewer без префикса `Bearer`        |
| `gitRepositoryUrl`                          | Обязательно указать URL доступного тестового Java + Maven репозитория              |
| `forbiddenProjectName`, `forbiddenUsername` | Не использовать для обычных данных: они предназначены для негативных проверок прав |

Чтобы проверка артефакта прошла, build configuration должна публиковать файл, который вы вручную подставите вместо
`{path}`. Maven сам по себе создаёт файлы в `target`, но TeamCity не покажет их как артефакты без настроенных artifact
paths.

### Пользователи и роли

Переменная `username` предназначена для тела запроса создания пользователя. При назначении роли вручную замените
`{userLocator}`, `{roleId}` и `{scope}` в URL. Для подготовки Viewer повторите запрос с другим `username` и значением
`PROJECT_VIEWER` вместо `{roleId}` либо создайте обоих пользователей через UI.

Токены всех трёх базовых персон хранятся только локально в секретных переменных окружения. Коллекции содержат ссылки
`{{systemAdminToken}}`, `{{clientToken}}` и `{{viewerToken}}`, но не реальные секреты.

Запрос `[P0][CLIENT] Создать проект` выполняется только при наличии у владельца client-токена права создавать проект в
выбранной области. Для создания проекта непосредственно в Root Project пользователь должен иметь соответствующие
проектные права в Root scope. Иначе ожидаемым фактическим результатом будет `403 Forbidden`, даже если токен
действителен.

### Повторный прогон

В окружении используются стабильные имена и начальные ID. Если объекты предыдущего прогона не удалены, create-запросы
могут завершиться ошибкой из-за дубликатов или продолжить работу со старыми данными. Перед повторным прогоном выполните
запросы `[CLEANUP]` в обратном порядке зависимостей либо задайте новые `projectName`, `vcsRootName` и `buildTypeName`.

## Ограничения

- Исходная полная спецификация описывает TeamCity REST API **2026.1**, локальный стенд использует TeamCity **2026.2.2**.
- Компактный Swagger содержит только поля, нужные выбранному сценарию. Полные DTO находятся в исходном Swagger.
- Реальные тела ответов и точные статусы нужно подтвердить фактическими запросами к локальному стенду.
- Результаты `401/403` зависят от настроек Authentication и реально назначенных ролей. Если локальный стенд отвечает
  иначе, сначала проверьте владельца токена и его effective permissions.
- Создание VCS root ещё не доказывает доступность репозитория: интеграционная проверка завершается только после
  обнаружения изменений и запуска build.

## Что исключено

- установка и обновление TeamCity Server и build agent;
- настоящая покупка и активация лицензии;
- Versioned Settings и Kotlin DSL;
- Build Chain, snapshot- и artifact-зависимости;
- agent pools CRUD;
- теги, комментарии и pin build;
- backup, cleanup, плагины, cloud agents;
- нагрузочные и административные операции вне клиентского пути.

## Повторная генерация

Из корня проекта:

```bash
node swagger/generate-client-path-postman.mjs
```

Генератор перезаписывает сокращённый Swagger, окружение и коллекции. Реальные токены в генератор не добавляются.
