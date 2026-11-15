---
teamcity_version: "2026.2"
scope: navigation
priority: P0
last_reviewed: 2026-11-12
source_scope: "../../mcp/teamcity-docs/docs-scope.json"
tags:
  - teamcity
  - documentation
  - test-strategy
---

[Официальная документация TeamCity On-Premises](https://www.jetbrains.com/help/teamcity/)
[Локальный allowlist MCP](../../mcp/teamcity-docs/docs-scope.json)

# Конспект: карта документации TeamCity

Эта заметка — русскоязычная точка входа в отобранную документацию TeamCity 2026.2. Она связывает официальные источники с клиентским путём, приоритетами тестирования и материалами проекта.

> [!important]
> MCP остаётся источником актуального текста, а Obsidian хранит выводы команды. Заметки не заменяют официальную документацию и должны периодически сверяться с ней.

Простая аналогия: MCP — библиотекарь, который приносит только разрешённые книги, а Obsidian — рабочая тетрадь команды с краткими выводами и закладками.

## Оглавление

1. [[#1. Зачем нужна эта карта|Зачем нужна эта карта]]
2. [[#2. Как читать scope и приоритет|Как читать scope и приоритет]]
3. [[#3. Core — основной клиентский путь|Core — основной клиентский путь]]
4. [[#4. Selective — дополнительное покрытие|Selective — дополнительное покрытие]]
5. [[#5. Reference — подготовка окружения|Reference — подготовка окружения]]
6. [[#6. Связанные русскоязычные конспекты|Связанные русскоязычные конспекты]]
7. [[#7. Как поддерживать заметки актуальными|Как поддерживать заметки актуальными]]

## 1. Зачем нужна эта карта

[[#Оглавление|↑ К оглавлению]]

Цель проекта — проверить путь потенциального клиента, который уже использует другой CI, переносит Java+Maven-процесс в готовый TeamCity и решает, стоит ли продолжать использование и покупать подписку.

Карта помогает:

- не искать вручную по всей документации;
- отделять основной клиентский путь от необязательных функций;
- объяснять, почему конкретный раздел нужен тест-плану;
- сохранять официальные источники рядом с выводами;
- одинаково понимать scope всей командой.

## 2. Как читать scope и приоритет

[[#Оглавление|↑ К оглавлению]]

| Scope | Приоритет | Значение |
|---|---:|---|
| `core` | `P0` | Без этой функции клиент не пройдёт основной путь или не сможет объективно оценить TeamCity |
| `selective` | `P1` | Важное дополнительное покрытие после стабилизации P0 |
| `reference` | `REF` | Информация для подготовки стенда, но не объект активного тестирования |

> [!warning]
> `reference` не означает «не нужно читать». Например, агент должен быть подключён, но проверять процедуру его установки в рамках текущего тест-плана мы не будем.

## 3. Core — основной клиентский путь

[[#Оглавление|↑ К оглавлению]]

| Этап | Документ | Зачем нужен |
|---|---|---|
| Первая ценность | [Configure and Run Your First Build](https://www.jetbrains.com/help/teamcity/configure-and-run-your-first-build.html) | Связывает основные сущности и путь до первой сборки |
| Проект | [Creating and Editing Projects](https://www.jetbrains.com/help/teamcity/creating-and-editing-projects.html) | Создание контейнера для CI-конфигураций и прав |
| Репозиторий | [Configuring VCS Settings](https://www.jetbrains.com/help/teamcity/configuring-vcs-settings.html) | Подключение существующего GitHub-репозитория |
| CI-конфигурация | [Creating and Editing Build Configurations](https://www.jetbrains.com/help/teamcity/creating-and-editing-build-configurations.html) | Основная сущность для переноса Jenkins job |
| Шаги | [Configuring Build Steps](https://www.jetbrains.com/help/teamcity/configuring-build-steps.html) | Последовательность Build и Test |
| Java+Maven | [Maven](https://www.jetbrains.com/help/teamcity/maven.html) | Runner, goals, POM, JDK и обработка тестов |
| Параметры | [Configuring Build Parameters](https://www.jetbrains.com/help/teamcity/configuring-build-parameters.html) | Настройки, environment variables и system properties |
| Автозапуск | [Configuring VCS Triggers](https://www.jetbrains.com/help/teamcity/configuring-vcs-triggers.html) | Запуск после обнаружения изменений |
| Агент | [Configuring Agent Requirements](https://www.jetbrains.com/help/teamcity/configuring-agent-requirements.html) | Совместимость уже подключённого агента |
| Процесс | [Build Chain](https://www.jetbrains.com/help/teamcity/build-chain.html) | Репрезентативная цепочка Build → Test |
| Статус | [Build Failure Conditions](https://www.jetbrains.com/help/teamcity/build-failure-conditions.html) | Правильная классификация результата |
| Тесты | [Configuring Test Reports and Code Coverage](https://www.jetbrains.com/help/teamcity/configuring-test-reports-and-code-coverage.html) | Отображение Maven-тестов и покрытия |
| Результат | [Build Results Page](https://www.jetbrains.com/help/teamcity/build-results-page.html) | Статус, изменения, лог, тесты и артефакты |
| Диагностика | [Working with Build and Test Failures](https://www.jetbrains.com/help/teamcity/investigating-and-muting-build-failures.html) | Поиск причины падения |
| Артефакты | [Build Artifacts](https://www.jetbrains.com/help/teamcity/build-artifact.html) | Публикация и скачивание результата |
| Миграция | [Jenkins to TeamCity Migration Guidelines](https://www.jetbrains.com/help/teamcity/jenkins-to-teamcity-migration-guidelines.html) | Сопоставление подходов Jenkins и TeamCity |
| API | [REST API Quick Start](https://www.jetbrains.com/help/teamcity/rest/quick-start.html) | API-тесты, метрики и автоотчётность |
| Покупка | [Licensing Policy](https://www.jetbrains.com/help/teamcity/licensing-policy.html) | Ограничения бесплатной редакции и ценность лицензии |

## 4. Selective — дополнительное покрытие

[[#Оглавление|↑ К оглавлению]]

| Этап | Документ | Когда использовать |
|---|---|---|
| Альтернативная CI-модель | [Create and Edit Pipelines](https://www.jetbrains.com/help/teamcity/create-and-edit-pipelines.html) | Для сравнения с классической build configuration |
| Командная работа | [Managing Roles and Permissions](https://www.jetbrains.com/help/teamcity/managing-roles-and-permissions.html) | Для проверки доступа нескольких ролей |
| Конфигурация как код | [Storing Project Settings in Version Control](https://www.jetbrains.com/help/teamcity/storing-project-settings-in-version-control.html) | Для воспроизводимости и масштабирования миграции |
| Обратная связь | [Configuring Notifications](https://www.jetbrains.com/help/teamcity/configuring-notifications.html) | Когда базовый CI-процесс уже стабилен |
| Расширенный API | [About TeamCity REST API](https://www.jetbrains.com/help/teamcity/rest/teamcity-rest-api-documentation.html) | Для проектирования API-слоя автоматизации |
| Пользовательские данные | [Service Messages](https://www.jetbrains.com/help/teamcity/service-messages.html) | Для передачи тестов, статусов и метрик из сборки |
| История | [Statistic Charts](https://www.jetbrains.com/help/teamcity/statistic-charts.html) | Для трендов стабильности и эффективности |

## 5. Reference — подготовка окружения

[[#Оглавление|↑ К оглавлению]]

- [Quick Setup](https://www.jetbrains.com/help/teamcity/quick-setup-guide.html) — справка по уже выполненному первому запуску сервера.
- [Install and Start TeamCity Agents](https://www.jetbrains.com/help/teamcity/install-and-start-teamcity-agents.html) — инструкция для подключения тестового агента.

Инсталляционное тестирование сервера и агента, а также нагрузочное и performance-тестирование исключены из текущего scope.

## 6. Связанные русскоязычные конспекты

[[#Оглавление|↑ К оглавлению]]

- [[01 — Клиентский путь в TeamCity]]
- [[02 — Java и Maven в TeamCity]]
- [[03 — Результаты сборки и диагностика]]
- [[04 — Практика API-тестирования TeamCity]]
- [[05 — Практика UI-тестирования TeamCity]]
- [[06 — Тестовые данные и окружение]]
- [[07 — Запуск, Allure Report и метрики]]

## 7. Как поддерживать заметки актуальными

[[#Оглавление|↑ К оглавлению]]

1. Получить актуальный текст через `teamcityDocs`.
2. Сверить версию TeamCity и дату страницы.
3. Обновить выводы, не копируя страницу целиком.
4. Изменить `last_reviewed` в YAML-свойствах заметки.
5. Проверить ссылки и зафиксировать изменение через Git.

> [!tip]
> Если документация и поведение локального TeamCity расходятся, это не повод молча переписать конспект. Расхождение нужно оформить как риск или исследовательский тест.

# Термины — всё, что нужно знать

[[#Оглавление|↑ К оглавлению]]

- **Allowlist** — фиксированный список страниц, которые MCP имеет право читать.
- **Scope** — граница функций и сценариев, рассматриваемых в проекте.
- **P0** — критическая проверка основного клиентского пути.
- **P1** — важная, но не блокирующая первое получение ценности проверка.
- **REF** — справочная информация для подготовки окружения.
- **MCP** — протокол, через который Codex вызывает ограниченные инструменты чтения документации.

# Краткое резюме

[[#Оглавление|↑ К оглавлению]]

- В allowlist находятся 27 официальных страниц: 18 `core`, 7 `selective`, 2 `reference`.
- Основной путь начинается с готового TeamCity, а не с установки.
- Приоритет определяется влиянием функции на миграцию, первую стабильную сборку, доверие к результатам и решение о покупке.
- Obsidian хранит русскоязычные выводы, MCP предоставляет актуальный первоисточник.

# Вопрос-ответ для самопроверки

[[#Оглавление|↑ К оглавлению]]

**Почему Quick Setup не относится к P0-регрессии?**  
Потому что инсталляционное тестирование исключено, а тестируемый путь начинается с готового TeamCity.

**Почему Licensing Policy относится к core?**  
Потому что конечная бизнес-цель связана с решением клиента о покупке.

**Зачем хранить ссылки, если есть русскоязычные заметки?**  
Чтобы проверять выводы и обновлять их при изменении официальной документации.

**Почему нельзя заменить MCP статической базой заметок?**  
Статические заметки со временем устаревают; MCP читает актуальные разрешённые страницы.
