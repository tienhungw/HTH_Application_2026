-- Lời mời chạy kèm tuyến đường (người mời chọn từ gợi ý tuyến): id tuyến của route-service, cự ly, đường đi
-- (Google encoded polyline). Tất cả tùy chọn: lời mời cũ không có tuyến vẫn hợp lệ.
ALTER TABLE run_invitations ADD COLUMN route_id VARCHAR(36);
ALTER TABLE run_invitations ADD COLUMN route_distance_m INTEGER;
ALTER TABLE run_invitations ADD COLUMN route_polyline TEXT;
ALTER TABLE run_invitations
    ADD CONSTRAINT ck_run_inv_route_distance CHECK (route_distance_m IS NULL OR route_distance_m BETWEEN 100 AND 100000);

-- Tin nhắn loại INVITE: hệ thống tự đặt vào đoạn chat khi một người mời người kia chạy.
-- route_snapshot chứa invitationId, giờ hẹn, cự ly, đường đi; content là lời nhắn (có thể rỗng).
ALTER TABLE messages DROP CONSTRAINT ck_messages_type;
ALTER TABLE messages ADD CONSTRAINT ck_messages_type CHECK (type IN ('TEXT', 'IMAGE', 'VOICE', 'ROUTE', 'INVITE'));
ALTER TABLE messages DROP CONSTRAINT ck_messages_shape;
ALTER TABLE messages ADD CONSTRAINT ck_messages_shape CHECK (
    (recalled_at IS NOT NULL AND content IS NULL AND media_url IS NULL AND route_snapshot IS NULL)
    OR (recalled_at IS NULL AND (
           (type = 'TEXT'  AND content IS NOT NULL AND length(btrim(content)) > 0 AND media_url IS NULL AND route_snapshot IS NULL)
        OR (type = 'IMAGE' AND media_url IS NOT NULL AND media_public_id IS NOT NULL AND route_snapshot IS NULL)
        OR (type = 'VOICE' AND media_url IS NOT NULL AND media_public_id IS NOT NULL AND media_duration_sec BETWEEN 1 AND 60 AND route_snapshot IS NULL)
        OR (type = 'ROUTE' AND route_run_id IS NOT NULL AND route_snapshot IS NOT NULL AND media_url IS NULL)
        OR (type = 'INVITE' AND route_snapshot IS NOT NULL AND media_url IS NULL)
    ))
);
