package com.automation.runnerui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.automation.runnerui.GitHubActions.GitHubException;
import com.automation.runnerui.GitHubActions.Output;

/** gh arguments and answers, with a fake gh: nothing is sent to GitHub. */
class GitHubActionsTest {

    private static final String RUN_URL = "https://github.com/o/r/actions/runs/42";

    private final List<List<String>> calls = new ArrayList<>();

    private GitHubActions answering(int exitCode, String stdout, String stderr) {
        return new GitHubActions(args -> {
            calls.add(args);
            return new Output(exitCode, stdout, stderr);
        }, RunnerUiApp.objectMapper());
    }

    private static RunRequest request(String suite, String urls) {
        return new RunRequest("demo", suite, "edge", "qa", true, true, "", urls).normalized();
    }

    @Test
    void manualRunPassesTheFormToTheWorkflow() {
        String url = answering(0, "Created run\n" + RUN_URL + "\n", "")
                .startManual(request("generic", "https://a.com\nhttps://b.com"), "develop");

        assertThat(url).isEqualTo(RUN_URL);
        assertThat(calls).containsExactly(List.of("workflow", "run", "manual-run.yml", "--ref", "develop",
                "-f", "site=demo", "-f", "suite=generic", "-f", "browser=edge", "-f", "env=qa", "-f", "grid=true",
                "-f", "device=", "-f", "generic_urls=https://a.com,https://b.com"));
    }

    @Test
    void crossBrowserSendsABrowserTheWorkflowAccepts() {
        RunRequest cross = new RunRequest("demo", "cross-browser", "", "qa", true, false, "", "").normalized();
        answering(0, "", "").startManual(cross, "develop");
        assertThat(calls.get(0)).contains("browser=chrome");
    }

    @Test
    void nightlyUsesTheDefaultBranch() {
        assertThat(answering(0, "", "").startNightly()).isEmpty();
        assertThat(calls).containsExactly(List.of("workflow", "run", "nightly-regression.yml"));
    }

    @Test
    void siteMustBePushedToTheBranch() {
        assertThat(answering(1, "", "gh: Not Found (HTTP 404)").validate(request("smoke", ""), "develop"))
                .singleElement().asString().contains("chưa có site 'demo'");
        assertThat(answering(0, "", "").validate(request("smoke", ""), "feat/x")).isEmpty();
        assertThat(calls.get(1)).last().asString().endsWith("/sites/demo.properties?ref=feat/x");
    }

    @Test
    void badBranchNamesNeverReachGh() {
        for (String branch : new String[] {null, "", "--repo=x/y", "a b", "a&b=c", "../x", "a..b"}) {
            assertThat(answering(0, "", "").validate(request("smoke", ""), branch)).as(branch).hasSize(1);
        }
        assertThat(calls).isEmpty();
    }

    @Test
    void runsOfBothWorkflowsAreMergedNewestFirst() {
        GitHubActions github = new GitHubActions(args -> {
            boolean manual = args.contains("manual-run.yml");
            return new Output(0, """
                    [{"databaseId":%d,"workflowName":"w","displayTitle":"t","headBranch":"b","status":"completed",
                      "conclusion":"success","createdAt":"2026-12-1%dT00:00:00Z","url":"https://x"}]"""
                    .formatted(manual ? 1 : 2, manual ? 1 : 2), "");
        }, RunnerUiApp.objectMapper());
        assertThat(github.runs()).extracting(GitHubActions.WorkflowRun::databaseId).containsExactly(2L, 1L);
    }

    @Test
    void problemsAreExplained() {
        assertThatThrownBy(() -> new GitHubActions(null, RunnerUiApp.objectMapper()).branches())
                .isInstanceOf(GitHubException.class).hasMessageContaining("Chưa cài GitHub CLI");
        assertThatThrownBy(() -> answering(4, "", "not logged in").branches())
                .hasMessageContaining("gh auth login");
        assertThatThrownBy(() -> answering(1, "", "HTTP 422: bad input\n").startNightly())
                .hasMessage("GitHub báo lỗi: HTTP 422: bad input");
    }

    @Test
    void ghIsFoundOnThePathOnly(@TempDir Path tmp) throws Exception {
        assertThat(GhCli.detect(tmp, Map.of("PATH", tmp.toString()))).isEmpty();
        Files.writeString(tmp.resolve("gh"), "");
        assertThat(GhCli.detect(tmp, Map.of("PATH", tmp.toString()))).isPresent();
        assertThat(GhCli.detect(tmp, Map.of("PATH", "."))).isEmpty();
    }
}
