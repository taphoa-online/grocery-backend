# grocery-backend

Backend API cho website bán hàng tạp hoá (Spring Boot).

## Yêu cầu

- Java 21 — dự án có `mise.toml`, nếu dùng [mise](https://mise.jdx.dev) thì tự chuyển đúng phiên bản khi `cd` vào thư mục
- Docker Desktop (hoặc công cụ chạy container tương đương) — để chạy PostgreSQL và kho ảnh local, **và** để chạy test
- Không cần cài Maven: dùng Maven Wrapper `./mvnw` có sẵn

## Chạy

```bash
cp .env.example .env        # tuỳ chọn — không có .env thì dùng giá trị mặc định cho local
docker compose up -d        # bật PostgreSQL và kho ảnh
docker compose ps           # chờ cột STATUS báo "healthy" rồi mới chạy app
./mvnw spring-boot:run
```

App chạy ở http://localhost:8080 — kiểm tra: `curl http://localhost:8080/actuator/health`

> Ứng dụng **dừng ngay** nếu không kết nối được database lúc khởi động. Hãy bật database và chờ
> `healthy` trước.

| Việc | Lệnh |
|---|---|
| Dừng database và kho ảnh (giữ dữ liệu) | `docker compose stop` hoặc `docker compose down` |
| Xoá hẳn dữ liệu và ảnh, làm lại từ đầu | `docker compose down -v` |
| Mở psql | `docker compose exec postgres psql -U grocery` |
| Tạo đơn hàng mẫu (cần app đang chạy, có sản phẩm còn hàng) | `scripts/tao-don-mau.sh [COD\|BANK_TRANSFER] [số đơn]` |

**Cổng 5432 đã bị chiếm** (vd. máy đã cài PostgreSQL): trong `.env` đổi `DB_HOST_PORT=5433` **và**
`DB_URL=jdbc:postgresql://localhost:5433/grocery`, rồi `docker compose up -d` lại.

## Kiểm tra sức khoẻ

| Địa chỉ | Ý nghĩa | Kiểm tra database? |
|---|---|---|
| `/actuator/health` | Tổng thể | Có |
| `/actuator/health/liveness` | Tiến trình còn sống — hỏng thì nền tảng deploy **khởi động lại** app | **Không** |
| `/actuator/health/readiness` | Sẵn sàng nhận request — hỏng thì **ngừng gửi** request tới app | Có |

- Trả `200 {"status":"UP"}` hoặc `503 {"status":"DOWN"}`; không lộ chi tiết thành phần.
- Database mất kết nối khi app đang chạy: readiness `DOWN`, liveness vẫn `UP`; database trở lại thì
  readiness tự về `UP`, không cần khởi động lại app.
- Mọi địa chỉ `/actuator/*` khác bị ẩn: chưa đăng nhập trả `401`, không lộ dữ liệu.

## Cấu hình

| Biến | Mặc định (chỉ local) | Ý nghĩa |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/grocery` | Chuỗi kết nối JDBC của app |
| `DB_USERNAME` | `grocery` | Tài khoản database (Compose tạo + app dùng) |
| `DB_PASSWORD` | `grocery` | Mật khẩu database (Compose tạo + app dùng) |
| `DB_NAME` | `grocery` | Tên database Compose tạo |
| `DB_HOST_PORT` | `5432` | Cổng PostgreSQL trên máy bạn |
| `IMAGE_STORE_ENDPOINT` | `http://localhost:9000` | Địa chỉ kho ảnh tương thích S3 |
| `IMAGE_STORE_ACCESS_KEY`, `IMAGE_STORE_SECRET_KEY` | `grocery` / `grocery-local` | Khoá kho ảnh (Compose tạo + app dùng). Secret ≥ 8 ký tự |
| `IMAGE_STORE_BUCKET` | `product-images` | Nơi chứa ảnh, app tự tạo nếu chưa có |
| `IMAGE_STORE_HOST_PORT`, `IMAGE_STORE_CONSOLE_PORT` | `9000`, `9001` | Cổng kho ảnh và trang quản trị kho trên máy bạn |
| `JWT_SECRET` | *(bắt buộc, không có mặc định)* | Khoá ký access token: base64 của ≥ 32 byte ngẫu nhiên. Thiếu / ngắn → app **không khởi động** |
| `ADMIN_BOOTSTRAP_EMAIL`, `ADMIN_BOOTSTRAP_NAME`, `ADMIN_BOOTSTRAP_PASSWORD` | *(trống)* | Tài khoản quản trị đầu tiên, chỉ tạo khi database chưa có tài khoản nào. Thiếu thì bỏ qua (log WARN), app vẫn chạy |
| `AUTH_COOKIE_SECURE` | `true` | Cookie refresh token chỉ gửi qua https. Local chạy http đặt `false` |
| `ORDER_SHIPPING_FEE` | `20000` | Phí giao một mức (VND). Để trống hoặc âm → app **không khởi động** |
| `ORDER_FREE_SHIPPING_FROM` | `300000` | Tiền hàng từ mức này thì miễn phí giao. Để trống = không miễn phí |
| `ORDER_BANK_BIN`, `ORDER_BANK_NAME`, `ORDER_BANK_ACCOUNT_NUMBER`, `ORDER_BANK_ACCOUNT_HOLDER` | *(trống)* | Tài khoản nhận chuyển khoản, viết không dấu; BIN là mã ngân hàng 6 số. Thiếu hoặc sai → khách chỉ thấy COD (log WARN nếu điền dở) |

Thứ tự ưu tiên: **biến môi trường** > file **`.env`** > giá trị mặc định trong `application.yaml`.

> ⚠️ Repo là **public**. Không bao giờ commit `.env` hay mật khẩu thật. Môi trường staging/production
> đặt `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `IMAGE_STORE_*`, `JWT_SECRET` bằng biến môi trường của nền tảng deploy.

- **`JWT_SECRET`**: sinh bằng `openssl rand -base64 32`, mỗi môi trường một khoá khác nhau. Khoá bị lộ →
  đặt khoá mới rồi khởi động lại: mọi access token cũ hết hiệu lực ngay, người dùng chỉ cần gia hạn hoặc
  đăng nhập lại (refresh token không phụ thuộc khoá này).
- **Tài khoản đầu tiên**: đặt ba biến `ADMIN_BOOTSTRAP_*`, khởi động app, đăng nhập, đổi mật khẩu trong CMS
  rồi **xoá** `ADMIN_BOOTSTRAP_PASSWORD` (app nhắc bằng log WARN nếu biến còn).
- File `.env` được đọc theo bảng mã ISO-8859-1: chữ có dấu viết dạng `\uXXXX` (xem `.env.example`) hoặc
  đặt bằng biến môi trường thật.

## Kho ảnh sản phẩm

Ảnh nằm ở dịch vụ tương thích S3, database chỉ giữ tên tệp. Local dùng **Silo** (nhánh cộng đồng của MinIO, vì image MinIO
chính thức không còn tải được); tệp nằm trong Docker volume `grocery-images`. Xem tệp ở trang quản trị
http://localhost:9001 (đăng nhập bằng hai khoá ở trên).

- Kho hỏng: chỉ xem / tải ảnh báo `503`, phần còn lại vẫn chạy và readiness vẫn `UP`.
- Mỗi ngày app tự dọn tệp thừa cũ hơn 24 giờ. Log `ERROR image.cleanup.blocked` = quá nhiều tệp thừa nên không xoá gì:
  kiểm tra xem app có nối đúng database không.

Khi triển khai thật:

- **Không mở kho ra internet**: khách xem ảnh qua `GET /api/images/…` của backend. Đổi cả hai khoá.
- **Sao lưu volume của kho ảnh** cùng database: mất ổ cứng là mất hết ảnh.
- Reverse proxy phải cho body ≥ 6MB (nginx: `client_max_body_size 6m;`, mặc định chỉ 1MB).
- Theo dõi bản vá của Silo rồi đổi phiên bản ở `compose.yaml` và `ImageStoreContainerConfig`.

## Migration database

Cấu trúc database do **Flyway** quản lý; ứng dụng tự áp dụng migration mới khi khởi động. Hibernate
chỉ kiểm tra (`ddl-auto: validate`), không bao giờ tự tạo/sửa bảng.

- File đặt trong `src/main/resources/db/migration/`, tên `V<số>__<mo_ta_khong_dau>.sql`, số tăng dần
  (`V1`, `V2`, …).
- Migration **đã merge vào `main` là bất biến** — không sửa, xoá hay đổi tên. Flyway so checksum và
  từ chối khởi động nếu file bị sửa.
- Cần đổi hoặc hoàn tác: viết migration **mới** (sửa tiến).
- Hai nhánh tạo trùng số phiên bản → Flyway báo lỗi; đổi số ở nhánh merge sau.

Xem lịch sử: `docker compose exec postgres psql -U grocery -c 'select version, description, success from flyway_schema_history'`

## Quy ước API

- API nghiệp vụ nằm dưới tiền tố `/api` (vd. `/api/products`).
- Thời gian lưu và trả về theo UTC (ISO-8601, hậu tố `Z`); frontend tự hiển thị theo giờ Việt Nam.
- Hợp đồng API từng tính năng ở [`docs/api/`](docs/api/), sơ đồ dữ liệu ở [`docs/erd.md`](docs/erd.md).

## API danh mục

| Nhóm | Dùng bởi | Việc |
|---|---|---|
| `/api/admin/categories` | `grocery-cms` | Xem cây (gồm danh mục ẩn), tạo, sửa / ẩn hiện / đổi cha (`PUT` kèm `version`), sắp xếp một cấp (`PUT /order`), xoá |
| `/api/categories` | `grocery-storefront` | Cây danh mục đang hiển thị; chi tiết theo slug (kèm `parent` cho breadcrumb) |

Chi tiết request/response và mã lỗi: [`docs/api/categories.md`](docs/api/categories.md).

## API sản phẩm

| Nhóm | Dùng bởi | Việc |
|---|---|---|
| `/api/admin/products` | `grocery-cms` | Danh sách (phân trang, lọc, tìm không dấu), xem, tạo, sửa / ẩn hiện (`PUT` kèm `version`), đặt tồn kho (`PUT /{id}/stock`), xoá; thêm / sắp / gỡ ảnh (`/{id}/images`) |
| `/api/categories/{slug}/products`, `/api/products/{slug}`, `/api/images/{fileName}` | `grocery-storefront` | Sản phẩm đang hiện theo danh mục; chi tiết theo slug; ảnh |

Chi tiết request/response và mã lỗi: [`docs/api/products.md`](docs/api/products.md).

## API giỏ hàng

| Nhóm | Dùng bởi | Việc |
|---|---|---|
| `/api/cart`, `/api/cart/items` | máy chủ Next của `grocery-storefront` | Xem giỏ, thêm món, đặt số lượng, bỏ món. Không cần đăng nhập |

Giỏ nhận ra bằng header `X-Cart-Token`; ai có mã là dùng được giỏ, nên mã chỉ nằm trong cookie HttpOnly do Next đặt. Giỏ hết hạn
sau 30 ngày không sửa, app tự dọn mỗi giờ. Chi tiết: [`docs/api/cart.md`](docs/api/cart.md).

Khi triển khai thật:

- **Giới hạn số lần gọi theo IP ở reverse proxy trước storefront**, bắt buộc trước khi mở bán, để không ai tạo hàng triệu giỏ. Backend
  không tự làm được vì chỉ thấy IP của máy chủ Next.
- Reverse proxy của CMS chỉ chuyển `/api/admin/**` và `/api/images/**`, không mở `/api/cart`.
- Reverse proxy không được ghi header `X-Cart-Token` vào log.

## Đăng nhập quản trị

Mọi `/api/admin/**` cần access token (JWT, sống 5 phút) gửi qua `Authorization: Bearer`. Refresh token
nằm trong cookie HttpOnly `admin_refresh`, xoay vòng mỗi lần gia hạn; phiên hết khi 30 phút không gia hạn
hoặc sau 12 giờ. Sai mật khẩu 5 lần liên tiếp → khoá 15 phút. API công khai (`/api/categories`,
`/api/products`, `/api/images`, `/api/cart`, `/actuator/health`) không cần đăng nhập; đường dẫn khác mặc định bị chặn.

| Endpoint | Việc |
|---|---|
| `POST /api/admin/auth/login` | Đăng nhập bằng email + mật khẩu |
| `POST /api/admin/auth/refresh` | Gia hạn (đổi refresh token lấy access token mới) |
| `POST /api/admin/auth/logout` | Đăng xuất |
| `GET /api/admin/auth/me` | Tài khoản đang đăng nhập |
| `PUT /api/admin/auth/password` | Đổi mật khẩu (đăng xuất mọi phiên khác) |

Thử bằng curl và luồng gia hạn cho CMS: [`docs/api/auth.md`](docs/api/auth.md).

> ⚠️ **CMS phải gọi API cùng origin** (dev: proxy Vite `/api`; production: reverse proxy đặt CMS và API
> dưới cùng tên miền). Backend không bật CORS; cookie `SameSite=Strict` sẽ không được gửi nếu khác site.

## Lệnh khác

| Việc | Lệnh |
|---|---|
| Chạy test (cần Docker đang chạy) | `./mvnw test` |
| Build jar | `./mvnw clean package` |
| Chạy jar | `java -jar target/grocery-backend-0.0.1-SNAPSHOT.jar` |

Test tích hợp tự bật PostgreSQL và kho ảnh tạm bằng Testcontainers, không đụng tới dữ liệu của
`docker compose`.
