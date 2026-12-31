package dev.imtiaz.paymentledger.account;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import dev.imtiaz.paymentledger.TestcontainersConfiguration;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.IncorrectResultSizeDataAccessException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;


/*
    jdk command: export JAVA_HOME="/c/Users/USER/.jdks/temurin-25.0.4.1"
    ./mvnw -v

    Things to test:
    1. repository methods written by me.
    2. The data after round trip (spring - database - spring)
        i. duplicate data insertion, update
        ii.
*/




@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
public class AccountRepositoryTest {
    @Autowired
    AccountRepository accountRepository;

    @Autowired
    TestEntityManager entityManager;

    @BeforeEach
    void init() {
        // labeled 1 account represent balance of zero
        Account personalAccount1 = new Account(AccountType.PERSONAL, "+8801734600716");
        Account agentAccount1 = new Account(AccountType.AGENT, "+8801623624904");
        Account fundingAccount = accountRepository.getFundingAccount().orElseThrow(() -> new IllegalStateException("Funding account should exist"));
        Account feeAccount = accountRepository.getFundingAccount().orElseThrow(() -> new IllegalStateException("Fee account should exist"));

        // labeled 2 account will represent some amount of balance, either positive, or negative in the case of FUNDING(in the future)
        Account personalAccount2 = new Account(AccountType.PERSONAL, "+8801726381840");
        Account agentAccount2 = new Account(AccountType.AGENT, "+8801720533129");

        Account.balanceTransfer(fundingAccount, agentAccount2, new BigDecimal("1000.00"));
        Account.balanceTransfer(agentAccount2, personalAccount2, new BigDecimal("200.00"));

        accountRepository.saveAllAndFlush(List.of(personalAccount1, personalAccount2, agentAccount1, agentAccount2, fundingAccount, feeAccount));
        entityManager.clear();
    }

    // Test for repository methods
    // following tests test findByPhoneNumber method
    @Test
    void findByPersonalPhoneNumberShouldReturnAFullyInitializedPersonalAccount() {
        String phoneNumber = "+8801734600716";
        Optional<Account> accountOptional = accountRepository.findByPhoneNumber(phoneNumber);
        // or is this approach better?
        // Account account = accountRepository.findByPhoneNumber(phoneNumber).orElseThrow(() -> new IllegalStateException("The account is supposed to exist"));
        assertThat(accountOptional.isPresent()).isTrue();
        Account account = accountOptional.get();
        assertThat(account.getId()).isNotNull();
        assertThat(account.getAccountType()).isEqualTo(AccountType.PERSONAL);
        assertThat(account.getBalance()).isEqualTo(new BigDecimal("0.00"));
        assertThat(account.getCreatedAt()).isNotNull();
        assertThat(account.getPhoneNumber()).isEqualTo(phoneNumber);
    }

    @Test
    void findByAgentPhoneNumberShouldReturnAFullyInitializedAgentAccount() {
        String phoneNumber = "+8801623624904";
        Optional<Account> accountOptional = accountRepository.findByPhoneNumber(phoneNumber);
        assertThat(accountOptional.isPresent()).isTrue();
        Account account = accountOptional.get();
        assertThat(account.getId()).isNotNull();
        assertThat(account.getAccountType()).isEqualTo(AccountType.AGENT);
        assertThat(account.getBalance()).isEqualTo(new BigDecimal("0.00"));
        assertThat(account.getCreatedAt()).isNotNull();
        assertThat(account.getPhoneNumber()).isEqualTo(phoneNumber);
    }

    @Test
    void findByWrongPhoneNumberReturnsEmptyOptional() {
        String wrongPhoneNumber = "+8801734700761";
        assertThat(accountRepository.findByPhoneNumber(wrongPhoneNumber).isPresent()).isFalse();
    }

    @Test
    void getFundingAccount_shouldReturnFundingAccount() {
        var fundingAccount = accountRepository.getFundingAccount().orElseThrow(() -> new IllegalStateException("Funding account should exist"));
        assertThat(fundingAccount.getBalance()).isEqualTo(new BigDecimal("-1000.00"));
    }

    @Test
    void getFeeAccount_shouldReturnFeeAccount() {
        var feeAccount = accountRepository.getFeeAccount().orElseThrow(() -> new IllegalStateException("Fee account should exist"));
        assertThat(feeAccount.getBalance()).isEqualTo(new BigDecimal("0.00"));
    }

    // tests to test validation
    @Test
    void accountWithDuplicatePhoneNumberCannotBeCreated() {
        Account accountWithDuplicatePhoneNumber = new Account(AccountType.PERSONAL, "+8801734600716");
        assertThatThrownBy(() -> accountRepository.save(accountWithDuplicatePhoneNumber)).isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("duplicate key value violates unique constraint");
    }

    // doesn't work. should fail but it doesn't
    @Test
    void accountWithDuplicatePhoneNumberCannotBeUpdated() {
        String phoneNumber = "+8801734600716";
        Account account = accountRepository.findByPhoneNumber(phoneNumber).orElseThrow(() -> new IllegalStateException("The account is supposed to exist"));
        account.setPhoneNumber("+8801623624904");
        assertThatThrownBy(() -> accountRepository.saveAndFlush(account)).isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("duplicate key value violates unique constraint");
    }

    @Test
    void shouldUpdateNonDuplicatePhoneNumber() {
        String phoneNumber = "+8801734600716";
        Account account = accountRepository.findByPhoneNumber(phoneNumber).orElseThrow(() -> new IllegalStateException("The account is supposed to exist"));
        Long id = account.getId();
        account.setPhoneNumber("+8801720533128");
        accountRepository.save(account);
        Long anotherId = accountRepository.findByPhoneNumber("+8801720533128").get().getId();
        assertThat(id).isEqualTo(anotherId);
    }


    // tests for getBalanceById() method

    @Test
    void getBalanceByIdShowsCorrectBalanceForPersonalAccount() {
        String phoneNumber = "+8801726381840";
        var id = accountRepository.findByPhoneNumber(phoneNumber).orElseThrow(() -> new IllegalStateException("The account is supposed to exist")).getId();

        // this account is supposed to have 200 taka
        var balance = accountRepository.getBalanceById(id);
        assertThat(balance.isPresent()).isTrue();
        assertThat(balance.get()).isEqualTo(new BigDecimal("200.00"));
    }

    @Test
    void getBalanceByIdShowsCorrectBalanceForAgentAccount() {
        String phoneNumber = "+8801720533129";
        var id = accountRepository.findByPhoneNumber(phoneNumber).orElseThrow(() -> new IllegalStateException("The account is supposed to exist")).getId();

        var balance = accountRepository.getBalanceById(id);
        assertThat(balance.isPresent()).isTrue();
        assertThat(balance.get()).isEqualTo(new BigDecimal("800.00"));
    }

    @Test
    void getBalanceByIdUsingWrongIdThrowsException() {
        Optional<BigDecimal> balanceForWrongId = accountRepository.getBalanceById(-1L);
        assertThat(balanceForWrongId.isPresent()).isFalse();
    }


    // tests for findByAccountType()

    @Test
    void shouldReturnSingleFundingAccount() {
        var listOfFundingAccount = accountRepository.findByAccountType(AccountType.FUNDING);
        assertThat(listOfFundingAccount).singleElement();
    }

    @Test
    void shouldReturnSingleFeeAccount() {
        var listOfFeeAccount = accountRepository.findByAccountType(AccountType.FUNDING);
        assertThat(listOfFeeAccount).singleElement();
    }

    @Test
    void shouldReturnTwoPersonalAccount() {
        var listOfPersonalAccount = accountRepository.findByAccountType(AccountType.PERSONAL);
        assertThat(listOfPersonalAccount.size()).isEqualTo(2);
    }

    @Test
    void shouldReturnTwoAgentAccount() {
        var listOfAgentAccount = accountRepository.findByAccountType(AccountType.PERSONAL);
        assertThat(listOfAgentAccount.size()).isEqualTo(2);
    }
}
