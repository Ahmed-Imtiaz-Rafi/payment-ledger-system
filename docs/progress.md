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
  - V10 seeds the single FUNDING and FEE accounts (no partial unique indexes yet)
  - V11 FEE_RELEASE added to transfer_type_enum
  - V12 seeds the sixth `type_rules` row for FEE_RELEASE
  - FEE_RELEASE enum value and its `type_rules` row: **(confirm migration number)**
- Reviewed the whole design, then cut scope to keep the project about isolation, atomicity and concurrency. Merchant work is parked.
- Decided: a transfer's amount is the principal only, and the fee is a separate FEE entry
- Decided: PENDING and FAILED transfers have no entries
- Decided: fees are FEE entries inside the transfer. FEE_COLLECTION was dropped. FEE_RELEASE (FEE to FUNDING) is a real transfer type, handled by a service method.
- Decided: the database is the source of truth for balances. Money moves through `@Modifying` statements inside one `@Transactional` service method, not by mutating loaded entities.
- Decided: rule values (`min_amount`, fees) change through a new Flyway migration, not through the app. No setter on `minAmount`.
- Idempotency: the key is a constructor parameter supplied by the caller. The service looks up `findByIdempotencyKey` first, and the UNIQUE constraint is the backstop for simultaneous requests.
- Rewrote docs/invariant-checks.sql for V1 to V9 and ran it. Every result matched, and the break-on-purpose tests for invariants 9, 10 and 11 were flagged correctly. It predates V10 and FEE_RELEASE (see Next).
- docs/invariants.md has 12 invariants
- docs/decisions.md has entries 001 to 019
- docs/concepts-explained.md covers Flyway, Testcontainers, Docker Compose, beans, dependency injection, Spring Data JPA queries, `@Modifying`, and Hibernate entities
- Read Spring Start Here chapters 2 and 3 and wrote the recaps in my own words
- Entities, repositories and tests written (`@DataJpaTest`, real PostgreSQL through Testcontainers, flush and clear for real round trips):
  - Account: equals and hashCode by id, `findByPhoneNumber`, `getBalanceById`, `findByAccountType`, native `getFundingAccount` and `getFeeAccount`
  - TypeRule (read-only) and TransferCharge (read-only, with `calculateTransferCharge`, HALF_UP at scale 2)
  - Transfer: `findByTransferStatus`, `findByIdempotencyKey`, `findTransfersBetween` (bidirectional `@Query`)
  - LedgerEntries: `findByAccountIdAndTransferIdAndEntryType`, `findByTransferId`
- `TestcontainersConfiguration` is public. Terminal runs need `JAVA_HOME` set to JDK 25.

## Current rules (six transfer types)
| Type | Sender | Receiver | Min amount | Fee |
|---|---|---|---|---|
| FUND_IN | FUNDING | AGENT | 1000 | none |
| FUND_OUT | AGENT | FUNDING | 1000 | none |
| CASH_IN | AGENT | PERSONAL | 200 | none |
| CASH_OUT | PERSONAL | AGENT | 200 | 18.5 per 1000 |
| SEND_MONEY | PERSONAL | PERSONAL | 10 | flat 5 |
| FEE_RELEASE | FEE | FUNDING | **(confirm)** | none |

Fee = flat_amount + ROUND(amount * charge_per_thousand / 1000, 2), HALF_UP. The sender pays, so the FEE debit belongs to the sender. FEE_RELEASE writes no fee entries. PAYMENT stays in the enum, unused, with no rule row.

## Next
1. Remove `Transfer.makeTheTransfer`. Decide whether `Account.balanceTransfer` and its tests stay, since the service will not call them.
2. `@Modifying` queries on AccountRepository: a guarded conditional debit, a FUNDING debit path (no guard, the CHECK is the backstop), and a credit. Test each.
3. Transfer service with `@Transactional`: idempotency lookup, account types against `type_rules`, `min_amount`, fee from `transfer_charges`, balance updates, principal and fee ledger entries.
4. FEE_RELEASE service method, guarding the amount against the FEE balance.
5. DTOs and controllers.
6. Update docs/invariant-checks.sql for V10 and FEE_RELEASE, and rerun it on a fresh database.
7. Write the decision entries listed in Parked.
- In spare time: Spring Start Here chapter 4, with a recap in concepts-explained.md

## Reading plan (only when the step needs it)
- Before the service step: chapter 13 (transactions, @Transactional)
- Before concurrency: Postgres docs 13.1 and 13.2, then DDIA chapter 7 (selected sections). I recommended the second edition, so check its chapter numbers.
- On hold until I'm told: everything on the concurrency list. Light reading of DDIA chapter 1 only.
- Optional: Postgres docs on CHECK constraints and ALTER TABLE

## Later stack (learn each piece when the project needs it)
- GitHub Actions to run `./mvnw test` on every push
- Dockerfile for the app, and Compose running app plus Postgres
- Swagger via springdoc-openapi
- JMeter load testing, then Actuator and Micrometer
- Kafka (outbox), Redis, Spring Security if the project reaches them
- Deployment: image to a registry, then a small VPS or managed host
- Ignore for now: Kubernetes, microservices, Terraform, frontend frameworks

## Parked
- Merchant work: MERCHANT account type (phone required), PAYMENT (PERSONAL to MERCHANT, 1.5 per 1000, minimum 100, merchant pays the fee), WITHDRAWAL (MERCHANT to FUNDING, minimum 1000). Needs a new enum value in its own migration, then rows in `type_rules` and `transfer_charges`. The FEE debit rule gains an exception.
- Partial unique indexes for one FUNDING and one FEE account, if V10 did not add them. One FUNDING account means all FUND_IN transfers lock the same row, which should show up in the load test.
- FEE_RELEASE must be restricted to an admin role before the app is exposed (auth is parked).
- Database-level enforcement of account types per transfer type (trigger or composite FKs). For now: service plus invariant 11.
- Decide whether ledger entries should be append-only at the database level.
- Phone number normalization (`+8801...` versus `01...` count as different numbers)
- Confirm the CASH_OUT rate: 18.5 per 1000 is used, but one message said 20.
- `Account.setPhoneNumber`: the null test expects `NullPointerException`. Either switch code and test to `IllegalArgumentException` or record that NPE is intentional. Decide whether PERSONAL or AGENT may clear a phone number.
- Catch the unique violation on idempotency_key in the service and return the first transfer's result.
- Lock ordering for opposite-direction transfers (deadlocks), for the concurrency step.
- Rule change history (audit table) if rules change often.
- Decision entries owed: amend 014 (FEE is a sender via FEE_RELEASE), rule values change through a migration, DB is the source of truth for balances, FEE_RELEASE and the service-only admin path, PIN authentication deferred. Entries 017 and 018 were drafted for me, so rewrite their lines in my own words.
- Authentication and PIN (later, optional, after the failure harness)
- Whether idempotency key uniqueness should be per sender instead of global
- NUMERIC(19,2) versus integer poisha for money
- Reread decisions 005 to 010 and rewrite any line in my own words
- Open question: why Flyway migrations instead of Hibernate auto-creating tables? (`ddl-auto=validate` is part of the answer)
- Add flush, clear and persistence context notes to concepts-explained.md
- Try `@Nested` to split the balance tests in AccountModelTest from the constructor tests
- Test IDENTITY vs SEQUENCE for ids in the load-testing step. IDENTITY stops Hibernate from batching inserts. Switching needs a new migration, with the sequence increment matching `allocationSize`.

## Concepts learned (partially, enough to get by)
- `save()` on a managed entity runs no SQL. Hibernate records the change (dirty checking) and writes it at flush or commit.
- An `IDENTITY` insert goes out immediately, because Hibernate needs the generated id. Updates, and inserts with other id strategies, wait for a flush.
- Auto flush happens before a real query (derived, JPQL, `findAll`, `@Query`) on a table with pending changes, and at commit. `findById` and `save` go through the persistence context and do not trigger it.
- A test that must see a statement reach PostgreSQL should flush explicitly.
- Entity queries return the instance already in the persistence context. Scalar queries return what the database sent. For a real round trip: save, flush, `EntityManager.clear()`.
- `isEqualTo` on BigDecimal compares scale. `isEqualByComparingTo` compares value only.
- A failed flush aborts the PostgreSQL transaction, so keep the assertion last in that test.
- A not-found query returns `Optional.empty()`, and the service decides whether that becomes an exception.
- JPQL uses entity class and field names, not table and column names.
- Entity `equals` compares by id (null-id guard, `instanceof`), and `hashCode` is constant, because the id changes on save and fields like balance change.
- `@Modifying` sends one statement straight to the database and skips the persistence context. It needs a transaction. `clearAutomatically` and `flushAutomatically` handle stale entities and pending changes.
- A JPQL enum literal fails against a PostgreSQL named enum. Use a bound parameter or a native query.

## Invariants status
- Enforced by constraints: 2 (balance by type), 6 (unique key), 7 (amount_positive), `transfers_sender_receiver_differ`, FK `transfers_type_has_rule`
- Checked by query: 1, 3, 4, 5, 8, 9, 10, 11, 12
  - 10: a COMPLETED transfer's PRINCIPAL debit and credit entries match its sender and receiver (FEE_RELEASE: debit belongs to FEE)
  - 11: sender and receiver account types match the rule for the transfer type
  - 12: exactly one FUNDING and one FEE account
- Invariant 3 returns rows until the service updates balance and writes entries in one transaction. That is expected for now.

## Common Problems
- IntelliJ Maven fix: if "ArtifactHandlerManager was bound" appears, set Settings > Maven > Maven home path to Bundled (Maven 3).
- Terminal Maven says "release version 25 not supported": in Git Bash run `export JAVA_HOME="/c/Users/USER/.jdks/temurin-25.0.4.1"`, then `./mvnw -v` and check it says 25. `set` is cmd syntax. Add the export to `~/.bashrc` to keep it.
- "Failed to determine a suitable driver class" in a test: import your own `dev.imtiaz.paymentledger.TestcontainersConfiguration` (public, in src/test), not the library class.
- Insert fails with "column is of type account_type_enum but expression is of type character varying": add `@JdbcTypeCode(SqlTypes.NAMED_ENUM)` on the enum field.
- Error `type "accounttype" does not exist`: an enum literal inside JPQL. Use a parameter or a native query. `columnDefinition` does nothing, since Flyway owns the schema.
- JPQL has no usable `limit` in `@Query` here. Use a derived `findFirst...` method or a native query.
- Editing a migration that already ran makes Flyway fail on checksum, even for whitespace. In dev, `docker compose down -v` resets the database. Once shared, write a new migration. Turn off reformat-on-save for `.sql` files.
- Flyway only finds migrations in `src/main/resources/db/migration/`. File names need a capital `V`, a version, and two underscores.
- DBeaver and psql test inserts: always list the columns, and enum values are case-sensitive.
- Enum names end in `_enum` (`transfer_type_enum`, `account_type_enum`).
- A new enum value cannot be used in the transaction that adds it. Keep `ADD VALUE` in its own migration.
- A NOT NULL column cannot be added to a table that already has rows. In dev, reset the database first.
- A DEFAULT does not replace NOT NULL, and a CHECK passes on NULL.
- A CHECK constraint cannot contain a subquery.
- With a LEFT JOIN, conditions on the right table go in the `ON`, and on the left table in the `WHERE`.
- `IS DISTINCT FROM` treats NULL as a comparable value.
- Run the check script on a fresh database: `docker compose down -v`, start the app, then from the repo root:
  `docker compose exec -T postgres psql -a -U ledger -d ledger < docs/invariant-checks.sql 2>&1`
  The `-a` flag echoes each statement. `2>&1` keeps errors next to the statement that caused them.
- A failed insert still uses up an id from the counter, so ids can have gaps.