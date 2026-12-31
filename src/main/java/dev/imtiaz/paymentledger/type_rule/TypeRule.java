package dev.imtiaz.paymentledger.type_rule;

import dev.imtiaz.paymentledger.account.AccountType;
import dev.imtiaz.paymentledger.transfer.TransferType;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;

@Entity
@Table(name = "type_rules")
public class TypeRule {
    protected TypeRule() {}

    @Id
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "transfer_type")
    private TransferType transferType;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "sender_account_type", nullable = false, updatable = false)
    private AccountType senderAccountType;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "receiver_account_type", nullable = false, updatable = false)
    private AccountType receiverAccountType;

    @Column(name = "min_amount", nullable = false)
    private BigDecimal minAmount;

    // getters

    public TransferType getTransferType() {
        return transferType;
    }

    public AccountType getSenderAccountType() {
        return senderAccountType;
    }

    public AccountType getReceiverAccountType() {
        return receiverAccountType;
    }

    public BigDecimal getMinAmount() {
        return minAmount;
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;

        TypeRule typeRule = (TypeRule) o;
        return transferType == typeRule.transferType && senderAccountType == typeRule.senderAccountType && receiverAccountType == typeRule.receiverAccountType && minAmount.equals(typeRule.minAmount);
    }

    @Override
    public int hashCode() {
        int result = transferType.hashCode();
        result = 31 * result + senderAccountType.hashCode();
        result = 31 * result + receiverAccountType.hashCode();
        result = 31 * result + minAmount.hashCode();
        return result;
    }
}
