# API đặt hàng

Hợp đồng API của đơn hàng (006), phần cho khách, dùng bởi `grocery-storefront`. Không cần đăng nhập. JSON UTF-8, thời gian
ISO-8601 UTC, tiền là số nguyên VND. Mọi lỗi theo [định dạng lỗi chung](categories.md#định-dạng-lỗi-chung), mọi response có
`Cache-Control: no-store`. Mã giỏ và header `X-Cart-Token`: [cart.md](cart.md#mã-giỏ). Sơ đồ dữ liệu và trạng thái đơn:
[docs/erd.md](../erd.md). Phần quản trị sẽ được bổ sung sau.

## Luồng

```
GET /api/checkout ──quoteId──▶ khách điền thông tin ──▶ POST /api/orders ──▶ trang đơn hàng
       ▲                                                      │
       └────────── 409 ORDER_QUOTE_CHANGED: xem số mới ───────┘
```

Giỏ hàng và trang thanh toán **không giữ hàng**. Hàng chỉ được trừ khi đặt thành công, hoàn lại khi đơn huỷ.

## `GET /api/checkout` + `X-Cart-Token` → `200`

```json
{
  "quoteId": "9f2c…", "items": [ { "slug": "…", "status": "AVAILABLE", "…": "như items của Cart" } ],
  "subtotal": 240000, "discountTotal": 0, "shippingFee": 20000, "grandTotal": 260000,
  "freeShippingFrom": 300000, "readyToCheckout": true, "paymentMethods": ["COD", "BANK_TRANSFER"]
}
```

- `quoteId`: dấu vân tay của món, số lượng, giá và phí. Gửi nguyên lại khi đặt hàng.
- Giỏ trống hoặc có món chưa mua được: `readyToCheckout: false`; `quoteId`, `shippingFee`, `grandTotal` là `null`.
- `freeShippingFrom`: mức tiền hàng được miễn phí giao, `null` = không có.
- `paymentMethods`: chỉ hiện các cách có trong danh sách. Cửa hàng chưa cấu hình tài khoản thì chỉ có `COD`.
- Không gia hạn giỏ.

## `POST /api/orders` + `X-Cart-Token` → `201 Order`

```json
{ "quoteId": "9f2c…", "idempotencyKey": "5b0c0f5e-6d0f-4a52-9a53-0f7c1f0f8a11", "paymentMethod": "COD",
  "recipientName": "Nguyễn Văn A", "phone": "0901234567", "addressLine": "12 Lê Lợi",
  "ward": "Phường Bến Thành", "province": "TP. Hồ Chí Minh", "note": null }
```

| Trường | Bắt buộc | Quy tắc |
|---|---|---|
| `quoteId` | có | Từ `GET /api/checkout` |
| `idempotencyKey` | có | UUID cho **một lần** khách bấm "Đặt hàng" |
| `paymentMethod` | có | `COD` hoặc `BANK_TRANSFER`. Giá trị khác → `400 MALFORMED_REQUEST` |
| `recipientName`, `ward`, `province` | có | ≤ 100 ký tự |
| `phone` | có | Số di động Việt Nam. Nhận `+84`, dấu cách, chấm, gạch; lưu dạng `0xxxxxxxxx` |
| `addressLine` | có | Số nhà, đường. ≤ 200 ký tự |
| `note` | không | ≤ 500 ký tự, được xuống dòng |

- Thành công thì giỏ trống, mã giỏ vẫn dùng tiếp được. `expiresAt` của giỏ không đổi.
- `idempotencyKey`: quá giờ hoặc mất mạng thì gửi lại **đúng khoá cũ**. Đơn đã tạo thì nhận `200` với đơn đó, không trừ hàng lần nữa.
  Khách sửa thông tin sau một lỗi thì sinh khoá mới.

| Lỗi, theo thứ tự kiểm | HTTP | Storefront làm gì |
|---|---|---|
| `VALIDATION_FAILED` | 400 | Báo theo ô |
| `ORDER_IDEMPOTENCY_CONFLICT` | 409 | Khoá đã dùng cho đơn có số điện thoại khác: sinh khoá mới |
| `ORDER_CART_EMPTY` | 422 | Về trang giỏ |
| `ORDER_CART_NOT_READY` | 409 | Có món vừa hết, thiếu hoặc ẩn: về trang giỏ, trạng thái từng món ở đó |
| `ORDER_QUOTE_CHANGED` | 409 | Tải lại `GET /api/checkout`, hiện số mới cho khách xác nhận. Giữ nguyên thông tin đã nhập |
| `ORDER_PAYMENT_METHOD_UNAVAILABLE` | 422 | Tải lại `GET /api/checkout` |
| `ORDER_OPEN_LIMIT_REACHED` | 422 | Số điện thoại đang có 3 đơn chờ xác nhận |

Có lỗi thì không có gì thay đổi: giỏ, tồn kho giữ nguyên.

## `Order`

```json
{
  "code": "DH7K2M9QXW", "status": "PENDING", "paymentMethod": "BANK_TRANSFER", "paymentStatus": "PENDING", "canCancel": true,
  "recipientName": "…", "phone": "0901234567", "addressLine": "…", "ward": "…", "province": "…", "note": null,
  "items": [ { "slug": "coca-cola-lon-330ml", "name": "…", "unit": "lon", "imageUrl": "/api/images/….jpg",
               "unitPrice": 12000, "quantity": 2, "lineTotal": 24000 } ],
  "subtotal": 240000, "discountTotal": 0, "shippingFee": 20000, "grandTotal": 260000,
  "bankTransfer": { "bankName": "ACB", "accountNumber": "…", "accountName": "…", "amount": 260000,
                    "content": "DH7K2M9QXW", "qrPayload": "000201…", "dueAt": "2026-12-26T08:00:00Z" },
  "history": [ { "event": "PLACED", "at": "2026-12-25T08:00:00Z" } ],
  "createdAt": "2026-12-25T08:00:00Z"
}
```

- `status`: `PENDING` chờ xác nhận · `CONFIRMED` đã xác nhận · `SHIPPING` đang giao · `COMPLETED` hoàn thành · `CANCELLED` đã huỷ.
- `paymentStatus`: `PENDING` chưa trả · `SUCCEEDED` đã nhận tiền · `FAILED` đơn huỷ khi chưa nhận tiền · `REFUNDED` đã hoàn tiền.
  `CANCELLED` + `SUCCEEDED` = cửa hàng đang giữ tiền và sẽ hoàn lại.
- `items`: tên, đơn vị, giá là của **lúc đặt**. `slug` và `imageUrl` là hiện tại; `slug: null` khi sản phẩm không còn bán (không tạo
  liên kết), `imageUrl: null` khi không có ảnh.
- `bankTransfer` chỉ có khi còn chờ chuyển khoản, ngược lại `null`. `qrPayload` là chuỗi VietQR: storefront tự vẽ thành hình QR, không gửi
  cho dịch vụ ngoài. Vẫn phải hiện số tài khoản, số tiền và nội dung bằng chữ cho khách không quét được. Sau `dueAt` đơn tự huỷ
  trong vòng khoảng 5 phút.
- `history.event`: `PLACED`, `CONFIRMED`, `PAYMENT_RECEIVED`, `SHIPPED`, `COMPLETED`, `CANCELLED`, `REFUNDED`.

## `POST /api/orders/{code}/lookup` `{ "phone": "…" }` → `200 Order`

Tra cứu đơn. Dùng `POST` để số điện thoại không nằm trong URL và log. `code` không phân biệt hoa thường.
Sai mã hoặc sai số điện thoại đều là `404 ORDER_NOT_FOUND`.

## `POST /api/orders/{code}/cancel` `{ "phone": "…" }` → `200 Order`

Chỉ huỷ được khi `canCancel: true`. Huỷ lại đơn đã huỷ vẫn `200`.
Lỗi: `400` → `404 ORDER_NOT_FOUND` → `409 ORDER_CANNOT_CANCEL` (cửa hàng đã xử lý đơn).

## Mã lỗi

| `code` | HTTP | `detail` |
|---|---|---|
| `ORDER_NOT_FOUND` | 404 | Không tìm thấy đơn hàng |
| `ORDER_IDEMPOTENCY_CONFLICT` | 409 | Yêu cầu đặt hàng không hợp lệ, vui lòng thử lại |
| `ORDER_CART_EMPTY` | 422 | Giỏ hàng đang trống |
| `ORDER_CART_NOT_READY` | 409 | Có món vừa hết hàng hoặc ngừng bán, vui lòng xem lại giỏ hàng |
| `ORDER_QUOTE_CHANGED` | 409 | Giá hoặc giỏ hàng vừa thay đổi, vui lòng xem lại trước khi đặt |
| `ORDER_PAYMENT_METHOD_UNAVAILABLE` | 422 | Cách thanh toán này hiện không dùng được |
| `ORDER_OPEN_LIMIT_REACHED` | 422 | Số điện thoại này đang có {max} đơn chờ xác nhận, vui lòng chờ cửa hàng xử lý |
| `ORDER_CANNOT_CANCEL` | 409 | Đơn đã được xử lý nên không tự huỷ được, vui lòng liên hệ cửa hàng |

## Lưu ý cho storefront (bước 11)

- Đặt và huỷ đơn là Server Action, như sửa giỏ: đó là chỗ chặn CSRF.
- Không ghi tên, số điện thoại, địa chỉ vào log, URL hay công cụ thống kê.
- Sau khi đặt, trang đơn hàng cần cả mã và số điện thoại để tải lại: giữ ở cookie `HttpOnly` ngắn hạn, đừng đưa số điện thoại lên URL.
