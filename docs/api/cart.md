# API giỏ hàng

Hợp đồng API của giỏ hàng (005), dùng bởi `grocery-storefront`. Không cần đăng nhập. JSON UTF-8, thời gian ISO-8601 UTC, tiền
là số nguyên VND. Mọi lỗi theo [định dạng lỗi chung](categories.md#định-dạng-lỗi-chung). Sơ đồ dữ liệu: [docs/erd.md](../erd.md).

## Mã giỏ

```
Trình duyệt ──cookie HttpOnly──▶ máy chủ Next ──header X-Cart-Token──▶ backend ──SHA-256──▶ cart.token_hash
            ◀──Set-Cookie─────               ◀──header X-Cart-Token (chỉ khi tạo giỏ)──
```

| | |
|---|---|
| Tạo ở đâu | **Backend**, khi thêm món thành công mà request không có giỏ hợp lệ. 32 byte ngẫu nhiên, 43 ký tự |
| Lưu ở đâu | Trình duyệt: cookie do **Next** đặt. Backend chỉ lưu bản băm, không khôi phục lại được mã |
| Gửi thế nào | Header `X-Cart-Token`, hai chiều. Không nằm trong URL hay body; backend không đọc và không đặt cookie |
| Hết hạn | 30 ngày từ lần sửa giỏ gần nhất. `expiresAt` trong body cho Next biết để đặt cookie |

Cookie phía Next: `HttpOnly; Secure; SameSite=Lax; Path=/`, không có `Domain`, `Expires` = `expiresAt`, đặt lại sau **mỗi** lần sửa giỏ.

**CSRF chặn ở lớp Next**, vì chỉ lớp này dùng cookie. Backend chỉ tin header, mà trang lạ không gắn được header này nên không cần chống ở đó.
- Mọi thao tác sửa giỏ là Server Action: chỉ nhận `POST` và Next so `Origin` với `Host`. Không dùng Route Handler để sửa giỏ vì
  Route Handler không có bước kiểm này.
- Next bỏ qua bước so khi request thiếu `Origin`; `SameSite=Lax` lo phần đó (POST từ trang khác không kèm cookie).
- Chạy sau reverse proxy: proxy phải chuyển đúng `Host` / `X-Forwarded-Host`.

## `Cart`

```json
{
  "items": [
    { "slug": "coca-cola-lon-330ml", "name": "Coca-Cola lon 330ml", "unit": "lon",
      "imageUrl": "/api/images/0b0e3a52-1c1d-4e6f-8a9b-0123456789ab.jpg",
      "quantity": 2, "status": "AVAILABLE", "price": 12000, "previousPrice": 10000, "lineTotal": 24000 }
  ],
  "itemCount": 1, "totalQuantity": 2, "subtotal": 24000, "readyToCheckout": true,
  "expiresAt": "2027-01-23T08:00:00Z"
}
```

- `items` theo thứ tự thêm vào. Mọi thông tin sản phẩm là **hiện tại**, đọc từ database.
- `previousPrice`: giá lúc khách thêm hoặc sửa món gần nhất, chỉ có khi khác `price`, ngược lại `null`.
- `totalQuantity`: tổng `quantity` của **mọi** món, kể cả món chưa mua được. `itemCount` là số món (số dòng).
- `subtotal`: tổng `lineTotal` của các món `AVAILABLE`. Chưa gồm phí giao.
- `readyToCheckout`: giỏ có món và mọi món đều `AVAILABLE`. Chỉ để hiển thị; [đặt hàng](orders.md) kiểm lại.
- Giỏ rỗng hoặc không có giỏ: `items: []`, các số bằng 0, `readyToCheckout: false`; không có giỏ thì `expiresAt: null`.

| `status` | Khi nào | `price` | `lineTotal` |
|---|---|---|---|
| `AVAILABLE` | Đang bán, đủ hàng | có | có |
| `INSUFFICIENT_STOCK` | Còn hàng nhưng ít hơn `quantity` | có | `null` |
| `OUT_OF_STOCK` | Tồn bằng 0 | có | `null` |
| `UNAVAILABLE` | Sản phẩm hoặc danh mục đang ẩn. Không mở được trang sản phẩm; bán lại thì tự về trạng thái khác | `null` | `null` |

Sản phẩm bị **xoá hẳn** thì món biến mất khỏi giỏ.

## Endpoint

Cả bốn trả `200 Cart` sau thao tác, `Cache-Control: no-store`. Header `X-Cart-Token` thiếu, sai dạng, lạ hoặc hết hạn đều được coi
là **chưa có giỏ**, không phải lỗi.

### `GET /api/cart`

Chưa có giỏ → giỏ rỗng. Không tạo giỏ, không gia hạn.

### `POST /api/cart/items` — thêm vào giỏ

```json
{ "productSlug": "coca-cola-lon-330ml", "quantity": 1, "idempotencyKey": "5b0c0f5e-6d0f-4a52-9a53-0f7c1f0f8a11" }
```

| Trường | Bắt buộc | Quy tắc |
|---|---|---|
| `productSlug` | có | ≤ 120 ký tự, chỉ gồm `a-z`, `0-9`, `-` |
| `quantity` | có | Số nguyên 1–99. Cộng dồn vào số đang có |
| `idempotencyKey` | có | UUID cho **một lần** khách bấm "Thêm" |

- Chưa có giỏ → tạo giỏ, response kèm header `X-Cart-Token`. Có giỏ thì không có header này.
- `idempotencyKey`: sinh mới cho lần bấm mới, chỉ đổi sau khi nhận được kết quả. Quá giờ hoặc mất mạng thì gửi lại **đúng khoá cũ**: lần thêm đã
  ghi không bị cộng nữa. Backend nhớ khoá gần nhất của từng món.
- Trang sản phẩm có thể đang hiện giá cũ vài phút: so `price` của món vừa trả về với giá trên trang, khác thì báo khách.
- Lỗi, theo thứ tự kiểm: `400 VALIDATION_FAILED` → `404 PRODUCT_NOT_FOUND` → `422 CART_ITEM_LIMIT_REACHED` →
  `422 CART_QUANTITY_LIMIT_REACHED` → `422 CART_STOCK_INSUFFICIENT`. Có lỗi thì giỏ giữ nguyên và không tạo giỏ mới.

### `PUT /api/cart/items/{productSlug}` — đặt số lượng

`{ "quantity": 3 }` — số mới, không phải phần tăng thêm, nên gửi lại bao nhiêu lần cũng như nhau. Muốn bỏ món thì dùng `DELETE`.
Hai tab cùng sửa một món: lần gửi sau thắng; món khác không bị ảnh hưởng.

Lỗi: `400` → `404 CART_ITEM_NOT_FOUND` → `404 PRODUCT_NOT_FOUND` (đang ẩn) → `422 CART_STOCK_INSUFFICIENT`.

### `DELETE /api/cart/items/{productSlug}` — bỏ món

Món không có trong giỏ vẫn `200`.

## Mã lỗi

| `code` | HTTP | `detail` |
|---|---|---|
| `CART_ITEM_NOT_FOUND` | 404 | Món này không còn trong giỏ |
| `CART_ITEM_LIMIT_REACHED` | 422 | Giỏ hàng có tối đa {max} món |
| `CART_QUANTITY_LIMIT_REACHED` | 422 | Mỗi món mua tối đa {max} |
| `CART_STOCK_INSUFFICIENT` | 422 | Không đủ hàng |

`CART_STOCK_INSUFFICIENT` kèm số còn lại, theo đúng dạng `errors[]` của lỗi nhập liệu:

```json
"errors": [ { "field": "quantity", "reason": "MAX", "params": { "max": 3 }, "message": "Giá trị phải nhỏ hơn hoặc bằng 3" } ]
```

`max` là **tổng** số lượng món đó có thể có trong giỏ, không phải số còn thêm được: giỏ đang có 2, tồn 3, thêm 2 → `max: 3`.
`max: 0` = hết hàng. Các mã lỗi còn lại có `errors: []`.

## Lưu ý cho storefront (bước 11)

- `src/lib/api` hiện chỉ có `get`, không gửi hay đọc được header riêng: cần thêm `post`/`put`/`delete`, `X-Cart-Token`, và giữ `errors[]`.
- Không đưa giỏ vào `use cache`. Trang `ensureStatic` không đọc được cookie, nên số món trên đầu trang phải tải riêng từ trình duyệt.
- Server Action không được trả mã giỏ về cho component: mất tác dụng của `HttpOnly`.
