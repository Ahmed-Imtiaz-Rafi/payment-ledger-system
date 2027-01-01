package dev.imtiaz.paymentledger.ledger_entries;

import dev.imtiaz.paymentledger.account.Account;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LedgerEntriesRepository extends JpaRepository<LedgerEntries, Long> {
    Optional<LedgerEntries> findByAccountIdAndTransferIdAndEntryType(Long accountId, Long transferId, EntryType entryType);

    List<LedgerEntries> findByTransferId(Long transferId);
}
