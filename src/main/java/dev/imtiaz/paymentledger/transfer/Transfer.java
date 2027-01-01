package dev.imtiaz.paymentledger.transfer;

import dev.imtiaz.paymentledger.account.Account;
import dev.imtiaz.paymentledger.type_rule.TypeRule;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "transfers")
public class Transfer {
    protected Transfer() {}

    // parameter candidates: typeRule, amount, transferStatus, transferTime, idempotencyKey, senderAccount, receiverAccount

    // transferTime should be provided inside the service class
    public Transfer(TypeRule typeRule, BigDecimal amount, TransferStatus transferStatus, Instant transferTime, UUID idempotencyKey, Account senderAccount, Account receiverAccount) {
        if(typeRule == null) {
            throw new IllegalArgumentException("Type Rule doesn't exist");
        }

        if(amount.compareTo(new BigDecimal("0.00")) <= 0) {
            throw new IllegalArgumentException("Transfer amount cannot be non-positive");
        }

        if(transferStatus == null) {
            throw new IllegalArgumentException("Transfers must have a status");
        }

        if(transferTime == null) {
            throw new IllegalArgumentException("Transfer time cannot be null"); // I don't want service class to send null transfer time at all. passing null in the constructor doesn't look professional to me. That is why I am skipping Instant.now() here
        }

        if(idempotencyKey == null) {
            throw new IllegalArgumentException("Transfers must have idempotency key");
        }

        if(senderAccount == null || senderAccount.getId() == null) {
            throw new IllegalArgumentException("Sender account doesn't exist");
        }

        if(receiverAccount == null || receiverAccount.getId() == null) {
            throw new IllegalArgumentException("Receiver account doesn't exist");
        }

        this.typeRule = typeRule;
        this.amount = amount;
        this.transferStatus = transferStatus;
        this.transferTime = transferTime;
        this.idempotencyKey = idempotencyKey;
        this.senderAccount = senderAccount;
        this.receiverAccount = receiverAccount;
    }



    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "transfer_type")
    private TypeRule typeRule;

    @Column(nullable = false, updatable = false)
    private BigDecimal amount;

    @Column(name = "transfer_status", nullable = false)
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    private TransferStatus transferStatus;

    @Column(name = "transfer_time", nullable = false)
    private Instant transferTime;

    @Column(name = "idempotency_key", nullable = false, unique = true)
    private UUID idempotencyKey;

    @ManyToOne
    @JoinColumn(name = "sender_account_id")
    private Account senderAccount;

    @ManyToOne
    @JoinColumn(name = "receiver_account_id")
    private Account receiverAccount;

    public Long getId() {
        return id;
    }

    public TypeRule getTypeRule() {
        return typeRule;
    }

    public TransferStatus getTransferStatus() {
        return transferStatus;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public Instant getTransferTime() {
        return transferTime;
    }

    public UUID getIdempotencyKey() {
        return idempotencyKey;
    }

    public Account getSenderAccount() {
        return senderAccount;
    }

    public Account getReceiverAccount() {
        return receiverAccount;
    }

    public void setTransferStatus(TransferStatus transferStatus) {
        if(transferStatus == null) {
            throw new IllegalArgumentException("Transfer status cannot be null");
        }
        if(transferStatus == this.transferStatus) {
            throw new IllegalArgumentException("Transfer status did not change, so it cannot be updated");
        }
        this.transferStatus = transferStatus;
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;

        Transfer transfer = (Transfer) o;
        return id.equals(transfer.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
