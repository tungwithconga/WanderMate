-- Lịch trình AI đã tạo: cùng tiêu chí thì không gọi Gemini lần hai
CREATE TABLE itinerary_cache (
    cache_hash  TEXT PRIMARY KEY,                 -- sha256(cache_key + ngày + người + ngân sách + phong cách + phiên bản prompt)
    cache_key   TEXT        NOT NULL,
    payload     JSONB       NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_itinerary_cache_created ON itinerary_cache (created_at);
