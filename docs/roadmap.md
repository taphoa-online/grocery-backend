# Lộ trình — website bán tạp hoá online

Thứ tự làm các tính năng cho cả ba repo. Cập nhật file này khi một bước xong hoặc khi đổi thứ tự.

- `grocery-backend` (repo này): API Spring Boot, mã tính năng `001`, `002`, …
- `grocery-cms`: trang quản trị (React), đánh số tính năng riêng trong `specs/` của repo đó.
- `grocery-storefront`: trang bán hàng (Next.js).

Nguyên tắc thứ tự: backend làm trước, có hợp đồng API ở `docs/api/`; rồi mới tới giao diện dùng API đó.
Bảng dữ liệu dự kiến của từng tính năng nằm ở [`docs/erd.md`](erd.md).

## Đã xong

| Bước | Repo | Tính năng |
|---|---|---|
| 1 | backend | 001 Nền tảng: định dạng lỗi chung, traceId, health, Flyway, CI |
| 2 | backend | 002 Danh mục sản phẩm (2 cấp) |
| 3 | cms | Quản lý danh mục |
| 4 | backend | 003 Đăng nhập quản trị (JWT + refresh token xoay vòng) |
| 5 | cms | Đăng nhập, đăng xuất, đổi mật khẩu quản trị |
| 6 | backend | 004 Sản phẩm: thông tin, giá, tồn kho, ảnh (`docs/api/products.md`) |
| 7 | cms | Quản lý sản phẩm |
| 8 | storefront | Trang chủ, trang danh mục, trang chi tiết sản phẩm |
| 9 | backend | 005 Giỏ hàng của khách vãng lai (`docs/api/cart.md`) |
| 10 | backend | 006 Đặt hàng, thanh toán COD và chuyển khoản thủ công (`docs/api/orders.md`) |
| 11 | storefront | Giỏ hàng, đặt hàng, tra cứu đơn |
| 12 | cms | Quản lý đơn hàng, xác nhận thanh toán |

## Tiếp theo

| Bước | Repo | Tính năng | Ghi chú |
|---|---|---|---|
| 13 | backend | 007 Tài khoản khách hàng, sổ địa chỉ | |
| 14 | storefront | Đăng ký, đăng nhập, lịch sử đơn của khách | |

## Để sau

Chưa xếp thứ tự, chỉ ghi để không quên: khuyến mãi (D6 trong `erd.md`), cổng thanh toán VNPay/MoMo,
nhiều kho, tìm kiếm sản phẩm, triển khai lên máy chủ thật (nhớ lịch sao lưu database **và** kho ảnh, giới hạn số lần gọi theo IP trước
storefront).

## Trước khi mở bán

- Điền tài khoản nhận tiền (`ORDER_BANK_*`) và **quét thử mã VietQR bằng app ngân hàng thật**.
- Số điện thoại hoặc Zalo của cửa hàng để hiện ở storefront: hiện khách gặp sự cố khi đặt hoặc huỷ đơn chưa có cách liên hệ.
- Storefront chạy HTTPS và reverse proxy chuyển đúng tên miền (`README.md` của storefront), không thì khách không thêm được
  vào giỏ.
- Chủ cửa hàng xác nhận khu vực giao và mức phí: đang là một mức cho mọi nơi.
- Giới hạn số lần gọi theo IP ở reverse proxy: đơn ảo giữ hàng của khách thật.
- Có cách biết đơn mới (006 chưa gửi thông báo): đơn COD không ai xác nhận sẽ giữ hàng mãi. CMS có số đơn chờ ở thanh bên nhưng
  ngừng cập nhật khi rời máy quá 5 phút.
- Trang chính sách dữ liệu cá nhân; nhờ người am hiểu luật xác nhận nghĩa vụ của cửa hàng.
