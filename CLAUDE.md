# CLAUDE.md — grocery-backend

Backend API (Spring Boot 4, Java 21, PostgreSQL) cho website bán tạp hoá. Phục vụ `grocery-cms`
(quản trị) và `grocery-storefront` (bán hàng). Repo **public**.

## Lệnh

| Việc | Lệnh |
|---|---|
| Bật database và kho ảnh local | `docker compose up -d` (chờ `docker compose ps` báo `healthy`) |
| Chạy app | `mise exec -- ./mvnw spring-boot:run` |
| Chạy toàn bộ test | `mise exec -- ./mvnw test` — **cần Docker đang chạy** (Testcontainers), ~1 phút |
| Chạy một test | `mise exec -- ./mvnw test -Dtest=TenTest` |

- Shell không tương tác có thể đang dùng Java 17 → luôn chạy Maven qua `mise exec --` (Java 21 theo `mise.toml`).
- Unit test: `*Test.java` (JUnit thuần, không Spring). Integration test: `*IT.java` (`@SpringBootTest` +
  PostgreSQL thật). Surefire đã cấu hình chạy cả hai trong `./mvnw test`.

## Cấu trúc

- `com.grocery.common.error` — định dạng lỗi chung; `com.grocery.common.web` — traceId;
  `com.grocery.common.time` — bean `Clock` UTC (lấy giờ qua `Instant.now(clock)` để test được).
- `com.grocery.category` — danh mục; `category.domain` chứa toàn bộ hàm pure (không import
  Spring/Jakarta), `category.dto` chứa request/response.
- `com.grocery.auth` — đăng nhập quản trị (JWT + refresh token xoay vòng), cùng cấu trúc `domain/`, `dto/`.
  Cấu hình `grocery.auth.*` trong `application.yaml`; cấu hình riêng cho test ở
  `src/test/resources/config/application.yaml`.
- `com.grocery.product` — sản phẩm và tồn kho, cùng cấu trúc. `product` gọi `CategoryService`; `category` **không**
  phụ thuộc `product` (cần hỏi ngược thì qua interface `CategoryUsage` do `product` cài đặt).
- `com.grocery.product.image` — ảnh sản phẩm: `ImageStore` (kho tương thích S3, cài đặt `S3ImageStore`), dịch vụ, job dọn.
- `com.grocery.cart` — giỏ hàng khách vãng lai, cùng cấu trúc. `cart` gọi `ProductService`; `product` **không** phụ thuộc
  `cart` (xoá sản phẩm thì món trong giỏ tự mất nhờ `ON DELETE CASCADE`).
- `com.grocery.order` — đơn hàng, cùng cấu trúc. `order` gọi `CartService` và `ProductService`; `product` hỏi ngược qua interface
  `ProductUsage`. Mọi thay đổi trạng thái đơn chỉ do hàm pure `OrderFlow.decide` quyết định.
- `com.grocery.common.schedule` — bật `@Scheduled` cho mọi job (`grocery.scheduling.enabled`, tắt trong test).
- `com.grocery.common.text` (`Texts`, `Slugs`), `common.order` (`OrderPlanner`), `common.security` (`SecretTokens`),
  `common.web.PageResponse` — hàm pure và kiểu dùng chung cho mọi tính năng.
- Tính năng nghiệp vụ là package ngang hàng.
- Migration: `src/main/resources/db/migration/V<số>__<mo_ta_khong_dau>.sql`.
- Thông điệp tiếng Việt: `src/main/resources/messages.properties`.
- Test dùng chung: `src/test/java/com/grocery/support/` (`PostgresContainerConfig`, `TestErrorController`,
  `HttpApi` gọi API thật và kiểm định dạng lỗi).
- Tài liệu: `docs/erd.md` (sơ đồ dữ liệu toàn hệ thống), `docs/api/<tính-năng>.md` (hợp đồng API cho FE).
- **Lộ trình** cả ba repo (đã xong / làm gì tiếp): `docs/roadmap.md` — đọc khi được hỏi "làm gì tiếp", cập nhật
  khi xong một bước.

## Quy ước bắt buộc

- **Hàm pure**: logic quyết định (map mã lỗi, tính toán, dựng payload, biến đổi dữ liệu) tách thành hàm
  pure không import Spring/Jakarta, không tự đọc thời gian hay sinh ngẫu nhiên (truyền vào qua tham số).
  Controller/service chỉ nối dây. Mỗi hàm pure mới/sửa phải có unit test đúng/sai/biên.
- **Service**: mỗi service gồm interface `XxxService` + cài đặt `XxxServiceImpl` (cùng package). Controller và
  các service khác chỉ phụ thuộc interface. Logic quyết định vẫn tách thành hàm pure trong `domain/`, không
  nằm trong `Impl`. (`CategoryService` / `CategoryServiceImpl` là mẫu.)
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
- Tạo/sửa bảng thì cập nhật `docs/erd.md` **và** danh sách bảng trong `MigrationIT.hibernateNeverManagesSchema`
  cùng commit với migration. Hợp đồng API của tính năng đặt ở `docs/api/` (`specs/` không lên git).
- Ghi bảng `category` phải đi qua `CategoryService` (mỗi thao tác ghi lấy `pg_advisory_xact_lock` trước)
  — ghi thẳng bằng repository sẽ phá quy tắc trùng tên / giới hạn / cha–con khi ghi đồng thời.
- `PUT /order` và `PUT /{id}` cùng controller: đường dẫn cố định thắng `{id}`, không cần regex — giữ
  `@PathVariable long id` để id không phải số vẫn trả `400 INVALID_TYPE`.
- Spring Security **mặc định chặn**: endpoint công khai mới phải khai báo `permitAll` trong
  `auth/SecurityConfig`. `AdminGuardIT` tự duyệt mọi handler `/api/admin/**` để bắt endpoint quên bảo vệ.
- Lỗi 401/403 của Security không tự ghi JSON: `SecurityProblemHandlers` chuyển `BusinessException(AUTH_*)`
  qua `HandlerExceptionResolver` → `GlobalExceptionHandler`. Header kèm lỗi (vd. `Retry-After`) truyền qua
  tham số `BusinessException` + `ErrorHeaders`.
- IT gọi API quản trị lấy token bằng `HttpApi.loginAsAdmin()`; tiến thời gian bằng bean `MutableClock`
  (nhớ `reset()` ở `@AfterEach`). Test lỗi chung dùng đường dẫn `/api/__test/**` (chuỗi filter test-only).
- Không đặt dữ liệu cá nhân (email, tên) vào JWT; không log mật khẩu, token, header `Authorization` — email
  trong log luôn qua `Emails.mask`.
- CMS phải gọi API **cùng origin** (cookie refresh `SameSite=Strict`, không bật CORS).
- Boot 4 đổi tên starter: `spring-boot-starter-security-oauth2-resource-server` (+ `-test`).
- File `.env` nạp dạng `.properties` → đọc ISO-8859-1: chữ có dấu phải viết `\uXXXX`. Cấu hình test viết
  YAML (UTF-8) nên test không bắt được lỗi này.
- Bean `Clock` làm tròn **micro giây** (PostgreSQL chỉ lưu µs; Linux cho ns). Đừng thay bằng
  `Clock.systemUTC()` trần: trên CI/server Linux, thời gian trả ngay sau khi ghi sẽ lệch với khi đọc lại.
  Mac chỉ cho µs nên chạy local không lộ lỗi — CI (Linux) là nơi bắt được.
- Ghi bảng `product` phải đi qua `ProductService`. Thứ tự khoá: khoá advisory sản phẩm → dòng danh mục
  (`CategoryService.lockForReference`); đảo thứ tự có thể khoá chéo.
- `PESSIMISTIC_WRITE` của Hibernate trên PostgreSQL là `FOR NO KEY UPDATE`, **không** chặn `FOR KEY SHARE`. Muốn chặn
  thêm bản ghi con trước khi xoá bản ghi cha phải viết native `FOR UPDATE`, khoá **trước** rồi mới đếm.
- Số nguyên trong JSON (giá, số lượng) nhận bằng `BigDecimal` + `@Digits(fraction = 0)` + min/max; nhận bằng `long`
  thì `10000.5` bị cắt lặng lẽ thành `10000`.
- Không gọi `ImageStore` trong transaction. Thêm ảnh: ghi kho → ghi bảng; gỡ: xoá bảng, commit → xoá kho. Hỏng giữa chừng
  chỉ để lại tệp thừa cho `ImageCleanupJob`.
- Mọi đường ghi ảnh vào kho phải qua `ImageMetadata.strip` (ảnh xem công khai, tệp gốc có thể kèm vị trí chụp). Bộ lọc
  giữ theo danh sách cho phép; thêm khối mới vào danh sách thì phải chắc khối đó không chứa thông tin riêng tư.
- IT cần ảnh thật: thêm `ImageStoreContainerConfig` vào `@Import`. Không thêm thì kho ảnh "đang hỏng" (cấu hình test trỏ vào
  cổng không ai nghe).
- S3 trả 404 cho `PUT` tệp lớn vào bucket chưa có mà **không kèm mã lỗi** → SDK ném `S3Exception` chung, không phải
  `NoSuchBucketException`. Kiểm bucket trước khi ghi, đừng bắt lỗi rồi thử lại.
- Class dùng `@ConfigurationProperties` phải được bật bằng `@EnableConfigurationProperties` (dự án không quét tự động).
- Ghi giỏ hàng: thứ tự khoá `cart` (`CartRepository.findForUpdate`) → sản phẩm (`ProductService.lockForCart`, `FOR KEY SHARE`) →
  `cart_item`. Không khoá sản phẩm trước thì thêm món đúng lúc sản phẩm bị xoá sẽ thành lỗi 500.
- Xoá nhiều giỏ: mỗi giỏ một transaction. Gộp lại sẽ khoá chéo với việc xoá sản phẩm ở CMS.
- Không log mã giỏ hay header `X-Cart-Token`; log chỉ có `cartId`. Trong code dùng `CartToken` (`toString` đã che).
- Chuỗi client gửi trong body mà đem đi truy vấn phải có `@Pattern`: ký tự `\u0000` lọt tới PostgreSQL là lỗi 500.
- Đơn hàng: thứ tự khoá `cart` hoặc `orders` → sản phẩm → `inventory`, nhiều dòng thì **id tăng dần** (không sắp sẽ khoá chéo). Tồn chỉ
  đổi qua `ProductService.takeStock` / `giveBackStock`.
- Không log tên, số điện thoại, địa chỉ của khách; request chứa chúng phải che `toString`. Số điện thoại không nằm trong URL.
- `@Pattern` không lồng nhóm lặp (`(a+b*)*`): chuỗi dài cố ý làm treo máy chủ, và `@Size` không chặn trước được.
- Mọi thay đổi trạng thái đơn ghi qua `OrderTransitions.apply` (đơn đã khoá bằng `findForUpdate`), không gọi `changeStatus` ở nơi khác:
  bỏ qua sẽ thiếu lịch sử hoặc quên hoàn tồn.
- Ô tìm kiếm dùng `LikePatterns.contains`: đã xử lý `%`, `_`, `\` và ký tự `%00` (PostgreSQL báo lỗi 500).
- Lọc theo ngày dùng `VietnamDays.range`: ngày theo giờ Việt Nam, đã chặn ngày quá lớn.
- Lấy quản trị viên đang gọi API bằng `CurrentAdmin.id(jwt)`.
