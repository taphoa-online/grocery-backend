-- V3: tài khoản quản trị, phiên đăng nhập, refresh token, bộ đếm đăng nhập sai (tính năng 003).
--
-- Access token (JWT) KHÔNG lưu ở DB: chỉ kiểm chữ ký + hạn. Refresh token chỉ lưu SHA-256, thẻ gốc nằm
-- trong cookie HttpOnly. Quy tắc gia hạn / tạm khoá nằm ở hàm pure (com.grocery.auth.domain); ràng buộc
-- dưới đây là lưới an toàn. Sơ đồ và giải thích: docs/erd.md.

CREATE TABLE admin_account (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- Đã chuẩn hoá: bỏ khoảng trắng hai đầu, chữ thường.
    email               VARCHAR(254) NOT NULL,
    display_name        VARCHAR(100) NOT NULL,
    -- Chuỗi băm có tiền tố thuật toán, vd. {argon2id-owasp}$argon2id$v=19$...
    password_hash       VARCHAR(255) NOT NULL,
    role                VARCHAR(20)  NOT NULL,
    status              VARCHAR(20)  NOT NULL,
    password_changed_at TIMESTAMPTZ  NOT NULL,
    last_login_at       TIMESTAMPTZ  NULL,
    created_at          TIMESTAMPTZ  NOT NULL,
    updated_at          TIMESTAMPTZ  NOT NULL,

    CONSTRAINT uq_admin_account_email UNIQUE (email),
    CONSTRAINT ck_admin_account_display_name CHECK (length(trim(display_name)) > 0),
    CONSTRAINT ck_admin_account_role CHECK (role IN ('ADMIN')),
    CONSTRAINT ck_admin_account_status CHECK (status IN ('ACTIVE', 'DISABLED'))
);

-- Một lần đăng nhập = một phiên; gom các refresh token sinh ra khi gia hạn.
CREATE TABLE admin_auth_session (
    -- Là claim "sid" của JWT. UUID để không đoán được số phiên.
    id                UUID        PRIMARY KEY,
    account_id        BIGINT      NOT NULL,
    created_at        TIMESTAMPTZ NOT NULL,
    -- Lúc đăng nhập / gia hạn gần nhất: đo thời gian không thao tác.
    last_refreshed_at TIMESTAMPTZ NOT NULL,
    -- Hạn tuyệt đối (created_at + 12 giờ).
    expires_at        TIMESTAMPTZ NOT NULL,
    revoked_at        TIMESTAMPTZ NULL,
    revoke_reason     VARCHAR(20) NULL,

    -- Xoá tài khoản thì phiên đi theo (phiên không có ý nghĩa khi không còn tài khoản).
    CONSTRAINT fk_admin_auth_session_account FOREIGN KEY (account_id)
        REFERENCES admin_account (id) ON DELETE CASCADE,
    CONSTRAINT ck_admin_auth_session_expires CHECK (expires_at > created_at),
    CONSTRAINT ck_admin_auth_session_revoke_reason
        CHECK (revoke_reason IN ('LOGOUT', 'PASSWORD_CHANGED', 'REUSE_DETECTED')),
    CONSTRAINT ck_admin_auth_session_revoked_pair CHECK ((revoked_at IS NULL) = (revoke_reason IS NULL))
);

-- Thu hồi mọi phiên của một tài khoản (đổi mật khẩu).
CREATE INDEX ix_admin_auth_session_account ON admin_auth_session (account_id);
-- Job dọn phiên cũ.
CREATE INDEX ix_admin_auth_session_expires ON admin_auth_session (expires_at);

CREATE TABLE admin_refresh_token (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    session_id UUID        NOT NULL,
    -- SHA-256 hex của thẻ gốc.
    token_hash CHAR(64)    NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    -- Đã dùng để gia hạn lúc nào; NULL = thẻ hiện hành của phiên.
    rotated_at TIMESTAMPTZ NULL,

    -- Xoá phiên (job dọn) thì xoá luôn các thẻ của phiên.
    CONSTRAINT fk_admin_refresh_token_session FOREIGN KEY (session_id)
        REFERENCES admin_auth_session (id) ON DELETE CASCADE,
    CONSTRAINT uq_admin_refresh_token_hash UNIQUE (token_hash)
);

-- Mỗi phiên tối đa một thẻ chưa xoay: hai lần gia hạn song song không thể cùng phát thẻ mới.
CREATE UNIQUE INDEX uq_admin_refresh_token_current ON admin_refresh_token (session_id) WHERE rotated_at IS NULL;

-- Bộ đếm đăng nhập sai theo email đã chuẩn hoá, KỂ CẢ email không có tài khoản (không lộ email nào tồn tại).
CREATE TABLE admin_login_attempt (
    email          VARCHAR(254) PRIMARY KEY,
    failed_count   INTEGER      NOT NULL,
    locked_until   TIMESTAMPTZ  NULL,
    last_failed_at TIMESTAMPTZ  NOT NULL,

    CONSTRAINT ck_admin_login_attempt_failed_count CHECK (failed_count >= 0)
);

-- Job dọn lượt sai cũ.
CREATE INDEX ix_admin_login_attempt_last_failed ON admin_login_attempt (last_failed_at);

COMMENT ON TABLE admin_account IS 'Tài khoản quản trị dùng grocery-cms';
COMMENT ON TABLE admin_auth_session IS 'Phiên đăng nhập quản trị (họ refresh token); id là claim sid';
COMMENT ON TABLE admin_refresh_token IS 'Refresh token xoay vòng; chỉ lưu SHA-256';
COMMENT ON TABLE admin_login_attempt IS 'Đếm đăng nhập sai liên tiếp theo email để tạm khoá';
