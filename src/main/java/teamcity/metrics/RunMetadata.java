package teamcity.metrics;

public record RunMetadata(long runId, String branch, String commitSha, String allureUrl, String ciUrl) {
    public static RunMetadata fromEnv() {
        String runNumber = System.getenv("GITHUB_RUN_NUMBER");
        int attempt = attemptOfTests();

        // CI: номер * 100 + попытка тестов (прогон 22, попытка 2 -> 2202)
        long runId = runNumber != null
                ? Long.parseLong(runNumber) * 100 + attempt
                : System.currentTimeMillis() / 1000;   // локальный прогон: уникальный номер по времени

        String ciUrl = null;
        if (System.getenv("GITHUB_RUN_ID") != null) {
            ciUrl = System.getenv("GITHUB_SERVER_URL") + "/" + System.getenv("GITHUB_REPOSITORY")
                    + "/actions/runs/" + System.getenv("GITHUB_RUN_ID") + "/attempts/" + attempt;
        }
        return new RunMetadata(
                runId,
                System.getenv("GITHUB_REF_NAME"),
                System.getenv("GITHUB_SHA"),
                System.getenv("ALLURE_REPORT_URL"),
                ciUrl
        );
    }

    // Попытка, в которой выполнялись тесты; повтор только reports/metrics не создаёт новый прогон
    private static int attemptOfTests() {
        String testsAttempt = System.getenv("TESTS_RUN_ATTEMPT");
        if (testsAttempt != null && !testsAttempt.isBlank()) {
            return Integer.parseInt(testsAttempt);
        }
        String runAttempt = System.getenv("GITHUB_RUN_ATTEMPT");
        return runAttempt != null ? Integer.parseInt(runAttempt) : 1;
    }
}
