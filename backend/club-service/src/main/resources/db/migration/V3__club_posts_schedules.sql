-- Club Service phần 3/3: hoạt động (bài đăng) và lịch tập

-- "Hoạt động của CLB": bài đăng do Collaborator trở lên viết
CREATE TABLE club_posts (
    id               UUID PRIMARY KEY,
    club_id          UUID          NOT NULL REFERENCES clubs(id) ON DELETE CASCADE,
    author_id        UUID          NOT NULL REFERENCES club_users(user_id),
    title            VARCHAR(150)  NOT NULL,
    content          VARCHAR(5000) NOT NULL,
    image_url        VARCHAR(500),
    image_public_id  VARCHAR(255),
    pinned           BOOLEAN       NOT NULL DEFAULT FALSE,
    version          BIGINT        NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_posts_title CHECK (length(btrim(title)) BETWEEN 3 AND 150),
    CONSTRAINT ck_posts_content CHECK (length(btrim(content)) BETWEEN 1 AND 5000),
    CONSTRAINT ck_posts_image_pair CHECK ((image_url IS NULL) = (image_public_id IS NULL))
);
CREATE INDEX ix_posts_club ON club_posts (club_id, pinned DESC, created_at DESC);

-- "Lịch tập": buổi tập chung lặp lại hằng tuần
CREATE TABLE club_training_schedules (
    id                UUID PRIMARY KEY,
    club_id           UUID          NOT NULL REFERENCES clubs(id) ON DELETE CASCADE,
    title             VARCHAR(100)  NOT NULL,
    day_of_week       SMALLINT      NOT NULL,
    start_time        TIME          NOT NULL,
    duration_minutes  SMALLINT      NOT NULL,
    location_name     VARCHAR(200)  NOT NULL,
    latitude          DOUBLE PRECISION,
    longitude         DOUBLE PRECISION,
    note              VARCHAR(500),
    active            BOOLEAN       NOT NULL DEFAULT TRUE,
    created_by        UUID          NOT NULL,
    created_at        TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_schedules_title CHECK (length(btrim(title)) BETWEEN 3 AND 100),
    -- 1 = Thứ Hai ... 7 = Chủ Nhật (ISO-8601, khớp java.time.DayOfWeek)
    CONSTRAINT ck_schedules_day CHECK (day_of_week BETWEEN 1 AND 7),
    CONSTRAINT ck_schedules_duration CHECK (duration_minutes BETWEEN 15 AND 300),
    CONSTRAINT ck_schedules_location CHECK (length(btrim(location_name)) BETWEEN 3 AND 200),
    CONSTRAINT ck_schedules_coords CHECK (
        (latitude IS NULL AND longitude IS NULL)
        OR (latitude BETWEEN -90 AND 90 AND longitude BETWEEN -180 AND 180))
);
CREATE INDEX ix_schedules_club ON club_training_schedules (club_id, active, day_of_week, start_time);
