# UI tests

UI-тесты пользовательских действий и сквозных сценариев находятся в
[`src/test/java/teamcity/ui`](../../src/test/java/teamcity/ui).

## Документация

- [Карта покрытия UI](ui-coverage.md) — реализованные кейсы P0/P1/P2, статистика, проверки, роли и предусловия.
- [Архитектура UI-тестов](test-architecture.md) — Page Object, компоненты, API-фикстуры, авторизация и очистка.
- [Общий тест-план](../../docs/test-plans/TeamCity_Test_Plan_RU_Vika.docx) — исходные требования к API- и UI-сценариям.

## Подготовка к запуску

Нужны JDK 21, Maven, работающий TeamCity и служебный доступ системного администратора для подготовки и очистки данных.
Интерфейс отдаёт TeamCity; контейнер NBank и отдельный frontend через npm для этого набора не требуются. По умолчанию
браузер запускается в локальном Chrome; удалённый запуск через Selenoid необязателен.

Создайте локальный `src/main/resources/config.properties` по
[`config.properties.example`](../../src/main/resources/config.properties.example). Настройки можно переопределять через
переменные окружения или параметры `-D`:

- `teamcity.baseUrl`, `admin.username`, `admin.password` — адрес REST API и служебный доступ;
- `agent.name` — агент для сценариев изменения его состояния;
- `agent.build.name` — агент для сборок и проверки подключения;
- `teamcity.test.git.url`, `teamcity.test.git.branch` — репозиторий для сквозной сборки; значения общие с API-тестами и
  приведены в [общей конфигурации](../api/README.md#подготовка-к-запуску);
- `browser`, `browser.headless`, `browser.size`, `ui.timeout` — настройки браузера и ожиданий;
- `browser.remote`, `teamcity.uiBaseUrl`, `browser.vnc` — настройки удалённого запуска.

`teamcity.baseUrl` — адрес для API-запросов с компьютера, обычно `http://localhost:8111`.
`teamcity.uiBaseUrl` — адрес сервера, доступный браузеру; по умолчанию совпадает с `teamcity.baseUrl`. Для локального
Chrome оставьте `browser.remote` пустым и не задавайте Docker-адрес UI. При переключении с Selenoid уберите удалённые
настройки из локального конфига и параметров запуска.

Требования к агентам, репозиторию и инструментам конкретных сценариев перечислены в
[карте покрытия](ui-coverage.md#предусловия-и-доступ).

После слияния изменений обновите существующий локальный `config.properties`: он игнорируется Git и сам не обновится. Для
API PRJ-19/20 и UI-PRJ-02 нужны `teamcity.test.git.url=https://github.com/Zhentos93/teamcity-build-fixture.git`
и `teamcity.test.git.branch=refs/heads/main`. Локальные пароли и остальные настройки сохраняйте.

## Запуск

Команды выполняются из корня проекта.

Весь UI-набор:

```bash
mvn '-Dtest=teamcity.ui.*UiTest' test
```

Отдельные приоритеты:

```bash
mvn '-Dtest=teamcity.ui.*UiTest' -Dgroups=P0 test
mvn '-Dtest=teamcity.ui.*UiTest' -Dgroups=P1 test
mvn '-Dtest=teamcity.ui.*UiTest' -Dgroups=P2 test
```

Один класс в локальном Chrome с сохранением диагностики Selenide в указанном каталоге:

```bash
mvn -Dtest=ProjectAndVcsRootUiTest -Dselenide.reportsFolder=test-results/ui test
```

Дополнительный вариант через Selenoid в Docker Desktop на macOS:

```bash
mvn '-Dtest=teamcity.ui.*UiTest' \
  -Dbrowser.remote=http://localhost:4444/wd/hub \
  -Dteamcity.uiBaseUrl=http://host.docker.internal:8111 \
  -Dbrowser.vnc=true \
  -Dselenide.reportsFolder=test-results/ui \
  test
```

Для запуска одного класса через Selenoid замените значение `-Dtest` его именем. Параметры `-D` можно указать в VM
options конфигурации JUnit в IntelliJ IDEA.

### Если Chrome долго не открывается

До открытия браузера Selenium Manager может обращаться в интернет для подбора ChromeDriver. Его сетевой таймаут по
умолчанию — 300 секунд
([документация Selenium](https://www.selenium.dev/documentation/selenium_manager/#configuration)). Если подходящий
драйвер уже установлен, задайте его абсолютный путь в локальном `config.properties`:

```properties
webdriver.chrome.driver=/absolute/path/to/chromedriver
```

`BaseUITest` передаёт этот необязательный параметр Selenium только при локальном запуске. В этом случае используется
указанный файл без сетевого подбора драйвера. Версия ChromeDriver должна соответствовать установленному Chrome; после
обновления Chrome проверьте совместимость. Путь зависит от компьютера, поэтому в `config.properties.example` оставлен
только образец. Параметр также можно передать как `-Dwebdriver.chrome.driver=...` или `WEBDRIVER_CHROME_DRIVER`. Для
запуска через Selenoid он не нужен.

## Параллельность

В [`junit-platform.properties`](../../src/main/resources/junit-platform.properties) установлены
`fixed.parallelism=6` и `fixed.max-pool-size=6`: общий пул JUnit ограничен шестью рабочими потоками. Это допускает до
шести одновременных браузерных сессий на один запуск; блокировки ресурсов и подготовка могут уменьшать фактическое число
браузеров. Механизм блокировок описан в
[архитектуре](test-architecture.md#очистка-и-общие-ресурсы), привязка к кейсам — в карте покрытия.

Для удалённого прогона с шестью браузерами настройте соответствующий лимит Selenoid `-limit 6`;
см. [инфраструктурную инструкцию](../../infra/README.md#параллельный-запуск-до-6-браузеров).

## Результаты

- Результаты Maven Surefire: `target/surefire-reports`.
- Исходные результаты Allure: `target/allure-results` согласно
  [`allure.properties`](../../src/test/resources/allure.properties). Использование Allure в классах различается;
  публикация HTML описана в [плане TestOps](../../docs/testops-plan.md).
- Для сохранения screenshot и DOM при падении в `test-results/ui` передайте
  `-Dselenide.reportsFolder=test-results/ui`, как в примерах выше.

Состав реализованных кейсов не подтверждает успех конкретного прогона: его результат смотрите в JUnit/Surefire.

API-подготовка UI использует `RequestSpecs` с фильтром Swagger Coverage и может писать JSON в
`swagger-coverage-output/`. UI-only прогон не вызывает автоматическую генерацию API Coverage HTML. Перед UI сохраняйте
отдельный снимок API-результатов; порядок приведён в
[плане изоляции результатов](../../docs/testops-plan.md#изоляция-api-и-ui-в-ci).
