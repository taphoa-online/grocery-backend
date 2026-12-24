-- V7: đơn hàng, thanh toán và lịch sử đơn (tính năng 006). Đơn không bao giờ bị xoá.
-- Tên, giá sản phẩm và địa chỉ được CHÉP vào đơn lúc đặt: sửa sản phẩm về sau không làm sai đơn cũ.
-- Gắn đơn vào tài khoản khách (007) bằng migration mới: thêm customer_id cho phép NULL.
CREATE TABLE orders (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code            VARCHAR(10)  NOT NULL,
    status          VARCHAR(20)  NOT NULL,
    recipient_name  VARCHAR(100) NOT NULL,
    phone           VARCHAR(10)  NOT NULL,
    address_line    VARCHAR(200) NOT NULL,
    ward            VARCHAR(100) NOT NULL,
    province        VARCHAR(100) NOT NULL,
    note            VARCHAR(500) NULL,
    subtotal        BIGINT       NOT NULL,
    discount_total  BIGINT       NOT NULL DEFAULT 0,
    shipping_fee    BIGINT       NOT NULL,
    grand_total     BIGINT       NOT NULL,
    payment_due_at  TIMESTAMPTZ  NULL,
    idempotency_key UUID         NOT NULL,
    search_text     TEXT         NOT NULL,
    version         BIGINT       NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ  NOT NULL,
    updated_at      TIMESTAMPTZ  NOT NULL,

    CONSTRAINT uq_orders_code UNIQUE (code),
    CONSTRAINT uq_orders_idempotency_key UNIQUE (idempotency_key),
    -- Bảng chữ không có 0, 1, I, L, O để khách đọc và gõ lại không nhầm.
    CONSTRAINT ck_orders_code_format CHECK (code ~ '^DH[2-9A-HJKMNP-Z]{8}$'),
    CONSTRAINT ck_orders_status CHECK (status IN ('PENDING', 'CONFIRMED', 'SHIPPING', 'COMPLETED', 'CANCELLED')),
    CONSTRAINT ck_orders_recipient_name_not_blank CHECK (btrim(recipient_name) <> ''),
    CONSTRAINT ck_orders_phone_format CHECK (phone ~ '^0[35789][0-9]{8}$'),
    CONSTRAINT ck_orders_address_not_blank
        CHECK (btrim(address_line) <> '' AND btrim(ward) <> '' AND btrim(province) <> ''),
    CONSTRAINT ck_orders_money
        CHECK (subtotal > 0 AND shipping_fee >= 0 AND discount_total BETWEEN 0 AND subtotal),
    CONSTRAINT ck_orders_grand_total CHECK (grand_total = subtotal - discount_total + shipping_fee)
);

-- Danh sách theo trạng thái, mới nhất trước.
CREATE INDEX ix_orders_status ON orders (status, id);
-- Đếm đơn đang chờ của một số điện thoại.
CREATE INDEX ix_orders_phone ON orders (phone);
CREATE INDEX ix_orders_created_at ON orders (created_at);
-- Tìm đơn chuyển khoản quá hạn để tự huỷ.
CREATE INDEX ix_orders_payment_due ON orders (payment_due_at) WHERE status = 'PENDING';

CREATE TABLE order_item (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id     BIGINT       NOT NULL,
    product_id   BIGINT       NOT NULL,
    product_name VARCHAR(200) NOT NULL,
    sku          VARCHAR(50)  NOT NULL,
    unit         VARCHAR(30)  NOT NULL,
    unit_price   BIGINT       NOT NULL,
    quantity     INTEGER      NOT NULL,
    line_total   BIGINT       NOT NULL,

    CONSTRAINT fk_order_item_order FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE RESTRICT,
    -- RESTRICT có chủ đích: sản phẩm đã có đơn thì chỉ được ẩn, không được xoá.
    CONSTRAINT fk_order_item_product FOREIGN KEY (product_id) REFERENCES product (id) ON DELETE RESTRICT,
    CONSTRAINT uq_order_item_product UNIQUE (order_id, product_id),
    CONSTRAINT ck_order_item_unit_price CHECK (unit_price BETWEEN 1 AND 1000000000),
    CONSTRAINT ck_order_item_quantity CHECK (quantity BETWEEN 1 AND 1000000),
    CONSTRAINT ck_order_item_line_total CHECK (line_total = unit_price * quantity)
);

-- Kiểm sản phẩm đã có đơn hay chưa khi xoá.
CREATE INDEX ix_order_item_product ON order_item (product_id);

CREATE TABLE payment (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id    BIGINT       NOT NULL,
    method      VARCHAR(20)  NOT NULL,
    status      VARCHAR(20)  NOT NULL,
    amount      BIGINT       NOT NULL,
    reference   VARCHAR(100) NULL,
    paid_at     TIMESTAMPTZ  NULL,
    refunded_at TIMESTAMPTZ  NULL,
    created_at  TIMESTAMPTZ  NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL,

    CONSTRAINT fk_payment_order FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE RESTRICT,
    CONSTRAINT ck_payment_method CHECK (method IN ('COD', 'BANK_TRANSFER')),
    CONSTRAINT ck_payment_status CHECK (status IN ('PENDING', 'SUCCEEDED', 'FAILED', 'REFUNDED')),
    CONSTRAINT ck_payment_amount CHECK (amount >= 0)
);

CREATE INDEX ix_payment_order ON payment (order_id);

CREATE TABLE order_status_history (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id       BIGINT       NOT NULL,
    event          VARCHAR(20)  NOT NULL,
    from_status    VARCHAR(20)  NULL,
    to_status      VARCHAR(20)  NOT NULL,
    payment_status VARCHAR(20)  NOT NULL,
    actor          VARCHAR(20)  NOT NULL,
    admin_id       BIGINT       NULL,
    reason         VARCHAR(500) NULL,
    created_at     TIMESTAMPTZ  NOT NULL,

    CONSTRAINT fk_order_history_order FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE RESTRICT,
    CONSTRAINT fk_order_history_admin FOREIGN KEY (admin_id) REFERENCES admin_account (id) ON DELETE RESTRICT,
    CONSTRAINT ck_order_history_event CHECK (event IN ('PLACED', 'CONFIRMED', 'PAYMENT_RECEIVED', 'SHIPPED',
                                                       'COMPLETED', 'CANCELLED', 'REFUNDED')),
    CONSTRAINT ck_order_history_actor CHECK (actor IN ('CUSTOMER', 'ADMIN', 'SYSTEM')),
    CONSTRAINT ck_order_history_admin CHECK ((actor = 'ADMIN') = (admin_id IS NOT NULL))
);

CREATE INDEX ix_order_history_order ON order_status_history (order_id, id);

COMMENT ON TABLE orders IS 'Đơn hàng; không bao giờ xoá';
COMMENT ON COLUMN orders.code IS 'Mã đơn ngẫu nhiên cho khách, cũng là nội dung chuyển khoản';
COMMENT ON COLUMN orders.payment_due_at IS 'Hạn chuyển khoản; NULL với COD';
COMMENT ON COLUMN orders.idempotency_key IS 'Khoá của một lần bấm đặt hàng, chống tạo hai đơn khi gửi lại';
COMMENT ON COLUMN orders.search_text IS 'Mã đơn + số điện thoại + tên bỏ dấu, chữ thường; ứng dụng tính khi ghi';
COMMENT ON TABLE order_item IS 'Món trong đơn; tên, SKU, đơn vị, giá chép lúc đặt';
COMMENT ON TABLE payment IS 'Lần thanh toán của đơn; 006 luôn có đúng một dòng mỗi đơn';
COMMENT ON TABLE order_status_history IS 'Lịch sử đơn; chỉ thêm, không sửa, không xoá';
