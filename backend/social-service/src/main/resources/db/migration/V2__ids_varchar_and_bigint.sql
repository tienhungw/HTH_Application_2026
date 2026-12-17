-- Chuẩn hóa ID (IDS_REPORT.md): chỉ còn hai kiểu ID.
--   ID chuỗi VARCHAR(36), giá trị giữ nguyên (UUID dạng chữ thường): social_users.user_id, conversations.id,
--     messages.id, sos_alerts.id (= sosId của running-service, app gọi /sos/alerts/{sosId}/resolve) và mọi cột chứa ID
--     người dùng, buổi chạy, tin nhắn (client_message_id do app sinh).
--   ID số BIGINT identity, đánh số dữ liệu cũ theo (created_at, id cũ):
--     friendships, push_tokens (không lộ ra API);
--     run_invitations, notifications, articles, reports (app/admin dùng id: JSON đổi từ chuỗi sang số).
--   sos_deliveries vốn BIGSERIAL: không đổi (alert_id theo sos_alerts: VARCHAR(36)).
--   notifications.reference_id (VARCHAR(64), tham chiếu chung): RUN_INVITATION, REPORT đổi sang id số mới;
--     CLUB_POST (bài đăng nằm ở club_db, không ánh xạ được ở đây) → NULL. Số dòng bị ảnh hưởng in bằng RAISE NOTICE.
-- Flyway chạy cả file trong một transaction.

-- 1. Gỡ khóa ngoại liên quan (tạo lại y nguyên ở bước 6)
ALTER TABLE friendships DROP CONSTRAINT friendships_user_low_id_fkey;
ALTER TABLE friendships DROP CONSTRAINT friendships_user_high_id_fkey;
ALTER TABLE run_invitations DROP CONSTRAINT run_invitations_inviter_id_fkey;
ALTER TABLE run_invitations DROP CONSTRAINT run_invitations_invitee_id_fkey;
ALTER TABLE conversations DROP CONSTRAINT conversations_user_low_id_fkey;
ALTER TABLE conversations DROP CONSTRAINT conversations_user_high_id_fkey;
ALTER TABLE conversations DROP CONSTRAINT fk_conversations_last_message;
ALTER TABLE messages DROP CONSTRAINT messages_conversation_id_fkey;
ALTER TABLE notifications DROP CONSTRAINT notifications_recipient_id_fkey;
ALTER TABLE push_tokens DROP CONSTRAINT push_tokens_user_id_fkey;
ALTER TABLE sos_deliveries DROP CONSTRAINT sos_deliveries_alert_id_fkey;
-- Thứ tự cặp so sánh chuỗi: tạo lại với COLLATE "C" ở bước 6
ALTER TABLE friendships DROP CONSTRAINT ck_friendships_order;
ALTER TABLE conversations DROP CONSTRAINT ck_conversations_order;

-- 2. ID chuỗi. Mỗi bảng đổi mọi cột trong một câu ALTER TABLE: CHECK so sánh hai cột (ck_friendships_requester,
--    ck_run_inv_self) được dựng lại một lần sau khi cả hai cột đã là VARCHAR
ALTER TABLE social_users
    ALTER COLUMN user_id TYPE VARCHAR(36) USING user_id::text;
ALTER TABLE friendships
    ALTER COLUMN user_low_id TYPE VARCHAR(36) USING user_low_id::text,
    ALTER COLUMN user_high_id TYPE VARCHAR(36) USING user_high_id::text,
    ALTER COLUMN requester_id TYPE VARCHAR(36) USING requester_id::text;
ALTER TABLE run_invitations
    ALTER COLUMN inviter_id TYPE VARCHAR(36) USING inviter_id::text,
    ALTER COLUMN invitee_id TYPE VARCHAR(36) USING invitee_id::text;
ALTER TABLE conversations
    ALTER COLUMN id TYPE VARCHAR(36) USING id::text,
    ALTER COLUMN user_low_id TYPE VARCHAR(36) USING user_low_id::text,
    ALTER COLUMN user_high_id TYPE VARCHAR(36) USING user_high_id::text,
    ALTER COLUMN last_message_id TYPE VARCHAR(36) USING last_message_id::text;
ALTER TABLE messages
    ALTER COLUMN id TYPE VARCHAR(36) USING id::text,
    ALTER COLUMN conversation_id TYPE VARCHAR(36) USING conversation_id::text,
    ALTER COLUMN sender_id TYPE VARCHAR(36) USING sender_id::text,
    ALTER COLUMN client_message_id TYPE VARCHAR(36) USING client_message_id::text,
    ALTER COLUMN route_run_id TYPE VARCHAR(36) USING route_run_id::text;
ALTER TABLE notifications
    ALTER COLUMN recipient_id TYPE VARCHAR(36) USING recipient_id::text,
    ALTER COLUMN actor_id TYPE VARCHAR(36) USING actor_id::text;
ALTER TABLE push_tokens
    ALTER COLUMN user_id TYPE VARCHAR(36) USING user_id::text;
ALTER TABLE sos_alerts
    ALTER COLUMN id TYPE VARCHAR(36) USING id::text,
    ALTER COLUMN user_id TYPE VARCHAR(36) USING user_id::text,
    ALTER COLUMN run_id TYPE VARCHAR(36) USING run_id::text;
ALTER TABLE sos_deliveries
    ALTER COLUMN alert_id TYPE VARCHAR(36) USING alert_id::text;
ALTER TABLE articles
    ALTER COLUMN author_id TYPE VARCHAR(36) USING author_id::text;
ALTER TABLE reports
    ALTER COLUMN reporter_id TYPE VARCHAR(36) USING reporter_id::text,
    ALTER COLUMN handled_by TYPE VARCHAR(36) USING handled_by::text;

-- 3. Bảng chuyển sang ID số: cột mới đánh số theo (created_at, id cũ), id cũ còn giữ tới bước 5
ALTER TABLE friendships ADD COLUMN new_id BIGINT;
UPDATE friendships t SET new_id = n.rn
FROM (SELECT id, row_number() OVER (ORDER BY created_at, id) AS rn FROM friendships) n WHERE t.id = n.id;
ALTER TABLE push_tokens ADD COLUMN new_id BIGINT;
UPDATE push_tokens t SET new_id = n.rn
FROM (SELECT id, row_number() OVER (ORDER BY created_at, id) AS rn FROM push_tokens) n WHERE t.id = n.id;
ALTER TABLE run_invitations ADD COLUMN new_id BIGINT;
UPDATE run_invitations t SET new_id = n.rn
FROM (SELECT id, row_number() OVER (ORDER BY created_at, id) AS rn FROM run_invitations) n WHERE t.id = n.id;
ALTER TABLE notifications ADD COLUMN new_id BIGINT;
UPDATE notifications t SET new_id = n.rn
FROM (SELECT id, row_number() OVER (ORDER BY created_at, id) AS rn FROM notifications) n WHERE t.id = n.id;
ALTER TABLE articles ADD COLUMN new_id BIGINT;
UPDATE articles t SET new_id = n.rn
FROM (SELECT id, row_number() OVER (ORDER BY created_at, id) AS rn FROM articles) n WHERE t.id = n.id;
ALTER TABLE reports ADD COLUMN new_id BIGINT;
UPDATE reports t SET new_id = n.rn
FROM (SELECT id, row_number() OVER (ORDER BY created_at, id) AS rn FROM reports) n WHERE t.id = n.id;

-- 4. Tham chiếu chung trong notifications: ID cũ (UUID) của bảng vừa chuyển sang số → ID số mới
DO $$
DECLARE
    mapped_invitations INT;
    mapped_reports INT;
    unmapped INT;
BEGIN
    UPDATE notifications n SET reference_id = r.new_id::text
    FROM run_invitations r WHERE n.reference_type = 'RUN_INVITATION' AND n.reference_id = r.id::text;
    GET DIAGNOSTICS mapped_invitations = ROW_COUNT;
    UPDATE notifications n SET reference_id = r.new_id::text
    FROM reports r WHERE n.reference_type = 'REPORT' AND n.reference_id = r.id::text;
    GET DIAGNOSTICS mapped_reports = ROW_COUNT;
    -- Không ánh xạ được: bài đăng CLB (ở club_db), hoặc lời mời / phản hồi đã bị xóa
    UPDATE notifications SET reference_id = NULL
    WHERE reference_id IS NOT NULL
      AND (reference_type = 'CLUB_POST'
           OR (reference_type IN ('RUN_INVITATION', 'REPORT') AND reference_id !~ '^[0-9]+$'));
    GET DIAGNOSTICS unmapped = ROW_COUNT;
    RAISE NOTICE 'notifications.reference_id: % RUN_INVITATION, % REPORT doi sang id so; % dong khong anh xa duoc -> NULL',
        mapped_invitations, mapped_reports, unmapped;
END $$;

-- 5. Đổi khóa chính sang ID số, identity bắt đầu từ max + 1
ALTER TABLE friendships DROP CONSTRAINT friendships_pkey;
ALTER TABLE friendships DROP COLUMN id;
ALTER TABLE friendships RENAME COLUMN new_id TO id;
ALTER TABLE friendships ALTER COLUMN id SET NOT NULL;
ALTER TABLE friendships ADD CONSTRAINT friendships_pkey PRIMARY KEY (id);
ALTER TABLE friendships ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY;
SELECT setval(pg_get_serial_sequence('friendships', 'id'), COALESCE(MAX(id), 0) + 1, false) FROM friendships;

ALTER TABLE push_tokens DROP CONSTRAINT push_tokens_pkey;
ALTER TABLE push_tokens DROP COLUMN id;
ALTER TABLE push_tokens RENAME COLUMN new_id TO id;
ALTER TABLE push_tokens ALTER COLUMN id SET NOT NULL;
ALTER TABLE push_tokens ADD CONSTRAINT push_tokens_pkey PRIMARY KEY (id);
ALTER TABLE push_tokens ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY;
SELECT setval(pg_get_serial_sequence('push_tokens', 'id'), COALESCE(MAX(id), 0) + 1, false) FROM push_tokens;

ALTER TABLE run_invitations DROP CONSTRAINT run_invitations_pkey;
ALTER TABLE run_invitations DROP COLUMN id;
ALTER TABLE run_invitations RENAME COLUMN new_id TO id;
ALTER TABLE run_invitations ALTER COLUMN id SET NOT NULL;
ALTER TABLE run_invitations ADD CONSTRAINT run_invitations_pkey PRIMARY KEY (id);
ALTER TABLE run_invitations ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY;
SELECT setval(pg_get_serial_sequence('run_invitations', 'id'), COALESCE(MAX(id), 0) + 1, false) FROM run_invitations;

ALTER TABLE notifications DROP CONSTRAINT notifications_pkey;
ALTER TABLE notifications DROP COLUMN id;
ALTER TABLE notifications RENAME COLUMN new_id TO id;
ALTER TABLE notifications ALTER COLUMN id SET NOT NULL;
ALTER TABLE notifications ADD CONSTRAINT notifications_pkey PRIMARY KEY (id);
ALTER TABLE notifications ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY;
SELECT setval(pg_get_serial_sequence('notifications', 'id'), COALESCE(MAX(id), 0) + 1, false) FROM notifications;

ALTER TABLE articles DROP CONSTRAINT articles_pkey;
ALTER TABLE articles DROP COLUMN id;
ALTER TABLE articles RENAME COLUMN new_id TO id;
ALTER TABLE articles ALTER COLUMN id SET NOT NULL;
ALTER TABLE articles ADD CONSTRAINT articles_pkey PRIMARY KEY (id);
ALTER TABLE articles ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY;
SELECT setval(pg_get_serial_sequence('articles', 'id'), COALESCE(MAX(id), 0) + 1, false) FROM articles;

ALTER TABLE reports DROP CONSTRAINT reports_pkey;
ALTER TABLE reports DROP COLUMN id;
ALTER TABLE reports RENAME COLUMN new_id TO id;
ALTER TABLE reports ALTER COLUMN id SET NOT NULL;
ALTER TABLE reports ADD CONSTRAINT reports_pkey PRIMARY KEY (id);
ALTER TABLE reports ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY;
SELECT setval(pg_get_serial_sequence('reports', 'id'), COALESCE(MAX(id), 0) + 1, false) FROM reports;

-- 6. Tạo lại khóa ngoại và ràng buộc thứ tự cặp (so sánh theo byte, như kiểu uuid trước đây)
ALTER TABLE friendships ADD CONSTRAINT friendships_user_low_id_fkey
    FOREIGN KEY (user_low_id) REFERENCES social_users(user_id) ON DELETE CASCADE;
ALTER TABLE friendships ADD CONSTRAINT friendships_user_high_id_fkey
    FOREIGN KEY (user_high_id) REFERENCES social_users(user_id) ON DELETE CASCADE;
ALTER TABLE run_invitations ADD CONSTRAINT run_invitations_inviter_id_fkey
    FOREIGN KEY (inviter_id) REFERENCES social_users(user_id) ON DELETE CASCADE;
ALTER TABLE run_invitations ADD CONSTRAINT run_invitations_invitee_id_fkey
    FOREIGN KEY (invitee_id) REFERENCES social_users(user_id) ON DELETE CASCADE;
ALTER TABLE conversations ADD CONSTRAINT conversations_user_low_id_fkey
    FOREIGN KEY (user_low_id) REFERENCES social_users(user_id);
ALTER TABLE conversations ADD CONSTRAINT conversations_user_high_id_fkey
    FOREIGN KEY (user_high_id) REFERENCES social_users(user_id);
ALTER TABLE messages ADD CONSTRAINT messages_conversation_id_fkey
    FOREIGN KEY (conversation_id) REFERENCES conversations(id) ON DELETE CASCADE;
ALTER TABLE conversations ADD CONSTRAINT fk_conversations_last_message
    FOREIGN KEY (last_message_id) REFERENCES messages(id) ON DELETE SET NULL;
ALTER TABLE notifications ADD CONSTRAINT notifications_recipient_id_fkey
    FOREIGN KEY (recipient_id) REFERENCES social_users(user_id) ON DELETE CASCADE;
ALTER TABLE push_tokens ADD CONSTRAINT push_tokens_user_id_fkey
    FOREIGN KEY (user_id) REFERENCES social_users(user_id) ON DELETE CASCADE;
ALTER TABLE sos_deliveries ADD CONSTRAINT sos_deliveries_alert_id_fkey
    FOREIGN KEY (alert_id) REFERENCES sos_alerts(id) ON DELETE CASCADE;
ALTER TABLE friendships ADD CONSTRAINT ck_friendships_order CHECK (user_low_id COLLATE "C" < user_high_id COLLATE "C");
ALTER TABLE conversations ADD CONSTRAINT ck_conversations_order CHECK (user_low_id COLLATE "C" < user_high_id COLLATE "C");
