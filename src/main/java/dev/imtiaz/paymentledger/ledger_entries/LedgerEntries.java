package dev.imtiaz.paymentledger.ledger_entries;


import dev.imtiaz.paymentledger.account.Account;
import dev.imtiaz.paymentledger.transfer.Transfer;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "ledger_entries")
public class LedgerEntries {
    public LedgerEntries(Account account, Transfer transfer, BigDecimal amount, Instant createdAt, EntryType entryType) {
        if(account == null || account.getId() == null) {
            throw new IllegalArgumentException("Account doesn't exist");
        }
        if(transfer == null || transfer.getId() == null) {
            throw new IllegalArgumentException("Transfer doesn't exist");
        }
        if(amount.compareTo(new BigDecimal("0.00")) == 0) {
            throw new IllegalArgumentException("Ledger entry amount cannot be zero");
        }

        if(createdAt == null) {
            throw new IllegalArgumentException("Ledger entry time cannot be null");
        }
        if(entryType == null) {
            throw new IllegalArgumentException("Ledger entry type cannot be null");
        }

        this.account = account;
        this.transfer = transfer;
        this.amount = amount;
        this.createdAt = createdAt;
        this.entryType = entryType;
    }

    protected LedgerEntries() {}

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "account_id", referencedColumnName = "Id")
    private Account account;

    @ManyToOne
    @JoinColumn(name = "transfer_id", referencedColumnName = "Id")
    private Transfer transfer;

    @Column(nullable = false, updatable = false)
    private BigDecimal amount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "entry_type", nullable = false, updatable = false)
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    private EntryType entryType;


    public Long getId() {
        return id;
    }

    public Account getAccount() {
        return account;
    }

    public Transfer getTransfer() {
        return transfer;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public EntryType getEntryType() {
        return entryType;
    }
}
