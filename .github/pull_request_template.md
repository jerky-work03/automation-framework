## Mục đích
<!-- PR này làm gì và vì sao? -->

## Ticket
<!-- AT-xxx -->

## Loại thay đổi
- [ ] feat — test / page object / tính năng mới
- [ ] fix — sửa test lỗi / flaky
- [ ] refactor
- [ ] ci / chore / docs

## Phạm vi
- Site: <!-- demo_site / core / generic -->
- Group: <!-- smoke / regression / generic / api -->

## Cách chạy
```bash
mvn clean test -Dsite=... -Dsuite=...
```

## Bằng chứng
<!-- Ảnh chụp, link Allure, log... -->

## Checklist
- [ ] Đã chạy pass 3 lần liên tiếp ở local
- [ ] `mvn clean verify` pass (Checkstyle OK)
- [ ] Không hardcode URL / tài khoản / timeout, không có secret
- [ ] Không `Thread.sleep`, không XPath tuyệt đối, locator nằm trong Page Object
- [ ] Test độc lập, có `groups` và `description`, assertion có message
- [ ] Đã cập nhật tài liệu (nếu thay đổi core / cách chạy)
