package dev.imtiaz.paymentledger.type_rule;

import dev.imtiaz.paymentledger.account.AccountType;
import dev.imtiaz.paymentledger.transfer.TransferType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import dev.imtiaz.paymentledger.TestcontainersConfiguration;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
public class TypeRuleRepositoryTest {
    @Autowired
    TypeRuleRepository typeRuleRepository;

    // following tests are based on the Six rules inserted to the db. Adding or removing any rule should change some of these tests.

    @Test
    void findAll_shouldReturnSixRules() {
        var typeRules = typeRuleRepository.findAll();
        assertThat(typeRules).hasSize(6);
    }

    @Test
    void findById_usingFUND_IN_shouldReturnFundInTypeRule() {
        var fundInRule = typeRuleRepository.findById(TransferType.FUND_IN).orElseThrow(() -> new IllegalStateException("FUND_IN type rule should exist"));
        assertThat(fundInRule.getTransferType()).isEqualTo(TransferType.FUND_IN);
        assertThat(fundInRule.getSenderAccountType()).isEqualTo(AccountType.FUNDING);
        assertThat(fundInRule.getReceiverAccountType()).isEqualTo(AccountType.AGENT);
        assertThat(fundInRule.getMinAmount()).isEqualTo(new BigDecimal("1000.00"));
    }

    @Test
    void findById_usingFUND_OUT_shouldReturnFundOutTypeRule() {
        var fundOutRule = typeRuleRepository.findById(TransferType.FUND_OUT).orElseThrow(() -> new IllegalStateException("FUND_OUT type rule should exist"));
        assertThat(fundOutRule.getTransferType()).isEqualTo(TransferType.FUND_OUT);
        assertThat(fundOutRule.getSenderAccountType()).isEqualTo(AccountType.AGENT);
        assertThat(fundOutRule.getReceiverAccountType()).isEqualTo(AccountType.FUNDING);
        assertThat(fundOutRule.getMinAmount()).isEqualTo(new BigDecimal("1000.00"));
    }

    @Test
    void findById_usingCASH_IN_shouldReturnCashInTypeRule() {
        var cashInRule = typeRuleRepository.findById(TransferType.CASH_IN).orElseThrow(() -> new IllegalStateException("CASH_IN type rule should exist"));
        assertThat(cashInRule.getTransferType()).isEqualTo(TransferType.CASH_IN);
        assertThat(cashInRule.getSenderAccountType()).isEqualTo(AccountType.AGENT);
        assertThat(cashInRule.getReceiverAccountType()).isEqualTo(AccountType.PERSONAL);
        assertThat(cashInRule.getMinAmount()).isEqualTo(new BigDecimal("200.00"));
    }

    @Test
    void findById_usingCASH_OUT_shouldReturnCashOutTypeRule() {
        var cashOutRule = typeRuleRepository.findById(TransferType.CASH_OUT ).orElseThrow(() -> new IllegalStateException("CASH_OUT type rule should exist"));
        assertThat(cashOutRule.getTransferType()).isEqualTo(TransferType.CASH_OUT);
        assertThat(cashOutRule.getSenderAccountType()).isEqualTo(AccountType.PERSONAL);
        assertThat(cashOutRule.getReceiverAccountType()).isEqualTo(AccountType.AGENT);
        assertThat(cashOutRule.getMinAmount()).isEqualTo(new BigDecimal("200.00"));
    }

    @Test
    void findById_usingSEND_MONEY_shouldReturnSendMoneyTypeRule() {
        var sendMoneyRule = typeRuleRepository.findById(TransferType.SEND_MONEY).orElseThrow(() -> new IllegalStateException("SEND_MONEY type rule should exist"));
        assertThat(sendMoneyRule.getTransferType()).isEqualTo(TransferType.SEND_MONEY);
        assertThat(sendMoneyRule.getSenderAccountType()).isEqualTo(AccountType.PERSONAL);
        assertThat(sendMoneyRule.getReceiverAccountType()).isEqualTo(AccountType.PERSONAL);
        assertThat(sendMoneyRule.getMinAmount()).isEqualTo(new BigDecimal("10.00"));
    }

    @Test
    void findById_usingPAYMENT_shouldReturnEmptyOptional() {
        var paymentRuleOptional = typeRuleRepository.findById(TransferType.PAYMENT);
        assertThat(paymentRuleOptional.isPresent()).isFalse();
    }

    @Test
    void findById_usingFEE_RELEASE_shouldReturnFeeReleaseTypeRule() {
        var feeReleaseRuleOptional = typeRuleRepository.findById(TransferType.FEE_RELEASE).orElseThrow(() -> new IllegalStateException("FEE_RELEASE type rule should exist"));
        assertThat(feeReleaseRuleOptional.getTransferType()).isEqualTo(TransferType.FEE_RELEASE);
        assertThat(feeReleaseRuleOptional.getSenderAccountType()).isEqualTo(AccountType.FEE);
        assertThat(feeReleaseRuleOptional.getReceiverAccountType()).isEqualTo(AccountType.FUNDING);
        assertThat(feeReleaseRuleOptional.getMinAmount()).isEqualTo(new BigDecimal("1000.00"));
    }
}
