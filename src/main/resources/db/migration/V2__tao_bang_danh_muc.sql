-- V2: bảng danh mục sản phẩm (tính năng 002). Tối đa 2 cấp: danh mục gốc (parent_id NULL) và danh mục con.
--
-- Các quy tắc giới hạn (500 danh mục, 50 con mỗi gốc, không quá 2 cấp) được kiểm ở ứng dụng trong
-- khoá pg_advisory_xact_lock; các ràng buộc dưới đây là lưới an toàn khi code có lỗi.
-- Sơ đồ và giải thích: docs/erd.md.
CREATE TABLE category (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    parent_id   BIGINT       NULL,
    name        VARCHAR(100) NOT NULL,
    -- Khoá so trùng: tên đã chuẩn hoá NFC, gộp khoảng trắng, chữ thường. Rộng hơn name vì chuyển chữ
    -- thường có thể làm chuỗi dài ra (vd. 'İ' -> 'i̇').
    name_key    VARCHAR(255) NOT NULL,
    description VARCHAR(500) NULL,
    slug        VARCHAR(120) NOT NULL,
    visible     BOOLEAN      NOT NULL DEFAULT TRUE,
    sort_order  INTEGER      NOT NULL,
    version     BIGINT       NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ  NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL,

    CONSTRAINT fk_category_parent FOREIGN KEY (parent_id) REFERENCES category (id) ON DELETE RESTRICT,
    CONSTRAINT ck_category_not_self_parent CHECK (parent_id <> id),
    CONSTRAINT ck_category_name_length CHECK (char_length(name) BETWEEN 1 AND 100),
    CONSTRAINT ck_category_slug_format CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    CONSTRAINT ck_category_sort_order CHECK (sort_order >= 0),
    CONSTRAINT uq_category_name_key UNIQUE (name_key),
    CONSTRAINT uq_category_slug UNIQUE (slug)
);

-- Đọc theo cấp, lấy thứ tự lớn nhất trong cấp, đếm số con.
CREATE INDEX ix_category_parent_sort ON category (parent_id, sort_order, id);

COMMENT ON TABLE category IS 'Danh mục sản phẩm, tối đa 2 cấp';
COMMENT ON COLUMN category.slug IS 'Đường dẫn thân thiện, phẳng, không đổi khi đổi tên hay đổi cha';
COMMENT ON COLUMN category.sort_order IS 'Thứ tự trong cùng cấp (cùng parent_id)';
COMMENT ON COLUMN category.version IS 'Optimistic lock; sắp xếp không làm tăng';
