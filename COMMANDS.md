# Cheat sheet: run commands

Every command is run from the project root (`D:\Automation_V0`).
Details of each suite are in [README.md](README.md); team rules are in [TEAM_RULES.md](TEAM_RULES.md).

---

## 0. Environment check (first time)

```bash
java -version      # need 17+
mvn -v             # need 3.9+
```

> If you get `java` / `mvn` not found right after installing, **open a new terminal** so the new PATH loads.
> Or set it for the current session only (PowerShell):
> ```powershell
> $env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-17.0.21.10002-hotspot"
> $env:Path = "$env:JAVA_HOME\bin;C:\Users\Kingdome\tools\apache-maven-3.9.9\bin;$env:Path"
> ```

---

## 0b. No commands: Test Runner UI

Double-click **`start-ui.bat`** (or `./start-ui.sh`) → the dashboard opens at http://localhost:8080:
pick suite / site / browser, click **▶ Chạy**, watch the live log, open the Allure report. Details: README.md.

```bash
start-ui.bat --port=8081                 # other port
mvn -f runner-ui/pom.xml verify          # build + test the dashboard itself
```

---

## 1. Run tests by suite

| Goal | Command | Browser? | Time (approx.) |
|---|---|---|---|
| Smoke (default) | `mvn clean test` | Yes | ~15 s |
| Full regression | `mvn clean test -Dsuite=regression` | Yes | ~20 s |
| Smoke on Chrome + Firefox + Edge in parallel | `mvn clean test -Dsuite=cross-browser` | Yes, 3 browsers | ~40 s |
| Generic checks GEN-01..10 | `mvn clean test -Dsuite=generic -Dgeneric.urls=<url>` | Yes | ~20 s / URL |
| Framework self-tests | `mvn clean test -Dsuite=framework` | Yes (local fixture server) | ~15 s |
| **API** (restful_booker site) | `mvn clean test -Dsite=restful_booker -Dsuite=regression` | No | ~30 s |

Add **`-Dheadless=true`** to run without opening a browser window (faster; required on CI).

> `smoke` / `regression` / `cross-browser` only run the tests of the site in **`-Dsite`** (default `demo_site`).
> The log prints `Site '<site>': running N test(s)...` so you can confirm the selection.

```bash
mvn clean test -Dsuite=regression -Dheadless=true                        # UI demo_site (~3 minutes)
mvn clean test -Dsuite=regression -Dsite=restful_booker                  # API
mvn clean test -Dsuite=smoke -Dsite=restful_booker                       # quick API smoke
```

```bash
mvn clean test -Dsuite=regression -Dheadless=true
```

---

## 2. Common parameters

Combine freely with any suite:

```bash
mvn clean test -Dsuite=regression -Dsite=demo_site -Denv=staging -Dbrowser=edge -Dheadless=true
```

| Parameter | Default | Values / meaning |
|---|---|---|
| `-Dsuite=` | `smoke` | `smoke`, `regression`, `cross-browser`, `generic`, `framework` |
| `-Dsite=` | `demo_site` | `demo_site` (UI), `restful_booker` (API). Reads `sites/<site>.properties` |
| `-Denv=` | `staging` | Also reads `sites/<site>-<env>.properties` if it exists |
| `-Dbrowser=` | `chrome` | `chrome`, `firefox`, `edge` (**do not** use with `cross-browser`) |
| `-Dheadless=` | `false` | `true` = no browser window |
| `-Dbase.url=` | per site | Override the site's root URL |
| `-Dpage.load.strategy=` | `eager` | `eager` = continue at DOM ready (page objects wait for their own elements); `normal` = wait for every resource |
| `-Dretry.count=` | auto | Empty = 1 on CI, 0 locally. `-Dretry.count=1` to force a retry locally |
| `-Dchromium.args=` | empty | Extra Chrome/Edge arguments, comma-separated. CI sets `--no-sandbox,--disable-dev-shm-usage` (Edge on Ubuntu) |
| `-Dremote=true -Dgrid.url=` | `false` | Run on Selenium Grid, e.g. `http://localhost:4444` |

> Every config key can be overridden with `-Dkey=value` or an environment variable `KEY_NAME`
> (e.g. `base.url` → `BASE_URL`). The full list is in `src/main/resources/config/default.properties`.

---

## 3. Generic checks (any website)

> ⚠️ Only run against websites the team **is allowed** to test (TEAM_RULES.md section 5).

```bash
# One URL
mvn clean test -Dsuite=generic -Dheadless=true -Dgeneric.urls=https://example.com

# Several URLs (comma separated)
mvn clean test -Dsuite=generic -Dheadless=true -Dgeneric.urls=https://a.com,https://b.com/page

# From a file: one URL per line, '#' starts a comment (filesystem path or classpath)
mvn clean test -Dsuite=generic -Dheadless=true -Dgeneric.urls.file=generic/urls-example.txt

# Use the site's base.url
mvn clean test -Dsuite=generic -Dheadless=true -Dsite=demo_site
```

Commonly used options:

```bash
-Dgeneric.skip=GEN-05,GEN-08              # skip some checks
-Dgeneric.load.max.ms=8000                # GEN-02 load time limit
-Dgeneric.links.external=false            # GEN-03 internal links only
-Dgeneric.links.max=50                    # GEN-03 cap on links checked
-Dgeneric.console.ignore="optimizely|gtm" # GEN-05 ignore third-party errors (regex)
-Dgeneric.viewports=1440x900,390x844      # GEN-07 viewports to check
-Dgeneric.a11y.fail.impacts=serious,critical  # GEN-08 stricter
```

> Note: the console check (GEN-05) only runs on Chrome/Edge; on Firefox it is reported as **skipped**.

---

## 4. Allure report

```bash
# Run the tests (results go to target/allure-results)
mvn clean test -Dsuite=regression -Dheadless=true

# Open the report in the browser (runs a local server; press Ctrl+C in the terminal to stop it)
mvn allure:serve

# Or generate static HTML: target/site/allure-maven-plugin/index.html
mvn allure:report
```

**Combine several suites in one report:** use `clean` on the **first** run only, so the earlier results are kept:

```bash
mvn clean test -Dsuite=regression -Dheadless=true
mvn test -Dsuite=generic -Dheadless=true -Dgeneric.urls.file=generic/urls-example.txt
mvn allure:serve
```

> The first time, the plugin downloads Node.js + Allure 3 CLI into `.allure/` (~165 MB, git-ignored), which takes about 1–2 minutes.

---

## 5. Run one class or method (debugging)

```bash
# One whole class
mvn clean test -Dtest=LoginTest -Dheadless=true

# One method
mvn clean test -Dtest=LoginTest#verifyLoginFailsWhenUserIsLockedOut -Dheadless=true

# Several classes / name patterns
mvn clean test -Dtest="LoginTest,GenericUrlsTest"
mvn clean test -Dtest="Generic*Test"
```

> ⚠️ `-Dtest` **bypasses the suite XML**, so the suite listeners do **not** load: no screenshot on failure,
> no retry, no Environment tab in Allure. Use it for quick debugging only; to confirm results, run the full suite.
>
> You can also run straight from IntelliJ with the ▶ button next to `@Test` (same caveat as above).

---

## 6. Code quality

```bash
mvn checkstyle:check     # code style + team bans (Thread.sleep, System.out, absolute XPath...)
mvn clean verify         # Checkstyle + compile + run tests (same as before a PR)
```

---

## 7. Logs & output

| What | Where |
|---|---|
| Full log | `target/logs/automation.log` |
| Allure results (raw) | `target/allure-results/` |
| Allure static HTML | `target/site/allure-maven-plugin/index.html` |
| TestNG / Surefire results | `target/surefire-reports/` |

---

## 8. Git workflow (summary of TEAM_RULES section 2)

```bash
git checkout develop && git pull
git checkout -b feature/AT-<ticket>-<short-description>

# ... code + run tests ...
mvn clean verify -Dheadless=true

git add -A
git commit -m "feat(<scope>): <short description>"
git push -u origin feature/AT-<ticket>-<short-description>
gh pr create --base develop          # open a PR into develop, fill in the template
```

- Never push directly to `main` / `develop`; merge with **Squash and merge**.
- Only the Lead merges into `main` (release).

### CI from the terminal (GitHub CLI)

```bash
gh pr checks                                   # status of pr-smoke on the current branch's PR
gh run list --limit 5                          # latest workflow runs
gh run watch                                   # follow a running workflow live

# Manual run with parameters (same as Actions > manual-run > Run workflow).
# Works only after the workflow exists on main (first release of develop into main).
gh workflow run manual-run.yml --ref develop -f site=demo_site -f suite=regression -f browser=firefox
gh workflow run manual-run.yml --ref develop -f suite=generic -f generic_urls=https://example.com
gh workflow run nightly-regression.yml --ref develop   # start the nightly by hand

# Download the Allure results of a run and open them locally
gh run download <run-id> -n allure-results-<name> -D target/allure-results
mvn allure:serve
```

Details (artifacts, Slack, GitHub Pages, secrets): README.md > **CI (GitHub Actions)**.

---

## 7b. Mobile web (device emulation)

```bash
mvn clean test -Dsuite=regression -Ddevice=iphone-14 -Dheadless=true    # iphone-14 | pixel-7 | ipad-air
```
Chrome / Edge only. Devices: `src/main/resources/config/devices.properties`. Details: README.md "Mobile web".

## 8a. Visual regression

```bash
mvn clean test -Dsuite=visual -Dsite=demo_site -Dheadless=true        # compare with baselines
mvn clean test -Dsuite=visual -Dvisual.update=true -Dheadless=true     # wanted UI change: retake baselines
```
First run on a new browser/OS: tests are SKIPPED and the screenshots become baselines in
`src/test/resources/visual/<site>/<browser>-<os>-<width>x<height>/` - review, then commit. Mismatch: actual and diff
images in `target/visual/failures/` and in the Allure report. Details: README.md "Visual regression".

## 8b. Selenium Grid (Docker)

```bash
docker compose up -d --wait                       # start hub + Chrome/Firefox/Edge nodes
docker compose ps                                 # all services should be "healthy"
mvn clean test -Dremote=true -Dgrid.url=http://localhost:4444 -Dbrowser=edge
mvn clean test -Dremote=true -Dgrid.url=http://localhost:4444 -Dsuite=cross-browser
docker compose logs -f firefox                    # node logs
docker compose down                               # stop and remove
```

Grid UI: http://localhost:4444/ui. Live view: http://localhost:7900 (Chrome), :7901 (Firefox), :7902 (Edge), password `secret`.
On CI: `gh workflow run manual-run.yml --ref develop -f suite=cross-browser -f grid=true`

---

## 9. Common problems

| Symptom | Cause / fix |
|---|---|
| `java` / `mvn` not found | Open a new terminal, or set PATH as in section 0 |
| `SessionNotCreatedException` | Browser not installed or mismatched → Selenium Manager downloads it automatically; check the network |
| Every test fails on `Missing required config 'base.url'` | Wrong `-Dsite` or the file `sites/<site>.properties` is missing |
| `Tests run: 0` | `-Dsite` does not match the package `com.automation.sites.<site>` of the tests |
| API returns HTTP 418 | The API requires `Accept: application/json` exactly — call it through `BaseApiClient` |
| Need a personal password locally | Create `src/test/resources/sites/<site>.local.properties` (git-ignored) |
| `cross-browser` only runs one browser | You passed `-Dbrowser` → remove it |
| `Navigation timed out after 30000 ms` | Machine overloaded (Firefox starts slowly when several instances run in parallel) or a slow page → run fewer suites at once, or raise `-Dtimeout.page.load=60` |
| GEN-05 skipped | Running on Firefox; switch to `-Dbrowser=chrome` or `edge` |
| `allure:serve` is slow the first time | It is downloading Node + Allure CLI (~165 MB), later runs are fast |
| Vietnamese text in the console looks garbled | Windows console encoding (Cp1252); the Allure report and the log file display it correctly |
