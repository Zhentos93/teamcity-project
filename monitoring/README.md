# Test metrics dashboard

Дашборд Grafana с метриками прогонов тестов: pass rate, P0, покрытие Swagger, время, топ падений.

## Как это работает

1. CI (`Run tests`) прогоняет API и UI тесты.
2. В job **Reports and coverage check** шаг **Push metrics to DB** запускает Java-коллектор
   `teamcity.metrics.MetricsCollector`. Он читает `allure-results`, `p0-summary.json`
   и процент покрытия Swagger и пишет их в PostgreSQL (Neon).
3. Grafana читает базу и показывает дашборд **Test metrics**.

`run_id` прогона в CI: `run_number * 100 + run_attempt` (прогон 23, попытка 1 → `2301`).
Перезапуск сохраняется отдельной строкой, попытки не смешиваются.

## Таблицы (`db/init.sql`)

| Таблица | Что хранит |
|---|---|
| `runs` | прогон: время, ветка, коммит, ссылки на Allure и CI |
| `test_results` | результат каждого теста: case id, suite (api/ui), статус, длительность, ошибка |
| `coverage` | % покрытия Swagger, P0 прошло / всего |

## Запуск локально

Нужен запущенный Docker Desktop.

### 1. Создать файл `.env`

Из корня проекта:
```
cd monitoring
copy .env.example .env
```
Файл `.env` в `.gitignore`, в git он не попадёт. У каждого он свой.

### 2. Заполнить `.env`

Открой `monitoring/.env`. Должно получиться так (пароли придумай свои, ни у кого брать не нужно):
```
POSTGRES_DB=metrics
POSTGRES_USER=metrics
POSTGRES_PASSWORD=my_db_password
GRAFANA_USER=admin
GRAFANA_PASSWORD=my_grafana_password

#METRICS_DB_HOST=<host>.neon.tech:5432
#METRICS_DB_NAME=neondb
#METRICS_DB_USER=neondb_owner
#METRICS_DB_PASSWORD=change_me
#METRICS_DB_SSLMODE=require
```
- `POSTGRES_DB`, `POSTGRES_USER` — имя локальной базы и пользователя, менять не нужно.
- `POSTGRES_PASSWORD` — пароль локальной базы. База создаётся с ним при первом запуске.
  Если потом сменить пароль, нужно удалить базу: `docker compose down -v`.
- `GRAFANA_USER`, `GRAFANA_PASSWORD` — логин и пароль для входа в Grafana.
- Блок `METRICS_DB_*` оставь с `#`: так Grafana смотрит в локальную базу.
  Как переключиться на данные из CI, см. раздел «Данные из CI (Neon)».

### 3. Запустить

```
docker compose up -d
```
Поднимутся два контейнера: `postgres` (база, таблицы создаются из `db/init.sql`) и `grafana`.
Проверить: `docker compose ps`, оба должны быть `running`.

### 4. Открыть Grafana

http://localhost:3000, войти с `GRAFANA_USER` / `GRAFANA_PASSWORD`.
**Dashboards → Test metrics**. Datasource и дашборд подключаются автоматически.
Пока прогонов в базе нет, панели пустые (No data).

### 5. Записать свой прогон в базу

После `mvn test`, из корня проекта (в PowerShell переменную нужно задавать в каждом новом окне терминала):
```
$env:METRICS_DB_URL="jdbc:postgresql://localhost:5432/metrics?user=metrics&password=my_db_password"
mvn -q compile exec:java
```
В конце будет `Saved run <номер>: N results`. Обнови дашборд.

### Остановить

```
docker compose stop
```
Данные сохраняются. Удалить всё вместе с данными: `docker compose down -v`.

## Данные из CI (Neon)

Все прогоны из CI хранятся в одной общей базе в облаке Neon.
Регистрироваться в Neon не нужно: достаточно данных подключения.

### 1. Получить данные подключения

Хост и пароль базы Neon **попроси у владельца** (владелец базы).
Не коммить их и не пиши в общие чаты.

### 2. Вписать их в `.env`

В `monitoring/.env` убери `#` у блока `METRICS_DB_*` и подставь полученные значения:
```
METRICS_DB_HOST=<хост от владельца>:5432
METRICS_DB_NAME=neondb
METRICS_DB_USER=neondb_owner
METRICS_DB_PASSWORD=<пароль от владельца>
METRICS_DB_SSLMODE=require
```
Менять нужно только `METRICS_DB_HOST` и `METRICS_DB_PASSWORD`, остальное уже верно.
Строки `POSTGRES_*` и `GRAFANA_*` оставь как есть.

### 3. Перезапустить Grafana

```
cd monitoring
docker compose up -d --force-recreate grafana
```
Открой http://localhost:3000 → **Test metrics**: там прогоны из CI.

Вернуться на локальную базу: снова поставь `#` перед строками `METRICS_DB_*` и повтори шаг 3.

### Как CI пишет в Neon

В job **Reports and coverage check** шаг **Push metrics to DB** берёт строку подключения
из секрета репозитория `METRICS_DB_URL` (JDBC). Для своих прогонов в CI ничего настраивать не нужно.

## Изменение дашборда

Дашборд хранится в `grafana/dashboards/test-metrics.json`. После правок в UI:
**Share → Export → Save to file**, заменить файл и закоммитить, иначе изменения пропадут.