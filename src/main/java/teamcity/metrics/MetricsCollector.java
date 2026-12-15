package teamcity.metrics;

import java.nio.file.Path;
import java.util.List;

public class MetricsCollector {
    public static void main(String[] args) throws Exception {
        String dbUrl = System.getenv("METRICS_DB_URL");
        if (dbUrl == null) {
            throw new IllegalStateException("Set METRICS_DB_URL environment variable");
        }
        Path dir = Path.of(args.length > 0 ? args[0] : "target/allure-results");

        List<AllureResult> results = new AllureResultsReader().read(dir);
        RunMetadata run = RunMetadata.fromEnv();
        new MetricsWriter(dbUrl).write(run, results);

        System.out.println("Saved run " + run.runId() + ": " + results.size() + " results");
    }
}
