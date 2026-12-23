# API đăng nhập quản trị (`/api/admin/auth`) và bảo vệ `/api/admin/**`

Hợp đồng API của tính năng đăng nhập quản trị (003), dùng bởi `grocery-cms`. JSON UTF-8, thời gian
ISO-8601 UTC có `Z`. Mọi lỗi theo [định dạng lỗi chung](categories.md#định-dạng-lỗi-chung)
(`application/problem+json`, `code`, `errors[]`, `traceId`). Sơ đồ dữ liệu: [docs/erd.md](../erd.md).

## Cơ chế (client cần biết)

| Thẻ | Ở đâu | Sống | Client làm gì |
|---|---|---|---|
| **Access token** (JWT, HS256) | Body của `/login`, `/refresh` | 5 phút (`expiresIn: 300`) | Giữ **trong bộ nhớ** (không `localStorage`). Gửi `Authorization: Bearer <token>` cho mọi API quản trị |
| **Refresh token** (chuỗi mờ) | Cookie `admin_refresh` — HttpOnly, SameSite=Strict, Path=`/api/admin/auth`, Secure (production), không Max-Age | 30 phút không gia hạn / tối đa 12 giờ từ lúc đăng nhập | **Không** đọc được, không cần đụng tới. Trình duyệt tự gửi khi gọi `/refresh`, `/logout` |

- **Cùng origin**: CMS gọi API qua cùng origin (dev: proxy Vite `/api`; production: reverse proxy). Không
  có CORS.
- **Chống CSRF**: `POST /login`, `/refresh`, `/logout` bắt buộc có header `X-Requested-With` (giá trị bất
  kỳ, khuyến nghị `XMLHttpRequest`). Thiếu → `403 AUTH_CSRF_INVALID`. API khác dùng `Authorization` nên
  không cần.
- Header `X-Request-Id` giữ nguyên như 001.

### Luồng CMS nên cài (interceptor axios)

```
 Mở / tải lại trang ──▶ POST /refresh ──200──▶ lưu accessToken, đã đăng nhập
                                      └─401──▶ trang đăng nhập

 Gọi API quản trị ──▶ 401 AUTH_TOKEN_EXPIRED hoặc AUTH_REQUIRED
                        └─▶ POST /refresh (MỘT lần cho mọi request đang chờ — single-flight)
                              ├─ 200 ──▶ gửi lại các request vừa lỗi với token mới (retry 1 lần)
                              ├─ 409 AUTH_REFRESH_RETRY ──▶ chờ ~300 ms, gọi /refresh lại (tối đa 2 lần)
                              └─ 401 AUTH_SESSION_EXPIRED ──▶ "Phiên đã hết hạn" → trang đăng nhập
                                 401 AUTH_REQUIRED ──▶ trang đăng nhập
```

- Interceptor này phải đăng ký **trước** `apiErrorInterceptor` (đã ghi chú trong `http.ts` của CMS).
- Đăng nhập thành công xoá bộ đếm sai; đổi mật khẩu thành công cũng vậy.
- Không gửi lại request khi lỗi đến từ chính `/login`, `/refresh`, `/logout`.
- Gia hạn chủ động (trước khi hết 5 phút) là tuỳ chọn; tối thiểu phải có gia hạn khi gặp lỗi.

## Mã lỗi mới (`AuthErrorCode`)

| Mã | HTTP | Khi nào | CMS nên làm |
|---|---|---|---|
| `AUTH_REQUIRED` | 401 | Không có / sai / giả mạo access token; refresh token thiếu, không tồn tại, phiên đã đăng xuất / bị thu hồi; tài khoản bị vô hiệu hoá (khi gia hạn) | Từ API quản trị: thử `/refresh` một lần. Từ `/refresh`: trang đăng nhập |
| `AUTH_TOKEN_EXPIRED` | 401 | Access token quá 5 phút | `/refresh` rồi gửi lại |
| `AUTH_SESSION_EXPIRED` | 401 | `/refresh` khi phiên quá 30 phút không gia hạn hoặc quá 12 giờ | Báo "Phiên đã hết hạn", trang đăng nhập |
| `AUTH_REFRESH_RETRY` | 409 | `/refresh` bằng thẻ vừa được xoay < 10 giây (hai tab cùng gia hạn) | Chờ ngắn rồi gọi `/refresh` lại |
| `AUTH_FORBIDDEN` | 403 | Token hợp lệ nhưng vai trò không đủ (dự phòng — hiện chỉ có `ADMIN`) | Báo không đủ quyền |
| `AUTH_CSRF_INVALID` | 403 | `/login`, `/refresh`, `/logout` thiếu `X-Requested-With` | Lỗi lập trình phía client |
| `AUTH_INVALID_CREDENTIALS` | 401 | Email không tồn tại / sai mật khẩu / tài khoản vô hiệu hoá — **cùng một** phản hồi | Lỗi ở form, **không** chuyển trang, **không** gọi `/refresh` |
| `AUTH_LOGIN_LOCKED` | 429 | Sai 5 lần liên tiếp (tính theo email, kể cả email không tồn tại), khoá 15 phút. Header `Retry-After: <giây>`; `detail` có giờ thử lại dạng ISO-8601 UTC (vd. `…sau 2026-12-23T08:15:00Z`) | Hiện thông báo, khoá nút tới giờ thử lại (dựa vào `Retry-After`, không đọc `detail`) |
| `AUTH_CURRENT_PASSWORD_INCORRECT` | 422 | Đổi mật khẩu: mật khẩu hiện tại sai | Lỗi ở trường mật khẩu hiện tại |
| `AUTH_PASSWORD_UNCHANGED` | 422 | Đổi mật khẩu: mật khẩu mới trùng hiện tại | Lỗi ở trường mật khẩu mới |

## Đối tượng

```json
// AdminMe
{ "email": "admin@taphoa.vn", "displayName": "Chủ tiệm", "role": "ADMIN" }

// TokenResponse
{ "accessToken": "eyJhbGciOiJIUzI1NiJ9…", "tokenType": "Bearer", "expiresIn": 300,
  "account": { "email": "admin@taphoa.vn", "displayName": "Chủ tiệm", "role": "ADMIN" } }
```

Không bao giờ có mật khẩu, refresh token (chỉ ở cookie), id nội bộ.

## Endpoints

### `POST /api/admin/auth/login` — đăng nhập

Header `X-Requested-With` bắt buộc. Không cần token.

```json
{ "email": " Admin@TapHoa.VN ", "password": "mat-khau-cua-toi" }
```

| Trường | Bắt buộc | Quy tắc |
|---|---|---|
| `email` | có | Bỏ khoảng trắng hai đầu, chữ thường; đúng định dạng; ≤ 254 ký tự |
| `password` | có | ≤ 128 ký tự; **không** cắt khoảng trắng |

- `200` → `TokenResponse` + `Set-Cookie: admin_refresh=…; HttpOnly; SameSite=Strict; Path=/api/admin/auth`.
  Mỗi lần đăng nhập tạo phiên mới.
- `400 VALIDATION_FAILED`, `401 AUTH_INVALID_CREDENTIALS`, `429 AUTH_LOGIN_LOCKED`, `403 AUTH_CSRF_INVALID`.

### `POST /api/admin/auth/refresh` — gia hạn

Header `X-Requested-With` bắt buộc. Không body. Cookie `admin_refresh` do trình duyệt gửi.

- `200` → `TokenResponse` + `Set-Cookie` refresh token **mới** (thẻ cũ hết dùng được).
- `401 AUTH_REQUIRED`, `401 AUTH_SESSION_EXPIRED`, `409 AUTH_REFRESH_RETRY`, `403 AUTH_CSRF_INVALID`.
  Mọi lỗi 401 kèm `Set-Cookie` xoá `admin_refresh`.

### `POST /api/admin/auth/logout` — đăng xuất

Header `X-Requested-With` bắt buộc. Luôn `204` + `Set-Cookie: admin_refresh=; Max-Age=0; Path=/api/admin/auth`.
Có phiên hợp lệ thì phiên bị thu hồi (`LOGOUT`) → không gia hạn được nữa. Access token đang giữ: CMS tự
xoá khỏi bộ nhớ; nếu bị giữ lại ở đâu đó vẫn dùng được tối đa 5 phút (đã chấp nhận).

### `GET /api/admin/auth/me` — tài khoản của tôi

`Authorization: Bearer` bắt buộc. `200` → `AdminMe` (đọc từ DB theo `sub` — tài khoản bị vô hiệu hoá
trả `401 AUTH_REQUIRED`). `401 AUTH_REQUIRED` / `AUTH_TOKEN_EXPIRED`.

### `PUT /api/admin/auth/password` — đổi mật khẩu

`Authorization: Bearer` bắt buộc.

```json
{ "currentPassword": "mat-khau-cu", "newPassword": "mat-khau-moi-dai-hon" }
```

| Trường | Bắt buộc | Quy tắc |
|---|---|---|
| `currentPassword` | có | ≤ 128 ký tự |
| `newPassword` | có | 8–128 ký tự (đếm UTF-16); không cắt khoảng trắng |

- `204`. Phiên hiện tại (claim `sid`) giữ nguyên; mọi phiên khác bị thu hồi (`PASSWORD_CHANGED`) → không
  gia hạn được; access token của chúng hết hiệu lực chậm nhất sau 5 phút.
- `400 VALIDATION_FAILED`, `422 AUTH_CURRENT_PASSWORD_INCORRECT` (tính vào bộ đếm tạm khoá),
  `422 AUTH_PASSWORD_UNCHANGED`, `429 AUTH_LOGIN_LOCKED`, `401 AUTH_REQUIRED` / `AUTH_TOKEN_EXPIRED`.

## Thay đổi với API đã có

| API | Trước 003 | Sau 003 |
|---|---|---|
| `/api/admin/categories/**` (mọi method) | Mở | Cần `Authorization: Bearer` với `role=ADMIN`; thiếu / sai → `401`, hết hạn → `401 AUTH_TOKEN_EXPIRED` |
| `GET /api/categories/**` | Mở | **Vẫn mở**. Thêm `Cache-Control: no-store` (mặc định Spring Security) |
| `/actuator/health/**` | Mở | Vẫn mở |
| Đường dẫn không tồn tại, chưa đăng nhập | `404 NOT_FOUND` | `401 AUTH_REQUIRED` (mặc định chặn). Có token → vẫn `404` |
| `/actuator/env`, `/actuator/beans`… | `404` | `401` (vẫn không lộ dữ liệu) |

Phá vỡ tương thích có chủ đích: CMS phải có đăng nhập trước khi dùng được bản backend này. Không deploy
công khai bản backend này khi CMS chưa có màn hình đăng nhập.

## Thử nhanh bằng curl

```bash
# Đăng nhập (lưu cookie vào jar.txt), lấy access token
curl -s -c jar.txt -H 'X-Requested-With: XMLHttpRequest' -H 'Content-Type: application/json' \
  -d '{"email":"admin@taphoa.local","password":"<mật khẩu>"}' localhost:8080/api/admin/auth/login
# Gọi API quản trị
curl -s -H "Authorization: Bearer <accessToken>" localhost:8080/api/admin/categories
# Gia hạn, rồi đăng xuất
curl -s -b jar.txt -c jar.txt -X POST -H 'X-Requested-With: XMLHttpRequest' localhost:8080/api/admin/auth/refresh
curl -s -b jar.txt -c jar.txt -X POST -H 'X-Requested-With: XMLHttpRequest' localhost:8080/api/admin/auth/logout
```
