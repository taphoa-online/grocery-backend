-- Tính năng 004 (phần 2): ảnh sản phẩm. Bảng chỉ giữ tên tệp và thứ tự; nội dung nằm ở kho ảnh tương thích S3.
-- Ảnh đại diện = sort_order nhỏ nhất, hoà thì id nhỏ nhất.
CREATE TABLE product_image (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    product_id BIGINT      NOT NULL,
    file_name  VARCHAR(50) NOT NULL,
    size_bytes INTEGER     NOT NULL,
    sort_order INTEGER     NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_product_image_product FOREIGN KEY (product_id) REFERENCES product (id) ON DELETE CASCADE,
    CONSTRAINT uk_product_image_file_name UNIQUE (file_name),
    CONSTRAINT ck_product_image_size_bytes CHECK (size_bytes BETWEEN 1 AND 5242880),
    CONSTRAINT ck_product_image_sort_order CHECK (sort_order >= 0)
);

CREATE INDEX ix_product_image_product ON product_image (product_id, sort_order, id);
