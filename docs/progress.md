# Progress

## Done
- Chose scope: mobile money wallet ledger (decision 001)
- Chose PostgreSQL over MySQL (decision 002)
- Repo created (public, MIT) with README, docs/invariants.md, docs/decisions.md
- Spring Boot project generated (Maven, Java 25, Boot 4.1.2) and pushed
- compose.yaml edited: postgres:17, db/user "ledger", port 5432:5432
- App starts and Spring launches the Postgres container
- DBeaver connected (localhost:5432, db ledger)
- Schema built as Flyway migrations, all applied and verified on a fresh database:
  - V1 accounts (account_type enum, balance CHECK by type)
  - V2 transfers (type and status enums, amount_positive, unique idempotency_key)
  - V3 ledger_entries (FKs to accounts and transfers, signed amount, nonzero CHECK, entry_type enum)
  - V4 phone_number on accounts (unique, required for PERSONAL and AGENT, forbidden for FUNDING and FEE)
  - V5 FUND_IN and FUND_OUT added to transfer_type_enum
  - V6 sender_account_id and receiver_account_id on transfers (NOT NULL, FKs to accounts, `transfers_sender_receiver_differ` CHECK)
  - V7 type_rules (transfer_type PK, sender_account_type, receiver_account_type, min_amount), five seed rows
  - V8 transfer_charges (transfer_type PK and FK to type_rules, flat_amount, charge_per_thousand), seeded with SEND_MONEY (5.00, 0) and CASH_OUT (0, 18.50)
  - V9 FK `transfers_type_has_rule` from transfers.transfer_type to type_rules
- Verified by hand: a correct CASH_OUT and a wrong SEND_MONEY (PERSONAL to AGENT) were both accepted by the database, and invariant 11 flagged only the wrong one. Same-account transfer and PAYMENT inserts are rejected by the new constraints.
- Wrote docs/invariant-checks.sql for the V1 to V4 schema (now stale, see Next)
- docs/invariants.md has 11 invariants (9 rewritten with a LEFT JOIN, 10 and 11 new)
- docs/concepts-explained.md covers Flyway, Testcontainers, Docker Compose, the ways to add beans, dependency injection, Spring Data JPA queries, `@Modifying`, and Hibernate entities
- docs/decisions.md has entries 001 to 019
- Decided: a transfer's amount is the principal only, and the fee is a separate FEE entry (invariant 9 depends on this)
- Decided: PENDING and FAILED transfers have no entries
- Read Spring Start Here chapters 2 and 3 and wrote the recaps in my own words
- Wrote the Account entity and its tests
- Reviewed the whole design, then cut scope to three changes (sender/receiver, type_rules, transfer_charges) so the project stays about isolation, atomicity and concurrency

## Current rules (five transfer types)
| Type | Sender | Receiver | Min amount | Fee |
|---|---|---|---|---|
| FUND_IN | FUNDING | AGENT | 1000 | none |
| FUND_OUT | AGENT | FUNDING | 1000 | none |
| CASH_IN | AGENT | PERSONAL | 200 | none |
| CASH_OUT | PERSONAL | AGENT | 200 | 18.5 per 1000 |
| SEND_MONEY | PERSONAL | PERSONAL | 10 | flat 5 |

Fee = flat_amount + ROUND(amount * charge_per_thousand / 1000, 2), HALF_UP. The sender pays, so the FEE debit always belongs to the sender.

## Next
1. Rewrite docs/invariant-checks.sql. Its transfer inserts have no sender or receiver, so they fail NOT NULL on a fresh database. Add accounts of the right types, pass the two ids, and add tests for the new constraints and for invariants 10 and 11. Also fix the invariant 3 comment: rows are expected until the service updates balances and writes entries together.
2. Write the entities for transfers and ledger_entries (and type_rules and transfer_charges if the service reads them through JPA). Set `spring.jpa.hibernate.ddl-auto=validate` so Hibernate checks the mapping against the Flyway schema. Enums need explicit mapping.
3. Write the repositories and test them with Testcontainers.
4. Write the transfer service with @Transactional. A transfer writes principal debit and credit entries, plus fee debit and credit entries when a fee applies. The service must:
  - check sender and receiver account types against `type_rules`
  - check the amount against `min_amount`
  - compute the fee from `transfer_charges`
5. DTOs and controllers.
- In spare time: Spring Start Here chapter 4, with a recap in concepts-explained.md

## Reading plan (only when the step needs it)
- Now, for entities: Spring Data JPA "Repositories" and "Query methods", Hibernate entity mapping basics
- Spare time: Spring Start Here chapter 4
- Optional: Postgres docs on CHECK constraints and ALTER TABLE
- Later, if needed: chapter 5 (bean scopes)
- Before the repositories step: chapter 14 (Spring Data, 14.1 and 14.2). It uses Spring Data JDBC, so also use the Spring Data JPA docs.
- Before the service step: chapter 13 (transactions, @Transactional)
- Before concurrency: Postgres docs 13.1 and 13.2, then DDIA chapter 7 (selected sections). I recommended the second edition, so check its chapter numbers, which differ from the first.
- On hold until I'm told: everything on the concurrency list. Light reading of DDIA chapter 1 only.

## Parked
- Merchant work: MERCHANT account type (phone required), PAYMENT (PERSONAL to MERCHANT, 1.5 per 1000, minimum 100, merchant pays the fee), WITHDRAWAL (MERCHANT to FUNDING, minimum 1000). Adding it means a new enum value in its own migration, then rows in `type_rules` and `transfer_charges`, and the FEE debit rule gains an exception.
- Exactly one FUNDING and one FEE account, via partial unique indexes (`CREATE UNIQUE INDEX ... ON accounts (account_type) WHERE account_type = 'FUNDING'`). One FUNDING account means all FUND_IN transfers lock the same row, which should show up in the load test.
- Database-level enforcement of account types per transfer type (trigger or composite FKs). For now: service plus invariant 11.
- Decide whether ledger entries should be append-only at the database level. Right now nothing blocks updates or deletes.
- Phone number normalization (`+8801...` versus `01...` count as different numbers)
- Seed the FUNDING and FEE accounts in a later migration
- Confirm the CASH_OUT rate. I used 18.5 per 1000 (matching the earlier decision), but one message said 20.
- Prove invariants 9 and 10 by breaking data on purpose and confirming each is flagged
- Decision entries still owed in my own words: PIN authentication deferred. Entries 017 and 018 were drafted for me, so rewrite their lines in my own words.
- Authentication and PIN (later, optional, after the failure harness)
- Whether idempotency key uniqueness should be per sender instead of global
- NUMERIC(19,2) versus integer poisha for money
- Reread decisions 005 to 010 and rewrite any line in my own words
- Open question: why Flyway migrations instead of Hibernate auto-creating tables? (`ddl-auto=validate` is part of the answer)
- JUnit and Testcontainers tests to replace reading the psql output by eye
- Test IDENTITY vs SEQUENCE for ids in the load-testing step. IDENTITY stops Hibernate from batching inserts, which may show up in the load test. For now the entities use IDENTITY, which matches V1. Switching would need a new migration, with the sequence increment matching the entity's `allocationSize`.

## Invariants status
- Enforced by constraints: 2 (balance by type), 6 (unique key), 7 (amount_positive), plus `transfers_sender_receiver_differ` and the FK `transfers_type_has_rule`
- Checked by query: 1, 3, 4, 5, 8, 9, 10, 11
  - 10: a COMPLETED transfer's PRINCIPAL debit and credit entries match its sender and receiver (missing entries count as mismatches)
  - 11: sender and receiver account types match the rule for the transfer type (verified by hand, see Done)
- Invariant 3 returns rows until the service updates balance and writes entries in one transaction. That is expected for now.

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