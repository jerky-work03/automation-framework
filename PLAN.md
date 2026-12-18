# Kế hoạch dự án: Automation Testing Framework (Java)

> Framework kiểm thử tự động **dùng chung cho mọi website**: lõi (core) tái sử dụng + cấu hình/page object riêng cho từng site.
> Repo: GitHub · CI/CD: GitHub Actions

---

## 1. Mục tiêu

| # | Mục tiêu | Đo bằng |
|---|---|---|
| 1 | Có framework lõi dùng lại cho bất kỳ website nào, thêm site mới không sửa core | Thêm 1 site mới trong ≤ 1 ngày |
| 2 | Bộ **generic checks** chạy được chỉ với 1 URL | `mvn test -Dsuite=generic -Dgeneric.urls=<url>` chạy thành công |
| 3 | Tự động hóa luồng nghiệp vụ chính của từng site (E2E + API) | ≥ 80% luồng P1 được tự động hóa |
| 4 | Chạy tự động trên CI, có báo cáo trực quan | Smoke mỗi PR, regression mỗi đêm, Allure trên GitHub Pages |
| 5 | Test ổn định | Pass rate ≥ 95%, flaky < 2% |

### Ngoài phạm vi (giai đoạn 1)
- Load/stress test (JMeter, Gatling)
- Penetration test chuyên sâu
- Mobile native app (Appium)

---

## 2. Tech stack

| Thành phần | Công cụ | Phiên bản gợi ý |
|---|---|---|
| Ngôn ngữ | Java | 17 LTS (hoặc 21) |
| Build | Maven | 3.9+ |
| Browser automation | Selenium WebDriver (Selenium Manager) | 4.x |
| Test runner | TestNG | 7.x |
| Assertion | AssertJ | 3.x |
| API testing | REST Assured | 5.x |
| Report | Allure Report | 3.x |
| Logging | Log4j2 + SLF4J | 2.x |
| Test data | Jackson (JSON), Apache POI (Excel), Datafaker | — |
| Accessibility | axe-core (selenium integration) | — |
| Grid | Selenium Grid (Docker) | 4.x |
| Code quality | Checkstyle (Google style), Spotless | — |
| CI/CD | GitHub Actions | — |

---

## 3. Kiến trúc

### 3.1 Nguyên tắc
- **Core không biết gì về site cụ thể.** Mọi thứ riêng của site nằm trong `sites/<site_name>/` và `resources/sites/<site_name>.properties`.
- **Config-driven:** site, môi trường, trình duyệt, suite đều truyền qua tham số `-D` hoặc biến môi trường.
- **Thread-safe:** WebDriver quản lý bằng `ThreadLocal` để chạy song song.
- **Page Object Model** cho UI, **Service Object** cho API.

### 3.2 Cấu trúc thư mục

```
Automation_V0/
├── pom.xml
├── PLAN.md
├── TEAM_RULES.md
├── README.md
├── docker-compose.yml                 # Selenium Grid
├── .github/
│   ├── workflows/
│   │   ├── pr-smoke.yml
│   │   ├── nightly-regression.yml
│   │   └── manual-run.yml
│   ├── pull_request_template.md
│   └── CODEOWNERS
├── src/main/java/com/automation/
│   ├── core/
│   │   ├── config/        # ConfigManager: đọc properties theo site + env + -D override
│   │   ├── driver/        # DriverFactory, DriverManager (ThreadLocal), BrowserType
│   │   ├── base/          # BasePage, BaseComponent, BaseApiClient
│   │   ├── actions/       # WebActions: click/type/select/wait có log + Allure step
│   │   ├── waits/         # WaitUtils (explicit wait)
│   │   └── listeners/     # TestListener, RetryAnalyzer, ScreenshotOnFailure
│   ├── generic/           # Logic kiểm tra chung: LinkChecker, SeoChecker, ConsoleLogChecker...
│   └── utils/             # JsonReader, ExcelReader, FakerUtils, DateUtils
├── src/test/java/com/automation/
│   ├── base/              # BaseTest (setup/teardown)
│   ├── generic/tests/     # Test chung chạy cho mọi URL
│   └── sites/
│       └── <site_name>/
│           ├── pages/
│           ├── components/
│           ├── api/
│           └── tests/
└── src/test/resources/
    ├── sites/             # <site_name>.properties, <site_name>-staging.properties
    ├── testdata/<site_name>/
    ├── testng/            # smoke.xml, regression.xml, generic.xml
    ├── log4j2.xml
    └── allure.properties
```

### 3.3 Thứ tự ưu tiên cấu hình
`-D` tham số dòng lệnh → biến môi trường (GitHub Secrets) → `<site>-<env>.properties` → `<site>.properties` → `default.properties`

### 3.4 Lệnh chạy

```bash
# Smoke cho 1 site trên staging
mvn clean test -Dsite=demo_site -Denv=staging -Dbrowser=chrome -Dsuite=smoke

# Generic checks cho bất kỳ URL nào
mvn clean test -Dsuite=generic -Dgeneric.urls=https://example.com -Dheadless=true

# Chạy trên Selenium Grid
mvn clean test -Dsite=demo_site -Dremote=true -Dgrid.url=http://localhost:4444

# Xem báo cáo
allure serve target/allure-results
```

---

## 4. Bộ Generic Checks (chạy cho mọi website)

| Mã | Kiểm tra | Tiêu chí pass |
|---|---|---|
| GEN-01 | Trang tải được | HTTP 200, `title` không rỗng |
| GEN-02 | Thời gian tải | `loadEventEnd` < ngưỡng cấu hình (mặc định 5s) |
| GEN-03 | Link gãy | Không có `<a href>` trả về 4xx/5xx |
| GEN-04 | Ảnh lỗi | Không có `<img>` với `naturalWidth = 0` |
| GEN-05 | Lỗi JavaScript | Không có log mức SEVERE trên console |
| GEN-06 | SEO cơ bản | Có `title`, `meta description`, đúng 1 thẻ `h1` |
| GEN-07 | Responsive | Không có scroll ngang ở 1920 / 768 / 375 px |
| GEN-08 | Accessibility | Không có vi phạm axe mức `critical` |
| GEN-09 | HTTPS & security headers | Dùng HTTPS; có `X-Content-Type-Options`, `Strict-Transport-Security` |
| GEN-10 | Favicon & 404 page | Có favicon; URL không tồn tại trả 404 đúng |

---

## 5. Lộ trình triển khai

### Phase 1 — Nền tảng (Tuần 1–2)
- [x] CODEOWNERS, PR template, `.gitignore`, `.gitattributes`, `.editorconfig`, Checkstyle
- [x] Tạo repo GitHub (private) `jerky-work03/automation-framework`, push `main` + `develop`
- [ ] ~~Branch protection~~ — không khả dụng cho repo private trên gói Free; team tự tuân thủ quy trình PR
- [x] Khởi tạo Maven project, `pom.xml` (surefire, checkstyle; allure thêm ở Phase 2)
- [x] `ConfigManager` đọc config theo site/env, hỗ trợ override
- [x] `DriverFactory` (Chrome, Firefox, Edge; local/remote; headless) + `DriverManager` ThreadLocal
- [x] `BasePage`, `BaseComponent`, `WebActions`, `WaitUtils`, `BaseTest`
- [x] Test mẫu `demo_site/LoginTest` (3 test)
- [x] Chạy pass trên local: smoke trên Chrome + Firefox + Edge, regression trên Chrome (JDK 17, Maven 3.9.9)
- **Deliverable:** `mvn test` chạy được 1 test mẫu trên 3 trình duyệt

### Phase 2 — Báo cáo & tiện ích (Tuần 3)
- [x] Log4j2, Allure 3 (step, attachment, environment) + `allure-maven` (`allure:serve` / `allure:report`)
- [x] `FailureArtifactsListener`: screenshot + URL + page source (đã che mật khẩu) khi fail
- [x] `RetryAnalyzer` + `RetryTransformer` (tự động 1 lần trên CI, 0 ở local)
- [x] `JsonReader`, `ExcelReader`, `FakerUtils`, `TestDataPaths`, data-driven `LoginTest` từ JSON
- [x] Suite `framework.xml`: self-test cho utils (không cần trình duyệt)
- **Deliverable:** Báo cáo Allure có ảnh chụp khi fail

### Phase 3 — Generic Checks (Tuần 4–5)
- [x] GEN-01 → GEN-06 (`PageLoadChecker`, `LinkChecker`, `ImageChecker`, `ConsoleLogChecker`, `SeoChecker`)
- [x] GEN-07 → GEN-10 (`ResponsiveChecker`, `AccessibilityChecker` (axe-core), `SecurityChecker`,
      `FaviconAndNotFoundChecker` — GEN-10 tách 10a favicon / 10b 404)
- [x] Suite `generic.xml`, URL từ `-Dgeneric.urls`, `-Dgeneric.urls.file` hoặc `base.url`; cấu hình/skip theo site
- [x] Self-test `GenericCheckersSelfTest` với fixture server local: mỗi checker pass trang tốt + bắt lỗi trang xấu
- **Deliverable:** Chạy generic checks cho 1 URL bất kỳ, có báo cáo
- Giới hạn đã biết: GEN-05 chỉ chạy trên Chrome/Edge (Firefox bị skip); GEN-07 trên Firefox/Grid dùng resize
  cửa sổ (màn hình desktop thường không thu nhỏ dưới ~500px, độ rộng thực tế được ghi trong report)

### Phase 4 — Site mẫu (Tuần 6)
- [x] Site UI `demo_site` (saucedemo.com): 7 page object + header component, locator lấy từ DOM thật
- [x] 14 test method E2E mới (inventory, sort, chi tiết, giỏ hàng, checkout + tổng tiền/thuế, validation, session)
      — regression demo_site 26 lượt chạy, pass 3 lần liên tiếp
- [x] Site API `restful_booker`: REST Assured 7, `BaseApiClient`, 12 test (auth, CRUD, schema, 403/404), tự dọn dữ liệu
- [x] `AllureApiFilter` + `SecretMasker`: request/response trong Allure, che token/cookie/password
- [x] `SiteFilterInterceptor`: một suite dùng cho mọi site, chỉ chạy test của `-Dsite`
- [x] `sites/<site>.local.properties` (git-ignored) được nạp tự động cho secret ở máy cá nhân
- [x] Hướng dẫn **"Thêm website mới"**: [docs/ADD_NEW_SITE.md](docs/ADD_NEW_SITE.md)
- **Deliverable:** Site mẫu làm template cho các site sau

### Phase 5 — CI/CD (Tuần 7)
- [x] `pr-smoke.yml`: build + checkstyle + smoke (Chrome headless) khi có PR
- [x] `nightly-regression.yml`: cron hằng đêm, matrix Chrome/Firefox/Edge, chạy song song
- [x] `manual-run.yml`: `workflow_dispatch` nhập `site`, `generic.urls`, `env`, `browser`, `suite`
- [x] Báo cáo Allure: artifact mỗi lần chạy; GitHub Pages (tùy chọn, bật bằng biến `ALLURE_PAGES=true` — repo private cần gói trả phí)
- [x] Thông báo khi nightly fail: Slack (secret `SLACK_WEBHOOK_URL`) + email mặc định của GitHub
- **Deliverable:** Pipeline xanh, link báo cáo công khai trong team

### Phase 6 — Ổn định & mở rộng (Tuần 8+)
- [x] Selenium Grid bằng Docker Compose (`docker-compose.yml`; nightly chạy cross-browser qua Grid)
- [x] Rà soát flaky test, tối ưu thời gian chạy: quét 11 lần chạy CI, chỉ 1 test phải retry (menu logout, đã sửa); Firefox khởi động chậm (~8 s local, ~21 s trên CI) là giới hạn của trình duyệt, giữ nguyên "mỗi test 1 trình duyệt mới" để test độc lập
- [x] Visual regression: `VisualCheck` (trang / phần tử, vùng bỏ qua), suite `visual`, ảnh chuẩn theo trình duyệt + hệ điều hành, chạy nightly
- [x] Release **v1.0** — tag `v1.0.0` trên `main` (2026-12-13), ghi chú trong CHANGELOG.md
- **Deliverable:** Framework v1.0 + tài liệu đầy đủ

### Phase 7 — Test Runner UI (v1.1)
- [x] Web dashboard chạy local (`runner-ui/`, mở bằng `start-ui.bat` / `start-ui.sh`), chỉ nghe 127.0.0.1
- [x] (1) Form chạy test: site/suite/env tự đọc từ project, trình duyệt, headless, Grid, URL cho generic
- [x] (2) Log trực tiếp (SSE), bộ đếm pass/fail, nút Dừng (tắt cả cây tiến trình: Maven, JVM test, trình duyệt)
- [x] (3) Kết quả: tổng/pass/fail/skip, test fail kèm lỗi, báo cáo Allure riêng cho từng lần chạy
- [x] (4) Lịch sử 50 lần chạy gần nhất
- [x] Bảo mật: chặn CSRF + DNS rebinding, validate input, gọi Maven không qua shell; 20 test (Maven giả)
- [x] (5) Nút chạy trên GitHub Actions (manual-run / nightly) từ dashboard, qua GitHub CLI
- [x] (6) Form "Thêm site mới" sinh file cấu hình + khung code mẫu (UI hoặc API, kèm 1 smoke test)
- **Deliverable:** Chạy test, xem log và báo cáo mà không cần gõ lệnh

---

## 6. CI/CD trên GitHub Actions

| Workflow | Trigger | Nội dung | Thời gian mục tiêu |
|---|---|---|---|
| `pr-smoke.yml` | `pull_request` → `main`, `develop` | Compile, Checkstyle, smoke tests | < 10 phút |
| `nightly-regression.yml` | `schedule` (01:00 GMT+7) | Full regression, matrix 3 browser | < 45 phút |
| `manual-run.yml` | `workflow_dispatch` | Chạy theo tham số người dùng nhập | Tùy suite |

- Secrets (tài khoản, token, URL nội bộ) lưu trong **GitHub Secrets / Environments**, không commit.
- Artifact: `allure-results`, screenshot, log — giữ 14 ngày.
- PR chỉ được merge khi `pr-smoke` xanh.

---

## 7. Vai trò

| Vai trò | Trách nhiệm |
|---|---|
| Automation Lead | Kiến trúc core, review PR core, quyết định kỹ thuật, quản lý CI |
| Automation Engineer | Viết page object, test case, generic checks, sửa flaky |
| Manual QA / BA | Cung cấp test case thủ công, ưu tiên luồng, xác nhận kết quả |
| Developer (phối hợp) | Thêm `data-testid`, cung cấp môi trường & tài khoản test |

---

## 8. KPI

| Chỉ số | Mục tiêu |
|---|---|
| Độ bao phủ luồng P1 | ≥ 80% |
| Pass rate (không tính bug thật) | ≥ 95% |
| Tỷ lệ flaky | < 2% |
| Thời gian smoke | < 10 phút |
| Thời gian regression | < 45 phút |
| Thời gian thêm 1 site mới (khung cơ bản) | ≤ 1 ngày |

---

## 9. Rủi ro & giảm thiểu

| Rủi ro | Mức độ | Giảm thiểu |
|---|---|---|
| UI thay đổi liên tục, locator gãy | Cao | POM, ưu tiên `data-testid`, locator tập trung 1 chỗ |
| Flaky test | Cao | Explicit wait, test độc lập, retry 1 lần chỉ trên CI, theo dõi flaky hàng tuần |
| Môi trường test chập chờn | Trung bình | Health-check trước khi chạy, tách lỗi môi trường khỏi lỗi sản phẩm |
| Dữ liệu test xung đột khi chạy song song | Trung bình | Sinh dữ liệu riêng mỗi test (Faker/API), dọn dẹp sau test |
| Generic checks báo sai trên site đặc thù (captcha, auth) | Trung bình | Cho phép cấu hình bỏ qua/whitelist theo site |
| Lộ thông tin đăng nhập | Cao | GitHub Secrets, `.gitignore` file cấu hình local, review PR |

---

## 10. Definition of Done

Một test / tính năng được coi là **Done** khi:
1. Code tuân thủ [TEAM_RULES.md](TEAM_RULES.md) và pass Checkstyle
2. Chạy pass ổn định **3 lần liên tiếp** ở local và pass trên CI
3. Chạy được song song, không phụ thuộc test khác
4. Có Allure step/description rõ ràng, gắn đúng group (`smoke`/`regression`/`generic`)
5. Được ít nhất **1 người review** và approve
6. Cập nhật tài liệu nếu thay đổi core hoặc cách chạy
