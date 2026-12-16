-- Đổi định dạng mã thiết bị sang hth-<MAC> và bỏ mã ghép nối riêng (pairing key).
-- Dữ liệu hiện có chỉ là thiết bị thử với mã định dạng cũ, firmware mới không còn gửi mã này
-- nên phải đăng ký lại: xóa để ràng buộc mới áp dụng được.
DELETE FROM device_history;
DELETE FROM devices;

ALTER TABLE devices DROP COLUMN pairing_key_hash;

-- HMAC-SHA512 (HS512) của mã thiết bị đã chuẩn hóa, hex 128 ký tự; dùng để xác nhận khi người dùng ghép nối.
-- device_code vẫn giữ dạng gốc vì broker MQTT dùng nó làm username, client ID và topic
ALTER TABLE devices ADD COLUMN device_code_hash VARCHAR(128) NOT NULL;
ALTER TABLE devices ADD CONSTRAINT ux_devices_code_hash UNIQUE (device_code_hash);
ALTER TABLE devices ADD CONSTRAINT ck_devices_code_hash_format CHECK (device_code_hash ~ '^[0-9a-f]{128}$');

ALTER TABLE devices DROP CONSTRAINT ck_devices_code_format;
ALTER TABLE devices ADD CONSTRAINT ck_devices_code_format CHECK (device_code ~ '^hth-[0-9a-f]{12}$');
