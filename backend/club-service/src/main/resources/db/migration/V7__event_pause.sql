-- Tạm dừng sự kiện đã đăng (Leader hoặc người tạo): trong lúc tạm dừng không tính buổi chạy, không cho tham gia mới.
-- NULL = đang chạy bình thường. Tiếp tục thì đặt lại NULL; giờ kết thúc giữ nguyên.
ALTER TABLE club_events ADD COLUMN paused_at TIMESTAMPTZ;
