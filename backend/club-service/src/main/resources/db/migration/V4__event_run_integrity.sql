-- Chống gian lận: buổi chạy bị gắn cờ VẪN được tính và xếp hạng, chỉ hiện cờ. Bị loại khi admin kết luận
-- CONFIRMED_CHEAT (mọi sự kiện) hoặc Leader/Collaborator DISQUALIFY (chỉ sự kiện đó); tiến độ được tính lại.
ALTER TABLE club_event_runs ADD COLUMN integrity_status  VARCHAR(20)  NOT NULL DEFAULT 'CLEAN';
ALTER TABLE club_event_runs ADD COLUMN integrity_reasons VARCHAR(200);
ALTER TABLE club_event_runs ADD COLUMN review_decision   VARCHAR(12);
ALTER TABLE club_event_runs ADD COLUMN reviewed_by       UUID;
ALTER TABLE club_event_runs ADD COLUMN reviewed_at       TIMESTAMPTZ;
ALTER TABLE club_event_runs ADD COLUMN review_note       VARCHAR(500);
ALTER TABLE club_event_runs ADD CONSTRAINT ck_event_runs_integrity
    CHECK (integrity_status IN ('CLEAN', 'SUSPECTED', 'CLEARED', 'CONFIRMED_CHEAT'));
ALTER TABLE club_event_runs ADD CONSTRAINT ck_event_runs_review
    CHECK ((review_decision IS NULL OR review_decision IN ('ACCEPT', 'DISQUALIFY'))
           AND (review_decision IS NULL) = (reviewed_at IS NULL));
-- Tra theo runId khi nhận run.integrity-flagged / run.integrity-reviewed
CREATE INDEX ix_event_runs_run ON club_event_runs (run_id);
-- Danh sách buổi bị gắn cờ của một sự kiện
CREATE INDEX ix_event_runs_flagged ON club_event_runs (event_id, started_at DESC)
    WHERE integrity_status = 'SUSPECTED' OR review_decision IS NOT NULL;
