-- Lịch sử đăng nhập: mỗi lần mở phiên mới (đăng nhập, xác thực đăng ký, đổi mật khẩu, chuyển token cũ sang phiên)
-- một dòng. Admin xem 20 lần gần nhất của một tài khoản. sid khớp claim "sid" của JWT.
CREATE TABLE login_history (
    id            BIGSERIAL PRIMARY KEY,
    account_id    UUID         NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    session_id    VARCHAR(36)  NOT NULL,
    method        VARCHAR(30)  NOT NULL,
    ip_address    VARCHAR(64),
    user_agent    VARCHAR(512),
    logged_in_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_login_history_method
        CHECK (method IN ('LOGIN', 'REGISTRATION_VERIFIED', 'PASSWORD_CHANGED', 'REFRESH_MIGRATED'))
);
CREATE INDEX ix_login_history_account_time ON login_history (account_id, logged_in_at DESC);
