package dev.imtiaz.paymentledger.account;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.hibernate.validator.constraints.Length;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "accounts")
public class Account {
    // constructors
    public Account(AccountType accountType, String phoneNumber) {
        if ((accountType == AccountType.FUNDING || accountType == AccountType.FEE) && phoneNumber != null) {
            throw new IllegalArgumentException("FUNDING or FEE account cannot have a phone number");
        }

        if((accountType == AccountType.PERSONAL || accountType == AccountType.AGENT) && phoneNumber == null) {
            throw new IllegalArgumentException("PERSONAL or AGENT account must have a phone number");
        }

        if(phoneNumber != null && phoneNumber.length() != 14) {
            throw new IllegalArgumentException("Phone number should be precisely 14 characters");
        }

        this.accountType = accountType;
        this.phoneNumber = phoneNumber;
    }
    protected Account() {}

    //fields
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "account_type", updatable = false)
    private AccountType accountType;

    @NotNull
    private BigDecimal balance = BigDecimal.ZERO;

    @Column(name = "created_at")
    private Instant createdAt = Instant.now();

    @Column(name = "phone_number", unique = true)
    @Length(max = 14, min = 14)
    private String phoneNumber;

    // Getters
    public Long getId() {
        return id;
    }

    public AccountType getAccountType() {
        return accountType;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    // Setter
    public void setPhoneNumber(String phoneNumber) {
        if(accountType == AccountType.FUNDING || accountType == AccountType.FEE) {
            throw new IllegalArgumentException("Phone Number cannot be changed for FUNDING or FEE accounts");
        }
        if(phoneNumber == null) {
            throw new NullPointerException("Phone number cannot be empty");
        }
        if(phoneNumber.length() != 14) {
            throw new IllegalArgumentException("Phone number should be precisely 14 characters");
        }
        if(phoneNumber.equals(this.phoneNumber)) {
            throw new IllegalArgumentException("Provide a different phone number");
        }
        this.phoneNumber = phoneNumber;
    }

    public static void balanceTransfer(Account sender, Account receiver, BigDecimal amount) {
        if(amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Transfer amount cannot be negative");
        }
        if(sender == receiver) {
            throw new IllegalArgumentException("Transfer is not allowed within the same account");
        }
        if(sender.accountType != AccountType.FUNDING && sender.balance.compareTo(amount) < 0) {
            throw new IllegalStateException("Insufficient funds");
        }
        sender.balance = sender.balance.subtract(amount);
        receiver.balance = receiver.balance.add(amount);
    }
}