ALTER TABLE transfers
    ADD CONSTRAINT transfers_type_has_rule
        FOREIGN KEY (transfer_type) REFERENCES type_rules (transfer_type);
