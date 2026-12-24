# API sản phẩm

Hợp đồng API của tính năng sản phẩm (004). JSON UTF-8, thời gian ISO-8601 UTC có `Z`, tiền là số nguyên VND.
Mọi lỗi theo [định dạng lỗi chung](categories.md#định-dạng-lỗi-chung). Sơ đồ dữ liệu: [docs/erd.md](../erd.md).

| Nhóm | Dùng bởi | Đăng nhập |
|---|---|---|
| `/api/admin/products` | `grocery-cms` | `Authorization: Bearer <access token>` ([auth.md](auth.md)) |
| `/api/categories/{slug}/products`, `/api/products/{slug}`, `/api/images/{fileName}` | `grocery-storefront` | Không |

Mọi URL ảnh (`url`, `imageUrl`, `images[]`) là đường dẫn **tương đối với gốc của API**.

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
  "images": [ { "id": 3, "url": "/api/images/0b0e3a52-1c1d-4e6f-8a9b-0123456789ab.jpg", "sortOrder": 0 } ],
  "createdAt": "2026-12-23T08:00:00Z", "updatedAt": "2026-12-23T08:00:00Z"
}
```

Có **hai** `version`: của sản phẩm (gửi khi sửa thông tin) và `stock.version` (gửi khi sửa tồn kho).
`images` đúng thứ tự hiển thị, ảnh đầu tiên là ảnh đại diện. Thêm / sắp / gỡ ảnh không đổi `version` nào.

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

Xoá hẳn cùng ảnh, kể cả còn tồn; tên, SKU, mã vạch dùng lại được.
Sản phẩm đã có trong đơn hàng (kể cả đơn đã huỷ) thì không xoá được, chỉ ẩn được.
Lỗi: `404 PRODUCT_NOT_FOUND` → `409 PRODUCT_IN_USE`.

### `POST /api/admin/products/{id}/images` → `201` + `Location`

`multipart/form-data`, một tệp ở phần `file`. JPEG, PNG hoặc WebP, tối đa **5MB**; mỗi sản phẩm tối đa **8 ảnh**. Loại
ảnh nhận theo nội dung, không theo tên tệp. Ảnh mới đứng cuối. Trả `{ "id": 3, "url": "/api/images/….jpg", "sortOrder": 0 }`.

Lỗi: `400 VALIDATION_FAILED` (thiếu `file`) · `404 PRODUCT_NOT_FOUND` · `413 PAYLOAD_TOO_LARGE` ·
`422 PRODUCT_IMAGE_INVALID` · `422 PRODUCT_IMAGE_LIMIT_REACHED` · `503 PRODUCT_IMAGE_STORE_UNAVAILABLE`.

- CMS nên kiểm dung lượng **trước khi gửi**: tệp lớn hơn khoảng 20MB có thể bị ngắt kết nối trước khi nhận được lỗi.
- Nhiều ảnh: gửi lần lượt từng tệp để giữ đúng thứ tự.
- Trước khi lưu, thông tin riêng tư trong tệp bị xoá (vị trí và thời gian chụp, tên máy, ghi chú, ảnh / video nối sau
  ảnh). Hình, màu và hướng xoay giữ nguyên; không đổi cỡ, không nén lại.
- Tệp hỏng cấu trúc (không chỉ sai loại) cũng trả `422 PRODUCT_IMAGE_INVALID`.

### `PUT /api/admin/products/{id}/images/order` → `204`

`{ "orderedIds": [5, 3, 4] }` — đúng **mọi** ảnh hiện có, mỗi id một lần; ảnh đầu tiên là ảnh đại diện.
Lỗi: `400` · `404 PRODUCT_NOT_FOUND` · `422 PRODUCT_IMAGE_ORDER_INVALID`.

### `DELETE /api/admin/products/{id}/images/{imageId}` → `204`

Gỡ ảnh đại diện thì ảnh kế tiếp thay thế. Lỗi: `404 PRODUCT_NOT_FOUND` · `404 PRODUCT_IMAGE_NOT_FOUND`.

## API công khai

Chỉ trả sản phẩm đang hiện thuộc danh mục khách thấy được. Không bao giờ trả `id`, `sku`, `barcode`, `visible`,
`version`, số tồn hay thời điểm tạo / cập nhật.

### `GET /api/categories/{slug}/products` → `200`

Phân trang như trên. Danh mục gốc gồm cả sản phẩm của các con đang hiện.

```json
{ "name": "Coca-Cola lon 330ml", "slug": "coca-cola-lon-330ml", "unit": "lon", "brand": "Coca-Cola",
  "price": 10000, "inStock": true, "imageUrl": "/api/images/0b0e3a52-1c1d-4e6f-8a9b-0123456789ab.jpg" }
```

`imageUrl` là ảnh đại diện, `null` khi sản phẩm chưa có ảnh (storefront tự hiện ảnh thay thế).

Lỗi: `404 CATEGORY_NOT_FOUND` (không tồn tại hoặc không hiển thị).

### `GET /api/products/{slug}` → `200`

```json
{
  "name": "Coca-Cola lon 330ml", "slug": "coca-cola-lon-330ml", "description": null, "unit": "lon",
  "brand": "Coca-Cola", "price": 10000, "inStock": true,
  "images": ["/api/images/0b0e3a52-1c1d-4e6f-8a9b-0123456789ab.jpg"],
  "category": { "name": "Nước ngọt", "slug": "nuoc-ngot", "parent": { "name": "Đồ uống", "slug": "do-uong" } }
}
```

`images` đúng thứ tự, `[]` khi chưa có ảnh. `category.parent` là `null` khi sản phẩm nằm ngay ở danh mục gốc. Lỗi: `404 PRODUCT_NOT_FOUND` cho cả ba trường
hợp không tồn tại, bị ẩn, danh mục không hiển thị (khách không phân biệt được).

### `GET /api/images/{fileName}` → `200` ảnh

`Cache-Control: public, max-age=31536000, immutable`: tệp không bao giờ bị ghi đè nên trình duyệt / CDN giữ được mãi.
Lỗi: `404 NOT_FOUND` · `503 PRODUCT_IMAGE_STORE_UNAVAILABLE`.

- Ảnh trả về giữ **nguyên cỡ đã tải lên, có thể tới 5MB**: storefront phải dùng `next/image` (hoặc tương đương) để thu nhỏ.
- Ai biết đúng tên tệp (UUID ngẫu nhiên) đều xem được, kể cả ảnh của sản phẩm đang ẩn.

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
| `PRODUCT_IN_USE` | 409 | Sản phẩm đã có trong đơn hàng nên không xoá được, hãy ẩn sản phẩm |
| `PRODUCT_IMAGE_NOT_FOUND` | 404 | Không tìm thấy ảnh |
| `PRODUCT_IMAGE_INVALID` | 422 | Tệp không phải ảnh JPEG, PNG hoặc WebP |
| `PRODUCT_IMAGE_LIMIT_REACHED` | 422 | Mỗi sản phẩm có tối đa {max} ảnh |
| `PRODUCT_IMAGE_ORDER_INVALID` | 422 | Danh sách sắp xếp không khớp với các ảnh hiện có |
| `PRODUCT_IMAGE_STORE_UNAVAILABLE` | 503 | Kho ảnh tạm thời không truy cập được, vui lòng thử lại sau |
| `PAYLOAD_TOO_LARGE` (mã chung) | 413 | Tệp tải lên quá lớn |
