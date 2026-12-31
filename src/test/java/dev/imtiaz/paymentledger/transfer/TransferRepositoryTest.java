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
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;


@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
public class TransferRepositoryTest {
    @Autowired
    private TransferRepository transferRepository;
    @Autowired
    private AccountRepository accountRepository;
    @Autowired
    private TypeRuleRepository typeRuleRepository;
    @Autowired
    private TestEntityManager entityManager;

    private Account personalAccount1;
    private Account personalAccount2;
    private Account agentAccount;
    private Account fundingAccount;

    private TypeRule sendMoneyTypeRule;
    private TypeRule cashInTypeRule;
    private TypeRule cashOutTypeRule;
    private TypeRule fundInTypeRule;
    private TypeRule fundOutTypeRule;


    @BeforeEach
    void init() {
        createAccountsForEachAccountType();
        createTypeRulesForEachTransferType();

        Transfer personalToPersonalTransfer = new Transfer(sendMoneyTypeRule, new BigDecimal("10.00"), TransferStatus.PENDING, Instant.now(), UUID.randomUUID(), personalAccount1, personalAccount2);
        Transfer personalToAgentTransfer = new Transfer(cashOutTypeRule, new BigDecimal("200.00"), TransferStatus.COMPLETED, Instant.now(), UUID.randomUUID(), personalAccount1, agentAccount);
        Transfer agentToPersonalTransfer = new Transfer(cashInTypeRule, new BigDecimal("200.00"), TransferStatus.FAILED, Instant.now(), UUID.randomUUID(), agentAccount, personalAccount1);
        Transfer fundingToAgentTransfer = new Transfer(fundInTypeRule, new BigDecimal("1000.00"), TransferStatus.FAILED, Instant.now(), UUID.randomUUID(), fundingAccount, agentAccount);
        Transfer agentToFundingTransfer = new Transfer(fundOutTypeRule, new BigDecimal("1000.00"), TransferStatus.FAILED, Instant.now(), UUID.randomUUID(), agentAccount, fundingAccount);

        transferRepository.saveAllAndFlush(List.of(personalToPersonalTransfer, personalToAgentTransfer, agentToFundingTransfer, fundingToAgentTransfer, agentToPersonalTransfer)); // flushing to commit changes immediately to db
        entityManager.clear(); // clearing hibernate context
    }

    // helper methods for init

    private void createAccountsForEachAccountType() {
        personalAccount1 = accountRepository.save(new Account(AccountType.PERSONAL, "+8801734600716"));
        personalAccount2 = accountRepository.save(new Account(AccountType.PERSONAL, "+8801734600717"));
        agentAccount = accountRepository.save(new Account(AccountType.AGENT, "+8801623624904"));

        fundingAccount = accountRepository.getFundingAccount().orElseThrow(() -> new IllegalStateException("Funding account should exist"));
    }

    private void createTypeRulesForEachTransferType() {
        sendMoneyTypeRule = typeRuleRepository.findById(TransferType.SEND_MONEY).orElseThrow(() -> new IllegalStateException("Send money type rule should exist"));
        cashInTypeRule = typeRuleRepository.findById(TransferType.CASH_IN).orElseThrow(() -> new IllegalStateException("Cash in type rule should exist"));
        cashOutTypeRule = typeRuleRepository.findById(TransferType.CASH_OUT).orElseThrow(() -> new IllegalStateException("Cash out type rule should exist"));
        fundInTypeRule = typeRuleRepository.findById(TransferType.FUND_IN).orElseThrow(() -> new IllegalStateException("Fund in type rule should exist"));
        fundOutTypeRule = typeRuleRepository.findById(TransferType.FUND_OUT).orElseThrow(() -> new IllegalStateException("Fund out type rule should exist"));
    }

    // tests for repository methods

    @Test
    void findByTransferStatus_usingFAILED_shouldReturnThreeTransfers() {
        var listOfFailedTransfers = transferRepository.findByTransferStatus(TransferStatus.FAILED);
        assertThat(listOfFailedTransfers).hasSize(3);
    }

    @Test
    void findByTransferStatus_usingCOMPLETED_shouldReturnSingleTransfer() {
        var listOfCompletedTransfers = transferRepository.findByTransferStatus(TransferStatus.COMPLETED);
        assertThat(listOfCompletedTransfers).hasSize(1);

        Transfer transfer = listOfCompletedTransfers.getFirst();
        assertThat(transfer.getId()).isNotNull();
        assertThat(transfer.getTypeRule()).isEqualTo(cashOutTypeRule);
        assertThat(transfer.getAmount()).isEqualTo(new BigDecimal("200.00"));
        assertThat(transfer.getTransferStatus()).isEqualTo(TransferStatus.COMPLETED);
        assertThat(transfer.getTransferTime()).isNotNull();
        assertThat(transfer.getIdempotencyKey()).isNotNull();
        assertThat(transfer.getSenderAccount()).isEqualTo(personalAccount1);
        assertThat(transfer.getReceiverAccount()).isEqualTo(agentAccount);
    }

    @Test
    void findByTransferStatus_usingPENDING_shouldReturnSingleTransfer() {
        var listOfPendingTransfers = transferRepository.findByTransferStatus(TransferStatus.PENDING);
        assertThat(listOfPendingTransfers).hasSize(1);

        Transfer transfer = listOfPendingTransfers.getFirst();
        assertThat(transfer.getId()).isNotNull();
        assertThat(transfer.getTypeRule()).isEqualTo(sendMoneyTypeRule);
        assertThat(transfer.getAmount()).isEqualTo(new BigDecimal("10.00"));
        assertThat(transfer.getTransferStatus()).isEqualTo(TransferStatus.PENDING);
        assertThat(transfer.getTransferTime()).isNotNull();
        assertThat(transfer.getIdempotencyKey()).isNotNull();
        assertThat(transfer.getSenderAccount()).isEqualTo(personalAccount1);
        assertThat(transfer.getReceiverAccount()).isEqualTo(personalAccount2);
    }

    @Test
    void findByIdempotencyKey_shouldReturnCorrectTransfer() {
        UUID idempotencyKey = UUID.randomUUID();
        Instant time = Instant.now();
        transferRepository.saveAndFlush(new Transfer(fundInTypeRule, new BigDecimal("1000.00"), TransferStatus.FAILED, time, idempotencyKey, fundingAccount, agentAccount));
        entityManager.clear(); // force a real read from the database

        Transfer retrievedTransfer = transferRepository.findByIdempotencyKey(idempotencyKey).orElseThrow(() -> new IllegalStateException("Transfer should exist for that idempotency key"));

        assertThat(retrievedTransfer.getId()).isNotNull();
        assertThat(retrievedTransfer.getIdempotencyKey()).isEqualTo(idempotencyKey);
        assertThat(retrievedTransfer.getTypeRule()).isEqualTo(fundInTypeRule);
        assertThat(retrievedTransfer.getAmount()).isEqualTo(new BigDecimal("1000.00"));
        assertThat(retrievedTransfer.getTransferStatus()).isEqualTo(TransferStatus.FAILED);
        assertThat(retrievedTransfer.getSenderAccount()).isEqualTo(fundingAccount);
        assertThat(retrievedTransfer.getReceiverAccount()).isEqualTo(agentAccount);
    }

    @Test
    void findByIdempotencyKey_usingWrongKey_shouldReturnEmptyOptional() {
        UUID unusedKey = UUID.randomUUID();
        var transferOptional = transferRepository.findByIdempotencyKey(unusedKey);
        assertThat(transferOptional).isEmpty();
    }

    @Test
    void findTransfersBetween_shouldReturnAllTransfersOfTwoAccounts() {
        var listOfTransfers = transferRepository.findTransfersBetween(personalAccount1, agentAccount);
        assertThat(listOfTransfers).hasSize(2);
    }

    @Test
    void setTransferStatus_shouldChangeTransferStatus() {
        var pendingTransfer = transferRepository.findByTransferStatus(TransferStatus.PENDING).getFirst();
        pendingTransfer.setTransferStatus(TransferStatus.COMPLETED);
        var completedTransfer = transferRepository.saveAndFlush(pendingTransfer);
        assertThat(completedTransfer.getTransferStatus()).isEqualTo(TransferStatus.COMPLETED);
    }

    @Test
    void setTransferStatus_shouldRejectNullTransferStatus() {
        var pendingTransfer = transferRepository.findByTransferStatus(TransferStatus.PENDING).getFirst();
        assertThatThrownBy(() -> pendingTransfer.setTransferStatus(null)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("cannot be null");
    }

    @Test
    void setTransferStatus_shouldRejectSameTransferStatus() {
        var pendingTransfer = transferRepository.findByTransferStatus(TransferStatus.PENDING).getFirst();
        assertThatThrownBy(() -> pendingTransfer.setTransferStatus(TransferStatus.PENDING)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("did not change");
    }
}
