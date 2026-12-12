package dev.imtiaz.paymentledger.account;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class AccountModelTest {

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
    void fundingAccountShouldRejectPhoneNumber() {
        assertThatThrownBy(() -> new Account(AccountType.FUNDING, "+8801734600716"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot have a phone number");
    }

    @Test
    void feeAccountShouldRejectPhoneNumber() {
        assertThatThrownBy(() -> new Account(AccountType.FEE, "+8801734600716"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot have a phone number");
    }

    @Test
    void feeAccountShouldAllowNullPhoneNumber() {
        Account account = new Account(AccountType.FEE, null);
        assertThat(account.getPhoneNumber()).isNull();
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
    void setterShouldRejectPhoneNumberLongerThanFourteenCharacters() {
        Account account = new Account(AccountType.AGENT, "+8801734600719");
        assertThatThrownBy(() -> account.setPhoneNumber("+88017346007188"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("precisely 14 characters");
    }

    @Test
    void setterShouldRejectPhoneNumberForFundingAccount() {
        Account account = new Account(AccountType.FUNDING, null);
        assertThatThrownBy(() -> account.setPhoneNumber("+8801734600718"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot be changed");
    }
}