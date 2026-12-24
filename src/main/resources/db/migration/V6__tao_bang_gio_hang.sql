-- V6: giỏ hàng của khách vãng lai (tính năng 005). Giá và tình trạng hàng luôn đọc từ product / inventory.
-- Gắn giỏ vào tài khoản khách (007) bằng migration mới: thêm customer_id, cho token_hash được NULL.
CREATE TABLE cart (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    token_hash CHAR(64)    NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,

    CONSTRAINT uq_cart_token_hash UNIQUE (token_hash),
    CONSTRAINT ck_cart_token_hash_format CHECK (token_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT ck_cart_expires_at CHECK (expires_at > created_at)
);

-- Tìm giỏ quá hạn để dọn.
CREATE INDEX ix_cart_expires_at ON cart (expires_at);

CREATE TABLE cart_item (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    cart_id          BIGINT      NOT NULL,
    product_id       BIGINT      NOT NULL,
    quantity         INTEGER     NOT NULL,
    price_when_added BIGINT      NOT NULL,
    last_add_key     UUID        NULL,
    created_at       TIMESTAMPTZ NOT NULL,
    updated_at       TIMESTAMPTZ NOT NULL,

    CONSTRAINT fk_cart_item_cart FOREIGN KEY (cart_id) REFERENCES cart (id) ON DELETE CASCADE,
    -- CASCADE có chủ đích: giỏ của khách không được chặn việc xoá sản phẩm ở CMS.
    CONSTRAINT fk_cart_item_product FOREIGN KEY (product_id) REFERENCES product (id) ON DELETE CASCADE,
    CONSTRAINT uq_cart_item_product UNIQUE (cart_id, product_id),
    -- Chỉ là lưới an toàn; giới hạn nghiệp vụ mỗi món nằm ở ứng dụng để đổi được mà không cần migration.
    CONSTRAINT ck_cart_item_quantity CHECK (quantity BETWEEN 1 AND 1000000),
    CONSTRAINT ck_cart_item_price CHECK (price_when_added BETWEEN 1 AND 1000000000)
);

-- Thiếu index này thì mỗi lần xoá sản phẩm phải quét cả bảng.
CREATE INDEX ix_cart_item_product ON cart_item (product_id);

COMMENT ON TABLE cart IS 'Giỏ hàng của khách vãng lai';
COMMENT ON COLUMN cart.token_hash IS 'SHA-256 của mã giỏ; mã gốc chỉ có ở cookie của khách';
COMMENT ON COLUMN cart.expires_at IS 'Tính lại mỗi lần sửa giỏ; quá hạn thì coi như không có giỏ';
COMMENT ON COLUMN cart_item.price_when_added IS 'Giá lúc khách thêm / sửa, chỉ để báo giá đổi, không dùng tính tiền';
COMMENT ON COLUMN cart_item.last_add_key IS 'Khoá của lần thêm gần nhất, chống cộng hai lần khi gửi lại';
