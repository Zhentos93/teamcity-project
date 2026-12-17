package teamcity.metrics;

import java.sql.*;
import java.util.List;
import java.util.Optional;

public class MetricsWriter {
    private final String jdbcUrl;

    public MetricsWriter(String jdbcUrl) {
        this.jdbcUrl = jdbcUrl;
    }

    public void write(
            RunMetadata run, List<AllureResult> results,
            Optional<P0Summary> p0, Double swaggerPercent) throws SQLException {
        try (Connection c = DriverManager.getConnection(jdbcUrl)) {
            c.setAutoCommit(false);
            insertRun(c, run);
            insertResults(c, run.runId(), results);
            // Показатели независимы: Swagger сохраняется и без P0, и наоборот
            if (p0.isPresent() || swaggerPercent != null) {
                insertCoverage(c, run.runId(), p0, swaggerPercent);
            }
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

    private void insertCoverage(
            Connection c, long runId, Optional<P0Summary> p0, Double swaggerPercent) throws SQLException {
        String sql = """
                INSERT INTO coverage (run_id, swagger_percent, p0_covered, p0_total)
                VALUES (?, ?, ?, ?)
                ON CONFLICT (run_id) DO NOTHING""";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, runId);
            ps.setObject(2, swaggerPercent, Types.NUMERIC);
            ps.setObject(3,
                    p0.map(P0Summary::passedOrZero)
                            .orElse(null),
                    Types.INTEGER
            );
            ps.setObject(4,
                    p0.map(P0Summary::expected)
                            .orElse(null),
                    Types.INTEGER
            );
            ps.executeUpdate();
        }
    }
}
