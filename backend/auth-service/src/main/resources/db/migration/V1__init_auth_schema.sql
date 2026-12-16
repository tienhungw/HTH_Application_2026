CREATE TABLE accounts (
    id                   UUID PRIMARY KEY,
    email                VARCHAR(255) NOT NULL,
    phone_number         VARCHAR(15)  NOT NULL,
    password_hash        VARCHAR(100) NOT NULL,
    role                 VARCHAR(10)  NOT NULL DEFAULT 'USER',
    status               VARCHAR(25)  NOT NULL DEFAULT 'PENDING_VERIFICATION',
    email_verified_at    TIMESTAMPTZ,
    profile_completed    BOOLEAN      NOT NULL DEFAULT FALSE,
    failed_login_count   SMALLINT     NOT NULL DEFAULT 0,
    login_locked_until   TIMESTAMPTZ,
    password_changed_at  TIMESTAMPTZ,
    last_login_at        TIMESTAMPTZ,
    version              BIGINT       NOT NULL DEFAULT 0,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    deleted_at           TIMESTAMPTZ,

    CONSTRAINT ck_accounts_email_format  CHECK (email = lower(email) AND email ~ '^[^@\s]+@[^@\s]+\.[^@\s]+$'),
    CONSTRAINT ck_accounts_phone_format  CHECK (phone_number ~ '^\+84(3|5|7|8|9)[0-9]{8}$'),
    CONSTRAINT ck_accounts_role          CHECK (role IN ('USER', 'ADMIN')),
    CONSTRAINT ck_accounts_status        CHECK (status IN ('PENDING_VERIFICATION', 'ACTIVE', 'LOCKED', 'DELETED')),
    CONSTRAINT ck_accounts_failed_login  CHECK (failed_login_count >= 0),
    CONSTRAINT ck_accounts_active_needs_verified
        CHECK (status IN ('PENDING_VERIFICATION', 'DELETED') OR email_verified_at IS NOT NULL),
    CONSTRAINT ck_accounts_deleted_consistency
        CHECK ((status = 'DELETED') = (deleted_at IS NOT NULL))
);

-- Unique có điều kiện: tài khoản đã xóa không giữ chỗ email/sdt, người dùng có thể đăng ký lại
CREATE UNIQUE INDEX ux_accounts_email_alive ON accounts (email)        WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX ux_accounts_phone_alive ON accounts (phone_number) WHERE deleted_at IS NULL;
CREATE INDEX ix_accounts_status_created ON accounts (status, created_at);

CREATE TABLE account_status_logs (
    id            BIGSERIAL PRIMARY KEY,
    account_id    UUID        NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    from_status   VARCHAR(25) NOT NULL,
    to_status     VARCHAR(25) NOT NULL,
    reason        VARCHAR(500),
    performed_by  UUID        REFERENCES accounts(id) ON DELETE SET NULL,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_status_logs_changed CHECK (from_status <> to_status)
);
CREATE INDEX ix_status_logs_account_created ON account_status_logs (account_id, created_at DESC);

-- Chống xử lý trùng event Kafka
CREATE TABLE processed_events (
    event_id      VARCHAR(64) PRIMARY KEY,
    topic         VARCHAR(100) NOT NULL,
    processed_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
