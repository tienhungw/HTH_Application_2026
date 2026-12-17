-- Chuẩn hóa ID (IDS_REPORT.md): chỉ còn hai kiểu ID.
--   ID chuỗi VARCHAR(36): devices.id (dùng trong MQTT, Kafka, API nội bộ với running) và mọi cột chứa ID chuỗi
--     (người dùng, buổi chạy, admin). Giá trị giữ nguyên (UUID dạng chữ thường).
--   device_history, device_pairings vốn BIGSERIAL: không đổi.
-- Flyway chạy cả file trong một transaction.

-- 1. Gỡ khóa ngoại tới devices(id) (tạo lại y nguyên ở bước 3)
ALTER TABLE device_history DROP CONSTRAINT device_history_device_id_fkey;
ALTER TABLE device_pairings DROP CONSTRAINT device_pairings_device_id_fkey;

-- 2. ID chuỗi
ALTER TABLE devices ALTER COLUMN id TYPE VARCHAR(36) USING id::text;
ALTER TABLE devices ALTER COLUMN created_by TYPE VARCHAR(36) USING created_by::text;
ALTER TABLE devices ALTER COLUMN active_user_id TYPE VARCHAR(36) USING active_user_id::text;
ALTER TABLE devices ALTER COLUMN active_run_id TYPE VARCHAR(36) USING active_run_id::text;
ALTER TABLE devices ALTER COLUMN last_session_user_id TYPE VARCHAR(36) USING last_session_user_id::text;
ALTER TABLE device_history ALTER COLUMN device_id TYPE VARCHAR(36) USING device_id::text;
ALTER TABLE device_history ALTER COLUMN user_id TYPE VARCHAR(36) USING user_id::text;
ALTER TABLE device_history ALTER COLUMN performed_by TYPE VARCHAR(36) USING performed_by::text;
ALTER TABLE device_pairings ALTER COLUMN device_id TYPE VARCHAR(36) USING device_id::text;
ALTER TABLE device_pairings ALTER COLUMN user_id TYPE VARCHAR(36) USING user_id::text;

-- 3. Tạo lại khóa ngoại
ALTER TABLE device_history ADD CONSTRAINT device_history_device_id_fkey
    FOREIGN KEY (device_id) REFERENCES devices(id) ON DELETE CASCADE;
ALTER TABLE device_pairings ADD CONSTRAINT device_pairings_device_id_fkey
    FOREIGN KEY (device_id) REFERENCES devices(id) ON DELETE CASCADE;
