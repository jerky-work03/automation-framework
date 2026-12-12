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

# Chỉ kiểm tra code style
mvn checkstyle:check
```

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
src/test/java/com/automation/
  base/      BaseTest
  sites/<site>/pages | tests
src/test/resources/
  sites/     <site>.properties
  testng/    smoke.xml, regression.xml, cross-browser.xml
```

## Thêm website mới
Xem checklist tại [TEAM_RULES.md — mục 7](TEAM_RULES.md#7-thêm-website-mới--checklist). Dùng `sites/demo_site` làm mẫu.

## Site được hỗ trợ
| Site | URL | Ghi chú |
|---|---|---|
| `demo_site` | https://www.saucedemo.com | Site mẫu công khai |
