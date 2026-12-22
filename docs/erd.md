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
    customer    ||--o| cart        : "giỏ hàng"
    cart        ||--o{ cart_item   : "gồm"
    product     ||--o{ cart_item   : "nằm trong"
    customer    |o--o{ orders      : "đặt (có thể là khách vãng lai)"
    orders      ||--|{ order_item  : "gồm (lưu giá lúc mua)"
    product     ||--o{ order_item  : "được mua"
    orders      ||--o{ payment     : "COD / chuyển khoản"
    orders      ||--o{ order_status_history : "lịch sử trạng thái"
    admin_user  }o--o{ role        : "phân quyền"
```

Cách đọc ký hiệu: `||` đúng một, `|o` không hoặc một, `o{` không hoặc nhiều, `|{` một hoặc nhiều.

| Bảng | Vai trò | Trạng thái |
|---|---|---|
| `category` | Danh mục 2 cấp | ✅ Đã có (tính năng 002, `V2`) |
| `admin_user`, `role` | Tài khoản và quyền quản trị | Dự kiến 003 |
| `product`, `product_image`, `inventory` | Sản phẩm, ảnh, tồn kho | Dự kiến 004 |
| `cart`, `cart_item` | Giỏ hàng | Dự kiến 005 |
| `orders`, `order_item`, `payment`, `order_status_history` | Đặt hàng, thanh toán | Dự kiến 006 |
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
- Khoá ngoại mặc định `ON DELETE RESTRICT` (không xoá dây chuyền ngầm).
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
