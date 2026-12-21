-- Phase 2: Quỹ chung (Group Kitty) và liên kết khoản thực chi với mục dự toán
ALTER TABLE trip_expenses
    ADD COLUMN expense_type TEXT NOT NULL DEFAULT 'EXPENSE'
        CHECK (expense_type IN ('EXPENSE', 'FUND_CONTRIBUTION', 'FUND_EXPENSE')),
    ADD COLUMN trip_item_id UUID REFERENCES trip_items (id) ON DELETE SET NULL;

CREATE INDEX ix_trip_expenses_item ON trip_expenses (trip_item_id);
