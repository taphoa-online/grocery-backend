-- V1: migration khởi tạo — chỉ xác nhận cơ chế Flyway hoạt động, chưa tạo bảng nghiệp vụ.
--
-- Quy ước migration của dự án:
--   * Tên file: V<số>__<mo_ta_khong_dau>.sql, số tăng dần (V1, V2, ...).
--   * Migration đã merge vào main là BẤT BIẾN: không sửa, không xoá, không đổi tên.
--     Flyway so checksum và từ chối khởi động nếu phát hiện file bị sửa.
--   * Cần thay đổi/hoàn tác: viết migration MỚI (chính sách "sửa tiến").
COMMENT ON SCHEMA public IS 'grocery-backend';
