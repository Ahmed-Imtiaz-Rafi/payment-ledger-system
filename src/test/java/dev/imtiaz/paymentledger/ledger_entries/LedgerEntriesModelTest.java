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
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
public class LedgerEntriesModelTest {
    @Autowired
    private AccountRepository accountRepository;
    @Autowired
    private TypeRuleRepository typeRuleRepository;
    @Autowired
    private TransferRepository transferRepository;

    private Account savedAccount;
    private Account unsavedAccount;
    private Transfer savedTransfer;
    private Transfer unsavedTransfer;

    @BeforeEach
    void init() {
        savedAccount = accountRepository.save(new Account(AccountType.PERSONAL, "+8801734600716"));
        var receiver = accountRepository.save(new Account(AccountType.PERSONAL, "+8801734600717"));
        unsavedAccount = new Account(AccountType.PERSONAL, "+8801734600718");

        var sendMoneyRule = typeRuleRepository.findById(TransferType.SEND_MONEY)
                .orElseThrow(() -> new IllegalStateException("Send money type rule should exist"));

        savedTransfer = transferRepository.saveAndFlush(new Transfer(sendMoneyRule, new BigDecimal("100.00"),
                TransferStatus.COMPLETED, Instant.now(), UUID.randomUUID(), savedAccount, receiver));
        unsavedTransfer = new Transfer(sendMoneyRule, new BigDecimal("100.00"),
                TransferStatus.COMPLETED, Instant.now(), UUID.randomUUID(), savedAccount, receiver);
    }

    @Test
    void constructor_withValidArguments_shouldCreateLedgerEntries() {
        var time = Instant.now();
        var entry = new LedgerEntries(savedAccount, savedTransfer, new BigDecimal("-100.00"), time, EntryType.PRINCIPAL);

        assertThat(entry.getId()).isNull();
        assertThat(entry.getAccount()).isEqualTo(savedAccount);
        assertThat(entry.getTransfer()).isEqualTo(savedTransfer);
        assertThat(entry.getAmount()).isEqualTo(new BigDecimal("-100.00"));
        assertThat(entry.getCreatedAt()).isEqualTo(time);
        assertThat(entry.getEntryType()).isEqualTo(EntryType.PRINCIPAL);
    }

    @Test
    void constructor_shouldRejectNullAccount() {
        assertThatThrownBy(() -> new LedgerEntries(null, savedTransfer, new BigDecimal("100.00"), Instant.now(), EntryType.PRINCIPAL))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("doesn't exist");
    }

    @Test
    void constructor_shouldRejectUnsavedAccount() {
        assertThatThrownBy(() -> new LedgerEntries(unsavedAccount, savedTransfer, new BigDecimal("100.00"), Instant.now(), EntryType.PRINCIPAL))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("doesn't exist");;
    }

    @Test
    void constructor_shouldRejectNullTransfer() {
        assertThatThrownBy(() -> new LedgerEntries(savedAccount, null, new BigDecimal("100.00"), Instant.now(), EntryType.PRINCIPAL))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("doesn't exist");;
    }

    @Test
    void constructor_shouldRejectUnsavedTransfer() {
        assertThatThrownBy(() -> new LedgerEntries(savedAccount, unsavedTransfer, new BigDecimal("100.00"), Instant.now(), EntryType.PRINCIPAL))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("doesn't exist");;
    }

    @Test
    void constructor_shouldRejectZeroAmount() {
        assertThatThrownBy(() -> new LedgerEntries(savedAccount, savedTransfer, new BigDecimal("0.00"), Instant.now(), EntryType.PRINCIPAL))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("amount cannot be zero");;
    }

    @Test
    void constructor_shouldAcceptNegativeAmountForDebit() {
        var entry = new LedgerEntries(savedAccount, savedTransfer, new BigDecimal("-0.01"), Instant.now(), EntryType.FEE);
        assertThat(entry.getAmount()).isEqualTo(new BigDecimal("-0.01"));
    }

    @Test
    void constructor_shouldRejectNullTime() {
        assertThatThrownBy(() -> new LedgerEntries(savedAccount, savedTransfer, new BigDecimal("100.00"), null, EntryType.PRINCIPAL))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("time cannot be null");
    }

    @Test
    void constructor_shouldRejectNullEntryType() {
        assertThatThrownBy(() -> new LedgerEntries(savedAccount, savedTransfer, new BigDecimal("100.00"), Instant.now(), null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("entry type cannot be null");;
    }
}