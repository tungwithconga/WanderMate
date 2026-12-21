-- Phase 1: Trạng thái từng mục lịch trình và thông tin thực chiến ngoài thực địa
ALTER TABLE trip_items
    ADD COLUMN status            TEXT NOT NULL DEFAULT 'CONFIRMED'
        CHECK (status IN ('OPTION', 'CONFIRMED', 'DONE', 'SKIPPED')),
    ADD COLUMN phone             TEXT,
    ADD COLUMN booking_status    TEXT
        CHECK (booking_status IS NULL OR booking_status IN ('UNBOOKED', 'DEPOSITED', 'BOOKED')),
    ADD COLUMN booking_code      TEXT,
    ADD COLUMN ticket_url        TEXT,
    ADD COLUMN participant_names TEXT;
