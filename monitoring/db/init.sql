CREATE TABLE IF NOT EXISTS runs (
                                    run_id        BIGINT PRIMARY KEY,          -- GitHub run_number (локально: любой номер)
                                    started_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    branch        TEXT,
    commit_sha    TEXT,
    allure_url    TEXT,
    ci_url        TEXT
    );

CREATE TABLE IF NOT EXISTS test_results (
                                            run_id        BIGINT NOT NULL REFERENCES runs(run_id) ON DELETE CASCADE,
    test_uid      TEXT   NOT NULL,             -- uuid из allure-results
    full_name     TEXT   NOT NULL,             -- класс.метод
    case_id       TEXT,                        -- из @Story, например USR-01
    suite         TEXT,                        -- api / ui
    status        TEXT   NOT NULL,             -- passed / failed / broken / skipped
    duration_ms   BIGINT,
    error_message TEXT,
    PRIMARY KEY (run_id, test_uid)
    );

CREATE TABLE IF NOT EXISTS coverage (
                                        run_id          BIGINT PRIMARY KEY REFERENCES runs(run_id) ON DELETE CASCADE,
    swagger_percent NUMERIC(5,2),
    p0_covered      INT,
    p0_total        INT
    );

CREATE INDEX IF NOT EXISTS idx_test_results_status ON test_results(status);