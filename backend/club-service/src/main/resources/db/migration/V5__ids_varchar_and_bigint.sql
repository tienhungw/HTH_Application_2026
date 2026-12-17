-- Chuẩn hóa ID (IDS_REPORT.md): chỉ còn hai kiểu ID.
--   ID chuỗi VARCHAR(36), giá trị giữ nguyên (UUID dạng chữ thường): club_users, clubs, club_requests, club_events (dùng
--     trong Kafka, social, running) và mọi cột chứa ID người dùng, buổi chạy, CLB, sự kiện.
--   ID số BIGINT identity, đánh số dữ liệu cũ theo (thời điểm tạo, id cũ):
--     club_event_participants, club_event_runs (không lộ ra API);
--     club_members (memberId trong JSON), club_join_requests, club_invitations, club_posts, club_training_schedules
--     (app dùng id: JSON và đường dẫn đổi sang số, API_CHANGES.md).
--   Không bảng nào có khóa ngoại tới các bảng chuyển sang số. Thông báo bên social trỏ tới bài đăng (CLUB_POST) nằm ở
--   social_db: migration V2 của social đặt các tham chiếu đó về NULL.
-- Flyway chạy cả file trong một transaction.

-- 1. Gỡ khóa ngoại liên quan (tạo lại y nguyên ở bước 4)
ALTER TABLE club_event_participants DROP CONSTRAINT club_event_participants_event_id_fkey;
ALTER TABLE club_event_participants DROP CONSTRAINT club_event_participants_user_id_fkey;
ALTER TABLE club_event_runs DROP CONSTRAINT club_event_runs_event_id_fkey;
ALTER TABLE club_events DROP CONSTRAINT club_events_club_id_fkey;
ALTER TABLE club_events DROP CONSTRAINT club_events_creator_id_fkey;
ALTER TABLE club_invitations DROP CONSTRAINT club_invitations_club_id_fkey;
ALTER TABLE club_invitations DROP CONSTRAINT club_invitations_invitee_id_fkey;
ALTER TABLE club_invitations DROP CONSTRAINT club_invitations_inviter_id_fkey;
ALTER TABLE club_join_requests DROP CONSTRAINT club_join_requests_club_id_fkey;
ALTER TABLE club_join_requests DROP CONSTRAINT club_join_requests_user_id_fkey;
ALTER TABLE club_members DROP CONSTRAINT club_members_club_id_fkey;
ALTER TABLE club_members DROP CONSTRAINT club_members_user_id_fkey;
ALTER TABLE club_posts DROP CONSTRAINT club_posts_author_id_fkey;
ALTER TABLE club_posts DROP CONSTRAINT club_posts_club_id_fkey;
ALTER TABLE club_requests DROP CONSTRAINT club_requests_requester_id_fkey;
ALTER TABLE club_training_schedules DROP CONSTRAINT club_training_schedules_club_id_fkey;
ALTER TABLE clubs DROP CONSTRAINT clubs_source_request_id_fkey;
ALTER TABLE club_requests DROP CONSTRAINT fk_club_requests_club;

-- 2. ID chuỗi. Mỗi bảng đổi mọi cột trong một câu ALTER TABLE (CHECK so sánh hai cột như ck_invitations_self
--    được dựng lại một lần). Cột id của bảng sắp chuyển sang số giữ nguyên tới bước 3.
ALTER TABLE club_users
    ALTER COLUMN user_id TYPE VARCHAR(36) USING user_id::text;
ALTER TABLE club_requests
    ALTER COLUMN id TYPE VARCHAR(36) USING id::text,
    ALTER COLUMN requester_id TYPE VARCHAR(36) USING requester_id::text,
    ALTER COLUMN reviewed_by TYPE VARCHAR(36) USING reviewed_by::text,
    ALTER COLUMN club_id TYPE VARCHAR(36) USING club_id::text;
ALTER TABLE clubs
    ALTER COLUMN id TYPE VARCHAR(36) USING id::text,
    ALTER COLUMN source_request_id TYPE VARCHAR(36) USING source_request_id::text;
ALTER TABLE club_members
    ALTER COLUMN club_id TYPE VARCHAR(36) USING club_id::text,
    ALTER COLUMN user_id TYPE VARCHAR(36) USING user_id::text;
ALTER TABLE club_join_requests
    ALTER COLUMN club_id TYPE VARCHAR(36) USING club_id::text,
    ALTER COLUMN user_id TYPE VARCHAR(36) USING user_id::text,
    ALTER COLUMN reviewed_by TYPE VARCHAR(36) USING reviewed_by::text;
ALTER TABLE club_invitations
    ALTER COLUMN club_id TYPE VARCHAR(36) USING club_id::text,
    ALTER COLUMN inviter_id TYPE VARCHAR(36) USING inviter_id::text,
    ALTER COLUMN invitee_id TYPE VARCHAR(36) USING invitee_id::text;
ALTER TABLE club_events
    ALTER COLUMN id TYPE VARCHAR(36) USING id::text,
    ALTER COLUMN club_id TYPE VARCHAR(36) USING club_id::text,
    ALTER COLUMN creator_id TYPE VARCHAR(36) USING creator_id::text,
    ALTER COLUMN reviewed_by TYPE VARCHAR(36) USING reviewed_by::text;
ALTER TABLE club_event_participants
    ALTER COLUMN event_id TYPE VARCHAR(36) USING event_id::text,
    ALTER COLUMN user_id TYPE VARCHAR(36) USING user_id::text,
    ALTER COLUMN best_time_run_id TYPE VARCHAR(36) USING best_time_run_id::text;
ALTER TABLE club_event_runs
    ALTER COLUMN event_id TYPE VARCHAR(36) USING event_id::text,
    ALTER COLUMN run_id TYPE VARCHAR(36) USING run_id::text,
    ALTER COLUMN user_id TYPE VARCHAR(36) USING user_id::text,
    ALTER COLUMN reviewed_by TYPE VARCHAR(36) USING reviewed_by::text;
ALTER TABLE club_posts
    ALTER COLUMN club_id TYPE VARCHAR(36) USING club_id::text,
    ALTER COLUMN author_id TYPE VARCHAR(36) USING author_id::text;
ALTER TABLE club_training_schedules
    ALTER COLUMN club_id TYPE VARCHAR(36) USING club_id::text,
    ALTER COLUMN created_by TYPE VARCHAR(36) USING created_by::text;

-- 3. Bảng chuyển sang ID số: đánh số theo (thời điểm tạo, id cũ), bỏ id cũ, identity bắt đầu từ max + 1
ALTER TABLE club_members ADD COLUMN new_id BIGINT;
UPDATE club_members t SET new_id = n.rn
FROM (SELECT id, row_number() OVER (ORDER BY joined_at, id) AS rn FROM club_members) n WHERE t.id = n.id;
ALTER TABLE club_members DROP CONSTRAINT club_members_pkey;
ALTER TABLE club_members DROP COLUMN id;
ALTER TABLE club_members RENAME COLUMN new_id TO id;
ALTER TABLE club_members ALTER COLUMN id SET NOT NULL;
ALTER TABLE club_members ADD CONSTRAINT club_members_pkey PRIMARY KEY (id);
ALTER TABLE club_members ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY;
SELECT setval(pg_get_serial_sequence('club_members', 'id'), COALESCE(MAX(id), 0) + 1, false) FROM club_members;

ALTER TABLE club_join_requests ADD COLUMN new_id BIGINT;
UPDATE club_join_requests t SET new_id = n.rn
FROM (SELECT id, row_number() OVER (ORDER BY created_at, id) AS rn FROM club_join_requests) n WHERE t.id = n.id;
ALTER TABLE club_join_requests DROP CONSTRAINT club_join_requests_pkey;
ALTER TABLE club_join_requests DROP COLUMN id;
ALTER TABLE club_join_requests RENAME COLUMN new_id TO id;
ALTER TABLE club_join_requests ALTER COLUMN id SET NOT NULL;
ALTER TABLE club_join_requests ADD CONSTRAINT club_join_requests_pkey PRIMARY KEY (id);
ALTER TABLE club_join_requests ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY;
SELECT setval(pg_get_serial_sequence('club_join_requests', 'id'), COALESCE(MAX(id), 0) + 1, false) FROM club_join_requests;

ALTER TABLE club_invitations ADD COLUMN new_id BIGINT;
UPDATE club_invitations t SET new_id = n.rn
FROM (SELECT id, row_number() OVER (ORDER BY created_at, id) AS rn FROM club_invitations) n WHERE t.id = n.id;
ALTER TABLE club_invitations DROP CONSTRAINT club_invitations_pkey;
ALTER TABLE club_invitations DROP COLUMN id;
ALTER TABLE club_invitations RENAME COLUMN new_id TO id;
ALTER TABLE club_invitations ALTER COLUMN id SET NOT NULL;
ALTER TABLE club_invitations ADD CONSTRAINT club_invitations_pkey PRIMARY KEY (id);
ALTER TABLE club_invitations ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY;
SELECT setval(pg_get_serial_sequence('club_invitations', 'id'), COALESCE(MAX(id), 0) + 1, false) FROM club_invitations;

ALTER TABLE club_posts ADD COLUMN new_id BIGINT;
UPDATE club_posts t SET new_id = n.rn
FROM (SELECT id, row_number() OVER (ORDER BY created_at, id) AS rn FROM club_posts) n WHERE t.id = n.id;
ALTER TABLE club_posts DROP CONSTRAINT club_posts_pkey;
ALTER TABLE club_posts DROP COLUMN id;
ALTER TABLE club_posts RENAME COLUMN new_id TO id;
ALTER TABLE club_posts ALTER COLUMN id SET NOT NULL;
ALTER TABLE club_posts ADD CONSTRAINT club_posts_pkey PRIMARY KEY (id);
ALTER TABLE club_posts ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY;
SELECT setval(pg_get_serial_sequence('club_posts', 'id'), COALESCE(MAX(id), 0) + 1, false) FROM club_posts;

ALTER TABLE club_training_schedules ADD COLUMN new_id BIGINT;
UPDATE club_training_schedules t SET new_id = n.rn
FROM (SELECT id, row_number() OVER (ORDER BY created_at, id) AS rn FROM club_training_schedules) n WHERE t.id = n.id;
ALTER TABLE club_training_schedules DROP CONSTRAINT club_training_schedules_pkey;
ALTER TABLE club_training_schedules DROP COLUMN id;
ALTER TABLE club_training_schedules RENAME COLUMN new_id TO id;
ALTER TABLE club_training_schedules ALTER COLUMN id SET NOT NULL;
ALTER TABLE club_training_schedules ADD CONSTRAINT club_training_schedules_pkey PRIMARY KEY (id);
ALTER TABLE club_training_schedules ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY;
SELECT setval(pg_get_serial_sequence('club_training_schedules', 'id'), COALESCE(MAX(id), 0) + 1, false) FROM club_training_schedules;

ALTER TABLE club_event_participants ADD COLUMN new_id BIGINT;
UPDATE club_event_participants t SET new_id = n.rn
FROM (SELECT id, row_number() OVER (ORDER BY joined_at, id) AS rn FROM club_event_participants) n WHERE t.id = n.id;
ALTER TABLE club_event_participants DROP CONSTRAINT club_event_participants_pkey;
ALTER TABLE club_event_participants DROP COLUMN id;
ALTER TABLE club_event_participants RENAME COLUMN new_id TO id;
ALTER TABLE club_event_participants ALTER COLUMN id SET NOT NULL;
ALTER TABLE club_event_participants ADD CONSTRAINT club_event_participants_pkey PRIMARY KEY (id);
ALTER TABLE club_event_participants ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY;
SELECT setval(pg_get_serial_sequence('club_event_participants', 'id'), COALESCE(MAX(id), 0) + 1, false) FROM club_event_participants;

ALTER TABLE club_event_runs ADD COLUMN new_id BIGINT;
UPDATE club_event_runs t SET new_id = n.rn
FROM (SELECT id, row_number() OVER (ORDER BY created_at, id) AS rn FROM club_event_runs) n WHERE t.id = n.id;
ALTER TABLE club_event_runs DROP CONSTRAINT club_event_runs_pkey;
ALTER TABLE club_event_runs DROP COLUMN id;
ALTER TABLE club_event_runs RENAME COLUMN new_id TO id;
ALTER TABLE club_event_runs ALTER COLUMN id SET NOT NULL;
ALTER TABLE club_event_runs ADD CONSTRAINT club_event_runs_pkey PRIMARY KEY (id);
ALTER TABLE club_event_runs ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY;
SELECT setval(pg_get_serial_sequence('club_event_runs', 'id'), COALESCE(MAX(id), 0) + 1, false) FROM club_event_runs;

-- 4. Tạo lại khóa ngoại
ALTER TABLE club_event_participants ADD CONSTRAINT club_event_participants_event_id_fkey
    FOREIGN KEY (event_id) REFERENCES club_events(id) ON DELETE CASCADE;
ALTER TABLE club_event_participants ADD CONSTRAINT club_event_participants_user_id_fkey
    FOREIGN KEY (user_id) REFERENCES club_users(user_id);
ALTER TABLE club_event_runs ADD CONSTRAINT club_event_runs_event_id_fkey
    FOREIGN KEY (event_id) REFERENCES club_events(id) ON DELETE CASCADE;
ALTER TABLE club_events ADD CONSTRAINT club_events_club_id_fkey
    FOREIGN KEY (club_id) REFERENCES clubs(id) ON DELETE CASCADE;
ALTER TABLE club_events ADD CONSTRAINT club_events_creator_id_fkey
    FOREIGN KEY (creator_id) REFERENCES club_users(user_id);
ALTER TABLE club_invitations ADD CONSTRAINT club_invitations_club_id_fkey
    FOREIGN KEY (club_id) REFERENCES clubs(id) ON DELETE CASCADE;
ALTER TABLE club_invitations ADD CONSTRAINT club_invitations_invitee_id_fkey
    FOREIGN KEY (invitee_id) REFERENCES club_users(user_id);
ALTER TABLE club_invitations ADD CONSTRAINT club_invitations_inviter_id_fkey
    FOREIGN KEY (inviter_id) REFERENCES club_users(user_id);
ALTER TABLE club_join_requests ADD CONSTRAINT club_join_requests_club_id_fkey
    FOREIGN KEY (club_id) REFERENCES clubs(id) ON DELETE CASCADE;
ALTER TABLE club_join_requests ADD CONSTRAINT club_join_requests_user_id_fkey
    FOREIGN KEY (user_id) REFERENCES club_users(user_id);
ALTER TABLE club_members ADD CONSTRAINT club_members_club_id_fkey
    FOREIGN KEY (club_id) REFERENCES clubs(id) ON DELETE CASCADE;
ALTER TABLE club_members ADD CONSTRAINT club_members_user_id_fkey
    FOREIGN KEY (user_id) REFERENCES club_users(user_id);
ALTER TABLE club_posts ADD CONSTRAINT club_posts_author_id_fkey
    FOREIGN KEY (author_id) REFERENCES club_users(user_id);
ALTER TABLE club_posts ADD CONSTRAINT club_posts_club_id_fkey
    FOREIGN KEY (club_id) REFERENCES clubs(id) ON DELETE CASCADE;
ALTER TABLE club_requests ADD CONSTRAINT club_requests_requester_id_fkey
    FOREIGN KEY (requester_id) REFERENCES club_users(user_id);
ALTER TABLE club_training_schedules ADD CONSTRAINT club_training_schedules_club_id_fkey
    FOREIGN KEY (club_id) REFERENCES clubs(id) ON DELETE CASCADE;
ALTER TABLE clubs ADD CONSTRAINT clubs_source_request_id_fkey
    FOREIGN KEY (source_request_id) REFERENCES club_requests(id);
ALTER TABLE club_requests ADD CONSTRAINT fk_club_requests_club
    FOREIGN KEY (club_id) REFERENCES clubs(id);
