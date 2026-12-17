-- Bản sao người dùng, cập nhật từ event của Auth và User. Không sửa bằng API.
CREATE TABLE social_users (
    user_id         UUID PRIMARY KEY,
    display_name    VARCHAR(100) NOT NULL,
    avatar_url      VARCHAR(500),
    role            VARCHAR(10)  NOT NULL DEFAULT 'USER',
    account_status  VARCHAR(25)  NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_social_users_role   CHECK (role IN ('USER', 'ADMIN')),
    CONSTRAINT ck_social_users_status CHECK (account_status IN ('PENDING_VERIFICATION', 'ACTIVE', 'LOCKED', 'DELETED'))
);
CREATE INDEX ix_social_users_name ON social_users (lower(display_name) varchar_pattern_ops);
CREATE INDEX ix_social_users_role ON social_users (role) WHERE role = 'ADMIN';

-- Mỗi cặp người dùng đúng một dòng: chặn trường hợp A và B gửi lời mời cho nhau cùng lúc
CREATE TABLE friendships (
    id             UUID PRIMARY KEY,
    user_low_id    UUID        NOT NULL REFERENCES social_users(user_id) ON DELETE CASCADE,
    user_high_id   UUID        NOT NULL REFERENCES social_users(user_id) ON DELETE CASCADE,
    requester_id   UUID        NOT NULL,
    status         VARCHAR(10) NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    accepted_at    TIMESTAMPTZ,
    CONSTRAINT ux_friendships_pair UNIQUE (user_low_id, user_high_id),
    CONSTRAINT ck_friendships_order CHECK (user_low_id < user_high_id),
    CONSTRAINT ck_friendships_requester CHECK (requester_id IN (user_low_id, user_high_id)),
    CONSTRAINT ck_friendships_status CHECK (status IN ('PENDING', 'ACCEPTED')),
    CONSTRAINT ck_friendships_accepted_at CHECK ((status = 'ACCEPTED') = (accepted_at IS NOT NULL))
);
CREATE INDEX ix_friendships_low  ON friendships (user_low_id, status);
CREATE INDEX ix_friendships_high ON friendships (user_high_id, status);

CREATE TABLE run_invitations (
    id             UUID PRIMARY KEY,
    inviter_id     UUID         NOT NULL REFERENCES social_users(user_id) ON DELETE CASCADE,
    invitee_id     UUID         NOT NULL REFERENCES social_users(user_id) ON DELETE CASCADE,
    message        VARCHAR(200),
    scheduled_at   TIMESTAMPTZ,
    status         VARCHAR(10)  NOT NULL DEFAULT 'PENDING',
    expires_at     TIMESTAMPTZ  NOT NULL,
    responded_at   TIMESTAMPTZ,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_run_inv_self CHECK (inviter_id <> invitee_id),
    CONSTRAINT ck_run_inv_status CHECK (status IN ('PENDING', 'ACCEPTED', 'DECLINED', 'CANCELLED', 'EXPIRED')),
    CONSTRAINT ck_run_inv_responded CHECK ((status = 'PENDING') = (responded_at IS NULL)),
    CONSTRAINT ck_run_inv_expiry CHECK (expires_at > created_at)
);
-- Mỗi người chỉ có một lời mời đang chờ gửi tới cùng một người
CREATE UNIQUE INDEX ux_run_inv_pending ON run_invitations (inviter_id, invitee_id) WHERE status = 'PENDING';
CREATE INDEX ix_run_inv_invitee ON run_invitations (invitee_id, status, created_at DESC);
CREATE INDEX ix_run_inv_inviter ON run_invitations (inviter_id, status, created_at DESC);
CREATE INDEX ix_run_inv_expires ON run_invitations (expires_at) WHERE status = 'PENDING';

-- Cuộc trò chuyện 1-1; seq tăng dần trong từng cuộc trò chuyện, dùng cho phân trang và đếm chưa đọc
CREATE TABLE conversations (
    id                UUID PRIMARY KEY,
    user_low_id       UUID        NOT NULL REFERENCES social_users(user_id),
    user_high_id      UUID        NOT NULL REFERENCES social_users(user_id),
    last_seq          BIGINT      NOT NULL DEFAULT 0,
    low_read_seq      BIGINT      NOT NULL DEFAULT 0,
    high_read_seq     BIGINT      NOT NULL DEFAULT 0,
    last_message_id   UUID,
    last_message_at   TIMESTAMPTZ,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ux_conversations_pair UNIQUE (user_low_id, user_high_id),
    CONSTRAINT ck_conversations_order CHECK (user_low_id < user_high_id),
    CONSTRAINT ck_conversations_seq CHECK (last_seq >= 0 AND low_read_seq BETWEEN 0 AND last_seq AND high_read_seq BETWEEN 0 AND last_seq)
);
CREATE INDEX ix_conversations_low  ON conversations (user_low_id, last_message_at DESC NULLS LAST);
CREATE INDEX ix_conversations_high ON conversations (user_high_id, last_message_at DESC NULLS LAST);

CREATE TABLE messages (
    id                 UUID PRIMARY KEY,
    conversation_id    UUID         NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    seq                BIGINT       NOT NULL,
    sender_id          UUID         NOT NULL,
    client_message_id  UUID         NOT NULL,
    type               VARCHAR(10)  NOT NULL,
    content            VARCHAR(2000),
    media_url          VARCHAR(500),
    media_public_id    VARCHAR(255),
    media_duration_sec SMALLINT,
    route_run_id       UUID,
    route_snapshot     JSONB,
    recalled_at        TIMESTAMPTZ,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ux_messages_seq UNIQUE (conversation_id, seq),
    -- App gửi lại cùng clientMessageId khi mạng chập chờn thì không tạo tin trùng
    CONSTRAINT ux_messages_client_id UNIQUE (sender_id, client_message_id),
    CONSTRAINT ck_messages_type CHECK (type IN ('TEXT', 'IMAGE', 'VOICE', 'ROUTE')),
    CONSTRAINT ck_messages_seq_positive CHECK (seq > 0),
    -- Tin đã thu hồi thì không còn nội dung; tin chưa thu hồi phải đúng cấu trúc theo loại
    CONSTRAINT ck_messages_shape CHECK (
        (recalled_at IS NOT NULL AND content IS NULL AND media_url IS NULL AND route_snapshot IS NULL)
        OR (recalled_at IS NULL AND (
               (type = 'TEXT'  AND content IS NOT NULL AND length(btrim(content)) > 0 AND media_url IS NULL AND route_snapshot IS NULL)
            OR (type = 'IMAGE' AND media_url IS NOT NULL AND media_public_id IS NOT NULL AND route_snapshot IS NULL)
            OR (type = 'VOICE' AND media_url IS NOT NULL AND media_public_id IS NOT NULL AND media_duration_sec BETWEEN 1 AND 60 AND route_snapshot IS NULL)
            OR (type = 'ROUTE' AND route_run_id IS NOT NULL AND route_snapshot IS NOT NULL AND media_url IS NULL)
        ))
    )
);
CREATE INDEX ix_messages_conversation_seq ON messages (conversation_id, seq DESC);

ALTER TABLE conversations
    ADD CONSTRAINT fk_conversations_last_message FOREIGN KEY (last_message_id) REFERENCES messages(id) ON DELETE SET NULL;

CREATE TABLE notifications (
    id               UUID PRIMARY KEY,
    recipient_id     UUID         NOT NULL REFERENCES social_users(user_id) ON DELETE CASCADE,
    type             VARCHAR(40)  NOT NULL,
    actor_id         UUID,
    reference_type   VARCHAR(30),
    reference_id     VARCHAR(64),
    params           JSONB        NOT NULL DEFAULT '{}'::jsonb,
    is_read          BOOLEAN      NOT NULL DEFAULT FALSE,
    read_at          TIMESTAMPTZ,
    source_event_id  VARCHAR(64),
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_notifications_read CHECK (is_read = (read_at IS NOT NULL))
);
-- Một event Kafka có thể tạo thông báo cho nhiều người, nhưng mỗi người chỉ một lần
CREATE UNIQUE INDEX ux_notifications_event_recipient ON notifications (source_event_id, recipient_id) WHERE source_event_id IS NOT NULL;
CREATE INDEX ix_notifications_recipient ON notifications (recipient_id, created_at DESC);
CREATE INDEX ix_notifications_unread ON notifications (recipient_id) WHERE NOT is_read;

CREATE TABLE push_tokens (
    id             UUID PRIMARY KEY,
    user_id        UUID         NOT NULL REFERENCES social_users(user_id) ON DELETE CASCADE,
    token          VARCHAR(255) NOT NULL,
    platform       VARCHAR(10)  NOT NULL,
    device_name    VARCHAR(100),
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    last_used_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ux_push_tokens_token UNIQUE (token),
    CONSTRAINT ck_push_tokens_platform CHECK (platform IN ('IOS', 'ANDROID'))
);
CREATE INDEX ix_push_tokens_user ON push_tokens (user_id);

CREATE TABLE sos_alerts (
    id               UUID PRIMARY KEY,           -- bằng sosId trong event
    user_id          UUID         NOT NULL,
    run_id           UUID,
    latitude         DOUBLE PRECISION,
    longitude        DOUBLE PRECISION,
    note             VARCHAR(200),
    status           VARCHAR(12)  NOT NULL DEFAULT 'PROCESSING',
    triggered_at     TIMESTAMPTZ  NOT NULL,
    resolved_at      TIMESTAMPTZ,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_sos_status CHECK (status IN ('PROCESSING', 'SENT', 'PARTIAL', 'FAILED', 'RESOLVED')),
    CONSTRAINT ck_sos_resolved CHECK ((status = 'RESOLVED') = (resolved_at IS NOT NULL)),
    CONSTRAINT ck_sos_lat CHECK (latitude IS NULL OR latitude BETWEEN -90 AND 90),
    CONSTRAINT ck_sos_lng CHECK (longitude IS NULL OR longitude BETWEEN -180 AND 180)
);
CREATE INDEX ix_sos_user ON sos_alerts (user_id, triggered_at DESC);

CREATE TABLE sos_deliveries (
    id                    BIGSERIAL PRIMARY KEY,
    alert_id              UUID         NOT NULL REFERENCES sos_alerts(id) ON DELETE CASCADE,
    channel               VARCHAR(10)  NOT NULL,
    recipient             VARCHAR(100) NOT NULL,   -- số điện thoại đã che (0912***678) hoặc userId
    is_follow_up          BOOLEAN      NOT NULL DEFAULT FALSE,  -- tin "đã an toàn"
    status                VARCHAR(10)  NOT NULL,
    provider_message_id   VARCHAR(100),
    error_message         VARCHAR(500),
    created_at            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_sos_delivery_channel CHECK (channel IN ('SMS', 'PUSH')),
    CONSTRAINT ck_sos_delivery_status CHECK (status IN ('SENT', 'FAILED', 'SKIPPED'))
);
CREATE INDEX ix_sos_deliveries_alert ON sos_deliveries (alert_id);

CREATE TABLE articles (
    id               UUID PRIMARY KEY,
    title            VARCHAR(200)  NOT NULL,
    summary          VARCHAR(500)  NOT NULL,
    content          TEXT          NOT NULL,
    cover_url        VARCHAR(500),
    cover_public_id  VARCHAR(255),
    source_url       VARCHAR(500),
    status           VARCHAR(10)   NOT NULL DEFAULT 'DRAFT',
    featured         BOOLEAN       NOT NULL DEFAULT FALSE,
    featured_order   SMALLINT,
    published_at     TIMESTAMPTZ,
    author_id        UUID          NOT NULL,
    version          BIGINT        NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_articles_title CHECK (length(btrim(title)) BETWEEN 5 AND 200),
    CONSTRAINT ck_articles_content CHECK (length(content) BETWEEN 1 AND 50000),
    CONSTRAINT ck_articles_status CHECK (status IN ('DRAFT', 'PUBLISHED')),
    CONSTRAINT ck_articles_published CHECK ((status = 'PUBLISHED') = (published_at IS NOT NULL)),
    -- Chỉ bài đã đăng mới được nổi bật
    CONSTRAINT ck_articles_featured CHECK (NOT featured OR status = 'PUBLISHED'),
    CONSTRAINT ck_articles_featured_order CHECK ((featured = (featured_order IS NOT NULL)) AND (featured_order IS NULL OR featured_order BETWEEN 1 AND 100)),
    CONSTRAINT ck_articles_cover_pair CHECK ((cover_url IS NULL) = (cover_public_id IS NULL))
);
CREATE INDEX ix_articles_published ON articles (status, published_at DESC);
CREATE INDEX ix_articles_featured ON articles (featured_order) WHERE featured;

CREATE TABLE reports (
    id               UUID PRIMARY KEY,
    reporter_id      UUID          NOT NULL,
    type             VARCHAR(20)   NOT NULL,
    target_id        VARCHAR(64),
    title            VARCHAR(150)  NOT NULL,
    content          VARCHAR(2000) NOT NULL,
    attachments      JSONB         NOT NULL DEFAULT '[]'::jsonb,
    target_snapshot  JSONB,
    status           VARCHAR(15)   NOT NULL DEFAULT 'PENDING',
    admin_note       VARCHAR(1000),
    handled_by       UUID,
    handled_at       TIMESTAMPTZ,
    version          BIGINT        NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_reports_type CHECK (type IN ('FEEDBACK', 'COMPLAINT', 'REPORT_USER', 'REPORT_MESSAGE', 'REPORT_CLUB')),
    CONSTRAINT ck_reports_status CHECK (status IN ('PENDING', 'IN_PROGRESS', 'RESOLVED', 'REJECTED')),
    -- Báo cáo một đối tượng thì phải có đối tượng; phản hồi chung thì không
    CONSTRAINT ck_reports_target CHECK (
        (type IN ('REPORT_USER', 'REPORT_MESSAGE', 'REPORT_CLUB') AND target_id IS NOT NULL)
        OR (type IN ('FEEDBACK', 'COMPLAINT'))
    ),
    CONSTRAINT ck_reports_handled CHECK ((status IN ('RESOLVED', 'REJECTED')) = (handled_at IS NOT NULL)),
    CONSTRAINT ck_reports_attachments CHECK (jsonb_typeof(attachments) = 'array' AND jsonb_array_length(attachments) <= 3)
);
CREATE INDEX ix_reports_reporter ON reports (reporter_id, created_at DESC);
CREATE INDEX ix_reports_status_type ON reports (status, type, created_at DESC);

CREATE TABLE processed_events (
    event_id      VARCHAR(64) PRIMARY KEY,
    topic         VARCHAR(100) NOT NULL,
    processed_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
