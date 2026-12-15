package teamcity.metrics;

public record RunMetadata(long runId, String branch, String commitSha, String allureUrl, String ciUrl) {
    public static RunMetadata fromEnv() {
        String runNumber = System.getenv("GITHUB_RUN_NUMBER");
        long runId = runNumber != null
                ? Long.parseLong(runNumber)
                : System.currentTimeMillis() / 1000;   // локальный прогон: уникальный номер по времени

        String ciUrl = null;
        if (System.getenv("GITHUB_RUN_ID") != null) {
            ciUrl = System.getenv("GITHUB_SERVER_URL") + "/" + System.getenv("GITHUB_REPOSITORY")
                    + "/actions/runs/" + System.getenv("GITHUB_RUN_ID");
        }
        return new RunMetadata(
                runId,
                System.getenv("GITHUB_REF_NAME"),
                System.getenv("GITHUB_SHA"),
                System.getenv("ALLURE_REPORT_URL"),
                ciUrl
        );
    }
}
