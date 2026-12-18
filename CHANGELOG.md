# Changelog

Format: [Keep a Changelog](https://keepachangelog.com/), versions follow [SemVer](https://semver.org/).

## [Unreleased]

### Added
- **Mobile web**: `-Ddevice=iphone-14` (also `pixel-7`, `ipad-air`) makes Chrome / Edge emulate a phone or tablet:
  viewport, pixel ratio, touch and user agent. Devices in `config/devices.properties`. Visual baselines are kept per
  device. Dashboard: "Thiết bị" picker; `manual-run`: `device` input; nightly runs `demo_site` regression and visual
  on an emulated iPhone 14.
- **Visual regression**: `VisualCheck.page(name)` / `VisualCheck.element(name, locator)` compare a screenshot with a
  baseline image, with regions to ignore. Baselines per site, browser, OS and window size in
  `src/test/resources/visual/`; a missing one is created (test SKIPPED) for review; `-Dvisual.update=true` retakes
  them. A mismatch fails with expected / actual / diff images in Allure. Suite `visual` with 4 checks on `demo_site`,
  run nightly on Chrome (Linux); `manual-run` and the dashboard offer it too.

### Fixed
- Browsers sometimes failed to start on CI (`Timed out receiving message from renderer` in `setUpDriver`, seen on
  Edge and Chrome): with many browsers starting at once on a small runner, a fresh window did not answer its first
  command. Now at most `browser.start.parallel` (2) browsers start at the same time, a start that does not answer
  is retried once, and the window size is given at launch (`--window-size`, Firefox `--width/--height`).

## [1.3.0] - 2026-12-18

### Added
- Runner UI: **＋ Thêm site** form. Enter a name, type (website / API) and base URL; the dashboard creates the config
  file, a page object or API client and one smoke test that runs right away. Existing sites are never overwritten.
- Runner UI: **☁ Chạy trên GitHub** starts `manual-run` with the form values on a pushed branch, **🌙 Chạy nightly**
  starts the nightly regression, and a table follows their latest runs. Uses the GitHub CLI login; no token is stored.
- `manual-run` runs are named after their suite, site, browser and environment.
- `test.threads` setting: lowers how many tests run in parallel, per site (`sites/<site>.properties`) or per run
  (`-Dtest.threads=2`, `threads` input of `manual-run`).

### Changed
- Nightly: `demo_site` on Edge runs 2 tests at a time (it timed out starting 4 browsers at once on the runner).
- Nightly no longer runs `skyline`: its live data (Open-Meteo) often does not load on GitHub runners. Run it
  locally or with `manual-run`.

### Fixed
- `skyline`: waits up to 30 s for live data (`skyline.data.timeout`), runs 2 tests at a time, and no longer fails
  when the page re-renders while it opens.

## [1.2.0] - 2026-12-17

### Added
- Runner UI: when "Selenium Grid" is ticked, the Grid URL is checked (`GET /status`) before the run starts.
  A wrong URL (e.g. the website under test) or a Grid that is off/not ready gets a clear message instead of
  every browser test ending SKIPPED.
- Site `skyline` (Skyline Global weather): city search (5 tests) and 7-day forecast (4 tests), run nightly.

### Fixed
- `WebActions.scrollIntoView` scrolls instantly, so a click right after it no longer misses on pages
  with CSS `scroll-behavior: smooth`.

## [1.1.0] - 2026-12-14

### Added
- **Test Runner UI** (`runner-ui/`, `start-ui.bat` / `start-ui.sh`): local web dashboard to run suites without
  typing commands - run form, live log with Stop, results with failed tests and per-run Allure report, history.
- CI: pr-smoke also builds and tests runner-ui (20 tests with a fake Maven process).

### Fixed
- Runner UI: Stop on Linux/macOS was reported as ERROR instead of STOPPED.

## [1.0.0] - 2026-12-13

First stable release: a Java 17 / Selenium 4 / TestNG framework for testing any website, UI and API.

### Core (phase 1-2)
- Layered config: `-D` > env var > `sites/<site>.local.properties` > `<site>-<env>.properties` > `<site>.properties`
  > `config/default.properties`.
- Thread-safe drivers (Chrome, Firefox, Edge; local or Selenium Grid), explicit waits only, `WebActions` with
  logging and Allure steps, `BasePage` / `BaseComponent`.
- Allure 3 report: steps, environment tab, screenshot + URL + sanitized page source on failure.
- Retry once on CI only; test data from JSON, Excel and Datafaker.
- Secrets never reach logs or reports (`typeSecret`, masked API headers and fields).

### Generic checks (phase 3)
- GEN-01..GEN-10 for any URL: page load, load time, broken links, images, console errors, SEO, responsive,
  accessibility (axe-core), security headers, favicon / 404 page.

### Sites (phase 4)
- `demo_site` (saucedemo): login, inventory, sorting, cart, checkout, session - 26 regression tests.
- `restful_booker`: REST Assured API tests with JSON schema validation - 12 tests.
- Per-site test selection with `-Dsite`; guide in `docs/ADD_NEW_SITE.md`.

### CI/CD (phase 5)
- GitHub Actions: `pr-smoke` on every PR, `nightly-regression` (3 browsers + API + Grid), `manual-run`.
- Job summary with failed tests, Allure report/results as artifacts, optional Slack and GitHub Pages.

### Stability (phase 6)
- Selenium Grid via `docker-compose.yml` (hub + Chrome/Firefox/Edge nodes), `grid` option in CI.
- `chromium.args` config (CI passes `--no-sandbox` for Edge on Ubuntu runners).
- Flaky review: the only retried test on CI (burger menu click lost under eager page load) fixed.
- Fixed: CI passed `-Dbrowser` to the cross-browser suite, so it ran on Chrome only.
