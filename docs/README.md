# Документация проекта

Здесь команда хранит исследование TeamCity, тест-план, документацию автотестов и планы TestOps.

## Тестовые планы

- [`TeamCity_Test_Plan_RU_Vika.docx`](test-plans/TeamCity_Test_Plan_RU_Vika.docx) — текущая версия тест-плана;

## API-покрытие

- [Запуск API-тестов](../tests/api/README.md) — окружение, команды и результаты.
- [Архитектура API-тестов](../tests/api/test-architecture.md) — API-шаги, расширения и очистка.
- [`api-coverage.md`](../tests/api/api-coverage.md) — реализованные API-кейсы P0/P1/P2, ответственные и предусловия
  сценариев.
- [`Swagger и API Coverage`](../swagger/README.md) — источники расчёта, автоматическая генерация отчёта и текущие
  ограничения.

## UI-тесты

- [Запуск UI-тестов](../tests/ui/README.md) — окружение, локальный Chrome, Selenoid и результаты.
- [Карта покрытия UI](../tests/ui/ui-coverage.md) — реализованные кейсы P0/P1/P2, проверки и предусловия.
- [Архитектура UI-тестов](../tests/ui/test-architecture.md) — страницы, фикстуры, авторизация и очистка.

## TestOps

- [`testops-plan.md`](testops-plan.md) — распределение на пятерых, текущее состояние, зависимости, история и критерии
  приёмки;
- [`testops-diagram.md`](testops-diagram.md) — параллельная подготовка и передача результатов API/UI в CI.
- [`testops-telegram.md`](testops-telegram.md) — настройка бота, GitHub Secrets и отдельной job Notify.

## База знаний TeamCity

Русскоязычные Obsidian-конспекты находятся в [`docs/teamcity`](teamcity/00%20—%20Карта%20документации%20TeamCity.md):

- `00 — Карта документации TeamCity.md` — навигация по 27 официальным источникам и scope;
- `01 — Клиентский путь в TeamCity.md` — бизнес-цель, этапы, риски и метрики;
- `02 — Java и Maven в TeamCity.md` — build configuration, Maven, agent и VCS trigger;
- `03 — Результаты сборки и диагностика.md` — тесты, логи, проблемы, артефакты и отчётность;
- `04 — Практика API-тестирования TeamCity.md` — REST Assured, контракт, locators, fields и Reflection DTO;
- `05 — Практика UI-тестирования TeamCity.md` — Selenide, Selenoid, Page Object и устойчивые UI-сценарии;
- `06 — Тестовые данные и окружение.md` — fixtures, изоляция, cleanup, роли, агент и секреты;
- `07 — Запуск, Allure Report и метрики.md` — pipeline, отчётность, TTFSB, flaky и ROI.

Официальная документация остаётся первоисточником. Конспекты содержат адаптированные выводы для проекта, а не полные
переводы страниц JetBrains.

Планируемые документы:

- `product-research.md` — устройство продукта и путь потенциального клиента;
- `test-strategy.md` — границы, риски, приоритеты и уровни тестирования;
- `test-cases.md` — полный список запланированных тест-кейсов;
- `automation-pyramid.md` — распределение проверок по уровням автоматизации;
- `team-plan.md` — распределение работы между пятью участниками.

