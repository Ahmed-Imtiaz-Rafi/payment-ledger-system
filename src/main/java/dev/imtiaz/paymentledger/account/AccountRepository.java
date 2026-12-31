package dev.imtiaz.paymentledger.account;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {
    Optional<Account> findByPhoneNumber(String phoneNumber);

    @Query(value = "select a.balance from Account a where a.id = :id")
    Optional<BigDecimal> getBalanceById(Long id);

    List<Account> findByAccountType(AccountType accountType);

    @Query(value = "select * from accounts a where a.account_type = 'FUNDING'", nativeQuery = true)
    Optional<Account> getFundingAccount();

    @Query(value = "select * from accounts a where a.account_type = 'FEE'", nativeQuery = true)
    Optional<Account> getFeeAccount();
}
