CREATE TABLE transfer_charges (
                                  transfer_type       transfer_type_enum PRIMARY KEY REFERENCES type_rules (transfer_type),
                                  flat_amount         NUMERIC(19,2) NOT NULL DEFAULT 0 CHECK (flat_amount >= 0),
                                  charge_per_thousand NUMERIC(19,2) NOT NULL DEFAULT 0 CHECK (charge_per_thousand >= 0)
);

INSERT INTO transfer_charges (transfer_type, flat_amount, charge_per_thousand)
VALUES ('SEND_MONEY', 5.00, 0.00),
       ('CASH_OUT',   0.00, 18.50);