import java.nio.file.Files; // Временная конфигурация и доказательства отказов остаются внутри infra.
import java.nio.file.Path; // Отчёты принадлежат конкретному проверяемому запуску.
import java.time.Instant; // Время фактической проверки.
import java.util.ArrayList; // Реестр анонимных томов собственного стенда.
import java.util.List; // Аргументы Selenoid и подключения контейнеров.
import java.util.Map; // Генерация валидного JSON без секретов.
public final class InfrastructureFailureCheck { // Проверяет реальные отказы готового TeamCity, а не HTTP-заглушки.
    private InfrastructureFailureCheck() {} // Запуск предусмотрен через отдельный main.
    static void require(boolean value, String message) { if (!value) { throw new IllegalStateException(message); } } // Проверки не зависят от JVM-флага -ea.
    static String checked(Environment environment, String... args) throws Exception { // Docker вызывается без shell-интерполяции.
        return InfraSupport.checked(environment.docker(args), "Проверка реального отказа"); // Ненулевой код прекращает приёмку.
    } // Конец безопасного вызова Docker.
    static List<String> volumes(Environment environment) throws Exception { // Сохраняем ID томов перед отказом для проверки очистки.
        String ids = checked(environment, "ps", "-aq", "--filter", "label=com.docker.compose.project=" + environment.project, "--filter", "label=testops.owner=" + environment.owner); // Чужие контейнеры не рассматриваются.
        List<String> result = new ArrayList<>(); // Ожидаемые остатки проверяются по точным ID.
        for (String id : ids.lines().filter(line -> !line.isBlank()).toList()) { // Все постоянные сервисы собственного стенда.
            String mounts = checked(environment, "inspect", "--format", "{{json .Mounts}}", id); // Не читаем секретное окружение контейнера.
            for (var mount : InfraSupport.objects(InfraSupport.JSON.toType(mounts, List.class))) { if ("volume".equals(mount.get("Type"))) { result.add(String.valueOf(mount.get("Name"))); } } // Bind-каталоги сохраняются до явного purge.
        } // Конец снимка подключённых томов.
        return result; // Каждый ID будет проверен после аварийной остановки.
    } // Конец снимка томов.
    static String rejectReadiness(Environment environment, long budgetMs) throws Exception { // Проверяется настоящий публичный контроллер readiness.
        environment.state.setProperty("deadline", Long.toString(System.currentTimeMillis() + budgetMs)); environment.save(); // Только приёмочный запуск сокращает срок; штатный бюджет остаётся 15 минут.
        Exception observed = null; // Успех readiness при нарушенном предусловии является дефектом.
        try { environment.execute("wait-ready", false); } catch (Exception failure) { observed = failure; } // Контроллер должен сам собрать диагностику и остановить свой стенд.
        require(observed != null, "Readiness приняла неисправный стенд"); // Зелёный результат здесь запрещён.
        require("failed".equals(environment.state.getProperty("status.wait-ready")), "Не сохранён неуспешный статус readiness"); // Проверяем также машинную сводку.
        return environment.state.getProperty("lastError", String.valueOf(observed.getMessage())); // Причина уже очищена от секретов.
    } // Конец проверки ожидаемого отказа.
    static void assertCleanup(Environment environment, List<String> volumes) throws Exception { // Проверяем фактическое удаление после ошибки.
        require(checked(environment, "ps", "-aq", "--filter", "label=com.docker.compose.project=" + environment.project).isBlank(), "После отказа остались контейнеры стенда"); // Учитываются и работающие, и остановленные экземпляры.
        for (String volume : volumes) { require(environment.docker("volume", "inspect", volume).code() != 0, "После отказа остался анонимный том " + volume); } // Защита от повторного накопления данных на диске.
        require(Files.exists(environment.artifacts.resolve("compose-ps.json")), "Не сохранена диагностика отказа"); // Ошибка не должна оставаться без диагностического пакета.
    } // Конец проверки очистки и диагностики.
    static void missingAgent(Environment environment) throws Exception { // Агент действительно удаляется из работающего Docker-стенда.
        require(environment.serverAndAgentsReady(), "До проверки стенд должен иметь три готовых агента"); // Фиксируем здоровое исходное состояние.
        List<String> volumes = volumes(environment); // Снимок делается до удаления первого контейнера.
        String id = InfraSupport.checked(environment.compose("ps", "-q", "teamcity-agent-3"), "Не найден третий агент"); // Выбираем конкретный третий агент собственного проекта.
        require(id.matches("[a-f0-9]+"), "Некорректный ID третьего агента"); // Исключаем пустую или неоднозначную выборку.
        checked(environment, "stop", "--time", "30", id); // Позволяем агенту штатно сообщить серверу об отключении перед удалением контейнера.
        checked(environment, "rm", "--volumes", id); // Удаляем остановленный процесс и анонимные тома, конфигурация для восстановления остаётся.
        InfraSupport.await("сервер заметил отсутствие agent-3", System.currentTimeMillis() + 90_000, () -> { // Дожидаемся фактического изменения состояния в TeamCity.
            var response = InfraSupport.request(environment.state.getProperty("baseUrl"), "/app/rest/agents?locator=defaultFilter:false&fields=agent(name,connected,authorized,enabled)", "GET", null, true); // Проверяем независимым REST-чтением.
            require(response.statusCode() == 200, "Не удалось прочитать состояние агентов"); // Недоступный сервер не заменяет проверку отсутствующего агента.
            var agents = InfraSupport.objects(InfraSupport.object(response.body()).get("agent")); // Получаем реальные записи TeamCity.
            var matches = agents.stream().filter(agent -> "agent-3".equals(agent.get("name"))).toList(); // Другие агенты должны продолжать работать.
            boolean missing = matches.isEmpty() || !Boolean.parseBoolean(String.valueOf(matches.getFirst().get("connected"))); // Сервер может хранить запись отключённого агента после удаления контейнера.
            if (missing) { InfraSupport.writeJson(environment.artifacts.resolve("missing-agent-observed.json"), Map.of("agent", "agent-3", "containerRemoved", true, "agents", agents)); } // Сохраняем подтверждённое исходное условие отказа.
            return missing; // Сокращённый readiness начинается только после наблюдаемого изменения.
        }); // Временное устаревшее состояние не принимается за успешную проверку.
        String reason = rejectReadiness(environment, 10_000); // Реальный deadline позволяет проверить отказ без пятнадцатиминутного ожидания.
        require(reason.contains("agent-3"), "Readiness упала по другой причине: " + reason); // Проверяем именно отсутствие требуемого агента.
        assertCleanup(environment, volumes); // Должны удалиться все оставшиеся сервисы и их тома.
        InfraSupport.writeJson(environment.artifacts.resolve("negative-missing-agent.json"), Map.of("status", "passed", "realStand", true, "reason", reason, "cleanupConfirmed", true, "at", Instant.now().toString())); // Машинное доказательство первого отрицательного сценария.
        System.out.println("ПРОВЕРЕНО: отсутствующий agent-3 блокирует readiness; диагностика и очистка выполнены."); // Итог понятен участникам команды.
    } // Конец проверки отсутствующего агента.
    static void browserNetwork(Environment environment) throws Exception { // Ломаем только маршрут браузеров, сохраняя API и агентов.
        require(environment.serverAndAgentsReady(), "До сетевой проверки сервер и три агента должны быть готовы"); // Подтверждаем здоровый backend.
        List<String> volumes = volumes(environment); String isolated = environment.project + "_browser-isolation"; // Дополнительная сеть имеет уникальное имя и владельца.
        checked(environment, "network", "create", "--internal", "--label", "testops.owner=" + environment.owner, isolated); // Внутренняя сеть не имеет ни TeamCity, ни обходного маршрута через внешнюю сеть.
        try { // Дополнительная приёмочная сеть удаляется и при неожиданном отказе проверки.
            String id = InfraSupport.checked(environment.compose("ps", "-q", "selenoid"), "Не найден Selenoid"); // Меняется только менеджер браузеров собственного стенда.
            List<?> original = InfraSupport.JSON.toType(checked(environment, "inspect", "--format", "{{json .Config.Cmd}}", id), List.class); // Берём фактические аргументы, сохраняя лимиты и журналирование.
            List<String> command = new ArrayList<>(); for (Object argument : original) { command.add(String.valueOf(argument)); } // Генерируем собственную копию списка аргументов.
            int network = command.indexOf("-container-network"); require(network >= 0 && network + 1 < command.size(), "У Selenoid не задана сеть браузеров"); command.set(network + 1, isolated); // Единственное изменение — сеть новых Chrome-сессий.
            Path override = environment.runtime.resolve("browser-isolation.override.json"); // Временная конфигурация не становится второй постоянной инфраструктурой.
            InfraSupport.writeJson(override, Map.of("services", Map.of("selenoid", Map.of("command", command, "networks", List.of("default", "browser-isolation"))), "networks", Map.of("browser-isolation", Map.of("external", true, "name", isolated)))); // Менеджер видит обе сети для управления Chrome, сам Chrome видит только изолированную сеть без TeamCity.
            checked(environment, "compose", "-p", environment.project, "-f", environment.infra.resolve("docker-compose.yml").toString(), "-f", override.toString(), "up", "-d", "--no-deps", "selenoid"); // Пересоздаётся только Selenoid, TeamCity и агенты продолжают работать.
            environment.state.setProperty("remote", environment.published("selenoid", "4444") + "/wd/hub"); environment.save(); // После пересоздания Selenoid получает новый свободный внешний порт.
            InfraSupport.await("Selenoid после смены сети браузеров", System.currentTimeMillis() + 30_000, () -> InfraSupport.request(environment.state.getProperty("remote").replace("/wd/hub", ""), "/status", "GET", null, false).statusCode() == 200); // Менеджер должен быть доступен, иначе проверялся бы другой отказ.
            require(environment.serverAndAgentsReady(), "Сетевая настройка затронула API или агентов"); // Доказываем, что отказ ограничен доступом из браузера.
            String reason = rejectReadiness(environment, 90_000); // Обычная readiness должна дойти до настоящего Chrome и отклонить стенд.
            require(Files.exists(environment.artifacts.resolve("browser-failure.png")), "Нет снимка ошибки реального браузера"); // Ошибка создания менеджера вместо браузерной недоступности не засчитывается.
            require(reason.contains("ERR_NAME_NOT_RESOLVED") || reason.contains("ERR_CONNECTION") || reason.contains("Chrome не открыл"), "Readiness упала по другой причине: " + reason); // Проверяем сетевую причину, а не произвольный ненулевой статус.
            assertCleanup(environment, volumes); // Основные сервисы и анонимные тома должны удалиться автоматически.
            String members = checked(environment, "network", "inspect", "--format", "{{range $id, $v := .Containers}}{{$id}} {{end}}", isolated); // Проверяем также закрытие Chrome в приёмочной сети.
            require(members.isBlank(), "После отказа в изолированной сети остались браузеры"); // Ручной финализатор не должен скрывать дефект штатной очистки.
            InfraSupport.writeJson(environment.artifacts.resolve("negative-browser-network.json"), Map.of("status", "passed", "realStand", true, "backendAndAgentsVerified", true, "reason", reason, "cleanupConfirmed", true, "at", Instant.now().toString())); // Машинное доказательство второго сценария.
            System.out.println("ПРОВЕРЕНО: API и агенты готовы, но TeamCity недоступен из Chrome; readiness отклонена, ресурсы очищены."); // Отделяем сетевую проверку от неготового сервера.
        } finally { // Защищаем диск даже при регрессии закрытия браузерной сессии.
            var network = environment.docker("network", "inspect", "--format", "{{index .Labels \"testops.owner\"}}", isolated); // Дополнительная сеть удаляется только после проверки владельца.
            if (network.code() == 0 && environment.owner.equals(network.output().strip())) { // Чужая сеть не должна попасть под очистку.
                String ids = checked(environment, "network", "inspect", "--format", "{{range $id, $v := .Containers}}{{$id}} {{end}}", isolated); // Остатки выбираются только в собственной приёмочной сети.
                for (String id : ids.strip().split("\\s+")) { if (!id.isBlank()) { require(Environment.BROWSER_IMAGE.equals(checked(environment, "inspect", "--format", "{{.Config.Image}}", id)), "В тестовой сети найден посторонний контейнер"); checked(environment, "rm", "--force", "--volumes", id); } } // Удаляются только Chrome-контейнеры согласованного профиля своей приёмочной сети.
                checked(environment, "network", "rm", isolated); // Пустая собственная сеть больше не нужна.
            } // При уже удалённой сети повторная очистка безопасна.
        } // Конец обязательной очистки дополнительной сети.
    } // Конец проверки недоступности TeamCity из браузера.
    public static void main(String[] args) throws Exception { // Вызывается после успешных up/bootstrap/wait-ready.
        require(args.length == 1 && List.of("missing-agent", "browser-network").contains(args[0]), "Ожидается missing-agent или browser-network"); // Не выполняем произвольные действия по неизвестному параметру.
        InfraSupport.credentials(); Environment environment = Environment.current(); environment.load(); environment.preflight(); environment.assertOwnership(); // Все вмешательства ограничены подтверждённым собственным стендом.
        if (args[0].equals("missing-agent")) { missingAgent(environment); } else { browserNetwork(environment); } // Один вызов проверяет одну конкретную причину отказа.
    } // Конец входа приёмочной программы.
} // Конец проверки реальных отрицательных сценариев.
