-- Constraint tests and invariant checks.
-- Run on a FRESH database (docker compose down -v, then start the app).
-- Expected failures are intentional: read each error and confirm it is the rule named in the comment.
-- Schema: migrations V1 to V9.
-- Invariant 3 is EXPECTED to return rows until the service updates balances and writes entries together.

-- ===== accounts: FUNDING =====
-- must FAIL: account_type cannot be NULL
INSERT INTO accounts (balance, phone_number)
VALUES (50000.99, '+8801734600716');

-- must FAIL: account_type is not one of the four allowed values
INSERT INTO accounts (account_type, balance, phone_number)
VALUES ('INVESTMENT', 50000.99, '+8801734600716');

-- must FAIL: a FUNDING account must not have a phone number
INSERT INTO accounts (account_type, balance, phone_number)
VALUES ('FUNDING', 0.00, '+8801734600716');

-- must FAIL: a FUNDING balance cannot be positive
INSERT INTO accounts (account_type, balance)
VALUES ('FUNDING', 50000.00);

-- must SUCCEED (also proves created_at fills itself in)
INSERT INTO accounts (account_type, balance)
VALUES ('FUNDING', 0.00);

-- ===== accounts: FEE =====
-- must FAIL: a FEE account must not have a phone number
INSERT INTO accounts (account_type, balance, phone_number)
VALUES ('FEE', 50000.00, '+8801734600716');

-- must FAIL: a FEE balance cannot be negative
INSERT INTO accounts (account_type, balance)
VALUES ('FEE', -50000.00);

-- must SUCCEED
INSERT INTO accounts (account_type, balance)
VALUES ('FEE', 0.00);

-- ===== accounts: PERSONAL =====
-- must FAIL: a PERSONAL account must have a phone number
INSERT INTO accounts (account_type, balance)
VALUES ('PERSONAL', 5000.00);

-- must FAIL: a PERSONAL balance cannot be negative
INSERT INTO accounts (account_type, balance, phone_number)
VALUES ('PERSONAL', -5000.00, '+8801734600716');

-- must SUCCEED
INSERT INTO accounts (account_type, balance, phone_number)
VALUES ('PERSONAL', 5000.00, '+8801734600716');

-- expect 5000.00
SELECT COALESCE(SUM(balance), 0) FROM accounts;

-- must SUCCEED: the funding account mirrors the issued money
INSERT INTO accounts (account_type, balance)
VALUES ('FUNDING', -5000.00);

-- expect 0.00
SELECT COALESCE(SUM(balance), 0) FROM accounts;

-- must FAIL: two accounts cannot share a phone number
INSERT INTO accounts (account_type, balance, phone_number)
VALUES ('PERSONAL', 50000.00, '+8801734600716');

-- must FAIL: updating a PERSONAL balance below zero
UPDATE accounts
SET balance = -50000.00
WHERE phone_number = '+8801734600716';

-- ===== accounts: AGENT =====
-- must FAIL: an AGENT account must have a phone number
INSERT INTO accounts (account_type, balance)
VALUES ('AGENT', 5000.00);

-- must FAIL: an AGENT balance cannot be negative
INSERT INTO accounts (account_type, balance, phone_number)
VALUES ('AGENT', -5000.00, '+8801734600816');

-- must SUCCEED
INSERT INTO accounts (account_type, balance, phone_number)
VALUES ('AGENT', 6000.00, '+8801734600816');

-- must FAIL: two accounts cannot share a phone number
INSERT INTO accounts (account_type, balance, phone_number)
VALUES ('AGENT', 50000.00, '+8801734600716');

-- expect 6000.00
SELECT COALESCE(SUM(balance), 0) FROM accounts;

-- must SUCCEED
INSERT INTO accounts (account_type, balance)
VALUES ('FUNDING', -6000.00);

-- expect 0.00
SELECT COALESCE(SUM(balance), 0) FROM accounts;


-- ===== type_rules and transfer_charges (seeded by V7 and V8) =====
-- expect 5 rows: FUND_IN, FUND_OUT, CASH_IN, CASH_OUT, SEND_MONEY (no PAYMENT)
SELECT * FROM type_rules ORDER BY transfer_type;

-- expect 2 rows: SEND_MONEY (5.00, 0.00) and CASH_OUT (0.00, 18.50)
SELECT * FROM transfer_charges ORDER BY transfer_type;

-- must FAIL: min_amount must be positive
INSERT INTO type_rules (transfer_type, sender_account_type, receiver_account_type, min_amount)
VALUES ('PAYMENT', 'PERSONAL', 'AGENT', 0);

-- must FAIL: a transfer_type can have only one rule (primary key)
INSERT INTO type_rules (transfer_type, sender_account_type, receiver_account_type, min_amount)
VALUES ('CASH_OUT', 'PERSONAL', 'AGENT', 200);

-- must FAIL: a charge cannot exist for a type with no rule (PAYMENT has none)
INSERT INTO transfer_charges (transfer_type, flat_amount, charge_per_thousand)
VALUES ('PAYMENT', 0.00, 1.50);

-- must FAIL: a type can have only one charge row (primary key)
INSERT INTO transfer_charges (transfer_type, flat_amount, charge_per_thousand)
VALUES ('CASH_OUT', 0.00, 20.00);

-- must FAIL: flat_amount cannot be negative
INSERT INTO transfer_charges (transfer_type, flat_amount, charge_per_thousand)
VALUES ('CASH_IN', -1.00, 0.00);

-- must FAIL: charge_per_thousand cannot be NULL
INSERT INTO transfer_charges (transfer_type, flat_amount, charge_per_thousand)
VALUES ('CASH_IN', 0.00, NULL);


-- ===== transfers =====
-- Personal = +8801734600716, agent = +8801734600816. CASH_OUT is PERSONAL -> AGENT.

-- must FAIL: transfer_type cannot be NULL
INSERT INTO transfers (amount, transfer_status, idempotency_key, sender_account_id, receiver_account_id)
VALUES (500.00, 'PENDING', '00000000-0000-0000-0000-000000000001',
        (SELECT id FROM accounts WHERE phone_number = '+8801734600716'),
        (SELECT id FROM accounts WHERE phone_number = '+8801734600816'));

-- must FAIL: transfer_type is not one of the allowed values
INSERT INTO transfers (transfer_type, amount, transfer_status, idempotency_key, sender_account_id, receiver_account_id)
VALUES ('PAY_BILL', 500.00, 'PENDING', '00000000-0000-0000-0000-000000000001',
        (SELECT id FROM accounts WHERE phone_number = '+8801734600716'),
        (SELECT id FROM accounts WHERE phone_number = '+8801734600816'));

-- must FAIL: PAYMENT has no row in type_rules (transfers_type_has_rule)
INSERT INTO transfers (transfer_type, amount, transfer_status, idempotency_key, sender_account_id, receiver_account_id)
VALUES ('PAYMENT', 500.00, 'PENDING', '00000000-0000-0000-0000-000000000001',
        (SELECT id FROM accounts WHERE phone_number = '+8801734600716'),
        (SELECT id FROM accounts WHERE phone_number = '+8801734600816'));

-- must FAIL: amount cannot be NULL
INSERT INTO transfers (transfer_type, transfer_status, idempotency_key, sender_account_id, receiver_account_id)
VALUES ('CASH_OUT', 'PENDING', '00000000-0000-0000-0000-000000000001',
        (SELECT id FROM accounts WHERE phone_number = '+8801734600716'),
        (SELECT id FROM accounts WHERE phone_number = '+8801734600816'));

-- must FAIL: amount must be positive
INSERT INTO transfers (transfer_type, amount, transfer_status, idempotency_key, sender_account_id, receiver_account_id)
VALUES ('CASH_OUT', 0, 'PENDING', '00000000-0000-0000-0000-000000000001',
        (SELECT id FROM accounts WHERE phone_number = '+8801734600716'),
        (SELECT id FROM accounts WHERE phone_number = '+8801734600816'));

-- must FAIL: transfer_status cannot be NULL
INSERT INTO transfers (transfer_type, amount, idempotency_key, sender_account_id, receiver_account_id)
VALUES ('CASH_OUT', 500.00, '00000000-0000-0000-0000-000000000001',
        (SELECT id FROM accounts WHERE phone_number = '+8801734600716'),
        (SELECT id FROM accounts WHERE phone_number = '+8801734600816'));

-- must FAIL: transfer_status is not one of the allowed values
INSERT INTO transfers (transfer_type, amount, transfer_status, idempotency_key, sender_account_id, receiver_account_id)
VALUES ('CASH_OUT', 500.00, 'DELAYED', '00000000-0000-0000-0000-000000000001',
        (SELECT id FROM accounts WHERE phone_number = '+8801734600716'),
        (SELECT id FROM accounts WHERE phone_number = '+8801734600816'));

-- must FAIL: idempotency_key cannot be NULL
INSERT INTO transfers (transfer_type, amount, transfer_status, sender_account_id, receiver_account_id)
VALUES ('CASH_OUT', 500.00, 'PENDING',
        (SELECT id FROM accounts WHERE phone_number = '+8801734600716'),
        (SELECT id FROM accounts WHERE phone_number = '+8801734600816'));

-- must FAIL: sender_account_id cannot be NULL
INSERT INTO transfers (transfer_type, amount, transfer_status, idempotency_key, receiver_account_id)
VALUES ('CASH_OUT', 500.00, 'PENDING', '00000000-0000-0000-0000-000000000001',
        (SELECT id FROM accounts WHERE phone_number = '+8801734600816'));

-- must FAIL: receiver_account_id cannot be NULL
INSERT INTO transfers (transfer_type, amount, transfer_status, idempotency_key, sender_account_id)
VALUES ('CASH_OUT', 500.00, 'PENDING', '00000000-0000-0000-0000-000000000001',
        (SELECT id FROM accounts WHERE phone_number = '+8801734600716'));

-- must FAIL: sender_account_id does not exist (foreign key)
INSERT INTO transfers (transfer_type, amount, transfer_status, idempotency_key, sender_account_id, receiver_account_id)
VALUES ('CASH_OUT', 500.00, 'PENDING', '00000000-0000-0000-0000-000000000001',
        999999,
        (SELECT id FROM accounts WHERE phone_number = '+8801734600816'));

-- must FAIL: receiver_account_id does not exist (foreign key)
INSERT INTO transfers (transfer_type, amount, transfer_status, idempotency_key, sender_account_id, receiver_account_id)
VALUES ('CASH_OUT', 500.00, 'PENDING', '00000000-0000-0000-0000-000000000001',
        (SELECT id FROM accounts WHERE phone_number = '+8801734600716'),
        999999);

-- must FAIL: sender and receiver are the same account (transfers_sender_receiver_differ)
INSERT INTO transfers (transfer_type, amount, transfer_status, idempotency_key, sender_account_id, receiver_account_id)
VALUES ('CASH_OUT', 500.00, 'PENDING', '00000000-0000-0000-0000-000000000001',
        (SELECT id FROM accounts WHERE phone_number = '+8801734600716'),
        (SELECT id FROM accounts WHERE phone_number = '+8801734600716'));

-- must SUCCEED: a PENDING transfer, so no entries (also proves transfer_time fills itself in)
INSERT INTO transfers (transfer_type, amount, transfer_status, idempotency_key, sender_account_id, receiver_account_id)
VALUES ('CASH_OUT', 500.00, 'PENDING', '00000000-0000-0000-0000-000000000001',
        (SELECT id FROM accounts WHERE phone_number = '+8801734600716'),
        (SELECT id FROM accounts WHERE phone_number = '+8801734600816'));

-- must FAIL: duplicate idempotency_key (the same key as the row above)
INSERT INTO transfers (transfer_type, amount, transfer_status, idempotency_key, sender_account_id, receiver_account_id)
VALUES ('CASH_OUT', 500.00, 'PENDING', '00000000-0000-0000-0000-000000000001',
        (SELECT id FROM accounts WHERE phone_number = '+8801734600716'),
        (SELECT id FROM accounts WHERE phone_number = '+8801734600816'));

-- expect 0.00: transfers never touch account balances
SELECT COALESCE(SUM(balance), 0) FROM accounts;

-- must SUCCEED: completed transfer 1, CASH_OUT of 500 (key ...0002). Fee: 500 * 18.5 / 1000 = 9.25
INSERT INTO transfers (transfer_type, amount, transfer_status, idempotency_key, sender_account_id, receiver_account_id)
VALUES ('CASH_OUT', 500.00, 'COMPLETED', '00000000-0000-0000-0000-000000000002',
        (SELECT id FROM accounts WHERE phone_number = '+8801734600716'),
        (SELECT id FROM accounts WHERE phone_number = '+8801734600816'));

-- must SUCCEED: completed transfer 2, CASH_OUT of 5000 (key ...0003)
INSERT INTO transfers (transfer_type, amount, transfer_status, idempotency_key, sender_account_id, receiver_account_id)
VALUES ('CASH_OUT', 5000.00, 'COMPLETED', '00000000-0000-0000-0000-000000000003',
        (SELECT id FROM accounts WHERE phone_number = '+8801734600716'),
        (SELECT id FROM accounts WHERE phone_number = '+8801734600816'));

-- must SUCCEED: a FAILED transfer, CASH_IN of 5000 from agent to personal, so no entries (key ...0004)
INSERT INTO transfers (transfer_type, amount, transfer_status, idempotency_key, sender_account_id, receiver_account_id)
VALUES ('CASH_IN', 5000.00, 'FAILED', '00000000-0000-0000-0000-000000000004',
        (SELECT id FROM accounts WHERE phone_number = '+8801734600816'),
        (SELECT id FROM accounts WHERE phone_number = '+8801734600716'));


-- ===== ledger_entries =====
-- must FAIL: account_id does not exist
INSERT INTO ledger_entries (account_id, transfer_id, amount, entry_type)
VALUES (999999,
        (SELECT id FROM transfers WHERE idempotency_key = '00000000-0000-0000-0000-000000000002'),
        500.00, 'PRINCIPAL');

-- must FAIL: transfer_id does not exist
INSERT INTO ledger_entries (account_id, transfer_id, amount, entry_type)
VALUES ((SELECT id FROM accounts WHERE phone_number = '+8801734600716'),
        999999,
        500.00, 'PRINCIPAL');

-- must FAIL: account_id cannot be NULL
INSERT INTO ledger_entries (transfer_id, amount, entry_type)
VALUES ((SELECT id FROM transfers WHERE idempotency_key = '00000000-0000-0000-0000-000000000002'),
        500.00, 'PRINCIPAL');

-- must FAIL: transfer_id cannot be NULL
INSERT INTO ledger_entries (account_id, amount, entry_type)
VALUES ((SELECT id FROM accounts WHERE phone_number = '+8801734600716'),
        500.00, 'PRINCIPAL');

-- must FAIL: amount cannot be NULL
INSERT INTO ledger_entries (account_id, transfer_id, entry_type)
VALUES ((SELECT id FROM accounts WHERE phone_number = '+8801734600716'),
        (SELECT id FROM transfers WHERE idempotency_key = '00000000-0000-0000-0000-000000000002'),
        'PRINCIPAL');

-- must FAIL: entry_type cannot be NULL
INSERT INTO ledger_entries (account_id, transfer_id, amount)
VALUES ((SELECT id FROM accounts WHERE phone_number = '+8801734600716'),
        (SELECT id FROM transfers WHERE idempotency_key = '00000000-0000-0000-0000-000000000002'),
        500.00);

-- must FAIL: an entry amount cannot be zero
INSERT INTO ledger_entries (account_id, transfer_id, amount, entry_type)
VALUES ((SELECT id FROM accounts WHERE phone_number = '+8801734600716'),
        (SELECT id FROM transfers WHERE idempotency_key = '00000000-0000-0000-0000-000000000002'),
        0.00, 'PRINCIPAL');

-- must FAIL: entry_type is not one of the allowed values
INSERT INTO ledger_entries (account_id, transfer_id, amount, entry_type)
VALUES ((SELECT id FROM accounts WHERE phone_number = '+8801734600716'),
        (SELECT id FROM transfers WHERE idempotency_key = '00000000-0000-0000-0000-000000000002'),
        500.00, 'FUND');

-- ----- transfer 1 (key ...0002): cash-out of 500 with a 9.25 fee -----
-- must SUCCEED: personal pays the principal (also proves created_at fills itself in)
INSERT INTO ledger_entries (account_id, transfer_id, amount, entry_type)
VALUES ((SELECT id FROM accounts WHERE phone_number = '+8801734600716'),
        (SELECT id FROM transfers WHERE idempotency_key = '00000000-0000-0000-0000-000000000002'),
        -500.00, 'PRINCIPAL');

-- must SUCCEED: personal pays the fee
INSERT INTO ledger_entries (account_id, transfer_id, amount, entry_type)
VALUES ((SELECT id FROM accounts WHERE phone_number = '+8801734600716'),
        (SELECT id FROM transfers WHERE idempotency_key = '00000000-0000-0000-0000-000000000002'),
        -9.25, 'FEE');

-- must SUCCEED: agent receives the principal
INSERT INTO ledger_entries (account_id, transfer_id, amount, entry_type)
VALUES ((SELECT id FROM accounts WHERE phone_number = '+8801734600816'),
        (SELECT id FROM transfers WHERE idempotency_key = '00000000-0000-0000-0000-000000000002'),
        500.00, 'PRINCIPAL');

-- must SUCCEED: the fee account receives the fee
INSERT INTO ledger_entries (account_id, transfer_id, amount, entry_type)
VALUES ((SELECT id FROM accounts WHERE account_type = 'FEE'),
        (SELECT id FROM transfers WHERE idempotency_key = '00000000-0000-0000-0000-000000000002'),
        9.25, 'FEE');

-- expect 0.00: transfer 1 sums to zero
SELECT SUM(amount) FROM ledger_entries
WHERE transfer_id = (SELECT id FROM transfers WHERE idempotency_key = '00000000-0000-0000-0000-000000000002');

-- ----- transfer 2 (key ...0003): cash-out of 5000 (no fee entries, to keep the test short) -----
-- expect ONE row: transfer 2 is COMPLETED but has no entries yet
SELECT t.id
FROM transfers t
         LEFT JOIN ledger_entries le ON le.transfer_id = t.id
WHERE t.transfer_status = 'COMPLETED'
  AND le.id IS NULL;

-- must SUCCEED: half of transfer 2 (the debit)
INSERT INTO ledger_entries (account_id, transfer_id, amount, entry_type)
VALUES ((SELECT id FROM accounts WHERE phone_number = '+8801734600716'),
        (SELECT id FROM transfers WHERE idempotency_key = '00000000-0000-0000-0000-000000000003'),
        -5000.00, 'PRINCIPAL');

-- expect an EMPTY result: transfer 2 now has an entry
SELECT t.id
FROM transfers t
         LEFT JOIN ledger_entries le ON le.transfer_id = t.id
WHERE t.transfer_status = 'COMPLETED'
  AND le.id IS NULL;

-- expect ONE row: transfer 2 with total -5000.00, because the credit is missing
SELECT t.id, SUM(le.amount) AS total
FROM transfers t
         JOIN ledger_entries le ON le.transfer_id = t.id
WHERE t.transfer_status = 'COMPLETED'
GROUP BY t.id
HAVING SUM(le.amount) <> 0;

-- must SUCCEED: the other half of transfer 2 (the credit)
INSERT INTO ledger_entries (account_id, transfer_id, amount, entry_type)
VALUES ((SELECT id FROM accounts WHERE phone_number = '+8801734600816'),
        (SELECT id FROM transfers WHERE idempotency_key = '00000000-0000-0000-0000-000000000003'),
        5000.00, 'PRINCIPAL');

-- expect an EMPTY result: every COMPLETED transfer now sums to zero
SELECT t.id, SUM(le.amount) AS total
FROM transfers t
         JOIN ledger_entries le ON le.transfer_id = t.id
WHERE t.transfer_status = 'COMPLETED'
GROUP BY t.id
HAVING SUM(le.amount) <> 0;

-- must FAIL: an account that entries point to cannot be deleted
DELETE FROM accounts
WHERE phone_number = '+8801734600716';

-- must FAIL: a transfer that entries point to cannot be deleted
DELETE FROM transfers
WHERE idempotency_key = '00000000-0000-0000-0000-000000000002';

-- ----- PENDING and FAILED transfers must have no entries -----
-- Violation on purpose: an entry on the PENDING transfer (key ...0001). The database accepts it.
INSERT INTO ledger_entries (account_id, transfer_id, amount, entry_type)
VALUES ((SELECT id FROM accounts WHERE phone_number = '+8801734600816'),
        (SELECT id FROM transfers WHERE idempotency_key = '00000000-0000-0000-0000-000000000001'),
        5000.00, 'PRINCIPAL');

-- expect ONE row: the check catches the violation
SELECT t.id, t.transfer_status
FROM transfers t
         JOIN ledger_entries le ON le.transfer_id = t.id
WHERE t.transfer_status IN ('FAILED', 'PENDING');

-- remove the violation
DELETE FROM ledger_entries
WHERE transfer_id IN (
    SELECT id FROM transfers
    WHERE transfer_status IN ('PENDING', 'FAILED')
);

-- expect an EMPTY result: FAILED and PENDING transfers have no entries
SELECT t.id, t.transfer_status
FROM transfers t
         JOIN ledger_entries le ON le.transfer_id = t.id
WHERE t.transfer_status IN ('FAILED', 'PENDING');


-- ===== invariant 11: account types match the rule for the transfer type =====
-- Violation on purpose: SEND_MONEY must be PERSONAL -> PERSONAL, this one is PERSONAL -> AGENT.
-- The database accepts it, because only the service and this query check it (key ...0005).
INSERT INTO transfers (transfer_type, amount, transfer_status, idempotency_key, sender_account_id, receiver_account_id)
VALUES ('SEND_MONEY', 500.00, 'PENDING', '00000000-0000-0000-0000-000000000005',
        (SELECT id FROM accounts WHERE phone_number = '+8801734600716'),
        (SELECT id FROM accounts WHERE phone_number = '+8801734600816'));

-- expect ONE row: the SEND_MONEY transfer (sender PERSONAL, receiver AGENT, expected receiver PERSONAL)
SELECT t.id, t.transfer_type,
       s.account_type AS sender_type,
       r.account_type AS receiver_type,
       tr.sender_account_type   AS expected_sender,
       tr.receiver_account_type AS expected_receiver
FROM transfers t
         JOIN accounts s ON s.id = t.sender_account_id
         JOIN accounts r ON r.id = t.receiver_account_id
         JOIN type_rules tr ON tr.transfer_type = t.transfer_type
WHERE s.account_type <> tr.sender_account_type
   OR r.account_type <> tr.receiver_account_type;

-- remove the violation
DELETE FROM transfers
WHERE idempotency_key = '00000000-0000-0000-0000-000000000005';


-- ===== invariants 9 and 10: a COMPLETED transfer with only FEE entries =====
-- Violation on purpose: a COMPLETED CASH_OUT of 500 whose entries are only the fee pair (key ...0006).
-- Its entries sum to zero, so invariants 1 and 8 pass. Only 9 and 10 can see it.
INSERT INTO transfers (transfer_type, amount, transfer_status, idempotency_key, sender_account_id, receiver_account_id)
VALUES ('CASH_OUT', 500.00, 'COMPLETED', '00000000-0000-0000-0000-000000000006',
        (SELECT id FROM accounts WHERE phone_number = '+8801734600716'),
        (SELECT id FROM accounts WHERE phone_number = '+8801734600816'));

INSERT INTO ledger_entries (account_id, transfer_id, amount, entry_type)
VALUES ((SELECT id FROM accounts WHERE phone_number = '+8801734600716'),
        (SELECT id FROM transfers WHERE idempotency_key = '00000000-0000-0000-0000-000000000006'),
        -9.25, 'FEE');

INSERT INTO ledger_entries (account_id, transfer_id, amount, entry_type)
VALUES ((SELECT id FROM accounts WHERE account_type = 'FEE'),
        (SELECT id FROM transfers WHERE idempotency_key = '00000000-0000-0000-0000-000000000006'),
        9.25, 'FEE');

-- expect an EMPTY result: invariant 1 does not notice (entries sum to zero)
SELECT t.id, COALESCE(SUM(le.amount), 0) AS total
FROM transfers t
         LEFT JOIN ledger_entries le ON le.transfer_id = t.id
GROUP BY t.id
HAVING COALESCE(SUM(le.amount), 0) <> 0;

-- Invariant 9: expect ONE row, the broken transfer (credits 0 and debits 0, but amount 500)
SELECT t.id, t.amount,
       SUM(le.amount) FILTER (WHERE le.amount > 0) AS credits,
    SUM(le.amount) FILTER (WHERE le.amount < 0) AS debits
FROM transfers t
         LEFT JOIN ledger_entries le ON le.transfer_id = t.id AND le.entry_type = 'PRINCIPAL'
WHERE t.transfer_status = 'COMPLETED'
GROUP BY t.id
HAVING COALESCE(SUM(le.amount) FILTER (WHERE le.amount > 0), 0) <> t.amount
    OR COALESCE(SUM(le.amount) FILTER (WHERE le.amount < 0), 0) <> -t.amount;

-- Invariant 10: expect ONE row, the broken transfer (both principal entries are missing)
SELECT t.id, t.sender_account_id, t.receiver_account_id,
       debit_le.account_id  AS debit_account,
       credit_le.account_id AS credit_account
FROM transfers t
         LEFT JOIN ledger_entries debit_le
                   ON debit_le.transfer_id = t.id
                       AND debit_le.entry_type = 'PRINCIPAL'
                       AND debit_le.amount < 0
         LEFT JOIN ledger_entries credit_le
                   ON credit_le.transfer_id = t.id
                       AND credit_le.entry_type = 'PRINCIPAL'
                       AND credit_le.amount > 0
WHERE t.transfer_status = 'COMPLETED'
  AND (debit_le.account_id IS DISTINCT FROM t.sender_account_id
    OR credit_le.account_id IS DISTINCT FROM t.receiver_account_id);

-- remove the violation
DELETE FROM ledger_entries
WHERE transfer_id = (SELECT id FROM transfers WHERE idempotency_key = '00000000-0000-0000-0000-000000000006');

DELETE FROM transfers
WHERE idempotency_key = '00000000-0000-0000-0000-000000000006';


-- ===== final invariant checks on the healthy data =====
-- Invariant 4: expect 0.00
SELECT COALESCE(SUM(amount), 0) FROM ledger_entries;

-- Invariant 3: rows are EXPECTED here. The script writes entries without updating balances,
-- so every account with a balance or entries shows up. This empties once the service updates
-- balances and writes entries in one transaction.
SELECT a.id, a.balance, COALESCE(SUM(le.amount), 0) AS entries_sum
FROM accounts a
         LEFT JOIN ledger_entries le ON le.account_id = a.id
GROUP BY a.id
HAVING a.balance <> COALESCE(SUM(le.amount), 0);

-- Invariant 9: expect an EMPTY result
SELECT t.id, t.amount,
       SUM(le.amount) FILTER (WHERE le.amount > 0) AS credits,
    SUM(le.amount) FILTER (WHERE le.amount < 0) AS debits
FROM transfers t
         LEFT JOIN ledger_entries le ON le.transfer_id = t.id AND le.entry_type = 'PRINCIPAL'
WHERE t.transfer_status = 'COMPLETED'
GROUP BY t.id
HAVING COALESCE(SUM(le.amount) FILTER (WHERE le.amount > 0), 0) <> t.amount
    OR COALESCE(SUM(le.amount) FILTER (WHERE le.amount < 0), 0) <> -t.amount;

-- Invariant 10: expect an EMPTY result
SELECT t.id, t.sender_account_id, t.receiver_account_id,
       debit_le.account_id  AS debit_account,
       credit_le.account_id AS credit_account
FROM transfers t
         LEFT JOIN ledger_entries debit_le
                   ON debit_le.transfer_id = t.id
                       AND debit_le.entry_type = 'PRINCIPAL'
                       AND debit_le.amount < 0
         LEFT JOIN ledger_entries credit_le
                   ON credit_le.transfer_id = t.id
                       AND credit_le.entry_type = 'PRINCIPAL'
                       AND credit_le.amount > 0
WHERE t.transfer_status = 'COMPLETED'
  AND (debit_le.account_id IS DISTINCT FROM t.sender_account_id
    OR credit_le.account_id IS DISTINCT FROM t.receiver_account_id);

-- Invariant 11: expect an EMPTY result
SELECT t.id, t.transfer_type
FROM transfers t
         JOIN accounts s ON s.id = t.sender_account_id
         JOIN accounts r ON r.id = t.receiver_account_id
         JOIN type_rules tr ON tr.transfer_type = t.transfer_type
WHERE s.account_type <> tr.sender_account_type
   OR r.account_type <> tr.receiver_account_type;