package com.automation.runnerui;

import java.time.Instant;

/**
 * One run as stored in {@code .runner-ui/runs/<id>/run.json} and sent to the browser.
 * Immutable: every status change creates a new record.
 */
public record RunRecord(String id, RunRequest request, Status status, Instant startedAt, Instant finishedAt,
                        Integer exitCode, TestNgResults.Summary summary, boolean reportAvailable, String error) {

    public enum Status {
        /** Maven is running the tests. */
        RUNNING,
        /** Tests finished, the Allure HTML report is being generated. */
        REPORTING,
        PASSED,
        /** Tests ran and at least one failed. */
        FAILED,
        /** The build failed before tests ran (compile, Checkstyle, bad config...) or the dashboard crashed. */
        ERROR,
        STOPPED;

        public boolean finished() {
            return this != RUNNING && this != REPORTING;
        }
    }

    public static RunRecord started(String id, RunRequest request, Instant now) {
        return new RunRecord(id, request, Status.RUNNING, now, null, null, null, false, null);
    }

    public RunRecord withStatus(Status newStatus) {
        return new RunRecord(id, request, newStatus, startedAt, finishedAt, exitCode, summary, reportAvailable, error);
    }

    public RunRecord finished(Status finalStatus, Instant now, Integer code, TestNgResults.Summary results,
                              boolean report, String errorMessage) {
        return new RunRecord(id, request, finalStatus, startedAt, now, code, results, report, errorMessage);
    }
}
