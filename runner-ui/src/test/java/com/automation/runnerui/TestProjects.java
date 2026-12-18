package com.automation.runnerui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Builds a minimal framework-shaped folder for tests. */
final class TestProjects {

    private TestProjects() {
    }

    /**
     * Sites: demo (envs qa + prod, plus a .local file that must be ignored), shop.
     * Suites: smoke, regression, cross-browser, generic, framework, passing, failing, broken, slow.
     */
    static Path create(Path dir) throws IOException {
        Path sites = Files.createDirectories(dir.resolve("src/test/resources/sites"));
        Files.writeString(sites.resolve("demo.properties"), "base.url=https://demo.example.com\n");
        Files.writeString(sites.resolve("demo-prod.properties"), "base.url=https://prod.example.com\n");
        Files.writeString(sites.resolve("demo.local.properties"), "password=secret\n");
        Files.writeString(sites.resolve("shop.properties"), "base.url=https://shop.example.com\n");
        Path suites = Files.createDirectories(dir.resolve("src/test/resources/testng"));
        for (String suite : List.of("smoke", "regression", "cross-browser", "generic", "framework",
                "passing", "failing", "broken", "slow")) {
            Files.writeString(suites.resolve(suite + ".xml"), "<suite name=\"" + suite + "\"/>");
        }
        Path config = Files.createDirectories(dir.resolve("src/main/resources/config"));
        Files.writeString(config.resolve("default.properties"), "env=qa\n");
        Files.writeString(config.resolve("devices.properties"), "iphone-14.name=iPhone 14\niphone-14.width=390\n");
        return dir;
    }

    /** Runs {@link FakeMaven} with the test classpath instead of real Maven. */
    static CommandFactory fakeMaven() {
        Path java = Path.of(System.getProperty("java.home"), "bin", "java");
        return mavenArgs -> {
            List<String> cmd = new ArrayList<>(List.of(java.toString(), "-cp",
                    System.getProperty("java.class.path"), FakeMaven.class.getName()));
            cmd.addAll(mavenArgs);
            return cmd;
        };
    }
}
