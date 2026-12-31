-- Việc 3: Cho phép ghi nhận khoản đã chuyển tiền thanh toán nợ giữa hai thành viên (SETTLEMENT)
ALTER TABLE trip_expenses
    DROP CONSTRAINT IF EXISTS trip_expenses_expense_type_check;

ALTER TABLE trip_expenses
    ADD CONSTRAINT trip_expenses_expense_type_check
        CHECK (expense_type IN ('EXPENSE', 'FUND_CONTRIBUTION', 'FUND_EXPENSE', 'SETTLEMENT'));
