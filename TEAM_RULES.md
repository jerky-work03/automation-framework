# Team Rules — Automation Testing Framework

> Quy tắc bắt buộc cho mọi thành viên. Mọi PR vi phạm sẽ bị yêu cầu sửa trước khi merge.
> Xem kế hoạch tổng thể tại [PLAN.md](PLAN.md).

---

## 1. Môi trường làm việc

- **JDK 17** (dùng chung một phiên bản cho cả team và CI), **Maven 3.9+**, **Git**.
- IDE: IntelliJ IDEA (khuyến nghị). Bật plugin **Checkstyle-IDEA** và **Lombok** (nếu dùng).
- Import code style chung: `config/checkstyle.xml` (Google Java Style, indent 4 spaces, max line 120).
- Encoding: **UTF-8**, line ending: **LF** (đã cấu hình trong `.gitattributes`).
- Trước khi push, luôn chạy:
  ```bash
  mvn clean verify -Dsuite=smoke
  ```

---

## 2. Git & GitHub workflow

### 2.1 Branch

| Branch | Mục đích | Quy tắc |
|---|---|---|
| `main` | Bản ổn định, đã release | Protected, chỉ merge từ `develop` hoặc `hotfix/*` |
| `develop` | Tích hợp công việc hằng ngày | Protected, merge qua PR |
| `feature/<ticket>-<mô-tả>` | Thêm test/tính năng | Tách từ `develop` |
| `fix/<ticket>-<mô-tả>` | Sửa test lỗi / flaky | Tách từ `develop` |
| `hotfix/<mô-tả>` | Sửa gấp trên `main` | Tách từ `main` |

Ví dụ: `feature/AT-12-login-tests`, `fix/AT-30-flaky-checkout`

- Tên branch: **chữ thường, dấu gạch ngang**, không dấu tiếng Việt.
- **Không push trực tiếp** lên `main` / `develop`.
- Xóa branch sau khi merge.

### 2.2 Commit message — Conventional Commits

```
<type>(<scope>): <mô tả ngắn, thì hiện tại>
```

| type | Khi nào |
|---|---|
| `feat` | Thêm test, page object, tính năng core |
| `fix` | Sửa test sai, sửa bug core |
| `refactor` | Cải tổ code không đổi hành vi |
| `test` | Chỉ thêm/sửa test data, assertion |
| `ci` | Thay đổi GitHub Actions |
| `docs` | Tài liệu |
| `chore` | Dependency, cấu hình build |

Ví dụ:
```
feat(demo_site): add login negative tests
fix(core): handle stale element in WebActions.click
ci: add firefox to nightly matrix
```

- Mỗi commit là một thay đổi có ý nghĩa; không commit kiểu `update`, `fix bug`, `wip`.

### 2.3 Pull Request

- Một PR = một mục đích. **Tối đa ~400 dòng thay đổi**; lớn hơn thì tách.
- Tiêu đề PR theo format commit message.
- Điền đầy đủ PR template: mục đích, ticket, cách chạy, ảnh/link Allure (nếu có).
- Điều kiện merge:
  - [ ] CI `pr-smoke` xanh
  - [ ] Checkstyle pass
  - [ ] Ít nhất **1 approve** (thay đổi trong `core/` cần **Automation Lead** approve — quy định trong `CODEOWNERS`)
  - [ ] Đã resolve hết comment
- Merge bằng **Squash and merge** vào `develop`.
- Người review phản hồi trong **1 ngày làm việc**.

---

## 3. Quy tắc đặt tên

| Loại | Quy tắc | Ví dụ |
|---|---|---|
| Package | chữ thường | `com.automation.sites.demo_site.pages` |
| Page class | `<Tên>Page` | `LoginPage`, `CheckoutPage` |
| Component class | `<Tên>Component` | `HeaderComponent` |
| API client | `<Tên>Api` | `UserApi` |
| Test class | `<Tính năng>Test` | `LoginTest` |
| Test method | `verify<HànhVi>[When<ĐiềuKiện>]` | `verifyLoginFailsWhenPasswordIsEmpty` |
| Locator field | `<tên><Loại>` (camelCase) | `usernameInput`, `submitButton` |
| Hằng số | `UPPER_SNAKE_CASE` | `DEFAULT_TIMEOUT` |
| Site folder / config | `snake_case` | `demo_site`, `demo_site-staging.properties` |
| Test data file | `<tính năng>-data.json` | `login-data.json` |

- Đặt tên bằng **tiếng Anh**; comment/tài liệu được dùng tiếng Việt.

---

## 4. Quy tắc code

### 4.1 Core vs Site
- `core/` và `generic/` **không được import** bất cứ thứ gì từ `sites/`.
- Không hardcode URL, tài khoản, timeout trong code — luôn lấy từ `ConfigManager`.
- Muốn thay đổi `core/` → mở issue/thảo luận với Lead trước, vì ảnh hưởng mọi site.

### 4.2 Page Object
- Mỗi trang/khu vực UI = 1 class, kế thừa `BasePage` / `BaseComponent`.
- Locator khai báo `private final By` ở đầu class; **không** để locator trong test.
- Method public mô tả **hành động nghiệp vụ** (`login(user)`, `addToCart(product)`), không phải thao tác kỹ thuật.
- Method điều hướng trả về Page tiếp theo (fluent):
  ```java
  public HomePage loginAs(User user) { ...; return new HomePage(); }
  ```
- **Không đặt assertion trong Page Object** (ngoại trừ `isLoaded()` / trạng thái trang).
- Thao tác với element luôn qua `WebActions` (đã có wait, log, Allure step), không gọi `driver.findElement().click()` trực tiếp.

### 4.3 Locator — thứ tự ưu tiên
1. `data-testid` / `data-test`
2. `id`
3. `name`
4. CSS selector ngắn, ổn định
5. XPath tương đối (chỉ khi cần tìm theo text hoặc quan hệ cha-con)

**Cấm:** XPath tuyệt đối (`/html/body/div[2]/...`), locator dựa vào index vị trí, class sinh tự động (`.css-1x2y3z`).

### 4.4 Wait
- **Cấm `Thread.sleep()`** (Checkstyle sẽ chặn).
- **Cấm implicit wait** — chỉ dùng explicit wait qua `WaitUtils`.
- Timeout lấy từ config, không hardcode số.

### 4.5 Test
- Kế thừa `BaseTest`. Không tự tạo/đóng WebDriver trong test.
- **Mỗi test độc lập**: không phụ thuộc thứ tự, không dùng `dependsOnMethods` cho luồng nghiệp vụ.
- Mỗi test kiểm tra **một hành vi**; tuân theo cấu trúc **Arrange – Act – Assert**.
- Dùng **AssertJ**, có message rõ ràng:
  ```java
  assertThat(cartPage.getItemCount())
      .as("Số sản phẩm trong giỏ sau khi thêm 2 item")
      .isEqualTo(2);
  ```
- Bắt buộc có annotation:
  ```java
  @Test(groups = {"smoke"}, description = "Login thành công với tài khoản hợp lệ")
  @Severity(SeverityLevel.CRITICAL)
  @Feature("Authentication")
  ```
- Dùng API để chuẩn bị dữ liệu (tạo user, sản phẩm…) thay vì đi qua UI khi có thể.
- Dữ liệu tạo ra phải được dọn trong `@AfterMethod` hoặc dùng dữ liệu ngẫu nhiên (Faker) để tránh xung đột khi chạy song song.

### 4.6 Groups (TestNG)

| Group | Ý nghĩa | Khi nào chạy |
|---|---|---|
| `smoke` | Luồng sống còn, nhanh | Mỗi PR |
| `regression` | Toàn bộ chức năng | Nightly |
| `generic` | Generic checks theo URL | Nightly / thủ công |
| `api` | Test API thuần | Mỗi PR + nightly |
| `wip` | Đang phát triển | **Không** được merge vào `develop` |
| `known-issue` | Fail do bug đã biết | Bị loại khỏi CI, phải kèm link bug |

### 4.7 Logging & Exception
- Dùng `Logger` (Log4j2), **cấm `System.out.println`** và `e.printStackTrace()`.
- Không nuốt exception (`catch` rỗng). Bắt exception thì phải log và ném lại hoặc xử lý có chủ đích.

### 4.8 Chung
- Không để code bị comment-out, import thừa, TODO không kèm ticket.
- Method ≤ 30 dòng, class ≤ 300 dòng (khuyến nghị) — vượt thì tách.
- Không copy-paste: logic lặp lại ≥ 2 lần → đưa vào utils/component.

---

## 5. Test data & bảo mật

- Test data đặt trong `src/test/resources/testdata/<site>/`, định dạng JSON (ưu tiên) hoặc Excel.
- **Tuyệt đối không commit** mật khẩu, token, API key, cookie, dữ liệu khách hàng thật.
  - Local: file `*.local.properties` hoặc `.env` (đã nằm trong `.gitignore`).
  - CI: **GitHub Secrets / Environments**, đọc qua biến môi trường.
    Map secret → biến môi trường trong bước *Run tests* của `.github/workflows/run-tests.yml`; không truyền secret qua input của `manual-run` (input hiện trong log).
- Chỉ test trên môi trường **dev / staging**. Chạy trên **production** chỉ được phép với suite chỉ-đọc (`generic`, `smoke` không tạo dữ liệu) và phải có Lead đồng ý.
- **Chỉ chạy generic checks lên website mà team được phép kiểm thử.** Không quét link/tải trang hàng loạt vào website của bên thứ ba khi chưa có sự cho phép; tôn trọng rate limit.
- Lỡ commit secret → báo Lead **ngay**, thu hồi/đổi secret, sau đó mới xóa khỏi lịch sử Git.

### 5.1 Secret trong log & báo cáo Allure
Báo cáo Allure được upload lên CI và GitHub Pages — coi như **công khai trong team**.
- **Không đặt `@Step` lên method nhận mật khẩu/token** làm tham số. Allure ghi mọi tham số của step vào file JSON
  dạng plain text — kể cả khi dùng `@Param(mode = Parameter.Mode.MASKED)` (chỉ che trên giao diện).
  Thay vào đó dùng `Allure.step("Mô tả không chứa secret", () -> ...)` như `LoginPage.loginAs`.
- Nhập secret luôn qua `WebActions.typeSecret(...)` (che trong log, không tạo tham số step).
- Data-driven có chứa mật khẩu → override `toString()` của object dữ liệu để **không** in mật khẩu
  (xem `LoginCase`), vì TestNG/Allure hiển thị tham số test bằng `toString()`.
- Page source khi fail được core tự che `value` của ô password; không tự attach `driver.getPageSource()` thô.
- API: gọi qua client kế thừa `BaseApiClient` — `AllureApiFilter` tự che header Authorization/Cookie và trường
  `password`/`token`/`secret`... Không dùng `allure-rest-assured` hay `.log().all()` (in secret ra log/báo cáo).
- Secret ở máy cá nhân: `src/test/resources/sites/<site>.local.properties` (git-ignored, được nạp tự động).

---

## 6. Xử lý test fail & flaky

1. Test fail trên CI → người có PR (hoặc người trực tuần với nightly) phân loại trong **1 ngày làm việc**:
   - **Bug sản phẩm** → tạo bug, gắn link vào Allure, chuyển test sang group `known-issue`.
   - **Lỗi test/locator** → sửa trong branch `fix/*`.
   - **Lỗi môi trường** → báo DevOps/Dev, ghi chú trên kênh team.
2. **Flaky test** (lúc pass lúc fail): gắn label `flaky` trên issue, sửa trong **3 ngày làm việc**; quá hạn → tạm loại khỏi suite và tạo ticket.
3. Retry tự động: tối đa **1 lần**, chỉ bật trên CI. Retry **không** phải cách sửa flaky.
4. **Không được** xóa hoặc `@Ignore`/`enabled = false` một test để CI xanh mà không có ticket đi kèm.

---

## 7. Thêm website mới — checklist

Hướng dẫn chi tiết kèm code mẫu: [docs/ADD_NEW_SITE.md](docs/ADD_NEW_SITE.md).

- [ ] Tạo `src/test/resources/sites/<site>.properties` (+ file theo env nếu cần)
- [ ] Tạo package `com.automation.sites.<site>` với `pages/`, `components/`, `api/`, `tests/`
- [ ] Tạo `testdata/<site>/`
- [ ] Chạy generic checks với `baseUrl` của site, ghi nhận kết quả ban đầu
- [ ] Viết smoke tests cho luồng P1
- [ ] Thêm site vào matrix của `nightly-regression.yml` (nếu cần)
- [ ] Cập nhật README: mục "Danh sách site được hỗ trợ"

---

## 8. Review checklist (cho reviewer)

- [ ] Đặt tên đúng quy tắc, dễ hiểu
- [ ] Không hardcode URL/tài khoản/timeout, không có secret
- [ ] Không `Thread.sleep`, không XPath tuyệt đối, locator nằm trong Page Object
- [ ] Không có assertion trong Page Object
- [ ] Test độc lập, có group, description, assertion có message
- [ ] Không vi phạm ranh giới `core` ↔ `sites`
- [ ] CI xanh, link Allure (nếu có thay đổi đáng kể)

---

## 9. Giao tiếp

- Daily sync: cập nhật tiến độ, test fail, blocker.
- Nightly fail → thông báo tự động lên kênh team; người trực tuần nhận xử lý.
- Thay đổi rule trong file này → mở PR, cần **đa số team đồng ý** + Lead approve.
