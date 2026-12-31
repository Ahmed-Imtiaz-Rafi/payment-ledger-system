package dev.imtiaz.paymentledger.account;

import dev.imtiaz.paymentledger.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
public class AccountModelTest {
    @Autowired
    AccountRepository repository;

    private Account personalAccount;
    private Account agentAccount;
    private Account fundingAccount;
    private Account feeAccount;

    @BeforeEach
    void init() {
        personalAccount = new Account(AccountType.PERSONAL, "+8801726381840");
        agentAccount = new Account(AccountType.AGENT, "+8801720533129");
        fundingAccount = repository.getFundingAccount().orElseThrow(() -> new IllegalStateException("A funding account should exist"));
        feeAccount = repository.getFeeAccount().orElseThrow(() -> new IllegalStateException("A fee account should exist"));

        Account.balanceTransfer(fundingAccount, agentAccount, new BigDecimal("1000.00"));
        Account.balanceTransfer(agentAccount, personalAccount, new BigDecimal("200.00"));
    }

    // --- default state ---

    @Test
    void newAccountShouldHaveNullId() {
        Account account = new Account();
        assertThat(account.getId()).isNull();
    }

    @Test
    void newAccountShouldHaveNullTypeAndPhoneNumber() {
        Account account = new Account();
        assertThat(account.getAccountType()).isNull();
        assertThat(account.getPhoneNumber()).isNull();
    }

    @Test
    void newAccountShouldHaveZeroBalance() {
        Account account = new Account();
        assertThat(account.getBalance()).isZero();
    }

    @Test
    void newAccountShouldHaveCreationTime() {
        Account account = new Account();
        assertThat(account.getCreatedAt()).isNotNull();
    }

    // --- constructor: type and phone number combination ---

    @Test
    void constructor_shouldNotCreateFundingAccountWithOrWithoutPhoneNumber() {
        assertThatThrownBy(() -> new Account(AccountType.FUNDING, "+8801734600716"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("account cannot be created");
        assertThatThrownBy(() -> new Account(AccountType.FUNDING, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("account cannot be created");
    }

    @Test
    void constructor_shouldNotCreateFeeAccountWithOrWithoutPhoneNumber() {
        assertThatThrownBy(() -> new Account(AccountType.FEE, "+8801734600716"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("account cannot be created");
        assertThatThrownBy(() -> new Account(AccountType.FEE, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("account cannot be created");
    }

    @Test
    void personalAccountShouldKeepTypeAndPhoneNumber() {
        Account account = new Account(AccountType.PERSONAL, "+8801734600716");
        assertThat(account.getAccountType()).isEqualTo(AccountType.PERSONAL);
        assertThat(account.getPhoneNumber()).isEqualTo("+8801734600716");
    }

    @Test
    void agentAccountShouldKeepTypeAndPhoneNumber() {
        Account account = new Account(AccountType.AGENT, "+8801734600717");
        assertThat(account.getAccountType()).isEqualTo(AccountType.AGENT);
        assertThat(account.getPhoneNumber()).isEqualTo("+8801734600717");
    }

    @Test
    void personalAccountShouldRejectNullPhoneNumber() {
        assertThatThrownBy(() -> new Account(AccountType.PERSONAL, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must have a phone number");
    }

    @Test
    void agentAccountShouldRejectNullPhoneNumber() {
        assertThatThrownBy(() -> new Account(AccountType.AGENT, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must have a phone number");
    }

    // --- constructor: phone number length ---

    @Test
    void phoneNumberOfFourteenCharactersShouldBeAccepted() {
        Account account = new Account(AccountType.PERSONAL, "+8801734600716");
        assertThat(account.getPhoneNumber()).hasSize(14);
    }

    @Test
    void phoneNumberLongerThanFourteenCharactersShouldBeRejected() {
        assertThatThrownBy(() -> new Account(AccountType.AGENT, "+88017346007166"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("precisely 14 characters");
    }

    // --- phone number setter ---

    @Test
    void setterShouldUpdatePhoneNumberOfPersonalAccount() {
        Account account = new Account(AccountType.PERSONAL, "+8801734600715");
        account.setPhoneNumber("+8801734600716");
        assertThat(account.getPhoneNumber()).isEqualTo("+8801734600716");
    }

    @Test
    void setterShouldUpdatePhoneNumberOfAgentAccount() {
        Account account = new Account(AccountType.AGENT, "+8801734600717");
        account.setPhoneNumber("+8801734600718");
        assertThat(account.getPhoneNumber()).isEqualTo("+8801734600718");
    }

    @Test
    void setterShouldRejectNullPhoneNumber() {
        Account account = new Account(AccountType.AGENT, "+8801734600719");
        assertThatThrownBy(() -> account.setPhoneNumber(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot be empty");
    }

    @Test
    void setterShouldRejectPhoneNumberLongerThanFourteenCharacters() {
        Account account = new Account(AccountType.AGENT, "+8801734600719");
        assertThatThrownBy(() -> account.setPhoneNumber("+88017346007188"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("precisely 14 characters");
    }

    @Test
    void setterShouldRejectSamePhoneNumber() {
        Account account = new Account(AccountType.AGENT, "+8801734600719");
        assertThatThrownBy(() -> account.setPhoneNumber("+8801734600719"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Provide a different phone number");
    }

    @Test
    void setterShouldRejectPhoneNumberForFundingAccount() {
        Account account = repository.getFundingAccount().orElseThrow(() -> new IllegalStateException("A funding account should exist"));
        assertThatThrownBy(() -> account.setPhoneNumber("+8801734600718"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot be changed");
    }

    // --- balance transfer method tests ---

    @Test
    void balanceTransferShouldTransferBalanceFromFundingAccountWithBalanceBelowOrEqualZero() {
        assertThat(fundingAccount.getBalance()).isEqualTo(new BigDecimal("-1000.00"));
        Account.balanceTransfer(fundingAccount, agentAccount, new BigDecimal("1000.00"));
        assertThat(fundingAccount.getBalance()).isEqualTo(new BigDecimal("-2000.00"));
        assertThat(agentAccount.getBalance()).isEqualTo(new BigDecimal("1800.00"));
    }

    @Test
    void balanceTransferShouldTransferBalanceWhenBalanceIsGreaterThanAmount() {
        var amount = new BigDecimal("800.00");

        assertThat(agentAccount.getBalance()).isGreaterThanOrEqualTo(amount);
        Account.balanceTransfer(agentAccount, personalAccount, amount);
        assertThat(agentAccount.getBalance()).isEqualTo(new BigDecimal("0.00"));
        assertThat(personalAccount.getBalance()).isEqualTo(new BigDecimal("1000.00"));
    }

    @Test
    void balanceTransferShouldRejectNonPositiveBalanceTransfer() {
        var amount = new BigDecimal("-500.00");

        assertThatThrownBy(() -> Account.balanceTransfer(agentAccount, personalAccount, amount)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("cannot be non-positive");

        assertThat(personalAccount.getBalance()).isEqualTo(new BigDecimal("200.00"));
        assertThat(agentAccount.getBalance()).isEqualTo(new BigDecimal("800.00"));
    }

    @Test
    void balanceTransferShouldRejectBalanceTransferWithinSameAccount() {
        var amount = new BigDecimal("100.00");

        assertThatThrownBy(() -> Account.balanceTransfer(personalAccount, personalAccount, amount)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("not allowed within the same account");

        assertThat(personalAccount.getBalance()).isEqualTo(new BigDecimal("200.00"));
    }

    @Test
    void balanceTransferShouldRejectTransferFromFundingToFee() {
        var amount = new BigDecimal("200.00");

        assertThatThrownBy(() -> Account.balanceTransfer(fundingAccount, feeAccount, amount)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Transfer cannot happen");

        assertThat(fundingAccount.getBalance()).isEqualTo(new BigDecimal("-1000.00"));
    }

    @Test
    void balanceTransferShouldRejectTransferFromFeeToAnyAccountBesidesFunding() {
        var amount = new BigDecimal("200.00");

        assertThatThrownBy(() -> Account.balanceTransfer(feeAccount, personalAccount, amount)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("only allowed to transfer balance to Funding account");

        assertThat(feeAccount.getBalance()).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void balanceTransferShouldRejectBalanceTransferWhenAmountIsGreaterThanBalance() {
        var amount = new BigDecimal("900.00");

        assertThat(agentAccount.getBalance()).isLessThan(amount);
        assertThatThrownBy(() -> Account.balanceTransfer(agentAccount, personalAccount, amount)).isInstanceOf(IllegalStateException.class).hasMessageContaining("Insufficient funds");

        assertThat(agentAccount.getBalance()).isEqualTo(new BigDecimal("800.00"));
        assertThat(personalAccount.getBalance()).isEqualTo(new BigDecimal("200.00"));
    }
}