package dev.imtiaz.paymentledger.ledger_entries;

import dev.imtiaz.paymentledger.TestcontainersConfiguration;
import dev.imtiaz.paymentledger.account.Account;
import dev.imtiaz.paymentledger.account.AccountRepository;
import dev.imtiaz.paymentledger.account.AccountType;
import dev.imtiaz.paymentledger.transfer.*;
import dev.imtiaz.paymentledger.type_rule.TypeRuleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
public class LedgerEntriesRepositoryTest {
    @Autowired
    private LedgerEntriesRepository ledgerEntriesRepository;
    @Autowired
    private AccountRepository accountRepository;
    @Autowired
    private TypeRuleRepository typeRuleRepository;
    @Autowired
    private TransferRepository transferRepository;
    @Autowired
    private TestEntityManager entityManager;

    private Account sender;
    private Account receiver;
    private Account feeAccount;
    private Transfer transfer;

    // a SEND_MONEY of 100.00 with a 5.00 fee, paid by the sender: 4 entries that sum to zero
    @BeforeEach
    void init() {
        sender = accountRepository.save(new Account(AccountType.PERSONAL, "+8801734600716"));
        receiver = accountRepository.save(new Account(AccountType.PERSONAL, "+8801734600717"));
        feeAccount = accountRepository.getFeeAccount()
                .orElseThrow(() -> new IllegalStateException("Fee account should exist"));

        var sendMoneyRule = typeRuleRepository.findById(TransferType.SEND_MONEY)
                .orElseThrow(() -> new IllegalStateException("Send money type rule should exist"));

        transfer = transferRepository.save(new Transfer(sendMoneyRule, new BigDecimal("100.00"),
                TransferStatus.COMPLETED, Instant.now(), UUID.randomUUID(), sender, receiver));

        var now = Instant.now();
        ledgerEntriesRepository.saveAllAndFlush(List.of(
                new LedgerEntries(sender, transfer, new BigDecimal("-100.00"), now, EntryType.PRINCIPAL),
                new LedgerEntries(receiver, transfer, new BigDecimal("100.00"), now, EntryType.PRINCIPAL),
                new LedgerEntries(sender, transfer, new BigDecimal("-5.00"), now, EntryType.FEE),
                new LedgerEntries(feeAccount, transfer, new BigDecimal("5.00"), now, EntryType.FEE)
        ));
        entityManager.clear(); // force real reads from the database
    }

    @Test
    void findAll_shouldReturnFourLedgerEntries() {
        assertThat(ledgerEntriesRepository.findAll()).hasSize(4);
    }

    @Test
    void findByAccountIdAndTransferIdAndEntryType_usingCorrectArguments_shouldReturnLedgerEntry() {
        var entry = ledgerEntriesRepository
                .findByAccountIdAndTransferIdAndEntryType(sender.getId(), transfer.getId(), EntryType.FEE)
                .orElseThrow(() -> new IllegalStateException("The sender's fee entry should exist"));

        assertThat(entry.getId()).isNotNull();
        assertThat(entry.getAccount()).isEqualTo(sender);
        assertThat(entry.getTransfer()).isEqualTo(transfer);
        assertThat(entry.getAmount()).isEqualTo(new BigDecimal("-5.00"));
        assertThat(entry.getEntryType()).isEqualTo(EntryType.FEE);
        assertThat(entry.getCreatedAt()).isNotNull();
    }

    @Test
    void findByAccountIdAndTransferIdAndEntryType_usingWrongAccountId_shouldReturnEmptyOptional() {
        assertThat(ledgerEntriesRepository
                .findByAccountIdAndTransferIdAndEntryType(-1L, transfer.getId(), EntryType.PRINCIPAL)).isEmpty();
    }

    @Test
    void findByAccountIdAndTransferIdAndEntryType_usingWrongTransferId_shouldReturnEmptyOptional() {
        assertThat(ledgerEntriesRepository
                .findByAccountIdAndTransferIdAndEntryType(sender.getId(), -1L, EntryType.PRINCIPAL)).isEmpty();
    }

    @Test
    void findByAccountIdAndTransferIdAndEntryType_usingWrongEntryType_shouldReturnEmptyOptional() {
        // the receiver has a PRINCIPAL entry for this transfer but no FEE entry
        assertThat(ledgerEntriesRepository
                .findByAccountIdAndTransferIdAndEntryType(receiver.getId(), transfer.getId(), EntryType.FEE)).isEmpty();
    }

    @Test
    void findByTransferId_usingCorrectId_shouldReturnListOfLedgerEntries() {
        var entries = ledgerEntriesRepository.findByTransferId(transfer.getId());

        assertThat(entries).hasSize(4);
        assertThat(entries).allMatch(e -> e.getTransfer().equals(transfer));
        assertThat(entries.stream().map(LedgerEntries::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add))
                .isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void findByTransferId_usingWrongId_shouldReturnEmptyListOfLedgerEntries() {
        assertThat(ledgerEntriesRepository.findByTransferId(-1L)).isEmpty();
    }
}