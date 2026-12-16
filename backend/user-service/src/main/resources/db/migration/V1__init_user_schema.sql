CREATE TABLE user_profiles (
    user_id                  UUID PRIMARY KEY,            -- bằng accounts.id bên Auth, không có FK vì khác database
    display_name             VARCHAR(100) NOT NULL,
    email                    VARCHAR(255) NOT NULL,       -- bản sao từ Auth
    phone_number             VARCHAR(15)  NOT NULL,       -- bản sao từ Auth
    account_status           VARCHAR(25)  NOT NULL,       -- bản sao từ Auth
    avatar_url               VARCHAR(500),
    avatar_public_id         VARCHAR(255),
    date_of_birth            DATE,
    bio                      VARCHAR(500),
    language                 VARCHAR(5)   NOT NULL DEFAULT 'vi',
    onboarding_completed_at  TIMESTAMPTZ,
    total_distance_m         BIGINT       NOT NULL DEFAULT 0,
    total_runs               INT          NOT NULL DEFAULT 0,
    version                  BIGINT       NOT NULL DEFAULT 0,
    created_at               TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at               TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT ck_profiles_display_name   CHECK (length(btrim(display_name)) BETWEEN 2 AND 100),
    CONSTRAINT ck_profiles_account_status CHECK (account_status IN ('PENDING_VERIFICATION', 'ACTIVE', 'LOCKED', 'DELETED')),
    CONSTRAINT ck_profiles_language       CHECK (language IN ('vi', 'en')),
    CONSTRAINT ck_profiles_dob            CHECK (date_of_birth IS NULL OR date_of_birth >= DATE '1900-01-01'),
    CONSTRAINT ck_profiles_totals         CHECK (total_distance_m >= 0 AND total_runs >= 0),
    CONSTRAINT ck_profiles_avatar_pair    CHECK ((avatar_url IS NULL) = (avatar_public_id IS NULL))
);
CREATE INDEX ix_profiles_status_created ON user_profiles (account_status, created_at DESC);
CREATE INDEX ix_profiles_display_name   ON user_profiles (lower(display_name) varchar_pattern_ops);

CREATE TABLE health_profiles (
    user_id                UUID PRIMARY KEY REFERENCES user_profiles(user_id) ON DELETE CASCADE,
    gender                 VARCHAR(10)   NOT NULL,
    height_cm              NUMERIC(4,1)  NOT NULL,
    weight_kg              NUMERIC(4,1)  NOT NULL,
    has_medical_condition  BOOLEAN       NOT NULL,
    other_condition_note   VARCHAR(255),
    updated_at             TIMESTAMPTZ   NOT NULL DEFAULT now(),

    CONSTRAINT ck_health_gender CHECK (gender IN ('MALE', 'FEMALE', 'OTHER')),
    CONSTRAINT ck_health_height CHECK (height_cm BETWEEN 80 AND 250),
    CONSTRAINT ck_health_weight CHECK (weight_kg BETWEEN 20 AND 300),
    CONSTRAINT ck_health_note_needs_condition CHECK (has_medical_condition OR other_condition_note IS NULL)
);

CREATE TABLE medical_conditions (
    id             SMALLSERIAL PRIMARY KEY,
    code           VARCHAR(30)  NOT NULL UNIQUE,
    name_vi        VARCHAR(100) NOT NULL,
    name_en        VARCHAR(100) NOT NULL,
    display_order  SMALLINT     NOT NULL DEFAULT 0,
    is_active      BOOLEAN      NOT NULL DEFAULT TRUE,
    CONSTRAINT ck_conditions_code CHECK (code ~ '^[A-Z_]{2,30}$')
);

CREATE TABLE user_medical_conditions (
    user_id       UUID     NOT NULL REFERENCES health_profiles(user_id) ON DELETE CASCADE,
    condition_id  SMALLINT NOT NULL REFERENCES medical_conditions(id),
    note          VARCHAR(255),
    PRIMARY KEY (user_id, condition_id)
);

CREATE TABLE emergency_contacts (
    id            UUID PRIMARY KEY,
    user_id       UUID         NOT NULL REFERENCES user_profiles(user_id) ON DELETE CASCADE,
    contact_name  VARCHAR(100) NOT NULL,
    phone_number  VARCHAR(15)  NOT NULL,
    relationship  VARCHAR(30),
    is_default    BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT ck_contacts_name  CHECK (length(btrim(contact_name)) BETWEEN 2 AND 100),
    CONSTRAINT ck_contacts_phone CHECK (phone_number ~ '^\+84(3|5|7|8|9)[0-9]{8}$'),
    CONSTRAINT ux_contacts_user_phone UNIQUE (user_id, phone_number)
);
-- Mỗi người tối đa một liên hệ mặc định
CREATE UNIQUE INDEX ux_contacts_one_default ON emergency_contacts (user_id) WHERE is_default;
CREATE INDEX ix_contacts_user ON emergency_contacts (user_id);

CREATE TABLE processed_events (
    event_id      VARCHAR(64) PRIMARY KEY,
    topic         VARCHAR(100) NOT NULL,
    processed_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
