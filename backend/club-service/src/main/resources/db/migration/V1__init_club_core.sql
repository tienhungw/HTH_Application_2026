-- Club Service phần 1/3: bản sao người dùng, yêu cầu tạo CLB, CLB, thành viên, yêu cầu tham gia, lời mời

-- Bản sao người dùng, cập nhật từ event Auth/User; không sửa bằng API
CREATE TABLE club_users (
    user_id         UUID PRIMARY KEY,
    display_name    VARCHAR(100) NOT NULL,
    avatar_url      VARCHAR(500),
    role            VARCHAR(10)  NOT NULL DEFAULT 'USER',
    account_status  VARCHAR(25)  NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_club_users_role   CHECK (role IN ('USER', 'ADMIN')),
    CONSTRAINT ck_club_users_status CHECK (account_status IN ('PENDING_VERIFICATION', 'ACTIVE', 'LOCKED', 'DELETED'))
);
CREATE INDEX ix_club_users_name ON club_users (lower(display_name) varchar_pattern_ops);

CREATE SEQUENCE club_code_seq START 1;

CREATE TABLE club_requests (
    id                 UUID PRIMARY KEY,
    requester_id       UUID         NOT NULL REFERENCES club_users(user_id),
    name               VARCHAR(100) NOT NULL,
    description        VARCHAR(1000) NOT NULL,
    visibility         VARCHAR(10)  NOT NULL,
    avatar_url         VARCHAR(500),
    avatar_public_id   VARCHAR(255),
    status             VARCHAR(10)  NOT NULL DEFAULT 'PENDING',
    reject_reason      VARCHAR(500),
    reviewed_by        UUID,
    reviewed_at        TIMESTAMPTZ,
    club_id            UUID,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_club_requests_name CHECK (length(btrim(name)) BETWEEN 3 AND 100),
    CONSTRAINT ck_club_requests_desc CHECK (length(btrim(description)) BETWEEN 10 AND 1000),
    CONSTRAINT ck_club_requests_visibility CHECK (visibility IN ('PUBLIC', 'PRIVATE')),
    CONSTRAINT ck_club_requests_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED')),
    CONSTRAINT ck_club_requests_avatar_pair CHECK ((avatar_url IS NULL) = (avatar_public_id IS NULL)),
    CONSTRAINT ck_club_requests_reviewed CHECK ((status IN ('APPROVED', 'REJECTED')) = (reviewed_at IS NOT NULL)),
    CONSTRAINT ck_club_requests_reject_reason CHECK ((status = 'REJECTED') = (reject_reason IS NOT NULL)),
    CONSTRAINT ck_club_requests_club CHECK ((status = 'APPROVED') = (club_id IS NOT NULL))
);
-- Không có hai yêu cầu đang chờ trùng tên
CREATE UNIQUE INDEX ux_club_requests_pending_name ON club_requests (lower(btrim(name))) WHERE status = 'PENDING';
CREATE INDEX ix_club_requests_requester ON club_requests (requester_id, created_at DESC);
CREATE INDEX ix_club_requests_status ON club_requests (status, created_at);

CREATE TABLE clubs (
    id                     UUID PRIMARY KEY,
    club_code              VARCHAR(10)   NOT NULL,
    name                   VARCHAR(100)  NOT NULL,
    description            VARCHAR(1000) NOT NULL,
    visibility             VARCHAR(10)   NOT NULL,
    avatar_url             VARCHAR(500),
    avatar_public_id       VARCHAR(255),
    status                 VARCHAR(10)   NOT NULL DEFAULT 'ACTIVE',
    member_count           INT           NOT NULL DEFAULT 0,
    published_event_count  INT           NOT NULL DEFAULT 0,
    source_request_id      UUID          NOT NULL REFERENCES club_requests(id),
    founded_at             TIMESTAMPTZ   NOT NULL,
    status_reason          VARCHAR(500),
    deleted_at             TIMESTAMPTZ,
    version                BIGINT        NOT NULL DEFAULT 0,
    created_at             TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at             TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ux_clubs_code UNIQUE (club_code),
    CONSTRAINT ux_clubs_source_request UNIQUE (source_request_id),
    CONSTRAINT ck_clubs_code CHECK (club_code ~ '^CLB[0-9]{4,7}$'),
    CONSTRAINT ck_clubs_name CHECK (length(btrim(name)) BETWEEN 3 AND 100),
    CONSTRAINT ck_clubs_visibility CHECK (visibility IN ('PUBLIC', 'PRIVATE')),
    CONSTRAINT ck_clubs_status CHECK (status IN ('ACTIVE', 'SUSPENDED', 'DELETED')),
    CONSTRAINT ck_clubs_counts CHECK (member_count >= 0 AND published_event_count >= 0),
    CONSTRAINT ck_clubs_deleted CHECK ((status = 'DELETED') = (deleted_at IS NOT NULL)),
    CONSTRAINT ck_clubs_avatar_pair CHECK ((avatar_url IS NULL) = (avatar_public_id IS NULL))
);
-- Tên CLB không trùng giữa các CLB chưa bị xóa (không phân biệt hoa thường, bỏ khoảng trắng hai đầu)
CREATE UNIQUE INDEX ux_clubs_alive_name ON clubs (lower(btrim(name))) WHERE status <> 'DELETED';
CREATE INDEX ix_clubs_search ON clubs (status, visibility, member_count DESC);
CREATE INDEX ix_clubs_name ON clubs (lower(name) varchar_pattern_ops);

ALTER TABLE club_requests ADD CONSTRAINT fk_club_requests_club FOREIGN KEY (club_id) REFERENCES clubs(id);

CREATE TABLE club_members (
    id          UUID PRIMARY KEY,
    club_id     UUID        NOT NULL REFERENCES clubs(id) ON DELETE CASCADE,
    user_id     UUID        NOT NULL REFERENCES club_users(user_id),
    role        VARCHAR(15) NOT NULL,
    joined_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    role_changed_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ux_club_members_club_user UNIQUE (club_id, user_id),
    CONSTRAINT ck_club_members_role CHECK (role IN ('LEADER', 'COLLABORATOR', 'MEMBER'))
);
-- Mỗi CLB đúng một Leader
CREATE UNIQUE INDEX ux_club_members_one_leader ON club_members (club_id) WHERE role = 'LEADER';
CREATE INDEX ix_club_members_user ON club_members (user_id);
CREATE INDEX ix_club_members_club_role ON club_members (club_id, role, joined_at);

CREATE TABLE club_join_requests (
    id            UUID PRIMARY KEY,
    club_id       UUID         NOT NULL REFERENCES clubs(id) ON DELETE CASCADE,
    user_id       UUID         NOT NULL REFERENCES club_users(user_id),
    message       VARCHAR(300),
    status        VARCHAR(10)  NOT NULL DEFAULT 'PENDING',
    reviewed_by   UUID,
    reviewed_at   TIMESTAMPTZ,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_join_requests_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED')),
    CONSTRAINT ck_join_requests_reviewed CHECK ((status IN ('APPROVED', 'REJECTED')) = (reviewed_at IS NOT NULL))
);
CREATE UNIQUE INDEX ux_join_requests_pending ON club_join_requests (club_id, user_id) WHERE status = 'PENDING';
CREATE INDEX ix_join_requests_club ON club_join_requests (club_id, status, created_at);

CREATE TABLE club_invitations (
    id            UUID PRIMARY KEY,
    club_id       UUID        NOT NULL REFERENCES clubs(id) ON DELETE CASCADE,
    inviter_id    UUID        NOT NULL REFERENCES club_users(user_id),
    invitee_id    UUID        NOT NULL REFERENCES club_users(user_id),
    status        VARCHAR(10) NOT NULL DEFAULT 'PENDING',
    expires_at    TIMESTAMPTZ NOT NULL,
    responded_at  TIMESTAMPTZ,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_invitations_self CHECK (inviter_id <> invitee_id),
    CONSTRAINT ck_invitations_status CHECK (status IN ('PENDING', 'ACCEPTED', 'DECLINED', 'REVOKED', 'EXPIRED')),
    CONSTRAINT ck_invitations_responded CHECK ((status = 'PENDING') = (responded_at IS NULL)),
    CONSTRAINT ck_invitations_expiry CHECK (expires_at > created_at)
);
-- Một người chỉ có một lời mời đang chờ cho mỗi CLB (dù nhiều người cùng mời)
CREATE UNIQUE INDEX ux_invitations_pending ON club_invitations (club_id, invitee_id) WHERE status = 'PENDING';
CREATE INDEX ix_invitations_invitee ON club_invitations (invitee_id, status, created_at DESC);
CREATE INDEX ix_invitations_expiry ON club_invitations (expires_at) WHERE status = 'PENDING';

CREATE TABLE processed_events (
    event_id      VARCHAR(64) PRIMARY KEY,
    topic         VARCHAR(100) NOT NULL,
    processed_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
