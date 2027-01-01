package dev.imtiaz.paymentledger.transfer;

import dev.imtiaz.paymentledger.TestcontainersConfiguration;
import dev.imtiaz.paymentledger.account.Account;
import dev.imtiaz.paymentledger.account.AccountRepository;
import dev.imtiaz.paymentledger.account.AccountType;
import dev.imtiaz.paymentledger.type_rule.TypeRule;
import dev.imtiaz.paymentledger.type_rule.TypeRuleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
public class TransferModelTest {
    @Autowired
    TypeRuleRepository typeRuleRepository;

    @Autowired
    AccountRepository accountRepository;

    @BeforeEach
    void init() {
        var personalAccount1 = new Account(AccountType.PERSONAL, "+8801734600716");
        var personalAccount2 = new Account(AccountType.PERSONAL, "+8801734600717");

        accountRepository.saveAllAndFlush(List.of(personalAccount1, personalAccount2));
    }

    // helper method
    private Account getSenderAccountInstance() {
        return accountRepository.findByPhoneNumber("+8801734600716").orElseThrow(() -> new IllegalStateException("Personal Account should exist"));
    }

    private Account getReceiverAccountInstance() {
        return accountRepository.findByPhoneNumber("+8801734600717").orElseThrow(() -> new IllegalStateException("Personal Account should exist"));
    }

    private TypeRule getSendMoneyTypeRule() {
        return  typeRuleRepository.findById(TransferType.SEND_MONEY).orElseThrow(() -> new IllegalStateException("Send Money transfer type should exist"));
    }

    private Transfer createTransferInstance() {
        var sendMoneyTypeRule = getSendMoneyTypeRule();

        var senderAccount = getSenderAccountInstance();
        var receiverAccount = getReceiverAccountInstance();

        var amount = new BigDecimal("250.50");

        return new Transfer(sendMoneyTypeRule, amount, TransferStatus.PENDING, Instant.now(), UUID.randomUUID(), senderAccount, receiverAccount);
    }

    // test methods
    // I didn't test account types between transfer and type rule. I believe those will be checked in the service class and the model test doesn't have to do them

    @Test
    void constructedTransfer_shouldHaveNullId() {
        Transfer transfer = createTransferInstance();
        assertThat(transfer.getId()).isNull();
    }

    @Test
    void constructedTransfer_shouldHaveTypeRule() {
        Transfer transfer = createTransferInstance();
        assertThat(transfer.getTypeRule()).isEqualTo(getSendMoneyTypeRule());
    }

    @Test
    void constructedTransfer_shouldHavePositiveAmount() {
        Transfer transfer = createTransferInstance();
        assertThat(transfer.getAmount()).isEqualTo(new BigDecimal("250.50"));
    }

    @Test
    void constructedTransfer_shouldHaveTransferStatus() {
        Transfer transfer = createTransferInstance();
        assertThat(transfer.getTransferStatus()).isEqualTo(TransferStatus.PENDING);
    }

    @Test
    void constructedTransfer_shouldHaveTransferTime() {
        Transfer transfer = createTransferInstance();
        assertThat(transfer.getTransferTime()).isNotNull();
    }

    @Test
    void constructedTransfer_shouldHaveIdempotencyKey() {
        var idempotencyKey = UUID.randomUUID();
        Transfer transfer = new Transfer(getSendMoneyTypeRule(), new BigDecimal("10.00"), TransferStatus.COMPLETED, Instant.now(), idempotencyKey, getSenderAccountInstance(), getReceiverAccountInstance());
        assertThat(transfer.getIdempotencyKey()).isEqualTo(idempotencyKey);
    }

    @Test
    void constructedTransfer_shouldHaveSenderAccount() {
        Transfer transfer = createTransferInstance();
        assertThat(transfer.getSenderAccount()).isEqualTo(getSenderAccountInstance());
    }

    @Test
    void constructedTransfer_shouldHaveReceiverAccount() {
        Transfer transfer = createTransferInstance();
        assertThat(transfer.getReceiverAccount()).isEqualTo(getReceiverAccountInstance());
    }

    @Test
    void constructor_shouldRejectNullTypeRule() {
        assertThatThrownBy(() -> new Transfer(null, new BigDecimal("110.00"), TransferStatus.COMPLETED, Instant.now(), UUID.randomUUID(), getSenderAccountInstance(), getReceiverAccountInstance())).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Type Rule doesn't exist");
    }

    @Test
    void constructor_shouldRejectAmountZero() {
        assertThatThrownBy(() -> new Transfer(getSendMoneyTypeRule(), new BigDecimal("0.00"), TransferStatus.COMPLETED, Instant.now(), UUID.randomUUID(), getSenderAccountInstance(), getReceiverAccountInstance())).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("cannot be non-positive");
    }

    @Test
    void constructor_shouldRejectNegativeAmount() {
        assertThatThrownBy(() -> new Transfer(getSendMoneyTypeRule(), new BigDecimal("-8690.22"), TransferStatus.COMPLETED, Instant.now(), UUID.randomUUID(), getSenderAccountInstance(), getReceiverAccountInstance())).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("cannot be non-positive");
    }

    @Test
    void constructor_shouldRejectNullTransferStatus() {
        assertThatThrownBy(() -> new Transfer(getSendMoneyTypeRule(), new BigDecimal("8690.22"), null, Instant.now(), UUID.randomUUID(), getSenderAccountInstance(), getReceiverAccountInstance())).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("must have a status");
    }

    @Test
    void constructor_shouldRejectNullTransferTime() {
        assertThatThrownBy(() -> new Transfer(getSendMoneyTypeRule(), new BigDecimal("10.00"), TransferStatus.COMPLETED, null, UUID.randomUUID(), getSenderAccountInstance(), getReceiverAccountInstance())).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("cannot be null");
    }

    @Test
    void constructor_shouldRejectNullSenderAccount() {
        assertThatThrownBy(() -> new Transfer(getSendMoneyTypeRule(), new BigDecimal("10.00"), TransferStatus.COMPLETED, Instant.now(), UUID.randomUUID(), null, getReceiverAccountInstance())).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("doesn't exist");
    }

    @Test
    void constructor_shouldRejectNullReceiverAccount() {
        assertThatThrownBy(() -> new Transfer(getSendMoneyTypeRule(), new BigDecimal("10.00"), TransferStatus.COMPLETED, Instant.now(), UUID.randomUUID(), getSenderAccountInstance(), null)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("doesn't exist");
    }

    @Test
    void constructor_shouldRejectUnsavedSenderAccount() {
        assertThatThrownBy(() -> new Transfer(getSendMoneyTypeRule(), new BigDecimal("10.00"), TransferStatus.COMPLETED, Instant.now(), UUID.randomUUID(), new Account(AccountType.PERSONAL, "+8801734600718"), getReceiverAccountInstance())).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("doesn't exist");
    }

    @Test
    void constructor_shouldRejectUnsavedReceiverAccount() {
        assertThatThrownBy(() -> new Transfer(getSendMoneyTypeRule(), new BigDecimal("10.00"), TransferStatus.COMPLETED, Instant.now(), UUID.randomUUID(), getSenderAccountInstance(), new Account(AccountType.PERSONAL, "+8801734600718"))).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("doesn't exist");
    }

    @Test
    void constructor_shouldRejectNullIdempotencyKey() {
        assertThatThrownBy(() -> new Transfer(getSendMoneyTypeRule(), new BigDecimal("10.00"), TransferStatus.COMPLETED, Instant.now(), null, getSenderAccountInstance(), getReceiverAccountInstance())).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("must have idempotency key");
    }

    @Test
    void setTransferStatus_shouldChangeTransferStatus() {
        var transfer = createTransferInstance();
        transfer.setTransferStatus(TransferStatus.COMPLETED);
        assertThat(transfer.getTransferStatus()).isEqualTo(TransferStatus.COMPLETED);
    }

    @Test
    void setTransferStatus_shouldRejectNullTransferStatus() {
        var transfer = createTransferInstance();
        assertThatThrownBy(() -> transfer.setTransferStatus(null)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("cannot be null");
    }
}
