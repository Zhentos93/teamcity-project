import java.io.ByteArrayOutputStream; // Ограниченный буфер вывода дочерних процессов.
import java.io.IOException; // Ошибки файловой системы и соединений.
import java.net.URI; // Безопасное представление HTTP-адресов.
import java.net.http.HttpClient; // Отдельный HTTP-клиент без тестового Swagger-фильтра.
import java.net.http.HttpRequest; // Запросы readiness и подготовки агентов.
import java.net.http.HttpResponse; // Статус и тело ответа сервера.
import java.nio.charset.StandardCharsets; // Единая кодировка файлов и запросов.
import java.nio.file.Files; // Чтение и запись служебных файлов.
import java.nio.file.Path; // Пути внутри каталога infra.
import java.time.Duration; // Ограничения времени процессов и HTTP.
import java.util.ArrayList; // Сбор диагностических значений.
import java.util.Base64; // Заголовок Basic Authentication.
import java.util.List; // Аргументы процессов и списки агентов.
import java.util.Map; // Данные JSON и переменные дочерних процессов.
import java.util.LinkedHashMap; // Структурированное маскирование сохраняет имена полей и типы JSON.
import java.util.concurrent.TimeUnit; // Ограничение ожидания процесса.
import org.openqa.selenium.json.Json; // JSON-сериализатор уже присутствует среди Selenium-зависимостей.
final class InfraSupport { // Общие механизмы отдельной инфраструктурной программы.
    static final Json JSON = new Json(); // Один сериализатор для конфигурации и результатов.
    static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build(); // Соединение ограничено десятью секундами.
    static final List<String> SECRETS = new ArrayList<>(); // Значения сохраняются только в памяти для маскирования.
    record Result(int code, String output) {} // Результат процесса отделён от решения о повторной попытке.
    interface Guard { void verify() throws Exception; } // Проверка ресурсов может остановить длительную команду до заполнения диска.
    static final class PermanentFailure extends IllegalStateException { // Ошибки доступа не должны повторяться пятнадцать минут.
        PermanentFailure(String message) { super(message); } // Причина передаётся обработчику этапа.
    } // Конец типа постоянной ошибки.
    private InfraSupport() {} // Создавать экземпляры вспомогательного класса не требуется.
    static String env(String key, String fallback) { // Читаем необязательное значение окружения.
        String value = System.getenv(key); // Не загружаем личный config.properties.
        return value == null || value.isBlank() ? fallback : value; // Пустое значение заменяется явным стандартным.
    } // Конец чтения настройки.
    static void credentials() { // Вызывается только командами, которым нужен администратор.
        String user = env("ADMIN_USERNAME", ""); // Логин приходит из окружения CI или локальной оболочки.
        String password = env("ADMIN_PASSWORD", ""); // Пароль не записывается в metadata и environment.env.
        if (user.isBlank() || password.isBlank()) { throw new PermanentFailure("Задайте ADMIN_USERNAME и ADMIN_PASSWORD через окружение"); } // Ошибка конфигурации обнаруживается до мастера настройки.
        SECRETS.add(password); // Маскируем исходный пароль.
        String encoded = JSON.toJson(password); SECRETS.add(encoded.substring(1, encoded.length() - 1)); // Учитываем экранированное представление пароля в JSON-логах.
        SECRETS.add(Base64.getEncoder().encodeToString((user + ":" + password).getBytes(StandardCharsets.UTF_8))); // Маскируем также Basic-токен.
        SECRETS.add(password.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;")); // Учитываем HTML-экранирование пароля.
    } // Конец регистрации секретов в памяти.
    static String redact(String value) { // Применяется перед выводом ошибок и записью диагностики.
        String clean = value == null ? "" : value; // Отсутствующий вывод считается пустым.
        for (String secret : SECRETS) { if (!secret.isEmpty()) { clean = clean.replace(secret, "***"); } } // Удаляем все известные формы учётных данных.
        clean = clean.replaceAll("(?i)(Super\\s*User\\s*(?:authentication\\s*)?token\\s*(?:is|:|=)?\\s*)[^\\s<]+", "$1***"); // TeamCity печатает служебный токен даже без наших запросов.
        clean = clean.replaceAll("(?i)(Authorization\\s*[:=]\\s*)(?:Basic|Bearer)\\s+[^\\s<]+", "$1***"); // Маскируем заголовки авторизации.
        clean = clean.replaceAll("(?i)((?:TCSESSIONID|JSESSIONID|RememberMe|X-TC-CSRF-Token)\\s*[:=]\\s*)[^\\s;\"'<>]+", "$1***"); // Сессионные cookies и CSRF также являются секретами.
        clean = clean.replaceAll("(?im)(\"(?:password|accessToken|authToken|token)\"\\s*:).*$", "$1 \"***\""); // Целиком скрываем строку JSON-пароля, включая неизвестные экранированные тестовые значения.
        clean = clean.replaceAll("(\"value\"\\s*:\\s*\")[A-Za-z0-9_./+=-]{32,}(\")", "$1***$2"); // REST TeamCity возвращает access token в поле value; учитываем Base64 и Base64URL.
        return clean.replaceAll("(?i)((?:password|accessToken|authToken|token)\\s*[\"']?\\s*[:=]\\s*[\"']?)[^\\s\"'<>]+", "$1***"); // Дополнительная защита текстовых диагностических сообщений.
    } // Конец маскирования.
    static void write(Path file, String text) throws IOException { // Запись только уже очищенного текста.
        Files.createDirectories(file.getParent()); // Каталог диагностики создаётся по требованию.
        Files.writeString(file, redact(text), StandardCharsets.UTF_8); // Секреты не попадают в публикуемые файлы.
    } // Конец записи текста.
    static void writeJson(Path file, Object value) throws IOException { // Генерируем настоящий JSON без комментариев.
        Files.createDirectories(file.getParent()); Files.writeString(file, JSON.toJson(value) + "\n", StandardCharsets.UTF_8); // Передаются только выбранные несекретные поля; текстовая замена могла бы испортить числа JSON.
    } // Конец генерации JSON.
    static Object safeData(Object value) { // Маскируем значения JSON до сериализации, не заменяя текст внутри чисел.
        if (value instanceof String text) { return redact(text); } // Строки журналов могут содержать пароли и токены.
        if (value instanceof Map<?, ?> map) { boolean accessToken = map.containsKey("value") && map.containsKey("creationTime"); Map<String, Object> result = new LinkedHashMap<>(); map.forEach((key, item) -> result.put(String.valueOf(key), String.valueOf(key).matches("(?i).*(password|token|cookie).*") || (accessToken && "value".equals(key)) ? "***" : safeData(item))); return result; } // TokenResponse узнаётся по creationTime/value; обычные value меток Allure и числовые поля сохраняются.
        if (value instanceof List<?> list) { return list.stream().map(InfraSupport::safeData).toList(); } // Сохраняем вложенные массивы журналов healthcheck.
        return value; // Числа, true/false и null не проходят текстовую замену.
    } // Конец структурированного маскирования.
    static void writeJsonLog(Path file, String text) throws IOException { // Docker Compose разных версий возвращает JSON-массив либо JSON Lines.
        List<String> lines = text.lines().filter(line -> !line.isBlank()).toList(); // Пустой вывод означает отсутствие контейнеров.
        Object value = lines.isEmpty() ? List.of() : (lines.size() > 1 && lines.stream().allMatch(line -> line.strip().startsWith("{")) ? lines.stream().map(line -> JSON.toType(line, Object.class)).toList() : JSON.toType(text, Object.class)); // Нормализуем оба формата в один валидный JSON.
        writeJson(file, safeData(value)); // После маскирования машинный отчёт остаётся читаемым JSON-парсером.
    } // Конец записи структурированного журнала.
    @SuppressWarnings("unchecked") // Selenium возвращает универсальное представление JSON-объекта.
    static Map<String, Object> object(String text) { // Разбор ответа Docker или TeamCity.
        return JSON.toType(text, Map.class); // Конфигурацию JSONC потребителю не передаём.
    } // Конец разбора объекта.
    @SuppressWarnings("unchecked") // Все элементы JSON-массива читаются через общие типы.
    static List<Map<String, Object>> objects(Object value) { // Отсутствующий массив означает пустой набор.
        return value instanceof List<?> ? (List<Map<String, Object>>) value : List.of(); // Вызывающий код отдельно проверяет обязательное количество.
    } // Конец чтения массива объектов.
    static Result process(List<String> arguments, Map<String, String> environment, Path directory, Duration timeout) throws Exception { // Команды запускаются без shell-интерполяции.
        return process(arguments, environment, directory, timeout, () -> {}); // Диагностика и очистка не блокируются нехваткой свободного места.
    } // Конец запуска без проверки дискового резерва.
    static Result process(List<String> arguments, Map<String, String> environment, Path directory, Duration timeout, Guard guard) throws Exception { // Долгие операции периодически контролируют свободное место.
        return process(arguments, environment, directory, timeout, guard, null); // Без отдельного файла очищенный вывод остаётся в исключении.
    } // Конец запуска без пути аварийного журнала.
    static Result process(List<String> arguments, Map<String, String> environment, Path directory, Duration timeout, Guard guard, Path failureLog) throws Exception { // При аварийном завершении сохраняем также накопленный вывод.
        guard.verify(); // Не запускаем новую записывающую команду при уже исчерпанном резерве.
        ProcessBuilder builder = new ProcessBuilder(arguments).directory(directory.toFile()).redirectErrorStream(true); // stderr сохраняется вместе со stdout.
        builder.environment().putAll(environment); // Передаём только явные инфраструктурные переопределения.
        Process child = builder.start(); // Пароли не передаются в аргументах процессов.
        ByteArrayOutputStream output = new ByteArrayOutputStream(); // Не создаём временный файл с неочищенными логами.
        Thread reader = Thread.ofVirtual().start(() -> { // Чтение не блокирует ожидание процесса и timeout.
            try (var stream = child.getInputStream()) { // Поток закрывается при завершении дочерней команды.
                byte[] buffer = new byte[8192]; // Читаем вывод небольшими порциями.
                int count; // Количество байтов очередной порции.
                while ((count = stream.read(buffer)) != -1) { // Дочитываем поток даже после заполнения буфера.
                    synchronized (output) { if (output.size() < 8 * 1024 * 1024) { output.write(buffer, 0, Math.min(count, 8 * 1024 * 1024 - output.size())); } } // Ограничиваем память восемью МиБ на команду.
                } // Конец чтения вывода.
            } catch (IOException ignored) { /* Закрытие потока после принудительной остановки ожидаемо. */ } // Исходная ошибка процесса сохраняется в его коде.
        }); // Виртуальный поток не требует отдельного пула.
        Exception failure = null; // Исходный тип ошибки должен сохраниться для вызывающего кода.
        try { // Прерывание Java также должно остановить дочерние Docker-команды.
            long end = System.nanoTime() + timeout.toNanos(); // Монотонные часы не зависят от изменения системного времени.
            while (!child.waitFor(Math.min(2000, Math.max(1, (end - System.nanoTime()) / 1_000_000)), TimeUnit.MILLISECONDS)) { // Проверяем ресурсы до двух секунд между опросами.
                guard.verify(); // При исчерпании резерва finally остановит дочерний процесс.
                if (System.nanoTime() >= end) { throw new IllegalStateException("Таймаут команды " + String.join(" ", arguments)); } // Общий срок не продлевается повторным waitFor.
            } // При успехе сохраняем код процесса.
            guard.verify(); // Быстрая завершившаяся команда тоже могла израсходовать дисковый резерв.
            reader.join(5000); // Даём потоку дочитать последние сообщения.
            synchronized (output) { return new Result(child.exitValue(), output.toString(StandardCharsets.UTF_8)); } // Маскирование выполняется перед публикацией результата.
        } catch (Exception aborted) { failure = aborted; throw aborted; } // Не подменяем InterruptedException или PermanentFailure другим типом.
        finally { // Выполняется и при InterruptedException.
            if (child.isAlive()) { // Ошибка перечисления потомков не должна помешать остановке самой команды.
                try { child.descendants().forEach(ProcessHandle::destroyForcibly); } // Останавливаем дочерние процессы команды, когда ОС разрешает их перечислить.
                catch (RuntimeException cleanup) { if (failure != null) { failure.addSuppressed(cleanup); } else { throw cleanup; } } // Ошибка очистки не подменяет исходный отказ команды.
                finally { child.destroyForcibly(); } // Сам процесс останавливается также при недоступном списке потомков.
            } // Конец остановки зависшей команды.
            if (failure != null) { // После остановки дочитываем вывод прежде, чем передать ошибку вызывающему коду.
                boolean interrupted = Thread.interrupted() || failure instanceof InterruptedException; // Временно снимаем флаг для завершения чтения и записи журнала.
                try { child.waitFor(5, TimeUnit.SECONDS); reader.join(5000); } // Оба ожидания ограничены и не запускают команду повторно.
                catch (InterruptedException stopped) { interrupted = true; failure.addSuppressed(stopped); } // Повторное прерывание не скрывает исходную причину.
                try { // Ошибка публикации журнала не должна подменять ошибку команды.
                    String diagnostic; // Неочищенный буфер не выходит из этого метода.
                    synchronized (output) { diagnostic = redact("Команда: " + String.join(" ", arguments) + "\nВывод перед остановкой:\n" + output.toString(StandardCharsets.UTF_8)); } // Маскируем аргументы и накопленные stdout/stderr.
                    failure.addSuppressed(new IOException(diagnostic)); // Вызывающий код получает вывод даже без отдельного файла или при ошибке его записи.
                    if (failureLog != null) { write(failureLog, diagnostic); } // Журнал сохраняется до возможной повторной попытки внешнего polling.
                } catch (IOException logging) { failure.addSuppressed(logging); } // Исходная ошибка остаётся основной и сохраняет ненулевой статус.
                finally { if (interrupted) { Thread.currentThread().interrupt(); } } // Восстанавливаем прерывание для вызывающего кода после записи диагностики.
            } // Конец сохранения вывода аварийно завершённой команды.
        } // Конец жизненного цикла процесса.
    } // Конец запуска команды.
    static String checked(Result result, String stage) { // Ненулевой код не превращается в успех.
        if (result.code() != 0) { throw new IllegalStateException(stage + ": " + redact(result.output())); } // Сохраняем исходную причину отказа.
        return result.output().strip(); // Убираем завершающий перевод строки только у служебных значений.
    } // Конец проверки кода процесса.
    static HttpResponse<String> request(String base, String route, String method, String body, boolean authenticated) throws Exception { // HTTP не использует общие RequestSpecs проекта.
        return request(base, route, method, body, authenticated, method.equals("PUT") ? "text/plain" : "application/json"); // authorized/enabled используют текст, а чтение объектов — JSON.
    } // Конец стандартного запроса.
    static HttpResponse<String> request(String base, String route, String method, String body, boolean authenticated, String mediaType) throws Exception { // Объектные настройки сервера требуют явного JSON при PUT.
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(base + route)).timeout(Duration.ofSeconds(10)).header("Accept", mediaType); // Изменение authorized/enabled возвращает текст, иначе TeamCity отвечает 406.
        if (authenticated) { // Доступ добавляется только к административному API.
            String pair = env("ADMIN_USERNAME", "") + ":" + env("ADMIN_PASSWORD", ""); // Учётные данные остаются в памяти.
            request.header("Authorization", "Basic " + Base64.getEncoder().encodeToString(pair.getBytes(StandardCharsets.UTF_8))); // TeamCity принимает HTTP Basic Authentication.
        } // Конец настройки авторизации.
        request.header("Content-Type", mediaType).method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body)); // Тип тела совпадает с контрактом конкретного endpoint.
        HttpResponse<String> response = HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString()); // Ответ читается отдельным инфраструктурным клиентом.
        if (response.statusCode() == 401 || response.statusCode() == 403) { throw new PermanentFailure("Доступ запрещён: HTTP " + response.statusCode() + " для " + route); } // Неверный пароль не повторяется до deadline.
        return response; // Временные коды обрабатывает вызывающее условие ожидания.
    } // Конец HTTP-запроса.
    interface Probe { boolean ready() throws Exception; } // Проверка может сообщить временную ошибку соединения.
    static void await(String stage, long deadline, Probe probe) throws Exception { // Общий механизм polling с единым сроком.
        String last = "условие ещё не выполнено"; // Причина доступна даже без HTTP-ответа.
        while (System.currentTimeMillis() < deadline) { // Все повторные попытки используют один deadline.
            try { if (probe.ready()) { return; } } // Успех возвращается только при выполненном условии.
            catch (PermanentFailure failure) { throw failure; } // Постоянные ошибки доступа завершаются немедленно.
            catch (InterruptedException interrupted) { throw interrupted; } // Сигнал остановки не превращается в повторную попытку.
            catch (Exception temporary) { last = temporary.getClass().getSimpleName() + ": " + temporary.getMessage(); } // Сохраняем последнюю наблюдаемую причину.
            Thread.sleep(Math.min(2000, Math.max(1, deadline - System.currentTimeMillis()))); // Интервал опроса составляет до двух секунд.
        } // Конец ограниченного ожидания.
        throw new IllegalStateException("Таймаут: " + stage + "; последнее состояние: " + redact(last)); // Ошибка пригодна для диагностики и статуса CI.
    } // Конец механизма ожидания.
} // Конец общих инфраструктурных механизмов.
