package com.automation.generic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Outcome of one generic check (GEN-xx).
 * <ul>
 *   <li><b>problems</b> make the check fail;</li>
 *   <li><b>notes</b> are informational (shown in the report, never fail the test);</li>
 *   <li><b>skipReason</b> marks a check that cannot run here (e.g. console logs on Firefox).</li>
 * </ul>
 * Not thread-safe: collect results from worker threads first, then add them from one thread.
 */
public final class CheckResult {

    private final String id;
    private final String title;
    private final List<String> problems = new ArrayList<>();
    private final List<String> notes = new ArrayList<>();
    private String skipReason;

    private CheckResult(String id, String title) {
        this.id = id;
        this.title = title;
    }

    public static CheckResult of(String id, String title) {
        return new CheckResult(id, title);
    }

    public CheckResult problem(String format, Object... args) {
        problems.add(args.length == 0 ? format : String.format(format, args));
        return this;
    }

    public CheckResult note(String format, Object... args) {
        notes.add(args.length == 0 ? format : String.format(format, args));
        return this;
    }

    public CheckResult skip(String reason) {
        this.skipReason = reason;
        return this;
    }

    public String id() {
        return id;
    }

    public String title() {
        return title;
    }

    public List<String> problems() {
        return Collections.unmodifiableList(problems);
    }

    public List<String> notes() {
        return Collections.unmodifiableList(notes);
    }

    public boolean isSkipped() {
        return skipReason != null;
    }

    public String skipReason() {
        return skipReason;
    }

    public boolean passed() {
        return !isSkipped() && problems.isEmpty();
    }

    /** Human-readable report, attached to Allure for every check. */
    public String report() {
        StringBuilder sb = new StringBuilder()
                .append(id).append(" - ").append(title).append('\n')
                .append("Result: ").append(isSkipped() ? "SKIPPED (" + skipReason + ")"
                        : passed() ? "PASSED" : "FAILED (" + problems.size() + " problem(s))").append("\n\n");
        if (!problems.isEmpty()) {
            sb.append("Problems:\n");
            problems.forEach(p -> sb.append("  - ").append(p).append('\n'));
            sb.append('\n');
        }
        if (!notes.isEmpty()) {
            sb.append("Notes:\n");
            notes.forEach(n -> sb.append("  - ").append(n).append('\n'));
        }
        return sb.toString();
    }

    @Override
    public String toString() {
        return id + (passed() ? " PASSED" : isSkipped() ? " SKIPPED" : " FAILED " + problems);
    }
}
