package dev.imtiaz.paymentledger.transfer_charge;

import dev.imtiaz.paymentledger.TestcontainersConfiguration;
import dev.imtiaz.paymentledger.transfer.TransferType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;


@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
public class TransferChargeRepositoryTest {
    @Autowired
    private TransferChargeRepository repository;

    // There are 6 transfer types for which only 2 has transfer charges
    // adding or removing additionally would require modifying following test(s)

    @Test
    void findAll_shouldReturnTwoTransferChargeRecords() {
        var listOfTransferCharge = repository.findAll();
        assertThat(listOfTransferCharge).hasSize(2);
    }

    @Test
    void findById_usingSEND_MONEY_shouldReturnTransferCharge() {
        var sendMoneyCharge = repository.findById(TransferType.SEND_MONEY).orElseThrow(() -> new IllegalStateException("Transfer Charge record for SEND_MONEY transfer type should exist"));

        assertThat(sendMoneyCharge.getTransferType()).isEqualTo(TransferType.SEND_MONEY);
        assertThat(sendMoneyCharge.getFlatAmount()).isEqualTo(new BigDecimal("5.00"));
        assertThat(sendMoneyCharge.getChargePerThousand()).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void findById_usingCASH_OUT_shouldReturnTransferCharge() {
        var cashOutCharge = repository.findById(TransferType.CASH_OUT).orElseThrow(() -> new IllegalStateException("Transfer Charge record for CASH_OUT transfer type should exist"));

        assertThat(cashOutCharge.getTransferType()).isEqualTo(TransferType.CASH_OUT);
        assertThat(cashOutCharge.getFlatAmount()).isEqualTo(new BigDecimal("0.00"));
        assertThat(cashOutCharge.getChargePerThousand()).isEqualTo(new BigDecimal("18.50"));
    }

    @Test
    void findById_usingCASH_IN_shouldReturnEmptyOptional() {
        var cashInChargeOptional = repository.findById(TransferType.CASH_IN);
        assertThat(cashInChargeOptional.isPresent()).isFalse();
    }

    @Test
    void findById_usingPAYMENT_shouldReturnEmptyOptional() {
        var paymentChargeOptional = repository.findById(TransferType.PAYMENT);
        assertThat(paymentChargeOptional.isPresent()).isFalse();
    }

    @Test
    void findById_usingFUND_IN_shouldReturnEmptyOptional() {
        var fundInChargeOptional = repository.findById(TransferType.FUND_IN);
        assertThat(fundInChargeOptional.isPresent()).isFalse();
    }

    @Test
    void findById_usingFUND_OUT_shouldReturnEmptyOptional() {
        var fundOutChargeOptional = repository.findById(TransferType.FUND_OUT);
        assertThat(fundOutChargeOptional.isPresent()).isFalse();
    }

    // testing calculateTransferCharge() inside the entity class

    @Test
    void calculateTransferCharge_shouldReturnAmountFiveForAnySEND_MONEY_transfers() {
        var sendMoneyCharge = repository.findById(TransferType.SEND_MONEY).orElseThrow(() -> new IllegalStateException("Transfer Charge record for SEND_MONEY transfer type should exist"));

        // following only calculates for three transfers as doing more would be redundant

        var amount1 = new BigDecimal("100.00");
        var charge1 = TransferCharge.calculateTransferCharge(sendMoneyCharge, amount1);
        assertThat(charge1).isEqualTo(new BigDecimal("5.00"));

        var amount2 = new BigDecimal("200.00");
        var charge2 = TransferCharge.calculateTransferCharge(sendMoneyCharge, amount2);
        assertThat(charge2).isEqualTo(new BigDecimal("5.00"));

        var amount3 = new BigDecimal("10000.00");
        var charge3 = TransferCharge.calculateTransferCharge(sendMoneyCharge, amount3);
        assertThat(charge3).isEqualTo(new BigDecimal("5.00"));
    }

    @Test
    void calculateTransferCharge_shouldReturnAppropriateAmount_ForAnyCASH_OUT_transfers() {
        var cashOutCharge = repository.findById(TransferType.CASH_OUT).orElseThrow(() -> new IllegalStateException("Transfer Charge record for CASH_OUT transfer type should exist"));

        // following only calculates for three transfers as doing more would be redundant

        var amount1 = new BigDecimal("200.00");
        var charge1 = TransferCharge.calculateTransferCharge(cashOutCharge, amount1);
        assertThat(charge1).isEqualTo(new BigDecimal("3.70"));

        var amount2 = new BigDecimal("595.36");
        var charge2 = TransferCharge.calculateTransferCharge(cashOutCharge, amount2);
        assertThat(charge2).isEqualTo(new BigDecimal("11.01"));

        var amount3 = new BigDecimal("10033.37");
        var charge3 = TransferCharge.calculateTransferCharge(cashOutCharge, amount3);
        assertThat(charge3).isEqualTo(new BigDecimal("185.62"));
    }

    @Test
    void calculateTransferCharge_shouldRejectNonPositiveAmounts() {
        var sendMoneyCharge = repository.findById(TransferType.SEND_MONEY).orElseThrow(() -> new IllegalStateException("Transfer Charge record for SEND_MONEY transfer type should exist"));

        assertThatThrownBy(() -> TransferCharge.calculateTransferCharge(sendMoneyCharge, new BigDecimal("-1000.50"))).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Charge cannot be calculated");

        assertThatThrownBy(() -> TransferCharge.calculateTransferCharge(sendMoneyCharge, new BigDecimal("0.00"))).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Charge cannot be calculated");
    }
}
