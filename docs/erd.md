# Sơ đồ dữ liệu (ERD) — grocery-backend

Tài liệu này có hai tầng:

1. **Sơ đồ khái niệm toàn hệ thống**: các bảng chính và quan hệ giữa chúng, chốt từ đầu để không thiết
   kế sai gốc.
2. **Chi tiết vật lý từng bảng**: cột, kiểu, ràng buộc. Chỉ ghi cho bảng **đã có migration**; bảng mới
   được thêm dần theo từng tính năng (Flyway `V<số>__…sql`).

> Cập nhật file này trong cùng PR với migration tạo/sửa bảng.

## 1. Sơ đồ khái niệm

```mermaid
erDiagram
    category    ||--o{ category    : "cha - con (tối đa 2 cấp)"
    category    ||--o{ product     : "chứa (mỗi sản phẩm 1 danh mục)"
    product     ||--o{ product_image : "có"
    product     ||--|| inventory   : "tồn kho (1 kho)"
    customer    ||--o{ address     : "sổ địa chỉ"
    customer    |o--o| cart        : "giỏ hàng (chưa đăng nhập thì chưa thuộc ai)"
    cart        ||--o{ cart_item   : "gồm"
    product     ||--o{ cart_item   : "nằm trong"
    customer    |o--o{ orders      : "đặt (có thể là khách vãng lai)"
    orders      ||--|{ order_item  : "gồm (lưu giá lúc mua)"
    product     ||--o{ order_item  : "được mua"
    orders      ||--o{ payment     : "COD / chuyển khoản"
    orders      ||--o{ order_status_history : "lịch sử trạng thái"
    admin_account ||--o{ admin_auth_session  : "phiên đăng nhập"
    admin_auth_session ||--o{ admin_refresh_token : "thẻ làm mới (xoay vòng)"
```

Cách đọc ký hiệu: `||` đúng một, `|o` không hoặc một, `o{` không hoặc nhiều, `|{` một hoặc nhiều.

| Bảng | Vai trò | Trạng thái |
|---|---|---|
| `category` | Danh mục 2 cấp | ✅ Đã có (tính năng 002, `V2`) |
| `admin_account`, `admin_auth_session`, `admin_refresh_token`, `admin_login_attempt` | Tài khoản quản trị (vai trò là một cột), phiên đăng nhập, refresh token, bộ đếm đăng nhập sai | ✅ Đã có (tính năng 003, `V3`) |
| `product`, `inventory` | Sản phẩm, tồn kho | ✅ Đã có (tính năng 004, `V4`) |
| `product_image` | Ảnh sản phẩm (tệp nằm ở kho ảnh) | ✅ Đã có (tính năng 004, `V5`) |
| `cart`, `cart_item` | Giỏ hàng của khách vãng lai | ✅ Đã có (tính năng 005, `V6`) |
| `orders`, `order_item`, `payment`, `order_status_history` | Đơn hàng, món trong đơn, thanh toán, lịch sử đơn | ✅ Đã có (tính năng 006, `V7`) |
| `customer`, `address` | Tài khoản khách, sổ địa chỉ | Dự kiến 007 |

Tên `orders` (số nhiều) vì `order` là từ khoá SQL.

## 2. Quyết định nghiệp vụ ảnh hưởng tới dữ liệu (chốt 2026-12-22)

| # | Quyết định | Hệ quả lên thiết kế |
|---|---|---|
| D1 | Khách **mua được không cần tài khoản**; có tài khoản thì lưu lịch sử đơn và địa chỉ | `orders.customer_id` cho phép `NULL`; tên, số điện thoại, địa chỉ người nhận **sao chép vào đơn** (không trỏ sang sổ địa chỉ — khách sửa sổ địa chỉ không làm sai đơn cũ) |
| D2 | **Mỗi quy cách là một sản phẩm riêng** (Coca lon 330ml ≠ Coca chai 1.5L), không có bảng biến thể | Giá, tồn kho, mã vạch, ảnh nằm ở `product`. Muốn hiện "quy cách khác" sau này: thêm cột nhóm, không đổi cấu trúc |
| D3 | **Mỗi sản phẩm thuộc đúng một danh mục** | `product.category_id NOT NULL` → `category(id) ON DELETE RESTRICT`. Nhu cầu kiểu "Quà Tết" làm bằng bộ sưu tập / khuyến mãi, không phải danh mục |
| D4 | **Một kho**, nhưng tồn kho tách bảng | `inventory` quan hệ 1–1 với `product`; khi lên nhiều kho chỉ thêm `warehouse_id`. Trừ tồn kho chỉ khoá dòng `inventory`, không khoá `product` |
| D5 | Thanh toán **COD + chuyển khoản thủ công** (VietQR, quản trị viên xác nhận); cổng VNPay/MoMo làm sau | `payment` tách khỏi `orders` (1 đơn – nhiều lần thanh toán), có trạng thái chờ / thành công / thất bại / hoàn tiền; thêm cổng mới = thêm phương thức |
| D6 | **Chưa làm khuyến mãi**, nhưng đơn hàng có sẵn cột tiền chuẩn | `orders`: `subtotal`, `discount_total` (= 0), `shipping_fee`, `grand_total`; `order_item` lưu **tên và đơn giá tại lúc mua** — đổi giá sản phẩm không làm sai đơn cũ |

Quy ước chung cho mọi bảng:

- Tiền VND kiểu `BIGINT` (đơn vị đồng), không `double/float`.
- Thời gian `TIMESTAMPTZ`, lưu UTC; có `created_at`, `updated_at`.
- Khoá chính `BIGINT GENERATED ALWAYS AS IDENTITY`.
- Bảng có chỉnh sửa đồng thời từ quản trị có cột `version` (optimistic lock).
- Khoá ngoại mặc định `ON DELETE RESTRICT` (không xoá dây chuyền ngầm). Ngoại lệ có chủ đích: phiên và
  refresh token của 003, tồn kho của 004 `ON DELETE CASCADE` theo cha (dữ liệu phụ, không có giá trị khi cha
  đã xoá); món trong giỏ của 005 xoá theo cả giỏ lẫn sản phẩm (giỏ của khách không được chặn việc xoá sản phẩm).
- Chỉ đổi schema bằng migration mới; migration đã merge không sửa.

## 3. Chi tiết các bảng đã có

### `category` — `V2__tao_bang_danh_muc.sql` (tính năng 002)

```mermaid
erDiagram
    category ||--o{ category : "parent_id"
    category {
        BIGINT id PK
        BIGINT parent_id FK "NULL = danh mục gốc"
        VARCHAR name "1–100, đã chuẩn hoá"
        VARCHAR name_key UK "khoá so trùng (chữ thường, NFC)"
        VARCHAR description "≤ 500, NULL được"
        VARCHAR slug UK "đường dẫn thân thiện, không đổi"
        BOOLEAN visible
        INTEGER sort_order "thứ tự trong cùng cấp"
        BIGINT version "optimistic lock"
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
    }
```

- Tối đa 2 cấp; tối đa 500 danh mục, 50 con mỗi gốc (kiểm ở ứng dụng).
- Ràng buộc DB: `UNIQUE(name_key)`, `UNIQUE(slug)`, `CHECK (parent_id <> id)`, FK `ON DELETE RESTRICT`,
  `CHECK` độ dài tên 1–100, `CHECK` định dạng slug, `CHECK (sort_order >= 0)`.
- Sắp xếp (`PUT /order`) chỉ ghi `sort_order`, không tăng `version` hay đổi `updated_at`.
- Hợp đồng API: [docs/api/categories.md](api/categories.md).
- Index `(parent_id, sort_order, id)`.
- Mọi thao tác ghi đi qua `CategoryService` (giữ khoá `pg_advisory_xact_lock`) để quy tắc giới hạn và
  cha–con đúng khi nhiều người thao tác cùng lúc.

### Đăng nhập quản trị — `V3__tao_bang_tai_khoan_quan_tri.sql` (tính năng 003)

```mermaid
erDiagram
    admin_account ||--o{ admin_auth_session : "account_id (CASCADE)"
    admin_auth_session ||--o{ admin_refresh_token : "session_id (CASCADE)"
    admin_account {
        BIGINT id PK "claim sub của JWT"
        VARCHAR email UK "≤ 254, đã chuẩn hoá"
        VARCHAR display_name "≤ 100, không rỗng"
        VARCHAR password_hash "{argon2id-owasp}..."
        VARCHAR role "ADMIN"
        VARCHAR status "ACTIVE | DISABLED"
        TIMESTAMPTZ password_changed_at
        TIMESTAMPTZ last_login_at "NULL được"
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
    }
    admin_auth_session {
        UUID id PK "claim sid của JWT"
        BIGINT account_id FK
        TIMESTAMPTZ created_at
        TIMESTAMPTZ last_refreshed_at "đo 30 phút không thao tác"
        TIMESTAMPTZ expires_at "created_at + 12 giờ"
        TIMESTAMPTZ revoked_at "NULL được"
        VARCHAR revoke_reason "LOGOUT | PASSWORD_CHANGED | REUSE_DETECTED"
    }
    admin_refresh_token {
        BIGINT id PK
        UUID session_id FK
        CHAR token_hash UK "SHA-256 hex"
        TIMESTAMPTZ created_at
        TIMESTAMPTZ rotated_at "NULL = thẻ hiện hành"
    }
    admin_login_attempt {
        VARCHAR email PK "kể cả email không có tài khoản"
        INTEGER failed_count ">= 0"
        TIMESTAMPTZ locked_until "NULL được"
        TIMESTAMPTZ last_failed_at
    }
```

- **Access token (JWT) không lưu DB**: API quản trị chỉ kiểm chữ ký + hạn (5 phút). Refresh token chỉ
  lưu SHA-256; thẻ gốc nằm trong cookie HttpOnly.
- Vai trò là một cột `role` (hiện chỉ `ADMIN`); thêm vai trò = migration mới. Không có bảng `role`.
- Mỗi phiên tối đa một thẻ chưa xoay: partial UNIQUE `(session_id) WHERE rotated_at IS NULL`.
- `CHECK`: `role`, `status`, `revoke_reason` trong tập cho phép; `revoked_at` và `revoke_reason` cùng
  NULL hoặc cùng có; `expires_at > created_at`; `failed_count >= 0`; tên hiển thị không rỗng.
- `admin_login_attempt` độc lập (không FK): đếm theo email để email không tồn tại cũng bị tạm khoá.
- Index: `admin_auth_session(account_id)`, `admin_auth_session(expires_at)`,
  `admin_login_attempt(last_failed_at)`.
- Job hằng giờ xoá phiên đã kết thúc quá 7 ngày (thẻ đi theo) và lượt sai cũ quá 7 ngày không còn khoá.

### Sản phẩm và tồn kho — `V4__tao_bang_san_pham.sql` (tính năng 004)

```mermaid
erDiagram
    category ||--o{ product : "category_id (RESTRICT)"
    product ||--|| inventory : "product_id (CASCADE)"
    product {
        BIGINT id PK
        BIGINT category_id FK "danh mục gốc hoặc con"
        VARCHAR name "1–200, đã chuẩn hoá"
        VARCHAR name_key UK "khoá so trùng (chữ thường, NFC)"
        VARCHAR slug UK "không đổi"
        VARCHAR description "≤ 5000, NULL được"
        VARCHAR unit "đơn vị bán, ≤ 30"
        VARCHAR brand "≤ 100, NULL được"
        VARCHAR sku UK "chữ hoa, ≤ 50"
        VARCHAR barcode UK "8–14 chữ số, NULL được"
        BIGINT price "VND, 1 – 1 tỷ"
        BOOLEAN visible
        TEXT search_text "tên bỏ dấu + SKU + mã vạch"
        BIGINT version "optimistic lock"
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
    }
    inventory {
        BIGINT product_id PK "cũng là FK"
        INTEGER quantity "0 – 1.000.000"
        BIGINT version "optimistic lock riêng"
        TIMESTAMPTZ updated_at
    }
```

- Dòng `inventory` tạo cùng transaction với `product` nên quan hệ luôn 1–1. `version` của hai bảng độc lập:
  đổi tồn kho không làm form sửa sản phẩm bị báo xung đột và ngược lại.
- SKU để trống khi tạo thì ứng dụng sinh `SP` + 6 chữ số từ sequence `product_sku_seq` (có thể nhảy số).
- Index `(category_id, id)`: danh sách theo danh mục, mới nhất trước.
- Khách chỉ thấy sản phẩm `visible` thuộc danh mục hiển thị với khách; quy tắc nằm ở hàm pure
  `CategoryScopes`, không viết lại trong SQL.

### Ảnh sản phẩm — `V5__tao_bang_anh_san_pham.sql` (tính năng 004, phần 2)

```mermaid
erDiagram
    product ||--o{ product_image : "product_id (CASCADE), tối đa 8"
    product_image {
        BIGINT id PK
        BIGINT product_id FK
        VARCHAR file_name UK "uuid.jpg / .png / .webp trong kho ảnh"
        INTEGER size_bytes "1 – 5.242.880"
        INTEGER sort_order "0..n, có thể có khoảng trống"
        TIMESTAMPTZ created_at
    }
```

- Nội dung ảnh nằm ở kho tương thích S3, bảng chỉ giữ tên tệp. Ghi kho trước rồi mới ghi bảng, xoá bảng trước rồi mới
  xoá kho: hỏng giữa chừng chỉ để lại tệp thừa, không bao giờ có dòng trỏ tới tệp không tồn tại.
- Ảnh đại diện là `sort_order` nhỏ nhất, hoà thì `id` nhỏ nhất. Gỡ ảnh không đánh số lại.

### `cart`, `cart_item` — `V6__tao_bang_gio_hang.sql` (tính năng 005)

```mermaid
erDiagram
    cart ||--o{ cart_item : "cart_id (CASCADE)"
    product ||--o{ cart_item : "product_id (CASCADE)"
    cart {
        BIGINT id PK
        CHAR token_hash UK "SHA-256 hex của mã giỏ"
        TIMESTAMPTZ expires_at "tính lại mỗi lần sửa giỏ"
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
    }
    cart_item {
        BIGINT id PK "cũng là thứ tự hiện"
        BIGINT cart_id FK
        BIGINT product_id FK
        INTEGER quantity ">= 1"
        BIGINT price_when_added "VND, chỉ để báo giá đổi"
        UUID last_add_key "NULL được, chống cộng hai lần"
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
    }
```

- Ràng buộc: `UNIQUE(token_hash)`, `UNIQUE(cart_id, product_id)`, `CHECK` định dạng `token_hash`, `expires_at > created_at`,
  số lượng 1 – 1.000.000 và giá 1 – 1.000.000.000. Giới hạn nghiệp vụ (99 mỗi món, 50 món) kiểm ở ứng dụng.
- Index `(expires_at)` để dọn giỏ quá hạn, `(product_id)` để xoá sản phẩm không phải quét cả bảng.
- Giỏ chỉ giữ "sản phẩm nào, bao nhiêu". Tên, giá, còn hàng luôn đọc từ `product` / `inventory`; không trừ hay giữ tồn.
- Gắn vào tài khoản (007): migration mới thêm `customer_id`, cho `token_hash` được `NULL`; không sửa `V6`.

### `orders`, `order_item`, `payment`, `order_status_history` — `V7__tao_bang_don_hang.sql` (tính năng 006)

```mermaid
erDiagram
    orders  ||--|{ order_item : "order_id (RESTRICT)"
    product ||--o{ order_item : "product_id (RESTRICT)"
    orders  ||--o{ payment : "order_id, hiện luôn đúng 1"
    orders  ||--o{ order_status_history : "order_id"
    admin_account |o--o{ order_status_history : "admin_id, NULL nếu không phải quản trị viên"
    orders {
        BIGINT id PK
        VARCHAR code UK "DH + 8 ký tự ngẫu nhiên"
        VARCHAR status "PENDING | CONFIRMED | SHIPPING | COMPLETED | CANCELLED"
        VARCHAR recipient_name
        VARCHAR phone "0xxxxxxxxx"
        VARCHAR address_line
        VARCHAR ward "phường / xã"
        VARCHAR province "tỉnh / thành"
        VARCHAR note "NULL được"
        BIGINT subtotal "VND"
        BIGINT discount_total "= 0, để dành khuyến mãi"
        BIGINT shipping_fee
        BIGINT grand_total "= subtotal - discount_total + shipping_fee"
        TIMESTAMPTZ payment_due_at "hạn chuyển khoản, NULL với COD"
        UUID idempotency_key UK "chống tạo hai đơn"
        TEXT search_text
        BIGINT version "optimistic lock"
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
    }
    order_item {
        BIGINT id PK
        BIGINT order_id FK
        BIGINT product_id FK
        VARCHAR product_name "chép lúc đặt"
        VARCHAR sku "chép lúc đặt"
        VARCHAR unit "chép lúc đặt"
        BIGINT unit_price "chép lúc đặt"
        INTEGER quantity
        BIGINT line_total "= unit_price * quantity"
    }
    payment {
        BIGINT id PK
        BIGINT order_id FK
        VARCHAR method "COD | BANK_TRANSFER"
        VARCHAR status "PENDING | SUCCEEDED | FAILED | REFUNDED"
        BIGINT amount
        VARCHAR reference "mã giao dịch ngân hàng, NULL được"
        TIMESTAMPTZ paid_at "NULL được"
        TIMESTAMPTZ refunded_at "NULL được"
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
    }
    order_status_history {
        BIGINT id PK
        BIGINT order_id FK
        VARCHAR event
        VARCHAR from_status "NULL khi vừa đặt"
        VARCHAR to_status
        VARCHAR payment_status
        VARCHAR actor "CUSTOMER | ADMIN | SYSTEM"
        BIGINT admin_id FK "có khi và chỉ khi actor = ADMIN"
        VARCHAR reason "NULL được"
        TIMESTAMPTZ created_at
    }
```

Trạng thái đơn:

```mermaid
stateDiagram-v2
    [*] --> PENDING: khách đặt (trừ tồn)
    PENDING --> CONFIRMED: COD – cửa hàng xác nhận / chuyển khoản – đã nhận tiền
    CONFIRMED --> SHIPPING: giao đi
    SHIPPING --> COMPLETED: giao xong (COD – đã thu tiền)
    PENDING --> CANCELLED: khách / quản trị viên / hệ thống khi quá hạn
    CONFIRMED --> CANCELLED: quản trị viên
    SHIPPING --> CANCELLED: quản trị viên (khách không nhận)
    COMPLETED --> [*]
    CANCELLED --> [*]
```

- Vào `CANCELLED` luôn hoàn tồn, và không có đường ra nên không thể hoàn hai lần.
- Đơn đã huỷ mà `payment.status = SUCCEEDED` nghĩa là **cần hoàn tiền** (huỷ sau khi đã trả, hoặc tiền tới muộn).
- Đơn không bao giờ bị xoá; lịch sử chỉ thêm. Vì vậy sản phẩm đã có đơn (kể cả đơn đã huỷ) không xoá được, chỉ ẩn được.
- Ảnh không chép vào đơn: hiện ảnh hiện tại của sản phẩm.
- Index: `orders (status, id)`, `(phone)`, `(created_at)`, `(payment_due_at)` cho đơn `PENDING`; `order_item (product_id)`.
- Gắn vào tài khoản (007): migration mới thêm `customer_id` cho phép `NULL`; không sửa `V7`.
