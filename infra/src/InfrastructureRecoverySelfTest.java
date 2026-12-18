import java.nio.file.Files; // Проверки используют только собственные временные каталоги.
import java.nio.file.Path; // Пути журналов и сигнал готовности дочерней команды.
import java.time.Duration; // Ожидания коротких процессов имеют конечный срок.
import java.util.List; // Аргументы передаются без shell-интерполяции.
import java.util.Map; // Секрет проверочной команды передаётся только через окружение.
import java.util.concurrent.atomic.AtomicInteger; // Подтверждаем реальный вызов проверки готовности.
import java.util.concurrent.atomic.AtomicReference; // Получаем исходную ошибку прерванного потока.
public final class InfrastructureRecoverySelfTest { // Узкие регрессионные проверки двух ошибок без Docker и продуктовых автотестов.
    private static final String SECRET = "process-self-test-private-value"; // Искусственный секрет нужен только для проверки маскирования.
    private InfrastructureRecoverySelfTest() {} // Запуск предусмотрен через main или общую инфраструктурную самопроверку.
    public static void main(String[] args) throws Exception { // Дочерняя JVM имитирует печатающую, затем зависающую команду.
        if (args.length > 0) { // Служебный режим не запускает проверки рекурсивно.
            System.out.println("stdout-before-abort " + System.getenv("PROCESS_TEST_SECRET")); // Полезное сообщение и секрет должны пройти обычный канал stdout.
            System.err.println("stderr-before-abort\nAuthorization: Bearer synthetic-access-value"); // stderr также должен сохраниться с замаскированной авторизацией.
            System.out.flush(); System.err.flush(); // Сигнал готовности следует только после отправки сообщений.
            Files.writeString(Path.of(args[1]), Long.toString(ProcessHandle.current().pid())); // Родитель получает PID своей команды для проверки её завершения.
            if (args[0].equals("exit")) { System.exit(7); } // Ненулевое обычное завершение должно по-прежнему возвращать Result.
            Thread.sleep(Duration.ofSeconds(30)); return; // Рабочие проверки обязаны остановить команду раньше её естественного завершения.
        } // Конец режима дочернего процесса.
        run(); // Проверяем только два исправленных механизма.
        System.out.println("Пройдены проверки аварийного вывода и повторной readiness."); // Итог не содержит содержимое проверочных журналов.
    } // Конец запуска программы.
    static void run() throws Exception { // Никакие данные реального стенда не используются.
        Path root = Files.createTempDirectory("testops-recovery-"); // Все проверочные файлы принадлежат одному временному корню.
        InfraSupport.SECRETS.add(SECRET); // Настоящее маскирование применяется также к диагностике исключений.
        try { processFailures(root); readinessRetry(root); } // Обе ошибки проверяются независимо от наличия Docker.
        finally { // Проверочные процессы и файлы не должны оставаться после падения проверки.
            InfraSupport.SECRETS.remove(SECRET); // Не меняем секреты остальных инфраструктурных проверок.
            try (var files = Files.walk(root)) { for (Path file : files.sorted(java.util.Comparator.reverseOrder()).toList()) { Files.deleteIfExists(file); } } // Удаляем только собственный временный корень.
        } // Конец обязательной очистки проверочных данных.
    } // Конец общей регрессионной проверки.
    private static List<String> child(Path marker, String mode) { // JVM доступна там же, где выполняется инфраструктурная утилита.
        return List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-cp", System.getProperty("java.class.path"), InfrastructureRecoverySelfTest.class.getName(), mode, marker.toString()); // Секрет отсутствует в аргументах процесса.
    } // Конец формирования аргументов проверочной команды.
    private static Exception failure(InfraSupport.Guard guard, Path marker, Path log, Duration timeout, String mode) throws Exception { // Возвращаем именно ошибку вызова process.
        try { InfraSupport.process(child(marker, mode), Map.of("PROCESS_TEST_SECRET", SECRET), marker.getParent(), timeout, guard, log); } // Вызываем тот же метод, что Docker и Maven.
        catch (Exception actual) { return actual; } // Тип и исходная причина проверяются вызывающим сценарием.
        throw new AssertionError("Ожидалась аварийная остановка процесса"); // Штатное завершение не выдаётся за воспроизведение ошибки.
    } // Конец захвата проверяемого отказа.
    private static void outputAndTermination(Path marker, Path log, Exception failure) throws Exception { // Проверяем наблюдаемый журнал и фактическую остановку команды.
        InfrastructureSelfTest.require(Files.exists(marker), "Дочерняя команда не успела отправить проверочный вывод"); // Пустой процесс не доказывает сохранение вывода.
        String text = Files.readString(log); // Читаем реально сохранённый аварийный журнал.
        InfrastructureSelfTest.require(text.contains("stdout-before-abort") && text.contains("stderr-before-abort"), "Потерян stdout или stderr при остановке"); // Оба канала должны дойти до артефакта.
        InfrastructureSelfTest.require(!text.contains(SECRET) && !text.contains("synthetic-access-value"), "В аварийном журнале остался секрет"); // Проверяем известный секрет и произвольный Bearer-токен.
        String details = java.util.Arrays.toString(failure.getSuppressed()); // Вывод доступен и вызывающему коду через исходное исключение.
        InfrastructureSelfTest.require(details.contains("stdout-before-abort") && !details.contains(SECRET) && !details.contains("synthetic-access-value"), "Очищенный вывод не передан с исключением"); // Сохранение файла не является единственным способом получить диагностику.
        long pid = Long.parseLong(Files.readString(marker)); // PID принадлежит команде, запущенной этим сценарием.
        InfrastructureSelfTest.require(ProcessHandle.of(pid).map(process -> !process.isAlive()).orElse(true), "Дочерний процесс продолжает работать после отказа"); // Таймаут и прерывание обязаны завершить команду.
    } // Конец проверки аварийного результата.
    private static void processFailures(Path root) throws Exception { // Все причины остановки получают разные журналы.
        Path timeoutMarker = root.resolve("timeout.pid"), timeoutLog = root.resolve("timeout.log"); // Отдельные файлы исключают чтение старых результатов.
        Exception timeout = failure(() -> {}, timeoutMarker, timeoutLog, Duration.ofSeconds(2), "wait"); // Команда успевает напечатать вывод и затем достигает настоящего timeout.
        InfrastructureSelfTest.require(timeout instanceof IllegalStateException && timeout.getMessage().contains("Таймаут команды"), "Изменилась причина таймаута: " + InfraSupport.redact(timeout.toString())); // Аварийный журнал не подменяет исходный отказ.
        outputAndTermination(timeoutMarker, timeoutLog, timeout); // Подтверждаем оба канала вывода, маскирование и отсутствие зависшей команды.
        for (String mode : List.of("wait", "exit")) { // Guard проверяется во время команды и после её быстрого завершения.
            Path marker = root.resolve("guard-" + mode + ".pid"), log = root.resolve("guard-" + mode + ".log"); // Один отказ не перезаписывает другой журнал.
            InfraSupport.PermanentFailure expected = new InfraSupport.PermanentFailure("Проверка: резерв диска исчерпан"); // Ошибка ресурса должна остаться постоянной.
            Exception actual = failure(() -> { if (Files.exists(marker)) { throw expected; } }, marker, log, Duration.ofSeconds(8), mode); // Готовность подтверждается файлом, настоящий диск не заполняется.
            InfrastructureSelfTest.require(actual == expected, "Guard потерял исходный тип или объект ошибки"); // Polling не должен начать повторять ресурсный отказ.
            outputAndTermination(marker, log, actual); // Проверяем сохранение уже напечатанных сообщений и завершение команды.
        } // Конец вариантов дискового отказа.
        Path interruptMarker = root.resolve("interrupt.pid"), interruptLog = root.resolve("interrupt.log"); // Прерываемый процесс получает собственный журнал.
        AtomicReference<Exception> interrupted = new AtomicReference<>(); AtomicReference<Boolean> interruptFlag = new AtomicReference<>(false); // Сохраняем результат потока без подмены его исключения.
        Thread worker = new Thread(() -> { try { interrupted.set(failure(() -> {}, interruptMarker, interruptLog, Duration.ofSeconds(10), "wait")); interruptFlag.set(Thread.currentThread().isInterrupted()); } catch (Exception error) { interrupted.set(error); } }, "process-interrupt-check"); // Отдельный поток позволяет проверить настоящее InterruptedException.
        worker.start(); // Дочерний процесс создаётся только этим рабочим потоком.
        try { // Прерываем только после наблюдаемого сигнала отправки вывода.
            InfraSupport.await("вывод проверочной команды", System.currentTimeMillis() + 5000, () -> Files.exists(interruptMarker)); // Ограниченный polling не зависит от фиксированной скорости старта JVM.
            worker.interrupt(); worker.join(7000); // Даём process завершить дочернюю команду и публикацию журнала.
            InfrastructureSelfTest.require(!worker.isAlive() && interrupted.get() instanceof InterruptedException && interruptFlag.get(), "Не сохранено прерывание вызывающего потока"); // Публикация лога не должна поглотить сигнал остановки.
            outputAndTermination(interruptMarker, interruptLog, interrupted.get()); // Вывод доступен после завершения прерванного потока.
        } finally { worker.interrupt(); worker.join(7000); } // Даже ошибка ожидания не оставляет проверочный поток и его команду работать.
        Path exitMarker = root.resolve("exit.pid"); // Проверяем сохранность прежнего контракта обычного ненулевого завершения.
        var result = InfraSupport.process(child(exitMarker, "exit"), Map.of("PROCESS_TEST_SECRET", SECRET), root, Duration.ofSeconds(5)); // Здесь нет таймаута, guard или прерывания.
        InfrastructureSelfTest.require(result.code() == 7 && result.output().contains("stdout-before-abort") && result.output().contains("stderr-before-abort"), "Изменился обычный результат команды"); // Ненулевой код и оба канала по-прежнему возвращаются вызывающему коду.
    } // Конец проверок вывода процесса.
    private static void readinessRetry(Path root) throws Exception { // Работаем с настоящим файлом состояния без запуска приложения.
        Path infra = root.resolve("infra"); Files.createDirectories(infra); // Отдельный корень позволяет безопасно сохранять и повторно читать состояние.
        Environment setup = new Environment(infra, "retry"); setup.state.setProperty("owner", setup.owner); setup.state.setProperty("project", setup.project); // Маркеры владельца соответствуют правилам обычного CLI.
        long shared = System.currentTimeMillis() + 10_000; // Первый wait-ready должен использовать только оставшуюся часть бюджета.
        setup.state.setProperty("deadline", Long.toString(shared)); setup.state.setProperty("lastStage", "bootstrap"); setup.state.setProperty("lastStatus", "passed"); setup.save(); // Имитируем завершившийся bootstrap с общим deadline.
        Environment first = new Environment(infra, "retry"); first.load(); first.prepareReadinessRetry("wait-ready"); // Порядок соответствует началу отдельной CLI-команды.
        InfrastructureSelfTest.require(first.deadline(false) == shared, "Первый wait-ready получил лишний бюджет после bootstrap"); // Успех bootstrap не увеличивает общий срок.
        for (String failedStage : List.of("bootstrap", "wait-ready")) { // Поддерживаем также старые сохранённые отказы обеих стадий.
            setup.state.setProperty("deadline", Long.toString(System.currentTimeMillis() - 1)); setup.state.setProperty("lastStage", failedStage); setup.state.setProperty("lastStatus", "failed"); setup.save(); // Воспроизводим именно сохранённое просроченное состояние из ревью.
            Environment retry = new Environment(infra, "retry"); retry.load(); retry.prepareReadinessRetry("wait-ready"); // Предыдущая ошибка читается до записи нового статуса running.
            retry.state.setProperty("lastStage", "wait-ready"); retry.state.setProperty("lastStatus", "running"); // Новый вызов далее выполняет обычный путь readiness.
            long before = System.currentTimeMillis(); long end = retry.deadline(false); long after = System.currentTimeMillis(); // Получаем новый бюджет из рабочего метода контроллера.
            InfrastructureSelfTest.require(end >= before + 15 * 60_000L && end <= after + 15 * 60_000L, "Повторная readiness не получила новые 15 минут"); // Проверяем контракт бюджета с учётом времени выполнения метода.
            AtomicInteger probes = new AtomicInteger(); InfraSupport.await("исправленный стенд", end, () -> probes.incrementAndGet() == 1); // Реально вызываем проверку, которая раньше не выполнялась ни разу.
            InfrastructureSelfTest.require(probes.get() == 1, "Повторная readiness завершилась до проверки стенда"); // Сравниваем поведение, а не только значение поля в состоянии.
        } // Конец проверки повторных попыток.
        setup.state.setProperty("lastStage", "collect-logs"); setup.state.setProperty("lastStatus", "passed"); setup.state.setProperty("status.wait-ready", "failed"); // Диагностика после старой ошибки могла заменить lastStage, сохранив сам отказ.
        setup.state.setProperty("startedAt.bootstrap", "2026-01-01T00:00:00Z"); setup.state.setProperty("startedAt.wait-ready", "2026-01-01T00:01:00Z"); setup.save(); // Последняя стадия подготовки завершилась ошибкой readiness.
        Environment diagnosed = new Environment(infra, "retry"); diagnosed.load(); diagnosed.prepareReadinessRetry("wait-ready"); // Восстанавливаем старый файл после диагностической команды.
        AtomicInteger afterLogs = new AtomicInteger(); InfraSupport.await("readiness после диагностики", diagnosed.deadline(false), () -> afterLogs.incrementAndGet() == 1); // Просроченный срок больше не блокирует реальную проверку.
        InfrastructureSelfTest.require(afterLogs.get() == 1, "Диагностика помешала повторной readiness"); // Проверяем поведение повторного вызова после collect-logs.
        setup.state.setProperty("deadline", Long.toString(shared)); setup.state.setProperty("status.bootstrap", "passed"); setup.state.setProperty("startedAt.bootstrap", "2026-01-01T00:02:00Z"); setup.save(); // Новый успешный bootstrap должен заменить старую неудачную попытку readiness.
        Environment newer = new Environment(infra, "retry"); newer.load(); newer.prepareReadinessRetry("wait-ready"); // Старый статус failed не относится к новому общему бюджету.
        InfrastructureSelfTest.require(newer.deadline(false) == shared, "Старая ошибка увеличила бюджет нового успешного bootstrap"); // Повторная подготовка сохраняет границу первого wait-ready.
        setup.state.setProperty("deadline", Long.toString(System.currentTimeMillis() - 1)); setup.state.setProperty("lastStage", "bootstrap"); setup.state.setProperty("lastStatus", "passed"); setup.save(); // Общий первоначальный бюджет тоже может истечь до первого wait-ready.
        Environment exhausted = new Environment(infra, "retry"); exhausted.load(); exhausted.prepareReadinessRetry("wait-ready"); // Успешный bootstrap не должен считаться завершившейся ошибкой.
        AtomicInteger probes = new AtomicInteger(); InfrastructureSelfTest.fails(IllegalStateException.class, () -> InfraSupport.await("первый wait-ready", exhausted.deadline(false), () -> { probes.incrementAndGet(); return true; })); // Истёкший общий бюджет не продлевается автоматически.
        InfrastructureSelfTest.require(probes.get() == 0, "Нарушен общий бюджет bootstrap и первого wait-ready"); // Новое время разрешено только для самостоятельной попытки после ошибки.
    } // Конец проверок повторной readiness.
} // Конец узкой инфраструктурной регрессии.
