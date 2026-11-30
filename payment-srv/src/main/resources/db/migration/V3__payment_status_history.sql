CREATE TABLE payment_status_history
(
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    payment_id BIGINT NOT NULL,
    old_status VARCHAR(20) NOT NULL,
    new_status VARCHAR(20) NOT NULL,
    changed_at TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp()
);

ALTER TABLE payment_status_history
    ADD CONSTRAINT FK_payments_payment_status_history
        FOREIGN KEY (payment_id) REFERENCES payments(id);

ALTER TABLE payment_status_history
    ADD CONSTRAINT status_history_no_same_status_chk CHECK ( old_status <> new_status );

ALTER TABLE payment_status_history
ADD CONSTRAINT status_history_old_status_valid_chk CHECK ( old_status IN ('PENDING', 'SUCCEEDED', 'FAILED') );

ALTER TABLE payment_status_history
    ADD CONSTRAINT status_history_new_status_valid_chk CHECK ( new_status IN ('PENDING', 'SUCCEEDED', 'FAILED') );

CREATE INDEX payment_status_history_payment_id_index ON payment_status_history (payment_id);