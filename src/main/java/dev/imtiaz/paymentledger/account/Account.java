package dev.imtiaz.paymentledger.account;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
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
    @Column(name = "account_type", updatable = false)
    private AccountType accountType;

    @NotNull
    private BigDecimal balance = BigDecimal.ZERO;

    @Column(name = "created_at")
    private Instant createdAt = Instant.now();

    @Column(name = "phone_number")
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
        if(phoneNumber.length() != 14) {
            throw new IllegalArgumentException("Phone number should be precisely 14 characters");
        }
        this.phoneNumber = phoneNumber;
    }
}