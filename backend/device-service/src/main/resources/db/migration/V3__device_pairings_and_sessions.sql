-- Một thiết bị ghép với tối đa app.device.max-pairings-per-device tài khoản (mặc định 3); mỗi tài khoản vẫn chỉ
-- một thiết bị. Mỗi lần ghép một dòng; gỡ ghép thì đặt unpaired_at (giữ lại để tra cứu), không xóa.
CREATE TABLE device_pairings (
    id               BIGSERIAL PRIMARY KEY,
    device_id        UUID         NOT NULL REFERENCES devices(id) ON DELETE CASCADE,
    user_id          UUID         NOT NULL,      -- userId bên Auth/User, không FK vì khác database
    paired_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    unpaired_at      TIMESTAMPTZ,
    unpaired_reason  VARCHAR(30),

    CONSTRAINT ck_pairings_unpaired CHECK ((unpaired_at IS NULL) = (unpaired_reason IS NULL)),
    CONSTRAINT ck_pairings_reason CHECK (unpaired_reason IS NULL
        OR unpaired_reason IN ('USER_REQUEST', 'ADMIN_REQUEST', 'ACCOUNT_DELETED', 'DEVICE_DISABLED'))
);
-- Một ghép đang hoạt động cho mỗi (thiết bị, người)
CREATE UNIQUE INDEX ux_pairings_active_device_user ON device_pairings (device_id, user_id) WHERE unpaired_at IS NULL;
-- Mỗi người chỉ một thiết bị đang ghép (thay ux_devices_one_per_owner)
CREATE UNIQUE INDEX ux_pairings_active_user ON device_pairings (user_id) WHERE unpaired_at IS NULL;
CREATE INDEX ix_pairings_device_active ON device_pairings (device_id, paired_at) WHERE unpaired_at IS NULL;

-- Chuyển chủ hiện tại sang bảng mới
INSERT INTO device_pairings (device_id, user_id, paired_at)
SELECT id, owner_user_id, COALESCE(paired_at, now()) FROM devices WHERE owner_user_id IS NOT NULL;

-- Đã chuyển hết chỗ dùng sang device_pairings: bỏ cột chủ cũ (giữ thì hai nguồn dữ liệu dễ lệch nhau)
DROP INDEX ux_devices_one_per_owner;
ALTER TABLE devices DROP CONSTRAINT ck_devices_owner_matches_status;
ALTER TABLE devices DROP CONSTRAINT ck_devices_owner_paired_at;
ALTER TABLE devices DROP COLUMN owner_user_id;
ALTER TABLE devices DROP COLUMN paired_at;

-- Phiên sử dụng: tối đa một người đang dùng thiết bị (giữ cho một buổi chạy). Bản tin cảm biến thuộc về người này.
ALTER TABLE devices ADD COLUMN active_user_id      UUID;
ALTER TABLE devices ADD COLUMN active_run_id       UUID;
ALTER TABLE devices ADD COLUMN session_started_at  TIMESTAMPTZ;
-- Người dùng phiên gần nhất và lúc kết thúc: còn xem được số đo trong app.device.latest-grace
ALTER TABLE devices ADD COLUMN last_session_user_id  UUID;
ALTER TABLE devices ADD COLUMN last_session_ended_at TIMESTAMPTZ;
ALTER TABLE devices ADD CONSTRAINT ck_devices_session CHECK (
    (active_user_id IS NULL) = (active_run_id IS NULL)
    AND (active_user_id IS NULL) = (session_started_at IS NULL));
CREATE INDEX ix_devices_active_session ON devices (session_started_at) WHERE active_user_id IS NOT NULL;

-- Lịch sử: thêm sự kiện ghép bị từ chối do đủ tài khoản, bắt đầu/kết thúc phiên sử dụng, vị trí bất thường
ALTER TABLE device_history ALTER COLUMN event_type TYPE VARCHAR(30);
ALTER TABLE device_history DROP CONSTRAINT ck_history_event;
ALTER TABLE device_history ADD CONSTRAINT ck_history_event CHECK (event_type IN ('PAIRED', 'UNPAIRED', 'ONLINE',
    'OFFLINE', 'DISABLED', 'ENABLED', 'PAIRING_REJECTED_LIMIT', 'SESSION_STARTED', 'SESSION_ENDED',
    'LOCATION_ANOMALY'));
ALTER TABLE device_history DROP CONSTRAINT ck_history_reason;
ALTER TABLE device_history ADD CONSTRAINT ck_history_reason CHECK (reason IN ('USER_REQUEST', 'ADMIN_REQUEST',
    'ACCOUNT_DELETED', 'MQTT_CONNECTED', 'LAST_WILL', 'HEARTBEAT_TIMEOUT', 'SERVICE_RESTART', 'PAIRING_LIMIT',
    'DEVICE_DISABLED', 'RUN_STARTED', 'RUN_ENDED', 'SESSION_IDLE_TIMEOUT', 'IMPOSSIBLE_TRAVEL'));
