# Локальное окружение

[`docker-compose.yml`](docker-compose.yml) запускает TeamCity Server и два build-агента.

1. Скопируйте [`.env.example`](.env.example) в `.env` и при необходимости измените `TEAMCITY_VERSION`.
2. В каталоге `infra` выполните `docker compose up -d`.
3. Откройте TeamCity по адресу `http://localhost:8111` и завершите первоначальную настройку сервера и агентов.
4. Для API-тестов скопируйте [`config.properties.example`](../src/main/resources/config.properties.example) в
   `src/main/resources/config.properties`, укажите `teamcity.baseUrl=http://localhost:8111`, учётные данные
   администратора, `agent.name=agent-1` и `agent.build.name=agent-2`.

После первоначальной настройки убедитесь, что оба агента подключены, авторизованы и включены. Запуск Compose сам по себе
не проверяет готовность стенда. Для Maven-сценария инструменты и доступ агента к репозиторию должны соответствовать
[предусловиям UI-PRJ-02](../tests/ui/ui-coverage.md#предусловия-и-доступ).

Остановить окружение можно командой `docker compose down` из каталога `infra`.

## Локальные данные

Compose использует каталоги относительно `infra`:

- `data_dir/` — данные TeamCity Server, включая встроенную БД;
- `teamcity-server-logs/` — логи сервера;
- `agents/agent-1/conf/` и `agents/agent-2/conf/` — конфигурация агентов.

Эти runtime-каталоги, `.env` и локальный `src/main/resources/config.properties` исключены из Git.

## Параллельный запуск: до 6 браузеров

Общий профиль проекта предусматривает до **6 одновременных браузерных сессий на один запуск тестов**. В
[`junit-platform.properties`](../src/main/resources/junit-platform.properties) заданы целевая параллельность и
максимальный размер пула:

```properties
junit.jupiter.execution.parallel.enabled=true
junit.jupiter.execution.parallel.mode.default=concurrent
junit.jupiter.execution.parallel.config.strategy=fixed
junit.jupiter.execution.parallel.config.fixed.parallelism=6
junit.jupiter.execution.parallel.config.fixed.max-pool-size=6
```

При удалённом запуске Selenoid также должен иметь общий лимит сессий `-limit 6`. В `command` сервиса Selenoid
фиксируются следующие аргументы; остальные используемые параметры логирования сохраняются:

```yaml
command:
  - "-conf"
  - "/etc/selenoid/browsers.json"
  - "-limit"
  - "6"
```

Этот фрагмент относится к отдельному Compose окружения Selenoid. Текущий `infra/docker-compose.yml` запускает только
TeamCity и двух build-агентов; число агентов не определяет число браузеров. Конфигурация Selenoid пока не включена в
этот репозиторий: для воспроизводимого CI её подготовка относится к участнику №3 согласно
[`плану TestOps`](../docs/testops-plan.md).

Для использования Selenoid тестам передаётся `browser.remote=http://localhost:4444/wd/hub` либо доступный из CI адрес
сервиса. Для браузера в Docker адрес TeamCity задаётся отдельно через `teamcity.uiBaseUrl`.

Лимит означает **до 6**, а не постоянно открытые 6 браузеров. Фактическое число зависит от количества UI-тестов, этапа
выполнения и `@ResourceLock`. API-тесты в смешанном запуске используют тот же пул JUnit, но браузеров не создают. Лимит
JUnit действует в одном запуске; `-limit 6` Selenoid ограничивает суммарные сессии всех подключённых запусков.

CPU и RAM Docker Desktop подбираются по устойчивости полного прогона с шестью браузерами, TeamCity и агентами. Значения
CPU/RAM не заменяют настройки параллельности JUnit и лимита сессий Selenoid.

