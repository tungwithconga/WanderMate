-- WanderMate: lược đồ ban đầu (PostgreSQL / Supabase)

-- Dữ liệu thô của một điểm đến, gọi API ngoài một lần rồi dùng lại trong 14 ngày
CREATE TABLE destination_cache (
    id              UUID PRIMARY KEY,
    cache_key       TEXT        NOT NULL UNIQUE,   -- place_id của Geoapify
    display_name    TEXT        NOT NULL,
    lat             DOUBLE PRECISION NOT NULL,
    lon             DOUBLE PRECISION NOT NULL,
    payload         JSONB       NOT NULL,          -- places theo nhóm + ảnh bìa
    source_versions JSONB       NOT NULL,          -- {"geoapify":"v2","schema":1}
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_destination_cache_updated ON destination_cache (updated_at);

-- "Đà Lạt", "da lat", "DaLat" -> cùng một cache_key, khỏi geocode lại
CREATE TABLE geocode_alias (
    query_normalized TEXT PRIMARY KEY,
    cache_key        TEXT        NOT NULL,
    display_name     TEXT        NOT NULL,
    lat              DOUBLE PRECISION NOT NULL,
    lon              DOUBLE PRECISION NOT NULL,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Chuyến đi của nhóm: ai có share_token thì xem, ai có mã sửa thì sửa
CREATE TABLE trips (
    id              UUID PRIMARY KEY,
    name            TEXT        NOT NULL,
    destination_key TEXT        NOT NULL,
    destination_name TEXT       NOT NULL,
    start_date      DATE        NOT NULL,
    nights          INT         NOT NULL CHECK (nights BETWEEN 1 AND 14),
    people_count    INT         NOT NULL CHECK (people_count BETWEEN 1 AND 30),
    budget_level    TEXT        NOT NULL,
    styles          TEXT        NOT NULL DEFAULT '',   -- các phong cách, ngăn cách bởi dấu phẩy
    share_token     TEXT        NOT NULL UNIQUE,
    edit_code_hash  TEXT        NOT NULL,
    plan            JSONB,                         -- lịch trình đã áp dụng (nếu có)
    version         BIGINT      NOT NULL DEFAULT 0,
    last_opened_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_trips_last_opened ON trips (last_opened_at);

CREATE TABLE trip_items (
    id           UUID PRIMARY KEY,
    trip_id      UUID        NOT NULL REFERENCES trips (id) ON DELETE CASCADE,
    item_type    TEXT        NOT NULL CHECK (item_type IN ('STAY','FOOD','SPOT','SERVICE','CUSTOM')),
    place_id     TEXT,
    name         TEXT        NOT NULL,
    lat          DOUBLE PRECISION,
    lon          DOUBLE PRECISION,
    day_index    INT,
    slot         TEXT CHECK (slot IN ('MORNING','NOON','AFTERNOON','EVENING')),
    est_cost_vnd BIGINT CHECK (est_cost_vnd >= 0),
    cost_basis   TEXT        NOT NULL DEFAULT 'PER_GROUP' CHECK (cost_basis IN ('PER_PERSON','PER_GROUP','PER_NIGHT')),
    quantity     INT         NOT NULL DEFAULT 1 CHECK (quantity >= 1),
    note         TEXT,
    snapshot     JSONB,                            -- bản chụp thẻ lúc thêm
    added_by     TEXT,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_trip_items_trip ON trip_items (trip_id, day_index, slot);

-- Bảng saved_trip của bản Travel Planner cũ được bỏ: dữ liệu cũ (nếu có) không chuyển sang.
DROP TABLE IF EXISTS saved_trip;
