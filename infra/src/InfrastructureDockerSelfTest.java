import java.nio.file.Files; // Временный Compose и маркеры собственной проверки.
import java.nio.file.Path; // Все материалы проверки находятся внутри infra.
import java.time.Duration; // Ограниченные ожидания Docker и дочерней Java.
import java.time.Instant; // Время результата проверки.
import java.util.ArrayList; // Реестр анонимных томов короткого тестового контейнера.
import java.util.List; // Аргументы дочернего процесса Java.
import java.util.Map; // Безопасная передача параметров и JSON-результат.
import java.util.Set; // Проверка отсутствия новых потерянных томов.
import java.util.UUID; // Уникальное имя исключает пересечение с личными стендами.
import java.util.concurrent.TimeUnit; // Ограничение ожидания прерываемой проверки readiness.
public final class InfrastructureDockerSelfTest { // Проверяет именно регрессию очистки без запуска TeamCity и браузеров.
    static final String IMAGE = "aerokube/selenoid:1.11.3"; // Используется уже необходимый лёгкий образ без скрытых VOLUME.
    private InfrastructureDockerSelfTest() {} // Программа запускается отдельной командой оболочки.
    static void require(boolean value, String message) { if (!value) { throw new AssertionError(message); } } // Проверки активны независимо от флага -ea.
    static String checked(Environment environment, String... args) throws Exception { // Все команды ограничены собственным контекстом.
        return InfraSupport.checked(environment.docker(args), "Проверка очистки Docker"); // Ненулевой код делает проверку неуспешной.
    } // Конец вызова Docker.
    static void createProbe(Environment environment, String control) throws Exception { // Создаём только маленький контейнер с несколькими байтами данных.
        Files.createDirectories(environment.runtime); // Каталог принадлежит уникальному тестовому проекту.
        Path compose = environment.runtime.resolve("cleanup-probe.yml"); // Второй Compose существует только как временный вход регрессионной проверки.
        String text = "services: # Единственный сервис короткой проверки.\n" // Комментарии присутствуют также в генерируемом YAML.
                + "  teamcity: # Имя совпадает с сервисом, удаляемым реальным Environment.down.\n" // Образ остаётся лёгким Selenoid, полноценный TeamCity не запускается.
                + "    image: " + IMAGE + " # Уже загруженный образ проверки.\n" // Не скачиваем новые большие образы.
                + "    platform: linux/amd64 # Платформа согласованного Selenoid.\n" // На Mac ARM используется штатная эмуляция Docker.
                + "    init: true # Передаёт SIGTERM процессу sleep при остановке.\n" // Проверка не расходует сорок пять секунд на принудительный kill.
                + "    entrypoint: /bin/sh # Вместо сервера запускается маленькая shell-команда.\n" // Настоящий процесс Selenoid здесь не нужен.
                + "    command: [-c, 'printf probe >/probe/proof; exec sleep 600'] # Записывает несколько байт и ждёт удаления.\n" // Нет тяжёлой нагрузки или браузерных сессий.
                + "    labels: # Владелец проверяется реальным кодом очистки.\n" // Совпадения project-name недостаточно.
                + "      testops.owner: " + environment.owner + " # Метка своего checkout.\n" // Чужие контейнеры не участвуют.
                + "    ports: # Настоящий контроллер обновляет внешний адрес перед readiness.\n" // Проверка SIGTERM использует тот же контракт публикации, что TeamCity.
                + "      - target: 8111 # Пробный sleep не слушает HTTP, поэтому readiness ожидает сервер до сигнала.\n" // Реальное приложение для короткой проверки не запускается.
                + "        host_ip: 127.0.0.1 # Docker назначает свободный порт только на локальной машине.\n" // Пробная публикация не доступна из внешней сети.
                + "    volumes: # Проверяем анонимный том и сохранность внешнего тома.\n" // Два разных типа данных требуют разного поведения.
                + "      - /probe # Анонимный том обязан исчезнуть вместе с контейнером.\n" // Это регрессия, из-за которой раньше рос диск.
                + "      - control:/control # Внешний контрольный том обязан сохраниться.\n" // Он удаляется отдельно только финализатором собственной проверки.
                + "volumes: # Внешний том имеет стабильное имя и не принадлежит Compose.\n" // down --volumes не должен его удалять.
                + "  control: # Ссылка на созданный самой проверкой контрольный ресурс.\n" // Личные пользовательские тома не используются.
                + "    external: true # Защита внешнего ресурса от удаления через Compose.\n" // Совпадает с поведением официального Docker Compose.
                + "    name: " + control + " # Уникальное имя контрольного тома.\n" // Не пересекается с teamcity-postgres-data.
                + "networks: # Сеть проверяется по владельцу перед удалением.\n" // Не используем nbank-network или teamcity-net.
                + "  default: # Выделенная сеть короткой проверки.\n" // Доступа к личному TeamCity нет.
                + "    name: " + environment.project + "_default # Стандартное имя сети своего проекта.\n" // Совпадает с реальным CLI.
                + "    labels: # Подтверждение владения сетью.\n" // Само имя не является достаточным подтверждением.
                + "      testops.owner: " + environment.owner + " # Метка только этой инфраструктуры.\n"; // Необходима для assertOwnership.
        Files.writeString(compose, text); // Временный файл удалится вместе с runtime после purge.
        checked(environment, "compose", "-p", environment.project, "-f", compose.toString(), "up", "-d"); // Создаём настоящие Docker-ресурсы для проверки реального down.
    } // Конец создания короткого пробного контейнера.
    static List<String> probeVolumes(Environment environment, String control) throws Exception { // Сохраняем ID томов до удаления контейнера.
        String container = checked(environment, "ps", "-aq", "--filter", "label=com.docker.compose.project=" + environment.project); // В тестовом проекте должен быть ровно один сервис.
        require(container.matches("[a-f0-9]+"), "Не найден единственный тестовый контейнер"); // Не выполняем inspect над произвольными аргументами.
        String mounts = checked(environment, "inspect", "--format", "{{json .Mounts}}", container); // Только имена и типы подключённых томов.
        List<String> ids = new ArrayList<>(); // Реестр очищаемых анонимных томов текущей итерации.
        for (var mount : InfraSupport.objects(InfraSupport.JSON.toType(mounts, List.class))) { // Selenium JSON разбирает фактический ответ Docker.
            if ("volume".equals(mount.get("Type")) && !control.equals(mount.get("Name"))) { ids.add(String.valueOf(mount.get("Name"))); } // Внешний том исключён из удаляемого набора.
        } // Конец анализа подключений контейнера.
        require(ids.size() == 1, "Ожидался один анонимный том"); // Проверка должна затронуть реальную проблему, а не только контейнер без томов.
        return ids; // Используется для проверки отсутствия остатков.
    } // Конец определения пробного тома.
    static void assertRemoved(Environment environment, List<String> volumes, String control) throws Exception { // Проверяем результат, а не только exit code команды down.
        for (String volume : volumes) { require(environment.docker("volume", "inspect", volume).code() != 0, "Анонимный том остался: " + volume); } // Каждый созданный анонимный том обязан исчезнуть.
        require(environment.docker("volume", "inspect", control).code() == 0, "Удалён внешний контрольный том"); // Внешние данные должны сохраняться.
        require(checked(environment, "ps", "-aq", "--filter", "label=com.docker.compose.project=" + environment.project).isBlank(), "Остался контейнер короткой проверки"); // Проверяем отсутствие работающих и остановленных остатков.
    } // Конец проверки удаления и изоляции.
    static void interruptedReadiness(Environment environment, String runId, String control, List<String> volumes, boolean keep) throws Exception { // Проверяет обе политики shutdown hook на лёгком контейнере.
        environment.state.setProperty("baseUrl", "http://127.0.0.1:1"); environment.state.setProperty("deadline", Long.toString(System.currentTimeMillis() + 60_000)); environment.save(); // Недоступный сервер удерживает readiness до отправки SIGTERM.
        List<String> command = List.of("java", "-Dtestops.infra=" + environment.infra, "-cp", System.getProperty("java.class.path"), "Environment", "wait-ready"); // Дочерний процесс использует тот же проверяемый код.
        Path log = environment.artifacts.resolve(keep ? "preserved-readiness.log" : "interrupted-readiness.log"); // Раздельные логи показывают удаление временного и сохранение локального стенда.
        ProcessBuilder builder = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(log.toFile()); // Не оставляем непрочитанный вывод дочернего процесса.
        builder.environment().putAll(Map.of("TESTOPS_RUN_ID", runId, "GITHUB_ACTIONS", "false", "TESTOPS_KEEP_ON_FAILURE", Boolean.toString(keep), "ADMIN_USERNAME", "probe-admin", "ADMIN_PASSWORD", UUID.randomUUID().toString())); // Политика задаётся явно, случайные секреты остаются только в памяти.
        Process child = builder.start(); // Начинаем настоящее ожидание недоступного сервера.
        try { // Даже при дефекте сигнальной очистки дочерний процесс будет остановлен.
            long end = System.currentTimeMillis() + 20_000; boolean running = false; // На запуск JVM и запись этапа даётся двадцать секунд.
            while (child.isAlive() && System.currentTimeMillis() < end) { // Дожидаемся установки shutdown hook до отправки сигнала.
                try { var current = InfraSupport.object(Files.readString(environment.artifacts.resolve("environment.json"))); running = "running".equals(current.get("status.wait-ready")); } catch (Exception temporary) { /* Атомарность чтения промежуточного отчёта не требуется. */ } // Запись файла могла ещё не завершиться.
                if (running) { break; } Thread.sleep(100); // Короткое ожидание не занимает CPU.
            } // Конец ожидания начала readiness.
            require(running, "Readiness не перешла в состояние running"); // Не принимаем завершение до установки обработчика за проверку SIGTERM.
            child.destroy(); require(child.waitFor(120, TimeUnit.SECONDS), "SIGTERM не завершил readiness и очистку"); // Обычный SIGTERM должен дать обработчику собрать диагностику.
            require(child.exitValue() != 0, "Прерванная readiness завершилась успешно"); // Прерывание не объявляется зелёным CI.
            if (keep) { // Локальный режим обязан сохранить контейнер и его данные после отказа.
                require(!checked(environment, "ps", "-aq", "--filter", "label=com.docker.compose.project=" + environment.project).isBlank(), "При локальном отказе удалён контейнер"); // Группа остаётся доступной для управления и диагностики.
                for (String volume : volumes) { require(environment.docker("volume", "inspect", volume).code() == 0, "При локальном отказе удалён том " + volume); } // Сохранение контейнера не должно скрывать удаление его данных.
                require(environment.docker("volume", "inspect", control).code() == 0, "При локальном отказе удалён внешний том"); // Чужие данные сохраняются при любой политике.
            } else { assertRemoved(environment, volumes, control); } // Временный стенд обязан удалиться вместе с анонимными томами.
            var result = InfraSupport.object(Files.readString(environment.artifacts.resolve("environment.json"))); require("failed".equals(result.get("status.wait-ready")) && String.valueOf(result.get("lastError")).contains("сигналом"), "Не сохранена причина прерывания"); // Проверяем доступную диагностику отказа.
        } finally { if (child.isAlive()) { child.destroyForcibly(); child.waitFor(5, TimeUnit.SECONDS); } } // Не оставляем зависший дочерний JVM-процесс.
    } // Конец проверки прерывания readiness.
    public static void main(String[] args) throws Exception { // Проверка работает без TeamCity и браузерных сессий.
        Path infra = Path.of(System.getProperty("testops.infra")); // Все материалы остаются в текущей инфраструктуре.
        String runId = "cleanup-check-" + UUID.randomUUID().toString().substring(0, 8); // Уникальный проект не пересекается с текущим стендом.
        Environment environment = new Environment(infra, runId); String control = environment.project + "-external-control"; // Контрольный том также принадлежит только этой проверке.
        Set<String> before = Set.copyOf(checked(environment, "volume", "ls", "-q").lines().toList()); // Сохраняем общий набор томов для проверки нулевого роста.
        require(environment.docker("image", "inspect", IMAGE).code() == 0, "Для короткой проверки сначала нужен уже загруженный Selenoid"); // Без скрытой загрузки новых образов.
        environment.state.setProperty("minFreeBytes", Long.toString(Environment.minimumFreeBytes(environment.setting("TESTOPS_MIN_FREE_GIB", "8")))); environment.checkDiskSpace(); // Короткая проверка уважает также явно настроенный дисковый резерв.
        try { // Весь тестовый проект удаляется и при неуспешной проверке.
            environment.state.setProperty("owner", environment.owner); environment.state.setProperty("project", environment.project); environment.state.setProperty("version", "2026.2.2"); environment.preflight(); environment.save(); // Создаём обычный подтверждённый контекст реального CLI.
            checked(environment, "volume", "create", "--label", "testops.owner=" + environment.owner, control); // Создаём собственный внешний контрольный том.
            createProbe(environment, control); List<String> ordinary = probeVolumes(environment, control); // Первая итерация проверяет обычную остановку.
            Files.writeString(environment.runtime.resolve("preserve-me.txt"), "local data"); environment.execute("down", false); // Bind-данные должны сохраниться без явного purge.
            assertRemoved(environment, ordinary, control); require(Files.exists(environment.runtime.resolve("preserve-me.txt")), "Обычный down удалил локальные данные"); // Удаление томов не означает удаление серверной БД.
            createProbe(environment, control); List<String> interrupted = probeVolumes(environment, control); // Вторая итерация проверяет отказ и сигнал.
            interruptedReadiness(environment, runId, control, interrupted, false); // Временный стенд удаляется после обычного SIGTERM.
            environment.load(); createProbe(environment, control); List<String> retained = probeVolumes(environment, control); // Новая итерация проверяет сохранение локального стенда после ошибки.
            interruptedReadiness(environment, runId, control, retained, true); // Локальный режим оставляет контейнер, том и диагностику, возвращая ненулевой статус.
            environment.load(); environment.execute("down", true); environment.execute("down", true); // Purge и повторный purge обязаны быть безопасны после сигнальной остановки.
            require(!Files.exists(environment.runtime), "Purge оставил каталог своего запуска"); // Лёгкий помощник должен полностью убрать runtime.
            require(environment.docker("volume", "inspect", control).code() == 0, "Purge удалил внешний контрольный том"); // Внешний том сохраняется даже после --purge.
        } finally { // Защита от остатков при регрессии самого кода очистки.
            for (String id : checked(environment, "ps", "-aq", "--filter", "label=com.docker.compose.project=" + environment.project, "--filter", "label=testops.owner=" + environment.owner).lines().filter(line -> !line.isBlank()).toList()) { checked(environment, "rm", "--force", "--volumes", id); } // Резервная очистка выбирает только собственные контейнеры.
            environment.docker("network", "rm", environment.project + "_default"); environment.docker("volume", "rm", control); // Имена с уникальным UUID принадлежат только этой проверке.
            if (Files.exists(environment.runtime.resolve("state.properties"))) { environment.load(); environment.execute("down", true); } // Временные bind-данные также не остаются после неуспеха.
        } // Конец обязательной очистки тестовых ресурсов.
        require(before.equals(Set.copyOf(checked(environment, "volume", "ls", "-q").lines().toList())), "После короткой проверки изменился общий набор томов"); // Подтверждаем отсутствие накопления и удаления чужих томов.
        InfraSupport.writeJson(environment.artifacts.resolve("cleanup-check.json"), Map.of("status", "passed", "ordinaryDown", true, "purge", true, "repeatedDown", true, "sigterm", true, "localFailurePreserved", true, "externalVolumePreserved", true, "noVolumeGrowth", true, "volumeCount", before.size(), "at", Instant.now().toString())); // Успех записывается только после проверки обеих политик и финальной очистки временных ресурсов.
        System.out.println("Проверка Docker пройдена: временный стенд очищается, локальный сохраняется при отказе; явный down/purge удаляет свои тома без роста их числа."); // Итог без тяжёлого повторного прогона.
    } // Конец короткой проверки Docker.
} // Конец регрессионной проверки очистки.
