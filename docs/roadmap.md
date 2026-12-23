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

## Tiếp theo

| Bước | Repo | Tính năng | Ghi chú |
|---|---|---|---|
| 6 | backend | **004 Sản phẩm**: sản phẩm, ảnh, tồn kho | Đang làm. Phần 1 (thông tin, giá, tồn kho) đã code, chờ merge — hợp đồng ở `docs/api/products.md`. Phần 2: ảnh, lưu ở kho tương thích S3 (Silo) |
| 7 | cms | Quản lý sản phẩm | Dùng API 004 |
| 8 | storefront | Trang chủ, trang danh mục, trang chi tiết sản phẩm | Chỉ cần API công khai của 002 + 004 |
| 9 | backend | 005 Giỏ hàng | |
| 10 | backend | 006 Đặt hàng và thanh toán (COD + chuyển khoản thủ công) | Khách vãng lai đặt được (quyết định D1 trong `erd.md`) |
| 11 | storefront | Giỏ hàng, đặt hàng | |
| 12 | cms | Quản lý đơn hàng, xác nhận thanh toán | |
| 13 | backend | 007 Tài khoản khách hàng, sổ địa chỉ | |
| 14 | storefront | Đăng ký, đăng nhập, lịch sử đơn của khách | |

## Để sau

Chưa xếp thứ tự, chỉ ghi để không quên: khuyến mãi (D6 trong `erd.md`), cổng thanh toán VNPay/MoMo,
nhiều kho, tìm kiếm sản phẩm, triển khai lên máy chủ thật.
