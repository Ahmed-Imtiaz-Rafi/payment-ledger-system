CREATE TABLE type_rules (
                            transfer_type         transfer_type_enum PRIMARY KEY,
                            sender_account_type   account_type_enum  NOT NULL,
                            receiver_account_type account_type_enum  NOT NULL,
                            min_amount            NUMERIC(19,2)      NOT NULL CHECK (min_amount > 0)
);

INSERT INTO type_rules (transfer_type, sender_account_type, receiver_account_type, min_amount)
VALUES ('FUND_IN',    'FUNDING',  'AGENT',    1000),
       ('FUND_OUT',   'AGENT',    'FUNDING',  1000),
       ('CASH_IN',    'AGENT',    'PERSONAL',  200),
       ('CASH_OUT',   'PERSONAL', 'AGENT',     200),
       ('SEND_MONEY', 'PERSONAL', 'PERSONAL',   10);