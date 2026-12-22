# CLAUDE.md — grocery-backend

Backend API (Spring Boot 4, Java 21, PostgreSQL) cho website bán tạp hoá. Phục vụ `grocery-cms`
(quản trị) và `grocery-storefront` (bán hàng). Repo **public**.

## Lệnh

| Việc | Lệnh |
|---|---|
| Bật database local | `docker compose up -d` (chờ `docker compose ps` báo `healthy`) |
| Chạy app | `mise exec -- ./mvnw spring-boot:run` |
| Chạy toàn bộ test | `mise exec -- ./mvnw test` — **cần Docker đang chạy** (Testcontainers), ~1 phút |
| Chạy một test | `mise exec -- ./mvnw test -Dtest=TenTest` |

- Shell không tương tác có thể đang dùng Java 17 → luôn chạy Maven qua `mise exec --` (Java 21 theo `mise.toml`).
- Unit test: `*Test.java` (JUnit thuần, không Spring). Integration test: `*IT.java` (`@SpringBootTest` +
  PostgreSQL thật). Surefire đã cấu hình chạy cả hai trong `./mvnw test`.

## Cấu trúc

- `com.grocery.common.error` — định dạng lỗi chung; `com.grocery.common.web` — traceId.
- Tính năng nghiệp vụ là package ngang hàng: `com.grocery.product`, `com.grocery.order`, …
- Migration: `src/main/resources/db/migration/V<số>__<mo_ta_khong_dau>.sql`.
- Thông điệp tiếng Việt: `src/main/resources/messages.properties`.
- Test dùng chung: `src/test/java/com/grocery/support/` (`PostgresContainerConfig`, `TestErrorController`).

## Quy ước bắt buộc

- **Hàm pure**: logic quyết định (map mã lỗi, tính toán, dựng payload, biến đổi dữ liệu) tách thành hàm
  pure không import Spring/Jakarta, không tự đọc thời gian hay sinh ngẫu nhiên (truyền vào qua tham số).
  Controller/service chỉ nối dây. Mỗi hàm pure mới/sửa phải có unit test đúng/sai/biên.
- **Lỗi API**: mọi lỗi theo RFC 9457 + `code`, `traceId`, `timestamp`, `errors`. Thêm mã lỗi nghiệp vụ:
  tạo enum implement `ErrorCodeSpec` trong package của tính năng + 1 dòng `error.<MÃ>` trong
  `messages.properties`, rồi `throw new BusinessException(Mã, params)`. Không tự dựng body lỗi.
  Tên mã lỗi là hợp đồng với frontend: không đổi tên, không xoá.
- **Database**: chỉ đổi schema bằng migration Flyway mới. Migration đã merge là bất biến (Flyway kiểm
  checksum). Không có `down` → hoàn tác bằng migration mới. `ddl-auto: validate`.
- **API** nằm dưới `/api`. Thời gian lưu và trả theo UTC (`Instant`, ISO-8601 có `Z`).
- **Tiền** VND: `long`/`BIGINT` hoặc `BigDecimal`/`NUMERIC`. Không dùng `double`/`float`.
- **Cấu hình nhạy cảm** qua biến môi trường / `.env` (đã ignore); mẫu ở `.env.example`. Không log mật khẩu.
- **Git**: mọi thay đổi vào `main` qua PR, chỉ Rebase and merge (từng commit được giữ) → mỗi commit phải
  build và test xanh. Commit theo Conventional Commits, mô tả tiếng Việt có dấu.

## Checklist riêng của dự án

Phần 3 của `~/.claude/feature-checklist.md`. Mỗi khi review ra lỗi hoặc có sự cố, thêm một dòng.

- Spring Boot 4 dùng **Testcontainers 2.x**: artifact `testcontainers-postgresql`, class
  `org.testcontainers.postgresql.PostgreSQLContainer` (không phải `org.testcontainers.containers`).
- Spring Boot 4 dùng **Jackson 3** (package `tools.jackson.*`; `JsonNode.asString()` thay `asText()`).
- Starter tách module: Flyway cần `spring-boot-starter-flyway` + `flyway-database-postgresql`; test dùng
  các starter `-test` tương ứng.
- Hikari `connection-timeout` nhận mili-giây (`10000`), không nhận `10s`.
- Không khai báo `@ExceptionHandler` cho ngoại lệ mà `ResponseEntityExceptionHandler` đã xử lý (gây lỗi
  trùng mapping) — hãy override phương thức `handle...` tương ứng trong `GlobalExceptionHandler`.
- Health: liveness **không** kiểm tra database; readiness có. Chỉ mở `health` ra ngoài.
- Endpoint chỉ dùng cho test đặt trong `src/test` (vd. `TestErrorController` ở `/api/__test`).
