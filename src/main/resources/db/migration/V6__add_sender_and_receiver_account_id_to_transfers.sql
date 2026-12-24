ALTER TABLE transfers
    ADD COLUMN sender_account_id   BIGINT NOT NULL REFERENCES accounts (id),
    ADD COLUMN receiver_account_id BIGINT NOT NULL REFERENCES accounts (id),
    ADD CONSTRAINT transfers_sender_receiver_differ
        CHECK (sender_account_id <> receiver_account_id);