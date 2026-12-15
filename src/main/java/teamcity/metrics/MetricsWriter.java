package teamcity.metrics;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;

public class MetricsWriter {
    private final String jdbcUrl;

    public MetricsWriter(String jdbcUrl) {
        this.jdbcUrl = jdbcUrl;
    }

    public void write(RunMetadata run, List<AllureResult> results) throws SQLException {
        try (Connection c = DriverManager.getConnection(jdbcUrl)) {
            c.setAutoCommit(false);
            insertRun(c, run);
            insertResults(c, run.runId(), results);
            c.commit();
        }
    }

    private void insertRun(Connection c, RunMetadata run) throws SQLException {
        String sql = """
                INSERT INTO runs (run_id, branch, commit_sha, allure_url, ci_url)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT (run_id) DO NOTHING""";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, run.runId());
            ps.setString(2, run.branch());
            ps.setString(3, run.commitSha());
            ps.setString(4, run.allureUrl());
            ps.setString(5, run.ciUrl());
            ps.executeUpdate();
        }
    }

    private void insertResults(Connection c, long runId, List<AllureResult> results) throws SQLException {
        String sql = """
                INSERT INTO test_results
                    (run_id, test_uid, full_name, case_id, suite, status, duration_ms, error_message)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (run_id, test_uid) DO NOTHING""";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (AllureResult r : results) {
                ps.setLong(1, runId);
                ps.setString(2, r.uuid());
                ps.setString(3, r.fullName());
                ps.setString(4, r.caseId());
                ps.setString(5, r.suite());
                ps.setString(6, r.status());
                ps.setObject(7, r.durationMs());
                ps.setString(8, r.errorMessage());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }
}
