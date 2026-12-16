-- Ngưỡng cảnh báo nhịp tim người dùng tự đặt (bpm). NULL = để hệ thống tự tính theo tuổi / bệnh tim (Running).
ALTER TABLE health_profiles ADD COLUMN hr_alert_threshold SMALLINT;
ALTER TABLE health_profiles ADD CONSTRAINT ck_health_hr_alert_threshold
    CHECK (hr_alert_threshold IS NULL OR hr_alert_threshold BETWEEN 100 AND 220);
