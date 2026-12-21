-- Tính năng nhóm: thành viên, ai trả ai nợ, bình chọn, đồ cần mang.
-- Mọi bảng xóa theo chuyến đi (ON DELETE CASCADE).

CREATE TABLE trip_members (
    id         UUID PRIMARY KEY,
    trip_id    UUID        NOT NULL REFERENCES trips (id) ON DELETE CASCADE,
    name       TEXT        NOT NULL CHECK (char_length(name) BETWEEN 1 AND 40),
    created_at TIMESTAMPTZ NOT NULL
);
CREATE UNIQUE INDEX ux_trip_members_name ON trip_members (trip_id, lower(name));

CREATE TABLE trip_expenses (
    id           UUID PRIMARY KEY,
    trip_id      UUID        NOT NULL REFERENCES trips (id) ON DELETE CASCADE,
    title        TEXT        NOT NULL,
    amount_vnd   BIGINT      NOT NULL CHECK (amount_vnd > 0),
    paid_by      TEXT        NOT NULL,
    -- tên những người cùng chia, phân cách bằng dấu xuống dòng (chụp lại lúc thêm)
    split_among  TEXT        NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL
);
CREATE INDEX ix_trip_expenses_trip ON trip_expenses (trip_id);

CREATE TABLE trip_votes (
    id         UUID PRIMARY KEY,
    item_id    UUID        NOT NULL REFERENCES trip_items (id) ON DELETE CASCADE,
    trip_id    UUID        NOT NULL REFERENCES trips (id) ON DELETE CASCADE,
    voter      TEXT        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);
CREATE UNIQUE INDEX ux_trip_votes_voter ON trip_votes (item_id, lower(voter));
CREATE INDEX ix_trip_votes_trip ON trip_votes (trip_id);

CREATE TABLE trip_checklist (
    id         UUID PRIMARY KEY,
    trip_id    UUID        NOT NULL REFERENCES trips (id) ON DELETE CASCADE,
    text       TEXT        NOT NULL,
    assignee   TEXT,
    done       BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX ix_trip_checklist_trip ON trip_checklist (trip_id);
