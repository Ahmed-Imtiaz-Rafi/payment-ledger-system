# Invariants

Rules that must be true at every moment, even under crashes, retries, and load.
Each has a check I can run. Checks are either **constraint-enforced** (the
database refuses violations itself) or **query-verified** (I run a query after
tests or load to confirm).

Queries that list broken rows should return an **empty result** when the ledger
is healthy. Queries that return a single number say which value to expect.

## 1. Every transfer's entries sum to zero
- Type: query-verified
- Check: expect an empty result.

```sql
SELECT t.id, COALESCE(SUM(le.amount), 0) AS total
FROM transfers t
         LEFT JOIN ledger_entries le ON le.transfer_id = t.id
GROUP BY t.id
HAVING COALESCE(SUM(le.amount), 0) <> 0;
```

## 2. Every account except the funding account stays at or above zero; the funding account stays at or below zero
- Type: constraint-enforced
- Check: the `accounts_balance_by_type` constraint.

```sql
CHECK (
    (account_type = 'FUNDING' AND balance <= 0)
    OR
    (account_type <> 'FUNDING' AND balance >= 0)
)
```

## 3. A stored balance equals the sum of that account's entries
- Type: query-verified
- Check: expect an empty result.
- Note: this returns rows until the service updates `accounts.balance` and writes the entries in the same transaction. Until then, rows here are expected and are not a bug.

```sql
SELECT a.id, a.balance, COALESCE(SUM(le.amount), 0) AS entries_sum
FROM accounts a
         LEFT JOIN ledger_entries le ON le.account_id = a.id
GROUP BY a.id
HAVING a.balance <> COALESCE(SUM(le.amount), 0);
```

## 4. The sum of all entries in the system is zero
- Type: query-verified
- Check: expect exactly 0.00.

```sql
SELECT COALESCE(SUM(amount), 0) FROM ledger_entries;
```

## 5. The sum of all account balances, funding account included, is zero
- Type: query-verified
- Check: expect exactly 0.00.

```sql
SELECT COALESCE(SUM(balance), 0) FROM accounts;
```

## 6. No two transfers share an idempotency key
- Type: constraint-enforced
- Check: the `UNIQUE` constraint on `transfers.idempotency_key`.

## 7. Every transfer amount is positive
- Type: constraint-enforced
- Check: the `amount_positive` constraint.

## 8. A COMPLETED transfer has entries that sum to zero; PENDING and FAILED transfers have no entries
- Type: query-verified
- Checks: three queries, each expecting an empty result.

COMPLETED transfers that have no entries at all:

```sql
SELECT t.id
FROM transfers t
         LEFT JOIN ledger_entries le ON le.transfer_id = t.id
WHERE t.transfer_status = 'COMPLETED'
  AND le.id IS NULL;
```

COMPLETED transfers whose entries do not sum to zero:

```sql
SELECT t.id, SUM(le.amount) AS total
FROM transfers t
         JOIN ledger_entries le ON le.transfer_id = t.id
WHERE t.transfer_status = 'COMPLETED'
GROUP BY t.id
HAVING SUM(le.amount) <> 0;
```

PENDING or FAILED transfers that have entries:

```sql
SELECT t.id, t.transfer_status
FROM transfers t
         JOIN ledger_entries le ON le.transfer_id = t.id
WHERE t.transfer_status IN ('FAILED', 'PENDING');
```

## 9. A transfer's amount agrees with its entries
- Type: query-verified
- Check: expect an empty result.
- Note: a transfer's `amount` is the principal only. The fee lives in separate `FEE` entries and is not part of the amount. The check sums the positive and negative `PRINCIPAL` entries separately, so it still holds if a transfer's principal is ever split across several entries.

```sql
SELECT t.id, t.amount,
       SUM(le.amount) FILTER (WHERE le.amount > 0) AS credits,
    SUM(le.amount) FILTER (WHERE le.amount < 0) AS debits
FROM transfers t
         LEFT JOIN ledger_entries le ON le.transfer_id = t.id and le.entry_type = 'PRINCIPAL'
WHERE t.transfer_status = 'COMPLETED'
GROUP BY t.id
HAVING COALESCE(SUM(le.amount) FILTER (WHERE le.amount > 0), 0) <> t.amount
    OR COALESCE(SUM(le.amount) FILTER (WHERE le.amount < 0), 0) <> -t.amount;
```

## 10. A COMPLETED transfer's principal entries match its sender and receiver
- Type: query-verified
- Check: expect an empty result.
- Note: the PRINCIPAL debit entry's account must equal `sender_account_id`, and the PRINCIPAL credit entry's account must equal `receiver_account_id`. A missing entry also counts as a mismatch. FEE entries are ignored. FEE_RELEASE transfers have FEE as the sender, so the PRINCIPAL debit entry must belong to the FEE account.
```sql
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
 ```

## 11. A transfer's sender and receiver account types match the rule for its transfer type
- Type: query-verified
- Check: expect an empty result.
- Note: `transfers.transfer_type` has a foreign key to `type_rules`, which proves a rule exists for the type but not that the accounts fit it. A CHECK cannot read other tables, so the service enforces this rule before inserting, and this query catches anything the service missed. A database-level trigger is parked (see decisions).
- Note: `type_rules` now also holds FEE_RELEASE (sender FEE, receiver FUNDING), so FEE can appear as a party on `transfers`. The query itself is unchanged because it reads the rules table.

```sql
SELECT t.id,
       t.transfer_type,
       s.account_type AS sender_type,
       r.account_type AS receiver_type
FROM transfers t
         JOIN accounts s ON s.id = t.sender_account_id
         JOIN accounts r ON r.id = t.receiver_account_id
         JOIN type_rules tr ON tr.transfer_type = t.transfer_type
WHERE s.account_type <> tr.sender_account_type
   OR r.account_type <> tr.receiver_account_type;
```

## 12. Exactly one FUNDING account and one FEE account exist
- Type: query-verified (constraint-enforced too, if V10 added partial unique indexes)
- Check: expect an empty result.

```sql
SELECT v.account_type, COUNT(a.id) AS accounts
FROM (VALUES ('FUNDING'::account_type_enum), ('FEE'::account_type_enum)) AS v(account_type)
         LEFT JOIN accounts a ON a.account_type = v.account_type
GROUP BY v.account_type
HAVING COUNT(a.id) <> 1;
```