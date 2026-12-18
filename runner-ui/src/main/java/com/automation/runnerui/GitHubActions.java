package com.automation.runnerui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Starts the manual-run / nightly-regression workflows and lists their latest runs. */
public class GitHubActions {

    static final String MANUAL = "manual-run.yml";
    static final String NIGHTLY = "nightly-regression.yml";
    private static final int RUNS_PER_WORKFLOW = 10;
    private static final int EXIT_AUTH = 4;
    private static final Pattern BRANCH = Pattern.compile("[A-Za-z0-9_][A-Za-z0-9._/-]{0,199}");
    private static final Pattern RUN_URL = Pattern.compile("https://\\S+/actions/runs/\\d+");

    private final Cli cli;
    private final ObjectMapper mapper;

    /** @param cli null when gh is not installed */
    public GitHubActions(Cli cli, ObjectMapper mapper) {
        this.cli = cli;
        this.mapper = mapper;
    }

    /** Branches pushed to GitHub. */
    public List<String> branches() {
        return gh(List.of("api", "repos/{owner}/{repo}/branches?per_page=100", "--jq", ".[].name"))
                .lines().map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    /** Latest manual and nightly runs, newest first. */
    public List<WorkflowRun> runs() {
        return Stream.of(MANUAL, NIGHTLY)
                .flatMap(workflow -> runs(workflow).stream())
                .sorted(Comparator.comparing(WorkflowRun::createdAt).reversed())
                .toList();
    }

    private List<WorkflowRun> runs(String workflow) {
        String json = gh(List.of("run", "list", "--workflow", workflow, "--limit", String.valueOf(RUNS_PER_WORKFLOW),
                "--json", "databaseId,workflowName,displayTitle,headBranch,status,conclusion,createdAt,url"));
        try {
            return mapper.readValue(json, new TypeReference<List<WorkflowRun>>() { });
        } catch (IOException e) {
            throw new GitHubException("Không đọc được kết quả từ gh: " + e.getMessage());
        }
    }

    /** Problems in Vietnamese; empty = the branch holds what the run needs. */
    public List<String> validate(RunRequest request, String branch) {
        if (branch == null || !BRANCH.matcher(branch).matches() || branch.contains("..")) {
            return List.of("Nhánh không hợp lệ: '" + branch + "'");
        }
        if ("framework".equals(request.suite())) {
            return List.of();
        }
        Output output = call(List.of("api", "--silent", "repos/{owner}/{repo}/contents/src/test/resources/sites/"
                + request.site() + ".properties?ref=" + branch));
        if (output.exitCode() == 0) {
            return List.of();
        }
        if (output.stderr().contains("HTTP 404")) {
            return List.of("Nhánh '" + branch + "' trên GitHub chưa có site '" + request.site()
                    + "'. Hãy commit và push site trước, hoặc chọn nhánh khác.");
        }
        throw failure(output);
    }

    /**
     * Starts manual-run on a validated request.
     *
     * @return URL of the new run; empty when gh did not report it
     */
    public String startManual(RunRequest request, String branch) {
        List<String> args = new ArrayList<>(List.of("workflow", "run", MANUAL, "--ref", branch));
        field(args, "site", request.site());
        field(args, "suite", request.suite());
        // The workflow ignores the browser for cross-browser but only accepts a known one
        field(args, "browser", request.isCrossBrowser() ? ProjectCatalog.BROWSERS.get(0) : request.browser());
        field(args, "env", request.env());
        field(args, "grid", String.valueOf(request.grid()));
        field(args, "device", request.device());
        field(args, "generic_urls", String.join(",", request.genericUrlList()));
        return runUrl(gh(args));
    }

    /** Same as the scheduled run: workflow file of the default branch. */
    public String startNightly() {
        return runUrl(gh(List.of("workflow", "run", NIGHTLY)));
    }

    private static void field(List<String> args, String name, String value) {
        args.add("-f");
        args.add(name + "=" + value);
    }

    private static String runUrl(String output) {
        Matcher matcher = RUN_URL.matcher(output);
        return matcher.find() ? matcher.group() : "";
    }

    private String gh(List<String> args) {
        Output output = call(args);
        if (output.exitCode() != 0) {
            throw failure(output);
        }
        return output.stdout();
    }

    private Output call(List<String> args) {
        if (cli == null) {
            throw new GitHubException("Chưa cài GitHub CLI. Cài tại https://cli.github.com, chạy 'gh auth login' "
                    + "rồi mở lại dashboard.");
        }
        return cli.run(args);
    }

    private static GitHubException failure(Output output) {
        if (output.exitCode() == EXIT_AUTH || output.stderr().contains("HTTP 401")) {
            return new GitHubException("Chưa đăng nhập GitHub. Chạy 'gh auth login' trong terminal rồi tải lại trang.");
        }
        return new GitHubException("GitHub báo lỗi: " + output.stderr().strip());
    }

    /** One gh call. */
    @FunctionalInterface
    public interface Cli {
        Output run(List<String> args);
    }

    public record Output(int exitCode, String stdout, String stderr) {
    }

    /** Fields of {@code gh run list --json}. */
    public record WorkflowRun(long databaseId, String workflowName, String displayTitle, String headBranch,
                              String status, String conclusion, String createdAt, String url) {
    }

    /** GitHub cannot be used right now; the message is shown to the user. */
    public static class GitHubException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        GitHubException(String message) {
            super(message);
        }
    }
}
