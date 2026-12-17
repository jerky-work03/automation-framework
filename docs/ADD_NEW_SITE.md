# Guide: adding a new website to the framework

The core (`src/main/java/com/automation/core`) **does not change**. Each site only adds config, page objects / API clients,
test data and tests. There are 2 working examples you can copy:

| Site | Type | Copy from |
|---|---|---|
| `demo_site` (saucedemo.com) | UI E2E | `src/test/java/com/automation/sites/demo_site/` |
| `restful_booker` (restful-booker.herokuapp.com) | API | `src/test/java/com/automation/sites/restful_booker/` |

> ⚠️ Only add sites the team **is allowed** to test (TEAM_RULES.md section 5).

---

> **Shortcut:** in the Test Runner UI (`start-ui.bat`), click **＋ Thêm site**. It does steps 1-3 and creates a first
> page object / API client with one smoke test. Then replace the sample locator or endpoint and continue from step 4.

## Step 1 — Name the site

Use `snake_case` with no Vietnamese diacritics, e.g. `shop_abc`. This name is used as:
- the `-Dsite=shop_abc` value
- the package `com.automation.sites.shop_abc`
- the config file `sites/shop_abc.properties`
- the data folder `testdata/shop_abc/`

> Tests run **per site**: `SiteFilterInterceptor` only keeps tests under `com.automation.sites.<site>` that match `-Dsite`.
> The package name **must** match the site name exactly, or the tests will never run.

## Step 2 — Config file

`src/test/resources/sites/shop_abc.properties`:

```properties
base.url=https://staging.shop-abc.example
# Only if the API lives on a different host from the website:
# api.base.url=https://api.staging.shop-abc.example

# Override defaults when needed (the full list is in config/default.properties)
# timeout.explicit=15
# generic.skip=GEN-05
# generic.console.ignore=googletagmanager|hotjar
```

Per-environment file (optional): `sites/shop_abc-prod.properties` → used with `-Denv=prod`.

**Accounts / passwords:** NEVER put them in this file (unless it is a public demo account).
Declare the key and read it with `config.getRequired("shop_abc.password")`, then provide the value via:
- local: `src/test/resources/sites/shop_abc.local.properties` (git-ignored, loaded automatically, overrides the site file)
- environment variable: `SHOP_ABC_PASSWORD=...` (key `shop_abc.password` → UPPER_SNAKE_CASE)
- CI: GitHub Secrets → environment variable with the same name

## Step 3 — Folder structure

```
src/test/java/com/automation/sites/shop_abc/
├── pages/        # UI: one class per page, extends BasePage
├── components/   # UI: parts shared by several pages (header, modal...), extends BaseComponent
├── api/          # API: one client per resource, extends BaseApiClient
├── model/ | data/# records for data / payloads
├── support/      # helpers: fast login, data setup via API...
└── tests/        # test classes
src/test/resources/testdata/shop_abc/   # JSON / Excel / JSON schema
```

## Step 4a — Page Object (UI)

```java
public class LoginPage extends BasePage {
    private final By email = By.cssSelector("[data-testid='email']");
    private final By password = By.cssSelector("[data-testid='password']");
    private final By submit = By.cssSelector("[data-testid='login-submit']");

    @Step("Open login page")
    public LoginPage open() { openPath("/login"); return this; }

    @Override
    public boolean isLoaded() { return actions.isDisplayed(submit); }

    // A method that takes a password: use Allure.step(...) instead of @Step (TEAM_RULES 5.1)
    public HomePage loginAs(String user, String pass) {
        Allure.step("Login as '" + user + "'", () -> {
            actions.type(email, user);
            actions.typeSecret(password, pass);
            actions.click(submit);
        });
        return new HomePage();
    }
}
```

Tips:
- **Find locators from the real DOM**; don't guess. With a SPA (React/Vue), the page object should wait for its URL +
  key element in the constructor (see `demo_site/pages/DemoSitePage`).
- Locator priority: `data-testid` → `id` → `name` → short CSS → relative XPath. Absolute XPath is forbidden.
- No assertions in page objects.

## Step 4b — API client

```java
public class OrderApi extends BaseApiClient {
    public Response create(Order order)  { return request().body(order).post("/orders"); }
    public Response get(int id)          { return request().pathParam("id", id).get("/orders/{id}"); }
    public Response delete(int id, String token) {
        return request().auth().oauth2(token).pathParam("id", id).delete("/orders/{id}");
    }
}
```

`BaseApiClient` handles: base URI, JSON, timeouts, and recording every call in Allure with **secrets masked**
(Authorization, Cookie, `password`/`token` fields...). Clients only return a `Response`; assertions go in the test.

## Step 5 — Tests

```java
@Feature("Orders")
public class OrderTest extends BaseTest {          // BaseTest = has a browser; API tests need no base class

    @Test(groups = {"smoke", "regression"}, description = "Đặt hàng thành công")
    @Severity(SeverityLevel.CRITICAL)
    public void verifyOrderCanBePlaced() {
        // Arrange - Act - Assert, AssertJ with .as("...")
    }
}
```

- Group: `smoke` (critical, fast) and/or `regression`; add `api` for API tests.
- Data the test creates must be **cleaned up** in `@AfterMethod` (see `BookingApiTest`).
- Data-driven: JSON in `testdata/shop_abc/` + `JsonReader.toDataProvider(TestDataPaths.forCurrentSite(...))`.
- Shortcut setup (login, data creation) through the API/cookie instead of the UI when the test is not about that UI
  (see `DemoSiteSession`).

## Step 6 — Run & check

```bash
mvn clean test -Dsite=shop_abc -Dsuite=smoke -Dheadless=true
mvn clean test -Dsite=shop_abc -Dsuite=regression -Dheadless=true
mvn clean test -Dsite=shop_abc -Dsuite=generic -Dheadless=true     # generic checks on base.url
mvn allure:serve
```

The log line `Site 'shop_abc': running N test(s)` confirms the right tests were selected.

## Step 7 — Wrap up

- [ ] Run 3 times in a row and pass each time (TEAM_RULES section 10 — Definition of Done)
- [ ] Add the site to the "Supported sites" table in README
- [ ] Add the site to the CI matrix (once Phase 5 is in place)
- [ ] Open a PR into `develop` following the template
