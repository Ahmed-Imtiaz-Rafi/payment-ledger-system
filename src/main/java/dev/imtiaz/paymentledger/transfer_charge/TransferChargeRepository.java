package dev.imtiaz.paymentledger.transfer_charge;

import dev.imtiaz.paymentledger.transfer.TransferType;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransferChargeRepository extends JpaRepository<TransferCharge, TransferType> {
}
