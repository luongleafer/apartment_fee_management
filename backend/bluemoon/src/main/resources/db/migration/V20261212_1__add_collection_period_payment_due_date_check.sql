ALTER TABLE collection_period
    ADD CONSTRAINT chk_collection_period_payment_due_date CHECK (payment_due_date >= end_date);
