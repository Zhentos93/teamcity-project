package teamcity.coverage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

public class ApiCoverageReport {
    private static final Path PLAN = Path.of("swagger/test-plan-endpoints.csv");
    private static final Path SWAGGER = Path.of("swagger/teamcity-test-plan.swagger.json");
    private static final Path API_TESTS = Path.of("src/test/java/teamcity/api");
    private static final Path OUTPUT = Path.of("swagger-coverage-output");
    private static final Path REPORT = Path.of("target/api-coverage-report.html");
    private static final String CSS = "/coverage/report.css";

    private static final String P0 = "P0", P1 = "P1", P2 = "P2";

    /**
     * подпись раздела под именем тестового класса
     */
    private static final Map<String, String> AREA_TITLES = Map.of(
            "ProjectAndVcsRootTest", "Проекты и VCS roots",
            "BuildConfigurationTest", "Конфигурации сборки",
            "BuildsAndQueueTest", "Сборки и очередь",
            "UserAndAccessTest", "Пользователи и доступ",
            "AgentAndServerTest", "Агенты и сервер");

    private final List<PlanEndpoint> plan;
    private final Set<String> automated;
    private final Map<EndpointKey, Set<String>> calls;
    private final Map<EndpointKey, String> summaries;

    private ApiCoverageReport(List<PlanEndpoint> plan, Set<String> automated,
                              Map<EndpointKey, Set<String>> calls, Map<EndpointKey, String> summaries) {
        this.plan = plan;
        this.automated = automated;
        this.calls = calls;
        this.summaries = summaries;
    }

    public static void main(String[] args) throws IOException {
        System.out.println("API coverage report: " + generate().toUri());
    }

    public static Path generate() throws IOException {
        ApiCoverageReport report = new ApiCoverageReport(
                TestPlanReader.read(PLAN),
                TestCaseIdReader.read(API_TESTS),
                CoverageOutputReader.read(OUTPUT),
                SwaggerReader.readSummaries(SWAGGER));
        Files.createDirectories(REPORT.getParent());
        Files.writeString(REPORT, report.html(), StandardCharsets.UTF_8);
        return REPORT.toAbsolutePath();
    }

    // ---------- страница ----------

    private String html() throws IOException {
        Map<String, List<PlanEndpoint>> byClass = plan.stream()
                .collect(Collectors.groupingBy(PlanEndpoint::testClass, LinkedHashMap::new, Collectors.toList()));
        Map<EndpointKey, List<PlanEndpoint>> allEndpoints = endpoints(plan);
        long caseCount = plan.stream().map(PlanEndpoint::caseId).distinct().count();

        StringBuilder sb = new StringBuilder()
                .append("<!DOCTYPE html><html lang=\"ru\"><head><meta charset=\"UTF-8\">")
                .append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
                .append("<title>Покрытие API TeamCity</title><style>").append(css()).append("</style></head><body><main>")
                .append("<h1>Покрытие API TeamCity</h1><p class=\"lead\">По тест-плану: ").append(caseCount)
                .append(" API-кейсов и ").append(allEndpoints.size()).append(" эндпоинтов Swagger · ")
                .append(LocalDate.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))).append("</p>")
                .append(hero(allEndpoints));
        byClass.forEach((testClass, rows) -> sb.append(section(testClass, rows)));
        sb.append(backlog(byClass))
                .append("<p class=\"foot\">Кейс автоматизирован, если в API-тестах есть @Story с его ID. ")
                .append("Эндпоинт «вызван», если его вызвал хотя бы один API-тест (swagger-coverage-output). ")
                .append("Всего эндпоинтов плана вызвано: ").append(calledCount(allEndpoints.keySet()))
                .append(" из ").append(allEndpoints.size()).append(".</p></main></body></html>");
        return sb.toString();
    }

    /**
     * верхний блок: большая карточка P0 и две нейтральные P1/P2
     */
    private String hero(Map<EndpointKey, List<PlanEndpoint>> allEndpoints) {
        int[] p0 = caseCounts(plan, P0);
        Set<EndpointKey> p0Endpoints = endpointsWithTopPriority(allEndpoints, P0);
        boolean ok = p0[0] == p0[1];
        return "<div class=\"hero\"><div class=\"gate " + (ok ? "pass" : "fail") + "\">"
                + "<div class=\"lbl\">P0 · Smoke · обязательное покрытие</div>"
                + "<div class=\"big\">" + mark(ok) + " " + p0[0] + " / " + p0[1] + " кейсов</div>"
                + "<div class=\"goal\">" + (ok ? "Цель тест-плана выполнена: 100% P0" : "Цель тест-плана (100% P0) не выполнена") + "</div>"
                + "<div class=\"cnt\">Эндпоинты P0 в Swagger: " + calledCount(p0Endpoints) + " из " + p0Endpoints.size()
                + " вызваны тестами</div></div>"
                + neutralCard(caseCounts(plan, P1), "P1 · Regression", "в работе")
                + neutralCard(caseCounts(plan, P2), "P2 · Extended", "по возможности")
                + "</div>";
    }

    /**
     * раздел одного тестового класса
     */
    private String section(String testClass, List<PlanEndpoint> rows) {
        Map<EndpointKey, List<PlanEndpoint>> endpoints = endpoints(rows);
        Set<EndpointKey> p0Endpoints = endpointsWithTopPriority(endpoints, P0);
        int[] p0 = caseCounts(rows, P0);
        boolean ok = p0[0] == p0[1];

        StringBuilder sb = new StringBuilder("<section><div class=\"sh\"><div><h2>").append(testClass).append("</h2>")
                .append("<div class=\"sub\">").append(AREA_TITLES.getOrDefault(testClass, "")).append("</div></div>")
                .append("<span class=\"chip ").append(ok ? "pass" : "fail").append("\">P0 ").append(mark(ok)).append(" ")
                .append(p0[0]).append("/").append(p0[1]).append("</span></div><div class=\"grid\">")
                .append(gateCard(p0, "P0 · тест-кейсы", "обязательные"))
                .append(gateCard(new int[]{(int) calledCount(p0Endpoints), p0Endpoints.size()}, "P0 · эндпоинты Swagger", "вызваны тестами"))
                .append(neutralCard(caseCounts(rows, P1), "P1 · тест-кейсы", "в работе"))
                .append(neutralCard(caseCounts(rows, P2), "P2 · тест-кейсы", "по возможности"))
                .append("</div><details><summary>Запросы (").append(endpoints.size()).append(") · Swagger: ")
                .append(calledCount(endpoints.keySet())).append(" из ").append(endpoints.size()).append(" эндпоинтов</summary>")
                .append("<div class=\"tw\"><table><thead><tr><th>Приоритет</th><th>Метод</th><th>Эндпоинт</th>")
                .append("<th>Что делает</th><th>Тест-кейсы</th><th>Коды в тестах</th><th>Статус</th></tr></thead><tbody>");
        endpoints.entrySet().stream()
                .sorted(Comparator.comparing(e -> topPriority(e.getValue())))
                .forEach(e -> sb.append(row(e.getKey(), e.getValue())));
        return sb.append("</tbody></table></div></details></section>").toString();
    }

    /**
     * одна строка таблицы запросов
     */
    private String row(EndpointKey key, List<PlanEndpoint> rows) {
        String priority = topPriority(rows);
        Set<String> codes = calls.get(key);
        boolean called = codes != null;
        String status = called ? "<span class=\"ok\">✓</span>"
                : P0.equals(priority) ? "<span class=\"bad\">✗</span>" : "<span class=\"todo\">в бэклоге</span>";
        String cases = rows.stream().map(PlanEndpoint::caseId).distinct()
                .map(id -> "<span class=\"cid " + (automated.contains(id) ? "a" : "n") + "\">" + id + "</span>")
                .collect(Collectors.joining(" "));
        return "<tr class=\"" + (called ? "" : "miss") + "\">"
                + "<td>" + priorityLabel(priority) + "</td>"
                + "<td><span class=\"m m-" + key.method().toLowerCase() + "\">" + key.method() + "</span></td>"
                + "<td class=\"mono path\">/app/rest" + escape(rows.get(0).swaggerPath()) + "</td>"
                + "<td>" + escape(summaries.getOrDefault(key, "")) + "</td>"
                + "<td>" + cases + "</td>"
                + "<td class=\"mono\">" + (called ? String.join(", ", codes) : "—") + "</td>"
                + "<td class=\"st\">" + status + "</td></tr>";
    }

    /**
     * бэклог: кейсы без автотеста по классам
     */
    private String backlog(Map<String, List<PlanEndpoint>> byClass) {
        StringBuilder sb = new StringBuilder("<section><h2 style=\"font-family:inherit\">Бэклог автоматизации</h2>")
                .append("<div class=\"sub\">P1 и P2 кейсы без автотеста — следующие шаги, не блокируют релиз</div>");
        byClass.forEach((testClass, rows) -> {
            Map<String, PlanEndpoint> missing = new TreeMap<>();
            rows.stream().filter(r -> !automated.contains(r.caseId())).forEach(r -> missing.putIfAbsent(r.caseId(), r));
            if (missing.isEmpty()) {
                return;
            }
            sb.append("<div class=\"blk\"><div class=\"mono b\">").append(testClass).append("</div>");
            missing.values().stream()
                    .sorted(Comparator.comparing(PlanEndpoint::priority).thenComparing(PlanEndpoint::caseId))
                    .forEach(r -> sb.append("<div class=\"bi\">").append(priorityLabel(r.priority()))
                            .append("<span class=\"mono\">").append(r.caseId()).append("</span> ")
                            .append(escape(r.title())).append("</div>"));
            sb.append("</div>");
        });
        return sb.append("</section>").toString();
    }

    // ---------- подсчёты ----------

    /**
     * эндпоинт -> строки плана, только строки с эндпоинтом
     */
    private static Map<EndpointKey, List<PlanEndpoint>> endpoints(List<PlanEndpoint> rows) {
        return rows.stream()
                .filter(PlanEndpoint::hasEndpoint)
                .collect(Collectors.groupingBy(r -> EndpointKey.of(r.method(), r.swaggerPath()),
                        LinkedHashMap::new, Collectors.toList()));
    }

    private static Set<EndpointKey> endpointsWithTopPriority(Map<EndpointKey, List<PlanEndpoint>> endpoints, String priority) {
        return endpoints.entrySet().stream()
                .filter(e -> priority.equals(topPriority(e.getValue())))
                .map(Map.Entry::getKey)
                .collect(Collectors.toSet());
    }

    private static String topPriority(List<PlanEndpoint> rows) {
        return rows.stream().map(PlanEndpoint::priority).min(Comparator.naturalOrder()).orElse(P2);
    }

    private long calledCount(Collection<EndpointKey> keys) {
        return keys.stream().filter(calls::containsKey).count();
    }

    /**
     * [автоматизировано, всего] кейсов с данным приоритетом
     */
    private int[] caseCounts(List<PlanEndpoint> rows, String priority) {
        Set<String> cases = rows.stream()
                .filter(r -> priority.equals(r.priority()))
                .map(PlanEndpoint::caseId)
                .collect(Collectors.toSet());
        int done = (int) cases.stream().filter(automated::contains).count();
        return new int[]{done, cases.size()};
    }

    // ---------- маленькие куски HTML ----------

    private static String gateCard(int[] counts, String label, String note) {
        boolean ok = counts[0] == counts[1];
        return "<div class=\"gate " + (ok ? "pass" : "fail") + "\"><div class=\"lbl\">" + label + "</div>"
                + "<div class=\"big\">" + mark(ok) + " " + counts[0] + " / " + counts[1] + "</div>"
                + "<div class=\"cnt\">" + note + "</div></div>";
    }

    private static String neutralCard(int[] counts, String label, String state) {
        int percent = counts[1] == 0 ? 0 : Math.round(100f * counts[0] / counts[1]);
        return "<div class=\"nc\"><div class=\"lbl\">" + label + "</div>"
                + "<div class=\"nv\">" + counts[0] + " / " + counts[1] + " <span>· " + percent + "%</span></div>"
                + "<div class=\"bar\"><div class=\"fill\" style=\"width:" + percent + "%\"></div></div>"
                + "<div class=\"cnt\">" + state + "</div></div>";
    }

    private static String priorityLabel(String priority) {
        return "<span class=\"pl " + priority.toLowerCase() + "\">" + priority + "</span>";
    }

    private static String mark(boolean ok) {
        return ok ? "✓" : "✗";
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String css() throws IOException {
        try (InputStream in = ApiCoverageReport.class.getResourceAsStream(CSS)) {
            if (in == null) {
                throw new IllegalStateException("Не найден ресурс " + CSS);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}

