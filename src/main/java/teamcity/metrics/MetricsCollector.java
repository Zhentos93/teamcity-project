package teamcity.metrics;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

public class MetricsCollector {
    public static void main(String[] args) throws Exception {
        String dbUrl = System.getenv("METRICS_DB_URL");
        if (dbUrl == null) {
            throw new IllegalStateException("Set METRICS_DB_URL environment variable");
        }
        Path dir = Path.of(args.length > 0 ? args[0] : "target/allure-results");
        Path p0File = Path.of(args.length > 1 ? args[1] : "target/testops/p0-summary.json");

        List<AllureResult> results = new AllureResultsReader().read(dir);
        Optional<P0Summary> p0 = new P0SummaryReader().read(p0File);
        Double swaggerPercent = parsePercent(System.getenv("SWAGGER_COVERAGE_PERCENT"));
        RunMetadata run = RunMetadata.fromEnv();

        new MetricsWriter(dbUrl).write(run, results, p0, swaggerPercent);

        System.out.println("Saved run " + run.runId() + ": " + results.size() + " results"
                + p0.map(s -> ", P0 " + s.passedOrZero() + "/" + s.expected())
                .orElse(", no P0 summary"));
    }

    private static Double parsePercent(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return Double.valueOf(value.trim()
                .replace(",", "."));
    }
}
