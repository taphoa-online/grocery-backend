# API sản phẩm

Hợp đồng API của tính năng sản phẩm (004). JSON UTF-8, thời gian ISO-8601 UTC có `Z`, tiền là số nguyên VND.
Mọi lỗi theo [định dạng lỗi chung](categories.md#định-dạng-lỗi-chung). Sơ đồ dữ liệu: [docs/erd.md](../erd.md).

| Nhóm | Dùng bởi | Đăng nhập |
|---|---|---|
| `/api/admin/products` | `grocery-cms` | `Authorization: Bearer <access token>` ([auth.md](auth.md)) |
| `/api/categories/{slug}/products`, `/api/products/{slug}` | `grocery-storefront` | Không |

> **Ảnh chưa có**: hiện `imageUrl` luôn `null`, `images` luôn `[]` ở API công khai; API quản trị chưa có trường
> `images`. Phần ảnh sẽ chỉ thêm trường và endpoint, không đổi những gì mô tả ở đây.

## Phân trang

Danh sách nhận `page` (1–100000, mặc định 1) và `size` (1–100, mặc định 20), mới nhất trước, trả:

```json
{ "items": [], "page": 1, "size": 20, "totalItems": 57, "totalPages": 3 }
```

Trang vượt trang cuối → `items: []`, không phải lỗi. Tham số sai → `400 VALIDATION_FAILED`, `errors[].field` là tên
tham số.

## API quản trị

### `AdminProduct`

```json
{
  "id": 12, "categoryId": 7, "categoryName": "Nước ngọt",
  "name": "Coca-Cola lon 330ml", "slug": "coca-cola-lon-330ml", "description": null,
  "unit": "lon", "brand": "Coca-Cola", "sku": "SP000012", "barcode": "8935049500000",
  "price": 10000, "visible": true, "version": 0,
  "stock": { "quantity": 50, "version": 0, "updatedAt": "2026-12-23T08:00:00Z" },
  "createdAt": "2026-12-23T08:00:00Z", "updatedAt": "2026-12-23T08:00:00Z"
}
```

Có **hai** `version`: của sản phẩm (gửi khi sửa thông tin) và `stock.version` (gửi khi sửa tồn kho).

### `GET /api/admin/products` → `200`

Phân trang như trên; mỗi phần tử là `AdminProduct` **không có** `description`. Lọc thêm:

| Tham số | Ý nghĩa |
|---|---|
| `categoryId` | Danh mục gốc gồm cả các con, kể cả danh mục ẩn. Id không tồn tại → danh sách rỗng |
| `visible` | `true` / `false`; bỏ trống = cả hai |
| `q` | ≤ 100 ký tự. Tìm một phần tên (không phân biệt hoa/thường, dấu), SKU hoặc mã vạch |

### `GET /api/admin/products/{id}` → `200 AdminProduct`

Lỗi: `404 PRODUCT_NOT_FOUND`.

### `POST /api/admin/products` → `201 AdminProduct` + `Location`

| Trường | Bắt buộc | Quy tắc |
|---|---|---|
| `name` | có | 1–200 ký tự sau khi bỏ khoảng trắng thừa; không trùng (không phân biệt hoa/thường) |
| `categoryId` | có | Danh mục gốc hoặc con |
| `unit` | có | 1–30 ký tự |
| `price` | có | Số nguyên 1 – 1.000.000.000 |
| `stock` | không | Số nguyên 0 – 1.000.000, mặc định 0 |
| `sku` | không | ≤ 50, chữ không dấu, số, `-` `_` `.`; lưu chữ hoa; không trùng. Trống → tự sinh `SP000001`… |
| `barcode` | không | 8–14 chữ số, không trùng; trống → `null` |
| `description` | không | ≤ 5000, giữ xuống dòng |
| `brand` | không | ≤ 100 |
| `visible` | không | Mặc định `true` |

`slug` tự sinh từ tên và **không bao giờ đổi**. Thứ tự lỗi: `400 VALIDATION_FAILED` →
`422 PRODUCT_CATEGORY_NOT_FOUND` → `409 PRODUCT_NAME_DUPLICATED` → `409 PRODUCT_SKU_DUPLICATED` →
`409 PRODUCT_BARCODE_DUPLICATED`.

### `PUT /api/admin/products/{id}` → `200 AdminProduct`

Gửi **đủ** các trường như khi tạo, **trừ** `stock` (trường không bắt buộc mà thiếu sẽ bị xoá trắng). `sku`,
`visible`, `version` bắt buộc. Ẩn / hiện cũng dùng endpoint này.

Thứ tự lỗi: `400` → `404 PRODUCT_NOT_FOUND` → `409 PRODUCT_VERSION_CONFLICT` → các lỗi như khi tạo.

### `PUT /api/admin/products/{id}/stock` → `200 AdminProduct`

```json
{ "quantity": 80, "version": 0 }
```

`quantity` là số tồn **mới** (không phải phần tăng/giảm), số nguyên 0 – 1.000.000; `version` lấy từ
`stock.version`. Không đổi `version`, `updatedAt` của sản phẩm.
Lỗi: `400` → `404 PRODUCT_NOT_FOUND` → `409 PRODUCT_STOCK_CONFLICT`.

### `DELETE /api/admin/products/{id}` → `204`

Xoá hẳn, kể cả còn tồn; tên, SKU, mã vạch dùng lại được. Lỗi: `404 PRODUCT_NOT_FOUND`.

## API công khai

Chỉ trả sản phẩm đang hiện thuộc danh mục khách thấy được. Không bao giờ trả `id`, `sku`, `barcode`, `visible`,
`version`, số tồn hay thời điểm tạo / cập nhật.

### `GET /api/categories/{slug}/products` → `200`

Phân trang như trên. Danh mục gốc gồm cả sản phẩm của các con đang hiện.

```json
{ "name": "Coca-Cola lon 330ml", "slug": "coca-cola-lon-330ml", "unit": "lon", "brand": "Coca-Cola",
  "price": 10000, "inStock": true, "imageUrl": null }
```

Lỗi: `404 CATEGORY_NOT_FOUND` (không tồn tại hoặc không hiển thị).

### `GET /api/products/{slug}` → `200`

```json
{
  "name": "Coca-Cola lon 330ml", "slug": "coca-cola-lon-330ml", "description": null, "unit": "lon",
  "brand": "Coca-Cola", "price": 10000, "inStock": true, "images": [],
  "category": { "name": "Nước ngọt", "slug": "nuoc-ngot", "parent": { "name": "Đồ uống", "slug": "do-uong" } }
}
```

`category.parent` là `null` khi sản phẩm nằm ngay ở danh mục gốc. Lỗi: `404 PRODUCT_NOT_FOUND` cho cả ba trường
hợp không tồn tại, bị ẩn, danh mục không hiển thị (khách không phân biệt được).

## Mã lỗi

| `code` | HTTP | `detail` |
|---|---|---|
| `PRODUCT_NOT_FOUND` | 404 | Không tìm thấy sản phẩm |
| `PRODUCT_CATEGORY_NOT_FOUND` | 422 | Không tìm thấy danh mục đã chọn |
| `PRODUCT_NAME_DUPLICATED` | 409 | Tên sản phẩm đã tồn tại |
| `PRODUCT_SKU_DUPLICATED` | 409 | SKU đã tồn tại |
| `PRODUCT_BARCODE_DUPLICATED` | 409 | Mã vạch đã tồn tại |
| `PRODUCT_VERSION_CONFLICT` | 409 | Dữ liệu đã bị người khác thay đổi, vui lòng tải lại |
| `PRODUCT_STOCK_CONFLICT` | 409 | Số tồn vừa thay đổi, vui lòng tải lại |
