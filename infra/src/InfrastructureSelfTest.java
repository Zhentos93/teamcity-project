import com.sun.net.httpserver.HttpServer; // Локальная заглушка проверяет обработку реальных HTTP-статусов.
import java.net.InetSocketAddress; // Заглушка получает свободный loopback-порт.
import java.nio.file.Files; // Временные файлы для проверок изоляции и удаления секретов.
import java.nio.file.Path; // Пути проверяются тем же контроллером, что используется в CI.
import java.util.Map; // Представление машинных результатов.
import java.util.ArrayList; // Реестр фактических изменений агентов в HTTP-заглушке.
import java.util.List; // Ожидаемые агенты и их состояния.
import java.util.concurrent.atomic.AtomicInteger; // Счётчик вызовов временно недоступного endpoint.
import java.util.concurrent.atomic.AtomicReference; // Изменяемый ответ заглушки между сценариями.
import java.util.concurrent.CopyOnWriteArrayList; // Реестр запросов читается безопасно между HTTP-потоком и проверкой.
public final class InfrastructureSelfTest { // Самопроверка не изменяет продуктовые тесты и не требует Docker.
    private InfrastructureSelfTest() {} // Программа запускается только через main.
    static void require(boolean condition, String message) { if (!condition) { throw new AssertionError(message); } } // Проверки не зависят от включённого флага -ea.
    interface CheckedAction { void run() throws Exception; } // Ошибочные сценарии могут возвращать checked exception.
    static void fails(Class<? extends Throwable> expected, CheckedAction action) throws Exception { // Проверяем именно ожидаемый тип отказа.
        try { action.run(); } catch (Throwable actual) { require(expected.isInstance(actual), "Ожидался " + expected + ", получен " + actual); return; } // Не принимаем произвольную ошибку за успех проверки.
        throw new AssertionError("Ожидалась ошибка " + expected); // Отсутствие отказа означает дефект защиты.
    } // Конец проверки ошибочного сценария.
    public static void main(String[] args) throws Exception { // Все проверки используют отдельные временные каталоги.
        InfrastructureRecoverySelfTest.run(); // Проверяем сохранение аварийного вывода и новый бюджет readiness после ошибки.
        BrowserCatalogSelfTest.run(); // Проверяем выбор профилей, настоящую идентичность и закрытие ошибочной W3C-сессии.
        require(Environment.projectName("").equals("teamcityproject"), "Неверное локальное имя"); // Локальная группа имеет согласованное название.
        require(!Environment.projectName("123-1").equals(Environment.projectName("123-2")), "Попытки CI должны быть изолированы"); // Повторная попытка не использует старые данные.
        for (String invalid : new String[]{"../personal", "x/y", "$(id)", "UPPER", "-bad"}) { fails(IllegalArgumentException.class, () -> Environment.projectName(invalid)); } // Запрещены пути, подстановки и неподходящие Docker-имена.
        for (String invalid : new String[]{"0", "7", "-1", "1.5", "six"}) { fails(IllegalArgumentException.class, () -> Environment.parallelism(invalid)); } // Лимит не допускает скрытого увеличения или округления.
        require(Environment.parallelism("6") == 6, "Не принят канонический лимит"); // Проверяем допустимый верхний предел.
        require(Environment.keepOnFailure("true", false) && !Environment.keepOnFailure("false", false) && !Environment.keepOnFailure("true", true), "Неверная политика локального сохранения или очистки CI"); // В CI пользовательский флаг не отключает очистку, локально поддерживаются оба режима.
        fails(IllegalArgumentException.class, () -> Environment.keepOnFailure("yes", false)); // Неверное значение не должно случайно привести к удалению стенда.
        require(Environment.sameVersion("2026.2.2", "2026.2.2 (build 239308)") && !Environment.sameVersion("2026.2.2", "2026.2.20"), "Неверно проверяется REST-версия TeamCity"); // Номер сборки допустим, другая patch-версия запрещена.
        require(Environment.minimumFreeBytes("8") == 8 * Environment.GIB, "Неверно задан резерв диска"); // Восемь ГиБ не превращаются в восемь байт.
        for (String invalid : new String[]{"0", "-1", "1.5", "1025"}) { fails(IllegalArgumentException.class, () -> Environment.minimumFreeBytes(invalid)); } // Нельзя случайно отключить резерв или переполнить значение.
        Environment.requireDiskSpace(12 * Environment.GIB, 8 * Environment.GIB, 4 * Environment.GIB); // Ровно достаточное пространство допускается.
        fails(InfraSupport.PermanentFailure.class, () -> Environment.requireDiskSpace(12 * Environment.GIB - 1, 8 * Environment.GIB, 4 * Environment.GIB)); // Отсутствующие образы учитываются до загрузки.
        AtomicInteger guards = new AtomicInteger(); // Фиксируем контроль ресурса при завершении быстрой команды.
        InfraSupport.process(List.of("java", "-version"), Map.of(), Path.of(System.getProperty("testops.infra")), java.time.Duration.ofSeconds(10), () -> guards.incrementAndGet()); require(guards.get() >= 2, "Не выполнена проверка диска до и после процесса"); // Новый guard проверяется на реальном коротком процессе.
        AtomicInteger remainingChecks = new AtomicInteger(); long guardedStart = System.nanoTime(); // Имитируем исчерпание диска во время работающей команды.
        fails(InfraSupport.PermanentFailure.class, () -> InfraSupport.process(List.of("sleep", "10"), Map.of(), Path.of(System.getProperty("testops.infra")), java.time.Duration.ofSeconds(15), () -> { if (remainingChecks.incrementAndGet() >= 2) { throw new InfraSupport.PermanentFailure("Проверка: дисковый резерв исчерпан"); } })); // Ресурсный отказ должен остановить процесс, а не ждать его штатных десяти секунд.
        require(System.nanoTime() - guardedStart < java.time.Duration.ofSeconds(7).toNanos(), "Длительная команда не остановлена при исчерпании диска"); // Не расходуем настоящий диск для воспроизведения ошибки.
        Path root = Files.createTempDirectory("testops-self-test-"); // Каталог существует независимо от реальной infra.
        Path outside = Files.createTempDirectory("testops-personal-"); // Имитируем личный каталог вне инфраструктуры.
        try { // Даже при падении проверки временные файлы удаляются.
            Environment environment = new Environment(root, "check"); // Контроллер получает только тестовый путь.
            Files.createDirectories(root.resolve(".runtime")); Files.createSymbolicLink(root.resolve(".runtime").resolve(environment.project), outside); // Имитируем подмену каталога запуска ссылкой.
            fails(IllegalArgumentException.class, () -> environment.safe(environment.runtime)); // Удаление чужих данных через symlink запрещено.
            Files.delete(root.resolve(".runtime").resolve(environment.project)); // Убираем только саму созданную ссылку.
            Files.createDirectories(environment.runtime); Files.writeString(environment.runtime.resolve("state.properties"), "owner=someone-else\nproject=" + environment.project); // Имитируем конфликт владельца даже при одинаковом имени.
            fails(IllegalStateException.class, environment::load); // Чужое состояние не принимается.
            InfraSupport.SECRETS.add("secret-with-$-and-<>"); // Проверяем маскирование специальных символов без regex-интерпретации.
            Path log = root.resolve("artifacts/log.txt"); InfraSupport.write(log, "secret-with-$-and-<> Super user authentication token: 12345 Authorization: Basic abcdef\nSet-Cookie: TCSESSIONID=session-secret; Path=/\n\"password\": \"generated-unknown-password\""); // Публикация проходит через тот же механизм, что настоящие логи.
            String sanitized = Files.readString(log); require(!sanitized.contains("secret-with-$-and-<>") && !sanitized.contains("12345") && !sanitized.contains("abcdef") && !sanitized.contains("session-secret") && !sanitized.contains("generated-unknown-password"), "В диагностике остался секрет"); // Проверяем пароль, служебный токен, Basic и тестовые session/password.
            Path json = root.resolve("artifacts/config.json"); InfraSupport.writeJson(json, Map.of("url", "http://teamcity:8111", "sessions", 6)); require(InfraSupport.object(Files.readString(json)).get("url").equals("http://teamcity:8111"), "Сгенерирован невалидный JSON"); // Комментарии не портят URL и формат JSON.
            InfraSupport.SECRETS.add("6"); InfraSupport.writeJsonLog(json, "{\"sessions\":6,\"error\":\"secret-with-$-and-<>\"}"); var structured = InfraSupport.object(Files.readString(json)); require(((Number) structured.get("sessions")).intValue() == 6 && structured.get("error").equals("***"), "Маскирование испортило структуру JSON"); InfraSupport.SECRETS.remove("6"); // Даже короткий пароль не превращает число в невалидный JSON.
            String opaque = "a".repeat(62) + "+/=="; require(!InfraSupport.redact("{\"value\":\"" + opaque + "\"}").contains(opaque) && "***".equals(((Map<?, ?>) InfraSupport.safeData(Map.of("creationTime", "20261212T000000+0000", "value", opaque))).get("value")), "Access token в поле value не замаскирован"); // Полный API-прогон создаёт токены с Base64-символами, которые не должны публиковаться в логах и JSON.
            String label = "teamcity.api.UserAndAccessApiTest.roleHasExpectedPermissions"; require(label.equals(((Map<?, ?>) InfraSupport.safeData(Map.of("name", "testClass", "value", label))).get("value")), "Маскирование испортило метку Allure"); // Обычное value без контекста токена не скрывается по одной длине строки.
        } finally { // Очистка относится только к временным данным этой программы.
            try (var files = Files.walk(root)) { for (Path file : files.sorted(java.util.Comparator.reverseOrder()).toList()) { Files.deleteIfExists(file); } } // Files.walk не следует символическим ссылкам.
            Files.deleteIfExists(outside); // Личный тестовый каталог должен оставаться пустым.
        } // Конец проверок файловой изоляции.
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0); // Локальный сервер недоступен из внешней сети.
        AtomicInteger calls = new AtomicInteger(); // Подтверждаем, что временный сбой действительно повторяется.
        AtomicReference<List<Map<String, Object>>> agents = new AtomicReference<>(new ArrayList<>()); // Отдельные сценарии задают ожидаемый набор агентов.
        List<String> updates = new CopyOnWriteArrayList<>(); // Проверяем отсутствие административных записей в readiness.
        AtomicReference<Map<String, Object>> auth = new AtomicReference<>(Map.of("perProjectPermissions", false, "modules", Map.of("module", List.of(Map.of("name", "HTTP-Basic"))))); // Настройки проверяются с обязательным сохранением модулей.
        AtomicInteger authUpdates = new AtomicInteger(); // Повторный bootstrap не должен повторять PUT настроек доступа.
        AtomicReference<List<Map<String, Object>>> groupRoles = new AtomicReference<>(List.of()); AtomicInteger groupDeletes = new AtomicInteger(); // Отдельно проверяем наследование глобальных прав All Users.
        server.createContext("/temporary", exchange -> { int code = calls.incrementAndGet() < 2 ? 503 : 200; exchange.sendResponseHeaders(code, -1); exchange.close(); }); // Имитируем инициализирующийся TeamCity.
        server.createContext("/forbidden", exchange -> { exchange.sendResponseHeaders(401, -1); exchange.close(); }); // Неверный пароль не должен повторяться.
        server.createContext("/app/rest/agents", exchange -> { if (exchange.getRequestMethod().equals("PUT")) { updates.add(exchange.getRequestURI().getPath()); exchange.sendResponseHeaders(200, -1); } else { byte[] body = InfraSupport.JSON.toJson(Map.of("agent", agents.get())).getBytes(java.nio.charset.StandardCharsets.UTF_8); exchange.getResponseHeaders().set("Content-Type", "application/json"); exchange.sendResponseHeaders(200, body.length); exchange.getResponseBody().write(body); } exchange.close(); }); // Заглушка фиксирует также конкретные ID изменённых агентов.
        server.createContext("/app/rest/server/authSettings", exchange -> { if (exchange.getRequestMethod().equals("PUT")) { auth.set(InfraSupport.object(new String(exchange.getRequestBody().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8))); authUpdates.incrementAndGet(); } byte[] body = InfraSupport.JSON.toJson(auth.get()).getBytes(java.nio.charset.StandardCharsets.UTF_8); exchange.getResponseHeaders().set("Content-Type", "application/json"); exchange.sendResponseHeaders(200, body.length); exchange.getResponseBody().write(body); exchange.close(); }); // GET/PUT имитируют официальный ServerAuthSettings endpoint.
        server.createContext("/app/rest/userGroups/key:ALL_USERS_GROUP/roles", exchange -> { if (exchange.getRequestMethod().equals("DELETE")) { groupDeletes.incrementAndGet(); groupRoles.set(List.of()); exchange.sendResponseHeaders(204, -1); } else { byte[] body = InfraSupport.JSON.toJson(Map.of("role", groupRoles.get())).getBytes(java.nio.charset.StandardCharsets.UTF_8); exchange.getResponseHeaders().set("Content-Type", "application/json"); exchange.sendResponseHeaders(200, body.length); exchange.getResponseBody().write(body); } exchange.close(); }); // Фиксируем реальное чтение ролей и удаление стандартного назначения.
        server.start(); // Обработчики готовы до отправки первого запроса.
        try { // Остановка заглушки обязательна и при ошибке проверки.
            String base = "http://127.0.0.1:" + server.getAddress().getPort(); // Используем фактически выделенный порт.
            InfraSupport.await("временный 503", System.currentTimeMillis() + 5000, () -> InfraSupport.request(base, "/temporary", "GET", null, false).statusCode() == 200); require(calls.get() == 2, "Временный отказ не повторён"); // Polling дожидается настоящего успеха.
            long start = System.currentTimeMillis(); fails(InfraSupport.PermanentFailure.class, () -> InfraSupport.await("неверный пароль", start + 5000, () -> InfraSupport.request(base, "/forbidden", "GET", null, false).statusCode() == 200)); require(System.currentTimeMillis() - start < 2000, "Постоянная ошибка не завершилась сразу"); // Авторизация не расходует весь deadline.
            fails(IllegalStateException.class, () -> InfraSupport.await("исчерпанный deadline", System.currentTimeMillis() - 1, () -> true)); // Просроченный бюджет не продлевается скрыто.
            Path agentRoot = Files.createTempDirectory("testops-agent-check-"); // Проверки API не используют runtime реального стенда.
            try { // Временный корень удаляется даже при дефекте обработки агента.
                Environment environment = new Environment(agentRoot, "agents"); environment.state.setProperty("baseUrl", base); // Запросы контроллера направлены только в HTTP-заглушку.
                fails(InfraSupport.PermanentFailure.class, () -> environment.projectPermissions(false)); require(authUpdates.get() == 0, "Readiness изменила режим прав"); // Проверка доступа не должна включать проектные права сама.
                require(environment.projectPermissions(true) && environment.projectPermissions(true) && authUpdates.get() == 1 && auth.get().containsKey("modules"), "Bootstrap потерял модули или повторил настройку прав"); // Включение прав идемпотентно и сохраняет HTTP Basic.
                require(environment.groupPermissions(false), "Пустая группа All Users не принята"); groupRoles.set(List.of(Map.of("roleId", "PROJECT_DEVELOPER", "scope", "g"))); // Имитируем стандартные права после включения проектного режима.
                fails(InfraSupport.PermanentFailure.class, () -> environment.groupPermissions(false)); require(groupDeletes.get() == 0, "Readiness изменила роли All Users"); // Глобальные права блокируют готовность без автоматического исправления.
                require(environment.groupPermissions(true) && environment.groupPermissions(true) && groupDeletes.get() == 1, "Bootstrap не удалил стандартное назначение идемпотентно"); // Повторная подготовка не делает второе удаление.
                groupRoles.set(List.of(Map.of("roleId", "PROJECT_ADMIN", "scope", "g"))); fails(InfraSupport.PermanentFailure.class, () -> environment.groupPermissions(true)); require(groupDeletes.get() == 1 && !groupRoles.get().isEmpty(), "Удалены нестандартные роли All Users"); // Ручные назначения сохраняются и требуют явного разбора.
                List<Map<String, Object>> ready = new ArrayList<>(); for (int index = 1; index <= 3; index++) { ready.add(Map.of("id", index, "name", "agent-" + index, "connected", true, "authorized", true, "enabled", true)); } // Валидный набор содержит все три обязательных состояния.
                agents.set(ready); require(environment.agents(false), "Три готовых агента не приняты"); // Положительный контракт проверяется настоящим HTTP-запросом.
                agents.set(ready.subList(0, 2)); fails(IllegalStateException.class, () -> environment.agents(false)); // Отсутствие третьего агента не должно давать зелёную readiness.
                List<Map<String, Object>> unauthorized = new ArrayList<>(ready); unauthorized.set(0, Map.of("id", 1, "name", "agent-1", "connected", true, "authorized", false, "enabled", true)); agents.set(unauthorized); // Имитируем изменение состояния агентным тестом.
                fails(IllegalStateException.class, () -> environment.agents(false)); require(updates.isEmpty(), "Readiness изменила состояние агента"); // Проверка не должна чинить unauthorized автоматически.
                fails(IllegalStateException.class, () -> environment.agents(true)); require(updates.equals(List.of("/app/rest/agents/id:1/authorized")), "Bootstrap изменил лишние агенты или параметры"); // Изменение ограничено конкретным ожидаемым агентом.
            } finally { try (var files = Files.walk(agentRoot)) { for (Path file : files.sorted(java.util.Comparator.reverseOrder()).toList()) { Files.deleteIfExists(file); } } } // Удаляем только собственные диагностические файлы проверок ролей и временный корень.
        } finally { server.stop(0); } // Не оставляем порт и потоки после проверки.
        System.out.println("Самопроверки пройдены: браузерные профили и закрытие W3C-сессии, имена, лимиты, symlink, владелец, JSON, секреты, 503, 401, deadline и состояния агентов."); // Итог пригоден для проверки PR без Docker.
    } // Конец самопроверок инфраструктуры.
} // Конец программы проверки.
