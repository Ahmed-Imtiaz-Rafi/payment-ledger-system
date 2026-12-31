package dev.imtiaz.paymentledger.transfer_charge;

import dev.imtiaz.paymentledger.transfer.TransferType;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

@Entity
@Table(name = "transfer_charges")
public class TransferCharge {
    protected TransferCharge() {}

    @Id
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "transfer_type")
    private TransferType transferType;

    @Column(name = "flat_amount", nullable = false, updatable = false)
    private BigDecimal flatAmount;

    @Column(name = "charge_per_thousand", nullable = false, updatable = false)
    private BigDecimal chargePerThousand;

    public TransferType getTransferType() {
        return transferType;
    }

    public BigDecimal getFlatAmount() {
        return flatAmount;
    }

    public BigDecimal getChargePerThousand() {
        return chargePerThousand;
    }

    public static BigDecimal calculateTransferCharge(TransferCharge transferCharge, BigDecimal amount) {
        if(transferCharge == null) {
            throw new IllegalArgumentException("No charge exists for this type of transection");
        }
        if(amount.compareTo(new BigDecimal("0.00")) <=  0) {
            throw new IllegalArgumentException("Charge cannot be calculated for non-positive amount");
        }
        return transferCharge.flatAmount.add(amount.multiply(transferCharge.chargePerThousand).divide(new BigDecimal("1000.00"), 2, RoundingMode.HALF_UP));
    }
}
