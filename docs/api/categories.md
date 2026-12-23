# API danh mục sản phẩm

Hợp đồng API của tính năng danh mục (002), dùng cho `grocery-cms` (quản trị) và `grocery-storefront`
(bán hàng). Sơ đồ dữ liệu: [docs/erd.md](../erd.md).

## Định dạng lỗi chung

Mọi lỗi trả `Content-Type: application/problem+json` theo RFC 9457, kèm các trường mở rộng:

```json
{
  "type": "about:blank",
  "title": "Conflict",
  "status": 409,
  "detail": "Tên danh mục đã tồn tại",
  "instance": "/api/admin/categories",
  "code": "CATEGORY_NAME_DUPLICATED",
  "traceId": "4f1c…",
  "timestamp": "2026-12-22T09:30:00Z",
  "errors": []
}
```

- `code`: mã ổn định để frontend rẽ nhánh. Không dựa vào `detail` vì câu chữ có thể đổi.
- `errors[]`: luôn có, chỉ có phần tử khi `400 VALIDATION_FAILED`; mỗi phần tử có `field`, `reason`, `params`, `message` (vd. `reason: INVALID_TYPE` khi `id` không phải số).
- `traceId`: gửi kèm khi báo lỗi để tra log.

---

## API quản trị danh mục (`/api/admin/categories`)

Dùng bởi `grocery-cms`. **Cần đăng nhập**: mọi request gửi `Authorization: Bearer <accessToken>` với
vai trò `ADMIN` — cách lấy và gia hạn token ở [auth.md](auth.md). Lỗi xác thực có thể gặp ở mọi endpoint
bên dưới (không lặp lại ở từng endpoint):

| Mã | HTTP | Khi nào |
|---|---|---|
| `AUTH_REQUIRED` | 401 | Không gửi token, token sai / giả mạo |
| `AUTH_TOKEN_EXPIRED` | 401 | Token quá 5 phút → gọi `/api/admin/auth/refresh` rồi gửi lại |
| `AUTH_FORBIDDEN` | 403 | Token hợp lệ nhưng không đủ vai trò |

- JSON UTF-8. Thời gian ISO-8601 UTC có `Z`. `id`, `parentId`, `version` là số nguyên.
- Mọi lỗi theo [định dạng lỗi chung](#định-dạng-lỗi-chung).
- Độ dài chuỗi tính theo đơn vị UTF-16 (emoji ngoài BMP tính 2), *sau khi* chuẩn hoá:
  - `name`: NFC, cắt khoảng trắng đầu cuối, gộp mọi khoảng trắng liên tiếp (kể cả xuống dòng) thành một dấu cách.
  - `description`: NFC, cắt khoảng trắng đầu cuối; **giữ nguyên** khoảng trắng và xuống dòng bên trong.

### Đối tượng `AdminCategory`

```json
{
  "id": 1,
  "parentId": null,
  "name": "Đồ uống",
  "slug": "do-uong",
  "description": "Nước ngọt, bia, sữa…",
  "visible": true,
  "sortOrder": 0,
  "version": 3,
  "createdAt": "2026-12-22T08:00:00Z",
  "updatedAt": "2026-12-22T09:30:00Z",
  "children": [ { "id": 7, "parentId": 1, "name": "Nước ngọt", "slug": "nuoc-ngot", "…": "…", "children": [] } ]
}
```

- `visible` là trạng thái **của chính nó**. Con có `visible: true` nhưng cha `visible: false` thì khách
  không thấy — CMS tự hiển thị gợi ý nếu cần.
- `children` của danh mục con luôn là `[]`. `description` có thể `null`.

### Endpoints

#### `GET /api/admin/categories` — cây toàn bộ

`200` → `AdminCategory[]`: danh mục gốc theo `sortOrder`, mỗi gốc chứa `children` theo `sortOrder`
(hoà thì theo `id`). Gồm cả danh mục ẩn. Không phân trang (tối đa 500).

#### `GET /api/admin/categories/{id}` — chi tiết

`200` → `AdminCategory` (danh mục gốc kèm `children`; danh mục con có `children: []` và `parentId` —
tên cha lấy từ cây quản trị).
`404 CATEGORY_NOT_FOUND`. `id` không phải số → `400 VALIDATION_FAILED` (`reason: INVALID_TYPE`).

#### `POST /api/admin/categories` — tạo

```json
{ "name": "Nước ngọt", "description": null, "parentId": 1 }
```

| Trường | Bắt buộc | Quy tắc |
|---|---|---|
| `name` | có | 1–100 ký tự sau chuẩn hoá |
| `description` | không | ≤ 500; rỗng → `null` |
| `parentId` | không | `null`/bỏ qua = danh mục gốc |

`201` + header `Location: /api/admin/categories/{id}` → `AdminCategory` (`visible: true`, `sortOrder`
cuối cấp, `version: 0`, slug tự sinh).

Lỗi: `400 VALIDATION_FAILED` · `409 CATEGORY_NAME_DUPLICATED` · `422 CATEGORY_PARENT_NOT_FOUND` ·
`422 CATEGORY_INVALID_PARENT` (cha là danh mục con) · `422 CATEGORY_LIMIT_REACHED`.

#### `PUT /api/admin/categories/{id}` — sửa / ẩn hiện / đổi cha

Gửi **đủ** các trường sửa được:

```json
{ "name": "Bánh kẹo & Snack", "description": null, "parentId": null, "visible": false, "version": 3 }
```

| Trường | Bắt buộc | Quy tắc |
|---|---|---|
| `name` | có | như khi tạo |
| `description` | không | `null` = xoá mô tả |
| `parentId` | không | `null` = danh mục gốc; khác cha hiện tại = chuyển cha (đứng cuối cấp mới) |
| `visible` | có | `true`/`false`; gửi trùng trạng thái hiện tại vẫn `200` |
| `version` | có | `version` đã đọc |

`200` → `AdminCategory` mới (`version` tăng). `slug` **không đổi**.

Lỗi: `400 VALIDATION_FAILED` · `404 CATEGORY_NOT_FOUND` · `409 CATEGORY_VERSION_CONFLICT` ·
`409 CATEGORY_NAME_DUPLICATED` · `422 CATEGORY_PARENT_NOT_FOUND` · `422 CATEGORY_INVALID_PARENT`
(chính nó / cha là con / danh mục đang có con chuyển thành con) · `422 CATEGORY_LIMIT_REACHED`
(cha mới đã đủ 50 con).

Thứ tự kiểm tra: tồn tại → version → cha → giới hạn → tên trùng (lỗi đầu tiên gặp được trả về).

#### `PUT /api/admin/categories/order` — sắp xếp một cấp

`order` là tài nguyên con "thứ tự của một cấp" (danh từ), thay toàn bộ bằng `PUT`. Hai lượt sắp xếp
đồng thời: lượt sau thắng.

```json
{ "parentId": null, "orderedIds": [3, 1, 2] }
```

- `parentId: null` = sắp các danh mục gốc; số = sắp các con của danh mục gốc đó.
- `orderedIds` phải chứa **đúng** mọi danh mục hiện có ở cấp đó, mỗi id một lần.

`204` (không body). Không đổi `version`/`updatedAt` của danh mục.

Lỗi: `400 VALIDATION_FAILED` (`orderedIds` thiếu) · `404 CATEGORY_NOT_FOUND` (`parentId` không tồn
tại) · `422 CATEGORY_ORDER_INVALID` (thiếu / thừa / lặp / id thuộc cấp khác / `parentId` là danh mục
con — danh mục con không có cấp con để sắp).
Từ chối thì không thay đổi gì.

#### `DELETE /api/admin/categories/{id}` — xoá hẳn

`204`. Lỗi: `404 CATEGORY_NOT_FOUND` · `409 CATEGORY_IN_USE` (còn danh mục con hoặc còn sản phẩm, kể cả sản phẩm ẩn).

### Mã lỗi mới

| `code` | HTTP | `detail` (tiếng Việt, có thể đổi câu chữ) |
|---|---|---|
| `CATEGORY_NOT_FOUND` | 404 | Không tìm thấy danh mục |
| `CATEGORY_PARENT_NOT_FOUND` | 422 | Không tìm thấy danh mục cha |
| `CATEGORY_INVALID_PARENT` | 422 | Danh mục cha không hợp lệ (chỉ cho phép tối đa 2 cấp) |
| `CATEGORY_NAME_DUPLICATED` | 409 | Tên danh mục đã tồn tại |
| `CATEGORY_VERSION_CONFLICT` | 409 | Dữ liệu đã bị người khác thay đổi, vui lòng tải lại |
| `CATEGORY_ORDER_INVALID` | 422 | Danh sách sắp xếp không khớp với các danh mục hiện có |
| `CATEGORY_IN_USE` | 409 | Danh mục đang được sử dụng, không thể xoá |
| `CATEGORY_LIMIT_REACHED` | 422 | Đã đạt số lượng danh mục tối đa ({max}) |

Tên mã là hợp đồng: không đổi tên, không xoá.

---

## API công khai danh mục (`/api/categories`)

Dùng bởi `grocery-storefront`. Không cần đăng nhập. Chỉ trả danh mục **hiển thị với khách**: chính nó
`visible` và (nếu là con) cha cũng `visible`. Không bao giờ trả `id`, `version`,
`visible`, `sortOrder`, `createdAt`, `updatedAt`.

Lỗi theo [định dạng lỗi chung](#định-dạng-lỗi-chung).

### `GET /api/categories` — cây danh mục đang hiển thị

`200`:

```json
[
  {
    "name": "Đồ uống",
    "slug": "do-uong",
    "description": "Nước ngọt, bia, sữa…",
    "children": [
      { "name": "Nước ngọt", "slug": "nuoc-ngot", "description": null, "children": [] }
    ]
  },
  { "name": "Gia vị", "slug": "gia-vi", "description": null, "children": [] }
]
```

Theo thứ tự quản trị viên đã sắp. Chưa có danh mục nào hiển thị → `[]`.

### `GET /api/categories/{slug}` — một danh mục

Danh mục gốc → `200`:
```json
{ "name": "Đồ uống", "slug": "do-uong", "description": "…", "parent": null,
  "children": [ { "name": "Nước ngọt", "slug": "nuoc-ngot", "description": null, "children": [] } ] }
```

Danh mục con → `200` (có `parent` để dựng breadcrumb):
```json
{ "name": "Nước ngọt", "slug": "nuoc-ngot", "description": null,
  "parent": { "name": "Đồ uống", "slug": "do-uong" }, "children": [] }
```

`404 CATEGORY_NOT_FOUND` khi slug không tồn tại **hoặc** danh mục không hiển thị với khách (cùng một
phản hồi — không tiết lộ danh mục bị ẩn).

Đường dẫn phẳng: danh mục con chỉ mở bằng slug của chính nó; slug không đổi khi đổi tên hay đổi cha.
