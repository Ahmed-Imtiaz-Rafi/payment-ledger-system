# Progress

## Done
- Chose scope: mobile money wallet ledger (decision 001)
- Chose PostgreSQL over MySQL (decision 002)
- Repo created (public, MIT) with README, docs/invariants.md, docs/decisions.md
- Spring Boot project generated (Maven, Java 25, Boot 4.1.2) and pushed
- compose.yaml edited: postgres:17, db/user "ledger", port 5432:5432
- App starts and Spring launches the Postgres container
- DBeaver connected (localhost:5432, db ledger)
- Schema built as Flyway migrations:
  - V1 accounts (account_type enum, balance CHECK by type)
  - V2 transfers (type and status enums, amount_positive, unique idempotency_key)
  - V3 ledger_entries (FKs to accounts and transfers, signed amount, nonzero CHECK, entry_type enum)
  - V4 phone_number on accounts (unique, required for PERSONAL and AGENT, forbidden for FUNDING and FEE)
  - V5 FUND_IN and FUND_OUT added to transfer_type_enum (applied, six values confirmed)
- Wrote docs/invariant-checks.sql: constraint tests and invariant checks, run with psql from the terminal. Output matched every comment (for the V1 to V4 schema).
- docs/invariants.md has 9 invariants, each with its type, a check, and the expected healthy result
- docs/concepts-explained.md covers Flyway, Testcontainers, Docker Compose, the ways to add beans, dependency injection, Spring Data JPA queries, `@Modifying`, and Hibernate entities
- docs/decisions.md has entries 001 to 011
- Decided: a transfer's amount is the principal only, and the fee is a separate FEE entry (invariant 9 depends on this)
- Decided: PENDING and FAILED transfers have no entries
- Read Spring Start Here chapters 2 and 3 and wrote the recaps in my own words
- Wrote the Account entity and its tests

## Design review (this session)
Reviewed the whole design and found gaps. Decided to stop perfecting and keep only three changes, so the project stays about isolation, atomicity and concurrency:
1. Sender and receiver account ids on `transfers`
2. A rules lookup table (`type_rules`)
3. A charge table (`transfer_charges`)

Reasons for the changes:
- Sender/receiver on `transfers`: a PENDING or FAILED transfer has no entries, so these columns are the only record of who was involved. This is also what lets a retry with the same idempotency key be compared against the original request. It also resolves the parked "failed attempts table" idea.
- Rules and charges are separate tables because charges are optional (three of five types have no fee) and change more often than the structural rules. Not for normalization: one table with `transfer_type` as the key would also be in 3NF.
- `transfer_type` is the primary key of `type_rules` (natural key, no surrogate id). `transfer_charges.transfer_type` is both its primary key and a foreign key to `type_rules` (one-to-one, optional).

Transfer types in scope (five): FUND_IN (FUNDING to AGENT), FUND_OUT (AGENT to FUNDING), CASH_IN (AGENT to PERSONAL), CASH_OUT (PERSONAL to AGENT), SEND_MONEY (PERSONAL to PERSONAL).

| Type | Min amount | Fee |
|---|---|---|
| SEND_MONEY | 10 | flat 5 |
| CASH_IN | 200 | none |
| CASH_OUT | 200 | 18.5 per 1000 |
| FUND_IN | 1000 | none |
| FUND_OUT | 1000 | none |

Fee = flat_amount + ROUND(amount * charge_per_thousand / 1000, 2), HALF_UP. The sender pays, so a FEE debit always belongs to the sender.

## In progress: migrations V6 to V9
- V6 `sender_account_id`, `receiver_account_id` (NOT NULL, FKs to accounts, `sender <> receiver` CHECK): written, not yet verified
- V7 `type_rules` (transfer_type PK, sender_account_type, receiver_account_type, min_amount) with five seed rows: written, not yet verified
- V8 `transfer_charges` (transfer_type PK and FK, flat_amount, charge_per_thousand) seeded with SEND_MONEY (5.00, 0) and CASH_OUT (0, 18.50): written, not yet verified
- V9 foreign key from `transfers.transfer_type` to `type_rules`: not written yet
  ```sql
  ALTER TABLE transfers
      ADD CONSTRAINT transfers_type_has_rule
          FOREIGN KEY (transfer_type) REFERENCES type_rules (transfer_type);
  ```
- To verify after `docker compose down -v` and a restart: `\d transfers`, `SELECT * FROM type_rules;` (5 rows), `SELECT * FROM transfer_charges;` (2 rows)

## Next
1. Verify V6 to V8 on a fresh database, then write and verify V9.
2. Update docs:
  - decisions.md: entries 012 onward, rewritten for the reduced scope (see "Decision entries to write")
  - invariants.md: replace the invariant 9 query with the LEFT JOIN version, add invariants 10 and 11
3. Update docs/invariant-checks.sql. Its transfer inserts have no sender or receiver, so they now fail NOT NULL. Add accounts of the right types, pass the two ids, and add tests for the new constraints.
4. Write the entities for transfers and ledger_entries (and type_rules and transfer_charges if the service reads them through JPA). Set `spring.jpa.hibernate.ddl-auto=validate` so Hibernate checks the mapping against the Flyway schema. Enums need explicit mapping.
5. Write the repositories and test them with Testcontainers.
6. Write the transfer service with @Transactional. A transfer writes principal debit and credit entries, plus fee debit and credit entries when a fee applies. The service must:
  - check sender and receiver account types against `type_rules`
  - check the amount against `min_amount`
  - compute the fee from `transfer_charges`
7. DTOs and controllers.
- In spare time: Spring Start Here chapter 4, with a recap in concepts-explained.md

## Decision entries to write
- Sender and receiver on `transfers` (alternative: a separate request-tracking table)
- `type_rules` lookup table and why `transfer_type` is its primary key
- `transfer_charges` as a separate table, with the flat plus per-thousand shape and HALF_UP rounding
- FK from `transfers` to `type_rules`, and what it does and does not prove
- Account types per transfer type are enforced by the service plus invariant 11, not by the database. A CHECK cannot read other tables. A trigger was considered and parked to keep scope small.
- Minimum amounts live in `type_rules` and are enforced by the service, not by a CHECK
- PAYMENT stays in the enum, unused. With the FK in place it cannot be inserted until it has a rule row.
- Still owed from before: PIN authentication deferred, transfer amount is principal only, PENDING and FAILED have no entries
- Drafts of 012 to 018 exist from this session but assumed MERCHANT, PAYMENT and the full table. Rewrite them for the smaller scope instead of pasting them.

## Reading plan (only when the step needs it)
- Now, for entities: Spring Data JPA "Repositories" and "Query methods", Hibernate entity mapping basics
- Spare time: Spring Start Here chapter 4
- Later, if needed: chapter 5 (bean scopes)
- Before the repositories step: chapter 14 (Spring Data, 14.1 and 14.2). It uses Spring Data JDBC, so also use the Spring Data JPA docs.
- Before the service step: chapter 13 (transactions, @Transactional)
- Before concurrency: Postgres docs 13.1 and 13.2, then DDIA chapter 7 (selected sections). I recommended the second edition, so check its chapter numbers, which differ from the first.
- On hold until I'm told: everything on the concurrency list. Light reading of DDIA chapter 1 only.

## Parked
- Merchant work: MERCHANT account type (phone required), PAYMENT (PERSONAL to MERCHANT, 1.5 per 1000, minimum 100, merchant pays the fee), WITHDRAWAL (MERCHANT to FUNDING, minimum 1000). Adding it means a new enum value in its own migration, then rows in `type_rules` and `transfer_charges`, and the FEE debit rule gains an exception.
- Exactly one FUNDING and one FEE account, via partial unique indexes (`CREATE UNIQUE INDEX ... ON accounts (account_type) WHERE account_type = 'FUNDING'`). Note that one FUNDING account means all FUND_IN transfers lock the same row, which should show up in the load test.
- Database-level enforcement of account types per transfer type (trigger or composite FKs). For now: service plus invariant 11.
- Decide whether ledger entries should be append-only at the database level. Right now nothing blocks updates or deletes.
- Phone number normalization (`+8801...` versus `01...` count as different numbers)
- Seed the FUNDING and FEE accounts in a later migration
- Confirm the CASH_OUT rate. I used 18.5 per 1000 (matching the earlier decision), but one message said 20.
- Prove invariant 9 and the new invariants by breaking data on purpose and confirming each is flagged
- Authentication and PIN (later, optional, after the failure harness)
- Whether idempotency key uniqueness should be per sender instead of global
- NUMERIC(19,2) versus integer poisha for money
- Reread decisions 005 to 010 and rewrite any line in my own words
- Open question: why Flyway migrations instead of Hibernate auto-creating tables? (`ddl-auto=validate` is part of the answer)
- JUnit and Testcontainers tests to replace reading the psql output by eye
- Test IDENTITY vs SEQUENCE for ids in the load-testing step. IDENTITY stops Hibernate from batching inserts, which may show up in the load test. For now the entities use IDENTITY, which matches V1. Switching would need a new migration, with the sequence increment matching the entity's `allocationSize`.

## Invariants status
- Enforced by constraints: 2 (balance by type), 6 (unique key), 7 (amount_positive), plus `sender <> receiver` and the FK from `transfers` to `type_rules` once V9 is in
- Checked by query: 1, 3, 4, 5, 8, 9 (query to be replaced), 10 and 11 (drafted, not yet in invariants.md)
  - 10: a COMPLETED transfer's PRINCIPAL debit and credit entries match its sender and receiver (missing entries count as mismatches)
  - 11: sender and receiver account types match the rule for the transfer type
- Invariant 3 returns rows until the service updates balance and writes entries in one transaction. That is expected for now. In the check script, its comment should say rows are expected until then.

## Common Problems
- IntelliJ Maven fix: if "ArtifactHandlerManager was bound" appears, set Settings > Maven > Maven home path to Bundled (Maven 3).
- Editing a migration that already ran makes Flyway fail on checksum. In dev, `docker compose down -v` resets the database. Once shared, write a new migration instead.
- Flyway only finds migrations in `src/main/resources/db/migration/` (nested folders, not one folder named `db.migration`). File names need a capital `V`, a version, and two underscores.
- DBeaver and psql test inserts: always list the columns, and enum values are case-sensitive (`'PERSONAL'`, not `'Personal'`).
- Enum names end in `_enum` (`transfer_type_enum`, `account_type_enum`). Use those names in column types.
- A new enum value (`ALTER TYPE ... ADD VALUE`) cannot be used in the same transaction that adds it, and Flyway wraps each migration in a transaction. Keep the `ADD VALUE` in its own migration.
- A NOT NULL column cannot be added to a table that already has rows. In dev, reset the database first.
- A DEFAULT does not replace NOT NULL, and a CHECK passes on NULL. Use NOT NULL.
- A CHECK constraint cannot contain a subquery, so it cannot read other tables.
- With a LEFT JOIN, conditions on the right table go in the `ON`, and conditions on the left table go in the `WHERE`. Otherwise rows disappear or the wrong ones stay.
- `IS DISTINCT FROM` treats NULL as a comparable value. Use it when a missing row should count as a mismatch.
- Run the check script on a fresh database: `docker compose down -v`, start the app, then from the repo root:
  `docker compose exec -T postgres psql -a -U ledger -d ledger < docs/invariant-checks.sql`
  The `-a` flag prints each statement above its result.
- A failed insert still uses up an id from the counter, so ids can have gaps. That is normal.