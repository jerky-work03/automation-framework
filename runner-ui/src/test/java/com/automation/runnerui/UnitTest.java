package com.automation.runnerui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Pure logic: settings, catalog, request validation, Maven args, result parsing, storage, host guard. */
class UnitTest {

    @TempDir
    Path tmp;

    private static RunRequest request(String site, String suite, String browser, String env, boolean grid,
                                      String gridUrl, String urls) {
        return new RunRequest(site, suite, browser, env, true, grid, gridUrl, urls).normalized();
    }

    @Nested
    class Devices {
        @Test
        void deviceIsListedValidatedAndPassedToMaven() throws IOException {
            ProjectCatalog catalog = new ProjectCatalog(TestProjects.create(tmp));
            assertThat(catalog.devices()).containsExactly(new ProjectCatalog.Device("iphone-14", "iPhone 14"));

            RunRequest phone = new RunRequest("demo", "smoke", "edge", "qa", true, false, "", "", "iphone-14")
                    .normalized();
            assertThat(phone.validate(catalog)).isEmpty();
            assertThat(MavenArgs.testRun(phone)).contains("-Ddevice=iphone-14", "-Dbrowser=edge");
            assertThat(MavenArgs.testRun(request("demo", "smoke", "chrome", "qa", false, "", "")))
                    .noneMatch(a -> a.startsWith("-Ddevice"));

            for (String[] bad : new String[][] {{"chrome", "nokia"}, {"chrome", "-Dx=1"}, {"firefox", "iphone-14"}}) {
                assertThat(new RunRequest("demo", "smoke", bad[0], "qa", true, false, "", "", bad[1]).normalized()
                        .validate(catalog)).as(String.join("/", bad)).hasSize(1);
            }
            assertThat(new RunRequest("demo", "cross-browser", "", "qa", true, false, "", "", "iphone-14")
                    .normalized().validate(catalog)).singleElement().asString().contains("Chrome hoặc Edge");
        }
    }

    @Nested
    class Settings {
        @Test
        void readsOptionsAndDetectsProjectFromSubfolder() throws IOException {
            Path project = TestProjects.create(tmp);
            Path sub = Files.createDirectories(project.resolve("runner-ui"));
            AppSettings s = AppSettings.from(new String[] {"--port=9123", "--open"}, Map.of(), sub);
            assertThat(s.projectRoot()).isEqualTo(project.toAbsolutePath().normalize());
            assertThat(s.port()).isEqualTo(9123);
            assertThat(s.openBrowser()).isTrue();
            assertThat(s.dataDir()).isEqualTo(s.projectRoot().resolve(".runner-ui"));
        }

        @Test
        void portFromEnvAndBadOptionsRejected() throws IOException {
            Path project = TestProjects.create(tmp);
            assertThat(AppSettings.from(new String[0], Map.of("RUNNER_UI_PORT", "8181"), project).port())
                    .isEqualTo(8181);
            assertThatThrownBy(() -> AppSettings.from(new String[] {"--port=0"}, Map.of(), project))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> AppSettings.from(new String[] {"--wat"}, Map.of(), project))
                    .hasMessageContaining("Unknown option");
            assertThatThrownBy(() -> AppSettings.from(new String[0], Map.of(), tmp.resolve("other/nowhere")))
                    .hasMessageContaining("Not the test framework root");
        }
    }

    @Nested
    class Catalog {
        @Test
        void listsSitesWithEnvsIgnoringLocalFilesAndSuitesInUsualOrder() throws IOException {
            ProjectCatalog catalog = new ProjectCatalog(TestProjects.create(tmp));
            assertThat(catalog.sites()).containsExactly(
                    new ProjectCatalog.Site("demo", "https://demo.example.com", List.of("prod", "qa")),
                    new ProjectCatalog.Site("shop", "https://shop.example.com", List.of("qa")));
            assertThat(catalog.suites()).extracting(ProjectCatalog.Suite::name).startsWith(
                    "smoke", "regression", "cross-browser", "generic", "framework");
            assertThat(catalog.defaultEnv()).isEqualTo("qa");
            assertThat(catalog.hasEnv("demo", "prod")).isTrue();
            assertThat(catalog.hasEnv("shop", "prod")).isFalse();
        }
    }

    @Nested
    class Requests {
        @Test
        void validRequestHasNoErrors() throws IOException {
            ProjectCatalog catalog = new ProjectCatalog(TestProjects.create(tmp));
            assertThat(request("demo", "smoke", "firefox", "prod", false, "", "").validate(catalog)).isEmpty();
            assertThat(request("demo", "generic", "chrome", "qa", true, "http://grid:4444",
                    "https://a.example.com\nhttps://b.example.com/x?y=1").validate(catalog)).isEmpty();
        }

        @Test
        void rejectsUnknownValuesAndUnsafeInput() throws IOException {
            ProjectCatalog catalog = new ProjectCatalog(TestProjects.create(tmp));
            assertThat(request("demo & calc", "smoke", "chrome", "qa", false, "", "").validate(catalog))
                    .anyMatch(e -> e.startsWith("Site"));
            assertThat(request("nosuch", "smoke", "chrome", "qa", false, "", "").validate(catalog))
                    .anyMatch(e -> e.startsWith("Site"));
            assertThat(request("demo", "nosuch", "chrome", "qa", false, "", "").validate(catalog))
                    .anyMatch(e -> e.startsWith("Suite"));
            assertThat(request("demo", "smoke", "opera", "qa", false, "", "").validate(catalog))
                    .anyMatch(e -> e.startsWith("Trình duyệt"));
            assertThat(request("shop", "smoke", "chrome", "prod", false, "", "").validate(catalog))
                    .anyMatch(e -> e.startsWith("Môi trường"));
            assertThat(request("demo", "smoke", "chrome", "qa", true, "file:///etc/passwd", "").validate(catalog))
                    .anyMatch(e -> e.startsWith("Grid URL"));
            assertThat(request("demo", "smoke", "chrome", "qa", false, "", "https://a.com").validate(catalog))
                    .anyMatch(e -> e.contains("generic"));
            assertThat(request("demo", "generic", "chrome", "qa", false, "",
                    "javascript:alert(1) https://ok.com \"https://x.com\"").validate(catalog))
                    .filteredOn(e -> e.startsWith("URL không hợp lệ")).hasSize(2);
        }

        @Test
        void crossBrowserIgnoresBrowserAndFrameworkIgnoresSite() throws IOException {
            ProjectCatalog catalog = new ProjectCatalog(TestProjects.create(tmp));
            assertThat(request("demo", "cross-browser", "", "qa", false, "", "").validate(catalog)).isEmpty();
            assertThat(request("demo_site", "framework", "chrome", "qa", false, "", "").validate(catalog)).isEmpty();
        }
    }

    @Nested
    class Args {
        @Test
        void buildsTestRunArguments() {
            assertThat(MavenArgs.testRun(request("demo", "smoke", "edge", "qa", false, "", ""))).containsExactly(
                    "-B", "clean", "test", "-Dsuite=smoke", "-Dsite=demo", "-Denv=qa", "-Dheadless=true",
                    "-Dbrowser=edge");
        }

        @Test
        void crossBrowserHasNoBrowserGridAndUrlsAdded() {
            List<String> args = MavenArgs.testRun(request("demo", "cross-browser", "chrome", "qa", true,
                    "http://grid:4444", ""));
            assertThat(args).noneMatch(a -> a.startsWith("-Dbrowser=")).contains("-Dremote=true",
                    "-Dgrid.url=http://grid:4444");
            assertThat(MavenArgs.testRun(request("demo", "generic", "chrome", "qa", false, "",
                    " https://a.com ,\nhttps://b.com "))).contains("-Dgeneric.urls=https://a.com,https://b.com");
        }

        @Test
        void launcherCallsJavaDirectlyWithoutShell() throws IOException {
            Path maven = tmp.resolve("maven");
            Files.createDirectories(maven.resolve("boot"));
            Files.createDirectories(maven.resolve("bin"));
            Files.writeString(maven.resolve("bin/m2.conf"), "");
            Files.writeString(maven.resolve("boot/plexus-classworlds-2.8.0.jar"), "");
            MavenLauncher launcher = new MavenLauncher(Path.of("java"), maven, tmp);
            List<String> cmd = launcher.command(List.of("-Dgeneric.urls=https://a.com/?x=1&y=2"));
            assertThat(cmd.get(0)).isEqualTo("java");
            assertThat(cmd).contains("org.codehaus.plexus.classworlds.launcher.Launcher")
                    .endsWith("-Dgeneric.urls=https://a.com/?x=1&y=2")
                    .noneMatch(a -> a.contains("cmd.exe") || a.equals("/c") || a.equals("sh"));
            assertThat(MavenLauncher.findMavenHome(Map.of("MAVEN_HOME", maven.toString()))).contains(maven);
            assertThat(MavenLauncher.findMavenHome(Map.of("MAVEN_HOME", tmp.resolve("x").toString(), "PATH", "")))
                    .isEmpty();
        }
    }

    @Nested
    class Results {
        @Test
        void parsesCountsAndKeepsOnlyTestsThatFinallyFailed() throws IOException {
            Path file = tmp.resolve("testng-results.xml");
            Files.writeString(file, """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <testng-results ignored="22" total="30" passed="5" failed="2" skipped="1">
                      <suite name="S"><test name="T">
                        <class name="a.LoginTest">
                          <test-method status="FAIL" name="setUpDriver" is-config="true">
                            <exception class="org.openqa.selenium.SessionNotCreatedException"/>
                          </test-method>
                          <test-method status="FAIL" name="flaky"><exception class="E">
                            <message><![CDATA[first try]]></message></exception></test-method>
                          <test-method status="PASS" name="flaky"/>
                          <test-method status="FAIL" name="broken"><params><param index="0"><value>
                            <![CDATA[user1]]></value></param></params><exception class="E">
                            <message><![CDATA[expected 1 but was 2]]></message></exception></test-method>
                          <test-method status="PASS" name="broken"><params><param index="0"><value>
                            <![CDATA[user2]]></value></param></params></test-method>
                        </class>
                      </test></suite>
                    </testng-results>
                    """);
            TestNgResults.Summary s = TestNgResults.read(file).orElseThrow();
            assertThat(s.total()).isEqualTo(8);
            assertThat(s.failedTests()).extracting(TestNgResults.FailedTest::method)
                    .containsExactly("setUpDriver", "broken");
            assertThat(s.failedTests().get(0).config()).isTrue();
            assertThat(s.failedTests().get(0).message()).isEqualTo("org.openqa.selenium.SessionNotCreatedException");
            assertThat(s.failedTests().get(1).message()).isEqualTo("expected 1 but was 2");
            assertThat(s.failedTests().get(1).className()).isEqualTo("a.LoginTest");
        }

        @Test
        void rejectsDoctypeAndMissingFile() throws IOException {
            Path file = tmp.resolve("evil.xml");
            Files.writeString(file, "<?xml version=\"1.0\"?><!DOCTYPE x [<!ENTITY e SYSTEM \"file:///c:/x\">]>"
                    + "<testng-results passed=\"1\">&e;</testng-results>");
            assertThat(TestNgResults.read(file)).isEmpty();
            assertThat(TestNgResults.read(tmp.resolve("missing.xml"))).isEmpty();
        }
    }

    @Nested
    class Store {
        @Test
        void savesListsNewestFirstMarksInterruptedAndPrunes() {
            RunStore store = new RunStore(tmp, RunnerUiApp.objectMapper(), 2);
            RunRequest req = request("demo", "smoke", "chrome", "qa", false, "", "");
            Instant t = Instant.parse("2026-12-14T00:00:00Z");
            store.save(RunRecord.started("20261214-000001-000", req, t)
                    .finished(RunRecord.Status.PASSED, t, 0, null, false, null));
            store.save(RunRecord.started("20261214-000002-000", req, t));
            store.save(RunRecord.started("20261214-000003-000", req, t)
                    .finished(RunRecord.Status.FAILED, t, 1, null, true, null));

            assertThat(store.list()).extracting(RunRecord::id)
                    .containsExactly("20261214-000003-000", "20261214-000002-000", "20261214-000001-000");
            store.markInterrupted(t);
            assertThat(store.find("20261214-000002-000").orElseThrow().status()).isEqualTo(RunRecord.Status.ERROR);
            assertThat(store.find("20261214-000003-000").orElseThrow().request()).isEqualTo(req);

            store.prune();
            assertThat(store.list()).extracting(RunRecord::id)
                    .containsExactly("20261214-000003-000", "20261214-000002-000");
        }

        @Test
        void rejectsPathTraversalIds() {
            RunStore store = new RunStore(tmp, RunnerUiApp.objectMapper(), 5);
            assertThat(store.find("../../etc")).isEmpty();
            assertThatThrownBy(() -> store.runDir("..\\x")).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class HostGuard {
        @Test
        void onlyLocalHostsAllowed() {
            assertThat(WebServer.isLocalHost("localhost:8080")).isTrue();
            assertThat(WebServer.isLocalHost("127.0.0.1:8080")).isTrue();
            assertThat(WebServer.isLocalHost("[::1]:8080")).isTrue();
            assertThat(WebServer.isLocalHost("LOCALHOST")).isTrue();
            assertThat(WebServer.isLocalHost("evil.com")).isFalse();
            assertThat(WebServer.isLocalHost("localhost.evil.com:8080")).isFalse();
            assertThat(WebServer.isLocalHost("")).isFalse();
            assertThat(WebServer.isLocalHost(null)).isFalse();
        }
    }
}
