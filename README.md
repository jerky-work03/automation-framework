# Automation Testing Framework (Java)

Framework kiểm thử tự động dùng chung cho mọi website — Selenium 4 · TestNG · Maven.

- Kế hoạch: [PLAN.md](PLAN.md)
- Quy tắc team: [TEAM_RULES.md](TEAM_RULES.md)
- Thêm website mới: [docs/ADD_NEW_SITE.md](docs/ADD_NEW_SITE.md)
- **Toàn bộ lệnh chạy: [COMMANDS.md](COMMANDS.md)** (suite, tham số, generic checks, Allure, debug, lỗi thường gặp)
- **Không muốn gõ lệnh? Nhấp đúp `start-ui.bat`** → dashboard chạy test trên trình duyệt (xem [Test Runner UI](#test-runner-ui-dashboard))

## Test Runner UI (dashboard)

Chạy test bằng giao diện web thay vì dòng lệnh.

**Mở:** nhấp đúp **`start-ui.bat`** (Windows) hoặc chạy `./start-ui.sh` (macOS/Linux). Trình duyệt tự mở
http://localhost:8080. Đóng cửa sổ đen để tắt dashboard (test đang chạy cũng dừng theo).

1. **Chạy test:** chọn Suite, Site, Trình duyệt, Môi trường, tick *Chạy ẩn* / *Selenium Grid*; với suite `generic`
   nhập URL (mỗi dòng 1 URL). Bấm **▶ Chạy**. Danh sách site/suite tự đọc từ project, thêm site mới là có ngay.
2. **Theo dõi:** log hiện trực tiếp, bộ đếm pass/fail cập nhật theo từng test. **■ Dừng** tắt luôn Maven và mọi
   trình duyệt đang mở.
3. **Kết quả:** tổng / pass / fail / skip, danh sách test fail kèm thông báo lỗi, nút **📊 Mở báo cáo Allure**.
4. **Lịch sử:** 50 lần chạy gần nhất (bấm 1 dòng để xem lại log, kết quả, báo cáo). Lưu ở thư mục `.runner-ui/`
   (git-ignored).
5. **Thêm site:** bấm **＋ Thêm site**, nhập tên, loại (Website / API) và Base URL. Dashboard sinh file cấu hình và
   khung code kèm 1 smoke test chạy được ngay; không ghi đè site đã có.
6. **Chạy trên GitHub Actions:** chọn nhánh rồi bấm **☁ Chạy trên GitHub** (dùng code đã push, không phải code trên
   máy), hoặc **🌙 Chạy nightly**. Bảng *GitHub Actions* hiện trạng thái các lần chạy gần đây. Cần
   [GitHub CLI](https://cli.github.com) đã đăng nhập (`gh auth login`); dashboard không lưu token.

Lưu ý:
- Mỗi lúc chỉ chạy **1** lần (các lần chạy dùng chung thư mục `target/`). Đừng chạy `mvn` ở terminal cùng lúc.
- Dashboard chỉ nghe trên máy bạn (`127.0.0.1`), không ai khác trong mạng truy cập được. Chỉ nhận giá trị chọn
  sẵn và URL `http(s)` hợp lệ, không chạy lệnh tùy ý.
- Cổng khác: `start-ui.bat --port=8081`. Code ở thư mục `runner-ui/` (Java 17, Javalin), test:
  `mvn -f runner-ui/pom.xml verify`.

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

# Self-test của framework (utils + generic checkers trên fixture server local)
mvn clean test -Dsuite=framework -Dheadless=true

# Chỉ kiểm tra code style
mvn checkstyle:check
```

## Generic checks (mọi website)

```bash
# 1 hoặc nhiều URL
mvn clean test -Dsuite=generic -Dheadless=true -Dgeneric.urls=https://example.com,https://example.org
# Từ file (filesystem hoặc classpath), mỗi dòng 1 URL, '#' là comment
mvn clean test -Dsuite=generic -Dheadless=true -Dgeneric.urls.file=generic/urls-example.txt
# Không truyền gì = dùng base.url của site (-Dsite=...)
```

> Chỉ chạy lên website team **được phép** kiểm thử (TEAM_RULES mục 5). Link checker gửi tối đa
> `generic.links.threads` request song song.

| Mã | Kiểm tra | Fail khi |
|---|---|---|
| GEN-01 | Trang tải được | HTTP ≠ 200 hoặc `<title>` rỗng |
| GEN-02 | Thời gian tải | `loadEventEnd` > `generic.load.max.ms` (mặc định 5000) |
| GEN-03 | Link gãy | Link trả 4xx/5xx hoặc không phản hồi (trừ `generic.links.not.broken.statuses`: 401,403,429,999) |
| GEN-04 | Ảnh lỗi | Ảnh tải xong nhưng không hiển thị được (xác nhận lại qua HTTP) |
| GEN-05 | Lỗi console | Có log mức SEVERE — chỉ Chrome/Edge, Firefox bị skip |
| GEN-06 | SEO | Thiếu title / meta description, hoặc số `<h1>` ≠ 1 |
| GEN-07 | Responsive | Có scroll ngang ở `generic.viewports` (mặc định 1920, 768, 375) — kèm ảnh mỗi viewport |
| GEN-08 | Accessibility | axe-core có vi phạm mức `generic.a11y.fail.impacts` (mặc định critical) |
| GEN-09 | Bảo mật | Không HTTPS hoặc thiếu header trong `generic.security.required.headers` |
| GEN-10a | Favicon | Favicon không tải được (HTTP ≠ 200) |
| GEN-10b | Trang 404 | URL không tồn tại không trả 404/410 (soft 404) |

- Mỗi check đính kèm report (problems + notes) vào Allure; notes không làm fail test.
- Tắt check cho 1 site: `generic.skip=GEN-05,GEN-08` trong `sites/<site>.properties`.
- Bỏ qua lỗi console của bên thứ ba: `generic.console.ignore=optimizely|googletagmanager`.
- Toàn bộ tham số: mục "Generic checks" trong `src/main/resources/config/default.properties`.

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

## Mobile web (giả lập điện thoại)

Chạy test như trên điện thoại: Chrome/Edge giả lập màn hình, độ nét, cảm ứng và user-agent của máy.

```bash
mvn clean test -Dsuite=regression -Dsite=demo_site -Ddevice=iphone-14 -Dheadless=true
mvn clean test -Dsuite=visual -Ddevice=iphone-14 -Dheadless=true      # ảnh chuẩn riêng cho iPhone
```
- Thiết bị có sẵn: `iphone-14`, `pixel-7`, `ipad-air`. Thêm máy khác trong `src/main/resources/config/devices.properties`
  (tên, kích thước, độ nét, user-agent).
- Dashboard: ô **Thiết bị**. CI: ô `device` của `manual-run`; nightly chạy regression + visual `demo_site` trên iPhone 14.
- Chỉ Chrome và Edge (Firefox không giả lập được). Đây là **giả lập**, không phải Safari trên iPhone thật: lỗi chỉ có
  trên Safari iOS cần thiết bị thật hoặc dịch vụ như BrowserStack.

## Visual regression (so sánh ảnh)

Chụp màn hình rồi so với **ảnh chuẩn**, bắt lỗi giao diện mà test chức năng không thấy (lệch layout, mất icon,
sai màu...).

```bash
mvn clean test -Dsuite=visual -Dsite=demo_site -Dheadless=true     # so sánh
mvn clean test -Dsuite=visual -Dvisual.update=true -Dheadless=true  # giao diện đổi có chủ đích: chụp lại ảnh chuẩn
```
- Viết test: `VisualCheck.page("ten-anh")` (cả màn hình) hoặc `VisualCheck.element("ten-anh", locator)`. Thêm
  locator vào cuối để **bỏ qua** vùng hay đổi (giờ, năm, quảng cáo): `VisualCheck.page("home", page.clock())`.
  Test để group `visual` (xem `demo_site/tests/VisualTest`).
- Ảnh chuẩn: `src/test/resources/visual/<site>/<trình duyệt>-<hệ điều hành>-<rộng>x<cao hoặc thiết bị>/`. Font hiển thị khác nhau
  giữa Windows và Linux nên mỗi tổ hợp có bộ ảnh riêng (CI dùng `chrome-linux-1920x1080`).
- **Chưa có ảnh chuẩn:** lần chạy đầu tự lưu ảnh và test báo **SKIPPED**. Mở ảnh xem đúng chưa rồi commit. Trên CI
  ảnh mới nằm trong artifact `visual-...`: tải về, chép vào thư mục trên rồi commit.
- **Khi lệch:** test fail, báo cáo Allure có 3 ảnh: chuẩn, thực tế, và ảnh khác biệt (**đỏ** = pixel khác). Ảnh cũng
  lưu ở `target/visual/failures/`.
- Ngưỡng: `visual.tolerance` (mức lệch màu bỏ qua, mặc định 16/255) và `visual.max.diff.ratio` (tỉ lệ pixel khác cho
  phép, mặc định 0.1%) trong `default.properties` hoặc file của site.

## Selenium Grid (Docker)

Chạy test trên Grid thay vì trình duyệt cài trên máy. Cần Docker (Docker Desktop trên Windows/Mac).

```bash
docker compose up -d --wait                                   # hub + node Chrome, Firefox, Edge
mvn clean test -Dremote=true -Dgrid.url=http://localhost:4444 -Dbrowser=firefox
mvn clean test -Dremote=true -Dgrid.url=http://localhost:4444 -Dsuite=cross-browser   # cả 3 trình duyệt
docker compose down
```
- Giao diện Grid: http://localhost:4444/ui. Xem trực tiếp trình duyệt đang chạy (noVNC, mật khẩu `secret`):
  Chrome :7900, Firefox :7901, Edge :7902. Muốn nhìn thấy giao diện thì chạy với `-Dheadless=false`.
- Mỗi node mặc định chạy **2 phiên** song song: `NODE_MAX_SESSIONS=4 docker compose up -d` để tăng (mỗi trình duyệt
  tốn ~1 GB RAM). Test vượt quá số phiên sẽ xếp hàng chờ tối đa 5 phút.
- Image được ghim cùng phiên bản Selenium trong `pom.xml`. Khi nâng Selenium, đổi tag trong `docker-compose.yml`.
- Trên CI: nightly chạy `cross-browser` qua Grid; `manual-run` có ô **grid**.

## CI (GitHub Actions)

| Workflow | Khi nào chạy | Nội dung |
|---|---|---|
| `pr-smoke` | Mỗi PR vào `develop` / `main` (bỏ qua PR chỉ sửa `.md`/`docs/`) | Compile + Checkstyle → smoke `demo_site`, smoke `restful_booker`, self-test `framework` (Chrome headless) |
| `nightly-regression` | 01:00 giờ VN hằng đêm, hoặc bấm tay | Regression `demo_site` trên Chrome/Firefox/Edge + `restful_booker` (API) + visual `demo_site` + regression và visual trên iPhone 14 (giả lập), test nhánh `develop`. `skyline` chỉ chạy ở máy hoặc `manual-run` (dữ liệu Open-Meteo không tải ổn định trên runner GitHub) |
| `manual-run` | Bấm tay: Actions → manual-run → *Run workflow* | Tự chọn site, suite, browser, env, generic URLs |

Cả 3 dùng chung `.github/workflows/run-tests.yml`.

- **Xem kết quả:** trang của lần chạy → bảng tóm tắt (tổng/pass/fail + tên test fail). Báo cáo Allure ở mục
  *Artifacts*: `allure-report-<tên>` (HTML) và `allure-results-<tên>` (kết quả thô), giữ 14 ngày.
- **Mở báo cáo đã tải về:** báo cáo Allure cần chạy qua web server, không mở trực tiếp `index.html` được. Dễ nhất:
  giải nén `allure-results-<tên>` vào `target/allure-results` rồi chạy `mvn allure:serve`.
- **Lưu ý:** GitHub chỉ cho chạy theo lịch (`schedule`) và bấm tay (`workflow_dispatch`) với workflow **đã có trên
  nhánh mặc định `main`**. Vì vậy `nightly-regression` và `manual-run` chỉ hoạt động sau khi release `develop` →
  `main` lần đầu. `pr-smoke` chạy được ngay. Sau đó, ô *Use workflow from* chọn nhánh nào thì test code nhánh đó
  (riêng nightly luôn test `develop`).
- **Thông báo:** đặt secret `SLACK_WEBHOOK_URL` (Slack Incoming Webhook) để nhận tin khi nightly fail. GitHub cũng
  tự gửi email khi lần chạy theo lịch bị fail.
- **GitHub Pages (tùy chọn, mặc định tắt):** repo private cần gói trả phí mới có Pages. Khi có: Settings → Pages →
  Source = *GitHub Actions*, rồi tạo repository variable `ALLURE_PAGES=true` → nightly đăng báo cáo lên Pages.
- **Mật khẩu/token của site:** lưu ở GitHub Secrets, rồi map thành biến môi trường trong bước *Run tests* của
  `run-tests.yml` (ví dụ `MY_SITE_PASSWORD: ${{ secrets.MY_SITE_PASSWORD }}`). Không bao giờ ghi vào file.
- Trên CI biến `CI=true` có sẵn → retry tự động 1 lần.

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
  base/      BasePage, BaseComponent, BaseApiClient
  api/       AllureApiFilter — ghi request/response vào Allure (đã che secret)
  actions/   WebActions — mọi thao tác element đi qua đây
  waits/     WaitUtils — explicit wait
  listeners/ FailureArtifactsListener, RetryAnalyzer/RetryTransformer, AllureEnvironmentListener
  reporting/ AllureAttachments, SecretMasker
src/main/java/com/automation/generic/
             CheckResult, GenericConfig, GenericUrls, HttpProbe + 1 checker cho mỗi nhóm GEN-xx
src/main/java/com/automation/utils/
             JsonReader, ExcelReader, FakerUtils, TestDataPaths, DataProviders
src/test/java/com/automation/
  base/      BaseTest
  framework/ Self-test của framework (group "framework"), fixture server local
  generic/tests/ GenericBrowserChecksTest, GenericHttpChecksTest
  sites/<site>/pages | components | api | model | data | support | tests
src/test/resources/
  sites/     <site>.properties
  testdata/  <site>/*.json | *.xlsx
  generic/   urls-example.txt
  testng/    smoke.xml, regression.xml, cross-browser.xml, framework.xml, generic.xml
```

## Thêm website mới
Xem hướng dẫn từng bước: **[docs/ADD_NEW_SITE.md](docs/ADD_NEW_SITE.md)** (UI và API, có code mẫu).
Checklist rút gọn: [TEAM_RULES.md — mục 7](TEAM_RULES.md#7-thêm-website-mới--checklist).

## Site được hỗ trợ
| Site | URL | Ghi chú |
|---|---|---|
| `demo_site` | https://www.saucedemo.com | UI E2E: login, inventory, giỏ hàng, checkout, session (site mặc định) |
| `restful_booker` | https://restful-booker.herokuapp.com | API: auth, CRUD booking, JSON schema — `-Dsite=restful_booker` |
| `skyline` | https://skymap-three.vercel.app | UI: tìm kiếm thành phố, dự báo 7 ngày (dữ liệu live, chỉ kiểm tra cấu trúc/tính nhất quán) — `-Dsite=skyline` |

> Mỗi lần chạy chỉ chạy test của **một** site (`-Dsite`), do `SiteFilterInterceptor` lọc theo package
> `com.automation.sites.<site>`. Generic checks và self-test framework không bị lọc.
