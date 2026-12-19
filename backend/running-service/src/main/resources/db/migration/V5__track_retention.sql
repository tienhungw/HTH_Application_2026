-- Prompt 10: lưu điểm GPS theo phương án lai. Trong lúc chạy Redis giữ đủ điểm (running:points:{runId}), bảng
-- run_track_points chỉ nhận điểm mốc; lúc kết thúc tính từ đủ điểm và lưu bản tóm tắt; điểm chi tiết bị xóa sau
-- app.running.track.retention.

-- Bộ đếm mỗi điểm telemetry xử lý (tăng trong cùng transaction cập nhật runs):
--   points_received: kiểm tra bộ đệm Redis đủ hay thiếu lúc kết thúc
--   points_with_gps, points_jump: mẫu số / tử số của luật FREQUENT_JUMPS khi chỉ còn điểm mốc
-- track_source: nguồn điểm đã dùng lúc kết thúc (FULL = đủ điểm, KEYFRAMES = chỉ điểm mốc trong database)
ALTER TABLE runs
    ADD COLUMN points_received INT NOT NULL DEFAULT 0,
    ADD COLUMN points_with_gps INT NOT NULL DEFAULT 0,
    ADD COLUMN points_jump     INT NOT NULL DEFAULT 0,
    ADD COLUMN track_source    VARCHAR(10),
    ADD CONSTRAINT ck_runs_points CHECK (points_received >= 0 AND points_with_gps >= 0 AND points_jump >= 0),
    ADD CONSTRAINT ck_runs_track_source CHECK (track_source IN ('FULL', 'KEYFRAMES'));

-- Buổi chạy đã có (kể cả đang chạy dở lúc triển khai): bảng đang giữ đủ điểm nên đếm thẳng từ bảng
UPDATE runs r
SET points_received = c.received,
    points_with_gps = c.with_gps,
    points_jump     = c.jumps
FROM (SELECT run_id,
             count(*)                                                              AS received,
             count(*) FILTER (WHERE latitude IS NOT NULL AND longitude IS NOT NULL) AS with_gps,
             count(*) FILTER (WHERE reject_reason = 'JUMP')                        AS jumps
      FROM run_track_points
      GROUP BY run_id) c
WHERE c.run_id = r.id;

UPDATE runs SET track_source = 'FULL' WHERE status IN ('FINISHED', 'DISCARDED');

-- Chuỗi nhịp tim rút gọn (biểu đồ sau khi điểm chi tiết bị xóa). samples = [[giây kể từ lúc bắt đầu, bpm], ...],
-- trung bình theo khoảng sample_interval_s. Khóa chính = khóa ngoại như run_ratings (không khóa ghép).
CREATE TABLE run_heart_rate_series (
    run_id            VARCHAR(36) PRIMARY KEY REFERENCES runs(id) ON DELETE CASCADE,
    sample_interval_s SMALLINT    NOT NULL,
    samples           JSONB       NOT NULL,
    source            VARCHAR(10) NOT NULL,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_hr_series_interval CHECK (sample_interval_s > 0),
    CONSTRAINT ck_hr_series_source CHECK (source IN ('FULL', 'KEYFRAMES')),
    CONSTRAINT ck_hr_series_samples CHECK (jsonb_typeof(samples) = 'array')
);
