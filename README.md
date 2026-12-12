# Automation Testing Framework (Java)

Framework kiểm thử tự động dùng chung cho mọi website — Selenium 4 · TestNG · Maven.

- Kế hoạch: [PLAN.md](PLAN.md)
- Quy tắc team: [TEAM_RULES.md](TEAM_RULES.md)

## Yêu cầu
- JDK 17+
- Maven 3.9+
- Chrome / Edge / Firefox (driver được Selenium Manager tự tải)

## Chạy test

```bash
# Smoke (mặc định), site demo_site, Chrome
mvn clean test

# Chọn suite / site / môi trường / trình duyệt
mvn clean test -Dsuite=regression -Dsite=demo_site -Denv=staging -Dbrowser=edge

# Headless
mvn clean test -Dheadless=true

# Smoke trên cả Chrome, Firefox, Edge song song
mvn clean test -Dsuite=cross-browser

# Self-test của framework (không cần trình duyệt)
mvn clean test -Dsuite=framework

# Chỉ kiểm tra code style
mvn checkstyle:check
```

## Báo cáo Allure

```bash
mvn clean test -Dsuite=regression      # sinh kết quả vào target/allure-results
mvn allure:serve                       # mở báo cáo trên trình duyệt
mvn allure:report                      # hoặc sinh HTML tĩnh: target/site/allure-maven-plugin/index.html
```
- Lần đầu chạy, plugin tự tải Node.js + Allure 3 CLI vào thư mục `.allure/` (~165 MB, đã git-ignore). Lịch sử
  các lần chạy cũng lưu ở `.allure/history`.
- Khi test fail: tự động đính kèm **screenshot, URL, page source** (đã che mật khẩu).
- Mỗi thao tác trong `WebActions` / Page Object hiện thành một step.
- Tab Environment: site, env, browser, base URL, Java, OS.

## Retry & dữ liệu test
- `retry.count` để trống = tự động: **1 lần trên CI** (`CI=true`), **0 ở local**. Ép giá trị: `-Dretry.count=1`.
- JSON: `JsonReader.readList(TestDataPaths.forCurrentSite("login-data.json"), LoginCase.class)` →
  dùng `JsonReader.toDataProvider(...)` cho `@DataProvider`.
- Excel: `ExcelReader.readSheet("testdata/<site>/file.xlsx", "Sheet1")` → `List<Map<header, value>>`.
- Dữ liệu ngẫu nhiên: `FakerUtils.uniqueEmail()`, `username()`, `strongPassword()`...

| Tham số | Mặc định | Ý nghĩa |
|---|---|---|
| `suite` | `smoke` | File `src/test/resources/testng/<suite>.xml` |
| `site` | `demo_site` | Đọc `src/test/resources/sites/<site>.properties` |
| `env` | `staging` | Đọc thêm `sites/<site>-<env>.properties` nếu có |
| `browser` | `chrome` | `chrome` / `firefox` / `edge` |
| `headless` | `false` | Chạy không giao diện |
| `remote` / `grid.url` | `false` / `http://localhost:4444` | Chạy trên Selenium Grid |
| `base.url` | theo site | Ghi đè URL gốc |

Mọi key có thể ghi đè bằng `-Dkey=value` hoặc biến môi trường `KEY_NAME` (vd `base.url` → `BASE_URL`).

Log: console + `target/logs/automation.log`.

## Cấu trúc

```
src/main/java/com/automation/core/
  config/    ConfigManager, ConfigKeys
  driver/    DriverFactory, DriverManager (ThreadLocal), BrowserType
  base/      BasePage, BaseComponent
  actions/   WebActions — mọi thao tác element đi qua đây
  waits/     WaitUtils — explicit wait
  listeners/ FailureArtifactsListener, RetryAnalyzer/RetryTransformer, AllureEnvironmentListener
  reporting/ AllureAttachments
src/main/java/com/automation/utils/
             JsonReader, ExcelReader, FakerUtils, TestDataPaths, DataProviders
src/test/java/com/automation/
  base/      BaseTest
  framework/ Self-test của framework (group "framework")
  sites/<site>/pages | data | tests
src/test/resources/
  sites/     <site>.properties
  testdata/  <site>/*.json | *.xlsx
  testng/    smoke.xml, regression.xml, cross-browser.xml, framework.xml
```

## Thêm website mới
Xem checklist tại [TEAM_RULES.md — mục 7](TEAM_RULES.md#7-thêm-website-mới--checklist). Dùng `sites/demo_site` làm mẫu.

## Site được hỗ trợ
| Site | URL | Ghi chú |
|---|---|---|
| `demo_site` | https://www.saucedemo.com | Site mẫu công khai |
