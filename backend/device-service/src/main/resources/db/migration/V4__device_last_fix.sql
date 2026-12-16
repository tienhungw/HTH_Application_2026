-- Vị trí GPS hợp lệ gần nhất của thiết bị cho luật IMPOSSIBLE_TRAVEL. Bản chính ở Redis (device:last-fix:{id}),
-- database chỉ ghi tối đa mỗi app.device.integrity.last-fix-persist-interval và đọc lại khi Redis mất dữ liệu.
ALTER TABLE devices ADD COLUMN last_fix_lat DOUBLE PRECISION;
ALTER TABLE devices ADD COLUMN last_fix_lng DOUBLE PRECISION;
ALTER TABLE devices ADD COLUMN last_fix_at  TIMESTAMPTZ;
ALTER TABLE devices ADD CONSTRAINT ck_devices_last_fix CHECK (
    (last_fix_lat IS NULL) = (last_fix_lng IS NULL) AND (last_fix_lat IS NULL) = (last_fix_at IS NULL));
