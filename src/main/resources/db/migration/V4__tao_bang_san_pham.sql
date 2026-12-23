-- V4: bảng sản phẩm và tồn kho (tính năng 004). Mỗi quy cách là một sản phẩm riêng, thuộc đúng một danh mục.
--
-- Trùng tên / SKU / mã vạch / slug được kiểm ở ứng dụng trong khoá pg_advisory_xact_lock để trả đúng mã lỗi;
-- các ràng buộc dưới đây là lưới an toàn khi code có lỗi. Sơ đồ và giải thích: docs/erd.md.
CREATE TABLE product (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    category_id BIGINT        NOT NULL,
    name        VARCHAR(200)  NOT NULL,
    -- Rộng hơn name vì chuyển chữ thường có thể làm chuỗi dài ra (như category.name_key).
    name_key    VARCHAR(500)  NOT NULL,
    slug        VARCHAR(120)  NOT NULL,
    description VARCHAR(5000) NULL,
    unit        VARCHAR(30)   NOT NULL,
    brand       VARCHAR(100)  NULL,
    sku         VARCHAR(50)   NOT NULL,
    barcode     VARCHAR(14)   NULL,
    price       BIGINT        NOT NULL,
    visible     BOOLEAN       NOT NULL DEFAULT TRUE,
    search_text TEXT          NOT NULL,
    version     BIGINT        NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ   NOT NULL,
    updated_at  TIMESTAMPTZ   NOT NULL,

    CONSTRAINT fk_product_category FOREIGN KEY (category_id) REFERENCES category (id) ON DELETE RESTRICT,
    CONSTRAINT ck_product_name_length CHECK (char_length(name) BETWEEN 1 AND 200),
    CONSTRAINT ck_product_slug_format CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    CONSTRAINT ck_product_unit_not_blank CHECK (btrim(unit) <> ''),
    CONSTRAINT ck_product_sku_format CHECK (sku ~ '^[A-Z0-9._-]+$'),
    CONSTRAINT ck_product_barcode_format CHECK (barcode ~ '^[0-9]{8,14}$'),
    CONSTRAINT ck_product_price CHECK (price BETWEEN 1 AND 1000000000),
    CONSTRAINT uq_product_name_key UNIQUE (name_key),
    CONSTRAINT uq_product_slug UNIQUE (slug),
    CONSTRAINT uq_product_sku UNIQUE (sku),
    CONSTRAINT uq_product_barcode UNIQUE (barcode)
);

-- Danh sách theo danh mục, mới nhất trước; đếm sản phẩm khi xoá danh mục.
CREATE INDEX ix_product_category ON product (category_id, id);

-- Số cho SKU tự sinh (SP000001…). Có thể nhảy số khi giao dịch bị huỷ.
CREATE SEQUENCE product_sku_seq;

CREATE TABLE inventory (
    product_id BIGINT      PRIMARY KEY,
    quantity   INTEGER     NOT NULL DEFAULT 0,
    version    BIGINT      NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL,

    -- CASCADE có chủ đích: tồn kho không có ý nghĩa khi sản phẩm đã xoá.
    CONSTRAINT fk_inventory_product FOREIGN KEY (product_id) REFERENCES product (id) ON DELETE CASCADE,
    CONSTRAINT ck_inventory_quantity CHECK (quantity BETWEEN 0 AND 1000000)
);

COMMENT ON TABLE product IS 'Sản phẩm; mỗi quy cách là một dòng';
COMMENT ON COLUMN product.slug IS 'Đường dẫn thân thiện, không đổi khi đổi tên hay chuyển danh mục';
COMMENT ON COLUMN product.sku IS 'Mã nội bộ, lưu chữ hoa';
COMMENT ON COLUMN product.price IS 'Giá bán, đơn vị đồng (VND)';
COMMENT ON COLUMN product.search_text IS 'Tên bỏ dấu + SKU + mã vạch, chữ thường; ứng dụng tính khi ghi';
COMMENT ON TABLE inventory IS 'Tồn kho (một kho), quan hệ 1-1 với product';
COMMENT ON COLUMN inventory.version IS 'Optimistic lock riêng, độc lập với product.version';
