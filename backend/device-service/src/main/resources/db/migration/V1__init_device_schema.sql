CREATE TABLE devices (
    id                 UUID PRIMARY KEY,
    device_code        VARCHAR(32)  NOT NULL,
    name               VARCHAR(100) NOT NULL,
    model              VARCHAR(50)  NOT NULL DEFAULT 'ESP32-MAX30102-NEO-M8N',
    firmware_version   VARCHAR(30),
    pairing_key_hash   VARCHAR(100) NOT NULL,      -- BCrypt; mã gốc chỉ trả về admin một lần
    lifecycle_status   VARCHAR(15)  NOT NULL DEFAULT 'AVAILABLE',
    owner_user_id      UUID,                       -- userId bên Auth/User, không FK vì khác database
    paired_at          TIMESTAMPTZ,
    connection_status  VARCHAR(10)  NOT NULL DEFAULT 'OFFLINE',
    last_seen_at       TIMESTAMPTZ,
    created_by         UUID         NOT NULL,      -- admin tạo thiết bị
    version            BIGINT       NOT NULL DEFAULT 0,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT ux_devices_code UNIQUE (device_code),
    CONSTRAINT ck_devices_code_format CHECK (device_code ~ '^[a-z0-9][a-z0-9-]{3,31}$'),
    CONSTRAINT ck_devices_name CHECK (length(btrim(name)) BETWEEN 2 AND 100),
    CONSTRAINT ck_devices_lifecycle CHECK (lifecycle_status IN ('AVAILABLE', 'PAIRED', 'DISABLED')),
    CONSTRAINT ck_devices_connection CHECK (connection_status IN ('ONLINE', 'OFFLINE')),
    -- Đang PAIRED khi và chỉ khi có chủ
    CONSTRAINT ck_devices_owner_matches_status CHECK ((lifecycle_status = 'PAIRED') = (owner_user_id IS NOT NULL)),
    CONSTRAINT ck_devices_owner_paired_at CHECK ((owner_user_id IS NULL) = (paired_at IS NULL))
);
-- Một người dùng chỉ gắn tối đa một thiết bị
CREATE UNIQUE INDEX ux_devices_one_per_owner ON devices (owner_user_id) WHERE owner_user_id IS NOT NULL;
CREATE INDEX ix_devices_status ON devices (lifecycle_status, connection_status);
CREATE INDEX ix_devices_created ON devices (created_at DESC);

CREATE TABLE device_history (
    id            BIGSERIAL PRIMARY KEY,
    device_id     UUID        NOT NULL REFERENCES devices(id) ON DELETE CASCADE,
    user_id       UUID,                    -- chủ thiết bị tại thời điểm xảy ra; NULL nếu thiết bị chưa ai nhận
    event_type    VARCHAR(15) NOT NULL,
    reason        VARCHAR(30) NOT NULL,
    note          VARCHAR(500),
    performed_by  UUID,                    -- người thao tác (user hoặc admin); NULL nếu hệ thống tự ghi
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT ck_history_event CHECK (event_type IN ('PAIRED', 'UNPAIRED', 'ONLINE', 'OFFLINE', 'DISABLED', 'ENABLED')),
    CONSTRAINT ck_history_reason CHECK (reason IN ('USER_REQUEST', 'ADMIN_REQUEST', 'ACCOUNT_DELETED',
        'MQTT_CONNECTED', 'LAST_WILL', 'HEARTBEAT_TIMEOUT', 'SERVICE_RESTART'))
);
CREATE INDEX ix_history_device_created ON device_history (device_id, created_at DESC);
CREATE INDEX ix_history_user_created   ON device_history (user_id, created_at DESC) WHERE user_id IS NOT NULL;

CREATE TABLE processed_events (
    event_id      VARCHAR(64) PRIMARY KEY,
    topic         VARCHAR(100) NOT NULL,
    processed_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
