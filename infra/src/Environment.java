import java.io.StringReader; // Чтение сохранённых несекретных параметров запуска.
import java.io.StringWriter; // Формирование служебного properties-файла.
import java.nio.channels.FileChannel; // Блокировка одного стенда между процессами.
import java.nio.channels.FileLock; // Право эксклюзивного управления конкретным проектом.
import java.nio.file.Files; // Файлы конфигурации и диагностики.
import java.nio.file.Path; // Проверяемые пути внутри infra.
import java.nio.file.StandardOpenOption; // Параметры файла блокировки.
import java.nio.file.attribute.PosixFilePermissions; // Права bind-каталогов для пользователей образов.
import java.security.MessageDigest; // Идентификатор владельца инфраструктуры.
import java.time.Duration; // Таймауты Docker-команд.
import java.time.Instant; // Время этапов и записи диагностики.
import java.util.ArrayList; // Изменяемый список аргументов Docker Compose.
import java.util.HexFormat; // Текстовое представление хеша владельца.
import java.util.LinkedHashMap; // Устойчивый порядок полей metadata.
import java.util.List; // Списки сервисов и агентов.
import java.util.Map; // Настройки процессов и JSON-объекты.
import java.util.Properties; // Служебное состояние без паролей.
import java.util.Set; // Допустимые публичные команды.
public final class Environment { // Контроллер жизненного цикла изолированного стенда.
    static volatile boolean shutdownRequested; // Не вызываем System.exit повторно во время уже начавшегося завершения JVM.
    static final List<String> AGENTS = List.of("agent-1", "agent-2", "agent-3"); // Только эти агенты принадлежат ожидаемому стенду.
    static final long GIB = 1024L * 1024 * 1024; // Дисковый резерв задаётся в двоичных гигабайтах.
    static final Set<String> COMMANDS = Set.of("up", "bootstrap", "wait-ready", "check-parallel", "check-ui-build", "collect-logs", "down"); // Проверочная Maven-сборка запускает существующий тест без его изменения.
    final Path infra; // Корневой каталог всей инфраструктурной реализации.
    final String project; // Уникальное имя Compose-проекта.
    final String owner; // Хеш канонического пути infra защищает соседние стенды.
    final Path runtime; // Данные только этого запуска.
    final Path artifacts; // Публикуемая диагностика сохраняется после purge.
    final Properties state = new Properties(); // В состоянии нет логинов, паролей и токенов.
    volatile boolean armed; // Очистка по сигналу разрешена только при работе со своим стендом.
    volatile boolean shuttingDown; // Защита от одновременной очистки из catch и shutdown hook.
    volatile boolean managed; // Подтверждение владения уже записано в свой runtime.
    boolean diskGuardEnabled; // При очистке проверка диска отключается, чтобы освобождение места всегда было возможно.
    String command; // Текущий этап включается в диагностическую сводку.
    Environment(Path location, String runId) throws Exception { // Конструктор ещё не создаёт Docker-ресурсы.
        infra = location.toRealPath(); // Канонический путь не зависит от рабочего каталога оболочки.
        project = projectName(runId); // Значение проверяется до формирования путей и Docker-фильтров.
        owner = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(infra.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8))).substring(0, 24); // Один checkout получает собственную метку владельца.
        runtime = safe(infra.resolve(".runtime").resolve(project)); // Данные всегда находятся внутри infra.
        artifacts = safe(infra.resolve("artifacts").resolve(project)); // Архивируемая диагностика отделена от удаляемых данных.
    } // Конец построения контекста запуска.
    static String projectName(String runId) { // Имена подходят также для Docker DNS и каталогов.
        if (runId.isEmpty()) { return "teamcityproject"; } // Понятное имя локальной группы по умолчанию.
        if (!runId.matches("[a-z0-9][a-z0-9_-]{0,70}")) { throw new IllegalArgumentException("TESTOPS_RUN_ID: допустимы 1–71 символ a-z, 0-9, _ и -"); } // Исключаем пути, подстановки и произвольные Docker-фильтры.
        return "teamcityproject-" + runId; // Префикс принадлежит только этой инфраструктуре.
    } // Конец формирования имени.
    static int parallelism(String value) { // Лимит согласован между Selenoid и JUnit.
        if (!value.matches("[1-6]")) { throw new IllegalArgumentException("UI_PARALLELISM должен быть целым числом от 1 до 6"); } // Недопустимое значение не заменяется молча шестью.
        return Integer.parseInt(value); // После проверки преобразование безопасно.
    } // Конец проверки лимита браузеров.
    static boolean keepOnFailure(String value, boolean githubActions) { // Локальное сохранение не должно отменять обязательную очистку CI.
        if (!Set.of("true", "false").contains(value)) { throw new IllegalArgumentException("TESTOPS_KEEP_ON_FAILURE должен быть true или false"); } // Опечатка не меняет политику удаления молча.
        return !githubActions && Boolean.parseBoolean(value); // В GitHub Actions автоматическое сохранение стенда запрещено.
    } // Конец проверки политики завершения при ошибке.
    static boolean sameVersion(String expected, String actual) { // REST TeamCity добавляет к версии номер сборки в скобках.
        return actual.equals(expected) || actual.startsWith(expected + " ("); // Граница не позволяет принять 2026.2.20 вместо 2026.2.2.
    } // Конец проверки версии сервера.
    static long minimumFreeBytes(String value) { // Оператор может явно выбрать резерв по измерениям своего runner.
        if (!value.matches("[1-9][0-9]{0,3}") || Integer.parseInt(value) > 1024) { throw new IllegalArgumentException("TESTOPS_MIN_FREE_GIB должен быть целым числом от 1 до 1024"); } // Нулевой резерв и переполнение не допускаются.
        return Long.parseLong(value) * GIB; // По умолчанию используется резерв восемь ГиБ.
    } // Конец проверки настройки свободного места.
    static void requireDiskSpace(long available, long reserve, long extra) { // Отдельная функция проверяется без заполнения настоящего диска.
        if (available < reserve + extra) { throw new InfraSupport.PermanentFailure(String.format(java.util.Locale.ROOT, "Недостаточно места: свободно %.1f ГиБ, нужно %.1f ГиБ (резерв %.1f и ещё %.1f на отсутствующие образы)", available / (double) GIB, (reserve + extra) / (double) GIB, reserve / (double) GIB, extra / (double) GIB)); } // До загрузок или новых контейнеров возвращаем понятный отказ.
    } // Конец проверки достаточности дискового резерва.
    void checkDiskSpace() throws Exception { // Проверяется физический диск каталога infra, в том числе рост Docker.raw на Mac.
        long available = Files.getFileStore(infra).getUsableSpace(); // Не принимаем виртуальный максимальный размер Docker.raw за свободное место.
        state.setProperty("workspaceFreeBytes", Long.toString(available)); // Измерение доступно в итоговой диагностике.
        requireDiskSpace(available, Long.parseLong(state.getProperty("minFreeBytes", Long.toString(8 * GIB))), 0); // Минимум не снижается автоматически ради успешного прогона.
    } // Конец текущей проверки диска.
    String setting(String key, String fallback) throws Exception { // Поддерживаем только несекретные параметры из .env.
        String external = System.getenv(key); if (external != null && !external.isBlank()) { return external; } // Окружение CI имеет наивысший приоритет.
        Path file = safe(infra.resolve(".env")); // Не выполняем .env как shell-код и не следуем символической ссылке.
        if (Files.exists(file)) { // Локальный файл необязателен: значения по умолчанию уже согласованы.
            for (String line : Files.readAllLines(file)) { // Значения паролей не используются и не выводятся.
                String[] pair = line.strip().replaceFirst("^export\\s+", "").split("=", 2); // Разрешаем стандартную форму KEY=value.
                if (pair.length == 2 && pair[0].strip().equals(key)) { String value = pair[1].split("\\s+#", 2)[0].strip(); if (value.length() >= 2 && ((value.startsWith("\"") && value.endsWith("\"")) || (value.startsWith("'") && value.endsWith("'")))) { value = value.substring(1, value.length() - 1); } return value; } // Комментарий example не становится частью версии или числа сессий.
            } // Конец поиска разрешённого параметра.
        } // Отсутствие ключа не является ошибкой.
        return fallback; // Повторный запуск сохраняет ранее выбранное значение.
    } // Конец чтения локального параметра.
    Path safe(Path candidate) throws Exception { // Запрещаем выход через символические ссылки в рабочих каталогах.
        Path path = candidate.toAbsolutePath().normalize(); // Убираем относительные сегменты пути.
        if (!path.startsWith(infra) || path.equals(infra)) { throw new IllegalArgumentException("Путь выходит за пределы infra: " + path); } // Сам infra удалять также запрещено.
        Path current = infra; // Проверяем каждый существующий компонент пути.
        for (Path part : infra.relativize(path)) { current = current.resolve(part); if (Files.isSymbolicLink(current)) { throw new IllegalArgumentException("Символическая ссылка запрещена: " + current); } } // Не следуем ссылке на личные данные.
        return path; // Используется только проверенный путь.
    } // Конец проверки файлового пути.
    public static void main(String[] args) { // Публичный вход инфраструктурного CLI.
        int code = 0; // Успех возвращается только после завершения всех проверок команды.
        try { // Ошибки конфигурации также преобразуются в ненулевой статус.
            if (args.length == 0 || !COMMANDS.contains(args[0]) || args.length > 2 || (args.length == 2 && !(args[0].equals("down") && args[1].equals("--purge")))) { throw new IllegalArgumentException("Неизвестная команда или аргументы; используйте ./infra/env.sh help"); } // Не игнорируем опечатки оператора.
            Environment environment = current(); // CLI и проверка отказов используют одинаковое определение окружения.
            environment.execute(args[0], args.length == 2); // Второй аргумент может означать только явный purge.
        } catch (Exception failure) { String reason = shutdownRequested ? "Команда прервана сигналом; состояние стенда сохранено в диагностике" : (failure.getMessage() == null ? failure.getClass().getSimpleName() : failure.getMessage()); System.err.println(InfraSupport.redact("ОШИБКА: " + reason)); code = 1; } // Прерывание сообщает причину без ложного обещания удалить постоянный локальный стенд.
        if (!shutdownRequested) { System.exit(code); } // При сигнале shutdown hook ждёт возврата main без повторного System.exit.
    } // Конец публичного входа.
    static Environment current() throws Exception { // Один источник имени и пути для обычного CLI и реальной приёмки отказов.
        String run = InfraSupport.env("TESTOPS_RUN_ID", ""); // Явное имя позволяет поднять несколько локальных стендов.
        if (InfraSupport.env("GITHUB_ACTIONS", "false").equals("true")) { run = InfraSupport.env("GITHUB_RUN_ID", "") + "-" + InfraSupport.env("GITHUB_RUN_ATTEMPT", ""); if (!run.matches("[0-9]+-[0-9]+")) { throw new IllegalArgumentException("GitHub Actions должен передать GITHUB_RUN_ID и GITHUB_RUN_ATTEMPT"); } } // Каждая попытка CI получает отдельный проект.
        return new Environment(Path.of(System.getProperty("testops.infra")), run); // Путь задаётся инфраструктурной оболочкой.
    } // Конец выбора текущего окружения.
    void execute(String operation, boolean purge) throws Exception { // Все команды одного стенда выполняются последовательно.
        command = operation; // Название текущего этапа записывается в metadata.
        if (!InfraSupport.env("ADMIN_PASSWORD", "").isBlank() && !InfraSupport.env("ADMIN_USERNAME", "").isBlank()) { InfraSupport.credentials(); } // Диагностика умеет маскировать переданные секреты и без bootstrap.
        Path locks = safe(infra.resolve(".runtime")); // Блокировки лежат вне удаляемого каталога запуска.
        Files.createDirectories(locks); // Создание каталога не затрагивает контейнеры.
        try (FileChannel channel = FileChannel.open(locks.resolve(project + ".lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE); FileLock lock = channel.tryLock()) { // Соседние проекты блокируют только собственные команды.
            if (lock == null) { throw new IllegalStateException("Другой процесс уже управляет " + project); } // При занятой блокировке чужой процесс не останавливаем.
            load(); // Загружаем состояние, проверяя владельца каталога.
            if (!operation.equals("up") && !Files.exists(runtime.resolve("state.properties"))) { if (operation.equals("down")) { System.out.println("Стенд уже остановлен: " + project); return; } throw new IllegalStateException("Сначала выполните up для " + project); } // down без прежнего запуска остаётся безопасным.
            if (Set.of("bootstrap", "wait-ready", "check-parallel", "check-ui-build").contains(operation)) { InfraSupport.credentials(); } // Ошибка отсутствующих секретов обнаруживается до изменения сервера.
            if (!Set.of("collect-logs", "down").contains(operation)) { state.setProperty("keepOnFailure", Boolean.toString(keepOnFailure(InfraSupport.env("TESTOPS_KEEP_ON_FAILURE", state.getProperty("keepOnFailure", Boolean.toString(project.equals("teamcityproject")))), InfraSupport.env("GITHUB_ACTIONS", "false").equals("true")))); } // Стандартный локальный стенд сохраняется; отдельные временные запуски по умолчанию очищаются, выбранная политика записывается в состояние.
            Thread main = Thread.currentThread(); // Shutdown hook прерывает ожидание основной команды.
            Thread hook = new Thread(() -> { if (armed && managed) { shutdownRequested = true; shuttingDown = true; main.interrupt(); try { main.join(120_000); } catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); } } }, "testops-cleanup"); // Очистку выполняет основной поток под прежней блокировкой, hook только ждёт её завершения.
            Runtime.getRuntime().addShutdownHook(hook); // SIGKILL не позволяет выполнить Java-код и обрабатывается завершающим шагом CI.
            long started = System.currentTimeMillis(); // Начало текущего этапа.
            try { // Исходная ошибка команды не подменяется ошибкой очистки.
                armed = !Set.of("collect-logs", "down").contains(operation); // Для остановки повторный shutdown hook не нужен.
                diskGuardEnabled = armed; // Остановка и диагностика должны работать даже на почти полном диске.
                if (managed) { prepareReadinessRetry(operation); state.setProperty("lastStage", operation); state.setProperty("lastStatus", "running"); state.setProperty("status." + operation, "running"); state.setProperty("startedAt." + operation, Instant.now().toString()); if (Set.of("bootstrap", "wait-ready").contains(operation)) { state.setProperty("ready", "false"); } save(); } // Предыдущее состояние проверяется до записи running; завершённый отказ не отнимает срок новой попытки.
                switch (operation) { // Каждая публичная команда имеет одну ответственность.
                    case "up" -> up(); // Запускаем только сервер и браузерный менеджер.
                    case "bootstrap" -> bootstrap(); // Настраиваем сервер и запускаем агентов.
                    case "wait-ready" -> ready(); // Проверяем без изменения состояния агентов.
                    case "check-parallel" -> checkParallel(); // Удерживаем все проверочные сессии одновременно.
                    case "check-ui-build" -> checkUiBuild(); // Для приёмки используем существующий Maven UI-сценарий Хавы.
                    case "collect-logs" -> collectLogs(); // Архивируем доступную диагностику.
                    case "down" -> down(purge); // Останавливаем только принадлежащие запуску ресурсы.
                    default -> throw new IllegalArgumentException("Неизвестная команда"); // Защита от случайного расширения switch.
                } // Конец выполнения выбранной команды.
                if (owned()) { state.setProperty("lastStage", operation); state.setProperty("lastStatus", "passed"); state.setProperty("lastDurationMs", Long.toString(System.currentTimeMillis() - started)); state.setProperty("durationMs." + operation, state.getProperty("lastDurationMs")); state.setProperty("status." + operation, "passed"); if (Files.exists(runtime.resolve("state.properties"))) { save(); } else { summary(exports()); } } // После purge обновляем только артефакт, не воссоздавая удалённые данные.
                System.out.println("ГОТОВО: " + operation + " · " + project); // Понятное сообщение для локального запуска и CI.
            } catch (Exception failure) { // Ошибка любого подготовительного этапа сохраняется в артефактах.
                Thread.interrupted(); // Сбрасываем флаг прерывания, чтобы диагностические Docker-команды смогли завершиться.
                if (Set.of("bootstrap", "wait-ready").contains(operation)) { state.remove("deadline"); } // После завершившейся ошибки новая попытка получает собственный бюджет, в том числе после collect-logs.
                if (managed && owned()) { String reason = shuttingDown ? "Команда прервана сигналом" : failure.getClass().getSimpleName() + ": " + failure.getMessage(); state.setProperty("lastStage", operation); state.setProperty("lastStatus", "failed"); state.setProperty("lastError", InfraSupport.redact(reason)); state.setProperty("lastDurationMs", Long.toString(System.currentTimeMillis() - started)); state.setProperty("durationMs." + operation, state.getProperty("lastDurationMs")); state.setProperty("status." + operation, "failed"); try { save(); } catch (Exception secondary) { failure.addSuppressed(secondary); } if (armed) { emergencyCleanup(reason); } } // Ошибка записи диагностики не отменяет остановку и не подменяет исходный отказ.
                throw failure; // Вызывающая оболочка получает ненулевой код.
            } finally { armed = false; try { Runtime.getRuntime().removeShutdownHook(hook); } catch (IllegalStateException ignored) { /* JVM уже завершает работу. */ } } // Успешная команда не останавливает стенд при выходе Java.
        } // Файловая блокировка освобождается после всей обработки команды.
    } // Конец выполнения этапа.
    void load() throws Exception { // Читаем только собственное несекретное состояние.
        Path file = safe(runtime.resolve("state.properties")); // Отсекаем подмену файла символической ссылкой.
        if (Files.exists(file)) { state.load(new StringReader(Files.readString(file))); if (!owner.equals(state.getProperty("owner")) || !project.equals(state.getProperty("project"))) { throw new IllegalStateException("Каталог запуска принадлежит другому владельцу"); } managed = true; } // Совпадения имени недостаточно для очистки.
    } // Конец загрузки состояния.
    boolean owned() { return owner.equals(state.getProperty("owner")) && project.equals(state.getProperty("project")); } // Используется перед диагностикой и удалением.
    Map<String, String> composeEnvironment() { // Служебные значения имеют приоритет над .env Compose.
        return Map.of("COMPOSE_PROJECT_NAME", project, "TESTOPS_OWNER", owner, "TESTOPS_RUNTIME_DIR", runtime.toString(), "TESTOPS_NETWORK", project + "_default", "TEAMCITY_VERSION", state.getProperty("version", "2026.2.2"), "UI_PARALLELISM", state.getProperty("parallelism", "6")); // Секреты в Compose не передаются как настройки сервисов.
    } // Конец окружения Docker Compose.
    Path commandFailureLog() throws Exception { // Каждый аварийный запуск получает отдельный журнал внутри своего проекта.
        return safe(artifacts.resolve("command-failure-" + java.util.UUID.randomUUID() + ".log")); // Повторные попытки не перезаписывают уже сохранённые сообщения.
    } // Конец выбора пути аварийного вывода команды.
    InfraSupport.Result docker(String... arguments) throws Exception { // Команды Docker получают отдельный timeout.
        List<String> all = new ArrayList<>(List.of("docker")); all.addAll(List.of(arguments)); // Аргументы передаются без shell.
        return InfraSupport.process(all, composeEnvironment(), infra, Duration.ofMinutes(5), () -> { if (diskGuardEnabled) { checkDiskSpace(); } }, commandFailureLog()); // Длительные загрузки контролируют резерв и сохраняют вывод при аварийной остановке.
    } // Конец вызова Docker.
    InfraSupport.Result compose(String... arguments) throws Exception { // Все вызовы явно используют один файл и проект.
        return composeWithin(System.currentTimeMillis() + 10 * 60_000L, arguments); // Долгая сборка образа ограничена десятью минутами.
    } // Конец стандартного вызова Compose.
    InfraSupport.Result composeWithin(long deadline, String... arguments) throws Exception { // Bootstrap и readiness передают общий оставшийся бюджет.
        long remaining = deadline - System.currentTimeMillis(); if (remaining <= 0) { throw new IllegalStateException("Истёк deadline до команды Compose"); } // Не начинаем новый долгий шаг после общего срока.
        List<String> all = new ArrayList<>(List.of("docker", "compose", "--project-name", project, "--file", infra.resolve("docker-compose.yml").toString())); all.addAll(List.of(arguments)); // Не подхватываем случайный override из рабочей директории.
        return InfraSupport.process(all, composeEnvironment(), infra, Duration.ofMillis(Math.min(remaining, 10 * 60_000L)), () -> { if (diskGuardEnabled) { checkDiskSpace(); } }, commandFailureLog()); // Вывод build/up/exec сохраняется и при таймауте или отказе дискового guard.
    } // Конец вызова Compose.
    void preflight() throws Exception { // Проверяем среду до создания контейнеров.
        if (Runtime.version().feature() < 21) { throw new IllegalStateException("Нужна Java 21 или новее"); } // Утилита использует API Java 21.
        String version = InfraSupport.checked(docker("compose", "version", "--short"), "Docker Compose недоступен"); // Поддерживается современный плагин docker compose.
        if (!version.matches("v?[2-9]\\..*")) { throw new IllegalStateException("Нужен Docker Compose v2 или новее"); } // Legacy docker-compose не используется.
        Map<String, Object> info = InfraSupport.object(InfraSupport.checked(docker("info", "--format", "{{json .}}"), "Docker Engine недоступен")); // Получаем реальные ресурсы Docker, включая VM Docker Desktop.
        if (!"linux".equals(info.get("OSType"))) { throw new IllegalStateException("Docker должен запускать Linux-контейнеры"); } // Образы стенда рассчитаны на Linux.
        String id = String.valueOf(info.get("ID")); // Идентификатор защищает от случайного переключения Docker daemon.
        if (state.containsKey("dockerId") && !state.getProperty("dockerId").equals(id)) { throw new IllegalStateException("Docker daemon изменился; используйте исходный Docker context"); } // Не выполняем операции над одноимённым чужим стендом.
        state.setProperty("dockerId", id); state.setProperty("architecture", String.valueOf(info.get("Architecture"))); state.setProperty("cpus", String.valueOf(info.get("NCPU"))); state.setProperty("memoryBytes", String.valueOf(info.get("MemTotal"))); // Измерения попадут в несекретную сводку.
        System.out.println("Docker: " + info.get("Architecture") + ", CPU=" + info.get("NCPU") + ", RAM=" + info.get("MemTotal") + "; Compose=" + version); // Нехватка ресурсов не скрывается снижением параллельности.
    } // Конец проверки машины.
    void assertOwnership() throws Exception { // Проверяем метки реальных ресурсов, а не только локальный файл.
        if (!owned()) { throw new IllegalStateException("Нет подтверждённого владельца стенда"); } // Чужие ресурсы не изменяются.
        String ids = InfraSupport.checked(docker("ps", "-aq", "--filter", "label=com.docker.compose.project=" + project), "Не удалось проверить ресурсы"); // Находим все контейнеры одноимённого проекта.
        for (String id : ids.lines().filter(line -> !line.isBlank()).toList()) { String label = InfraSupport.checked(docker("inspect", "--format", "{{index .Config.Labels \"testops.owner\"}}", id), "Не удалось проверить контейнер"); if (!owner.equals(label)) { throw new IllegalStateException("Чужой контейнер в проекте " + project + ": " + id); } } // Совпадение имени Compose не даёт права удаления.
        InfraSupport.Result network = docker("network", "inspect", "--format", "{{index .Labels \"testops.owner\"}}", project + "_default"); // Проверяем также одноимённую сеть.
        if (network.code() == 0 && !network.output().strip().equals(owner)) { throw new IllegalStateException("Сеть принадлежит другому владельцу: " + project + "_default"); } // Не подключаемся к чужой сети.
    } // Конец проверки владельца Docker-ресурсов.
    List<BrowserCatalog.Browser> browsers() { // Последующие команды используют сохранённый набор, а не случайные переменные текущей оболочки.
        return BrowserCatalog.selected(state.getProperty("browsers", "chrome")); // Старый локальный стенд мигрирует на Chrome через явный up.
    } // Конец чтения выбранного набора.
    void prepareBrowsers() throws Exception { // Загружаем только выбранные образы после общей проверки дискового резерва.
        for (BrowserCatalog.Browser browser : browsers()) { // Оба браузера используют готовые официальные образы.
            if (docker("image", "inspect", browser.image()).code() != 0) { // Существующий полный тег используется из кеша Docker.
                InfraSupport.write(artifacts.resolve(browser.name() + "-pull.log"), InfraSupport.checked(docker("pull", browser.image()), "Не удалось скачать " + browser.name())); // Выбираем архитектуру текущего Docker Engine.
            } // Конец подготовки одного браузерного образа.
        } // После завершения каждый включённый профиль имеет доступный образ.
    } // Конец подготовки образов.
    void up() throws Exception { // Подготовка отдельного окружения начинается с проверки настроек.
        state.setProperty("minFreeBytes", Long.toString(minimumFreeBytes(setting("TESTOPS_MIN_FREE_GIB", state.getProperty("minFreeGiB", "8"))))); state.setProperty("minFreeGiB", Long.toString(Long.parseLong(state.getProperty("minFreeBytes")) / GIB)); checkDiskSpace(); // Проверяем резерв до любых записывающих операций Docker.
        int sessions = parallelism(setting("UI_PARALLELISM", state.getProperty("parallelism", "6"))); // Новый лимит применяется только через явный up.
        if (InfraSupport.env("GITHUB_ACTIONS", "false").equals("true") && sessions != 6) { throw new IllegalArgumentException("Канонический CI-прогон требует UI_PARALLELISM=6"); } // Локальное уменьшение не переносится незаметно в CI.
        String release = setting("TEAMCITY_VERSION", state.getProperty("version", "2026.2.2")); // Поддерживаем также локальный .env.example с комментариями.
        if (!release.matches("[a-zA-Z0-9._-]+")) { throw new IllegalArgumentException("Недопустимый TEAMCITY_VERSION"); } // Исключаем подстановки и неожиданные имена образов.
        List<BrowserCatalog.Browser> chosen = BrowserCatalog.selected(setting("TESTOPS_BROWSERS", state.getProperty("browsers", "chrome"))); // Проверяем набор до создания или загрузки ресурсов.
        preflight(); // Существующее состояние также проверяется относительно Docker daemon.
        state.setProperty("owner", owner); state.setProperty("project", project); state.setProperty("version", release); state.setProperty("parallelism", Integer.toString(sessions)); state.setProperty("ready", "false"); // Фиксируем только несекретные параметры.
        assertOwnership(); // Проверяем отсутствие конфликтующих контейнеров и сети до их запуска.
        Files.createDirectories(runtime); Files.createDirectories(artifacts); // Каталоги принадлежат только этому запуску.
        for (String dir : List.of("data", "server-logs", "browser-logs", "agent-1/conf", "agent-1/logs", "agent-2/conf", "agent-2/logs", "agent-3/conf", "agent-3/logs")) { Path path = safe(runtime.resolve(dir)); Files.createDirectories(path); Files.setPosixFilePermissions(path, PosixFilePermissions.fromString("rwxrwxrwx")); } // Только свежие bind-каталоги доступны пользователям официальных образов с UID 1000.
        state.setProperty("browsers", String.join(",", chosen.stream().map(BrowserCatalog.Browser::name).toList())); state.setProperty("browserImage", BrowserCatalog.CHROME.image()); // Версии и выбранный набор попадут в несекретную сводку.
        InfraSupport.writeJson(runtime.resolve("browsers.json"), BrowserCatalog.configuration(chosen)); // Комментарии находятся в генераторе, JSON остаётся валидным.
        save(); // Маркер владельца появляется до первой мутации Docker.
        InfraSupport.checked(compose("config", "--quiet"), "Некорректный Compose"); // Проверка конфигурации предшествует загрузке образов.
        Map<String, Long> estimates = new LinkedHashMap<>(); estimates.put("jetbrains/teamcity-server:" + release, 5 * GIB); estimates.put("jetbrains/teamcity-agent:" + release + "-linux-sudo", 4 * GIB); estimates.put("aerokube/selenoid:1.11.3", GIB / 8); // Оценка отсутствующих фиксированных образов учитывает распаковку и округлена вверх.
        for (BrowserCatalog.Browser browser : chosen) { estimates.put(browser.image(), browser.budgetGiB() * GIB); } // Консервативная оценка учитывает только выбранные браузеры; общий резерв не снижается.
        if (List.of(InfraSupport.env("COMPOSE_PROFILES", "").split(",")).contains("debug")) { estimates.put("aerokube/selenoid-ui:1.10.11", GIB / 8); } // Необязательный интерфейс тоже учитывается до загрузки.
        long missing = 0; for (var image : estimates.entrySet()) { if (docker("image", "inspect", image.getKey()).code() != 0) { missing += image.getValue(); } } // Уже закешированные образы не считаются повторной полной копией.
        state.setProperty("missingImagesBudgetBytes", Long.toString(missing)); requireDiskSpace(Files.getFileStore(infra).getUsableSpace(), Long.parseLong(state.getProperty("minFreeBytes")), missing); // Недостаток места обнаруживается до частичной загрузки гигабайтов.
        prepareBrowsers(); // Новые Chrome и Firefox не требуют собственного слоя Dockerfile.
        String oldSelenoid = InfraSupport.checked(compose("ps", "-q", "selenoid"), "Не удалось определить прежний Selenoid"); // Только уже работающий менеджер мог закешировать прежний browsers.json.
        InfraSupport.write(artifacts.resolve("compose-up.log"), InfraSupport.checked(compose("up", "--detach", "teamcity", "selenoid"), "Не удалось запустить сервер и Selenoid")); // Агенты пока не запускаются, чтобы не ждать настройки сервера циклически.
        String currentSelenoid = InfraSupport.checked(compose("ps", "-q", "selenoid"), "Не удалось определить текущий Selenoid"); // Новый контейнер читает конфигурацию при старте самостоятельно.
        if (!oldSelenoid.isBlank() && oldSelenoid.equals(currentSelenoid)) { InfraSupport.write(artifacts.resolve("browser-config-reload.log"), InfraSupport.checked(docker("kill", "--signal", "HUP", currentSelenoid), "Не удалось перечитать профиль браузеров")); } // Документированный SIGHUP обновляет настройки работающего собственного Selenoid без пересоздания группы.
        state.setProperty("baseUrl", published("teamcity", "8111")); state.setProperty("remote", published("selenoid", "4444") + "/wd/hub"); // Определяем свободные порты, назначенные Docker.
        if (List.of(InfraSupport.env("COMPOSE_PROFILES", "").split(",")).contains("debug")) { InfraSupport.checked(compose("up", "--detach", "selenoid-ui"), "Не удалось запустить Selenoid UI"); state.setProperty("selenoidUi", published("selenoid-ui", "8080")); } // Локальное наблюдение включается явно.
        state.remove("deadline"); save(); // Следующий bootstrap начинает новый общий бюджет ожидания.
        System.out.println("Адреса: " + runtime.resolve("environment.env")); // Показываем точку подключения последующих шагов.
    } // Конец запуска основных сервисов.
    String published(String service, String port) throws Exception { // Внешний адрес извлекается из фактической конфигурации Docker.
        String binding = InfraSupport.checked(compose("port", service, port), "Нет опубликованного порта " + service); // Фиксированные порты личного стенда не используются.
        if (!binding.matches("127\\.0\\.0\\.1:[0-9]+")) { throw new IllegalStateException("Неожиданная публикация порта: " + binding); } // Не передаём тестам случайный внешний адрес.
        return "http://" + binding; // Корневой адрес без API-суффикса.
    } // Конец определения опубликованного адреса.
    void prepareReadinessRetry(String operation) { // Поддерживаем также неуспешное состояние, сохранённое прежней версией утилиты.
        if (!operation.equals("wait-ready")) { return; } // Начало других стадий не меняет общий бюджет готовности.
        boolean failed = "failed".equals(state.getProperty("lastStatus")) && Set.of("bootstrap", "wait-ready").contains(state.getProperty("lastStage", "")); // Непосредственный повтор совместим и со старым сохранённым состоянием.
        Instant bootstrapStart = Instant.parse(state.getProperty("startedAt.bootstrap", Instant.MIN.toString())); // Учитываем новое успешное bootstrap после старой ошибки readiness.
        Instant readinessStart = Instant.parse(state.getProperty("startedAt.wait-ready", Instant.MIN.toString())); // Диагностические команды не стирают время последней попытки подготовки.
        String latest = readinessStart.isBefore(bootstrapStart) ? "bootstrap" : "wait-ready"; // Сравниваем только стадии, которым принадлежит общий бюджет.
        if (failed || "failed".equals(state.getProperty("status." + latest))) { state.remove("deadline"); } // После collect-logs повтор ошибки тоже получает новый бюджет; успешный bootstrap его сохраняет.
    } // Конец подготовки самостоятельной попытки readiness.
    long deadline(boolean restart) throws Exception { // Bootstrap и первый wait-ready используют общий срок.
        if (restart || !state.containsKey("deadline")) { state.setProperty("deadline", Long.toString(System.currentTimeMillis() + 15 * 60_000L)); save(); } // Бюджет составляет пятнадцать минут.
        return Long.parseLong(state.getProperty("deadline")); // Отдельные повторные попытки бюджет не продлевают.
    } // Конец работы с общим deadline.
    void bootstrap() throws Exception { // Подготовка изменяет только свой сервер и ожидаемых агентов.
        preflight(); assertOwnership(); // Сверяем daemon и владельца до административных операций.
        long end = deadline(true); // Начинаем общий срок первоначальной настройки и readiness.
        InfraSupport.await("доступность Selenoid", end, () -> InfraSupport.request(state.getProperty("remote").replace("/wd/hub", ""), "/status", "GET", null, false).statusCode() == 200); // Мастер настройки также открывается через собственный браузер.
        TeamCityBootstrap.configure(state.getProperty("baseUrl"), state.getProperty("remote"), artifacts, end); // Первоначальная настройка вынесена из регрессионных тестов.
        InfraSupport.await("готовность TeamCity после настройки", end, () -> InfraSupport.request(state.getProperty("baseUrl"), "/healthCheck/ready", "GET", null, false).statusCode() == 200); // Агенты стартуют после полной настройки.
        projectPermissions(true); // Тесты назначают роли Project Admin/Viewer и требуют per-project authorization.
        groupPermissions(true); // Удаляем стандартную глобальную роль All Users, иначе Viewer наследует права Developer во всех проектах.
        InfraSupport.write(artifacts.resolve("agents-build.log"), InfraSupport.checked(composeWithin(end, "build", "teamcity-agent-2"), "Не удалось собрать Maven-агента")); // Все три сервиса используют один готовый образ.
        InfraSupport.write(artifacts.resolve("agents-up.log"), InfraSupport.checked(composeWithin(end, "up", "--detach", "--no-build", "teamcity-agent-1", "teamcity-agent-2", "teamcity-agent-3"), "Не удалось запустить агентов")); // depends_on дополнительно проверяет healthcheck сервера.
        InfraSupport.await("подключение и авторизация трёх агентов", end, () -> agents(true)); // Поиск включает ещё не авторизованных агентов.
    } // Конец первоначальной подготовки.
    boolean projectPermissions(boolean prepare) throws Exception { // Readiness проверяет режим доступа без его изменения.
        String route = "/app/rest/server/authSettings"; // Официальный REST endpoint настроек аутентификации TeamCity.
        var response = InfraSupport.request(state.getProperty("baseUrl"), route, "GET", null, true); // Считываем текущие модули, чтобы не заменить их случайными значениями.
        if (response.statusCode() != 200) { throw new IllegalStateException("Настройки прав проектов: HTTP " + response.statusCode()); } // Неполученные настройки не считаются готовыми.
        Map<String, Object> settings = new LinkedHashMap<>(InfraSupport.object(response.body())); // Изменяется только один параметр полученного объекта.
        if (Boolean.parseBoolean(String.valueOf(settings.get("perProjectPermissions")))) { return true; } // Повторный bootstrap не делает лишних записей.
        if (!prepare) { throw new InfraSupport.PermanentFailure("Per-project permissions выключены; выполните bootstrap перед тестами ролей"); } // Readiness не чинит состояние, изменённое тестом.
        settings.put("perProjectPermissions", true); // Professional по умолчанию использует простой режим, несовместимый с назначением проектных ролей.
        var changed = InfraSupport.request(state.getProperty("baseUrl"), route, "PUT", InfraSupport.JSON.toJson(settings), true, "application/json"); // Сохраняем исходные модули и остальные параметры доступа.
        if (changed.statusCode() != 200) { throw new InfraSupport.PermanentFailure("Не удалось включить права проектов: HTTP " + changed.statusCode()); } // Ошибка режима доступа блокирует запуск тестов.
        return projectPermissions(false); // Подтверждаем сохранённое значение отдельным чтением API.
    } // Конец настройки и проверки проектного режима авторизации.
    boolean groupPermissions(boolean prepare) throws Exception { // Проверяем наследуемые права отдельно от индивидуальных ролей тестовых пользователей.
        String route = "/app/rest/userGroups/key:ALL_USERS_GROUP/roles"; // Официальный endpoint ролей встроенной группы всех пользователей.
        var response = InfraSupport.request(state.getProperty("baseUrl"), route, "GET", null, true); // Собственный HTTP-клиент не добавляет подготовку в Swagger Coverage.
        if (response.statusCode() != 200) { throw new IllegalStateException("Роли All Users: HTTP " + response.statusCode()); } // Ошибка чтения не принимается за отсутствие прав.
        var roles = InfraSupport.objects(InfraSupport.object(response.body()).get("role")); // Наследуемые назначения содержат roleId и область scope.
        InfraSupport.writeJson(artifacts.resolve(prepare ? "all-users-roles-before.json" : "all-users-roles.json"), roles); // Сохраняем несекретное доказательство состояния группы.
        if (roles.isEmpty()) { return true; } // Повторный bootstrap не делает лишних административных запросов.
        if (!prepare) { throw new InfraSupport.PermanentFailure("All Users имеет роли: " + InfraSupport.JSON.toJson(roles) + "; тесты ролей требуют отсутствия общих прав"); } // Readiness не меняет права, добавленные пользователем или тестом.
        if (roles.stream().anyMatch(role -> !"PROJECT_DEVELOPER".equals(role.get("roleId")) || !"g".equals(role.get("scope")))) { throw new InfraSupport.PermanentFailure("У All Users найдены нестандартные роли; проверьте настройки стенда перед bootstrap"); } // Не удаляем неизвестные назначения и ручные настройки молча.
        var removed = InfraSupport.request(state.getProperty("baseUrl"), route + "/PROJECT_DEVELOPER/g", "DELETE", null, true); // Удаляем только подтверждённое стандартное глобальное назначение после включения проектных прав.
        if (removed.statusCode() != 204 && removed.statusCode() != 200) { throw new InfraSupport.PermanentFailure("Не удалось удалить стандартную роль All Users: HTTP " + removed.statusCode()); } // Неуспешная настройка блокирует запуск тестов.
        return groupPermissions(false); // Отдельное чтение подтверждает отсутствие унаследованных разрешений.
    } // Конец подготовки и проверки прав встроенной группы.
    boolean agents(boolean prepare) throws Exception { // Readiness использует тот же запрос без изменения состояния.
        var response = InfraSupport.request(state.getProperty("baseUrl"), "/app/rest/agents?locator=defaultFilter:false&fields=agent(id,name,connected,authorized,enabled)", "GET", null, true); // Стандартный фильтр TeamCity скрывает unauthorized-агентов.
        if (response.statusCode() != 200) { throw new IllegalStateException("Список агентов: HTTP " + response.statusCode()); } // Не считаем пустой ответ успехом.
        List<Map<String, Object>> actual = InfraSupport.objects(InfraSupport.object(response.body()).get("agent")); // Читаем состояния конкретных агентов.
        for (String expected : AGENTS) { // Остальные агенты сервера не изменяются.
            List<Map<String, Object>> matches = actual.stream().filter(agent -> expected.equals(agent.get("name"))).toList(); // Совпадение проверяется по полному имени.
            if (matches.size() != 1) { throw new IllegalStateException("Ожидается один " + expected + ", найдено: " + matches.size()); } // Дубли и отсутствие отражаются в причине readiness.
            Map<String, Object> agent = matches.getFirst(); // После проверки количества запись однозначна.
            for (String flag : List.of("authorized", "enabled")) { // Эти статусы можно подготовить через REST API.
                if (prepare && !Boolean.parseBoolean(String.valueOf(agent.get(flag)))) { // Изменять статусы может только bootstrap.
                    String id = String.valueOf(agent.get("id")); // Используем ID записи с проверенным полным именем.
                    if (!id.matches("[0-9]+")) { throw new InfraSupport.PermanentFailure("Некорректный ID агента"); } // Не подставляем произвольный путь из ответа.
                    var changed = InfraSupport.request(state.getProperty("baseUrl"), "/app/rest/agents/id:" + id + "/" + flag, "PUT", "true", true); // Переключаем только authorized либо enabled конкретного агента.
                    if (changed.statusCode() != 200) { throw new InfraSupport.PermanentFailure("Не удалось изменить " + flag + " агента " + expected + ": HTTP " + changed.statusCode()); } // Ошибка записи не скрывается повторными попытками чтения.
                } // Конец изменения одного ожидаемого статуса.
            } // Следующий опрос подтверждает сохранённое состояние.
            if (!List.of("connected", "authorized", "enabled").stream().allMatch(flag -> Boolean.parseBoolean(String.valueOf(agent.get(flag))))) { throw new IllegalStateException(expected + ": connected=" + agent.get("connected") + ", authorized=" + agent.get("authorized") + ", enabled=" + agent.get("enabled")); } // Running не заменяет функциональную готовность агента.
        } // Все три ожидаемых агента найдены и готовы.
        return true; // Дополнительные неизвестные агенты не включаются автоматически.
    } // Конец проверки и подготовки агентов.
    void ready() throws Exception { // Эта команда не меняет авторизацию и включённость агентов.
        preflight(); assertOwnership(); // Не проверяем случайно другой Docker daemon.
        state.setProperty("baseUrl", published("teamcity", "8111")); save(); // После Stop/Start Docker может назначить новый порт тому же контейнеру; обновляем адрес API до запросов.
        long end = deadline(false); // Продолжаем бюджет текущего bootstrap.
        InfraSupport.await("сервер, API и три готовых агента", end, this::serverAndAgentsReady); // Временная инициализация сервера повторно проверяется до общего срока.
        InfraSupport.await("инструменты и доступ build-агента к Git/Maven Central", end, () -> { verifyBuildTools(end); return true; }); // Временная недоступность сети повторно проверяется до общего срока.
        projectPermissions(false); // Проверяем обязательное предусловие тестов ролей без административных изменений.
        groupPermissions(false); // All Users не должна давать доступ к чужим проектам или запуску сборок в обход назначенных ролей.
        state.setProperty("remote", published("selenoid", "4444") + "/wd/hub"); // Адрес менеджера браузеров также мог измениться при обычном Start без пересоздания контейнеров.
        if (state.containsKey("selenoidUi")) { state.setProperty("selenoidUi", published("selenoid-ui", "8080")); } // Обновляем адрес включённого локального интерфейса наблюдения.
        save(); // Следующие команды и environment.env используют текущие адреса, сохраняя прежнюю БД и имена агентов.
        for (BrowserCatalog.Browser browser : browsers()) { // Последовательная readiness работает даже с локальным лимитом одной сессии.
            TeamCityBootstrap.checkBrowsers(state.getProperty("remote"), List.of(browser), artifacts, end, () -> {}); // Один отсутствующий профиль блокирует готовность всего выбранного набора.
            Files.copy(artifacts.resolve("browser-check.json"), artifacts.resolve(browser.name() + "-check.json"), java.nio.file.StandardCopyOption.REPLACE_EXISTING); // Отдельный отчёт сохраняет фактические версии каждого браузера.
        } // Сессия предыдущего профиля закрыта до создания следующего.
        state.setProperty("ready", "true"); state.remove("deadline"); save(); // Последующий самостоятельный wait-ready получает новый бюджет.
    } // Конец проверки готовности.
    boolean serverAndAgentsReady() throws Exception { // Одна итерация проверки без изменения сервера и агентов.
        var health = InfraSupport.request(state.getProperty("baseUrl"), "/healthCheck/ready", "GET", null, false); // Состояние Running контейнера не заменяет готовность приложения.
        if (health.statusCode() != 200) { throw new IllegalStateException("TeamCity ready: HTTP " + health.statusCode()); } // Последний статус попадёт в сообщение о таймауте.
        var server = InfraSupport.request(state.getProperty("baseUrl"), "/app/rest/server", "GET", null, true); // Подтверждаем реальный административный доступ.
        if (server.statusCode() != 200) { throw new IllegalStateException("API сервера: HTTP " + server.statusCode()); } // Временный 503 не объявляется ошибкой версии.
        String actual = String.valueOf(InfraSupport.object(server.body()).get("version")); // TeamCity добавляет номер сборки к версии REST.
        InfraSupport.writeJson(artifacts.resolve("server-version.json"), Map.of("expected", state.getProperty("version"), "actual", actual)); // Сохраняем наблюдаемое значение для ревью.
        if (!sameVersion(state.getProperty("version"), actual)) { throw new InfraSupport.PermanentFailure("Ожидался TeamCity " + state.getProperty("version") + ", API вернул " + actual); } // Чужая patch-версия не считается готовой.
        return agents(false); // Проверяем все три ожидаемых агента без изменения их флагов.
    } // Конец одной итерации readiness.
    void verifyBuildTools(long deadline) throws Exception { // Проверяем требуемые текущему Maven-сценарию инструменты и сеть.
        String repository = InfraSupport.env("TEAMCITY_TEST_GIT_URL", "https://github.com/Zhentos93/teamcity-build-fixture.git"); // Совпадает с example тестовой конфигурации.
        String branch = InfraSupport.env("TEAMCITY_TEST_GIT_BRANCH", "refs/heads/main"); // Ветка fixture задаётся независимо от основной ветки проекта.
        var result = composeWithin(Math.min(deadline, System.currentTimeMillis() + 60_000), "exec", "-T", "teamcity-agent-2", "sh", "-ec", "export GIT_TERMINAL_PROMPT=0; java -version; mvn --version; git --version; git -c http.lowSpeedLimit=1 -c http.lowSpeedTime=10 ls-remote --exit-code \"$1\" \"$2\"; curl -fsSI --max-time 10 https://repo.maven.apache.org/maven2/", "sh", repository, branch); // Нет интерактивного запроса пароля и бесконечного сетевого ожидания Git.
        InfraSupport.write(artifacts.resolve("build-agent-tools.log"), InfraSupport.checked(result, "Build-агент: отсутствуют инструменты или доступ к Git/Maven Central")); // Ошибка инструмента блокирует readiness.
    } // Конец проверки build-агента.
    void checkParallel() throws Exception { // Приёмочная проверка фактической параллельности браузеров.
        preflight(); assertOwnership(); // Сессии создаются только в своём окружении.
        int sessions = parallelism(state.getProperty("parallelism")); // Проверяется сохранённый лимит, применённый при up.
        TeamCityBootstrap.checkBrowsers(state.getProperty("remote"), BrowserCatalog.sessions(browsers(), sessions), artifacts, System.currentTimeMillis() + 15 * 60_000L, this::recordResources); // В смешанном наборе лимит распределяется между браузерами, а ресурсы измеряются до их закрытия.
        InfraSupport.writeJson(artifacts.resolve("parallel-check.json"), Map.of("sessions", sessions, "status", "passed", "at", Instant.now().toString())); // Машинное подтверждение приёмочной проверки.
    } // Конец проверки параллельных браузеров.
    void checkUiBuild() throws Exception { // Не создаёт новый продуктовый тест, а запускает существующий UI-PRJ-02.
        preflight(); assertOwnership(); // Адреса и агент относятся только к собственному стенду.
        if (!"true".equals(state.getProperty("ready"))) { throw new IllegalStateException("Перед проверочной сборкой выполните wait-ready"); } // Не запускаем тесты на неподготовленном окружении.
        if (!Files.isRegularFile(infra.resolve("../src/main/resources/config.properties"))) { throw new IllegalStateException("Хава должна подготовить ресурс config.properties из example перед тестами"); } // Личный файл не читается и не перезаписывается инфраструктурой.
        var result = InfraSupport.process(List.of("mvn", "--batch-mode", "--no-transfer-progress", "-Dtest=teamcity.ui.ProjectAndVcsRootUiTest#adminCanBuildProjectFromGitAndInspectResults", "test"), exports(), infra.getParent(), Duration.ofMinutes(10), this::checkDiskSpace, commandFailureLog()); // При аварийном завершении Maven сохраняется очищенный вывод вместе с исходной ошибкой.
        InfraSupport.write(artifacts.resolve("ui-build-test.log"), result.output()); // Тестовые пароли и заголовки маскируются перед публикацией полного лога.
        if (result.code() != 0) { throw new IllegalStateException("Существующий UI-PRJ-02 завершился с кодом " + result.code() + "; подробности: " + artifacts.resolve("ui-build-test.log")); } // Ошибка продуктового сценария сохраняется отдельно от готовности инфраструктуры.
    } // Конец совместной проверки с тестовой частью.
    void save() throws Exception { // Сохраняет интерфейс для Леры, Хавы и Марии.
        if (!owned()) { return; } // Не создаём metadata для неподтверждённого владельца.
        safe(runtime); safe(artifacts); Files.createDirectories(runtime); Files.createDirectories(artifacts); // Защита также применяется после предыдущих команд.
        StringWriter properties = new StringWriter(); state.store(properties, "Служебное состояние TestOps без секретов"); Files.writeString(runtime.resolve("state.properties"), properties.toString()); // Несекретные идентификаторы не изменяются даже при совпадении с коротким паролем.
        managed = true; // С этого момента ошибки и сигналы могут очищать подтверждённый собственный стенд.
        Map<String, String> exported = exports(); // Формируем один контракт адресов для env и JSON.
        StringBuilder shell = new StringBuilder("# Созданные утилитой несекретные настройки; подключите через source.\n"); // Файл можно загрузить в следующем шаге CI.
        for (var entry : exported.entrySet()) { shell.append("export ").append(entry.getKey()).append("='").append(entry.getValue().replace("'", "'\\''")).append("' # Значение окружения текущего стенда.\n"); } // Shell-экранирование не допускает исполнения значения.
        Files.writeString(runtime.resolve("environment.env"), shell.toString()); // Файл содержит только проверенные адреса и имена, пароль передаётся отдельно через окружение.
        summary(exported); // Мария включает эту сводку в архив прогона.
    } // Конец передачи результатов.
    Map<String, String> exports() { // Несекретный контракт отделён от записи удаляемого runtime.
        Map<String, String> values = new LinkedHashMap<>(); values.put("COMPOSE_PROJECT_NAME", project); values.put("TEAMCITY_BASEURL", state.getProperty("baseUrl", "")); values.put("TEAMCITY_UIBASEURL", "http://teamcity:8111"); values.put("BROWSER_REMOTE", state.getProperty("remote", "")); values.put("AGENT_NAME", "agent-1"); values.put("AGENT_BUILD_NAME", "agent-2"); values.put("UI_PARALLELISM", state.getProperty("parallelism", "6")); values.put("TESTOPS_BROWSERS", state.getProperty("browsers", "chrome")); // Выбор инфраструктурных профилей отделён от параметра BROWSER тестового раннера.
        return values; // Учётные данные администратора сюда не включаются.
    } // Конец формирования переменных тестов.
    void summary(Map<String, String> exported) throws Exception { // Работает также после успешного удаления runtime.
        safe(artifacts); Map<String, Object> result = new LinkedHashMap<>(); for (String key : state.stringPropertyNames()) { if (!key.equals("deadline")) { result.put(key, state.getProperty(key)); } } result.put("environment", exported); result.put("agents", AGENTS); result.put("updatedAt", Instant.now().toString()); // Статусы и длительности остаются доступны после purge.
        result.put("browserProfiles", browsers().stream().map(browser -> Map.of("name", browser.name(), "version", browser.version(), "driver", browser.driver(), "image", browser.image())).toList()); // Ожидаемые версии всех выбранных профилей доступны даже при отказе создания сессии.
        InfraSupport.writeJson(artifacts.resolve("environment.json"), result); // JSON создаётся только из выбранных несекретных данных.
    } // Конец публикации машинной сводки.
    void recordResources() throws Exception { // Включает также временные Chrome-контейнеры без Compose-имени.
        String ids = InfraSupport.checked(docker("ps", "-aq", "--filter", "network=" + project + "_default"), "Не удалось получить контейнеры своей сети"); // Уникальная сеть ограничивает выборку текущим стендом.
        if (ids.isBlank()) { return; } // После остановки сохраняем прежний снимок, а не пустое значение.
        List<String> arguments = new ArrayList<>(List.of("stats", "--no-stream", "--format", "{{json .}}")); arguments.addAll(ids.lines().toList()); // Передаём Docker только конкретные найденные ID.
        var measured = docker(arguments.toArray(String[]::new)); if (measured.code() == 0) { InfraSupport.writeJsonLog(artifacts.resolve("docker-stats-" + System.currentTimeMillis() + ".json"), measured.output()); } else { InfraSupport.write(artifacts.resolve("docker-stats-error.log"), measured.output()); } // Сохраняем отдельные валидные JSON-снимки, включая пик шести браузеров.
    } // Конец измерения ресурсов своего стенда.
    void collectLogs() throws Exception { // Сбор работает и при частично запущенном окружении.
        preflight(); assertOwnership(); // Чужой Docker daemon, контейнеры и личные логи не читаются.
        Files.createDirectories(artifacts); // Доступная диагностика сохраняется независимо от готовности сервера.
        var ps = compose("ps", "--all", "--format", "json"); if (ps.code() == 0) { InfraSupport.writeJsonLog(artifacts.resolve("compose-ps.json"), ps.output()); } else { InfraSupport.write(artifacts.resolve("compose-ps-error.log"), ps.output()); } // Состояния сервисов нормализуются в валидный JSON без Config.Env.
        recordResources(); // Записываем измерения именно своей сети, включая браузеры при сбое.
        String ids = InfraSupport.checked(docker("ps", "-aq", "--filter", "label=com.docker.compose.project=" + project, "--filter", "label=testops.owner=" + owner), "Не удалось получить контейнеры диагностики"); // Выбираем только принадлежащие запуску контейнеры.
        for (String id : ids.lines().filter(line -> !line.isBlank()).toList()) { String name = InfraSupport.checked(docker("inspect", "--format", "{{.Name}}", id), "Не удалось определить контейнер").replace("/", ""); InfraSupport.write(artifacts.resolve(name + ".log"), docker("logs", "--tail", "2000", "--timestamps", id).output()); var inspected = docker("inspect", "--format", "{{json .State}}", id); if (inspected.code() == 0) { InfraSupport.writeJsonLog(artifacts.resolve(name + "-state.json"), inspected.output()); } else { InfraSupport.write(artifacts.resolve(name + "-state-error.log"), inspected.output()); } } // OOM и коды завершения остаются машинно читаемыми после удаления секретов.
        for (String directory : List.of("server-logs", "browser-logs", "agent-1/logs", "agent-2/logs", "agent-3/logs")) { // Архивируем только журналы известных сервисов.
            Path root = safe(runtime.resolve(directory)); // В том числе проверяем промежуточные каталоги на symlink.
            if (!Files.exists(root)) { continue; } // При частичном запуске некоторых журналов ещё нет.
            try (var files = Files.walk(root, 3)) { // Символические ссылки не обходятся.
                for (Path file : files.filter(path -> !Files.isSymbolicLink(path) && Files.isRegularFile(path)).toList()) { // Выбираем обычные файлы в своём runtime.
                    if (file.getFileName().toString().matches(".*\\.(log|txt)(\\.[0-9]+)?")) { try { copyLogTail(file); } catch (java.io.IOException error) { System.err.println(InfraSupport.redact("Пропущен нечитаемый журнал " + file + ": " + error.getMessage())); } } // Данные БД и конфигурации с токенами не архивируются.
                } // Конец обхода журналов одного сервиса.
            } // Поток обхода файлов закрывается независимо от результата.
        } // Конец сбора файловых журналов.
        save(); // Сводка остаётся доступной даже при отсутствующих результатах тестов.
    } // Конец сбора диагностики.
    void copyLogTail(Path file) throws Exception { // Для большого файла достаточно последних 128 КиБ.
        byte[] bytes; // Не сохраняем промежуточную неочищенную копию на диске.
        try (var input = FileChannel.open(file, StandardOpenOption.READ)) { // Читаем только выбранный журнал.
            long size = input.size(); input.position(Math.max(0, size - 128 * 1024)); // Начинаем чтение возле конца файла.
            var tail = java.nio.ByteBuffer.allocate((int) Math.min(size, 128 * 1024)); // Ограничиваем память одного журнала.
            while (tail.hasRemaining() && input.read(tail) > 0) { /* Дочитываем буфер после возможного короткого чтения. */ } // Важен именно последний фрагмент, а не первый блок хвоста.
            bytes = java.util.Arrays.copyOf(tail.array(), tail.position()); // Сохраняем только фактически прочитанные байты.
        } // Дескриптор исходного журнала закрывается.
        InfraSupport.write(artifacts.resolve("files").resolve(runtime.relativize(file)), new String(bytes, java.nio.charset.StandardCharsets.UTF_8)); // Маскирование выполняется до записи публикуемого файла.
    } // Конец копирования хвоста журнала.
    void emergencyCleanup(String reason) { // При отказе локальный стенд сохраняется, временный стенд очищается.
        diskGuardEnabled = false; // Нехватка места не должна блокировать удаление собственных временных данных.
        state.setProperty("ready", "false"); state.setProperty("lastError", InfraSupport.redact(reason)); // После сбоя стенд не считается готовым.
        try { collectLogs(); } catch (Exception error) { System.err.println(InfraSupport.redact("Диагностика: " + error.getMessage())); } // Сохраняем всё, что удалось получить.
        if (Boolean.parseBoolean(state.getProperty("keepOnFailure", "false"))) { System.err.println("Локальный стенд сохранён для разбора ошибки: " + project); return; } // Ошибка остаётся ненулевой, но контейнеры, сеть и данные доступны для диагностики и Stop/Start.
        try { down(false); } catch (Exception error) { System.err.println(InfraSupport.redact("Остановка: " + error.getMessage())); } // Исходный ненулевой статус сохраняется.
    } // Конец обработки отказа или сигнала.
    void down(boolean purge) throws Exception { // Удаление ограничено подтверждённым владельцем.
        preflight(); assertOwnership(); // Сверяем Docker daemon и метки перед удалением.
        String network = project + "_default"; // Только сеть своего запуска может содержать его браузеры.
        InfraSupport.Result members = docker("network", "inspect", "--format", "{{range $id, $v := .Containers}}{{$id}} {{end}}", network); // Браузерные контейнеры создаются Selenoid вне Compose.
        if (members.code() == 0) { for (String id : members.output().strip().split("\\s+")) { if (!id.isBlank()) { String image = InfraSupport.checked(docker("inspect", "--format", "{{.Config.Image}}", id), "Не удалось проверить браузер"); if (BrowserCatalog.ownedImage(image)) { InfraSupport.checked(docker("rm", "--force", "--volumes", id), "Не удалось удалить свой браузер"); } } } } // Удаляем Chrome, Firefox и прежний профиль только в собственной сети, включая анонимные тома.
        InfraSupport.checked(compose("--profile", "agents", "--profile", "debug", "down", "--volumes", "--timeout", "45"), "Не удалось остановить свой Compose-проект"); // --volumes удаляет анонимные тома образов TeamCity; bind-данные и внешние тома остаются.
        state.setProperty("ready", "false"); state.setProperty("stoppedAt", Instant.now().toString()); save(); // Сводка сохраняется до удаления runtime.
        if (purge) { // В CI данные временного запуска удаляются только по явному флагу.
            safe(runtime); // Повторно проверяем путь непосредственно перед удалением.
            InfraSupport.checked(docker("run", "--rm", "--platform", "linux/amd64", "--network", "none", "--user", "0", "--label", "testops.owner=" + owner, "--volume", runtime + ":/runtime", "--entrypoint", "/bin/sh", "aerokube/selenoid:1.11.3", "-c", "find /runtime -mindepth 1 -maxdepth 1 -exec rm -rf -- {} +"), "Не удалось удалить данные собственного запуска"); // Лёгкий уже используемый образ не создаёт собственных скрытых VOLUME и очищает только выделенный bind-каталог.
            Files.deleteIfExists(runtime); // Пустой каталог принадлежит запустившему скрипт пользователю.
        } // Артефакты намеренно остаются вне удаляемого runtime.
    } // Конец остановки и удаления временных данных.
} // Конец контроллера окружения.
