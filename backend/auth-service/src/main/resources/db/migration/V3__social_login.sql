-- Đăng nhập / đăng ký bằng Google và Facebook.
-- Tài khoản tạo từ mạng xã hội chưa có mật khẩu và số điện thoại: hai cột cho phép NULL.
-- ck_accounts_phone_format vẫn đúng với NULL (CHECK trả UNKNOWN thì được chấp nhận);
-- ux_accounts_phone_alive là unique index nên nhiều dòng NULL không bị coi là trùng.
ALTER TABLE accounts ALTER COLUMN password_hash DROP NOT NULL;
ALTER TABLE accounts ALTER COLUMN phone_number DROP NOT NULL;

CREATE TABLE account_identities (
    id                UUID PRIMARY KEY,
    account_id        UUID         NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    provider          VARCHAR(20)  NOT NULL,
    provider_user_id  VARCHAR(255) NOT NULL,
    email             VARCHAR(255),
    linked_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT ck_identities_provider CHECK (provider IN ('GOOGLE', 'FACEBOOK')),
    -- Một tài khoản Google/Facebook chỉ gắn với một tài khoản
    CONSTRAINT ux_identities_provider_user UNIQUE (provider, provider_user_id),
    -- Mỗi tài khoản tối đa một liên kết cho mỗi nhà cung cấp
    CONSTRAINT ux_identities_account_provider UNIQUE (account_id, provider)
);

ALTER TABLE login_history DROP CONSTRAINT ck_login_history_method;
ALTER TABLE login_history ADD CONSTRAINT ck_login_history_method
    CHECK (method IN ('LOGIN', 'REGISTRATION_VERIFIED', 'PASSWORD_CHANGED', 'REFRESH_MIGRATED', 'GOOGLE', 'FACEBOOK'));
