package com.automation.runnerui;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

/**
 * Stands in for Maven in tests (started as a real child process). Behaviour depends on -Dsuite=:
 * <ul>
 *   <li>passing  - 2 tests pass, exit 0</li>
 *   <li>failing  - 1 pass, 1 fail, exit 1</li>
 *   <li>broken   - no results (like a compile error), exit 1</li>
 *   <li>slow     - prints a line every 100 ms until killed</li>
 * </ul>
 * {@code allure:report} writes a minimal report. Output goes to stdout like Maven's.
 */
public final class FakeMaven {

    private FakeMaven() {
    }

    public static void main(String[] args) throws IOException {
        PrintStream out = new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8);
        List<String> list = List.of(args);
        Path target = Path.of("target");
        if (list.contains("allure:report")) {
            Path report = target.resolve("site/allure-maven-plugin");
            Files.createDirectories(report);
            Files.writeString(report.resolve("index.html"), "<html>fake report</html>");
            out.println("report generated");
            return;
        }
        String suite = list.stream().filter(a -> a.startsWith("-Dsuite=")).map(a -> a.substring(8))
                .findFirst().orElse("passing");
        out.println("[INFO] Scanning for projects... args=" + String.join(" ", args));
        out.println("[INFO] Tiếng Việt có dấu");
        switch (suite) {
            case "slow" -> {
                for (int i = 0; ; i++) {
                    out.println("working " + i);
                    LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(100));
                }
            }
            case "broken" -> {
                out.println("[ERROR] COMPILATION ERROR");
                System.exit(1);
            }
            case "failing" -> {
                writeResults(target, 1, 1);
                out.println("===== END loginWorks -> PASSED =====");
                out.println("===== END cartWorks -> FAILED =====");
                out.println("[ERROR] Tests run: 2, Failures: 1");
                System.exit(1);
            }
            default -> {
                writeResults(target, 2, 0);
                out.println("===== END loginWorks -> PASSED =====");
                out.println("===== END cartWorks -> PASSED =====");
                out.println("[INFO] BUILD SUCCESS");
            }
        }
    }

    private static void writeResults(Path target, int passed, int failed) throws IOException {
        Path reports = target.resolve("surefire-reports");
        Files.createDirectories(reports);
        Files.createDirectories(target.resolve("allure-results"));
        Files.writeString(target.resolve("allure-results/result.json"), "{}");
        String cartStatus = failed > 0 ? "FAIL" : "PASS";
        String exception = failed > 0
                ? "<exception class=\"java.lang.AssertionError\"><message><![CDATA[expected 2 but was 1]]>"
                        + "</message></exception>"
                : "";
        Files.writeString(reports.resolve("testng-results.xml"), """
                <?xml version="1.0" encoding="UTF-8"?>
                <testng-results ignored="5" total="%d" passed="%d" failed="%d" skipped="0">
                  <suite name="Fake"><test name="t"><class name="com.example.ShopTest">
                    <test-method status="PASS" name="loginWorks"/>
                    <test-method status="%s" name="cartWorks">%s</test-method>
                  </class></test></suite>
                </testng-results>
                """.formatted(passed + failed + 5, passed, failed, cartStatus, exception));
    }
}
