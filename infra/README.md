# Локальное окружение

[`docker-compose.yml`](docker-compose.yml) запускает TeamCity Server и два build-агента.

1. Скопируйте [`.env.example`](.env.example) в `.env` и при необходимости измените `TEAMCITY_VERSION`.
2. В каталоге `infra` выполните `docker compose up -d`.
3. Откройте TeamCity по адресу `http://localhost:8112` и завершите первоначальную настройку сервера и агентов.
4. Для API-тестов скопируйте [`config.properties.example`](../src/main/resources/config.properties.example) в `src/main/resources/config.properties`, укажите `teamcity.baseUrl=http://localhost:8112`, учётные данные администратора, `agent.name=agent-1` и `agent.build.name=agent-2`.

Данные сервера, логи, настройки агентов, `.env` и локальный `config.properties` остаются вне Git. Остановить окружение можно командой `docker compose down` из каталога `infra`.

