# TeamCity REST API specification

`swagger.json` — валидный Swagger 2.0-файл для TeamCity REST API.

- название API: `TeamCity REST API`;
- версия в спецификации: `2026.1 (current)`;
- количество путей: 268;
- количество моделей: 239.

Проверка синтаксиса и основных метаданных:

```bash
jq empty swagger/swagger.json
jq '{swagger, title: .info.title, version: .info.version, pathCount: (.paths | length)}' swagger/swagger.json
```

Локальный стенд использует TeamCity 2026.2.2, поэтому до реализации автотестов нужно получить спецификацию той же версии с тестового сервера либо проверить совместимость используемых endpoints. Текущий файл подходит для изучения структуры API, проектирования покрытия и первоначальной подготовки клиента.
